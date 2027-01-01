"""Check current archived cohorts. Never reclassify a failed sample as success."""
import csv, json, sys
from collections import Counter
from pathlib import Path
from report74 import js,write

base=Path(sys.argv[1])
def rows(d):
    with (d/'raw.jtl').open(encoding='utf-8-sig') as f:
        return [r for r in csv.DictReader(f) if r['phase']=='main']
def codes(rs):return Counter(r['outcome'] for r in rs)
def attempts(d):return js(d/'attempts.json')
def verify(run):
    cfg=js(run/'settings.json')
    slots=cfg['permits']
    assert slots in (8,12) and cfg['batch'] and cfg['arm']=='A3'
    assert (run/'snapshot.txt').read_text().split()[2]=='3942c102af2d2e19801ee2079f1782a4207b2ec95323b0ff849e40156b8da8f5'
    all_checks=(run/'all-orders.tsv').read_text().splitlines()
    assert [x.split()[-1] for x in all_checks if '_mismatch' in x or x.startswith(('duplicate_user_requests','non_success_idempotency'))]==['0']*7
    stage_count=participants=verified=0
    denials=Counter()
    for file in run.glob('*/verdict.json'):
        d=file.parent
        stage_count+=1
        v=js(file)
        assert v['ok'],d.name
        participants+=v['participants']
        verified+=v['orders']
        s,e=js(d/'start.json'),js(d/'end.json')
        assert s['permits']==e['permits']==slots and e['unlockFailed']==0
        tx=e['txBegin']-s['txBegin']
        assert e['txCommit']-s['txCommit']==tx and e['txRollback']==s['txRollback']
        assert e['poolTimeouts']==s['poolTimeouts']
        replies=attempts(d) if (d/'attempts.json').exists() else rows(d)
        if d.name=='pilot-fault':
            assert tx==0 and [int(x['biz']) for x in replies]==[48004]
            continue
        assert tx==codes(replies)['accepted']
        assert not set(codes(replies)).difference({'accepted','competing','limited','busy','read','paid','reject'})
        if (d/'raw.jtl').exists() and d.name!='warmup':denials.update(codes(replies))
        if d.name.startswith('overlay-'):
            assert codes(replies)['paid']==5 and codes(replies)['read']==200
        if d.name.startswith(('hot-100-','overlay-hot-')):
            assert sum(x['label']=='hot' for x in replies)==100 and tx==1
    assert stage_count==18,stage_count
    for prefix in ('hot-100','overlay-hot','overlay-accept'):
        for r in (1,2,3):assert (run/f'{prefix}-{r}/verdict.json').exists()
    assert attempts(run/'pilot-recovered')[0]['biz']==200
    assert js(run/'pilot-fault/plan.json')==js(run/'pilot-recovered/plan.json')
    first=run/'spread-100-1'
    original=js(first/'plan.json')['jobs']
    elig=[original[int(x['seqNo'])] for x in rows(first) if int(x['biz']) in (48001,48003)]
    second=js(run/'retry-client/plan.json')['jobs']
    assert elig==second and len(second)==len({x['user'] for x in second})
    accepted={int(x['actor']) for x in rows(first) if x['outcome']=='accepted'}
    rescued={x['actor'] for x in attempts(run/'retry-client') if x['outcome']=='accepted'}
    assert not (accepted & rescued) and js(run/'retry.json')['total']==len(accepted|rescued)
    return dict(run=run.name,permits=slots,stages=stage_count,orderChecks=verified,participantChecks=participants,
                retried=len(second),recovered=len(rescued),firstPassSamples=sum(denials.values()),**denials)

write(Path(sys.argv[2]),[verify(d) for d in sorted(base.glob('A3-closeout-*')) if (d/'all-orders.tsv').exists()])
