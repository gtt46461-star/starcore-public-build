"""Offline ten-position trajectory network. One ticket per draw, no publication or authorization."""
import os
for key in ('OPENBLAS_NUM_THREADS','OMP_NUM_THREADS','MKL_NUM_THREADS'):os.environ[key]='1'
from rebuild32 import calendar,old,np,need
import json,sys
from concurrent.futures import ProcessPoolExecutor
import argparse

W=(3,8,24)
N=2460
LATER=np.arange(465,N)
REVIEW=np.flatnonzero(np.arange(N)%615>=465)
SEEDS=(3401,3402,3403,3404)
F=20
ETA=.20
K=.029
I=np.arange(10)
EYE=np.eye(10)
ARMS=('linear','readout','without3','without8','without24','short3','deep')

def transport(latest,prior):
    # Physical position -> most recent token -> old position -> most recent token there.
    index=np.take_along_axis(prior.argsort(1),latest,axis=1)
    return np.take_along_axis(latest,index,axis=1)
def features(x):
    # Shape (target, destination, token, feature). Each feature has a known retrospective horizon.
    n=len(x)
    m=np.empty((n,10,10,F))
    m[:,:,:,0]=1
    m[:,:,:,1]=EYE[x[:,0]]
    rank=x.argsort(axis=2)
    for j,w in enumerate(W):
        v=rank[:,:w,None,:]
        d=I[None,None,:,None]
        exact=v==d
        z=m[:,:,:,2+6*j:8+6*j]
        z[:,:,:,0]=exact.mean(1)
        trend=(np.arange(w-1,-w,-2,dtype=float))
        trend/=np.abs(trend).sum()
        z[:,:,:,1]=(trend[None,:,None,None]*exact).sum(1)
        z[:,:,:,2]=1-np.abs(v-d).mean(1)/9
        z[:,:,:,3]=np.where(exact,np.arange(w,0,-1)[None,:,None,None]/w,0.).max(1)
        extrap=EYE[transport(x[:,0],x[:,w-1])]
        z[:,:,:,4]=extrap
        z[:,:,:,5]=np.roll(extrap,1,axis=1)+np.roll(extrap,-1,axis=1)
    return m.reshape(n,100,F)

def center(a):
    return a-a.mean(-2,keepdims=True)-a.mean(-1,keepdims=True)+a.mean((-2,-1),keepdims=True)
def prob(t):
    return .1+K*center(t.reshape(-1,10,10))
def residual(t,p,truth):
    return (K*center(-truth/p/10)).reshape(t.shape)*(1-t*t)
def initial(seeds):
    a=[];b=[]
    for seed in seeds:
        r=np.random.default_rng(seed)
        a.append(r.normal(size=(F,12))/np.sqrt(F))
        b.append(r.normal(size=(12,8))/np.sqrt(12))
    count=len(seeds)
    return [np.array(a),np.array(b),np.zeros((count,8,1))]
def forward(x,m):
    a=np.tanh(x@m[0])
    b=np.tanh(a@m[1])
    t=np.tanh(b@m[2])
    return prob(t),(x,a,b,t)
def trans(a):
    return a.swapaxes(-2,-1)
def back(cache,m,p,truth):
    x,a,b,t=cache
    d=residual(t,p,truth)
    z=(d@trans(m[2]))*(1-b*b)
    r=(z@trans(m[1]))*(1-a*a)
    return [trans(x)@r,trans(a)@z,trans(b)@d]
def summary(z,y,idx):
    h=z['hit'][idx]
    a=z['p'][idx]
    high=a>=.34
    iv=z['dest'][idx]
    return dict(n=len(idx),hits=int(h.sum()),by_position=z['all_hits'][idx].sum(0).tolist(),
      calls=np.bincount(iv,minlength=10).tolist(),selected_hits=np.bincount(iv[h],minlength=10).tolist(),
      high=int(high.sum()),high_hits=int(h[high].sum()),mean_mass=round(float(a.mean()),8),
      board_brier=round(float(z['sse'][idx].mean()),8),ticket_brier=round(float(((h-a)**2).mean()),8),
      thirds=[int(s.sum()) for s in np.split(h,3)])
def score(q,x,y):
    n=len(x);rows=np.arange(n)
    p=np.rint(q*1.e12).astype('int64')
    key=11*p-x[:,0].argsort(1)[:,None,:]
    top=np.argsort(-key,axis=2)[:,:,:3]
    total=np.take_along_axis(p,top,axis=2).sum(2)
    dest=total.argmax(1)
    allh=(top==y[:,:,None]).any(2)
    a=(dest<<10)|(1<<top[rows,dest]).sum(1)
    h=allh[rows,dest]
    need(np.array_equal(old.g.hit(a[:,None],y)[:,0],h),'decision')
    return dict(hit=h,p=total[rows,dest]/1e12,dest=dest,all_hits=allh,ticket=a,
      sse=((q-EYE[y])**2).sum(2).mean(1))

def replay(z,y,seeds=SEEDS):
    # Five matched variants at the first seed and all registered full-training seeds.
    seedlist=[seeds[0]]*5+list(seeds)
    m=initial(seedlist)
    mask=np.ones((len(seedlist),1,F))
    for j in range(3):mask[1+j,:,2+6*j:8+6*j]=0
    mask[4,:,8:]=0
    lin=np.zeros((F,1))
    series=np.empty((len(z),len(seedlist)+1,10,10))
    for i,v in enumerate(z):
        t=np.tanh(v@lin)
        p=prob(t)
        deep,cache=forward(v*mask,m)
        series[i,0]=p[0];series[i,1:]=deep
        # Reveal only after committing all forecasts for this target.
        truth=EYE[y[i]]
        lin-=ETA*(v.T@residual(t,p,truth))
        for j,grad in enumerate(back(cache,m,deep,truth)):
            first=0 if j==2 else 1
            m[j][first:]-=ETA*grad[first:]
    need(np.isfinite(series).all() and series.min()>0 and
         max(abs(series.sum(a)-1).max() for a in (-1,-2))<1e-10,'marginal')
    return series

def checks(x,y,z,probs,ids):
    m=initial([3401])
    m[2][:]=np.linspace(-.3,.25,8).reshape(1,8,1)
    v=z[112:113];truth=EYE[y[112]]
    p,c=forward(v,m)
    def loss():
        q=forward(v,m)[0]
        return -(truth*np.log(q[0])).sum()/10
    for w,jac in zip(m,back(c,m,p,truth)):
        for ix in np.ndindex(w.shape):
            a=w[ix];w[ix]=a+1.e-5;plus=loss();w[ix]=a-1.e-5;minus=loss();w[ix]=a
            need(abs((plus-minus)/2.e-5-jac[ix])<1.e-7,'derivative')
    # Change the result at the cut and the input slots where this suffix reappears.
    cut=506;n=cut+20
    xx=x[:n].copy();yy=y[:n].copy()
    ix=(ids[:n,None]-np.arange(1,25))>=ids[cut]
    xx[ix]=(xx[ix]+3)%10;yy[cut:]=(yy[cut:]+3)%10
    alt=replay(features(xx),yy)
    need(np.array_equal(probs[:cut+1],alt[:cut+1]) and not np.array_equal(probs[cut+1:n],alt[cut+1:]),'prefix')
    perm=np.array([3,6,1,9,7,8,5,4,0,2])
    n=120
    a=features(perm[x[:n]])
    need(np.array_equal(a.reshape(n,10,10,F)[:,:,perm],z[:n].reshape(n,10,10,F)),'atom labels')
    q=replay(a,perm[y[:n]])
    need(np.max(abs(q[:,:,:,perm]-probs[:n]))<1.e-10,'token labels')
    return dict(derivatives=sum(v.size for v in m),suffix=True,renamed=True,normalization=True)

def simulate(job):
    prob_inject,rep,ids=job
    r=np.random.default_rng([34161,rep])
    zz=r.random((5000,10)).argsort(1)
    selected=r.random(N)<prob_inject
    shifts=r.integers(-1,2,N)
    for i,t in enumerate(ids):
        if selected[i]:
            v=zz[t-1]
            zz[t]=np.roll(v[zz[t-24].argsort()[v]],shifts[i])
    x=zz[ids[:,None]-np.arange(1,25)];y=zz[ids]
    p=replay(features(x),y,seeds=SEEDS[:1])
    q=[int(score(p[:,i],x,y)['hit'][LATER].sum()) for i in range(len(ARMS))]
    truth=transport(x[:,0],x[:,23])
    oracle=np.stack([np.roll(truth,j,axis=1)[:,0] for j in (-1,0,1)],axis=1)
    result=(oracle==y[:,:1]).any(1)
    need(result[selected].all(),'teacher')
    return q+[int(result[LATER].sum())]

def main(path,jobs):
    (x,y,k),ids=calendar(path)
    oldboard,_,labels=old.collect(path)
    h=old.g.hit(oldboard,labels)
    common=h[:,:2].sum(1)==0
    none=h.sum(1)==0
    need(common.sum()==432 and none.sum()==97 and np.array_equal(labels,y[REVIEW]),'review')
    z=features(x)
    p=replay(z,y)
    results={};logs={}
    for i,name in enumerate((*ARMS,'mean4')):
        vals=p[:,i] if name!='mean4' else p[:,6:].mean(1)
        trace=score(vals,x,y);logs[name]=trace
        state=trace['hit'][REVIEW]
        results[name]=dict(later=summary(trace,y,LATER),review=summary(trace,y,REVIEW),rescued432=int(state[common].sum()),
           retained168=int(state[~common].sum()),rescued97=int(state[none].sum()),
           rounds=[int(v.sum()) for v in np.split(state,4)])
    for name,trace in logs.items():
        delta=logs['deep']['hit'].astype(int)-trace['hit']
        diff=logs['deep']['ticket']!=trace['ticket']
        for key,ix in [('later',LATER),('review',REVIEW)]:
            results[name][key]['to_deep']=dict(changed=int(diff[ix].sum()),saved=int((delta[ix]>0).sum()),lost=int((delta[ix]<0).sum()))
    seed_scores=[]
    for j,seed in enumerate(SEEDS):
        trace=score(p[:,6+j],x,y)
        seed_scores.append(dict(seed=seed,later=int(trace['hit'][LATER].sum()),review=int(trace['hit'][REVIEW].sum())))
    # Repeat ablations at the other three starts, no new targets and no seed selection.
    changes=[]
    for i,seed in enumerate(SEEDS):
        q=replay(z,y,seeds=(seed,)) if i else p[:,:7]
        need(np.array_equal(q[:,6],p[:,6+i]),'start identity')
        hits={}
        for j,name in enumerate(ARMS):
            trace=score(q[:,j],x,y)
            hits[name]=[int(trace['hit'][k].sum()) for k in (LATER,REVIEW)]
        changes.append(hits)
    out=dict(ablations=changes,history=results,seeds=seed_scores,scope='DEV_TEMPORAL_34',authorized=False,checks=checks(x,y,z,p,ids))
    with ProcessPoolExecutor(max_workers=jobs) as pool:
        for case,q in [('null',0.),('injected',.1)]:
            arr=np.array(list(pool.map(simulate,[(q,i,ids) for i in range(6)])))
            out[case]=dict(n=6*len(LATER),totals=dict(zip((*ARMS,'known'),arr.sum(0).tolist())),panels=arr.tolist())
    print(json.dumps(out,indent=2,sort_keys=True,allow_nan=False))
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('report');p.add_argument('--workers',type=int,default=1)
    args=p.parse_args();main(args.report,args.workers)
