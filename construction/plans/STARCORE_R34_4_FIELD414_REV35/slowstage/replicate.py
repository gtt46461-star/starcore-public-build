"""Independent falsification check. Stylized duel of 16 generators with disjoint discovery and verification.
A success here is evidence for a sign experiment, never evidence for production release."""
from pathlib import Path
from scipy.stats import binom
import numpy as np, csv
D=Path(__file__).resolve().parent
def test():
 # One of the 16 synthetic children can have an advantage. Future direction may reverse.
 rng=np.random.default_rng(3500414);results=[];n=10000
 for discovery,future in [(.50,.50),(.55,.55),(.60,.60),(.65,.65),(.65,.50),(.65,.35)]:
  p=np.full(16,.5);p[0]=discovery
  past=rng.binomial(100,p,size=(n,16))
  winner=past.argmax(1);again=past.max(1)
  # Ties follow the immutable child ID. Only the winner receives confirmation data.
  y=rng.binomial(100,np.where(winner==0,future,.5)[:,None],size=(n,6))
  naive=binom.sf(again-1,100,.5)<=.05
  frozen=y.cumsum(1)
  each=binom.sf(frozen-1,100*np.arange(1,7),.5)
  # The six looks share .05; suitable for this standalone synthetic comparison only.
  ok=(each<=.05/6).any(1)
  results.append(dict(past=discovery,next=future,n=n,naive_reuse=int(naive.sum()),locked_6looks_raw=int((each<=.05).any(1).sum()),locked_6looks_adjusted=int(ok.sum()),picked_first=int((winner==0).sum()),passed_first=int((ok&(winner==0)).sum())))
 return results
def read(p):
 with p.open()as f:return list(csv.DictReader(f))
def actual():
 a=read(D/'paired.csv');out=[]
 for r in a:
  if r['tag']!='anchor'or r['part']!='0' or r['floor']!='12':continue
  wins=int(r['lost']);loss=int(r['gain']);n=wins+loss
  out.append(dict(clock=r['mode'],slow_only_win=wins,natural_only_win=loss,discordant=n,upper_tail=float(binom.sf(wins-1,n,.5)),cutoff=.05/6))
 return out
if __name__=='__main__':
 for name,v in [('controls',test()),('discordant',actual())]:
  with (D/(name+'.csv')).open('w',newline='')as f:
   w=csv.DictWriter(f,fieldnames=v[0]);w.writeheader();w.writerows(v)
  print(name,v[0])
