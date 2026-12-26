"""Deterministic live shadow evaluator with incremental disjoint forecast and receipt events.
Counterfactual branch measurements include previously skipped outcomes. No formal authorization."""
from pathlib import Path
from functools import lru_cache
import json,math
P=Path(__file__).resolve().parent
C=json.loads((P/'design.json').read_text())
@lru_cache(maxsize=4096)
def parse(a):
 p,*x=map(int,a.split('-'))
 if not (1<=p<=10 and len(x)==len(set(x))==3 and min(x)>=1 and max(x)<=10):raise ValueError('ticket')
 return p-1,frozenset(x)
def win(a,y):
 if not a:return 0
 j,c=parse(a);return int(y[j]in c)
def both(a,b):
 # Exact P(both hit) under a uniform 10-permutation null.
 i,x=parse(a);j,y=parse(b)
 v=len(x&y)
 return v/10 if i==j else (9-v)/90
def support(s,committee):
 return sum(both(s,m)for m in committee)/(.3*len(committee))
class Shadow:
 def __init__(self,mode='guard'):
  if mode not in C['comparisons']+[C['main']]:raise ValueError('policy')
  self.mode=mode;self.last=self.due=self.latest=0
  self.last_win=self.count=self.total=self.defer=self.deferred_at=0
  self.episodes={};self.pending={};self.cells=[[[0.,0.] for _ in range(3)]for _ in range(2)]
 def decay(self,cut):
  if self.last:
   for i,h in enumerate(C['half_lives_minutes']):
    w=math.exp2(-(cut-self.last)/(60000*h))
    for c in self.cells[i]:c[0]*=w;c[1]*=w*w
  self.last=cut
 def settle(self,due,available,truth):
  if due not in self.pending or available<due or available<max(self.latest,self.last):raise ValueError('receipt')
  y=tuple(map(int,truth.split('-')))
  if sorted(y)!=list(range(1,11)):raise ValueError('permutation')
  frame,natural,slow,weight,branch,actual,number=self.pending.pop(due)
  if actual:
   self.episodes.pop(number)
   if win(actual,y):self.last_win=max(self.last_win,number)
  self.latest=available
  a=win(natural,y);b=win(slow,y);dv=.6-2*both(natural,slow)
  for i,h in enumerate(C['half_lives_minutes']):
   w=math.exp2(-(self.last-frame)/(60000*h))
   if dv>0:
    c=self.cells[i][0];c[0]+=w*weight*(b-a);c[1]+=w*w*weight*weight*dv
   if branch:
    c=self.cells[i][branch];c[0]+=w*((a if branch==1 else b)-.3);c[1]+=.21*w*w
 def lock(self,cut,due,latest,natural,on,off,slow,tag,lift,margin):
  if not max(self.last,self.latest,latest)<cut<=due-5000 or due<=self.due:raise ValueError('PIT')
  if tag not in ('pulse','follow','slow','skip')or not(math.isfinite(lift)and math.isfinite(margin)):raise ValueError('type')
  weight=1+support(slow,(natural,on,off))
  self.decay(cut);self.due=due
  branch=0 if tag=='skip' else 2 if tag=='slow' else 1
  default=natural if branch==1 else slow if branch==2 else ''
  self.total+=int(bool(default))
  unresolved=sum(k>self.last_win for k in self.episodes)
  risk=bool(default)and not unresolved and self.count-self.last_win>=C['risk_start']
  def z(c):return c[0]/math.sqrt(c[1]) if c[1]>1e-12 else 0.
  rel=min(z(row[0])for row in self.cells)
  quality=max(z(row[branch])for row in self.cells) if branch else 0.
  can_swap=risk and branch==1 and natural!=slow and max(lift,margin)>1e-10 and rel>1.
  can_skip=risk and quality< -1. and self.defer<self.total//20 and self.deferred_at<=self.last_win
  action=default;why='native'
  if can_swap and self.mode in ('guard','switch_only'):action=slow;why='switch'
  elif can_skip and self.mode in ('guard','defer_only'):
   action='';why='defer';self.defer+=1;self.deferred_at=self.count
  result=(action,why,int(risk),unresolved,rel,quality,self.latest,self.count-self.last_win)
  self.count+=int(bool(action))
  if action:self.episodes[self.count]=due
  self.pending[due]=(cut,natural,slow,weight,branch,action,self.count)
  assert self.count==self.total-self.defer and self.defer<=self.total//20
  return result
if __name__=='__main__':
 import sys
 s=Shadow()
 for line in sys.stdin:
  r=json.loads(line)
  if 'truth'in r:
   s.settle(**r);out={'settled':True}
  else:
   a=s.lock(**r)
   out=dict(mode='SHADOW',due=r['due'],ticket=a[0],branch=a[1],risk=a[2],unresolved=a[3],last_receipt=a[6])
  print(json.dumps(out,separators=(',',':')),flush=True)
