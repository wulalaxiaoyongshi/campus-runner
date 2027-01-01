import json,csv
def audit(b):
    path=b.run.parent/'Write-20261214-151138-680/HTTP03-A-10'
    if not path.exists():return
    data=json.loads((path/'plan.json').read_text())['jobs']
    result={int(r['seqNo']):r for r in csv.DictReader((path/'raw.jtl').open())}
    values=[]
    for i,j in enumerate(data):
        r=result.get(i,{})
        values.append("SELECT %d seqnum,%d q,%d u,'%s' req,'%s' outcome,%d expected"%(i,j['quote'],j['owner'],j['createKey'],r.get('biz','unsent'),int(r.get('oid') or 0)))
    sql="""START TRANSACTION READ ONLY;
WITH sample AS ("""+" UNION ALL ".join(values)+""")
SELECT s.seqnum,s.q,s.u,s.outcome,s.expected,IFNULL(o.id,0),p.status,p.version,
(SELECT COUNT(*) FROM idempotent_record WHERE idempotent_key=CONCAT('APP_ORDER:CREATE:',s.u,':',s.req)),
(SELECT COUNT(*) FROM order_timeout_task WHERE order_id=o.id),
(SELECT COUNT(*) FROM order_status_log WHERE order_id=o.id)
FROM sample s JOIN price_quote p ON p.id=s.q AND p.user_id=s.u
LEFT JOIN campus_order o ON o.price_quote_id=s.q OR (o.user_id=s.u AND o.request_id=s.req)
ORDER BY s.seqnum;
COMMIT"""
    rows=b.sql(sql).splitlines()
    (b.run/'interruption.sql').write_text(sql+';')
    (b.run/'interruption.tsv').write_text('\n'.join(rows))
    assert len(rows)==20
    for row in rows:
        cols=row.split()
        assert cols[4]==cols[5]
        assert cols[6:]==(['3','1','1','1','1'] if cols[3]=='200' else ['1','0','0','0','0'])
    b.log('HTTP03 read-only audit passed',len(rows))
