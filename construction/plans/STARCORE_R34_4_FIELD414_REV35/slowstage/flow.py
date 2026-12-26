"""Merged early plus late ledger: reconstruct the decision from all preceding eligible inputs.
The late side is research only. Interventions apply at the original per-target cut, not in hindsight."""
from selection.calendar import source,clock,T
from fresh.index import R,read,save,hit
from pathlib import Path
import hashlib,sys
D=R/'slowstage';S=R/'selection'
modes=['due_1000','seen_1000']
def stages(mode):
 early=iter(source('due_1000' if mode.startswith('strict') else mode));next_early=next(early,None)
 for item in source('reference'):
  r=item[0];ok=next_early is not None and r['issue']==next_early[0]['issue']
  if ok:
   if mode.startswith('strict') and r['due']>=T and next_early[0]['history']<24:yield False,item
   else:yield True,next_early
   next_early=next(early,None)
  else:
   assert not next_early or next_early[0]['issue']>r['issue']
   yield False,item
 assert next_early is None
def overlay(frames):
 # Research event order only. Inline replay is local to the due cut.
 import bisect
 seq=sorted((r['seen'],r['issue'],r['truth']) for _,(r,*_) in frames if r['seen'] and r['seen']>=T)
 ts=[m[0]for m in seq];fast=set()
 for i,(early,(r,p,part,a,b)) in enumerate(frames):
  if not early or r['due']<T:continue
  cut=r['cut'];tail=seq[bisect.bisect_left(ts,cut-1000):bisect.bisect_left(ts,cut)]
  if len(tail)!=1:continue
  seen,k,y=tail[0];prev,at,v=part[b-1]
  if prev==k and seen<=at<cut and y=='-'.join(map(str,v)):
   assert frames[i-1][1][0]['cut']<seen and k not in fast
   fast.add(k)
 assert len(fast)==639
 return fast
def events(mode):
 records=[];n=0
 frames=list(stages(mode));fast=overlay(frames)if mode=='strict_inline'else set()
 for eligible,(r,p,part,a,b)in frames:
  k=r['issue'];cut=r['cut'];n+=1
  payload=[j+':'+','.join(map(str,y))for j,s,y in part[max(a,b-240):b]]
  digest=hashlib.sha256(''.join(l+',;'for l in payload).encode()).hexdigest()
  records.append((cut,0,k,'P@'+'\t'.join([k,digest,str(cut),str(cut),';'.join(payload)])))
  if r['truth']:
   ts=r['seen']+(1000 if mode in ('strict1000','strict_inline') and r['seen']>=T and k not in fast else 0)
   records.append((ts,1,k,'L@'+k+',,,,'+str(ts)+',,'+r['truth'].replace('-',',')))
 assert n==9909
 for *_,line in sorted(records):print(line)
if __name__=='__main__':events(sys.argv[1])
