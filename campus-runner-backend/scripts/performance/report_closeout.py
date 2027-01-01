"""Offline closeout. Keep partial runs, post-window SQL and injected faults separate."""
import csv,json,statistics,sys
from collections import Counter
from pathlib import Path
from report74 import dist,js,resources,write

base,out=map(Path,sys.argv[1:3])
out.mkdir(exist_ok=False)
def write_stats(rows):
    return dict(**dist([int(x['elapsed']) for x in rows]),**dict(Counter(x['outcome'] for x in rows)))
summary=[]
extra=[]
for root in sorted(base.glob('A3-closeout-*')):
    if not (root/'samples.jsonl').exists():continue
    meta=js(root/'settings.json')
    samples=[json.loads(line) for line in (root/'samples.jsonl').read_text().splitlines() if line]
    categories={}
    for stage in sorted(x for x in root.iterdir() if x.is_dir()):
        if not (stage/'verdict.json').exists():continue
        ok=js(stage/'verdict.json')['ok']
        tag=stage.name
        if (stage/'attempts.json').exists():
            rows=js(stage/'attempts.json')
            a,b=[js(stage/(k+'.json')) for k in ('start','end')]
            res=resources(a,b,[])
            if (stage/'paired.json').exists(): res.update(js(stage/'paired.json'))
            if (root/'retry.json').exists() and tag=='retry-client':
                res.update({k:v for k,v in js(root/'retry.json').items() if k!='outcomes'})
            extra.append(dict(run=root.name,permits=meta['permits'],stage=tag,sql=ok,**write_stats(rows),**res))
            continue
        if tag=='warmup':continue
        j=js(stage/'summary.json')
        with (stage/'raw.jtl').open(encoding='utf-8-sig') as f:
            rows=[r for r in csv.DictReader(f) if r['phase']=='main']
        if tag.startswith('overlay-'):assert len([r for r in rows if r['label']=='pay'])==5
        name=tag.rsplit('-',1)[0]
        rec=categories.setdefault(name,dict(rows=[],n=0,duration=0,checks=0,tx=0,waits=0,pending=[],acquires=0,borrowSec=0,redis=0))
        rec['rows'].extend(rows)
        rec['n']+=1
        rec['checks']+=int(ok)
        rec['duration']+=j['seconds']
        a,b=[js(stage/(k+'.json')) for k in ('start','end')]
        rec['tx']+=b['txBegin']-a['txBegin']
        rec['waits']+=b['Innodb_row_lock_waits']-a['Innodb_row_lock_waits']
        rec['acquires']+=b['borrows']-a['borrows']
        rec['borrowSec']+=b['borrowSec']-a['borrowSec']
        rec['redis']+=b.get('blocked_redis',0)-a.get('blocked_redis',0)
        rec['pending'].extend(x['pending'] for x in samples if x['tag']==tag)
    for name,c in categories.items():
        rows=c['rows']
        accepted=[r for r in rows if r['outcome']=='accepted']
        cohort=lambda label:[r for r in rows if r['label'] in label]
        stats=dict(run=root.name,permits=meta['permits'],scenario=name,rounds=c['n'],sqlPasses=c['checks'],
                seconds=round(c['duration'],3),acceptTPS=round(len(accepted)/c['duration'],3),tx=c['tx'],
                waits=c['waits'],pending=max(c['pending'],default=None),redisErrors=c['redis'],
                borrowMs=round(1000*c['borrowSec']/max(1,c['acquires']),3),**write_stats(rows))
        for prefix,subset in [('win',accepted),('trade',cohort(['accept','hot'])),('query',cohort(['detail'])),('pay',cohort(['pay']))]:
            stats.update({prefix+'_'+k:v for k,v in dist([int(x['elapsed']) for x in subset]).items()})
        summary.append(stats)
write(out/'comparison.csv',summary)
write(out/'extra.csv',extra)
print(len(summary),'scenario groups',len(extra),'auxiliary stages')
