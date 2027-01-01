"""Read explicit, immutable Phase 7.4 runs. Do not mix campaigns or retry samples."""
import argparse, csv, json, math, statistics
from pathlib import Path

def js(p):
    return json.loads(p.read_text(encoding='utf-8-sig'))

def write(path, data):
    if not data:return
    with path.open('x', newline='', encoding='utf-8-sig') as f:
        w=csv.DictWriter(f,fieldnames=list(dict.fromkeys(k for r in data for k in r)))
        w.writeheader()
        w.writerows(data)

def dist(values):
    values=sorted(values)
    if not values:return dict(n=0)
    return dict(n=len(values),avg=round(statistics.mean(values),3),
        p95=values[math.ceil(.95*len(values))-1],p99=values[math.ceil(.99*len(values))-1],maximum=values[-1])

def diff(a,b,k):
    return round(b[k]-a[k],6)

def resources(first,last,items):
    def delta(k):return diff(first,last,k)
    def ratio(num,den):return round(1000*delta(num)/delta(den),3) if delta(den)>0 else None
    r={k:delta(k) for k in ['txBegin','txCommit','txRollback','borrows','poolTimeouts','redisOps',
        'Com_select','Com_insert','Com_update','Com_delete','Innodb_row_lock_waits','Innodb_row_lock_time']}
    r['sqlTotal']=sum(v for k,v in r.items() if k.startswith('Com_'))
    r['acquireMs']=ratio('borrowSec','borrows')
    r['samples']=len(items)
    if not items:return r
    for k in ('active','pending','busy','threads','heap','pagesIn','appRSS','jmRSS','sshRSS','dbMiB','redisMiB','swap'):
        r[k+'Peak']=max(i.get(k,0) for i in items)
    for k in ('hostFree','available','idle'):
        r[k+'Min']=min(i[k] for i in items)
    for k in ('ping','sqlPingMs','sshEchoMs'):
        vs=[i[k] for i in items if k in i]
        if vs:r[k+'Mean']=round(statistics.mean(vs),3)
    if len(items)>1:
        a,b=items[0],items[-1]
        dt=diff(a,b,'t')
        for key in ('appSec','sshSec','jmSec'):
            r[key+'CPUcores']=round(diff(a,b,key)/dt,3)
        for key,idle,total in [('host','idleCPU','total'),('guest','vmIdle','vmTotal')]:
            if diff(a,b,total)>0:r[key+'BusyPct']=round(100*(1-diff(a,b,idle)/diff(a,b,total)),2)
        if diff(a,b,'vmTime')>0:
            for k in ('db','redis'):
                r[k+'CPUcores']=round(diff(a,b,k+'usage_usec')/1e6/diff(a,b,'vmTime'),3)
                r[k+'Throttled']=diff(a,b,k+'nr_throttled')
        r['gcMs']=round(1000*diff(a,b,'gcSec'),3)
        if diff(a,b,'httpCount')>0:r['detailMsPerHTTP']=round(1000*diff(a,b,'detailSec')/diff(a,b,'httpCount'),3)
    return r

def generate(runs,out):
    out.mkdir(parents=True,exist_ok=False)
    stages,groups,metrics,checks,pooled=[],[],[],[],{}
    windows=[]
    steady=[]
    snapshots=set()
    for folder in runs:
        arm=folder.name.split('-')[0]
        snapshots.add((folder/'snapshot.txt').read_text().split()[-1])
        samples=[json.loads(s) for s in (folder/'samples.jsonl').read_text().splitlines()]
        for file in sorted(folder.glob('*/summary.json'),key=lambda p:js(p)['fromMs']):
            d=file.parent
            s=js(file)
            a,b=s['fromMs'],s['toMs']
            plan=js(d/'plan.json')
            key=dict(arm=arm,stage=d.name)
            with (d/'raw.jtl').open(encoding='utf-8-sig') as src:
                raw=list(csv.DictReader(src))
            rows=[r for r in raw if r['phase']=='main']
            assert len(rows)==s['n']
            selected=[i for i in samples if a<=i['t']*1000<b]
            stats=resources(js(d/'start.json'),js(d/'end.json'),selected)
            metrics.append(dict(**key,**stats))
            if s['warm'] and len(selected)>1:
                head,tail=selected[0],selected[-1]
                sub=dict(**key,coveredSeconds=round(tail['t']-head['t'],3))
                for field in ('txBegin','txCommit','txRollback','Com_select','Com_insert','Com_update',
                              'Innodb_row_lock_waits','Innodb_row_lock_time','total_commands_processed','borrows',
                              'borrowSec','outbox','lock_deadlocks','lock_timeouts'):
                    sub[field]=diff(head,tail,field)
                steady.append(sub)
            if d.name.startswith('overlay-'):
                for tag,start,stop in [('all',0,20000),('pre',0,5000),('wave',5000,10000),('post',10000,20000)]:
                    reads=[r for r in raw if r['label']=='detail']
                    active=[r for r in reads if start<=int(r['timeStamp'])-a<stop]
                    completed=sum(r['responseCode'].isdigit() and int(r['timeStamp'])+int(r['elapsed'])-a<stop for r in active)
                    byFinish=sum(r['responseCode'].isdigit() and start<=int(r['timeStamp'])+int(r['elapsed'])-a<stop for r in reads)
                    running=sum(start<=int(r['timeStamp'])-a<stop and r['success']!='true' for r in reads)
                    times=[int(r['timeStamp'])-int(r['planned']) for r in active]
                    windows.append(dict(**key,window=tag,planned=plan['rps']*(stop-start)//1000,completed=completed,
                        completedQPS=1000*completed/(stop-start),byFinishQPS=1000*byFinish/(stop-start),
                        errors=running,lagP95=dist(times).get('p95'),
                        **dist([int(r['elapsed']) for r in active])))
            if d.name.startswith('HTTP05-') or d.name.startswith('overlay-'):
                assert stats['txBegin']==sum(r['label'] in ('hot','accept') for r in rows)
                assert stats['txCommit']==sum(r['outcome']=='accepted' for r in rows)
                assert stats['txRollback']==sum(r['outcome']=='reject' for r in rows)
            for outcome in sorted({r['outcome'] for r in rows}):
                part=[r for r in rows if r['outcome']==outcome]
                times=[int(r['timeStamp']) for r in part]
                group=dict(**key,outcome=outcome,firstMs=min(times)-a,spreadMs=max(times)-min(times),
                           **dist([int(r['elapsed']) for r in part]))
                groups.append(group)
            planned=len(plan['jobs']) if plan['finite'] else s['scheduled'] or ''
            stages.append(dict(**key,planned=planned,**s))
            success=js(d/'verdict.json') if (d/'verdict.json').exists() else {}
            if plan['finite'] or any(r['label']!='detail' for r in rows):
                assert success.get('ok')
                failed=(d/'failed.tsv').read_text().splitlines() if (d/'failed.tsv').exists() else []
                assert len(failed)==s.get('deadlocks',0)
                checks.append(dict(**key,**success,failedVerified=len(failed)))
            if d.name.startswith(('HTTP03-','HTTP05-')):
                n=s['workers']
                x=pooled.setdefault((arm,n),dict(arm=arm,nClients=n,rounds=0,sent=0,transactions=0,errors=0,
                    deadlocks=0,rejected=0,seconds=0,allMs=[],acceptMs=[],rejectMs=[]))
                x['rounds']+=1
                for k in ['sent','transactions','errors','deadlocks','rejected','seconds']:x[k]+=s.get(k,0)
                for r in rows:
                    x['allMs'].append(int(r['elapsed']))
                    if r['outcome']=='accepted':x['acceptMs'].append(int(r['elapsed']))
                    if r['outcome']=='reject':x['rejectMs'].append(int(r['elapsed']))
    assert len(snapshots)==1
    for x in pooled.values():
        x['effectiveTPS']=round(x['transactions']/x['seconds'],3)
        x['errorPct']=round(100*x['errors']/x['sent'],3)
        x['otherErrors']=x['errors']-x['deadlocks']
        for k in ['allMs','acceptMs','rejectMs']:
            for field,value in dist(x.pop(k)).items():x[k+field]=value
    for name,data in [('stages',stages),('outcomes',groups),('resources',metrics),('checks',checks),('pooled',pooled.values()),('overlay',windows),('steady',steady)]:
        write(out/(name+'.csv'),data)
    (out/'sources.txt').write_text('\n'.join(map(str,runs))+'\n'+snapshots.pop(),encoding='utf8')

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('out',type=Path)
    p.add_argument('runs',type=Path,nargs='+')
    args=p.parse_args()
    generate(args.runs,args.out)
