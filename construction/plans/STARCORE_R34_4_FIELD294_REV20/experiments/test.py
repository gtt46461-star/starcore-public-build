"""Expanding-window retrospective laboratory. No device, certificates, or next-draw outputs."""
import argparse,collections,hashlib,importlib.util,json,math
from pathlib import Path
def load(plan):
 s=importlib.util.spec_from_file_location('hist',plan/'history/test.py')
 m=importlib.util.module_from_spec(s);s.loader.exec_module(m)
 return m
def check(value,msg):
 if not value:raise ValueError(msg)
def dot(a,b):return sum(x*y for x,y in zip(a,b))
def soft(s):
 top=max(s);p=[math.exp(x-top) for x in s];z=sum(p)
 return [x/z for x in p]
def data(d,i):
 # The current draw is not an argument to vectors().
 return vectors([a[2] for a in d[i-32:i]])
def vectors(h):
 out=[]
 check(len(h)==32,'length')
 for x in range(10):
  v=[r.index(x) for r in h];w=[int(p==0) for p in v]
  gap=next((j for j,k in enumerate(reversed(w)) if k),32)
  out.append([sum(w)/8-.4,(4*sum(w[-8:])-sum(w))/8,gap/16-1,
     (v[-1]-4.5)/5,(v[-1]-v[-2])/10,
     (sum(t<3 for t in v[-6:])-1.8)/3,
     (sum(w[-8::2])-sum(w[-7::2]))/3,
     sum(w[j] for j in range(1,32) if h[j-1][0]==h[-1][0])/3,
     int(w[-1]),int(v[-1]>v[-2] and v[-2]<v[-3])-.3])
 return out
def evaluate(w,x):
 if len(w)==10:return soft([dot(w,r) for r in x]),None
 hidden=[[math.tanh(dot(w[j:j+10],r)) for j in (0,10,20,30)] for r in x]
 return soft([dot(w[40:],r) for r in hidden]),hidden
def gradient(w,x,y):
 p,h=evaluate(w,x);p[y]-=1
 if h is None:return [dot(p,c) for c in zip(*x)]
 g=[]
 for j in range(4):
  delta=[a*w[40+j]*(1-r[j]**2) for a,r in zip(p,h)]
  g.extend(dot(delta,c) for c in zip(*x))
 return g+[dot(p,c) for c in zip(*h)]
def fit(obs,n):
 w=[0.]*10 if n==10 else [((i*71+33)%97-48)/160 for i in range(n)]
 for _ in range(2):
  for j in range(0,len(obs),32):
   b=obs[j:j+32]
   g=[gradient(w,x,y) for x,y in b]
   w=[t-.12*(sum(s)/len(b)+.02*t) for t,s in zip(w,zip(*g))]
 return w
def numeric(x,y):
 worst=0
 for n in (10,44):
  w=[(j%7-3)/16 for j in range(n)]
  for i,a in enumerate(gradient(w,x,y)):
   def loss(t):
    v=w[:];v[i]+=t
    return -math.log(evaluate(v,x)[0][y])
   worst=max(worst,abs((loss(.00001)-loss(-.00001))/.00002-a))
 check(worst<1e-7,'gradient')
 return 54
def histo(d,ids):
 v=[[1]*10 for _ in range(10)];a=[1]*10
 for i in ids:
  y=d[i][2][0];v[d[i-1][2][0]][y]+=1;a[d[i-1][2].index(y)]+=1
 return v,a
def norm(q):return [u/sum(q) for u in q]
def scores(weights,last,x):
 (v,a),lin,nn=weights
 u=norm(v[last[0]]);b=norm([a[last.index(z)] for z in range(10)])
 freq=norm([8*(r[0]+.4)+2 for r in x])
 repeat=soft([-.35*r[2] for r in x])
 l=evaluate(lin,x)[0];m=evaluate(nn,x)[0]
 hybrid=norm([math.sqrt(s*t) for s,t in zip(b,m)])
 return dict(value_transition=u,source_position=b,local_count=freq,waiting_time=repeat,
             linear=l,hidden=m,product=hybrid)
def row(d,i,w,x):
 order=sorted(range(10),key=lambda z:hashlib.sha256(f'{d[i][0]}|historical-reference|{z}'.encode()).digest())
 ref=frozenset(order[:3])
 r={}
 for name,p in scores(w,d[i-1][2],x).items():
  check(abs(sum(p)-1)<1e-9 and all(t>=0 for t in p),'distribution')
  ids=frozenset(sorted(order,key=lambda z:-p[z])[:3])
  r[name]=(round(sum(p[z] for z in sorted(ids)),12),ids,ref)
 return r
def account(d,first,last,border):
 ids=[];bad=collections.Counter()
 for i in range(first,last):
  if i<32:bad['warmup']+=1
  elif d[i][0]-d[i-32][0]!=32*60000 or any(d[k][0]-d[k-1][0]!=60000 for k in range(i-31,i+1)):bad['gap']+=1
  elif max(a[1] for a in d[i-32:i])>=d[i][0]-5000:bad['hiddenInput']+=1
  elif border is not None and d[i][1]>=d[border][0]-5000:bad['lateLabel']+=1
  else:ids.append(i)
 check(len(ids)+sum(bad.values())==last-first,'denominator')
 return ids,dict(used=len(ids),other=bad)
def metrics(s):
 n=len(s);hits=sum(x[0] for x in s);control=sum(x[1] for x in s)
 avg=lambda v:round(sum(v)/n,7) if n else None
 loss=mx=0
 for hit,c,p in s:
  loss=0 if hit else loss+1;mx=max(loss,mx)
 return dict(n=n,hits=hits,control=control,onlyModel=sum(h>c for h,c,p in s),
  onlyControl=sum(h<c for h,c,p in s),longestLoss=mx,rate=avg(h for h,c,p in s),
  meanConfidence=avg(p for h,c,p in s),excess=avg(h-c for h,c,p in s),
  brier=avg((p-h)**2 for h,c,p in s),vsConstantBrier=avg((p-h)**2-(.30-h)**2 for h,c,p in s))
def main(field,plan):
 d=load(plan).datasets(field/'DIAGNOSTIC_SCOPE.json')
 x={};windows=[];pool=collections.defaultdict(list);series=collections.defaultdict(list)
 blocked=[];behaviour=collections.defaultdict(list);digest=hashlib.sha256()
 for j in range(5):
  b=2500+500*j
  tr,tc=account(d,0,b-500,b-500);cal,cc=account(d,b-500,b,b);test,ec=account(d,b,b+500,None)
  check(all([tr,cal,test]) and max(tr)<min(cal)<=max(cal)<min(test),'boundaries')
  for i in tr+cal+test:
   if i not in x:x[i]=data(d,i)
  train=[(x[i],d[i][2][0]) for i in tr]
  w=(histo(d,tr),fit(train,10),fit(train,44))
  check(w[1]!=[0.]*10 and any(t!=((i*71+33)%97-48)/160 for i,t in enumerate(w[2])),'learner')
  prior={i:row(d,i,w,x[i]) for i in cal}
  def obs(i,e):
   y=d[i][2][0];p,ids,ref=e
   return int(y in ids),int(y in ref),p
  ranks={k:metrics([obs(i,v[k]) for i,v in prior.items()]) for k in prior[cal[0]]}
  champion=min(ranks,key=lambda k:(-ranks[k]['hits'],ranks[k]['brier'],k))
  # All selection and thresholds locked before observing any evaluation outcomes.
  thresholds={}
  for k in ranks:
   pts=sorted([r[k][0] for r in prior.values()],reverse=True)
   thresholds[k]={str(t):pts[math.ceil(t*len(pts)/100)-1] for t in (15,30,100)}
   thresholds[k]['100']=0.
  future={i:row(d,i,w,x[i]) for i in test}
  mid=test[len(test)//2];alt=d[:mid]+[(t,f,tuple(reversed(z))) for t,f,z in d[mid:]]
  check(histo(alt,tr)==w[0] and all(data(alt,i)==x[i] and d[i][2]==alt[i][2] for i in tr+cal)
        and row(alt,mid,w,data(alt,mid))==future[mid],'lookahead')
  for k in ranks:
   pts=[r[k][0] for r in prior.values()]
   if len(set(pts))==1:blocked.append(dict(window=j+1,method=k,reason='FLAT_CONFIDENCE'))
  for k in list(ranks)+['prior_best']:
   src=champion if k=='prior_best' else k
   for t,limit in thresholds[src].items():
    group=k+'@'+t
    rows=[]
    for i in test:
     z=future[i][src];act=z[0]>=limit
     behaviour[group].append(tuple(sorted(z[1])) if act else ())
     if act:rows.append(obs(i,z))
    series[group].append(metrics(rows));pool[group]+=rows
  windows.append(dict(window=j+1,train=tc,calibration=cc,test=ec,winner=champion,
       previous=ranks[champion],next=series['prior_best@100'][-1],
       confidenceCuts={k:{t:round(v,8) for t,v in limits.items()} for k,limits in thresholds.items()}))
 for key in sorted(behaviour):digest.update(json.dumps(behaviour[key]).encode())
 n=sum(z['test']['used'] for z in windows)
 results={}
 for k,vals in pool.items():
  z=metrics(vals);z.update(calendarFraction=round(len(vals)/2500,6),eligibleFraction=round(len(vals)/n,6),
    beatsControlBlocks=sum(r['hits']>r['control'] for r in series[k]),blocks=series[k])
  check(z['hits']-z['control']==z['onlyModel']-z['onlyControl'],'paired')
  results[k]=z
 return dict(scope='REUSED_HISTORY_DEVELOPMENT_ONLY',baseline=.30,folds=windows,calendar=2500,eligible=n,
  scorecards=results,configurations=len(pool),policies=8,behaviours=len(set(map(tuple,behaviour.values()))),
  fingerprint=digest.hexdigest(),gradientCoordinates=numeric(*train[0]),counterfactualChecks=5,
  flatCuts=blocked,allBlocksAboveControl=[k for k,v in results.items() if v['beatsControlBlocks']==5],
  qualityProxy=[k for k,v in results.items() if v['n']>=250 and v['rate']>=.34 and v['longestLoss']<=6 and v['beatsControlBlocks']==5],
  certified=0,generatedReal=0)
if __name__=='__main__':
 p=argparse.ArgumentParser()
 for k in ('source','candidate','plan','field'):p.add_argument('--'+k,type=Path,required=True)
 a=p.parse_args()
 print(json.dumps(main(a.field,a.plan),sort_keys=True,indent=2,allow_nan=False))
