"""Bounded Phase 7.4 only. The old arm retains every JMeter assertion failure."""
from verify import check
import time

def boundary(b,name,tag):
    # Outside HTTP timers, after preparation and before validation.
    point=b.metrics()
    c=b.Redis()
    try:
        info=c.call('INFO','stats').decode().splitlines()
        point['redisOps']=int(next(s.split(':')[1] for s in info if s.startswith('total_commands_processed:')))
    finally:
        c.f.close()
        c.s.close()
    status=b.sql("""SHOW GLOBAL STATUS WHERE Variable_name IN
        ('Com_select','Com_insert','Com_update','Com_delete','Innodb_row_lock_waits','Innodb_row_lock_time')""")
    point.update({k:int(v) for k,v in (r.split() for r in status.splitlines())})
    point['time']=time.time()
    b.save(name+'/'+tag+'.json',point)

def check_overlay(b,name,jobs,rows,at,end,rps):
    reads=[r for r in rows if r['label']=='detail' and at<=int(r['timeStamp'])<end]
    trades=[r for r in rows if r['label']!='detail']
    planned=rps*(end-at)//1000
    done=sum(int(r['timeStamp'])+int(r['elapsed'])<=end and r['responseCode'].isdigit() for r in reads)
    data=dict(planned=planned,sent=len(reads),completed=done,qps=1000*done/(end-at),
              errors=sum(r['success']!='true' for r in reads),trades=len(trades),
              lag=b.dist([int(r['timeStamp'])-int(r['planned']) for r in reads]),
              **b.dist([int(r['elapsed']) for r in reads]))
    b.save(name+'/queries.json',data)
    assert len(trades)==len(jobs)-1 and len(reads)>=.97*planned
    if trades:
        expected=1 if jobs[1]['kind']=='hot' else len(trades)
        assert sum(r['outcome']=='accepted' for r in trades)==expected
        assert sum(r['outcome']=='reject' for r in trades)==len(trades)-expected

def campaign(d,inventory,batch):
    b=d.b
    if b.mode in ('Original74','Fixed74'):
        d.users(20,0)
        for n in (2,10,20):
            for rep in (1,2,3):
                jobs=inventory('create',n)
                for k in ('user','quote','createKey'):
                    assert len({j[k] for j in jobs})==n
                batch(f'HTTP03-{n}-r{rep}',n,jobs,True)
        return
    # Run only after the fixed creation checks have succeeded.
    d.users(20,10)
    batch('HTTP04-10',10,inventory('replay',10),True)
    for tag,n in [('1',1),('10',10),('1-repeat',1)]:
        d.stage('HTTP01-'+tag,n,[d.read],10,30)
    for n in (10,20):
        d.users(20,n)
        batch(f'HTTP06-{n}',n,inventory('accept',n),True)
    batch('HTTP07-12',12,[d.read]*3+inventory('create',3)+inventory('pay',3)+inventory('accept',3),True)
    def hot(n):
        d.users(20,n)
        for rep in (1,2,3):
            s=batch(f'HTTP05-{n}-r{rep}',n,inventory('hot',n),True)
            assert s['transactions']==1 and s['rejected']==n-1
            if s['maximum']>=11000:raise RuntimeError('Near timeout, stop campaign')
    hot(10)
    from verify import totals
    for case in ('read','hot','accept'):
        writes=[] if case=='read' else inventory(case,10)
        d.before=totals(b,d.runners)
        d.stage('overlay-'+case,16+len(writes),[d.read]+writes,5,20,10,overlay=True)
    hot(50)

def audit_create(d,name,jobs,rows,summary):
    b=d.b
    out=b.run/name
    trace=b.run/'creation-errors.tsv'
    errors={}
    if trace.exists():
        for line in trace.read_text().splitlines():
            key,errno,state=line.split('\t')
            assert key not in errors
            errors[key]=(int(errno),state)
    success=[]
    failed=[]
    ledger=[]
    for r in rows:
        j=jobs[int(r['seqNo'])]
        assert int(r['actor'])==j['owner']
        ok=r['outcome']=='created' and r['success']=='true'
        errno,state=errors.get(j['createKey'],(0,'-'))
        ledger.append([j['owner'],j['quote'],j['createKey'],r['oid'],r['biz'],errno,state,r['elapsed']])
        if ok:
            assert not errno
            success.append((j,dict(r,seqNo=len(success))))
        else:
            failed.append(j)
    (out/'ledger.tsv').write_text('user\tquote\trequest\torder\tbiz\terrno\tstate\tms\n'+
            ''.join('\t'.join(map(str,item))+'\n' for item in ledger))
    deadlocks=sum(errors.get(j['createKey'])==(1213,'40001') for j in failed)
    summary.update(created=len(success),deadlocks=deadlocks,other=len(failed)-deadlocks)
    b.save(name+'/summary.json',summary)
    if failed:
        union=' UNION ALL '.join(f"""SELECT {j['owner']} u,{j['quote']} q,'{j['createKey']}' k""" for j in failed)
        query=f"""START TRANSACTION READ ONLY;
WITH expected AS ({union})
SELECT x.u,x.q,p.status=1 AND p.used_order_id IS NULL AND p.version=0 AND p.user_id=x.u,
 NOT EXISTS(SELECT 1 FROM campus_order WHERE price_quote_id=x.q OR (user_id=x.u AND request_id=x.k)),
 NOT EXISTS(SELECT 1 FROM idempotent_record WHERE idempotent_key=CONCAT('APP_ORDER:CREATE:',x.u,':',x.k))
 FROM expected x LEFT JOIN price_quote p ON p.id=x.q;
COMMIT"""
        (out/'failed.sql').write_text(query+';')
        lines=b.sql(query).splitlines()
        (out/'failed.tsv').write_text('\n'.join(lines))
        assert len(lines)==len(failed) and all(line.split()[2:]==['1']*3 for line in lines)
    if success:
        check(d,name,[j for j,r in success],[r for j,r in success])
    # Isolated schema, scanners disabled. Also catch orphan writes from victims.
    before,after=[list(map(int,(out/(k+'.tsv')).read_text().split())) for k in ('before','after')]
    n=len(success)
    assert [after[i]-before[i] for i in (0,1,3,4,5,6,7)]==[2*n,2*n,n,n,0,n,n]
    assert sorted(int(r['seqNo']) for r in rows)==list(range(len(jobs)))
    assert summary['sent']==summary['responses']==len(jobs)
    assert summary['transactions']==n and summary['errors']==len(failed)
    assert not summary['other'] and n>0
    if failed and b.mode!='Original74':raise RuntimeError('Fixed creation failed')
    b.log(name,'created',n,'1213',deadlocks,'other',summary['other'])
