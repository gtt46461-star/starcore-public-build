"""Toy power audit. No labels from the application. A hit is one Bernoulli draw."""
from math import comb
import random,json,hashlib
def audit():
 n=250
 cutoff=next(k for k in range(n+1) if sum(comb(n,i)*.30**i*.70**(n-i) for i in range(k,n+1))<=.05)
 outputs=[];seen=set()
 for name,p1,p2 in [('fair',.30,.30),('weak',.34,.34),('medium',.37,.37),('large',.40,.40),('factory_bound',.51,.51),('shift',.40,.30)]:
  detectable=no7=both=hr=0
  for repetition in range(2000):
   seed=hashlib.sha256(f'REV20/toy/{name}/{repetition}'.encode()).digest()
   if seed in seen:raise ValueError('duplicate')
   seen.add(seed)
   rng=random.Random(seed)
   h=l=mx=0
   for i in range(n):
    success=rng.random()<(p1 if i<n//2 else p2)
    l=0 if success else l+1
    h+=success;mx=max(mx,l)
   detectable+=h>=cutoff
   no7+=mx<=6
   both+=h>=cutoff and mx<=6
   hr+=h
  outputs.append(dict(arm=name,p=[p1,p2],empirical=round(hr/(2000*n),7),detectable=detectable,noSeven=no7,intersection=both))
 if not (outputs[0]['detectable']<160 and outputs[-2]['detectable']>1900 and outputs[1]['noSeven']<60):raise ValueError('sanity')
 return dict(scope='SIMULATED_BERNOULLI_NOT_FACTORY_OR_PREDICTION',uniqueSeeds=len(seen),perArm=2000,acts=n,cutoff=cutoff,arms=outputs)
if __name__=='__main__':print(json.dumps(audit(),indent=2,sort_keys=True))
