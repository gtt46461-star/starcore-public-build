"""DEV only. Structured full-permutation marginal prediction and restricted-menu comparison."""
import os
for key in ('OPENBLAS_NUM_THREADS','MKL_NUM_THREADS','OMP_NUM_THREADS'):os.environ[key]='1'
import selector31 as s
import rebuild32 as data
from selector31 import np,g,need
import rescue32 as geo
import sys,json,itertools
from concurrent.futures import ProcessPoolExecutor
import argparse

I=np.arange(10)
PER=np.array(list(itertools.combinations(I,3)))
N=2460
REVIEW=np.flatnonzero(np.arange(N)%615>=465)
ARMS=('unconditional','linear','table','readout','deep')
FEATURE=np.array([[1,2*(i%2)-1,2*(i//2)-1] for i in range(4)],float)
def atoms(x):
    # (t, d, j) -> token assigned by transformation j at position d
    a,b=x[:,0],x[:,1]
    carry=np.take_along_axis(a,np.take_along_axis(b.argsort(1),a,axis=1),axis=1)
    m=(I[:,None]+I[None,:])%10
    v=np.concatenate([p[:,m] for p in (a,b,carry)],axis=2)
    need(np.all(v.shape[1:]==np.array([10,30])) and np.all(np.sort(v,axis=1)==I[None,:,None]),'transport')
    state=g.atoms(x)[1]
    return v,state

def init(seed):
    rng=np.random.default_rng(seed)
    return [rng.normal(size=(3,12))/np.sqrt(3),rng.normal(size=(13,8))/np.sqrt(13),np.zeros((9,30))]

def prob(z):
    z=z-z.max(axis=-1,keepdims=True)
    p=np.exp(z);return p/p.sum(axis=-1,keepdims=True)
def forward(x,m):
    h=np.tanh(x@m[0]);b=np.append(h,1.)
    a=np.tanh(b@m[1]);e=np.append(a,1.)
    return e@m[2],(b,e)
def backward(m,mem,res):
    x,b,e=mem
    d=(m[2][:-1]@res)*(1-e[:-1]**2)
    a=(m[1][:-1]@d)*(1-b[:-1]**2)
    return [np.outer(x,a),np.outer(b,d),np.outer(e,res)]
def deriv(w,match):
    # Derivative of mean marginal log loss with respect to each logit.
    true=w@match.T
    return w*(1-((1/true)@match)/10.)
def train(v,c,y,seed=3301):
    simple=np.zeros((8,30));m=init(seed);f=init(seed)
    states=np.column_stack([np.ones(4),FEATURE,np.eye(4)])
    w=np.empty((len(c),5,30));eta=.14
    for t,i in enumerate(c):
        x=FEATURE[i]
        q=states[i,:,None]*simple
        a,b=forward(x,m);u,h=forward(x,f)
        w[t]=prob(np.vstack([q[0],q[1:4].sum(0),q[4:].sum(0),u,a]))
        # Current outcome seen only after all five forecasts are frozen.
        match=(v[t]==y[t,:,None]).astype(float)
        d=deriv(w[t],match)
        simple-=eta*states[i,:,None]*d[[0,1,1,1,2,2,2,2]]
        f[-1]-=eta*np.outer(h[-1],d[3])
        for param,grad in zip(m,backward(m,(x,*b),d[4])):param-=eta*grad
    return w
def margins(v,w):
    out=np.einsum('tij,tdjk->tidk',w,np.eye(10)[v])
    need(out.min()>=0 and np.max(abs(out.sum(3)-1))<1.e-10 and np.max(abs(out.sum(2)-1))<1.e-10,'doubly stochastic')
    return out

def select(p,order):
    # Exact top-3 position by position. Break ties by previous position of token, then smallest site.
    score=np.rint(p*1.e12).astype(np.int64)
    key=score*11-order[:,None,None,:]
    top=np.argsort(-key,axis=3)[:,:,:,:3]
    val=np.take_along_axis(score,top,axis=3).sum(3)
    d=val.argmax(2);m=(1<<top).sum(3)
    return (d<<10)|np.take_along_axis(m,d[:,:,None],axis=2)[:,:,0],val.max(2)/1.e12
def report(p,y,x):
    z,a=select(p,x[:,0].argsort(1))
    h=g.hit(z,y);target=np.eye(10)[y]
    loss=((p-target[:,None])**2).sum((2,3))/10.
    vals={}
    for j,k in enumerate(ARMS):
        vals[k]=dict(n=len(p),hit=int(h[:,j].sum()),mass=round(float(a[:,j].mean()),8),
          board_brier=round(float(loss[:,j].mean()),9),picked_brier=round(float(((h[:,j]-a[:,j])**2).mean()),9),
          high=int((a[:,j]>=.34).sum()),high_hits=int(h[a[:,j]>=.34,j].sum()))
    return vals,z,h

def assess(p,menu,x,y):
    # Restrict the same deep marginal law to the seven old offers.
    q=p[:,-1]
    score=(np.rint(q*1.e12).astype('int64')[np.arange(len(q))[:,None],menu>>10]*
           ((menu[:,:,None]>>I)&1)).sum(2)
    j=score.argmax(1);a=menu[np.arange(len(menu)),j]
    vals,z,h=report(p,y,x)
    full=z[:,-1]
    need(np.all(score.max(1)<=np.rint(select(p,x[:,0].argsort(1))[1][:,-1]*1.e12)+1),'optimization')
    wins=g.hit(menu,y)
    bank=np.column_stack([menu[:,1],a,z])
    outcome=g.hit(bank,y);names=['learn','restricted',*ARMS]
    common=wins[:,:2].sum(1)==0;none=wins.sum(1)==0
    need(common.sum()==432 and none.sum()==97,'cohort')
    diag={}
    for k,n in enumerate(names):
        o=outcome[:,k]
        diag[n]=dict(hits=int(o.sum()),rescued432=int(o[common].sum()),rescued97=int(o[none].sum()),
            lost168=int(168-o[~common].sum()),rounds=o.reshape(4,150).sum(1).tolist())
    dif={}
    for k,n in enumerate(names[:-1]):
        dif[n]=dict(changed=int((bank[:,k]!=full).sum()),saved=int((outcome[:,k]<h[:,-1]).sum()),
             lost=int((outcome[:,k]>h[:,-1]).sum()))
    expected={}
    for length,mask in [(2,common),(7,none)]:
        prior=np.bitwise_or.reduce(geo.blocked(menu[mask,:length]),axis=1)
        both=prior|geo.blocked(full[mask,None])[:,0]
        expected[str(length)]=round(float((1-geo.permanent(both)/geo.permanent(prior)).sum()),8)
    return dict(by_arm=vals,dissection=diag,relative_to_deep=dif,conditional=expected,
        outside=int((full[:,None]!=menu).all(1).sum()))
def checks(x,y,v,c,w,p):
    m=init(333);m[-1][:]=np.linspace(-.4,.2,270).reshape(9,30)
    h=FEATURE[c[99]];z,cache=forward(h,m);b=(v[99]==y[99,:,None]).astype(float)
    def loss():return -np.mean(np.log(b@prob(forward(h,m)[0])))
    gradients=backward(m,(h,*cache),deriv(prob(z)[None],b)[0])
    for coef,grad in zip(m,gradients):
        for ix in np.ndindex(coef.shape):
            before=coef[ix];coef[ix]+=1e-5;a=loss();coef[ix]=before-1e-5;d=loss();coef[ix]=before
            need(abs((a-d)/2e-5-grad[ix])<1e-7,'grad')
    m=np.arange(10)[::-1];v2,c2=atoms(m[x[:100]])
    need(np.array_equal(m[v[:100]],v2) and np.array_equal(c[:100],c2),'rename')
    w2=train(v2,c2,m[y[:100]])
    need(np.array_equal(w[:100],w2),'weights')
    orig=select(p[:100],x[:100,0].argsort(1))[0]
    alt=select(margins(v2,w2),m[x[:100,0]].argsort(1))[0]
    need(np.array_equal((orig>>10<<10)|((((orig[:,:,None]>>I)&1)<<m).sum(2)),alt),'action')
    z=y.copy();z[700:]=(z[700:]+1)%10
    w2=train(v[:720],c[:720],z[:720])
    need(np.array_equal(w[:701],w2[:701]) and not np.array_equal(w[701:720],w2[701:]),'reveal')
    delta=p[:100]-np.eye(10)[y[:100,None]]
    err=np.max(abs((delta[...,PER].sum(-1)**2).mean(-1)-7/30*(delta**2).sum(-1)))
    need(err<1e-12,'k3')
    return dict(gradient_entries=sum(a.size for a in init(333)),renamed=True,suffix=True,identity=True)
def simulated(job):
    kind,rep,ids=job
    rng=np.random.default_rng([3388,rep]);z=rng.random((5000,10)).argsort(1)
    coin=rng.random(N);move=rng.integers(1,4,N)
    level=dict(null=0,weak=.1,strong=.3,flip=.3)[kind]
    for i,t in enumerate(ids):
        if coin[i]>=level:continue
        odd=(np.argmax(z[t-19]==z[t-20,0])<5)!=(np.argmax(z[t-21]==z[t-22,1])<5)
        if kind=='flip' and (i//615)%2:odd=not odd
        z[t]=np.roll(z[t-1],move[i]*(1 if odd else -1))
    x=z[ids[:,None]-np.arange(1,25)];y=z[ids]
    v,c=atoms(x);w=train(v,c,y)
    p=margins(v[REVIEW],w[REVIEW])
    return report(p,y[REVIEW],x[REVIEW])[0]
def main(path,jobs):
    (x,y,clock),ids=data.calendar(path)
    menu,_,orig=s.collect(path)
    need(np.array_equal(y[REVIEW],orig),'alignment')
    v,c=atoms(x);w=train(v,c,y);p=margins(v,w)
    out=dict(scope='DEV_ONLY',promotions=0,checks=checks(x,y,v,c,w,p),
        history=assess(p[REVIEW],menu,x[REVIEW],orig),later=report(p[465:],y[465:],x[465:])[0])
    # All registered starts included. No picking best based on scored data.
    out['seeds']=[]
    for j in range(3301,3309):
        f=w if j==3301 else train(v,c,y,j)
        out['seeds'].append(report(margins(v[REVIEW],f[REVIEW]),orig,x[REVIEW])[0]['deep']['hit'])
    trials=8
    with ProcessPoolExecutor(max_workers=jobs) as pool:
        out['controls']={k:{a:sum(r[a]['hit'] for r in runs) for a in ARMS}
            for k in ('null','weak','strong','flip')
            for runs in [list(pool.map(simulated,[(k,j,ids) for j in range(trials)]))]}
    out['simulated_n']=trials*len(REVIEW)
    print(json.dumps(out,sort_keys=True,indent=2,allow_nan=False))
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('report');a.add_argument('--workers',type=int,default=1)
    r=a.parse_args();main(r.report,r.workers)
