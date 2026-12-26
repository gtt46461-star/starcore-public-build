#!/usr/bin/env python3
"""Fixed sample planning illustration, not an authorization test."""
from math import fsum,comb,isclose
import json
def tails(n,p):
    w=[0.]*(n+2)
    mode=int((n+1)*p);w[mode]=1.
    for i in range(mode,n):w[i+1]=w[i]*(n-i)/(i+1)*p/(1-p)
    for i in range(mode,0,-1):w[i-1]=w[i]*i/(n-i+1)*(1-p)/p
    s=fsum(w)
    for i in range(n,-1,-1):w[i]=w[i]/s+w[i+1]
    return w
def plan():
    out={'role':'IID_FIXED_N_ONLY','cases':[]}
    for n in (209,250,600,750,1500,3000,5000):
        t={p:tails(n,p/100) for p in (30,34,37,40)}
        k=(34*n+99)//100
        if n==250:
            exact=fsum(comb(n,h)*.3**h*.7**(n-h) for h in range(k,n+1))
            if not isclose(exact,t[30][k],rel_tol=1e-10):raise ValueError('tail')
        for m in (1,20):
            for null in (30,34):
                need=next(i for i,q in enumerate(t[null]) if q<=.05/m)
                out['cases'].append(dict(n=n,level_pct=null,tests=m,hits_required=need,rate_pct=round(100*need/n,3),
                    rejection_by_true_p={str(p):round(t[p][need],8) for p in t}))
        if n==250:
            out['random_34_at_250']=dict(hits=k,single=t[30][k],any_of_20_independent=1-(1-t[30][k])**20)
    return out
if __name__=='__main__':print(json.dumps(plan(),indent=2))
