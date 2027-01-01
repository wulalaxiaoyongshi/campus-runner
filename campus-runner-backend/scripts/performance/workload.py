"""Fresh inventory per finite write stage. No shared business key except HTTP04."""
import time
from verify import totals

def writes(d):
    b=d.b
    def inventory(kind,n,fan=1):
        t=time.time()
        count=1 if kind in ('hot','replay') else n
        if b.mode=='Gov74' and kind=='hot':
            assert n%fan==0
            count=fan
        customers=[d.owners[i%len(d.owners)] for i in range(count)]
        bodies=b.quotes(customers,d.cat)
        todo=[dict(quote=q['priceQuoteId'],owner=u,createKey=q['requestId'],kind=kind,state=0,user=u,path='orders',body=q)
              for u,q in zip(customers,bodies)]
        if kind in ('hot','accept','pay'):
            # Only pre-stage orders sequentially after the observed HTTP03 gap-lock cycle.
            build=d.pool.map if b.mode=='Gov74' and count>1 else map
            for j,o in zip(todo,build(d.pending,zip(customers,bodies))):
                j.update(path=f'orders/{o}/mock-pay',order=o,body={'requestId':b.rid()},state=1)
            if kind!='pay':
                list(d.pool.map(d.pay,[(j['owner'],j['order']) for j in todo]))
                if kind=='hot':todo=[dict(todo[i%count]) for i in range(n)]
                relations=[]
                for i,j in enumerate(todo):
                    runner=d.runners[i%len(d.runners)]
                    j.update(user=runner,path=f"runner/orders/{j['order']}/accept",state=2,body={'requestId':b.rid()})
                    relations.append(f"SELECT {runner} runner,{j['order']} oid")
                sql="""INSERT INTO runner_order_recommendation(recommendation_no,order_id,order_no,runner_id)
                 SELECT UUID(),o.id,o.order_no,p.runner FROM ("""+" UNION ALL ".join(relations)+""") p
                 JOIN campus_order o ON o.id=p.oid JOIN order_fund_record f ON f.order_id=o.id
                 WHERE o.order_status=1 AND o.pay_status=1 AND o.fund_status=1 AND o.runner_id IS NULL AND f.runner_id IS NULL;
                 SELECT ROW_COUNT()"""
                assert int(b.sql(sql))==n
        if kind=='replay':todo=todo*n
        b.log('fixture',kind,count,'seconds',round(time.time()-t,3))
        return todo
    def batch(tag,n,jobs,burst=False):
        d.before=totals(b,d.runners) if d.runners else {}
        return d.stage(tag,n,jobs,burst=burst)
    if b.mode=='Gov74':
        from governance import run
        return run(d,inventory,batch)
    if b.mode in ('Original74','Fixed74','Hot74'):
        from phase74 import campaign
        return campaign(d,inventory,batch)
    if b.mode=='HotMore':
        # Single bounded waves after reviewing the 10-client resource traces.
        # No increase after any error or when close to the HTTP timeout.
        for n in (50,100):
            d.users(10,n)
            r=batch(f'HTTP05-C-{n}',n,inventory('hot',n),True)
            assert r['transactions']==1 and r['rejected']==n-1
            if r['maximum']>=8000:break
        return
    if b.mode=='Hot':
        d.users(10,10)
        batch('HTTP06-warm',10,inventory('accept',10))
        for n in (10,):
            d.users(10,n)
            r=batch(f'HTTP05-C-{n}',n,inventory('hot',n),True)
            assert r['transactions']==1 and r['rejected']==n-1
            if r['p95']>3000:break
        def background():
            return [d.read]*5+inventory('accept',5)
        batch('control-normal',10,background(),True)
        batch('control-plus-hot',20,background()+inventory('hot',10),True)
        return
    d.users(20,20)
    # No more simultaneous new order inserts after the independently archived HTTP03 failure.
    if b.mode=='Write':
        batch('HTTP03-reduced-1',1,inventory('create',6))
        batch('HTTP04-A-10',10,inventory('replay',60))
        # A paid order stays available for the entire page test, then is accepted in HTTP06.
        jobs=inventory('accept',10)
        halls=[dict(kind='hall',user=u,path='runner/order-hall?pageNo=1&pageSize=10') for u in d.runners]
        d.stage('HTTP02-A-10',10,halls,5,20)
        batch('HTTP06-warm',10,jobs)
        return
    batch('HTTP06-warm',10,inventory('accept',10))
    for n,size in [(10,40),(20,60),(50,80)]:
        d.users(20,n)
        r=batch('HTTP06-A-'+str(n),n,inventory('accept',size))
        if r['p95']>1000:break
    for n in (10,20):
        # One create lane; remaining lanes independently consume reserved orders.
        # Keep the same 1:3:3:3 mix at both levels by scaling the per-lane counts.
        sets=[inventory('create',6),[d.read]*18,inventory('pay',18),inventory('accept',18)]
        jobs=[j for group in zip(*sets[1:]) for j in group]
        r=batch('HTTP07-reduced-'+str(n),n,sets[0]+jobs)
        if r['p95']>1000:break
