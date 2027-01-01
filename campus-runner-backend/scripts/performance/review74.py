"""Offline evidence review. python -B scripts/performance/review74.py <archive73 or Hot74 path>"""
import csv,json,statistics,sys
from pathlib import Path

def review(folder):
    s=json.loads((folder/'summary.json').read_text())
    with (folder/'raw.jtl').open(encoding='utf-8-sig') as f:
        main=[r for r in csv.DictReader(f) if r['phase']=='main']
    assert len(main)==s['n'] and all(r['success']=='true' for r in main)
    samples=[r for r in map(json.loads,(folder.parent/'samples.jsonl').read_text().splitlines())
             if s['fromMs']<=r['t']*1000<s['toMs']]
    def mean(rows,k):return round(statistics.mean(float(r[k]) for r in rows),3)
    a,z=samples[0],samples[-1]
    def delta(k):return z[k]-a[k]
    def per(k,n):return round(1000*delta(k)/delta(n),3) if delta(n) else None
    return dict(run=folder.parent.name,stage=folder.name,workers=s['workers'],warm=s['warm'],seconds=s['seconds'],
        threads=len(set(r['threadName'] for r in main)),n=len(main),elapsed=mean(main,'elapsed'),
        latency=mean(main,'Latency'),connect=mean(main,'Connect'),nonzeroConnect=sum(int(r['Connect'])>0 for r in main),
        responseBytes=sorted(set(int(r['bytes']) for r in main)),p95=s['p95'],samples=len(samples),
        serverRequests=delta('httpCount'),serverDetailMs=per('detailSec','httpCount'),
        acquireMs=per('borrowSec','borrows'),maxPending=max(r['pending'] for r in samples),
        redisPingMs=mean(samples,'ping'),gcMs=round(1000*delta('gcSec'),3),
        hostFreeMin=min(r['hostFree'] for r in samples),guestFreeMin=min(r['available'] for r in samples))

if __name__=='__main__':
    for p in sorted(Path(sys.argv[1]).rglob('HTTP01-*/summary.json')):
        if p.parent.name in ('HTTP01-A-1','HTTP01-A-10','HTTP01-1','HTTP01-10','HTTP01-1-repeat'):
            print(json.dumps(review(p.parent)))
