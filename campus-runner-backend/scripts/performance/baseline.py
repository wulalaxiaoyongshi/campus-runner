import csv, json, os, subprocess as sp, sys, socket, http.client, time, math, uuid, threading, re, statistics, ctypes as ct
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
env=os.environ
run=Path(env['A0_RUN'])
mode=sys.argv[1]
schema=env.get('A0_SCHEMA','campus_runner_perf')
assert re.fullmatch('perf74[a-f0-9]{8}[abh]' if mode.endswith('74') else 'campus_runner_perf',schema)
java=Path(env['JAVA_HOME'])/'bin/java.exe'
public={k:v for k,v in env.items() if not k.startswith('A0_')}
def save(name,obj):
    (run/name).write_text(json.dumps(obj,ensure_ascii=False,indent=2),encoding='utf8')
def log(*values):
    with (run/'progress.txt').open('a',encoding='utf8') as f: print(time.strftime('%H:%M:%S'),*values,file=f)
def sql(query):
    p=sp.run(['mysql.exe','--no-defaults','--protocol=TCP','-h127.0.0.1','-P13307','-ucampus_perf','-NBr',*(['--binary-mode','--unbuffered'] if mode=='Gov74' else []),'--connect-timeout=5','--default-character-set=utf8mb4',schema],
        input=("SET SESSION time_zone='+08:00';\n"+query+';\n').encode(),stdout=sp.PIPE,env=dict(public,MYSQL_PWD=env['A0_DB']),timeout=60,check=True)
    return p.stdout.decode().strip()
def rid(): return uuid.uuid4().hex
local=threading.local()
tokens={}
def fetch(path,uid=None,payload=None):
    if hasattr(local,'c') and time.monotonic()-local.used>8:
        local.c.close()
    if not hasattr(local,'c'):local.c=http.client.HTTPConnection('127.0.0.1',8088,timeout=15)
    local.used=time.monotonic()
    headers={'Content-Type':'application/json'}
    if uid:headers['Authorization']='Bearer '+tokens[uid]
    local.c.request('POST' if payload else 'GET','/app-api/v1/'+path,json.dumps(payload) if payload else None,headers)
    r=local.c.getresponse()
    data=json.loads(r.read())
    if r.status!=200 or data.get('code')!=200 or not data.get('success'):raise RuntimeError(path,r.status,data.get('code'),data.get('traceId'))
    return data['data']
def login(role):
    data=fetch('auth/wx-login',payload={'code':env['A0_SEED']+role})
    u=int(data['userId'])
    if u in tokens or not data['token']:raise ValueError('identity')
    tokens[u]=data['token']
    return u
def catalog():
    return list(map(int,sql("""INSERT INTO category(category_code,category_name) VALUES(UUID(),'A0 delivery'); SELECT LAST_INSERT_ID();
    INSERT INTO campus_location_dict(location_code,location_name,location_type) VALUES(UUID(),'Pickup A0',1);SELECT LAST_INSERT_ID();
    INSERT INTO campus_location_dict(location_code,location_name,location_type) VALUES(UUID(),'Drop A0',1);SELECT LAST_INSERT_ID()""").split()))
def quotes(owners,cat):
    c,p,d=cat
    rows=','.join(f"(UUID(),UUID(),{u},{c},{p},{d},10,10,'a0-v1',NOW()+INTERVAL 1 HOUR)" for u in owners)
    ids=sql(f"""INSERT INTO price_quote(quote_no,request_id,user_id,category_id,pickup_location_id,delivery_location_id,base_amount,total_amount,rule_version,expires_at)
    VALUES {rows}; SELECT id,user_id FROM price_quote WHERE category_id={c} AND id>=LAST_INSERT_ID() ORDER BY id""").splitlines()
    assert [int(x.split()[1]) for x in ids]==owners
    return [dict(requestId=rid(),categoryId=c,priceQuoteId=int(x.split()[0]),pickupLocationId=p,deliveryLocationId=d,
        pickupAddressDetail='Pickup building',deliveryAddressDetail='Test building',contactName='Fixture',contactPhone='13800000000',itemDescription='Test parcel') for x in ids]
def metrics():
    c=http.client.HTTPConnection('127.0.0.1',8088,timeout=4)
    c.request('GET','/actuator/prometheus')
    raw=c.getresponse().read().decode()
    c.close()
    keys={'jvm_classes_loaded_classes':'classes','jvm_compilation_time_ms_total':'jitMs','jvm_gc_pause_seconds_count':'gc',
        'jvm_gc_pause_seconds_sum':'gcSec','hikaricp_connections_active':'active','hikaricp_connections_pending':'pending',
        'hikaricp_connections_idle':'idle','hikaricp_connections_acquire_seconds_count':'borrows','hikaricp_connections_acquire_seconds_sum':'borrowSec',
        'hikaricp_connections_timeout_total':'poolTimeouts','tomcat_threads_busy_threads':'busy','tomcat_threads_current_threads':'threads','process_cpu_usage':'appCPU'}
    if mode.endswith('74'):
        keys.update(a0_accept_begun_total='txBegin',a0_accept_committed_total='txCommit',a0_accept_rolled_total='txRollback')
    if mode=='Gov74':
        keys.update(accept_queue_depth='depth',accept_queue_wait_seconds_count='waitCount',accept_permits_available='permits',accept_unlock_failed_total='unlockFailed')
    m=dict.fromkeys(list(keys.values())+['heap','detailSec','acceptSec','httpSec','httpCount'],0)
    for line in raw.splitlines():
        if not line or line.startswith('#'):continue
        key=re.split('[{ ]',line,maxsplit=1)[0]
        if mode=='Gov74' and key=='accept_blocked_total':
            reason=re.search('reason="([a-zA-Z]+)"',line)
            if reason:m['blocked_'+reason[1]]=float(line.rsplit(' ',1)[1])
        if key in keys:m[keys[key]]+=float(line.rsplit(' ',1)[1])
        elif key=='jvm_memory_used_bytes' and 'area="heap"' in line:m['heap']+=float(line.rsplit(' ',1)[1])/1048576
        elif 'uri="/app-api/' in line and key in ('http_server_requests_seconds_sum','http_server_requests_seconds_count'):
            v=float(line.rsplit(' ',1)[1])
            if key.endswith('count'):m['httpCount']+=v
            else:
                m['httpSec']+=v
                if 'uri="/app-api/v1/orders/{orderId}"' in line:m['detailSec']+=v
                if '/accept"' in line:m['acceptSec']+=v
    return m
class Redis:
    def __init__(self):
        self.s=socket.create_connection(('127.0.0.1',16380),timeout=4)
        self.f=self.s.makefile('rb')
        assert self.call('AUTH','campus_perf',env['A0_CACHE'])==b'+OK'
        if mode.endswith('74'):assert self.call('SELECT',env['A0_REDISDB'])==b'+OK'
    def call(self,*args):
        self.s.sendall(('*%d\r\n'%len(args)+''.join('$%d\r\n%s\r\n'%(len(x),x) for x in args)).encode())
        v=self.f.readline().strip()
        if v.startswith(b'$'):return self.f.read(int(v[1:])+2)[:-2]
        assert v.startswith(b'+')
        return v
def timed(func):
    t=time.perf_counter()
    func()
    return round((time.perf_counter()-t)*1000,3)
def pct(arr,p):return sorted(arr)[math.ceil(len(arr)*p/100)-1] if arr else None
def dist(a):
    return dict(n=len(a),avg=round(statistics.mean(a),3),p50=pct(a,50),p95=pct(a,95),p99=pct(a,99),maximum=max(a))
def probe():
    owner=login('o0')
    q=quotes([owner],catalog())[0]
    order=int(fetch('orders',owner,q)['orderId'])
    def detail():
        item=fetch('orders/'+str(order),owner)
        assert int(item['userId'])==owner and item['orderStatus']==0 and int(item['orderId'])==order
    result={}
    last=metrics()
    for tag,n in [('first',1),('warm',15),('steady',60)]:
        values=[timed(detail) for _ in range(n)]
        now=metrics()
        result[tag]=dict(dist(values),serverAvgMs=(now['detailSec']-last['detailSec'])*1000/n,
            acquireAvgMs=(now['borrowSec']-last['borrowSec'])*1000/max(1,now['borrows']-last['borrows']),before=last,after=now,ms=values)
        last=now
        log(tag,dist(values),result[tag]['serverAvgMs'])
        save('probe.json',result)
    cache=Redis()
    for tag,args in [('redisPing',['PING']),('redisGet',['GET','a0:identity'])]:
        arr=[timed(lambda:cache.call(*args)) for _ in range(31)]
        result[tag]=dict(dist(arr[1:]),ms=arr)
    raw=sp.check_output([java,'@'+str(run/'classpath.args'),'com.campus.performance.LatencyProbe',str(order)],timeout=60).decode().splitlines()
    for k in ['ping','detail']:
        a=[float(x.split(',')[2]) for x in raw if x.startswith(k+',')]
        result['jdbc'+k]=dict(dist(a[1:]),ms=a)
    save('probe.json',result)
    log('probe complete')

if sql('SELECT @@server_uuid')!=env['A0_UUID']:raise RuntimeError('database mismatch')
if mode=='Probe':probe()
else:
    from matrix import execute
    execute(sys.modules[__name__])
