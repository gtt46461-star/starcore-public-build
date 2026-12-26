"""Equal-slot recursive search with conditional position specialists. Aggregates only. No deployment."""
from forge29 import load414, verify_clock, need, eval_one, LAGS
from evolution_lab import digest
from collections import Counter
import sys,json
import numpy as np
F=[('lag',i) for i in LAGS]+[('reflect',i,j) for i,j in zip(LAGS,LAGS[1:]+LAGS[:1])]
ARMS=['reset','keep','source','law','learn','undo']
CASES=['null','same10','source20','law20','reset20']
SLOTS=40
PANELS=24

def cond(x):
    return (x[:,2,0]<5).astype(int)

def tokens(x):
    return np.concatenate([eval_one(x,f) for f in F],axis=1)

def synthetic(case,j):
    r=np.random.default_rng([3014,j])
    a=r.integers(16,size=(4,2));b=r.integers(10,size=(4,2))
    if case in ('source20','same10'):a[:]=a[0]
    if case in ('law20','same10'):b[:]=b[0]
    prob=0 if case=='null' else .1 if case=='same10' else .2
    dst=r.choice(10,2,replace=False)
    z=np.array([r.permutation(10) for _ in range(2484)])
    coins=r.random(2460)
    truth=[]
    for i in range(2460):
        t=i+24;g=int(z[t-3,0]<5);u=i//615
        d=dst[g];s=b[u,g];f=F[a[u,g]]
        p=z[t-f[1]]
        k=p[s] if len(f)==2 else p[np.argsort(z[t-f[2]])[p[s]]]
        if coins[i]<prob:
            l=int(np.argmax(z[t]==k))
            z[t,d],z[t,l]=z[t,l],z[t,d]
        truth.append((d,k,10*a[u,g]+s))
    x=z[np.arange(24,2484)[:,None]-np.arange(1,25)]
    tr=np.array(truth)
    need((tokens(x)[np.arange(len(x)),tr[:,2]]==tr[:,1]).all(),'constructor')
    need((np.sort(z,1)==np.arange(10)).all(),'permutations')
    return x,z[24:],(prob,tr[:,:2])

def plan(tape,state,arm):
    anchor,credit=state
    order=[]
    if anchor is not None and arm!='reset':
        order=[anchor]
        axis=('law' if credit>0 else 'source') if arm=='learn' else arm
        if axis=='undo':axis='source'
        if axis in ('source','law'):
            near=[i for i in tape if (i//10==anchor//10 if axis=='source' else i%10==anchor%10) and i!=anchor]
            order.extend(near[:9])
    pool=list(dict.fromkeys(order+tape))[:SLOTS]
    need(len(set(pool))==SLOTS,'slots')
    return sorted(pool)
def choose(x,y,pool,gate):
    # y only contains first 465 rows. No action or weight update from the review segment.
    need(len(x)==len(y)==465,'frozen')
    hit=tokens(x)[:,pool,None]==y[:,None,:]
    a=cond(x)==gate
    def mean(s):
        return (hit[s][a[s]].mean(0)-.1)/.9
    need(all(a[s].sum()>0 for s in (slice(240),slice(240,370),slice(370,465))),'empty state')
    n=a[:240].sum()
    w=np.clip(mean(slice(240))*n/(n+24),0.,.5)
    score=2*w*mean(slice(240,370))-w*w
    ix=np.unravel_index(np.argmax(score),score.shape)
    if score[ix]<=0 or (2*w[ix]*mean(slice(370,465))[ix]-w[ix]**2)<=0:return None
    return (pool[ix[0]],int(ix[1]),float(w[ix]))

def step(state,chosen):
    old,v=state
    if chosen is None:return None,v*.5
    new=chosen[0]
    if old is not None and old!=new:
        reward=int(old%10==new%10)-int(old//10==new//10)
    else:reward=0
    return new,v*.5+reward

def matrix(d,k,w):
    b=np.ones((10,10))/9
    b[d]=0;b[:,k]=0;b[d,k]=1
    return .1*(1-w)+w*b

def decide(x,models,random):
    site,order=random
    d=site.copy();w=np.zeros(len(x));k=np.full(len(x),-1)
    for g,spec in enumerate(models):
        if spec is None:continue
        col,dst,weight=spec
        m=cond(x)==g
        d[m]=dst;w[m]=weight;k[m]=tokens(x[m])[:,col]
    rank=order[np.arange(len(x)),d].copy()
    i=np.flatnonzero(w>0)
    rank[i,k[i]]=-1
    masks=np.argsort(rank,axis=1)[:,:3]
    mask=np.sum(1<<masks,axis=1)
    q=.30+.70*w
    return d,mask,q,k

def evaluate(a,y,truth):
    d,m,q,k=a
    hit=(m>>(y[np.arange(len(y)),d]))&1
    active=q>=.34
    expect=np.where(k<0,.3,np.where(y[np.arange(len(y)),d]==k,1,2/9))
    r=Counter(rows=len(y),hits=int(hit.sum()),act=int(active.sum()),act_hits=int(hit[active].sum()),
              resolved_site=int((k>=0).sum()),tie_mean_hits=float(expect.sum()),sum_q=float(q.sum()),
              sum_sq=float(((hit-q)**2).sum()),n_sites=len(set(d[k>=0])),n_masses=len(set(q)))
    if truth is not None:
        prob,p=truth
        inside=(m>>p[:,1])&1
        h=np.where(d==p[:,0],inside,(3-inside)/9)
        r.update(dict(oracle_hits=float((.3*(1-prob)+prob*h).sum())))
    return r,hit

def compare(a,b,h,l):
    x,m,q,_=a;z,n,p,_=b
    changed=(x!=z)|(m!=n)
    act=q>=.34;alt=p>=.34
    win=(l>h);loss=(l<h);joint=act&alt&changed
    need(not ((win|loss)&~changed).any(),'untraceable')
    return Counter(change=int(changed.sum()),site_change=int((x!=z).sum()),k3_change=int((m!=n).sum()),
        gain=int(win.sum()),loss=int(loss.sum()),flip=int((act!=alt).sum()),joint_change=int(joint.sum()),
        joint_gain=int((win&joint).sum()),joint_loss=int((loss&joint).sum()),
        delta10=int((((10*l-3)*alt)-((10*h-3)*act)).sum()))
def add(t,source):
    for k,v in source.items():t.setdefault(k,Counter()).update(v)
def tidy(t):
    return {k:{n:round(v,8) if isinstance(v,float) else v for n,v in q.items()} for k,q in t.items()}

def run(x,y,truth,j):
    state={name:[(None,0.),(None,0.)] for name in ARMS}
    result={};history=[]
    for u in range(4):
        r=np.random.default_rng([3015,j,u])
        base=u*615
        xx=x[base:base+465];yy=y[base:base+465]
        s=slice(base+465,base+615)
        order=r.integers(0,10,150),np.argsort(r.random((150,10,10)),axis=2)
        tape=[r.permutation(160).tolist() for g in range(2)]
        arms={};out={};hits={};plans={};choices={}
        state['undo']=state['learn'].copy()
        for name in ARMS:
            pools=[plan(tape[g],v,name) for g,v in enumerate(state[name])]
            chosen=[choose(xx,yy,p,g) for g,p in enumerate(pools)]
            state[name]=[step(v,c) for v,c in zip(state[name],chosen)]
            plans[name]=pools;choices[name]=chosen
            # Same-period review labels only enter evaluate after each arm has a frozen policy.
            out[name]=decide(x[s],chosen,order)
            arms[name],hits[name]=evaluate(out[name],y[s],None if truth is None else (truth[0],truth[1][s]))
        for n in ARMS:
            if n=='learn':continue
            a=compare(out[n],out['learn'],hits[n],hits['learn'])
            a['sets_changed']=sum(p!=k for p,k in zip(plans[n],plans['learn']))
            a['programs_changed']=sum(p!=k for p,k in zip(choices[n],choices['learn']))
            need(a['sets_changed']>=a['programs_changed'] and (a['programs_changed'] or a['change']==0),'chain')
            arms[n+'->learn']=a
        history.append({'round':u+1,'pool':digest(plans['learn']),'model':digest(choices['learn']),
                        'next':digest(state['learn']),'results':tidy(arms)})
        add(result,arms)
    return result,history

def audit(x,y):
    r=np.random.default_rng(3016)
    c=0
    for d in range(10):
        for k in range(10):
            for w in (0.,.02,.10,.50):
                q=matrix(d,k,w)
                need((q>=0).all() and all(np.allclose(q.sum(i),1) for i in (0,1)),'stochastic')
                masses=np.sort(q,1)[:,-3:].sum(1)
                need(np.isclose(masses.max(),.3+.7*w) and (w==0 or masses.argmax()==d),'position')
                for hit in (True,False):
                    a=r.permutation(10);l=np.argmax(a==k)
                    if (a[d]==k)!=hit:
                        s=l if hit else (d+1)%10
                        a[d],a[s]=a[s],a[d]
                    t=np.eye(10)[a]
                    need(np.isclose(((t-.1)**2-(t-q)**2).sum(),2*w*(int(hit)-.1)/.9-w*w),'skill')
                    c+=1
    left=run(x,y,None,0)
    zp=y.copy()
    for i in range(4):zp[i*615+465:(i+1)*615]=(zp[i*615+465:(i+1)*615]+1)%10
    right=run(x,zp,None,0)
    need(all(all(a[k]==b[k] for k in ('pool','model','next')) for a,b in zip(left[1],right[1])),'review use')
    # Reversible operator intervention on the same prefix, candidate order and costs.
    ex=(2,1.);t=r.permutation(160).tolist()
    need(plan(t,ex,'learn')!=plan(t,ex,'undo') and plan(t,ex,'undo')==plan(t,(2,0.),'learn'),'undo')
    return {'matrix_tests':c,'review_labels_held_features_fixed':True,'undo_set':True}
def main(path):
    ms=verify_clock(path)
    x,y,_=load414(path)
    checks=audit(x,y)
    r,h=run(x,y,None,0)
    obj=dict(cohort='414 DEV',min_ms=ms,history=tidy(r),rounds=h,checks=checks,panels=PANELS,slots=SLOTS,simulation={},promotions=0)
    for case in CASES:
        tot={};wins=[]
        for j in range(PANELS):
            q,_=run(*synthetic(case,j),j)
            add(tot,q)
            wins.append(q['learn']['hits']-q['source']['hits'])
        obj['simulation'][case]={'total':tidy(tot),'above_equal_below_source':[sum(np.sign(w)==s for w in wins) for s in [1,0,-1]]}
    print(json.dumps(obj,ensure_ascii=False,sort_keys=True,indent=2,default=int,allow_nan=False))

if __name__=='__main__':main(sys.argv[1])
