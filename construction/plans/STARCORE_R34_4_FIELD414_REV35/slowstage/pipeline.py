"""Causal clock interventions. Never use later eligibility, the later action or later scores for an early decision."""
from slowstage.flow import *
from selection.compare import up,Chart,model_score,block,np,slow,parse,asc,joint
from selection.score import rate,overlap,outcome
import csv,os,json
def assemble(mode):
 risk=up.load('risk.json');z=[];raw=[];alerts=[];frames=[];idx=[];ch={}
 js=read(D/(mode+'.csv'))
 for (early,(r,p,part,a,b)),j in zip(stages(mode),js,strict=True):
  assert r['issue']==j['issue']and r['cut']==int(j['cut'])and int(j['last'])<r['cut']
  if r['issue']<'202611240132':continue
  assert risk['last_seen']<r['cut']
  r.update(early=early,alarm=0,score=0.,x=None)
  for field in ['natural','on','off','last','state','weight']:r[field]=j[field]
  if b-a>=48:
   idx.append(len(z));alerts.append([v for _,_,v in part[b-48:b]])
  if early and r['due']>=T:
   if p not in ch:ch[p]=Chart([v for _,_,v in part])
   r['x']=ch[p].frame(a,b)
  z.append(r);raw.append([v for _,_,v in reversed(part[b-12:b])])
 sc=model_score(block(np.array(alerts).reshape(-1,8,10)).reshape(-1,6,17),risk)[:,6]
 for i,v in zip(idx,sc):z[i].update(score=float(v),alarm=int(v>=risk['warning_thresholds'][6]))
 assert len(z)==6433 and z[2599]['due']<T<=z[2600]['due']
 return z,np.array(raw)-1
def law(z,h,hide=None):
 t=np.array([r['cut']for r in z]);due=np.array([r['due']for r in z]);seen=np.array([r['seen']or 2**62 for r in z])
 y=np.array([parse(r['truth'])if r['truth']else [-1]*10 for r in z])
 if hide is not None:
  blocked=seen>=hide;seen[blocked]=2**62;y[blocked]=-1
 return slow(h,t,seen,y,due)
def design(z,tape,include_late,clock_adjust):
 a,b,s,post,recent=tape;last=-10**16;conditions=[];probs=[];anchors=[];out=[];cells=[]
 for i in range(2600,len(z)):
  r=z[i];early=r['early'];alarm=r['alarm'];diff=r['on']!=r['off']
  if not early and not include_late:continue
  pulse=alarm and diff
  if pulse:last=r['due']
  if not early:continue
  assert r['latest']<r['cut'] and recent[i]<r['cut'] and int(r['last'])<r['cut']
  age=r['due']-last;follow=0<age<=600000
  gap=min(1,((r['due']-5000 if clock_adjust else r['cut'])-r['latest'])/60000.)
  assert 0<gap<=1
  conditions.append([1,alarm,diff,pulse,follow,gap])
  base=parse(r['natural']);anchors.append(base)
  pa,pb,px=joint(a[i],b[i],base,s[i:i+1])
  probs.append([(post[i]*v).sum() for v in (pa,pb[:,0],px[:,0])])
  cells.append(r['x']);out.append(dict(issue=r['issue'],cut=r['cut'],last=max(int(recent[i]),r['latest'],int(r['last'])),depth=r['history'],natural=r['natural'],slow=asc(s[i]),age=age if age<=600000 else -1,risk=r['score'],alarm=alarm,diff=int(diff),gap=gap))
 x=np.array(cells);A=np.array(anchors);B=np.array([parse(r['slow'])for r in out]);desc=np.concatenate([up.fields(x[i:i+96],A[i:i+96],B[i:i+96])for i in range(0,len(out),96)])
 c=up.load('challenger.json');m=up.margins(c,np.array(conditions),desc)
 p,q,both=np.array(probs).T;w=c['multiplier'];delta=(q-both-w*(p-both))/(1+(w-1)*p)
 for i,r in enumerate(out):
  why='pulse'if r['age']==0 else 'follow'if r['age']>0 else 'slow'if m[i]>1e-10 and delta[i]>1e-10 else 'skip'
  if r['cut']<=1795651258000:why='skip'
  r.update(p=p[i],q=q[i],both=both[i],margin=m[i],delta=delta[i],why=why,selected=r['slow'] if why=='slow'else ''if why=='skip'else r['natural'])
 return out,x
def report(mode,mat,stats,pairs):
 org=mat['front']
 for key,rows in mat.items():
  for member in [0,1,2,3,4]:
   known=[r for r in rows if r['truth']and(not member or member==int(r['part']))]
   for branch in ['all','slow']:
    ids=[r for r in known if r['selected']and(branch=='all'or r['why']=='slow')]
    h=[hit(r['selected'],r['truth'])for r in ids]
    stats.append(dict(mode=mode,rule=key,part=member,branch=branch,eligible=len(known),registered=sum(bool(r['selected']) and (branch=='all'or r['why']=='slow')for r in rows if not member or member==int(r['part'])),natural=sum(hit(r['natural'],r['truth'])for r in ids),**(rate(h) if h else dict(n=0,hits=0,rate='',low='',high='',longest=''))))
  for branch in ['all','slow']:
   def choices(q):return outcome([r for r in q if branch=='all'or r['why']=='slow'],'selected')
   pairs.append(overlap(choices(rows),choices(org),mode+'_'+key+'_'+branch))
  org=rows
def run(mode,where,stats,pairs):
 z,h=assemble(mode);model=law(z,h);mat={};R0=read(S/('stream_'+mode+'.csv'));R1=read(S/('background_'+mode+'.csv'))
 for typ,stream in [('front',R0),('slowbg',R1)]:
  mat[typ]=[dict(issue=r['issue'],why=r['native_reason'],selected=r['native'],natural=r['natural'],slow=r['slow']) for r in stream]
 for name,pulse,standard in [('expertbg',False,False),('pulsebg',True,False),('all',True,True)]:
  mat[name],x=design(z,model,pulse,standard)
 q=mat['all'];assert len(q)==len(R1)
 # Remove all observations received at or after a cut, rerun classification on the prefix.
 for n in [len(q)//3,2*len(q)//3,len(q)-1]:
  t=q[n]['cut'];k=next(i for i,r in enumerate(z)if r['cut']==t)+1
  u=law(z[:k],h[:k],t);check,_=design(z[:k],u,True,True)
  assert len(check)==n+1
  for a,b in zip(check,q):
   assert a['selected']==b['selected'] and a['slow']==b['slow']and a['last']==b['last']and abs(a['delta']-b['delta'])<1.e-12
 for name,rows in mat.items():
  for a,b in zip(rows,R1,strict=True):
   assert a['issue']==b['issue']
   if name not in ['front','slowbg']:assert a['slow']==b['slow']
   a.update(part=b['part'],truth=b['truth'],seen=b['seen'])
 for i,u in enumerate(q):
  for label,rows in mat.items():
   if label!='all':u[label]=rows[i]['selected'];u[label+'_why']=rows[i]['why']
  assert u['last']<u['cut']
 save(D/('lane_'+mode+'.csv'),q);np.save(Path(where)/(mode+'.npy'),x)
 report(mode,mat,stats,pairs)
 for a in stats:
  if not a['part']and a['mode']==mode:print(mode,a['rule'],a['branch'],a['n'],a['hits'],a['longest'],a['natural'],flush=True)
if __name__=='__main__':
 stats=[];pairs=[];Path(sys.argv[1]).mkdir(exist_ok=True,parents=True)
 for mode in modes:run(mode,sys.argv[1],stats,pairs)
 save(D/'stages.csv',stats);save(D/'overlap.csv',pairs)
