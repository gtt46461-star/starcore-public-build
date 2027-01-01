"""Deterministic synthetic controls of the extra numerical screen only. No application or betting access."""
import json,random,collections
from learning_test import trial
def stream(seed,mode):
    rng=random.Random(seed)
    for k in range(4320):
        if mode=='equal':p=q=30
        elif mode=='drift':p=q=(55,25,52)[k//1440]
        elif mode=='expires':p=30;q=65 if k<1440 else 30
        elif mode=='strong':p=30;q=65
        elif mode=='equal-high':p=q=60
        else:raise ValueError(mode)
        yield k,int(rng.randrange(100)<p),int(rng.randrange(100)<q)
def main():
    out={}
    for i,m in enumerate(('equal','drift','expires','strong','equal-high')):
        n=1 if m=='strong' else 1000
        c=collections.Counter()
        for j in range(n):
            rows=list(stream(3640000+i*1000+j,m))
            c[trial(rows,1)]+=1
        out[m]=dict(c)
    # The per-day screens pass, while ticks straddling the exact boundary contain 200 misses.
    out['boundary']=trial([(i,0,int(not 1340<=i<1540)) for i in range(4320)],1)
    if out['boundary']!='ACROSS' or out['strong'].get('REFERENCE_PASS')!=1:raise ValueError(out)
    print(json.dumps(out,sort_keys=True))
if __name__=='__main__':main()
