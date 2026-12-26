"""Exact geometry audit for matched DEV offers, no production selection or per-issue export."""
import selector31 as prior
import json,math,sys,functools
import numpy as np
from quality import need

BITS=prior.BITS.astype(np.int64)
U=np.arange(1024,dtype=np.int64)
CHOICES=BITS[U[None,:]&(1023^U[:,None])]
SIGNS=1-2*(BITS%2)
PERMS=math.factorial(10)
NAMES=prior.LABELS[2:]
K=len(NAMES)
SUBSETS=1<<K
def permanent(forbid):
    """Ryser on a ten-position permutation. Each blocked cell is counted once."""
    need(forbid.ndim==2 and forbid.shape[1]==10 and ((forbid>=0)&(forbid<=1023)).all(),'domain')
    # Signed sum is exact in int64: 2^10 * 10^10 < 2^63.
    f=np.unique(forbid,axis=0,return_inverse=True)
    keys,idx=f[0],f[1].ravel()
    out=np.empty(len(keys),dtype=np.int64)
    for i in range(0,len(keys),256):
        b=keys[i:i+256];prod=np.ones((len(b),1024),dtype=np.int64)
        for j in range(10):
            prod*=CHOICES[b[:,j]]
        out[i:i+len(b)]=prod@SIGNS
    need((out>=0).all() and (out<=PERMS).all(),'permanent')
    return out[idx]
def blocked(v):
    need(v.ndim==2 and ((v>>10)<10).all() and (v>=0).all() and (BITS[v&1023]==3).all(),'K3')
    return np.where((v>>10)[:,:,None]==np.arange(10), (v&1023)[:,:,None],0).astype(np.int64)
def dp(row):
    # Independent assignment-by-assignment recursion with a memoized used-token set.
    @functools.lru_cache(None)
    def walk(used):
        j=used.bit_count()
        if j==10:return 1
        return sum(walk(used|(1<<k)) for k in range(10) if not (int(row[j])|used)&(1<<k))
    return walk(0)
def controls(forbid):
    a=7
    other=np.array([[a,z] for z in (a,11,56,1024+a,1024+56)])
    both=np.bitwise_or.reduce(blocked(other),axis=1)
    old=permanent(blocked(other)[:,0])
    need(np.all(old*10==7*PERMS),'single')
    remain=permanent(both)
    for x,d,n in zip(remain,[1,7,7,9,7],[0,1,3,3,2]):
        need((old[0]-x)*d==n*old[0],'conditional complement')
    copy=np.zeros((3,10),dtype=np.int64)
    copy[1,0]=1023;copy[2,:2]=1022
    need(permanent(copy).tolist()==[PERMS,0,0],'empty or impossible')
    test=np.vstack([both,copy,forbid[np.linspace(0,len(forbid)-1,23,dtype=int)]])
    need(np.array_equal(permanent(test),np.array([dp(b) for b in test])),'dp')
    return dict(known=8,dp=len(test))

def total(a):return round(float(np.sum(a)),8)
def pair(observed,expected):
    return dict(observed=int(observed.sum()),reference=total(expected),difference=total(observed-expected))
def main(path):
    v,c,y=prior.collect(path)
    need(K==5 and len(v)==600,'cohort')
    hits=prior.g.hit(v,y).astype(bool)
    common=~hits[:,:2].any(1)
    old=hits[:,1];base=blocked(v)
    n=len(v)
    forbidden=np.empty((n,SUBSETS,10),dtype=np.int64)
    forbidden[:,0]=base[:,0]|base[:,1]
    covered=np.zeros((n,SUBSETS),dtype=bool)
    for s in range(1,SUBSETS):
        bit=s&-s;source=1+bit.bit_length()
        forbidden[:,s]=forbidden[:,s^bit]|base[:,source]
        covered[:,s]=covered[:,s^bit]|hits[:,source]
    flat=forbidden.reshape(-1,10)
    check=controls(flat)
    avoid=permanent(flat).reshape(n,SUBSETS)
    need((avoid[:,0]>0).all() and (avoid[:,-1]<=avoid[:,0]).all(),'conditioning')
    cond=1-avoid/avoid[:,:1]
    actual=covered[common].astype(np.int64);exp=cond[common]
    available=common&covered[:,-1]
    need((common.sum(),available.sum(),(common&~covered[:,-1]).sum())==(432,335,97),'counts')
    cond_summary=dict(n=int(common.sum()),available=pair(actual[:,-1],exp[:,-1]),
         uncovered=pair(1-actual[:,-1],1-exp[:,-1]),
         naive_independent=round(float(common.sum())*(1-.7**K),8),
         min_prob=round(float(exp[:,-1].min()),8),max_prob=round(float(exp[:,-1].max()),8))
    examples={}
    for j,name in enumerate(NAMES):
        k=1<<j;without=(SUBSETS-1)^k
        num=ref=0.
        for s in range(SUBSETS):
            if s&k:continue
            coeff=1/(K*math.comb(K-1,s.bit_count()))
            num+=coeff*(actual[:,s|k]-actual[:,s]).sum()
            ref+=coeff*(exp[:,s|k]-exp[:,s]).sum()
        dup=np.any(v[:,2+j,None]==v[:,:2],axis=1)
        clone=np.any(v[:,2+j,None]==np.delete(v,2+j,axis=1),axis=1)
        examples[name]=dict(clone_of_other=int(clone[common].sum()),only_add=pair(actual[:,k],exp[:,k]),
            unique=pair(actual[:,-1]-actual[:,without],exp[:,-1]-exp[:,without]),
            equal_orders=dict(observed=round(float(num),8),reference=round(float(ref),8),difference=round(float(num-ref),8)),
            same_as_either_original=int(dup[common].sum()))
    for key in ['observed','reference','difference']:
        need(abs(sum(v['equal_orders'][key] for v in examples.values())-cond_summary['available'][key])<1e-6,'orders')
    by_round=[]
    for t in range(4):
        q=common&(np.arange(n)//150==t)
        by_round.append(dict(common=int(q.sum()),available=pair(covered[q,-1].astype(int),cond[q,-1])))
    # Scores are predictions before each outcome. Only their labels come from the grading side.
    choices,_,_,_,nets=prior.run(v,c,y)[1:]
    means=np.mean(np.stack([nets]+[prior.run(v,c,y,k)[-1] for k in range(3105,3112)]),0)
    candidates={name:choices[:,j] for j,name in enumerate(('consensus','ew','linear','deep'))}
    candidates['mean8']=v[np.arange(n),means.argmax(1)]
    route={}
    for name,act in candidates.items():
        need((v==act[:,None]).any(1).all(),'off-menu')
        mark=prior.g.hit(act[:,None],y)[:,0].astype(bool)
        mask=blocked(act[:,None])[:,0]
        p=1-permanent(mask|forbidden[:,0])/avoid[:,0]
        need(np.all(p<=cond[:,-1]+1e-12) and (cond[available,-1]>0).all(),'subset')
        swaps=.7-permanent(mask|base[:,1])/PERMS
        gain=(mark&~old);loss=(~mark&old)
        actions=pair(mark[common].astype(int),p[common])
        repeat=np.any(act[:,None]==v[:,:2],axis=1)
        stuck=available&~mark
        missed=dict(repeat_original=int((repeat&stuck).sum()),different_but_miss=int((~repeat&stuck).sum()))
        preserved=int(mark[~common].sum())
        need(sum(missed.values())+actions['observed']==available.sum() and
            actions['observed']+preserved==mark.sum(),'retention')
        route[name]=dict(hits=int(mark.sum()),common_rescue=actions,
            misses_when_available=missed,retained_on_union=preserved,
            given_available=pair(mark[available].astype(int),p[available]/cond[available,-1]),
            gain_vs_learn=int(gain.sum()),loss_vs_learn=int(loss.sum()),symmetric_null_turnover=total(swaps))
        need(mark.sum()-old.sum()==gain.sum()-loss.sum(),'ledger')
    need(route['deep']['common_rescue']['observed']==88 and route['deep']['hits']==202,'deep')
    # Uniform draw among unique actual tickets, evaluated on the original history.
    freq=(v[:,:,None]==v[:,None,:]).sum(2);wt=1/freq;wt/=wt.sum(1,keepdims=True)
    random_row=(wt*hits).sum(1)
    # Leave-one-out controls and direct cloning by construction.
    unique=hits[:,2:].sum(1)
    need(sum(r["unique"]["observed"] for r in examples.values())==int((common&(unique==1)).sum()),'unique')
    clone=base.copy();clone[:,-1]=clone[:,-2]
    need(np.array_equal(permanent(np.bitwise_or.reduce(clone,axis=1)),avoid[:,SUBSETS-1-(1<<(K-1))]),'clone')
    span={}
    for count in range(2,8):
        ix=common & np.array([len(set(row))==count for row in v])
        if not ix.any():continue
        span[count]=dict(common=int(ix.sum()),available=pair(covered[ix,-1].astype(int),cond[ix,-1]))
    ans=dict(scope='414_DEV_GEOMETRY_ONLY',promotions=0,n=n,checks=check,
        all_rows=dict(both_original_miss=pair(common.astype(int),avoid[:,0]/PERMS),
                      all_seven_miss=pair((~hits.any(1)).astype(int),avoid[:,-1]/PERMS)),
        distinct=span,clone_check=True,conditional=cond_summary,by_round=by_round,contribution=examples,routing=route,
        random_distinct_given_history=dict(hits=total(random_row),common_rescue=total(random_row[common])))
    print(json.dumps(ans,sort_keys=True,indent=2,allow_nan=False))

if __name__=='__main__':main(sys.argv[1])
