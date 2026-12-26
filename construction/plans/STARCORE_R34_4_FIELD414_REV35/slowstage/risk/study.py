import csv,heapq,json,sys
from pathlib import Path
import numpy as np
from control import Shadow,C,P,win
def save(name,rows):
 with (P/name).open('w',encoding='utf8',newline='')as f:
  w=csv.DictWriter(f,rows[0]);w.writeheader();w.writerows(rows)
def run(rows,mode,blind=None,lag=0):
 model=Shadow(mode);waiting=[];trace=[]
 for row in rows:
  cut=int(row['cut']);due=int(row['due'])
  if blind and cut>blind:break
  while waiting and waiting[0][0]<cut:
   seen,d,y=heapq.heappop(waiting);model.settle(d,seen,y)
  f=[row[k]for k in ('natural','on','off','slow','native_reason')]
  latest=max(int(row[k])for k in ('last','latest','slow_last'))
  assert cut<due and latest<cut
  a=model.lock(cut,due,latest,*f,float(row['native_lift']),float(row['native_margin']))
  if mode=='native':assert a[0]==row['native']
  trace.append(a)
  if row['truth']:
   ts=int(row['seen'])+lag*60000
   assert ts>=due
   y=row['truth'] if not blind or ts<blind else '-'.join(str(11-int(k))for k in row['truth'].split('-'))
   heapq.heappush(waiting,(ts,due,y))
 return trace
def streak(v):
 s=m=b=0
 for t in v:
  s=0 if t else s+1;m=max(m,s);b+=s==7
 return m,b
def sample(rows,t):
 a=[]
 for r,(bet,why,risk,unresolved,adv,qual,_,miss)in zip(rows,t,strict=True):
  if not r['native']:continue
  y=list(map(int,r['truth'].split('-')))if r['truth']else None
  a.append(dict(part=int(r['part']),why=why,parent=win(r['native'],y)if y else None,real=win(bet,y)if y and bet else None,skip=not bet,risk=risk,missing=int(bool(unresolved)),slow=win(r['slow'],y)if y else None,eligible=r['native']!=r['slow'],first=int(risk and miss==3)))
 return a
def summary(q):
 d=[z for z in q if z['parent']!=None]
 h=[z['real']for z in d if z['real']!=None]
 g=[z for z in d if z['why']=='switch'];a=[z for z in d if z['skip']]
 b=[z for z in d if z['first']and not z['skip']]
 m,n=streak(h);un=[z['real']for z in q if not z['skip']]
 return dict(native_n=len(d),native_hits=sum(z['parent']for z in d),n=len(h),hits=sum(h),rate=sum(h)/max(1,len(h)),pending=sum(x==None for x in un),longest=m,over=n,allmiss=streak([i or 0 for i in un])[0],allhit=streak([1 if i==None else i for i in un])[0],risk=sum(z['risk']for z in d),unresolved=sum(z['missing']for z in d),swap=len(g),wins=sum(z['real']>z['parent']for z in g),losses=sum(z['real']<z['parent']for z in g),skip=len(a),forgone=sum(z['parent']for z in a),at3=len(b),at3_hit=sum(z['real']for z in b))
def compare(q,seed):
 # Match number of switches and skips in each block. Switches sampled uniformly
 # from eligible pairs, skips uniformly from remaining rows. Keep time order.
 rng=np.random.default_rng(seed);n=C['null_paths'];out=[]
 for part in range(1,5):
  d=[z for z in q if z['part']==part and z['parent']!=None]
  x=np.asarray([z['parent']for z in d]);y=np.asarray([z['slow']for z in d]);ix=np.array([j for j,z in enumerate(d)if z['eligible']],int)
  m=sum(z['why']=='switch'for z in d);l=sum(z['skip']for z in d)
  a=np.broadcast_to(x,(n,len(x))).copy()
  mask=np.zeros_like(a,bool)
  if m:
   choice=ix[np.argsort(rng.random((n,len(ix))),axis=1)[:,:m]]
   mask[np.arange(n)[:,None],choice]=True
   a[mask]=np.broadcast_to(y,a.shape)[mask]
  if l:
   idx=np.argsort(rng.random(a.shape)+mask,axis=1)[:,:l];keep=np.ones(a.shape,bool);keep[np.arange(n)[:,None],idx]=False
   assert not (mask&~keep).any()
   a=a[keep].reshape(n,len(x)-l)
  out.append(a)
 v=np.hstack(out);s=np.zeros(n,int);mx=s.copy();over=s.copy()
 for j in v.T:s=(s+1)*(1-j);mx=np.maximum(mx,s);over+=s==7
 h=summary(q);assert len(v[0])==h['n']
 return dict(paths=n,mean_hits=v.sum(1).mean(),median_max=np.median(mx),mean_over=over.mean(),mc_atleast_same_hits=np.mean(v.sum(1)>=h['hits']),mc_atmost_same_max=np.mean(mx<=h['longest']),mc_joint=np.mean((v.sum(1)>=h['hits'])&(mx<=h['longest'])))
def main():
 stats=[];matched=[];tests=[]
 for c,mode in enumerate([C['clock'],C['secondary']]):
  with (P.parents[1]/'selection'/('background_'+mode+'.csv')).open()as f:rows=list(csv.DictReader(f))
  for i,policy in enumerate([C['main']]+C['comparisons']):
   for lag in [0,5]:
    t=run(rows,policy,lag=lag)
    for p in (1,2,3,4):
     j=p*(len(rows)-1)//4;partial=run(rows,policy,int(rows[j]['cut']),lag)
     assert partial==t[:j+1]
     tests.append(dict(clock=mode,policy=policy,extra_delay=lag,prefix=j+1,errors=0))
    q=sample(rows,t)
    for p in range(5):
     a=[r for r in q if not p or r['part']==p]
     d=summary(a);div=sum(1 for r in rows if r['truth']and(not p or int(r['part'])==p))
     stats.append(dict(clock=mode,policy=policy,extra_delay=lag,part=p,available=div,share=d['n']/div,**d))
     if not p and not lag:print(mode,policy,d)
    if not lag:matched.append(dict(clock=mode,policy=policy,**compare(q,C['seeds'][c]+100*i)))
 save('results.csv',stats);save('null.csv',matched);save('checks.csv',tests)

def envelope(rows,trace,policy):
 # Optimistic reference. The audience may look at the draw, but only in this diagnostic.
 # Decisions treat every entered and eventually known record as if immediately available.
 # Unknowns never contribute to the known hit count. Allow either outcome in the dynamic program.
 # State=(trailing misses, already skipped in current run). For fixed misses + skip state
 # fewer skips dominates. The envelope never constrains observable actions with future labels.
 values=[{(0,False):0} for i in range(17)]; total=0;truths=[];n=0;opps=0
 for r,v in zip(rows,trace):
  if not r['native']:continue
  total+=1;ready=max(float(r['native_lift']),float(r['native_margin']))>1e-10
  allow=(policy=='all_slow' or (policy=='cue' and ready) or (policy=='evidence' and ready and v[4]>1.))
  opps+=int(allow and r['native']!=r['slow'])
  if r['truth']:
   y=list(map(int,r['truth'].split('-')))
   a=win(r['native'],y);b=win(r['slow'],y)if allow else 0
   n+=1;truths.append(max(a,b))
  else:a=1;b=0
  for limit,old in enumerate(values):
   out={}
   for (miss,spent),used in old.items():
    def put(key,c):
     if key[0]<=limit and c<=total//20:out[key]=min(c,out.get(key,c))
    if a or (miss>=3 and b):put((0,False),used)
    if not a or not r['truth'] or (miss>=3 and allow and not b):put((miss+1,spent),used)
    if miss>=3 and not spent:put((miss,True),used+1)
   values[limit]=out
 min_peak=next(i for i,x in enumerate(values)if x)
 return dict(menu=policy,executed=n,unknown=total-n,available_alts=opps,anytime_max_hits=sum(truths),anytime_known_peak=streak(truths)[0],optimistic_peak_with_one_skip=min_peak,skips_at_min_peak=min(values[min_peak].values()),feasible_six=int(bool(values[6])),min_skips_for_six=min(values[6].values(),default=''))
def audit():
 reach=[];signals=[]
 for mode in (C['clock'],C['secondary']):
  with (P.parents[1]/'selection'/('background_'+mode+'.csv')).open()as f:rows=list(csv.DictReader(f))
  parent=run(rows,'native')
  for policy in ('native','evidence','cue','all_slow'):
   reach.append(dict(clock=mode,**envelope(rows,parent,policy)))
  for p in range(5):
   for name in ('confirmed_three','confirmed_over','outside','pending'):
    active=[]
    for r,v in zip(rows,parent):
     if not (r['native'] and r['truth'] and (not p or int(r['part'])==p)):continue
     kind='pending' if v[3]else 'confirmed_three' if v[-1]==3 else 'confirmed_over'if v[-1]>3 else 'outside'
     if kind!=name:continue
     y=list(map(int,r['truth'].split('-')));a=win(r['native'],y);b=win(r['slow'],y)
     active.append([1,a,b,int(b>a),int(a>b),int(r['slow']!=r['native']),int(r['slow']!=r['native']and max(float(r['native_lift']),float(r['native_margin']))>1e-10),int(a==b==0)])
    counts=np.sum(active,axis=0).astype(int)if active else [0]*8
    signals.append(dict(clock=mode,part=p,group=name,**dict(zip('n parent slow saved lost alternative positive_cue both_miss'.split(),counts))))
 save('bound.csv',reach);save('starts.csv',signals)
if __name__=='__main__':main();audit()
