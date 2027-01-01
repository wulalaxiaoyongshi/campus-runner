"""Short governed campaigns. Recovery, formal windows and retries have separate files."""
import csv,json,random,time
from verify import totals

def timed_mix(d,inventory,kind,rep):
    b=d.b
    name=f'overlay-{kind}-{rep}'
    writes=[] if kind=='control' else inventory('hot',100,10) if kind=='multi' else inventory(kind,100)
    pay=inventory('pay',5)
    jobs=[d.read]+writes+pay
    d.before=totals(b,d.runners)
    s=d.stage(name,16+len(writes)+len(pay),jobs,5,20,10,overlay=True)
    with (b.run/name/'raw.jtl').open(encoding='utf-8-sig') as f:
        rows=[r for r in csv.DictReader(f) if r['phase']=='main']
    reads=[r for r in rows if r['label']=='detail']
    payments=[r for r in rows if r['label']=='pay']
    assert len(reads)==200 and len(payments)==5 and len(rows)==len(jobs)-1+200
    assert all(r['outcome']=='paid' for r in payments)
    if kind=='hot':assert sum(r['outcome']=='accepted' for r in rows)==1
    b.save(name+'/queries.json',dict(sent=len(reads),planned=200,
            completed=sum(int(r['timeStamp'])+int(r['elapsed'])<s['toMs'] for r in reads),
            lag=b.dist([int(r['timeStamp'])-int(r['planned']) for r in reads]),
            **b.dist([int(r['elapsed']) for r in reads])))
    return s

def cases(d,inventory,batch):
    b=d.b
    suite=b.env['A0_SUITE']
    assert b.env['A0_BATCH']=='true' and b.env['A0_ARM']=='A3'
    def take(name,jobs):
        s=batch(name,len(jobs),jobs,True)
        assert s['sent']==s['responses']==len(jobs) and not s['errors']
        if s['maximum']>=8000:raise RuntimeError('near timeout')
        z=json.loads((b.run/name/'end.json').read_text())
        assert z['permits']==int(b.env['A0_PERMITS']) and z['unlockFailed']==0
        return s
    def wave(n,r):
        d.users(20,n)
        s=take(f'hot-{n}-{r}',inventory('hot',n))
        assert s['transactions']==1
        return s
    if suite=='queue':
        def check(s):
            z=json.loads((b.run/s['name']/'end.json').read_text())
            assert not s['errors'] and not s['unavailable'] and not s['noResponse']
            assert z['permits']==8 and z['depth']==0 and z['unlockFailed']==0 and z['poolTimeouts']==0
            if s['maximum']>=10000:raise RuntimeError('mini-app deadline reached')
            d.m.guard()
        def burst(tag,jobs):
            s=batch(tag,len(jobs),jobs,True)
            assert s['sent']==s['responses']==len(jobs)
            check(s)
            if tag.startswith(('hot','warmup')):assert s['transactions']==1
        d.users(20,100)
        burst('warmup',inventory('hot',2))
        if int(b.env['A0_WAITERS']) in (32,64):
            burst('spread-100-1',inventory('accept',100))
            return
        # Matched order for B1 and B0. Prioritize independent orders and the mixed windows.
        burst('spread-100-1',inventory('accept',100))
        for kind in ('control','accept','hot','multi'):
            check(timed_mix(d,inventory,kind,1))
        for rep in range(1,4):
            if rep>1:burst(f'spread-100-{rep}',inventory('accept',100))
            burst(f'hot-100-{rep}',inventory('hot',100))
            burst(f'multi-100-{rep}',inventory('hot',100,10))
        return
    if suite=='closeout':
        from closeout import execute
        return execute(d,inventory,take,timed_mix)
    if suite in ('final','tune'):
        for n in (10,50,100):
            for r in range(1,4 if suite=='final' else 2):wave(n,r)
        for r in range(1,4):
            take(f'pilot-20-{r}',inventory('accept',20))
        if suite=='tune':return
        for r in range(1,4):
            take(f'multi-100-{r}',inventory('hot',100,10))
        for r in range(1,4):
            jobs=inventory('accept',100)
            name=f'spread-100-{r}'
            first=take(name,jobs)
            if r!=3:continue
            # No lost response retries in measured initial waves. A bounded recovery wave
            # explicitly reuses the exact order, actor, token, and requestId.
            with (b.run/name/'raw.jtl').open(encoding='utf-8-sig') as f:
                retry=[jobs[int(x['seqNo'])] for x in csv.DictReader(f)
                       if x['outcome'] in ('limited','busy','unavailable','competing')]
            assert len(retry)+first['transactions']==100
            if retry:
                time.sleep(random.uniform(.35,.65))
                recovered=take('retry-once',retry)
                b.save('retry.json',dict(original=100,first=first['transactions'],retried=len(retry),
                               recovered=recovered['transactions'],total=first['transactions']+recovered['transactions']))
        return
    d.users(20,100)
    if suite=='resume':
        # First control/hot windows already completed. Keep this run separate.
        recovery(d,inventory,take)
        timed_mix(d,inventory,'accept',1)
        for rep in (2,3):
            for kind in ('control','hot','accept'):
                timed_mix(d,inventory,kind,rep)
        return
    if suite=='mix':
        for rep in range(1,4):
            for kind in ('control','hot','accept'):
                timed_mix(d,inventory,kind,rep)
        recovery(d,inventory,take)
        return
    if suite=='extend':
        for n in (100,200,500,1000):
            if n>int(b.env['A0_MAX']):break
            last=json.loads((b.run/'samples.jsonl').read_text().splitlines()[-1])
            if last['hostFree']<1900 or last['available']<850 or last['heap']>600 or last['swap']>200 or last['pressure']>0 or last['pswpout']>d.m.swapOrigin:
                b.log('stop expansion: headroom');break
            s=wave(n,1)
            b.fetch(d.read['path'],d.read['user'])
            if s.get('unavailable'):
                b.log('stop expansion: Redis unavailable',s['unavailable'])
                break
            if s['p95']>1000 or s['startSpread']>500 or s['maximum']>5000:
                b.log('stop expansion',s['p95'],s['startSpread'],s['maximum'])
                break
        return
    raise ValueError(suite)

def recovery(d,inventory,take):
    import http.client
    b=d.b
    jobs=inventory('hot',2)
    path=jobs[0]['path']
    def post(uid,key):
        c=http.client.HTTPConnection('127.0.0.1',8088,timeout=10)
        try:
            headers={'Content-Type':'application/json'}
            if uid:headers['Authorization']='Bearer '+b.tokens[uid]
            c.request('POST','/app-api/v1/'+path,json.dumps({'requestId':key}),headers)
            return json.loads(c.getresponse().read())
        finally:c.close()
    assert post(None,b.rid())['code']==20001
    assert post(d.owners[2],b.rid())['code']==20003
    # Seed only the isolated test users' pages. Include the two legal boundaries.
    c=b.Redis()
    try:
        for j in jobs:
            for limit in (1,10,50):
                assert c.call('SET',f"DISPATCH:RECOMMENDATIONS:{j['user']}:{limit}",'{}','EX','90')==b'+OK'
        s=take('recovery',jobs)
        assert s['transactions']==1
        for j in jobs:
            for limit in (1,10,50):
                assert c.call('TYPE',f"DISPATCH:RECOMMENDATIONS:{j['user']}:{limit}")==b'+none'
        assert c.call('TYPE',f"campus:accept:v1:{jobs[0]['order']}")==b'+none'
    finally:
        c.f.close()
        c.s.close()
    with (b.run/'recovery/raw.jtl').open(encoding='utf-8-sig') as f:
        winner=int(next(x['actor'] for x in csv.DictReader(f) if x['outcome']=='accepted'))
    job=next(j for j in jobs if j['user']==winner)
    query=f"""SELECT response_body FROM idempotent_record WHERE idempotent_key='RUNNER_ORDER:ACCEPT:{winner}:{job['order']}:{job['body']['requestId']}' AND process_status=1"""
    original=json.loads(b.sql(query))
    replay=post(winner,job['body']['requestId'])
    assert replay['code']==200 and replay['data']==original
    other=next(j['user'] for j in jobs if j['user']!=winner)
    assert post(other,job['body']['requestId'])['code']==10001
    assert b.fetch(d.read['path'],d.read['user'])['orderStatus']==0
    b.save('recovery/results.json',dict(unauthorized=20001,ordinaryUser=20003,winner=winner,
           replayEqual=True,differentUser=10001,cachedPagesEvicted=6,noLock=True,queryAfter=True))
