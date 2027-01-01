import csv, json, time, subprocess as sp, os
from pathlib import Path
from observe import Monitor
from concurrent.futures import ThreadPoolExecutor

class Driver:
    def __init__(self,b,monitor):
        self.b=b
        self.m=monitor
        self.cat=b.catalog()
        self.owners=[]
        self.runners=[]
        self.pool=ThreadPoolExecutor(4 if b.env.get('A0_SUITE') in ('closeout','queue') else 8)
        self.users(1,0)
        owner=self.owners[0]
        q=b.quotes([owner],self.cat)[0]
        self.detail=self.pending((owner,q))
        self.read=dict(kind='detail',path='orders/'+str(self.detail),order=self.detail,user=owner)
        self.check_pending(self.detail,owner)
    def check_pending(self,order,u):
        b=self.b
        q=f"""SELECT o.id FROM campus_order o JOIN price_quote p ON p.id=o.price_quote_id
        WHERE o.id={order} AND o.user_id={u} AND o.order_status=0 AND p.used_order_id=o.id AND p.status=3
        AND (SELECT COUNT(*) FROM order_status_log WHERE order_id=o.id AND event_type=1)=1
        AND (SELECT COUNT(*) FROM order_timeout_task t JOIN outbox_event e ON e.id=t.outbox_event_id WHERE t.order_id=o.id AND e.event_status=0)=1
        AND (SELECT COUNT(*) FROM idempotent_record WHERE idempotent_key=concat('APP_ORDER:CREATE:',o.user_id,':',o.request_id) AND process_status=1)=1"""
        (b.run/'detail-check.sql').write_text(q+';')
        assert b.sql(q)==str(order)
    def users(self,no,nr):
        b=self.b
        for role,count,accounts in [('o',no,self.owners),('r',nr,self.runners)]:
            if count<=len(accounts):continue
            t=time.time()
            for i in range(len(accounts),count,8):
                self.m.guard()
                new=list(self.pool.map(b.login,[role+str(j) for j in range(i,min(i+8,count))]))
                if role=='r':
                    ids=','.join(map(str,new))
                    vals=','.join(f"({u},UUID(),'A0','13800000000',NOW(),0)" for u in new)
                    b.sql(f"START TRANSACTION; UPDATE sys_user SET runner_status=2 WHERE id IN ({ids}); INSERT INTO runner_profile(user_id,runner_no,real_name,phone,approved_time,total_orders) VALUES {vals};COMMIT")
                accounts.extend(new)
            assert len(b.tokens)==len(set(b.tokens.values()))==len(self.owners)+len(self.runners)
            b.log('provision',role,count,round(time.time()-t,2))
    def pending(self,pair):
        u,body=pair
        r=self.b.fetch('orders',u,body)
        assert r['orderStatus']==0 and int(r['userId'])==u
        return int(r['orderId'])
    def pay(self,pair):
        u,o=pair
        r=self.b.fetch(f'orders/{o}/mock-pay',u,{'requestId':self.b.rid()})
        assert r['payStatus']==1 and r['orderStatus']==1
        return o
    def stage(self,name,n,jobs,warm=0,seconds=0,rps=0,burst=False,overlay=False):
        b=self.b
        self.m.guard()
        self.m.tag=name
        d=b.run/name
        d.mkdir()
        plan=dict(n=n,jobs=jobs,warm=warm*1000,duration=(warm+seconds)*1000,rps=rps,burst=burst,finite=not seconds)
        plan['mixed']=name.startswith('HTTP07-reduced-')
        plan['overlay']=overlay
        plan['govern']=b.mode=='Gov74'
        b.save(name+'/plan.json',plan)
        start=d/'epoch'
        params=[b.java,'-Xms64m','-Xmx256m','-Xlog:gc:file=gc.log','-jar',Path(b.env['A0_JMETER'])/'bin/ApacheJMeter.jar','-n','-t',Path('performance/jmeter/A0-baseline.jmx').resolve(),'-l','raw.jtl','-j','jmeter.log','-Jworkers='+str(n),'-Jjmeterengine.nongui.port=0','-Jsample_variables=phase,seqNo,planned,actor,biz,oid,outcome','-Jjmeter.save.saveservice.response_data=false','-Jjmeter.save.saveservice.requestHeaders=false','-Jjmeter.save.saveservice.responseHeaders=false','-Jjmeter.save.saveservice.samplerData=false','-Jjmeter.save.saveservice.autoflush=true']
        b.log('begin',name,n,len(jobs))
        snap="SELECT COUNT(*),COALESCE(SUM(event_status=0),0),COALESCE(SUM(OCTET_LENGTH(event_payload)),0),(SELECT COUNT(*) FROM campus_order),(SELECT COUNT(*) FROM idempotent_record),(SELECT COUNT(*) FROM price_quote) FROM outbox_event"
        if b.mode in ('Original74','Fixed74'):
            snap=snap.replace(' FROM outbox_event',',(SELECT COUNT(*) FROM order_timeout_task),(SELECT COUNT(*) FROM order_status_log) FROM outbox_event')
            (d/'snapshot.sql').write_text(snap+';')
        (d/'before.tsv').write_text(b.sql(snap))
        if b.mode.endswith('74'):
            from phase74 import boundary
            boundary(b,name,'start')
        used={j['user']:b.tokens[j['user']] for j in jobs}
        auth=json.dumps(used)
        env=dict(b.public,A0_PLAN=str(d/'plan.json'),A0_START=str(start),A0_VERIFIED='yes')
        if len(auth)>24000:
            # Windows has a per-variable limit. Never stage tokens on disk.
            assert b.mode=='Gov74'
            parts=[auth[i:i+16000] for i in range(0,len(auth),16000)]
            env.update({'A0_TOKEN_PART_'+str(i):v for i,v in enumerate(parts)})
            env['A0_TOKEN_COUNT']=str(len(parts))
        else:env['A0_TOKENS']=auth
        with (d/'cli.txt').open('wb') as f:
            p=sp.Popen(params,cwd=d,env=env,stdout=f,stderr=sp.STDOUT)
            self.m.jpid=p.pid
            deadline=time.time()+warm+seconds+80+(len(jobs)*4/n if not seconds else 0)
            try:
                while p.poll() is None:
                    self.m.guard()
                    if time.time()>deadline:raise TimeoutError(name)
                    time.sleep(.4)
            finally:
                if p.poll() is None:p.kill();p.wait()
                self.m.jpid=0
        self.m.tag='verify'
        if b.mode.endswith('74'):boundary(b,name,'end')
        (d/'after.tsv').write_text(b.sql(snap))
        if p.returncode or not start.exists():raise RuntimeError(name+' JMeter launch')
        epoch=int(start.read_text())
        with (d/'raw.jtl').open(encoding='utf-8-sig') as f:
            rows=list(csv.DictReader(f))
        if not rows or any(r['phase'] not in ['warm','main'] for r in rows):raise RuntimeError(name+' harness')
        main=[r for r in rows if r['phase']=='main']
        if not main:raise RuntimeError(name+' empty')
        at=epoch+warm*1000 if seconds else min(int(r['timeStamp']) for r in main)
        end=at+seconds*1000 if seconds else max(int(r['timeStamp'])+int(r['elapsed']) for r in main)
        elapsed=(end-at)/1000
        latency=[int(r['elapsed']) for r in main]
        def finish(r):return int(r['timeStamp'])+int(r['elapsed'])
        def response(r):return r['responseCode'].isdigit()
        completed=[r for r in rows if at<=finish(r)<=end and response(r)]
        sent=[r for r in rows if at<=int(r['timeStamp'])<end]
        errors=sum(r['success']!='true' or r['outcome']=='system' for r in main)
        writes={r['oid'] for r in main if r['outcome'] in ['created','paid','accepted']}
        reject=sum(r['outcome']=='reject' for r in main)
        replays=sum(r['outcome']=='created' for r in main)-len({r['oid'] for r in main if r['outcome']=='created'})
        s=dict(name=name,workers=n,fromMs=at,toMs=end,seconds=elapsed,warm=warm,target=rps,scheduled=rps*seconds,
               sent=len(sent),responses=len(completed),late=sum(finish(r)>end for r in sent),noResponse=sum(not response(r) for r in sent),
               rps=round(len(sent)/elapsed,3),qps=round(len(completed)/elapsed,3),transactions=len(writes),tps=round(len(writes)/elapsed,3),
               replays=replays,rejected=reject,rejectRate=round(reject/elapsed,3),errors=errors,errorPct=round(100*errors/len(main),4),
               startSpread=max(int(r['timeStamp']) for r in main)-min(int(r['timeStamp']) for r in main),**b.dist(latency))
        if b.mode=='Gov74':
            s['unavailable']=sum(r['outcome']=='unavailable' for r in main)
            s['systemOrDependencyPct']=round(100*sum(r['success']!='true' or r['outcome'] in ('system','unavailable') for r in main)/len(main),4)
        b.save(name+'/summary.json',s)
        b.log(name,'qps',s['qps'],'tps',s['tps'],'p95',s['p95'],'errors',errors,'n',len(main))
        if b.mode in ('Original74','Fixed74') and name.startswith('HTTP03-'):
            from phase74 import audit_create
            audit_create(self,name,jobs,main,s)
            self.m.tag='prepare'
            return s
        if not seconds or (overlay and len(jobs)>1):
            from verify import check
            check(self,name,jobs,main)
        if overlay and b.mode!='Gov74':
            from phase74 import check_overlay
            check_overlay(b,name,jobs,main,at,end,rps)
        if any(r['success']!='true' for r in rows):raise RuntimeError(name+' errors')
        if not seconds and len(main)!=len(jobs):raise RuntimeError('incomplete batch')
        self.m.tag='prepare'
        return s
def execute(b):
    m=Monitor(b)
    try:
        start=time.time()
        d=Driver(b,m)
        b.log('prepared',round(time.time()-start,3))
        if b.mode=='Pilot':
            for n in [1,10,50]:
                result=d.stage('HTTP01-pilot-'+str(n),n,[d.read],5,15)
                if result['p95']>1000:break
        else:
            import campaigns
            campaigns.execute(d)
        b.log('complete')
    finally:m.close()
