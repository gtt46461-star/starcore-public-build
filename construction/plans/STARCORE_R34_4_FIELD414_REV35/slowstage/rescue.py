"""Third, distinct position when both routes fail. Shadow only. No labels from future rows."""
from slowstage.flow import *
from fresh.evolve import roots,mutant,np
from selection.score import rate
def propose(x,t,s,y,bad,rows):
 m=roots(x);m+=[mutant(m[k],m[(k+3)%8],m[(k+5)%8],k%4) for k in range(8)]
 fields=np.stack(m,1).astype('f8');history=np.argsort(s,kind='stable');ptr=0;last=t[0]
 weight=np.zeros(16);n=0;out=[]
 for i,r in enumerate(rows):
  now=t[i];d=2.**((last-now)/86400000);weight*=d;n*=d;last=now
  while ptr<len(t) and s[history[ptr]]<now:
   k=history[ptr];ptr+=1;assert k<i
   if not bad[k]:continue
   # Learn only on past simultaneous misses. Include all ten positions.
   w=2.**((t[k]-now)/86400000);n+=w
   weight+=w*fields[k][:,np.arange(10),y[k]].mean(1)
  # Ensure each proposed position differs from both old positions.
  z=np.tensordot(weight/(n+16),fields[i],axes=(0,0));idx=np.argsort(-z,kind='stable')[:,:3]
  score=np.take_along_axis(z,idx,axis=1).sum(1)
  for key in ['natural','slow']:score[int(r[key].split('-')[0])-1]=-np.inf
  a=int(score.argmax());out.append('-'.join(str(j+1) for j in [a,*sorted(idx[a])]) if n>=1 and score[a]>0 else '')
 return out
def study(mode,w,out,trace):
 rows=read(D/('lane_'+mode+'.csv'));x=np.load(Path(w)/(mode+'.npy'))
 t=np.array([int(r['cut'])for r in rows]);s=np.array([int(r['seen'] or 2**62)for r in rows])
 y=np.array([list(map(int,r['truth'].split('-')))if r['truth']else [0]*10 for r in rows])-1
 bad=np.array([bool(r['truth'])and not(hit(r['natural'],r['truth'])or hit(r['slow'],r['truth']))for r in rows])
 c=propose(x,t,s,y,bad,rows)
 for i in [len(rows)//3,2*len(rows)//3,len(rows)-1]:
  y2=y[:i+1].copy();y2[s[:i+1]>=t[i]]=-1
  assert c[:i+1]==propose(x[:i+1],t[:i+1],s[:i+1],y2,bad[:i+1]&(s[:i+1]<t[i]),rows[:i+1])
 for depth in [12,24]:
  acts=[];ids=[]
  for i,r in enumerate(rows):
   if not r['selected'] or int(r['depth'])<depth:continue
   loss=0
   for k,j in zip(reversed(ids),reversed(acts)):
    if s[k]>=t[i]or hit(j,rows[k]['truth']):break
    loss+=1
   pick=c[i]if loss>=3 and c[i]else r['selected']
   ids.append(i);acts.append(pick);trace.append(dict(mode=mode,depth=depth,issue=r['issue'],preloss=loss,third=c[i],pick=pick))
  for part in range(5):
   saved=cost=both_miss=rescued=0;u=[];v=[];oracle=[];sw=0
   for i,j in zip(ids,acts):
    r=rows[i]
    if (part and int(r['part'])!=part)or not r['truth']:continue
    a=hit(r['selected'],r['truth']);b=hit(j,r['truth']);sw+=int(j!=r['selected'])
    saved+=int(b>a);cost+=int(b<a);u.append(a);v.append(b)
    third=int(bool(c[i]) and hit(c[i],r['truth']));rescued+=int(bad[i]and third);both_miss+=int(bad[i])
    oracle.append(int(not bad[i]or third))
   out.append(dict(mode=mode,depth=depth,part=part,n=len(u),base=sum(u),joint_miss=both_miss,third_hits_on_joint=rescued,oracle_longest=rate(oracle)['longest'],changed=sw,saved=saved,lost=cost,hits=sum(v),longest=rate(v)['longest']))
if __name__=='__main__':
 out=[];trace=[]
 for mode in modes:study(mode,sys.argv[1],out,trace)
 save(D/'rescue.csv',out);save(D/'third_trace.csv',trace)
