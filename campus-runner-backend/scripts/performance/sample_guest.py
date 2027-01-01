# Streamed over the pinned SSH connection. No persistent agent on the VM.
from pathlib import Path
import time, json, subprocess as sp, socket, sys
def cmd(*args):
    return sp.check_output(args,text=True).strip()
assert socket.gethostname()=='campus-runner-server'
home=Path.home()/'.local/share/campus_perf_a0'
assert (home/'uuid').read_text().strip()==sys.argv[1]
assert cmd('docker','inspect','-f','{{index .Config.Labels "campus.a0"}}','campus_perf_mysql')==(home/'marker').read_text().strip()
groups={}
for label,name in [('db','campus_perf_mysql'),('redis','campus_perf_redis'),('broker','rocketmq-broker'),('ns','rocketmq-namesrv')]:
    pid=cmd('docker','inspect','-f','{{.State.Pid}}',name)
    groups[label]=Path('/sys/fs/cgroup'+Path('/proc/'+pid+'/cgroup').read_text().strip().split('::')[-1])
sql=sp.Popen(['docker','exec','-i','campus_perf_mysql','sh','-c','export MYSQL_PWD=$(cat /run/a0-root);exec mysql -uroot --unbuffered -NB campus_runner_perf'],stdin=sp.PIPE,stdout=sp.PIPE,text=True)
def send(q):
    sql.stdin.write(q+';\n')
    sql.stdin.flush()
send('SELECT @@server_uuid')
assert sql.stdout.readline().strip()==sys.argv[1]
for _ in range(3400):
    t=time.time()
    row={'vmTime':t}
    row.update({k:int(v) for k,v in (line.split() for line in Path('/proc/vmstat').read_text().splitlines()) if k in ('pswpin','pswpout')})
    row['pressure']=float(Path('/proc/pressure/memory').read_text().split()[1].split('=')[1])
    for code,g in groups.items():
        cpu=dict(a.split() for a in (g/'cpu.stat').read_text().splitlines())
        for k in ['usage_usec','nr_throttled','throttled_usec']:row[code+k]=int(cpu[k])
        row[code+'MiB']=round(int((g/'memory.current').read_text())/1048576,2)
    mem={s.split(':')[0]:int(s.split()[1]) for s in Path('/proc/meminfo').read_text().splitlines()}
    row.update(available=mem['MemAvailable']//1024,swap=(mem['SwapTotal']-mem['SwapFree'])//1024)
    cpu=list(map(int,Path('/proc/stat').read_text().splitlines()[0].split()[1:9]))
    row.update(vmTotal=sum(cpu),vmIdle=cpu[3],vmWait=cpu[4])
    send("""SHOW GLOBAL STATUS WHERE Variable_name IN ('Com_select','Com_insert','Com_update','Threads_connected','Threads_running','Innodb_row_lock_waits','Innodb_row_lock_time');
    SELECT name,count FROM information_schema.innodb_metrics WHERE name IN ('lock_deadlocks','lock_timeouts');
    SELECT 'outbox',COUNT(*) FROM outbox_event WHERE event_status=0;
    SELECT 'done',1""")
    for line in sql.stdout:
        key,v=line.strip().split('\t')
        if key=='done':break
        row[key]=int(v)
    else:break
    print(json.dumps(row),flush=True)
    time.sleep(max(0,1-time.time()+t))
