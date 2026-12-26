#!/usr/bin/env python3
"""Frozen 414 diagnostic. Only aggregate measurements leave the process.
Python 3.11+, NumPy. No production decisions or statistical certification.
"""
from datetime import date
import hashlib,json,sys,zipfile
from pathlib import Path
import numpy as np

ZIP='a6800c0bb8ec40815801bc364f5182e8aacac5c66918952a488eb50ace44fe59'
B=4095
SPLIT=2500
LABELS=('repeat1','repeat2','repeat6','repeat24','same_parity','same_half',
        'from_left','from_right','repeat_after_pair',
        'k3_site','k3_markov','k3_flow','k3_delta_by_parity')

def require(cond,why):
    if not cond:raise ValueError(why)

def load(path):
    with open(path,'rb') as f:
        require(hashlib.file_digest(f,'sha256').hexdigest()==ZIP,'414 ZIP required')
    with zipfile.ZipFile(path) as z:
        d=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    t=next(v for v in d['recentEvidence'] if v['table']=='draws')
    rows=sorted(t['rows'],key=lambda x:x['issue'])
    require(t['complete'] is True and len(rows)==t['totalRows']==5000,'retention')
    keys=[r['issue'] for r in rows]
    require(all(len(s)==12 and 1<=int(s[8:])<=1440 for s in keys),'bad issue')
    q=np.array([date.fromisoformat(s[:8]).toordinal()*1440+int(s[8:]) for s in keys])
    cut=np.array([int(r['open_time'])-5000 for r in rows])
    seen=np.array([int(r['first_seen_at']) for r in rows])
    y=np.array([[int(r['n'+str(i)])-1 for i in range(1,11)] for r in rows],dtype=np.int8)
    require(all(r['dirty']=='0' for r in rows) and np.all(np.sort(y,axis=1)==np.arange(10)),'permutations')
    require(np.all(np.diff(q)>0) and np.all(np.diff(cut)>0) and np.all(seen>=cut+5000),'clock')
    idx=np.array([i for i in range(24,len(q)) if q[i]-q[i-24]==24 and max(seen[i-24:i])<cut[i]])
    tr=idx[idx<SPLIT];te=idx[idx>=SPLIT]
    require((len(tr),len(te))==(1298,1165) and max(seen[tr])<cut[SPLIT],'training label unavailable')
    # Shuffling is restricted to contiguous runs, before/after 2500, max 120 retained rows per block.
    cuts=sorted(set([0,SPLIT,len(q)]+(np.flatnonzero(np.diff(q)!=1)+1).tolist()))
    blocks=[(i,min(i+120,b)) for a,b in zip(cuts,cuts[1:]) for i in range(a,b,120)]
    return y,tr,te,(q[te]-1)%10,blocks

def top3(group,target,groups):
    code=group*10+target
    counts=np.bincount(code.ravel(),minlength=groups*10).reshape(groups,10)
    return np.argsort(-counts,axis=1,kind='stable')[:,:3]

def predict(fit_prev,fit_now,prev,site):
    # All data here are visible at prediction: closed FIT pairs, previous row and scheduled site.
    ix=np.arange(len(site));p=np.arange(10);last=prev[ix,site]
    unconditional=top3(p,fit_now,10)[site]
    conditional=top3(10*p+fit_prev,fit_now,100)[10*site+last]
    # Where did the token now at current site stand one step earlier?
    inv=np.empty_like(fit_prev)
    inv[np.arange(len(fit_prev))[:,None],fit_prev]=p
    previous_site=inv[np.arange(len(fit_now))[:,None],fit_now]
    origin=top3(p,previous_site,10)[site]
    flow=prev[ix[:,None],origin]
    shifts=top3(fit_prev%2,(fit_now-fit_prev)%10,2)[last%2]
    parity=(last[:,None]+shifts)%10
    return np.stack((unconditional,conditional,flow,parity))

def statistics(y,tr,te,site):
    now=y[te];prev=y[te-1];older=y[te-2]
    n=now.size
    matched=now==prev
    # A centered conditional contrast on the joint mass, not a varying ratio.
    gate=prev==older
    out=[matched.sum(),(now==older).sum(),(now==y[te-6]).sum(),(now==y[te-24]).sum(),
         ((now^prev)&1==0).sum(),((now<5)==(prev<5)).sum(),
         (now==np.roll(prev,1,axis=1)).sum(),(now==np.roll(prev,-1,axis=1)).sum(),
         int((matched & gate).sum())-int(gate.sum())*.10]
    picks=predict(y[tr-1],y[tr],prev,site)
    target=now[np.arange(len(site)),site]
    hits=(picks==target[None,:,None]).any(axis=2).sum(axis=1)
    return np.r_[np.array(out,dtype=float)/n,hits/len(site)]

def draws(y,blocks,kind,rng):
    if kind=='uniform':
        # Independent random permutations within every ten-site row.
        return rng.permuted(np.broadcast_to(np.arange(10,dtype=np.int8),y.shape),axis=1)
    z=y.copy()
    for lo,hi in blocks:rng.shuffle(z[lo:hi],axis=0)
    return z

def control(y,tr,te,site):
    # Verify one-way prediction API: mutating an unseen target cannot change its decision.
    fit=(y[tr-1],y[tr])
    a=predict(*fit,y[te-1],site)
    require(np.all(np.diff(np.sort(a,axis=2),axis=2)>0) and a.min()>=0 and a.max()<=9,'K3')
    k=len(te)//2
    changed=y.copy();changed[te[k]:]=np.roll(y[te[k]:],2,axis=1)
    b=predict(changed[tr-1],changed[tr],changed[te-1],site)
    require(np.array_equal(a[:,:k+1],b[:,:k+1]),'future leakage')
    # Test a planted deterministic nearest-neighbor transfer, never a field-quality sample.
    plant=(np.arange(10)[None,:]-np.arange(len(y))[:,None])%10
    t=statistics(plant,tr,te,site)
    require(t[6]==1 and t[11]==1,'directionality')
    return dict(perturbation='PASS',valid_triples='PASS',planted_left_transfer='PASS')

def time_slices(y,tr,te,site):
    # Descriptive time slices only. No further model selection or inferential tests.
    prev=y[te-1]; now=y[te]
    a=predict(y[tr-1],y[tr],prev,site)
    hits=(a==now[np.arange(len(te)),site][None,:,None]).any(axis=2)
    bounds=[0,len(te)//3,2*len(te)//3,len(te)]
    return [dict(n=b-a,same_half_pairs=int(((now[a:b]<5)==(prev[a:b]<5)).sum()),
                 k3_hits=hits[:,a:b].sum(axis=1).tolist()) for a,b in zip(bounds,bounds[1:])]

def run(path):
    y,tr,te,site,blocks=load(path)
    observed=statistics(y,tr,te,site)
    gate=y[te-1]==y[te-2];cnt=int(gate.sum());yes=int((gate&(y[te]==y[te-1])).sum())
    out=dict(role='414_DEV_DIAGNOSTIC_ONLY',train=len(tr),test=len(te),anchor_site_counts=np.bincount(site).tolist(),
             simulations_per_null=B,tests_per_null=len(LABELS),family_size=2*len(LABELS),
             blocks=len(blocks),conditional_pair=dict(hits=yes,eligible=cnt),
             selfcheck=control(y,tr,te,site),time_slices=time_slices(y,tr,te,site),
             observations={k:dict(value=round(float(v),10),hits=int(round(v*len(te)))) if k.startswith('k3_')
                           else dict(value=round(float(v),10)) for k,v in zip(LABELS,observed)},nulls={})
    for seed,kind in ((28091,'uniform'),(28092,'local_shuffle')):
        fixture=draws(y,blocks,kind,np.random.default_rng(802))
        require(np.all(np.sort(fixture,axis=1)==np.arange(10)), 'null permutation')
        if kind=='local_shuffle':
            require(all(sorted(map(tuple,y[a:b]))==sorted(map(tuple,fixture[a:b])) for a,b in blocks),'null blocks')
        rng=np.random.default_rng(seed)
        sim=np.array([statistics(draws(y,blocks,kind,rng),tr,te,site) for _ in range(B)])
        # Ties included, symmetric conservative two-sided Monte Carlo ranks.
        low=1+(sim<=observed).sum(axis=0);high=1+(sim>=observed).sum(axis=0)
        raw=np.minimum(1,2*np.minimum(low,high)/(B+1))
        adj=np.minimum(1,raw*2*len(LABELS))
        detail={}
        for i,k in enumerate(LABELS):
            means=sim[:,i].mean();lo,hi=np.quantile(sim[:,i],[.025,.975],method='nearest')
            detail[k]=dict(mean=round(float(means),10),range95=[round(float(lo),10),round(float(hi),10)],
                difference_pp=round(float(100*(observed[i]-means)),6),p=float(raw[i]),bonferroni26=float(adj[i]))
        out['nulls'][kind]=dict(seed=seed,rejected_at_05=int(sum(adj<=.05)),test=detail)
    return out

if __name__=='__main__': print(json.dumps(run(Path(sys.argv[1])),indent=2))
