# Independent read-only mysql.exe assertions; all input IDs are generated integers.
import json
def check(d,name,jobs,rows):
    b=d.b
    path=b.run/name
    expected={}
    for j in jobs:
        if j['kind'] not in ('detail','hall'):
            expected[j['quote']]=[j['owner'],j['state'],0,j.get('order',0),j['createKey']]
    byquote={}
    for row in rows:
        if row['outcome'] in ['accepted','created','paid']:
            oid=int(row['oid'])
            job=next((j for j in jobs if j.get('order')==oid and j['user']==int(row['actor'])),None)
            if row['outcome']=='created':
                job=jobs[int(row['seqNo'])]
            if job:
                byquote.setdefault(job['quote'],set()).add(oid)
                if job['kind'] in ('accept','hot'):expected[job['quote']][2]=job['user']
    if not expected:raise RuntimeError('missing expected rows')
    # New admission scenarios may leave a resource untouched. Only explicit, known
    # temporary denials qualify. Never relax the original hot/accept checks.
    pending=set()
    if b.mode=='Gov74' and (name.startswith(('spread','multi','overlay','retry','pilot'))):
        for j in jobs:
            if j['kind'] not in ('hot','accept') or j['quote'] in byquote:continue
            match=[r for r in rows if r['label']==j['kind'] and int(r['actor'])==j['user']]
            allowed=('competing','limited','busy','unavailable')
            if b.env.get('A0_SUITE')=='queue':allowed+=('full','expired')
            assert len(match)==1 and match[0]['outcome'] in allowed
            expected[j['quote']][1]=1
            pending.add(j['quote'])
    vals=[]
    for quote,(owner,status,winner,oid,key) in expected.items():
        reported=byquote.get(quote,set())
        vals.append(f"SELECT {quote} q,{owner} u,{status} st,{winner} w,{oid or (next(iter(reported)) if len(reported)==1 else 0)} oid,'{key}' ck")
    query="""START TRANSACTION READ ONLY;
WITH expect AS ("""+" UNION ALL ".join(vals)+""")
SELECT x.q,o.id,x.w,
 (o.user_id=x.u AND o.order_status=x.st AND o.pay_status=(x.st>0) AND o.fund_status=(x.st>0)
 AND COALESCE(o.runner_id,0)=x.w AND o.version=x.st AND o.id=x.oid AND o.request_id=x.ck AND o.deleted=0
 AND (SELECT COUNT(*) FROM campus_order WHERE user_id=x.u AND request_id=x.ck)=1) AS order_ok,
 (p.used_order_id=o.id AND p.user_id=x.u AND p.status=3 AND p.version=1) AS quote_ok,
 (SELECT COUNT(*)=(x.st>0) AND COUNT(*)=COUNT(IF(pay_status=1 AND user_id=x.u AND pay_amount=o.order_amount AND success_key=o.order_no,1,NULL))
 FROM payment_record WHERE order_id=o.id) AS payment_ok,
 (SELECT COUNT(*)=(x.st>0) AND COUNT(*)=COUNT(IF(COALESCE(runner_id,0)=x.w AND fund_status=1 AND user_id=x.u AND frozen_amount=o.order_amount AND version=(x.st=2),1,NULL))
 FROM order_fund_record WHERE order_id=o.id) AS funds_ok,
 (SELECT COUNT(*)=x.st+1 AND SUM(event_type=1)=1 AND SUM(event_type=2)=(x.st>0)
 AND SUM(event_type=3 AND operator_id=x.w AND from_status=1 AND to_status=2)=(x.st=2)
 FROM order_status_log WHERE order_id=o.id) AS logs_ok,
 (SELECT COUNT(*)=1 AND SUM(process_status=1 AND deleted=0 AND response_body->>'$.orderId'=CAST(o.id AS CHAR))=1
 FROM idempotent_record WHERE idempotent_key=CONCAT('APP_ORDER:CREATE:',x.u,':',x.ck)) AS create_ok,
 (SELECT COUNT(*)=(x.st>0) AND COUNT(*)=COUNT(IF(process_status=1 AND response_body->>'$.orderId'=CAST(o.id AS CHAR)
 AND response_body->>'$.payStatus'='1',1,NULL)) FROM idempotent_record WHERE biz_id=o.id AND idempotent_key LIKE 'APP_ORDER:MOCK_PAY:%') AS pay_ok,
 (SELECT COUNT(*)=(x.st=2) AND COUNT(*)=COUNT(IF(process_status=1 AND response_body->>'$.orderId'=CAST(o.id AS CHAR)
 AND response_body->>'$.orderStatus'='2' AND response_body->>'$.runnerId'=CAST(x.w AS CHAR),1,NULL))
 FROM idempotent_record WHERE biz_id=o.id AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%') AS accept_ok,
 (SELECT COUNT(*)=1+(x.st=2) AND SUM(event_status=0)=COUNT(*) AND SUM(event_payload->>'$.triggerType'='ORDER_CREATED')=1
 AND SUM(IF(event_payload->>'$.triggerType'='ORDER_ACCEPTED' AND event_payload->>'$.operatorId'=CAST(x.w AS CHAR),1,0))=(x.st=2)
 FROM outbox_event WHERE aggregate_id=o.id AND event_type='ETA_ORDER_RECALCULATE') AS eta_ok,
 (SELECT COUNT(*)=1 AND SUM(e.id=t.outbox_event_id AND e.event_status=0)=1 FROM order_timeout_task t LEFT JOIN outbox_event e
 ON e.aggregate_id=t.id AND e.event_type='ORDER_TIMEOUT_CREATED' WHERE t.order_id=o.id) AS timeout_ok
FROM expect x LEFT JOIN price_quote p ON p.id=x.q LEFT JOIN campus_order o ON o.price_quote_id=x.q ORDER BY x.q;
COMMIT"""
    (path/'verify.sql').write_text(query+';')
    if b.mode=='Gov74':
        raw=b.sql("SELECT 'verify_start';\n"+query+";\nSELECT 'verify_end'")
        (path/'verified-output.tsv').write_text(raw)
        rows_out=raw.splitlines()
        assert rows_out[0:1]==['verify_start'] and rows_out[-1:]==['verify_end'], 'incomplete mysql stdout'
        lines=rows_out[1:-1]
    else:
        lines=b.sql(query).splitlines()
    (path/'verify.tsv').write_text('\n'.join(lines))
    ok=len(lines)==len(expected) and all(line.split()[3:]==['1']*10 for line in lines)
    winners={}
    participants=[]
    for j in jobs:
        if j['kind'] in ('accept','hot'):
            u,o=j['user'],j['order']
            won=expected[j['quote']][2]==u
            winners[u]=winners.get(u,0)+int(won)
            status=0 if j['quote'] in pending else (3 if won else 4)
            participants.append(f"SELECT {u} u,{o} oid,{status} status,'{j['body']['requestId']}' req")
    if participants:
        sql="""START TRANSACTION READ ONLY;
WITH participants AS ("""+" UNION ALL ".join(participants)+""")
SELECT x.u,x.oid,(p.recommend_status=x.status AND p.version=IF(x.status=0,0,1)),
 (SELECT COUNT(*)=(x.status=3) FROM idempotent_record WHERE idempotent_key=CONCAT('RUNNER_ORDER:ACCEPT:',x.u,':',x.oid,':',x.req))
 FROM participants x LEFT JOIN runner_order_recommendation p ON p.order_id=x.oid AND p.runner_id=x.u;
COMMIT"""
        (path/'participants.sql').write_text(sql+';')
        checks=b.sql(sql).splitlines()
        (path/'participants.tsv').write_text('\n'.join(checks))
        after=totals(b,winners)
        b.save(name+'/counts.json',dict(before=d.before,after=after,expectedDelta=winners))
        ok=ok and len(checks)==len(participants) and all(row.split()[2:]==['1','1'] for row in checks)
        ok=ok and all(after[u]==d.before[u]+inc for u,inc in winners.items())
    ok=ok and all((q in pending and st==1 and w==0 and not byquote.get(q))
                  or (len(byquote.get(q,[]))==1 and (st!=2 or w)) for q,(_,st,w,_,_) in expected.items())
    b.log(name,'verified',ok,len(lines),'participants',len(participants))
    b.save(name+'/verdict.json',dict(ok=bool(ok),orders=len(lines),participants=len(participants)))
    if not ok:raise RuntimeError('SQL check '+name)
def totals(b,ids):
    rows=b.sql('SELECT user_id,total_orders FROM runner_profile WHERE user_id IN ('+','.join(map(str,set(ids)))+')')
    return dict(tuple(map(int,x.split())) for x in rows.splitlines())
