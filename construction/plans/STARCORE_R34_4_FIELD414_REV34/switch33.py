"""Can a visible router realize hindsight rescue? Fixed proposal stream at evaluation time, DEV only."""
import family33 as family
import selector31 as old
import shared32, rescue32 as geo
import numpy as np
import sys,json
from quality import need

NAMES=['shared','family','risk','direct','adjusted','buffer','prior']
def geometry(v):
    old=np.bitwise_or.reduce(geo.blocked(v[:,:2]),axis=1)
    n=geo.permanent(old)
    m=geo.permanent((old[:,None]|geo.blocked(v[:,2:])).reshape(-1,10)).reshape(-1,2)
    need(np.all(n>0) and np.all(n<geo.PERMS),'support')
    p=n/geo.PERMS
    g=(m[:,0]-m[:,1])/geo.PERMS
    d=np.column_stack([-g/(1-p),g/p])
    need(np.max(abs(d[:,0]*(1-p)+d[:,1]*p))<1e-12,'cancellation')
    return p,d,g

def fit(v,y,c,ref):
    p,d,_=ref
    hits=old.g.hit(v,y)
    data=np.zeros((4,4))
    choices=np.zeros((len(y),len(NAMES)),int);choices[:,1]=1
    score=[];visible=[]
    for t,s in enumerate(c):
        a,b,u,w=data[s];k=64+a
        est=np.clip(p[t]+b/k,0,1)
        tilt=(est-p[t])*(d[t,1]-d[t,0])
        full=tilt+w/k
        choices[t,2:]=[tilt>0,u>0,full>0,full>.02,data[:,2].sum()>0]
        score.append(full);visible.append(est)
        # Both frozen tickets are scored after this choice. No current failure tag in any rule.
        miss=int(hits[t,:2].sum()==0);delta=int(hits[t,3])-int(hits[t,2])
        data[s]+=np.array([1,miss-p[t],delta,delta-d[t,miss]])
    return choices,np.array(score),np.array(visible)
def summarize(v,y,c,ref):
    a,s,r=fit(v,y,c,ref);h=old.g.hit(v,y)
    miss=h[:,:2].sum(1)==0
    observed=np.where(a,h[:,3,None],h[:,2,None])
    delta=observed-h[:,2,None]
    by={}
    for j,k in enumerate(NAMES):
        q=delta[:,j]
        by[k]=dict(hits=int(observed[:,j].sum()),gain=int((q>0).sum()),loss=int((q<0).sum()),
          common_net=int(q[miss].sum()),other_net=int(q[~miss].sum()),to_family=int(a[:,j].sum()),
          changed=int(((v[:,2]!=v[:,3])&(a[:,j]>0)).sum()),by_round=observed[:,j].reshape(4,150).sum(1).tolist())
    return by
def experiment(path):
    x,y,_=family.load414(path)
    m,c,yh=old.collect(path)
    a=shared32.replay(m,c,yh)[0][2*shared32.N];b=family.solve(x,y)[0][:,-1]
    v=np.column_stack([m[:,:2],a,b])
    need(len(a)==600 and np.array_equal(yh,y[family.REVIEW]),'same')
    ref=geometry(v);p,d,g=ref
    history=summarize(v,yh,c,ref)
    picks,q,risk=fit(v,yh,c,ref)
    z=yh.copy();z[300:]=(z[300:]+1)%10
    alt=fit(v,z,c,ref)
    need(all(np.array_equal(h[:301],a[:301]) for h,a in zip([picks,q,risk],alt)) and not np.array_equal(q[301:],alt[1][301:]),'prefix')
    h=old.g.hit(v,yh)
    miss=h[:,:2].sum(1)==0
    allowed=h[:,2:];diff=allowed[:,1]-allowed[:,0]
    tag=int(np.where(miss,h[:,3],h[:,2]).sum())
    need(tag==224 and miss.sum()==432 and int(diff[miss].sum())==24 and int(diff[~miss].sum())==-26,'labels')
    controls={}
    for name,rate in [('null',0.),('weak',.10),('strong',.30),('flip',.30)]:
        result=np.zeros(len(NAMES)+1,dtype=int)
        for j in range(16):
            rng=np.random.default_rng([33071,j])
            yy=rng.random((len(v),10)).argsort(1)
            which=(c==0)|(c==3)
            if name=='flip':which^=(np.arange(len(v))//150)%2==1
            src=np.where(which,b,a)
            u=rng.random(len(v));idx=rng.integers(3,size=len(v))
            for i in np.flatnonzero(u<rate):
                pos=src[i]>>10;k=[bit for bit in range(10) if (src[i]>>bit)&1][idx[i]]
                jx=np.argmax(yy[i]==k);yy[i,jx],yy[i,pos]=yy[i,pos],yy[i,jx]
            vals=summarize(v,yy,c,ref)
            result+=np.array([vals[n]['hits'] for n in NAMES]+[old.g.hit(src[:,None],yy).sum()])
        controls[name]=dict(zip(NAMES+['known'],result.tolist()))
    return dict(history=history,scope='DEV_FIXED_MENUS',suffix=True,promotions=0,panels_n=9600,
        retrospective_only=tag,union=int(h[:,2:].max(1).sum()),
        null_common_net=round(float(g.sum()),8),null_other_net=round(float(-g.sum()),8),
        fixed_observed_miss_slice_reference=round(float(d[miss,1].sum()),8),
        fixed_observed_other_slice_reference=round(float(d[~miss,0].sum()),8),
        probability_brier_neutral=round(float(((miss-p)**2).mean()),8),
        probability_brier_updated=round(float(((miss-risk)**2).mean()),8),
        controls=controls)
if __name__=='__main__':
    print(json.dumps(experiment(sys.argv[1]),indent=2,sort_keys=True,allow_nan=False))
