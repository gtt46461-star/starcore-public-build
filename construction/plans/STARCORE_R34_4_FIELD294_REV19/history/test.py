"""Bounded historical falsification experiment. Never issue live forecasts, orders or certificates."""
from collections import Counter
from pathlib import Path as P
import argparse,hashlib,json,itertools,math
NAMES=['frequency','trend','gap','last_value_transition','rank_transition','co_occurrence',
       'peer_neighborhood','reversal','permutation_move','alternation']
def check(t,m):
 if not t:raise ValueError(m)
def datasets(path):
 b=path.read_bytes()
 d=next(x for x in json.loads(b)['recentEvidence'] if x['table']=='draws')
 rows=sorted(d['rows'],key=lambda x:int(x['open_time']))
 check(d['complete'] and len(rows)==len(set(x['issue'] for x in rows))==5000,'sample')
 ret=[]
 for x in rows:
  y=tuple(int(x['n'+str(k)])-1 for k in range(1,11))
  t=int(x['open_time']);f=int(x['first_seen_at'])
  check(x['dirty']=='0' and sorted(y)==list(range(10)) and f>=t and (not ret or ret[-1][0]<t),'invalid draw')
  ret.append((t,f,y))
 return ret
def eligible(d,start,end):
 ok=[];why=Counter()
 for i in range(start,end):
  if i<32:why['warmup']+=1;continue
  cut=d[i][0]-5000;past=d[i-32:i]
  if any(v[0]!=d[i][0]-(32-j)*60000 for j,v in enumerate(past)):why['historyGap']+=1
  elif any(v[1]>=cut for v in past):why['inputNotSeen']+=1
  elif end!=5000 and d[i][1]>=d[end][0]-5000:why['labelNotSeenByTrainingBoundary']+=1
  else:ok.append(i)
 check(len(ok)+sum(why.values())==end-start,'accounting')
 return ok,dict(why)
def features(d,i):
 # No label passed. Each cell is calculated for a candidate value, using only its earlier positions.
 a=[r[2] for r in d[i-32:i]];pos=[{x:j for j,x in enumerate(r)} for r in a]
 x=a[-1][0];out=[]
 for z in range(10):
  p=[r[z] for r in pos]
  prior=[int(r[0]==z) for r in a];hist=sum(prior)
  out.append((min(hist,6),sum(prior[-8:])*4-hist,
      min(12,next((k for k,x in enumerate(reversed(prior)) if x),32)),
      (x,z),p[-1],sum(prior[j] for j in range(1,32) if a[j-1][0]==x),
      sum(int(q<=2) for q in p[-6:]),int(p[-1]>p[-2] and p[-2]<p[-3]),
      (p[-1]-p[-2])%10,sum(prior[-8::2])-sum(prior[-7::2])))
 return out
def train(d,idx):
 hits=[Counter() for _ in NAMES];counts=[Counter() for _ in NAMES]
 for i in idx:
  f=features(d,i);y=d[i][2][0]
  for j in range(len(NAMES)):
   counts[j].update(r[j] for r in f);hits[j][f[y][j]]+=1
 return hits,counts
def ranks(model,d,i):
 h,n=model;f=features(d,i)
 order=[]
 for j in range(len(NAMES)):
  def score(z):
   cell=f[z][j]
   return (h[j][cell]+1)*1000000//(n[j][cell]+10)
  s=[score(z) for z in range(10)]
  # Equal observed values receive equal rank. Never use today's outcome as a tiebreaker.
  order.append([sum((q<a)-(q>a) for q in s) for a in s])
 # Immutable tiebreaker, shared across candidates.
 tie=[hashlib.sha256(f'{d[i][0]}|historical-reference|{z}'.encode()).digest() for z in range(10)]
 return order,tie
def three(mat,s):
 order,tie=mat
 return tuple(sorted(sorted(range(10),key=lambda z:(-sum(order[j][z] for j in s),tie[z]))[:3]))
def label(s):return '+'.join(NAMES[j] for j in s) or 'fixed_hash_control'
def make(i,j):return tuple(sorted(set([i,j])))
def metrics(d,idx,keys,model):
 predictions={k:[]for k in keys}
 for i in idx:
  mat=ranks(model,d,i)
  for k in keys:predictions[k].append(three(mat,k))
 # Scoring is separate. Earlier test outcomes can enter subsequent eligible inputs but never refit the model.
 def score(k):
  y=[int(d[i][2][0] in r) for i,r in zip(idx,predictions[k])]
  return dict(hits=sum(y),n=len(y),slices=[sum(y[j*len(y)//4:(j+1)*len(y)//4]) for j in range(4)])
 return predictions,{k:score(k) for k in keys}
def main(path):
 d=datasets(path/'DIAGNOSTIC_SCOPE.json')
 a,sa=eligible(d,0,3000);b,sb=eligible(d,3000,4000);c,sc=eligible(d,4000,5000)
 check(list(map(len,[a,b,c]))==[1619,493,629],'scope drift')
 m=train(d,a)
 keys=list(dict.fromkeys(make(i,j) for i in range(10)for j in range(10)))
 check(len(keys)==55,'commutative normalization')
 pred,dev=metrics(d,b,keys,m)
 seen=set();pool=[]
 for k in sorted(keys,key=lambda k:(len(k),label(k))):
  signature=tuple(pred[k])
  if signature not in seen:pool.append(k);seen.add(signature)
 # One locked candidate, no search on the last slice.
 winner=min(pool,key=lambda k:(-dev[k]['hits'],len(k),label(k)))
 targets=list(dict.fromkeys([winner,(),*((i,) for i in winner)]))
 out,hold=metrics(d,c,targets,m)
 # Counterfactual on all future rows. Today's time is available, results are not.
 mid=c[len(c)//2];d2=d[:mid]+[(t,f,tuple(reversed(y))) for t,f,y in d[mid:]]
 check(m==train(d2,a) and metrics(d2,b,keys,m)[0]==pred and ranks(m,d2,mid)==ranks(m,d,mid),'future dependency')
 n=len(c);s=hold[winner]['hits'];p=s/n;z=1.96
 bounds=[round((p+z*z/(2*n)+u*z*math.sqrt((p*(1-p)+z*z/(4*n))/n))/(1+z*z/n),6) for u in (-1,1)]
 control=out[()]
 same=sum(x==y for x,y in zip(out[winner],control))
 paired=Counter((int(d[i][2][0] in x),int(d[i][2][0] in y)) for i,x,y in zip(c,out[winner],control))
 return dict(scope='RETROSPECTIVE_DEVELOPMENT_ONLY_NOT_APP_PERFORMANCE_OR_NATURAL_FUTURE',
  sourceRows=len(d),gapEdges=sum(b[0]-a[0]!=60000 for a,b in zip(d,d[1:])),
  excluded=[sa,sb,sc],retained=[len(a),len(b),len(c)],candidateCells=[len(x)for x in m[1]],
  operators=len(NAMES),uniqueSyntax=len(keys),uniqueDevSequences=len(pool),winner=label(winner),development=dev[winner],
  heldLastSlice={label(k):v for k,v in hold.items()},sliceDenominators=[(j+1)*n//4-j*n//4 for j in range(4)],
  sameAsControl=same,hitOnly=[paired[1,0],paired[0,1]],descriptiveWilson95=bounds,
  futurePerturbationInvariant=True,certified=0,formalDecisions=0)
if __name__=='__main__':
 p=argparse.ArgumentParser()
 for k in ('source','candidate','plan','field'):p.add_argument('--'+k,type=P,required=True)
 print(json.dumps(main(p.parse_args().field),sort_keys=True,indent=2))
