"""Offline. Preserve the original failed HTTP response even when MySQL later commits."""
import argparse,csv,json,statistics,collections,math
from pathlib import Path
from report74 import resources,dist,write,js
p=argparse.ArgumentParser()
p.add_argument("root",type=Path)
p.add_argument("dest",type=Path)
a=p.parse_args()
a.dest.mkdir(exist_ok=False,parents=True)
rounds,classes,metrics,overview,results,windows=[],[],[],[],[],[]
snapshots=set()
def describe(rows):
    cnt=collections.Counter(x['outcome'] for x in rows)
    return dict(**dist([int(x['elapsed']) for x in rows]),
                systemOrDependencyPct=round(100*sum(x['success']!='true' or x['outcome'] in ('system','unavailable') for x in rows)/len(rows),4),
                **{k:cnt[k] for k in ('accepted','reject','competing','busy','limited','unavailable','system','paid','read')})
def peak(rows):
    events=[]
    for x in rows:
        start=int(x['timeStamp'])
        events.extend([(start,1),(start+max(1,int(x['elapsed'])),-1)])
    high=live=0
    for t,delta in sorted(events):
        live+=delta
        high=max(high,live)
    return high

for root in sorted(a.root.glob('A[0-3]-*/')):
    if not (root/'settings.json').exists() or not (root/'samples.jsonl').exists():continue
    samples=[json.loads(x) for x in (root/'samples.jsonl').read_text().splitlines() if x.strip()]
    if not samples:continue
    config=js(root/'settings.json')
    config['batch']=(root/'batch.txt').is_file() and (root/'batch.txt').read_text().strip()=='true'
    run=root.name
    snapshots.add((root/'snapshot.txt').read_text().split()[-1])
    groups=collections.defaultdict(list)
    sums=collections.defaultdict(float)
    checks=(root/'all-orders.tsv')
    checked=False
    if checks.exists():
        issues=[x.split()[-1] for x in checks.read_text().splitlines() if '_mismatch' in x or x.startswith(('duplicate_user_requests','non_success_idempotency'))]
        checked=issues==['0']*7
    overview.append(dict(run=run,**config,allChecks=checked,freeHost=min(x['hostFree'] for x in samples),
        freeVM=min(x['available'] for x in samples),swapPeak=max(x['swap'] for x in samples),
        jmeterMiB=max(x['jmRSS'] for x in samples),pending=max(x['pending'] for x in samples),
        deadlocks=samples[-1]['lock_deadlocks']-samples[0]['lock_deadlocks'],
        waitTimeouts=samples[-1]['lock_timeouts']-samples[0]['lock_timeouts']))
    for file in sorted(root.glob('*/summary.json'),key=lambda f:js(f)['fromMs']):
        d=file.parent
        name=d.name
        tag=name.rsplit('-',1)[0] if name[-1].isdigit() else name
        common=dict(run=run,stage=name)
        s=js(file)
        rows=[x for x in csv.DictReader((d/'raw.jtl').open(encoding='utf-8-sig')) if x['phase']=='main']
        assert len(rows)==s['n']
        start,end=js(d/'start.json'),js(d/'end.json')
        samplesWin=[x for x in samples if s['fromMs']<=x['t']*1000<s['toMs']]
        m=resources(start,end,samplesWin)
        for k in ('qps','inflight','parameter','permits','circuit','redis','competing'):
            key='blocked_'+k
            m[key]=end.get(key,0)-start.get(key,0)
        m['availablePermits']=end.get('permits')
        m['unlockErrors']=end.get('unlockFailed',0)-start.get('unlockFailed',0)
        if name.startswith('overlay') and len(samplesWin)>1:
            left,right=samplesWin[0],samplesWin[-1]
            for k in ('Com_select','Com_insert','Com_update','total_commands_processed','Innodb_row_lock_waits','Innodb_row_lock_time','borrows','borrowSec'):
                m['steady_'+k]=right[k]-left[k]
        metrics.append(dict(**common,**m))
        verdict=js(d/'verdict.json') if (d/'verdict.json').exists() else {}
        starts=[int(x['timeStamp']) for x in rows if x['label'] in ('accept','hot')]
        win=[x for x in rows if x['outcome']=='accepted']
        outcome=describe(rows)
        if name.startswith('overlay'):
            for role in ('detail','pay','accept','hot'):
                cohort=[x for x in rows if x['label']==role]
                if not cohort:continue
                completed=sum(int(x['timeStamp'])+int(x['elapsed'])<=s['toMs'] and x['responseCode'].isdigit() for x in cohort)
                windows.append(dict(**common,role=role,sql=verdict.get('ok',False),
                    finishedInWindow=completed,cohortQPS=completed/s['seconds'],**describe(cohort)))
        if verdict.get('ok'):
            assert outcome['system']==0 and len(win)==m['txCommit']
            assert len(win)==len({x['oid'] for x in win})
            if name.startswith('hot-'): assert len(win)==1
            if name.startswith('overlay') and not win:assert 'control' in name or outcome['busy']+outcome['limited']>0
            assert m['txBegin']==m['txCommit']+m['txRollback']
            if 'permits' in end: assert end['permits']==config['permits']
        rounds.append(dict(**common,**outcome,**verdict,peakApprox=peak(rows),startSpan=max(starts)-min(starts) if starts else '',
                first100ms=sum(t<min(starts)+100 for t in starts),responses=s['responses'],seconds=s['seconds'],tps=s['tps'],
                tx=m['txBegin'],active=m.get('activePeak'),pending=m.get('pendingPeak'),waits=m['Innodb_row_lock_waits'],
                lockMs=m['Innodb_row_lock_time'],winnerMs=','.join(x['elapsed'] for x in win)))
        for k in sorted(set(x['outcome'] for x in rows)):
            part=[x for x in rows if x['outcome']==k]
            classes.append(dict(**common,outcome=k,**describe(part)))
        groups[tag].extend(rows)
        sums[tag]+=s['seconds']
    for tag,rows in groups.items():
        r=[m for m in metrics if m['run']==run and (m['stage']==tag or m['stage'].rsplit('-',1)[0]==tag)]
        summary={k:sum(x[k] for x in r) for k in ('txBegin','txCommit','txRollback','borrows','Innodb_row_lock_waits','Innodb_row_lock_time','sqlTotal','redisOps','poolTimeouts','blocked_qps','blocked_inflight','blocked_permits','blocked_redis','unlockErrors')}
        summary['borrowMs']=round(sum((x['acquireMs'] or 0)*x['borrows'] for x in r)/max(1,summary['borrows']),3)
        for k in ('activePeak','pendingPeak'):
            summary[k]=max((x[k] for x in r if k in x),default='')
        extras={}
        for k in ('accepted','competing','reject','read','paid','busy','limited','unavailable'):
            for col,value in dist([int(x['elapsed']) for x in rows if x['outcome']==k]).items():
                extras[k+'_'+col]=value
        rate=sum(x['outcome']=='accepted' for x in rows)/sums[tag]
        results.append(dict(run=run,stage=tag,rounds=len(r),acceptTPS=round(rate,3),**describe(rows),**summary,**extras))
assert len(snapshots)==1
write(a.dest/'windows.csv',windows)
for name,data in [('groups',results),('batches',rounds),('resources',metrics),('outcomes',classes),('runs',overview)]:
    write(a.dest/(name+'.csv'),data)
print(len(overview),'runs',len(rounds),'batches',sum(x['n'] for x in rounds),'samples',sum(x.get('ok',False) for x in rounds),'SQL passes')
