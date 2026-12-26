"""Executable CPU learning and abstention diagnosis. Counterfactual labels only, never writes production decisions."""
import rolling31 as roll
import factor31 as f
import grammar31 as g
import memory30 as base
import numpy as np
import json,sys
from collections import Counter
from quality import need

LABELS=['recent','learn','graft','joint','factor','credit','switch']
BITS=np.array([i.bit_count() for i in range(1024)])
def collect(path):
    x,y,clock,_=roll.load(path)
    ix=np.flatnonzero(np.arange(len(x))%615>=465)
    a,c=g.atoms(x)
    st=[(np.zeros((3,160,10)),np.zeros(3),np.zeros(3)) for _ in range(2)]
    trace=[]
    for u in range(4):
        j=u*615;tr=slice(j,j+240);dv=slice(j+240,j+370);rv=slice(j+465,j+615)
        model=g.fit(a[tr],c[tr],y[tr])
        win=g.choose(g.produce(a[dv],c[dv],model),y[dv])
        offers=g.produce(a[rv],c[rv],model)
        st,bank=base.train(x[j:j+465],y[j:j+465],st)
        q=np.empty((2,150,10,10))
        for k in (0,1):
            mask=base.cond(x[rv])==k
            for i in range(2):q[i,mask]=base.marginal(base.tokens(x[rv][mask]),bank[k][4+i])
        left=[]
        for p in q:
            (d,m,_,_),_=base.actions(p);left.append((d<<10)|m)
        trace.append(np.column_stack(left+[offers[k][:,win[k]] for k in ('graft','joint')]))
    _,_,fact=f.run(x,y)
    d,m,_,_=roll.replay(x,y,clock)
    all_preds=np.column_stack([np.vstack(trace),fact['recursive'],(d[ix,5:]<<10)|m[ix,5:]])
    need(g.hit(all_preds,y[ix]).sum(0).tolist()==[166,165,189,179,180,195,200],'baseline')
    return all_preds,c[ix],y[ix]
def features(v,s):
    count=len(v);same=(v[:,None]==v);pos=(v[:,None]>>10)==(v>>10)
    ov=BITS[(v[:,None]&v)&1023]/3
    return np.column_stack([np.eye(count),np.full(count,2*(s%2)-1),np.full(count,2*(s//2)-1),
              same.mean(1),pos.mean(1),(pos*ov).mean(1),ov.mean(1),np.ones(count)])
def start(seed,n):
    r=np.random.default_rng(seed)
    return [r.normal(size=(n,16))/np.sqrt(n), r.normal(size=(17,8))/np.sqrt(17),np.zeros(9)]
def score(x,model):
    a=np.tanh(x@model[0]);b=np.column_stack([a,np.ones(len(a))])
    c=np.tanh(b@model[1]);e=np.column_stack([c,np.ones(len(c))])
    p=1/(1+np.exp(-(e@model[2]+np.log(3/7))))
    return p,(a,b,c,e)
def gradient(x,model,cache,res):
    a,b,c,e=cache
    h=res[:,None]*model[2][:-1]*(1-c*c)
    return [x.T@((h@model[1][:-1].T)*(1-a*a)),b.T@h,e.T@res]
def run(v,c,y,seed=3104,probe=False):
    net=start(seed,len(LABELS)+7);lin=np.zeros(len(LABELS)+7)
    hist=np.zeros(len(LABELS))
    selected=[];prob=[];restored=0;distributions=[]
    # One target per update. Exact duplicate proposals share one weight in the batch.
    for i,(a,s) in enumerate(zip(v,c)):
        z=features(a,s);per=1/(a[:,None]==a).sum(1);per/=per.sum()
        p,memo=score(z,net)
        distributions.append(p)
        l=1/(1+np.exp(-(z@lin+np.log(3/7))))
        same=(a[:,None]>>10)==(a>>10)
        r=(BITS[(a[:,None]&a)&1023]*same)@per
        choice=np.array([r.argmax(),hist.argmax(),l.argmax(),p.argmax()])
        selected.append(a[choice]);prob.append([l.max(),p.max()])
        observed=((a&1023)>>y[i,a>>10])&1
        steps=gradient(z,net,memo,(p-observed)*per)
        for coef,change in zip(net,steps):coef-=.08*change
        lin-=.08*(z.T@((l-observed)*per))
        hist=hist*.98+(observed-.30)
        if probe and i in (149,299,449):
            state=json.loads(json.dumps([t.tolist() for t in net]))
            net2=list(map(np.array,state))
            sample=features(v[i+1],c[i+1])
            need(np.array_equal(score(sample,net)[0],score(sample,net2)[0]),'reload')
            net=net2;restored+=1
    sel=np.asarray(selected);all_hits=g.hit(v,y);h=g.hit(sel,y);ps=np.array(prob)
    res={}
    for i,k in enumerate(('consensus','ew','linear','deep')):
        row=h[:,i]
        result=Counter(n=len(row),hits=int(row.sum()))
        if i>=2:
            a=ps[:,i-2];ok=a>=.34
            result.update(dict(raw=int(ok.sum()),raw_hits=int(row[ok].sum()),mass=float(a.sum()),sse=float(((row-a)**2).sum())))
        res[k]=result
    before=all_hits[:,0];current=all_hits[:,1];common=(before==0)&(current==0)
    rescued=common&(all_hits.max(1)>0)
    res['visibility']=Counter(neither=int(common.sum()),available=int(rescued.sum()),captured=int(h[rescued,3].sum()),
                           uncovered=int((all_hits.max(1)==0).sum()),rescued_vs_old=int((h[:,3]>current).sum()),
                           lost_vs_old=int((h[:,3]<current).sum()),change_vs_linear=int((sel[:,3]!=sel[:,2]).sum()),
                           saved_vs_linear=int((h[:,3]>h[:,2]).sum()),lost_vs_linear=int((h[:,3]<h[:,2]).sum()))
    return res,sel,ps,restored,h.reshape(-1,150,4).sum(1).tolist(),np.asarray(distributions)
def tests(v,c,y):
    x=features(v[0],c[0]);m=start(12,x.shape[1]);m[2][:]=.1
    p,memo=score(x,m)
    label=g.hit(v[:1],y[:1])[0]
    grad=gradient(x,m,memo,(p-label)/len(p))
    def loss():
        pred=score(x,m)[0]
        return np.mean(-label*np.log(pred)-(1-label)*np.log1p(-pred))
    for i,n in enumerate(m):
        for idx in np.ndindex(n.shape):
            v0=n[idx];n[idx]=v0+1e-5;a=loss();n[idx]=v0-1e-5;b=loss();n[idx]=v0
            need(abs((a-b)/2e-5-grad[i][idx])<1e-7,'gradient')
    return sum(t.size for t in m)
def main(path):
    v,c,y=collect(path)
    result,s,p,n,rounds,_=run(v,c,y,probe=True)
    copy=y.copy();copy[300:]=(copy[300:]+3)%10
    _,t,q,_,_,_=run(v,c,copy)
    need(np.array_equal(s[:301],t[:301]) and np.array_equal(p[:301],q[:301]),'same prefix')
    need(not np.array_equal(p[301:],q[301:]),'no learning')
    trials=[run(v,c,y,k) for k in range(3104,3112)]
    diff=[r[0]['deep']['hits'] for r in trials]
    all_scores=np.stack([r[-1] for r in trials])
    avg=all_scores.mean(0);chosen=avg.argmax(1);r=np.arange(len(v))
    ok=g.hit(v,y)[r,chosen];selected=avg.max(1)>=.34
    consensus=(np.stack([z[1][:,3] for z in trials])==v[r,chosen]).all(0)
    result['mean8']=Counter(hits=int(ok.sum()),n=len(v),raw=int(selected.sum()),
        raw_hits=int(ok[selected].sum()),agree=int(consensus.sum()),agree_hits=int(ok[consensus].sum()),
        sse=float(((avg.max(1)-ok)**2).sum()))
    labels=g.hit(v,y)
    counts=Counter()
    for row in v:counts[len(set(row))]+=1
    answer=dict(scope='META_DEV',inputs=dict(zip(LABELS,labels.sum(0).tolist())),history=roll.clean(result),
                round_order=['consensus','ew','linear','deep'],by_round=rounds,seeds=diff,reloads=n,
                gradient_entries=tests(v,c,y),suffix=True,promotions=0,unique_offers=counts)
    # Null test with fixed proposals and independently sampled permutation labels; conditional on probe features only.
    # These draws do not simulate new training histories for the base learners.
    test=[]
    for j in range(24):
        r=np.random.default_rng([3144,j]);z=r.random((len(y),10)).argsort(1)
        test.append(run(v,c,z)[0]['deep']['hits'])
    answer['fixed_offer_uniform']=test
    print(json.dumps(answer,indent=2,sort_keys=True,allow_nan=False))
if __name__=='__main__':main(sys.argv[1])
