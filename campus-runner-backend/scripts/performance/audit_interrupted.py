"""Offline SQL follow-up for the interrupted second hot overlay. No fabricated end snapshot."""
import os,sys,csv,subprocess,json
from pathlib import Path
from types import SimpleNamespace
from verify import check
from report74 import dist,js

root=Path('logs/performance/phase89/A3-resume-20261215-161959-290')
schema='perf742eccc732h'
assert (root/'snapshot.txt').read_text().split()[0]==schema
name='overlay-hot-2'
dest=Path(sys.argv[1])
(dest/name).mkdir(parents=True,exist_ok=False)
def sql(s):
    return subprocess.run(['mysql.exe','--no-defaults','--protocol=TCP','-h127.0.0.1','-P13307',
        '-ucampus_perf','-NBr','--binary-mode','--unbuffered','--connect-timeout=5',schema],
        input=(s+';\n').encode(),stdout=subprocess.PIPE,timeout=60,check=True).stdout.decode().strip()
assert sql("SELECT @@server_uuid")=='66a2d493-f76b-11f1-b842-f260a424db22'
def save(filename,value):
    (dest/filename).write_text(json.dumps(value,indent=2))
b=SimpleNamespace(mode='Gov74',sql=sql,save=save,log=print,run=dest)
# The only intervening workload was the read + pay control, no accept transactions.
before={int(k):v for k,v in js(root/'overlay-accept-1/counts.json')['after'].items()}
rows=[r for r in csv.DictReader((root/name/'raw.jtl').open(encoding='utf-8-sig')) if r['phase']=='main']
assert len(rows)==305
check(SimpleNamespace(b=b,before=before),name,js(root/name/'plan.json')['jobs'],rows)
out=sql(Path('scripts/performance/Verify-Baseline.sql').read_text())
(dest/'all-orders.tsv').write_text(out)
assert [x.split()[-1] for x in out.splitlines() if '_mismatch' in x or x.startswith(('duplicate_user_requests','non_success_idempotency'))]==['0']*7
stats={k:dist([int(x['elapsed']) for x in rows if x['outcome']==k]) for k in sorted({x['outcome'] for x in rows})}
stats['hot']=dist([int(x['elapsed']) for x in rows if x['label']=='hot'])
save('interrupted.json',stats)
print(out,stats)