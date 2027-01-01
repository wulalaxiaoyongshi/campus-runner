"""Final paired 8/12 acceptance on the two remaining independent Redis DBs."""
import concurrent.futures as futures
import csv, http.client, json, random, time
from verify import check, totals
from phase74 import boundary

def send(b, job):
    c=http.client.HTTPConnection('127.0.0.1',8088,timeout=12)
    t=time.time_ns()//1000000
    try:
        c.request('POST','/app-api/v1/'+job['path'],json.dumps(job['body']),
                  {'Content-Type':'application/json','Authorization':'Bearer '+b.tokens[job['user']]})
        r=c.getresponse()
        data=json.loads(r.read())
        code=int(data['code'])
        outcome={48001:'competing',48002:'limited',48003:'busy',48004:'unavailable',
                 48005:'unknown',48006:'session'}.get(code,'system')
        if code==200 and data.get('success') and int(data['data']['runnerId'])==job['user'] and int(data['data']['orderId'])==job['order'] and [data['data'][k] for k in ('orderStatus','payStatus','fundStatus')]==[2,1,1]:
            outcome='accepted'
        if code==10001 and '其他跑腿员' in str(data):outcome='reject'
        return dict(timeStamp=t,elapsed=time.time_ns()//1000000-t,responseCode=r.status,
                    biz=code,outcome=outcome,actor=job['user'],label=job['kind'],oid=job['order'])
    except Exception as exc:
        return dict(timeStamp=t,elapsed=time.time_ns()//1000000-t,outcome='unknown',
                    actor=job['user'],label=job['kind'],oid=job['order'],error=type(exc).__name__)
    finally:c.close()

def stage(d,name,jobs,action):
    b=d.b
    d.m.guard()
    d.m.tag=name
    (b.run/name).mkdir()
    d.before=totals(b,d.runners)
    b.save(name+'/plan.json',dict(jobs=jobs))
    boundary(b,name,'start')
    rows=action()
    b.save(name+'/attempts.json',rows)
    boundary(b,name,'end')
    check(d,name,jobs,rows)
    d.m.tag='prepare'
    d.m.guard()
    return rows

def signal(d,flag):
    p=d.b.run
    (p/(flag+'.request')).touch(exist_ok=False)
    for _ in range(450):
        if (p/(flag+'.ready')).exists():return
        d.m.guard()
        time.sleep(.1)
    raise RuntimeError('signal timeout '+flag)

def redis_counts(b):
    c=b.Redis()
    try:
        return {k:int(v.split(',')[0].split('=')[1]) for key in c.call('INFO','commandstats').decode().splitlines()
                if key.startswith('cmdstat_') for k,v in [key.split(':',1)] if k in ('cmdstat_del','cmdstat_keys')}
    finally:c.f.close();c.s.close()

def paired(d,inventory,flag):
    # Same number of active rows, pages and one authorized requester per order.
    b=d.b
    signal(d,flag)
    jobs=inventory('hot',20)
    c=b.Redis()
    try:
        for j in jobs:
            assert c.call('SET',f"DISPATCH:RECOMMENDATIONS:{j['user']}:10",'{}','EX','120')==b'+OK'
    finally:c.f.close();c.s.close()
    name='recommend-'+flag
    start=redis_counts(b)
    rows=stage(d,name,jobs,lambda:[send(b,jobs[0])])
    end=redis_counts(b)
    assert rows[0]['outcome']=='accepted'
    sql=[json.loads((b.run/name/(k+'.json')).read_text())['Com_update'] for k in ['start','end']]
    b.save(name+'/paired.json',dict(updates=sql[1]-sql[0],**{k:end[k]-start.get(k,0) for k in end}))
    c=b.Redis()
    try:
        for j in jobs:assert c.call('TYPE',f"DISPATCH:RECOMMENDATIONS:{j['user']}:10")==b'+none'
    finally:c.f.close();c.s.close()

def retry(d,jobs):
    b=d.b
    with (b.run/'spread-100-1/raw.jtl').open(encoding='utf-8-sig') as f:
        rows=[r for r in csv.DictReader(f) if r['phase']=='main']
    todo=[jobs[int(r['seqNo'])] for r in rows if r['outcome'] in ('competing','busy') and r['biz'] in ('48001','48003')]
    start=min(int(r['timeStamp']) for r in rows)
    first=sum(r['outcome']=='accepted' for r in rows)
    assert len(todo)+first==100
    def one(j):
        # Start one delayed attempt per eligible actor. No loops or synchronized barrier.
        delay=random.uniform(1.1,3.1)
        time.sleep(delay)
        d.m.guard()
        return dict(send(b,j),delayMs=round(delay*1000))
    with futures.ThreadPoolExecutor(max_workers=100) as pool:
        replies=stage(d,'retry-client',todo,lambda:list(pool.map(one,todo)))
    last=max(r['timeStamp']+r['elapsed'] for r in replies)
    recovered=sum(r['outcome']=='accepted' for r in replies)
    b.save('retry.json',dict(first=first,extra=len(todo),recovered=recovered,total=first+recovered,
           totalMs=last-start,firstMs=max(int(r['timeStamp'])+int(r['elapsed']) for r in rows)-start,
           retryMs=last-min(r['timeStamp'] for r in replies),outcomes={k:sum(r['outcome']==k for r in replies)
           for k in sorted(set(r['outcome'] for r in replies))}))
    assert all(r['outcome'] in ('accepted','busy','limited','competing') for r in replies)

def fault(d,inventory):
    b=d.b
    jobs=inventory('accept',1)
    signal(d,'cut')
    try:
        first=stage(d,'pilot-fault',jobs,lambda:[send(b,jobs[0])])[0]
        assert first['biz']==48004 and b.fetch(d.read['path'],d.read['user'])['orderStatus']==0
    finally:signal(d,'reconnect')
    time.sleep(8)
    last=stage(d,'pilot-recovered',jobs,lambda:[send(b,jobs[0])])[0]
    assert last['outcome']=='accepted'
    assert b.fetch(d.read['path'],d.read['user'])['orderStatus']==0

def execute(d,inventory,take,timed_mix):
    b=d.b
    d.users(20,100)
    # Warm up using an independent, verified full accept. No drop of failed requests.
    warm=take('warmup',inventory('hot',2))
    assert warm['transactions']==1 and not warm['unavailable']
    def healthy(s):
        assert not s['errors'] and not s['unavailable'] and s['maximum']<8000
        d.m.guard()
    for r in range(1,4):
        s=take('hot-100-'+str(r),inventory('hot',100))
        assert s['transactions']==1
        healthy(s)
    healthy(take('multi-100-1',inventory('hot',100,10)))
    jobs=inventory('accept',100)
    healthy(take('spread-100-1',jobs))
    retry(d,jobs)
    for flag in ['legacy','batch']:
        time.sleep(1.1)
        paired(d,inventory,flag)
    healthy(timed_mix(d,inventory,'control',1))
    for rep in range(1,4):
        for kind in ('hot','accept'):
            healthy(timed_mix(d,inventory,kind,rep))
    fault(d,inventory)
