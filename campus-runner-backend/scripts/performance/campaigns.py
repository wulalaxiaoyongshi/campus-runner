from verify import totals
import time

def execute(d):
    b=d.b
    if b.mode=='Matrix':
        prior=None
        for n,w,t in [(1,10,30),(10,30,120),(50,15,45),(100,15,45),(200,15,45)]:
            r=d.stage('HTTP01-A-'+str(n),n,[d.read],w,t)
            if r['p95']>1000 or (prior and r['qps']<prior['qps']*1.10 and r['p95']>prior['p95']*1.35):
                b.log('stop escalation',n)
                break
            prior=r
        return
    if b.mode=='Rates':
        for rate in (50,150,250,350,450):
            r=d.stage('HTTP01-B-'+str(rate),50,[d.read],8,25,rate)
            if r['rps']<rate*.97 or r['p95']>1000:break
        return
    if b.mode=='Repeat':
        for i in [2,3]:d.stage('HTTP01-A-10-r'+str(i),10,[d.read],30,120)
        return
    from workload import writes
    writes(d)
