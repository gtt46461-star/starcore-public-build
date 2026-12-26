"""Rebuild the whole mixed history from T with a different EARLY threshold. Not a post-screen."""
from slowstage.pipeline import *
def execute():
 result=[];changes=[];traces=[]
 for mode,expertdelay,delay in [('strict0',0,0),('strict1000',1000,1000),('slow_immediate',1000,0),('expert_immediate',0,1000),('strict_inline','_inline',1000)]:
  z,h=assemble('strict'+str(expertdelay));base=[u for u in read(D/'lane_due_1000.csv')if int(u['depth'])>=24]
  fast=overlay(list(stages(mode))) if mode=='strict_inline' else set()
  for u in z:
   if u['seen'] and u['seen']>=T and u['issue']not in fast:u['seen']+=delay
  q,_=design(z,law(z,h),True,True)
  for a,b in zip(q,base,strict=True):
   assert a['issue']==b['issue']and int(a['depth'])>=24
   for k in ('truth','seen','part'):a[k]=b[k]
  assert len(q)==1233
  for row in q:traces.append(dict(mode=mode,**row))
  for k in range(5):
   rows=[r for r in q if not k or int(r['part'])==k]
   prev=[r for r in base if not k or int(r['part'])==k]
   changes.append(dict(mode=mode,part=k,**overlap(outcome(rows,'selected'),outcome(prev,'selected'),'vs_filter')))
   for why in ['all','slow']:
    issued=[r for r in rows if r['selected']and(why=='all'or r['why']==why)]
    o=[r for r in issued if r['truth']];h=[hit(r['selected'],r['truth'])for r in o]
    result.append(dict(mode=mode,part=k,branch=why,ready=len(rows),issued=len(issued),natural=sum(hit(r['natural'],r['truth'])for r in o),**rate(h)))
  print(result[-10],flush=True)
 save(D/'stress_trace.csv',traces);save(D/'stress.csv',result);save(D/'stress_pairs.csv',changes)
if __name__=='__main__':execute()
