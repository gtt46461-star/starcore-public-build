"""Experimental residual timing. No tuning on the score of the current period."""
from slowstage.flow import *
from selection.score import rate,overlap,outcome
from fresh.evolve import roots,mutant,np
import csv
DAYS=np.array([60,360,1440]) # half lives in calendar minutes
def signs(r,x):
 def parse(k): return np.array([list(map(int,u[k].split('-')))for u in r])-1
 A,B=parse('natural'),parse('slow')
 def edge(z,a):return z[np.arange(len(r))[:,None],a[:,0,None],a[:,1:]].mean(1)
 v=roots(x)
 def contrast(y):return np.tanh(edge(y,B)-edge(y,A))
 return np.stack([contrast(t) for t in v]+[contrast(mutant(v[k],v[(k+3)%8],v[(k+5)%8],k%4)) for k in range(8)],axis=1).astype('f8')
def arrive(r):
 return np.array([int(a['seen']or 2**62) for a in r]),np.array([hit(a['slow'],a['truth'])-hit(a['natural'],a['truth']) if a['truth'] else 0 for a in r])
def scores(t,s,d,x):
 n=len(t);m=x.shape[1];v=np.zeros((3,m));mass=v.copy();q=np.zeros((n,3,m));prev=t[0];idx=np.argsort(s,kind='stable');j=0
 for i,now in enumerate(t):
  w=2.**((prev-now)/60000/DAYS)[:,None];prev=now
  v*=w;mass*=w
  while j<n and s[idx[j]]<now:
   k=idx[j];assert k<i;j+=1
   u=2.**((t[k]-now)/60000/DAYS)[:,None]
   v+=u*d[k]*x[k];mass+=u*x[k]**2
  q[i]=v*x[i]/(16+mass)
 return q
def evolve(mode,t,s,d,q):
 # Keep the incumbent plus four offspring. The past can nominate a parent only.
 forms=[q[:,2,:8].mean(1),q[:,0,8:].mean(1),q[:,1,:].mean(1),q[:,2,8:].mean(1)]
 out=np.zeros(len(t));tree=[];prev=0
 for g,k in enumerate(range(0,len(t),192)):
  v=np.flatnonzero((s[:k]<t[k]))[-768:]
  a=np.array([np.dot(f[v],d[v])/(1+np.linalg.norm(f[v]))for f in forms])
  first=int(a.argmax()) if len(v)>=96 else 0
  second=int(np.argmax(np.where(np.arange(len(a))!=first,a,-np.inf)))
  p,z=forms[first],forms[second]
  b=q[:,g%3,(g*3+1)%16];c=q[:,(g+1)%3,(g*5+7)%16]
  nxt=[p,.5*(p+z),.6*p+.4*z*np.tanh(50*b),.5*(p+b)-.3*c,.7*z-.3*p*np.tanh(30*c)]
  tree.append(dict(mode=mode,generation=g,known=len(v),parent=first,other=second,block=len(out[k:k+192]),score=float(a[first]),change=int(first!=prev)))
  out[k:k+192]=p[k:k+192];forms=nxt
 return out,tree
def run(mode,w,stats,edges,genes,audit,leads,checks):
 r=read(D/('lane_'+mode+'.csv'));s,d=arrive(r);t=np.array([int(u['cut'])for u in r]);assert np.all(np.diff(t)>0)
 x=signs(r,np.load(Path(w)/(mode+'.npy')));q=scores(t,s,d,x);z,tree=evolve(mode,t,s,d,q);genes.extend(tree)
 for h in np.linspace(1,len(r)-1,8,dtype=int):
  alt=d.copy();alt[s>=t[h]]=1-alt[s>=t[h]]
  check=scores(t,s,alt,x);replay,_=evolve(mode,t,s,alt,check)
  assert np.array_equal(replay[:h+1],z[:h+1]) and np.array_equal(check[:h+1],q[:h+1])
  checks.append(dict(mode=mode,rows=h+1,ok=1))
 strong=q.mean(2);pos=np.all(strong>0,1);neg=np.all(strong<0,1)
 # Use the loss run from prior committed actions only. Stop at missing or not yet arrived.
 previous=[];loss=[]
 for i,u in enumerate(r):
  l=0
  for k in reversed(previous):
   if s[k]>=t[i]or hit(r[k]['streak'],r[k]['truth']):break
   l+=1
  loss.append(l);base=u['selected'];a=u['natural'];b=u['slow'];use=u['why']=='slow'
  def swap(ok):return a if use and ok else base
  u.update(anchor=a if base else '',vote=swap(neg[i]),gene=swap(z[i]<0),
           joint=swap(neg[i]and z[i]<0),
           streak=(a if use and neg[i]and z[i]<0 else b if base and not use and pos[i]and z[i]>0 else base)if l>=3 else base)
  if base:previous.append(i)
  u.update(short=strong[i,0],mid=strong[i,1],long=strong[i,2],lineage=z[i],past_miss=l,
           signal='positive'if pos[i]else 'negative'if neg[i]else 'mixed')
  audit.append(dict(mode=mode,**u))
 for floor in [12,24]:
  for part in range(5):
   rows=[u for u in r if int(u['depth'])>=floor and (not part or int(u['part'])==part)]
   for key in ['front','slowbg','anchor','selected','vote','gene','joint','streak']:
    a=outcome(rows,key);b=outcome(rows,'selected')
    edges.append(dict(mode=mode,floor=floor,part=part,**overlap(a,b,key)))
    y=[i[0]for i in a.values()]
    stats.append(dict(mode=mode,floor=floor,part=part,rule=key,ready=len(rows),issued=sum(bool(u[key])for u in rows),**rate(y)))
 for offset in (0,1,5,10):
  index={clock(u['issue']):i for i,u in enumerate(r)}
  for sign in ('negative','mixed','positive'):
   for part in range(5):
    ids=[j for j,u in enumerate(r)if s[j]<2**62 and u['why']=='slow' and (not part or int(u['part'])==part)
         and (k:=index.get(clock(u['issue'])-60000*offset))is not None and r[k]['signal']==sign]
    leads.append(dict(mode=mode,offset=offset,sign=sign,part=part,n=len(ids),wins=sum(d[ids]>0),losses=sum(d[ids]<0),net=sum(d[ids])))
def main(w):
 result=[[]for _ in range(6)]
 for mode in modes:run(mode,w,*result)
 for file,rows in zip(['evolved_summary','paired','lineage','trace','leads','redact'],result):
  p=D/(file+'.csv') if file!='trace'else R/'STARCORE_Rev35_Trace.csv'
  save(p,rows)
  if file=='trace':p.write_bytes(b'\xef\xbb\xbf'+p.read_bytes())
if __name__=='__main__':main(sys.argv[1])
