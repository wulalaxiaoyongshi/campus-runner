"""Use the isolated 7.4 fixtures, JTL and SQL checks. Never use a developer schema."""
import json,time

def run(d,inventory,batch):
    b=d.b
    arm,suite=b.env['A0_ARM'],b.env['A0_SUITE']
    assert b.schema.startswith('perf74') and b.env['A0_REDISDB']!='0'
    b.log('arm',arm,suite)
    if suite!='hot':
        from governed_cases import cases
        return cases(d,inventory,batch)
    for n in ([10,50] if arm=='A0' else [10,50,100]):
        d.users(20,n)
        for r in range(1,4):
            name=f'hot-{n}-{r}'
            s=batch(name,n,inventory('hot',n),True)
            assert s['transactions']==1 and s['sent']==s['responses']==n and not s['errors']
            if s['maximum']>=8000:
                b.log('stop near timeout',s['maximum'])
                return
