import ctypes as ct, json,time,threading,os,subprocess as sp
from pathlib import Path
k=ct.WinDLL('kernel32')
k.OpenProcess.restype=ct.c_void_p
def process(pid):
    if not pid:return 0,0
    h=ct.c_void_p(k.OpenProcess(0x0410,False,int(pid)))
    if not h:return 0,0
    try:
        times=(ct.c_uint64*4)()
        k.GetProcessTimes(h,*[ct.byref(times,i*8) for i in range(4)])
        mem=(ct.c_uint64*10)()
        mem[0]=80
        ct.windll.psapi.GetProcessMemoryInfo(h,ct.byref(mem),80)
        return (times[2]+times[3])/1e7,round(mem[2]/1048576,1)
    finally:k.CloseHandle(h)
def win():
    mem=(ct.c_uint64*8)()
    mem[0]=64
    k.GlobalMemoryStatusEx(ct.byref(mem))
    cpu=(ct.c_uint64*3)()
    k.GetSystemTimes(*[ct.byref(cpu,i*8) for i in range(3)])
    return dict(hostFree=mem[2]//1048576,commitAvail=mem[4]//1048576,total=cpu[1]+cpu[2],idleCPU=cpu[0])
class Monitor:
    def __init__(self,b):
        self.b=b
        self.halt=False
        self.stop=False
        self.tag='prepare'
        self.jpid=0
        base=Path(os.environ['LOCALAPPDATA'])/'CampusRunner/Performance'
        self.vm=sp.Popen(['ssh.exe','-F','none','-T','-i',str(base/'phase7-identity/id_ed25519'),'-o','IdentitiesOnly=yes','-o','StrictHostKeyChecking=yes','-o','BatchMode=yes','-o','HostKeyAlgorithms=ssh-ed25519','-o','UpdateHostKeys=no','-o','UserKnownHostsFile='+str(base/'known_hosts'),'runner@192.168.89.128','python3 -u - '+b.env['A0_UUID']],env=b.public,stdin=sp.PIPE,stdout=sp.PIPE)
        agent=Path(__file__).with_name('sample_guest.py').read_bytes().replace(b'\r',b'').replace(b'campus_runner_perf',b.schema.encode('ascii'))
        if b.env.get('A0_SUITE')=='queue':agent=agent.replace(b'campus_perf_redis',b'campus_perf_queue_redis')
        self.vm.stdin.write(agent)
        self.vm.stdin.close()
        self.probes=[]
        self.latest={}
        if b.mode=='Hot74' or b.env.get('A0_SUITE') in ('closeout','queue'):
            # Separate persistent sessions. Never add probe latency to the HTTP timer.
            for key,args,payload,reply,env in [
                ('sshEchoMs',self.vm.args[:-1]+['cat'],b'ping\n',b'ping',b.public),
                ('sqlPingMs',['mysql.exe','--no-defaults','--protocol=TCP','-h127.0.0.1','-P13307',
                  '-ucampus_perf','--unbuffered','--connect-timeout=5','-NBr',b.schema],b'SELECT 1;\n',b'1',
                  dict(b.public,MYSQL_PWD=b.env['A0_DB']))]:
                p=sp.Popen(args,env=env,stdin=sp.PIPE,stdout=sp.PIPE)
                self.probes.append(p)
                threading.Thread(target=self.probe,args=(p,key,payload,reply),daemon=True).start()
        self.guest={}
        self.last=0
        self.cache=b.Redis()
        for fn in [self.read,self.sample]:threading.Thread(target=fn,daemon=True).start()
        for _ in range(25):
            if self.last:break
            time.sleep(.5)
        if not self.last:raise RuntimeError('Telemetry unavailable')
    def probe(self,p,key,payload,reply):
        while not self.stop:
            if self.b.env.get('A0_SUITE') not in ('closeout','queue') and not self.tag.startswith('HTTP01-'):
                time.sleep(.25)
                continue
            started=time.perf_counter()
            p.stdin.write(payload)
            p.stdin.flush()
            if p.stdout.readline().strip()!=reply:return
            self.latest[key]=(time.time(),round((time.perf_counter()-started)*1000,3))
            time.sleep(max(.05,1-time.perf_counter()+started))
    def read(self):
        for line in self.vm.stdout:
            self.guest=json.loads(line)
            self.guest['received']=time.time()
    def sample(self):
        pdh=ct.WinDLL('pdh')
        q,c=ct.c_void_p(),ct.c_void_p()
        pdh.PdhOpenQueryW(None,0,ct.byref(q))
        pdh.PdhAddEnglishCounterW(q,r'\Memory\Pages Input/sec',0,ct.byref(c))
        low=0
        with (self.b.run/'samples.jsonl').open('w') as f:
            while not self.stop:
                start=time.time()
                try:
                    r=win()
                    r.update(t=start,tag=self.tag,jpid=self.jpid)
                    pdh.PdhCollectQueryData(q)
                    val=(ct.c_double*2)()
                    if not pdh.PdhGetFormattedCounterValue(c,0x200,None,ct.byref(val)):r['pagesIn']=val[1]
                    for name,pid in [('app',self.b.env['A0_APP']),('ssh',self.b.env['A0_SSH']),('jm',self.jpid)]:
                        r[name+'Sec'],r[name+'RSS']=process(pid)
                    component='actuator'
                    r.update(self.b.metrics())
                    component='redis'
                    if self.cache is None:self.cache=self.b.Redis()
                    r['ping']=self.b.timed(lambda:self.cache.call('PING'))
                    inf=self.cache.call('INFO').decode().splitlines()
                    for line in inf:
                        if line.split(':')[0] in ('used_memory','evicted_keys','total_commands_processed'):
                            key,v=line.split(':');r[key]=int(v)
                    r.update(self.guest)
                    for key,(stamp,value) in self.latest.copy().items():
                        if time.time()-stamp<1.5:r[key]=value
                    if not self.guest:continue
                    pressure=r['swap']>100
                    if self.b.mode=='Gov74':
                        if not hasattr(self,'swapOrigin'):self.swapOrigin=r['pswpout']
                        pressure=r['pswpout']>self.swapOrigin or r['pressure']>0 or r['available']<800 or r['swap']>200
                    low=low+1 if r['hostFree']<950 or pressure or r['available']<550 or r['evicted_keys'] else 0
                    if low>=3:self.halt=True
                    print(json.dumps(r),file=f,flush=True)
                    self.last=r['received']
                except Exception as e:
                    self.b.log('monitor',component,type(e).__name__)
                    if component=='redis':self.cache=None
                finally:time.sleep(max(.05,1-time.time()+start))
    def guard(self):
        if self.halt or time.time()-self.last>15 or (self.b.run/'abort').exists():
            raise RuntimeError('Resource or monitoring guard')
    def close(self):
        self.stop=True
        self.vm.terminate()
        for p in self.probes:
            if p.poll() is None:p.terminate()
