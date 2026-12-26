"""No marginal pruning: integrate both parents exactly. DEV diagnostic using 414 and artificial laws."""
import grammar31 as g
import numpy as np
import json,sys,math
from collections import Counter
from scipy.special import logsumexp,softmax
from memory30 import actions
from quality import need

P=np.array([.34,.37,.44,.51])
S=(P-.30)/.70
FLAGS=np.stack([np.zeros(4,dtype=int),g.FIRST<0,g.SECOND<0,g.EVEN<0]).astype(int)
METHODS=['root','fresh','pooled','equal','recursive','pruned']
REPS=16
def sufficient(a,c,y):
    need(len(a)==465 and len(c)==len(y)==len(a),'sealed prefix')
    h=g.hit(a,y)
    return np.stack([np.r_[int((c==j).sum()),h[c==j].sum(0)] for j in range(4)])
def posterior(counts,solo=False):
    # Conditional independence of the two prior parent IDs given split and effect size.
    logs=[];columns=[];gates=[]
    for j,flag in enumerate(FLAGS[:1] if solo else FLAGS):
        table=[];score=np.zeros(len(P))
        for branch in range(int(flag.max())+1):
            cell=counts[flag==branch].sum(0);n,h=cell[0],cell[1:]
            ll=np.log(P/.30)[:,None]*h+np.log((1-P)/.70)[:,None]*(n-h)
            score+=logsumexp(ll,1)-math.log(len(h))
            table.append(softmax(ll,1))
        gates.append(j)
        logs.extend(score)
        columns.extend(np.stack(table,axis=1)[:,flag,:])
    score=np.r_[0.,np.array(logs)-math.log(len(logs))]
    prob=softmax(score)
    mix=np.einsum('k,kij->ij',prob[1:]*np.tile(S,len(gates)),np.asarray(columns))
    return mix,float(logsumexp(score)-math.log(2.)),float(prob[0])
def matrix(a,c,w):
    # Contribution of B(site, set of 3) conditioned on a hit, with nonnegative total mass <=1.
    site=a>>10;support=(a[:,:,None]>>np.arange(10))&1
    v=w[c]
    ix=10*np.arange(len(c))[:,None]+site
    total=np.empty((len(c),10,10))
    for j in range(10):
        total[:,:,j]=np.bincount(ix.ravel(),weights=(v*support[:,:,j]/3).ravel(),minlength=len(c)*10).reshape(-1,10)
    p=.1+(10/9)*(total-total.mean(1,keepdims=True)-total.mean(2,keepdims=True)+total.mean((1,2),keepdims=True))
    need(p.min()>=0 and np.max(np.abs(p.sum(1)-1))<1e-9 and np.max(np.abs(p.sum(2)-1))<1e-9,'mass')
    return p

def step(old,fresh):
    # Dynamic program for last reset time. evidence increments remove the previous segment marginal.
    run=[(fresh,math.log(.25) if old else 0.,0.)]
    for stats,logprior,oldz in old:run.append((stats+fresh,logprior+math.log(.75),oldz))
    calc=[posterior(t[0]) for t in run]
    weight=np.array([c[1]+j[1]-j[2] for j,c in zip(run,calc)])
    weight-=logsumexp(weight)
    models=np.stack([c[0] for c in calc])
    bank=[posterior(fresh,True)[0],models[0],models[-1],models.mean(0),np.einsum('i,ijk->jk',np.exp(weight),models)]
    return [(e[0],w,b[1]) for e,w,b in zip(run,weight,calc)],bank
def run(x,y):
    a,c=g.atoms(x);old=[];rows=[];decisions={n:[] for n in METHODS};masses={n:[] for n in METHODS}
    for u in range(4):
        l=u*615;dev=slice(l,l+465);rev=slice(l+465,l+615)
        stats=sufficient(a[dev],c[dev],y[dev])
        old,bank=step(old,stats)
        # Same 465 labels/same likelihood as fresh. Restrict to one winner per ten after seeing the first 240.
        parent=g.fit(a[l:l+240],c[l:l+240],y[l:l+240])['elite']
        cut=posterior(stats[:,np.r_[0,parent+1]])[0]
        reduced=np.zeros_like(bank[0]);reduced[:,parent]=cut;bank.append(reduced)
        # Export only aggregates. Evaluation labels are unavailable to the updater.
        r={'run_length_weights':np.exp([z[1] for z in old]).round(9).tolist()}
        for name,w in zip(METHODS,bank):
            p=matrix(a[rev],c[rev],w)
            (d,k,q,_),_=actions(p)
            decisions[name].append((d<<10)|k);masses[name].append(q)
        rows.append(r)
    review=y[np.arange(len(y))%615>=465]
    out={};hits={};decision={}
    for n in METHODS:
        d=np.concatenate(decisions[n]);decision[n]=d
        h=g.hit(d[:,None],review)[:,0];hits[n]=h
        q=np.concatenate(masses[n]);sel=q>=.34
        out[n]=Counter(hits=int(h.sum()),n=len(q),selected=int(sel.sum()),selected_hits=int(h[sel].sum()),
                       sum_q=float(q.sum()),sse=float(np.square(q-h).sum()))
        for t,r in enumerate(rows):r[n]=int(h[150*t:150*t+150].sum())
    for l,j in [('pruned','fresh'),('root','fresh'),('fresh','pooled'),('fresh','recursive'),('pooled','recursive'),('equal','recursive')]:
        a=decision[l];b=decision[j];p=hits[l];q=hits[j]
        joint=(np.concatenate(masses[l])>=.34)&(np.concatenate(masses[j])>=.34)
        out[l+'->'+j]=Counter(changed=int((a!=b).sum()),gain=int((q>p).sum()),loss=int((q<p).sum()),
                          shared_miss=int(((p==0)&(q==0)).sum()),joint_changed=int((joint&(a!=b)).sum()),
                          joint_gain=int((joint&(q>p)).sum()),joint_loss=int((joint&(q<p)).sum()))
    need(out['fresh']['hits']==sum(r['fresh'] for r in rows),'audit')
    return out,rows,decision

def extra(j,drift):
    # Unseen random anchors and lag blocks, no hardcoded first pair. No hidden IDs enter the selector.
    r=np.random.default_rng([3143,j])
    block=r.integers(0,6,(4,2))*3;anchor=r.integers(0,10,(4,2));rule=r.integers(1,4,4);sign=r.integers(0,2,4)
    z=np.array([r.permutation(10) for _ in range(2484)])
    coin=r.random(2460);idx=r.integers(-1,2,2460)
    check=[]
    for i in range(2460):
        t=24+i;u=i//615 if drift else 0
        c=int(np.argmax(z[t-19]==z[t-20,0])<5)+2*int(np.argmax(z[t-21]==z[t-22,1])<5)
        b=FLAGS[rule[u],c]^sign[u]
        base=block[u,b];s=anchor[u,b]
        d=s if b==0 else np.argmax(z[t-base-2]==z[t-base-1,s])
        k=z[t-base-1-2*b,(s+idx[i])%10]
        check.append((c,base//3*40+10*b+s,d,k))
        if coin[i]<.10:
            other=int(np.argmax(z[t]==k));z[t,d],z[t,other]=z[t,other],z[t,d]
    x=z[np.arange(24,2484)[:,None]-np.arange(1,25)]
    a,c=g.atoms(x);e,j,d,k=np.array(check).T;v=a[np.arange(len(a)),j]
    need((c==e).all() and (v>>10==d).all() and (((v>>k)&1)==1).all(),'extra reference')
    return x,z[24:]

def unit():
    blank=np.zeros((4,241),dtype=int)
    need(abs(posterior(blank)[1])<1e-12,'prior normalized')
    old=[]
    for _ in range(4):old,_=step(old,blank)
    need(np.allclose(np.exp([x[1] for x in old]),[.25,.1875,.140625,.421875]),'hazard')
    # Explicit sum over pairs vs the two smaller log marginal sums.
    r=np.random.default_rng(3119)
    ll=r.normal(size=(2,240))
    pair=ll[0,:,None]+ll[1,None,:]
    need(abs(logsumexp(pair)-sum(logsumexp(a) for a in ll))<1e-10,'pairs')
    need(np.max(abs(softmax(pair).sum(1)-softmax(ll[0])))<1e-12,'parent')
    # Enumerate all changepoint paths and compare to the recursive state.
    seq=[];old=[]
    for _ in range(4):
        seq.append(np.column_stack([np.full(4,20),r.binomial(20,.3,(4,240))]))
        old,_=step(old,seq[-1])
    p=np.zeros(4)
    for code in range(8):
        start=0;ll=0.
        for t in range(1,5):
            cut=t==4 or (code>>(t-1))&1
            if t!=4:ll+=math.log(.25 if cut else .75)
            if cut:
                ll+=posterior(sum(seq[start:t]))[1]
                if t==4:p[3-start]+=math.exp(ll)
                start=t
    need(np.max(abs(p/p.sum()-np.exp([o[1] for o in old])))<1e-10,'paths')
def tidy(obj):
    return {k:{u:round(v,8) for u,v in w.items()} for k,w in obj.items()}
def main(path):
    unit()
    g.verify_clock(path)
    x,y,_=g.load414(path);out,rows,d=run(x,y)
    z=y.copy();w=np.arange(len(y))%615>=465;z[w]=(z[w]+2)%10
    _,_,counter=run(x,z)
    need(all(np.array_equal(d[n],counter[n]) for n in d),'review contamination')
    scenarios={}
    for case in ('null','weak','unseen_static','unseen_redraw'):
        agg={};parts=[]
        for j in range(REPS):
            inp=g.planted(j,0. if case=='null' else .1) if case in ('null','weak') else extra(j,case=='unseen_redraw')
            v,_,_=run(*inp)
            for n,h in v.items():agg.setdefault(n,Counter()).update(h)
            parts.append(v['recursive']['hits']-v['fresh']['hits'])
        scenarios[case]={'results':tidy(agg),'recursive_minus_fresh':parts}
    print(json.dumps(dict(scope='414_DEV',history=tidy(out),rounds=rows,panels=REPS,controls=scenarios,
                     hazard_check=True,path_check=True,review_permuted=True,promotions=0),indent=2,sort_keys=True,allow_nan=False))
if __name__=='__main__':main(sys.argv[1])
