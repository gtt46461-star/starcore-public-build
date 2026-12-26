"""A causal selector with no random initialization. Single K3 proposal, versioned source IDs, no deployment."""
import selector31 as old
from selector31 import g,np,need
import sys,json
from collections import Counter
from itertools import permutations

N=len(old.LABELS);BASE=1
P=np.array([.16,.23,.26,.34,.37,.44])
RATE=np.array([0.,1/64,1/8])
ARMS=('uniform_prior','unconditional','no_avoid','no_switch','equal','recursive')
def bank(splits=True,avoid=True):
    # Index i=0 is the null, p=.3. Equal total prior for each partition type.
    rows=[[BASE]*4];p=[.30];prior=[.5]
    gates=[np.zeros(4,dtype=int)]
    if splits:gates.extend([np.array(v<0,dtype=int) for v in (g.FIRST,g.SECOND,g.EVEN)])
    ps=P if avoid else P[P>.3]
    for flag in gates:
        pairs=[(j,j) for j in range(N)] if not flag.any() else list(permutations(range(N),2))
        for i,j in pairs:
            for a in ps:
                rows.append([i if not b else j for b in flag]);p.append(a)
                prior.append(.5/len(gates)/len(pairs)/len(ps))
    need(abs(sum(prior)-1)<1e-10,'normalization')
    return np.array(rows),np.array(p),np.array(prior)

def canon(board,ids):
    # A duplicate packet cannot create a new vote; divergent versions of one source are an error.
    vals=[]
    for ident in old.LABELS:
        cols=board[:,[i for i,k in enumerate(ids) if k==ident]]
        need(cols.shape[1]>0 and np.all(cols==cols[:,:1]),'source')
        vals.append(cols[:,0])
    need(set(ids)==set(old.LABELS),'identity')
    v=np.stack(vals,axis=1)
    need(v.min()>=0 and v.max()>>10<10 and (old.BITS[v&1023]==3).all(),'K3')
    return v

def geometry(v):
    ov=old.BITS[(v[:,:,None]&v[:,None,:])&1023]/3
    same=(v[:,:,None]>>10)==(v[:,None,:]>>10)
    return np.where(same,ov,(3-ov)/9)
def action(v,q):
    # Prefer the old proposal on a tie, then smallest canonical ticket.
    p=np.rint(q*1e12).astype('int64')
    win=p==p.max(1,keepdims=True)
    j=np.where(win[:,BASE],BASE,np.argmin(np.where(win,v,1<<24),axis=1))
    return v[np.arange(len(v)),j],q[np.arange(len(v)),j]

def filter_scores(v,c,y,splits=True,avoid=True):
    indexes,p,prior=bank(splits,avoid)
    rho=np.tile(prior,(len(RATE),1));master=np.ones(len(RATE))/len(RATE)
    mat=geometry(v)-.30
    out=[];shifts=[]
    for t,(tickets,s) in enumerate(zip(v,c)):
        j=indexes[:,s]
        strength=(p-.3)/.7
        coeff=np.stack([np.bincount(j,weights=r*strength,minlength=N) for r in rho])
        dist=.3+coeff@mat[t]
        out.append(np.stack([dist[0],dist.mean(0),master@dist]))
        if t%150==0:shifts.append(master.tolist())
        # Reveal permutation only once the action scores for this target are immutable.
        h=((tickets&1023)>>y[t,tickets>>10])&1
        likelihood=np.where(h[j],p/.3,(1-p)/.7)
        weighted=rho*likelihood
        predictive=weighted.sum(1)
        master=master*predictive;master/=master.sum()
        rho=(1-RATE[:,None])*weighted/predictive[:,None]+RATE[:,None]*prior
    out=np.stack(out)
    need(np.isfinite(out).all() and out.min()>=0 and out.max()<=1,'range')
    return out,np.round(shifts,8).tolist()

def evaluate(v,c,y):
    v=canon(v,old.LABELS)
    core,history=filter_scores(v,c,y)
    short=filter_scores(v,c,y,splits=False)[0][:,2]
    no_avoid=filter_scores(v,c,y,avoid=False)[0][:,2]
    prob=[np.full(v.shape,.3),short,no_avoid,core[:,0],core[:,1],core[:,2]]
    acts=[];results={};masses={}
    for name,q in zip(ARMS,prob):
        a,s=action(v,q);acts.append(a);masses[name]=s
    table=np.stack(acts,axis=1);hit=g.hit(table,y)
    oldh=g.hit(v,y);common=(oldh[:,0]==0)&(oldh[:,1]==0);origin=oldh[:,1]
    for i,name in enumerate(ARMS):
        s=masses[name];h=hit[:,i];take=s>=.34
        results[name]=Counter(n=len(s),hits=int(h.sum()),mass=float(s.sum()),sse=float(((h-s)**2).sum()),
            sel=int(take.sum()),sel_hits=int(h[take].sum()),changed=int((acts[i]!=v[:,1]).sum()),
            saved=int((h>origin).sum()),lost=int((h<origin).sum()),common_rescue=int(h[common].sum()),
            lost_on_union=int((h[~common]==0).sum()))
        if i<len(ARMS)-1:
            r=hit[:,-1]
            results[name+'->recursive']=Counter(changed=int((acts[i]!=acts[-1]).sum()),
                gain=int((r>h).sum()),loss=int((r<h).sum()))
    return results,history,table,prob[-1]
def tidy(d):
    return {k:{a:round(v,8) for a,v in e.items()} for k,e in d.items()}
def check(v,c,y):
    r,h,t,q=evaluate(v,c,y)
    ids=[5,4,3,1,6,0,2,1,5]
    alt=canon(v[:,ids],[old.LABELS[i] for i in ids])
    need(np.array_equal(alt,v),'clone')
    bad=v[:,ids].copy();bad[0,-1]^=1
    try:canon(bad,[old.LABELS[i] for i in ids])
    except ValueError:pass
    else:raise ValueError('conflict')
    z=y.copy();z[300:]=(z[300:]+1)%10
    a=filter_scores(v,c,z)[0][:,2]
    need(np.allclose(a[:301],q[:301],rtol=0,atol=0) and not np.array_equal(a[301:],q[301:]),'time')
    need(np.max(abs((geometry(v)-geometry(v).transpose(0,2,1))))<1e-12,'symmetry')
    # Direct two-position enumeration including tied action, disjoint sets and partial overlap.
    for same in (False,True):
        for m in range(4):
            s=[0,1,2];w=s[:m]+list(range(3,6-m))
            cond=np.mean([b in w for a in s for b in range(10) if (a==b)==same])
            masks=[sum(1<<j for j in x) for x in (s,w)]
            if not same:masks[1]+=1024
            need(abs(geometry(np.array([masks]))[0,0,1]-cond)<1e-14,'conditional')
    return dict(history=tidy(r),weights=h,per_round=g.hit(t,y).reshape(4,150,-1).sum(1).tolist(),
        same_prefix=True,clone=True,duplicate_rejected=True,geometries=8,scope='DEV_7',promotions=0,arms=ARMS)
def control(v,c,case,j):
    # Isolate selector sensitivity conditional on a fixed offer stream. This is NOT the rebuilt simulation.
    r=np.random.default_rng([3216,j])
    z=r.random((len(v),10)).argsort(1);coins=r.random(len(v));rank=r.integers(3,size=len(v))
    a,b=r.choice(N,2,replace=False)
    active=np.where(g.EVEN[c]>0,a,b)
    if case=='flip':active=np.where((np.arange(len(v))//150)%2, a+b-active,active)
    src=v[np.arange(len(v)),active]
    p={'null':0.,'weak':.1,'strong':.3,'flip':.3}[case]
    for i in np.flatnonzero(coins<p):
        d=src[i]>>10;k=[l for l in range(10) if (src[i]>>l)&1][rank[i]]
        l=np.argmax(z[i]==k);z[i,d],z[i,l]=z[i,l],z[i,d]
    return z,src
def main(path):
    v,c,y=old.collect(path);answer=check(v,c,y)
    cases={};panels=12
    for case in ('null','weak','strong','flip'):
        counts={};truth=0
        for j in range(panels):
            z,src=control(v,c,case,j);truth+=g.report(src,z)
            r,_,_,_=evaluate(v,c,z)
            for name,d in r.items():counts.setdefault(name,Counter()).update(d)
        cases[case]=dict(scores=tidy(counts),known_rule=truth)
    answer.update(controls=cases,panels=panels)
    print(json.dumps(answer,sort_keys=True,indent=2,allow_nan=False))
if __name__=='__main__':main(sys.argv[1])
