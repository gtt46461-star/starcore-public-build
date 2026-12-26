"""A shared set network on the same frozen 414 offers. DEV aggregation only."""
import sys,json
import selector31 as old
from selector31 import np,need
from collections import Counter

SEEDS=list(range(3104,3112))
N=len(SEEDS);P=8
F=14
ETA=.08
T=600
L=len(old.LABELS)

def initial():
    # The same starts are used for end-to-end training and fixed random features.
    bank=[]
    for seed in SEEDS:
        r=np.random.default_rng(seed)
        bank.append([r.normal(size=(F,12))/np.sqrt(F),r.normal(size=(37,8))/np.sqrt(37),np.zeros((9,1))])
    return [np.stack([m[i] for m in bank+bank]) for i in range(3)]

def canonical(src,ticket):
    need(len(src)==len(ticket),'pair length')
    ids={}
    for j,a in zip(src,ticket):
        need(isinstance(j,(int,np.integer)) and isinstance(a,(int,np.integer)),'tag')
        j=int(j);a=int(a)
        need(0<=j<L and 0<=a>>10<10 and (a&1023).bit_count()==3,'offer')
        need(ids.setdefault(j,a)==a,'conflicting reissue')
    need(len(ids)==L,'lost source')
    return np.array([ids[i] for i in range(L)])

def encode(a,state,c):
    action,inverse=np.unique(a,return_inverse=True)
    # Each distinct action contributes once. A distinct source supports a ticket at most once.
    mask=action[:,None]==a
    counts=mask.sum(1)
    values=[]
    for score in (state-.3)*5.:
        values.extend([(mask@score)/counts,np.where(mask,score,-np.inf).max(1),np.where(mask,score,np.inf).min(1)])
    common=old.BITS[(action[:,None]&action)&1023]/3.
    same=(action[:,None]>>10)==(action>>10)
    np.fill_diagonal(common,0);np.fill_diagonal(same,False)
    k=max(len(action)-1,1)
    overlap=same*common
    z=np.column_stack(values+[counts/L,same.sum(1)/k,overlap.max(1),overlap.sum(1)/k,common.sum(1)/k,
             np.full(len(action),2*(c%2)-1),np.full(len(action),2*(c//2)-1),np.ones(len(action))])
    need(z.shape==(len(action),F),'features')
    return action,inverse,z

def forward(z,m):
    a,b,d=m
    h=np.tanh(z@a);mu=h.mean(1,keepdims=True)
    pooled=np.concatenate([h,np.broadcast_to(mu,h.shape),h*mu,np.ones_like(h[:,:,:1])],2)
    y=np.tanh(pooled@b)
    e=np.concatenate([y,np.ones_like(y[:,:,:1])],2)
    q=1/(1+np.exp(-(e@d+np.log(3/7))))
    return q[:,:,0],(h,mu,pooled,y,e)
def trans(x):return x.transpose(0,2,1)
def backward(z,m,storage,q,label):
    a,b,d=m
    h,mu,p,y,e=storage
    r=(q-label)[...,None]/len(label)
    dv=(r@trans(d[:,:-1]))*(1-y*y)
    g=dv@trans(b[:,:-1])
    left,group,product=np.split(g,3,axis=2)
    dh=(left+product*mu+(group+product*h).mean(1,keepdims=True))*(1-h*h)
    return [z.T@dh,trans(p)@dv,trans(e)@r]

def test(v,c,y):
    m=[z[:1].copy() for z in initial()]
    m[-1][0,:,0]=np.linspace(-.1,.15,9)
    a,_,x=encode(v[0],np.linspace(.1,.5,2*L).reshape(2,L),c[0])
    label=((a&1023)>>y[0,a>>10])&1
    q,storage=forward(x,m)
    need(np.max(np.abs(q-forward(x[::-1],m)[0][:,::-1]))<1e-12,'permutation')
    grad=backward(x,m,storage,q,label)
    def loss():
        p=forward(x,m)[0]
        return np.mean(-label*np.log(p)-(1-label)*np.log1p(-p))
    for k,w in enumerate(m):
        for j in np.ndindex(w.shape):
            t=w[j];w[j]=t+1e-5;a=loss();w[j]=t-1e-5;b=loss();w[j]=t
            need(abs((a-b)/2e-5-grad[k][j])<1.e-7,'derivative')
    try:
        canonical(list(range(L))+[0],list(v[0])+[next(a for a in v[0] if a!=v[0,0])])
    except ValueError as err:
        need(str(err)=='conflicting reissue','conflict reason')
    else:raise ValueError('conflict accepted')
    return sum(x.size for x in m)

def replay(v,c,y,mode='base'):
    bank=initial();score=np.full((2,L),.3)
    eta=1-np.exp2(-1/np.array([12.,80.])[:,None])
    logits=[];selections=[]
    sources=np.arange(L)
    if mode=='repeat':sources=np.r_[sources[::-1],[0,0,5,2]]
    for i,cell in enumerate(c):
        a=canonical(sources,v[i,sources])
        u,inv,x=encode(a,score,cell)
        p,memo=forward(x,bank)
        # Each network's next prediction, then the probability average, then the historical-credit control.
        selected=np.r_[p.argmax(1),p[:N].mean(0).argmax(),p[N:].mean(0).argmax(),(x[:,0]+x[:,3]).argmax()]
        selections.append(u[selected]);logits.append(p[:,inv])
        # Only after making the decision, update with every distinct candidate's full-information label.
        goal=((u&1023)>>y[i,u>>10])&1
        grad=backward(x,bank,memo,p,goal)
        for k in range(3):
            end=2*N if k==2 else N
            bank[k][:end]-=ETA*grad[k][:end]
        score+=eta*(goal[inv]-score)
    return np.stack(selections,axis=1),np.stack(logits,axis=1)

def compare(x,h,a,b):
    need(not np.any((x==a)&(h!=b)),'pair')
    return {'change':int((x!=a).sum()),'saved':int((b>h).sum()),'lost':int((b<h).sum())}
def summary(v,y,s,p):
    h=old.g.hit(s.T,y).T;origin=old.g.hit(v,y)
    anchor=origin[:,1];common=(origin[:,:2].sum(1)==0)
    mass=np.vstack([p.max(2),p[:N].mean(0).max(1),p[N:].mean(0).max(1)])
    res={}
    for j,k in enumerate(['full','head_only','full_mean','head_mean','history_only']):
        idx=[slice(N),slice(N,2*N),slice(2*N,2*N+1),slice(2*N+1,2*N+2),slice(2*N+2,None)][j]
        r=h[idx];o=s[idx]
        z=dict(hits=r.sum(1).tolist(),avg=round(float(r.sum(1).mean()),8),
            from_learn=compare(v[:,1],anchor,o,r),
            rescued_on_common=r[:,common].sum(1).tolist(),lost_outside=(1-r[:,~common]).sum(1).tolist())
        if j<4:
            prob=mass[idx]
            high=prob>=.34
            z.update(mean_mass=round(float(prob.mean()),8),sse_per_row=round(float(np.mean((r-prob)**2)),8),
                     high=int(high.sum()),high_hits=int(r[high].sum()))
        res[k]=z
        need(np.all(r.sum(1)==r[:,common].sum(1)+(T-common.sum())-(1-r[:,~common]).sum(1)),'partition')
    res.update(head_to_full=compare(s[N:2*N],h[N:2*N],s[:N],h[:N]),common=int(common.sum()),anchor=int(anchor.sum()))
    return res

def main(path):
    v,c,y=old.collect(path)
    need(v.shape==(T,L) and min(map(lambda z:len(set(z)),v))>=2,'archive')
    s,p=replay(v,c,y)
    dup,other=replay(v,c,y,'repeat')
    need(np.array_equal(dup,s) and np.array_equal(other,p),'reissue')
    ren,rp=replay(v[:,::-1],c,y)
    need(np.array_equal(ren,s) and np.max(abs(rp[:,:,::-1]-p))<1e-11,'source id permutation')
    suffix=y.copy();suffix[300:]=(suffix[300:]+1)%10
    z,q=replay(v,c,suffix)
    need(np.array_equal(s[:,:301],z[:,:301]) and np.array_equal(p[:,:301],q[:,:301]) and
         not np.array_equal(p[:,301:],q[:,301:]),'reveal order')
    res=summary(v,y,s,p)
    output={'scope':'414_FIXED_OFFERS_DEV','promotions':0,'reissue':True,'suffix':True,'renamed':True,
            'gradient_entries':test(v,c,y),'seeds':SEEDS,'history':res,'controls':{}}
    # Paired labels only. New outcomes do not update the seven archived producers.
    for name,level in [('null',0.),('stable',.30)]:
        acc=Counter()
        for j in range(P):
            rng=np.random.default_rng([3255,j])
            labels=rng.random((T,10)).argsort(1)
            forced=rng.random(T)<level
            ids=rng.integers(3,size=T)
            t=v[:,5]
            for i in np.flatnonzero(forced):
                pos=t[i]>>10
                digit=[b for b in range(10) if (t[i]>>b)&1][ids[i]]
                other=np.argmax(labels[i]==digit)
                labels[i,pos],labels[i,other]=labels[i,other],labels[i,pos]
            need((np.sort(labels,1)==np.arange(10)).all() and old.g.hit(t[:,None],labels)[forced].all(),'control')
            actions,_=replay(v,c,labels)
            counts=old.g.hit(actions.T,labels).sum(0)
            acc.update(targets=T,reference=int(old.g.hit(t[:,None],labels).sum()),full_mean=int(counts[2*N]),
                head_mean=int(counts[2*N+1]),history=int(counts[-1]),early=int(old.g.hit(actions[2*N,:150,None],labels[:150]).sum()),
                late=int(old.g.hit(actions[2*N,-150:,None],labels[-150:]).sum()))
        output['controls'][name]=dict(acc)
    print(json.dumps(output,indent=2,sort_keys=True,allow_nan=False))
if __name__=='__main__':main(sys.argv[1])
