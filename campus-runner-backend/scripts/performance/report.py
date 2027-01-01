"""Build offline A0 tables and an interactive local report from preserved JTLs and telemetry."""
import json,math,csv,re,sys,statistics,datetime,html,bisect
from pathlib import Path
root=Path(__file__).resolve().parents[2]
base=root/'logs/performance/phase7/baseline'
dest=base/('report-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
dest.mkdir()
def read(f):return json.loads(f.read_text(encoding='utf8'))
def write(name,rows):
    if not rows:return
    with (dest/name).open('w',newline='',encoding='utf-8-sig') as f:
        writer=csv.DictWriter(f,fieldnames=list(dict.fromkeys(k for row in rows for k in row)))
        writer.writeheader()
        writer.writerows(rows)
def pct(a,p):
    if a:return round(sorted(a)[math.ceil(len(a)*p/100)-1],3)
def mean(a):
    if a:return round(statistics.mean(a),3)
def vals(rows,key):return [r[key] for r in rows if key in r]
def delta(a,b,k):return b[k]-a[k]
windows=[];resources=[];series=[];breakdown=[];failed=[];integrity=[]
for folder in sorted(base.glob('*-20*')):
    if not folder.is_dir() or not (folder/'samples.jsonl').exists():continue
    samples=[json.loads(x) for x in (folder/'samples.jsonl').read_text().splitlines() if x.strip()]
    for stage in sorted(folder.glob('*/raw.jtl'),key=lambda f:f.stat().st_mtime):
        d=stage.parent
        ref=f'{folder.name}/{d.name}'
        with stage.open(encoding='utf-8-sig') as f:rows=list(csv.DictReader(f))
        if not (d/'summary.json').exists():
            failed.append(dict(run=ref,rows=len(rows),local=sum(r['sentBytes']=='0' for r in rows),
                unauth=sum(r.get('biz')=='20001' for r in rows),ok=sum(r.get('biz')=='200' for r in rows)))
            continue
        r=read(d/'summary.json')
        if (d/'verdict.json').exists():
            v=read(d/'verdict.json')
            integrity.append(dict(run=ref,**v))
            if not v['ok']:
                failed.append(dict(run=ref,rows=len(rows),errors=r['errors'],sent=r['sent'],ok=r['transactions'],rejected=r['rejected'],p95=r['p95'],errorPct=r['errorPct'],fullBatch=False))
                continue
        elif r['transactions']:continue
        a,z=r['fromMs']/1000,r['toMs']/1000
        main=[x for x in rows if x['phase']=='main']
        assert len(main)==r['n']
        rec=dict(run=ref,**r)
        if r['target']:
            planned=[x for x in rows if r['fromMs']<=int(x['planned'])<r['toMs']]
            rec['plannedStarted']=len(planned)
            rec['notIssuedByEnd']=r['scheduled']-sum(int(x['timeStamp'])<r['toMs'] for x in planned)
            rec['notIssuedAtAll']=r['scheduled']-len(planned)
            rec['lagP95']=pct([int(x['timeStamp'])-int(x['planned']) for x in planned],95)
            rec['plannedToFinishP95']=pct([int(x['timeStamp'])+int(x['elapsed'])-int(x['planned']) for x in planned],95)
            rec['notCompletedByEnd']=r['scheduled']-sum(int(x['timeStamp'])+int(x['elapsed'])<=r['toMs'] and x['responseCode'].isdigit() for x in planned)
        rec.update(within=sum(int(x['timeStamp'])+int(x['elapsed'])<=r['toMs'] and x['responseCode'].isdigit() for x in main),
                   rejectedPct=round(100*r['rejected']/len(main),3),mainCompleted=sum(x['responseCode'].isdigit() for x in main),
                   sendDeficit=max(0,r['scheduled']-r['sent']),maxStartLag=pct([int(x['timeStamp'])-int(x['planned']) for x in main],100) if r['target'] else None)
        if (d/'before.tsv').exists():
            for key in ['before','after']:
                for name,n in zip(['outbox','pendingEvents','payloadBytes','orders','idem','quotes'],(d/(key+'.tsv')).read_text().split()):
                    rec[key+'_'+name]=int(n)
        if not r['warm'] and samples:
            prior=[s for s in samples if s['t']<a]
            tail=[s for s in samples if s['t']>=z+0.5]
            if prior and tail:
                left,right=prior[-1],tail[0]
                for k in ('borrows','borrowSec','Innodb_row_lock_waits','Innodb_row_lock_time','httpCount','acceptSec','lock_deadlocks','lock_timeouts'):
                    rec['bracket_'+k]=round(delta(left,right,k),4)
        windows.append(rec)
        for label in sorted(set(x['label'] for x in main)):
            subset=[x for x in main if x['label']==label]
            ms=[int(x['elapsed']) for x in subset]
            offsets=[int(x['timeStamp'])-min(int(y['timeStamp']) for y in subset) for x in subset] if label=='hot' else []
            breakdown.append(dict(run=ref,op=label,count=len(ms),mean=mean(ms),p50=pct(ms,50),p95=pct(ms,95),p99=pct(ms,99),max=max(ms),
                accepted=sum(x['outcome']=='accepted' for x in subset),rejected=sum(x['outcome']=='reject' for x in subset),
                startP50=pct(offsets,50),startP95=pct(offsets,95),spread=pct(offsets,100)))
        local=[s for s in samples if a<=s['t']<=z and s['tag']==r['name']]
        # Delta intervals use the VM sampling clock, not the difference between Windows and guest wall time.
        rr=dict(run=ref,samples=len(local),maxGap=round(max([v['t']-u['t'] for u,v in zip(local,local[1:])],default=0),3))
        for k in ('hostFree','commitAvail','pagesIn','available','swap','dbMiB','redisMiB','brokerMiB','nsMiB','jmRSS','appRSS','sshRSS','threads','busy','active','idle','pending','Threads_connected','Threads_running','heap','ping','used_memory'):
            if vals(local,k):
                rr[k+'_min']=round(min(vals(local,k)),3)
                rr[k+'_max']=round(max(vals(local,k)),3)
                rr[k+'_avg']=mean(vals(local,k))
        starts=sorted(int(x['timeStamp'])/1000 for x in rows)
        ends=sorted((int(x['timeStamp'])+int(x['elapsed']))/1000 for x in rows if x['responseCode'].isdigit())
        for left,right in zip(local,local[1:]):
            dt=right['t']-left['t'];guest=right['vmTime']-left['vmTime']
            if guest<=0 or dt<=0:continue
            s=dict(run=ref,sec=round(right['t']-a,2),winCPU=round(100*(1-delta(left,right,'idleCPU')/max(1,delta(left,right,'total'))),2),
                guestCPU=round(100*(1-delta(left,right,'vmIdle')/max(1,delta(left,right,'vmTotal'))),2))
            for p in ('jm','app','ssh'):s[p+'CPU']=round(100*delta(left,right,p+'Sec')/dt,2)
            for p in ('db','redis','broker','ns'):s[p+'CPU']=round(delta(left,right,p+'usage_usec')/guest/1e4,2)
            for k in ('hostFree','available','pagesIn','busy','active','idle','pending','heap','jmRSS','ping','outbox','Threads_running','dbMiB','redisMiB'):
                s[k]=right.get(k)
            s['redisOps']=round(delta(left,right,'total_commands_processed')/dt,2)
            s['lockWaits']=delta(left,right,'Innodb_row_lock_waits')
            s['dbThrottleMs']=delta(left,right,'dbthrottled_usec')/1000
            s['redisThrottleMs']=delta(left,right,'redisthrottled_usec')/1000
            s['serverRPS']=round(delta(left,right,'httpCount')/dt,3)
            for key,dates in [('sentRPS',starts),('receivedQPS',ends)]:
                s[key]=round((bisect.bisect_left(dates,right['t'])-bisect.bisect_left(dates,left['t']))/dt,3)
            series.append(s)
        if len(local)>1:
            x,y=local[0],local[-1]
            rr['span']=round(y['t']-x['t'],2)
            for k in ('gc','gcSec','classes','jitMs','borrows','poolTimeouts','dbnr_throttled','dbthrottled_usec','redisnr_throttled','redisthrottled_usec','Com_select','Com_insert','Com_update','Innodb_row_lock_time','Innodb_row_lock_waits','lock_deadlocks','lock_timeouts','evicted_keys','total_commands_processed','outbox','httpCount'):
                rr[k]=round(delta(x,y,k),5)
            rr['acquireAvgMs']=round(delta(x,y,'borrowSec')*1000/max(1,rr['borrows']),4)
            rr['serverAvgMs']=round(delta(x,y,'httpSec')*1000/max(1,rr['httpCount']),3)
            sliced=[s for s in series if s['run']==ref]
            for k in ('winCPU','guestCPU','appCPU','jmCPU','sshCPU','dbCPU','redisCPU','brokerCPU','nsCPU','redisOps'):
                rr[k]=mean(vals(sliced,k))
        gc=d/'gc.log'
        if gc.exists():
            pauses=[float(p) for p in re.findall(r'Pause [^\n]+? ([0-9.]+)ms',gc.read_text(errors='replace'))]
            rr.update(jmeterWholePauses=len(pauses),jmeterWholePauseMs=round(sum(pauses),2))
        resources.append(rr)
for name,data in [('windows',windows),('resource',resources),('samples',series),('by-operation',breakdown),('incomplete',failed),('integrity',integrity)]:write(name+'.csv',data)
print(dest)
# Keep the original JTL unchanged. JMeter's report generator expects standard columns.
with (dest/'accepted-windows.jtl').open('w',newline='',encoding='utf8') as out:
    writer=None
    for w in sorted(windows,key=lambda row:row['fromMs']):
        if w['run'].startswith('Pilot'):continue
        with (base/w['run']/'raw.jtl').open(encoding='utf-8-sig') as f:
            reader=csv.DictReader(f)
            if not writer:
                writer=csv.DictWriter(out,fieldnames=reader.fieldnames[:reader.fieldnames.index('phase')],extrasaction='ignore')
                writer.writeheader()
            for x in reader:
                if x['phase']=='main':
                    x['label']=w['name']+'-'+x['label']+'-'+x['outcome']
                    writer.writerow(x)

page="""<!doctype html><html lang="zh"><meta charset="utf-8">
<title>校园跑跑 · A0 实测</title>
<style>
body{font:15px/1.65 'Microsoft YaHei',sans-serif;background:#f5f7fb;color:#16283e;max-width:1200px;margin:28px auto;padding:0 20px}
header,section{background:white;padding:24px;border-radius:12px;margin:14px 0}h1,h2,h3{margin:0 0 8px}h1{color:#004850}
p{margin:5px 0;color:#48556b}.pair{display:grid;grid-template-columns:1fr 1fr;gap:16px}svg{width:100%;overflow:visible}
table{width:100%;border-collapse:collapse;font-size:13px;text-align:right;white-space:nowrap}th,td{padding:7px;border-bottom:1px solid #e4eaf0}
td:first-child,th:first-child{text-align:left}thead{color:#425677}tbody tr:hover{background:#ecfcf6}select{padding:7px}b{color:#ab4922}
@media(max-width:800px){.pair{display:block}}.scroll{overflow-x:auto}a{color:#006762}
</style>
<header><h1>校园跑跑 · A0 HTTP 基线</h1>
<p>Windows · SSH 转发 · MySQL 0.75 CPU · Redis 0.25 CPU · Hikari 20 · Tomcat 200</p>
<p>圆点悬停查看数值。固定时间窗按完成时刻计算 QPS，延迟按发起时刻归组。有限批次计时覆盖首发至末条完成。</p>
<p><b>热点拒绝和幂等重放不计为新增交易。</b> 点击表中的场景名查看对应的原始 JTL。</p>
<p>下表仅纳入完成窗口。<a href="incomplete.csv">中断明细</a> 中 HTTP03 的 10 线程建单有 8 次数据库死锁，不能按后续降压结果判定并发建单通过。带 pilot 或 warm 的行是诊断样本。</p>
</header>
<section><h2>固定并发 · 订单详情</h2><div class="pair" id="read"></div>
<h2>开放到达 · 目标速率与完成速率</h2><div class="pair" id="rate"></div>
<h2>有限新订单 · 独立接单与混合交易</h2><div class="pair" id="trade"></div>
<p>独立交易批次含排空阶段和 JVM 预热影响。只比较同一场景，不能把突发结果当作稳定容量。</p></section>
<section><h2>实测窗口</h2><div class="scroll"><table><thead><tr><th>场景</th><th>线程</th><th>秒</th><th>发出</th><th>完成</th><th>QPS</th><th>TPS</th><th>拒绝</th><th>重放</th><th>异常</th><th>均值</th><th>P50</th><th>P95</th><th>P99</th><th>最大 ms</th></tr></thead><tbody id="body"></tbody></table></div></section>
<section><h2>时间序列 · <select id="pick"></select></h2><p>横坐标为窗口内秒数。进程和容器 CPU 以 100% 为一个核心，Windows / VM 以整机为分母。短批次可能缺少两个连续采样点。</p><div class="pair" id="plots"></div></section>
<script>
const W=WINDOWDATA,S=SAMPLEDATA, colors=['#02766c','#cb5530','#3056ae','#7e49aa'];
function chart(el,h,a,x,keys){
 let p=document.createElement('div');p.innerHTML='<h3>'+h+'</h3>'; el.append(p);
 if(!a.length){p.append('无有效采样');return}
 let xmax=Math.max(1,...a.map(r=>r[x])),ymax=Math.max(1,...a.flatMap(r=>keys.map(k=>r[k]||0)))*1.06;
 let X=v=>52+429*v/xmax,Y=v=>190-155*v/ymax;
 let g='<svg viewBox="0 0 510 225" font-size="11" fill="#405169">';
 for(let i=0;i<=4;i++){let v=i*ymax/4;g+='<path stroke="#dfe8f0" d="M52 '+Y(v)+'H482"/><text x="47" y="'+(Y(v)+4)+'" text-anchor="end">'+Number(v.toFixed(1))+'</text>'}
 let ticks=a.length>8?Array.from({length:6},(_,i)=>i*xmax/5):Array.from(new Set(a.map(r=>r[x])));
 ticks.forEach(v=>g+='<text text-anchor="middle" x="'+X(v)+'" y="207">'+Number(v.toFixed(1))+'</text>');
 keys.forEach((k,i)=>{let b=a.filter(r=>r[k]!=null).sort((r,s)=>r[x]-s[x]);let col=colors[i];g+='<text fill="'+col+'" x="'+(50+i*112)+'" y="17">'+k+'</text><polyline fill="none" stroke-width="2" stroke="'+col+'" points="'+b.map(r=>X(r[x])+','+Y(r[k])).join(' ')+'"/>';
 b.forEach(r=>g+='<circle fill="'+col+'" cx="'+X(r[x])+'" cy="'+Y(r[k])+'" r="3"><title>'+x+' '+r[x]+' · '+k+' '+r[k]+'</title></circle>')});
 p.innerHTML+=g+'</svg>'}
let group=(id,prefix,x,first,second)=>{let a=W.filter(w=>w.name.startsWith(prefix)&&!w.name.includes('-r'));chart(document.getElementById(id),x+' / 吞吐',a,x,first);chart(document.getElementById(id),x+' / 延迟 ms',a,x,second)};
group('read','HTTP01-A-','workers',['qps'],['p50','p95','p99']);
group('rate','HTTP01-B-','target',['target','rps','qps'],['p95','p99']);
for(let test of ['HTTP06','HTTP07'])chart(document.getElementById('trade'),test+' · 线程数 / 交易',W.filter(r=>r.name.startsWith(test+'-A-')),'workers',['qps','tps']);
let pick=document.getElementById('pick');
for(let w of W){let row=document.createElement('tr');row.innerHTML='<td><a href="../'+w.run+'/raw.jtl">'+w.name+'</a></td>'+['workers','seconds','sent','responses','qps','tps','rejected','replays','errors','avg','p50','p95','p99','maximum'].map(k=>'<td>'+w[k]+'</td>').join('');document.getElementById('body').append(row);if(S.some(r=>r.run==w.run))pick.add(new Option(w.name,w.run))}
function show(){let p=document.getElementById('plots');p.innerHTML='';let a=S.filter(r=>r.run==pick.value);for(let [title,fields] of Object.entries({'Tomcat 和 Hikari':['busy','active','pending','idle'],'后台与数据库 CPU %':['brokerCPU','dbCPU','redisCPU'],'宿主机进程 CPU %':['appCPU','jmCPU','sshCPU'],'主机 CPU %':['winCPU','guestCPU'],'Redis PING ms':['ping'],'Redis 命令/s':['redisOps'],'数据库节流 ms':['dbThrottleMs','redisThrottleMs'],'MySQL 锁等待增量':['lockWaits'],'已用堆与进程 MiB':['heap','jmRSS','dbMiB','redisMiB'],'剩余内存 MiB':['hostFree','available'],'发起与完成/s':['sentRPS','receivedQPS','serverRPS'],'待发布事件':['outbox']}))chart(p,title,a,'sec',fields)}
pick.onchange=show;pick.value=Array.from(pick.options).find(o=>o.text==='HTTP01-A-10')?.value||pick.value;show();
</script></html>"""
(dest/'index.html').write_text(page.replace('WINDOWDATA',json.dumps(windows)).replace('SAMPLEDATA',json.dumps(series)),encoding='utf8')

