"""Offline only. Summarize first attempts, transaction boundaries and independent checks."""
import csv,json,re,sys,math,collections
from pathlib import Path
from report74 import js,write,dist,resources

base=Path(sys.argv[1])
dest=Path(sys.argv[2])
dest.mkdir(exist_ok=False,parents=True)
rounds,details,checks=[],[],[]
pooled=[]
overlap_groups=[]
selected=set(sys.argv[3:])
runs=sorted(root for root in base.glob('A3-queue-*') if not selected or root.name in selected)
if selected and {root.name for root in runs}!=selected:raise ValueError("Unknown campaign directory")
for root in runs:
    if not (root/'samples.jsonl').exists():continue
    cfg=js(root/'settings.json')
    assert (cfg['permits'],cfg['qps'],cfg['inflight'],cfg['batch'])==(8,150,128,True)
    assert (root/'snapshot.txt').read_text().split()[2]=='3942c102af2d2e19801ee2079f1782a4207b2ec95323b0ff849e40156b8da8f5'
    samples=[json.loads(s) for s in (root/'samples.jsonl').read_text().splitlines() if s]
    events=collections.defaultdict(list)
    for log in root.glob('spring-*.log'):
        for match in re.finditer(r'acceptQueue order=(\d+) depth=(\d+) nanos=(\d+) acquired=(true|false)',log.read_text(errors='replace')):
            oid,depth,ns,ok=match.groups()
            events[int(oid)].append((int(depth),int(ns)/1e6,ok=='true'))
    audit=root/'all-orders.tsv'
    if not audit.exists():audit=root/'aborted-audit.tsv'
    ok=audit.exists() and [l.split()[-1] for l in audit.read_text().splitlines() if '_mismatch' in l or l.startswith(('duplicate_user_requests','non_success_idempotency'))]==['0']*7
    checks.append(dict(run=root.name,waiters=cfg['maxWaiters'],waitMs=cfg['waitMs'],completed=(root/'all-orders.tsv').exists(),
               audit=ok,hostMin=min(x['hostFree'] for x in samples),guestMin=min(x['available'] for x in samples),
               swapPeak=max(x['swap'] for x in samples),deadlocks=samples[-1]['lock_deadlocks']-samples[0]['lock_deadlocks']))
    groups=collections.defaultdict(list)
    for file in sorted(root.glob('*/summary.json'),key=lambda p:js(p)['fromMs']):
        d=file.parent
        s=js(file)
        a,z=js(d/'start.json'),js(d/'end.json')
        verify=js(d/'verdict.json') if (d/'verdict.json').exists() else {}
        rs=[r for r in csv.DictReader((d/'raw.jtl').open(encoding='utf-8-sig')) if r['phase']=='main']
        orders={int(j['order']) for j in js(d/'plan.json')['jobs'] if j['kind'] in ('accept','hot')}
        waits=[x for o in orders for x in events[o]]
        timings=sorted(t for _,t,_ in waits)
        def pct(f):return round(timings[math.ceil(len(timings)*f)-1],2) if timings else None
        common=dict(run=root.name,waiters=cfg['maxWaiters'],waitMs=cfg['waitMs'],stage=d.name)
        counters=collections.Counter(x['outcome'] for x in rs)
        accepts=[r for r in rs if r['label'] in ('hot','accept')]
        wins=[r for r in accepts if r['outcome']=='accepted']
        def window(rows):
            return max(int(r['timeStamp'])+int(r['elapsed']) for r in rows)-min(int(r['timeStamp']) for r in rows) if rows else None
        start=min((int(r['timeStamp']) for r in accepts),default=None)
        starts=[int(r['timeStamp']) for r in accepts]
        events_http=[(int(r['timeStamp'])+offset,delta) for r in accepts for offset,delta in ((0,1),(max(1,int(r['elapsed'])),-1))]
        live=overlap=0
        for _,delta in sorted(events_http):
            live+=delta
            overlap=max(live,overlap)
        queries=[r for r in rs if r['label']=='detail']
        query_in_window=sum(int(r['timeStamp'])+int(r['elapsed'])<=s['toMs'] and r['outcome']=='read' for r in queries)
        assert len(set(r['actor'] for r in accepts))==len(accepts),d
        last=max((int(r['timeStamp'])+int(r['elapsed']) for r in wins),default=None)
        for k,cohort in [('accept',accepts),('winner',wins),('detail',[r for r in rs if r['label']=='detail']),('pay',[r for r in rs if r['label']=='pay'])]:
            if cohort:details.append(dict(**common,role=k,**dist([int(x['elapsed']) for x in cohort])))
        if d.name.startswith('overlay-'):
            # A fixed segment after the scheduled burst and the actual request interval overlap.
            for role in ('detail','pay'):
                role_rows=[r for r in rs if r['label']==role]
                fixed=[r for r in role_rows if 5000<=int(r['planned'])-s['fromMs']<11000]
                cohorts=[('planned_5_to_11s',fixed)]
                if accepts:
                    finish=max(int(r['timeStamp'])+int(r['elapsed']) for r in accepts)
                    cohorts.append(('overlap_http',[r for r in role_rows if int(r['timeStamp'])<finish
                                     and int(r['timeStamp'])+int(r['elapsed'])>start]))
                for interval,sub in cohorts:
                    overlap_groups.append(dict(**common,interval=interval,role=role,
                       **dist([int(r['elapsed']) for r in sub]),
                       paymentsMs=' '.join(r['elapsed'] for r in sub) if role=='pay' else ''))
        m=resources(a,z,[x for x in samples if s['fromMs']<=x['t']*1000<s['toMs']])
        rounds.append(dict(**common,**verify,requests=len(accepts),ordersOffered=len(orders),
            **{k:counters[k] for k in ('accepted','reject','competing','busy','limited','full','expired','unavailable','system','read','paid')},
            acceptOverlap=overlap,acceptStartSpanMs=max(starts)-min(starts) if starts else None,
            queryCompleted=query_in_window,queryQps=round(query_in_window/s['seconds'],3) if queries else None,
            acceptWallMs=window(accepts),lastWinMs=last-start if last else None,acceptTPS=round(len(wins)/s['seconds'],3),
            waitCount=z['waitCount']-a['waitCount'],waitSamples=len(waits),depth=max((x[0] for x in waits),default=0),
            waitMaxMs=round(max(timings),3) if timings else None,
            waitOver3s=sum(t>3000 for t in timings),waitOver5s=sum(t>5000 for t in timings),
            waitP50=pct(.5),waitP95=pct(.95),waitP99=pct(.99),winnerMs=' '.join(x['elapsed'] for x in wins),**m))
        assert len(rs)==s['n'] and len(accepts)==verify.get('participants'),d
        assert m['txBegin']==m['txCommit']+m['txRollback'],d
        assert len(waits)==z['waitCount']-a['waitCount'],d
        assert len(wins)==len({x['oid'] for x in wins})==m['txCommit'],d
        assert z['depth']==0 and z['permits']==8 and z['unlockFailed']==0 and verify.get('ok'),d
        groups[re.sub(r'-[0-9]+$','',d.name)].append((rounds[-1],rs,timings,s['seconds']))
    for name,records in groups.items():
        rr=[r[0] for r in records]
        jobs=[job for _,rs,_,_ in records for job in rs]
        timings=sorted(t for _,_,values,_ in records for t in values)
        seconds=sum(r[3] for r in records)
        def ms(cohort):
            values=[int(r['elapsed']) for r in cohort]
            if not values:return {}
            return dict(**dist(values),p50=sorted(values)[(len(values)-1)//2])
        def total(key):return sum(r[key] for r in rr)
        def peak(key):return max((r[key] for r in rr if key in r),default=None)
        pooled.append(dict(run=root.name,waiters=cfg['maxWaiters'],waitMs=cfg['waitMs'],scenario=name,rounds=len(rr),
            **{k:total(k) for k in ('requests','ordersOffered','accepted','reject','competing','busy','limited','full','expired','unavailable','system','read','paid','txBegin','txRollback','txCommit','waitCount','poolTimeouts','Innodb_row_lock_waits','Innodb_row_lock_time','redisOps','sqlTotal')},
            seconds=round(seconds,3),TPS=round(total('accepted')/seconds,3),
            pctSold=round(100*total('accepted')/total('ordersOffered'),2) if total('ordersOffered') else None,
            waitP50=pct(.5),waitP95=pct(.95),waitP99=pct(.99),peakDepth=peak('depth'),
            waitMaxMs=round(max(timings),3) if timings else None,
            waitOver3s=total('waitOver3s'),waitOver5s=total('waitOver5s'),
            **{k:peak(k) for k in ('activePeak','pendingPeak','busyPeak','threadsPeak')},
            **{role+'_'+k:v for role,cohort in [
              ('http',[r for r in jobs if r['label'] in ('hot','accept')]),
              ('winner',[r for r in jobs if r['outcome']=='accepted']),
              ('denial',[r for r in jobs if r['outcome'] in ('busy','competing','reject','limited','full','expired')]),
              ('query',[r for r in jobs if r['label']=='detail']),
              ('payment',[r for r in jobs if r['label']=='pay'])] for k,v in ms(cohort).items()}))
write(dest/'overlap.csv',overlap_groups)
write(dest/'pooled.csv',pooled)
write(dest/'checks.csv',checks)
write(dest/'rounds.csv',rounds)
write(dest/'latencies.csv',details)
print('runs',len(checks),'verified windows',len(rounds))

