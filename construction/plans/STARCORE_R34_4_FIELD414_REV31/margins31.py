"""Rev31. Audit the exact Rev30 single-position decisions, with no exported events or predictions."""
from hashlib import sha256
from itertools import combinations, permutations, product
from pathlib import Path
from fractions import Fraction
from collections import Counter
import json,sys
import memory30 as m
import numpy as np
from quality import need

P=Path(__file__).resolve().parent
PINS={'memory30.py':'4fee9ada0e955a53292848b3867d826991230178f0d1ebc2f8fe93b9c1d368a1',
      'memory30.json':'428394c6d85c22c8d2557b7724d494daf8685b58fd0024c90f9f9e8ada2a9da4',
      'branch30.py':'ec1057f4f0ba63efd20f7c1ed232ffbd175d2be0ed601c34117abb8816b711ec',
      'forge29.py':'19a52c5af63362f53c6ffbab6a2aeef9c45ac610463405e82e381e7ea4ddeae0'}
TRI=np.array(list(combinations(range(10),3)))
MASK=(1<<TRI).sum(1)
SCALE=10**12
PERM=list(permutations(range(3)))
def scaled(x):return np.rint(x*SCALE).astype(np.int64)

def basis(t,experts):
    # One-hot dispatch followed by (I - J/10) A (I - J/10), independent of the original accumulator.
    u=np.eye(10)-0.1
    a=experts.transpose(0,2,1)[:,None]@np.eye(10)[t]
    return .1+(10/9)*(u@a@u)

def action_scores(q):
    return scaled(q)[:,:,TRI].sum(3).reshape(len(q),1200)

def route(q):
    p=scaled(q);k=np.argsort(-p,axis=2,kind='stable')[:,:,:3]
    masses=np.take_along_axis(p,k,axis=2).sum(2)
    d=masses.argmax(1);i=np.arange(len(d))
    return d,(1<<k[i,d]).sum(1)

def hit(a,labels):
    d,k=a
    return (k>>labels[np.arange(len(d)),d])&1

def policy(z):return np.exp(z-z.max())/np.exp(z-z.max()).sum()

def forecast(x,y):
    # Recompute sufficient statistics and development credits from training prefixes alone.
    history=[];parts=[];review=[];arms=[];raw=[]
    for u in range(4):
        start=u*615;fit=slice(start,start+465);score=slice(start+465,start+615)
        t=m.tokens(x[fit]);gate=m.cond(x[fit]);g=m.cond(x[score])
        obs=(t[:,:,None]==y[fit,None,:])
        block=[];snap=[];scores=[]
        basis_full=np.empty((3,150,10,10))
        for k in (0,1):
            a=obs[:240][gate[:240]==k];b=obs[240:][gate[240:]==k]
            count=a.sum(0);n=len(a)
            block.append((count,n))
            bank=[];cs=[]
            for decay in (0,.5,1.):
                h=count.astype(float);samples=float(n)
                for prev,old in enumerate(reversed(history),1):
                    h+=old[k][0]*decay**prev;samples+=old[k][1]*decay**prev
                # Recompute the likelihood weights including the no-effect prior.
                w=np.array([.05,.10,.20])
                logL=h[...,None]*np.log(1+9*w)+(samples-h[...,None])*np.log(1-w)
                scale=max(0.,float(logL.max()))
                e=np.exp(logL-scale)
                weights=(e@w)/(e.size*np.exp(-scale)+e.sum())
                bank.append(weights)
                cs.append(np.log1p(((10*b.astype(float)-1)*weights).sum((1,2))).sum())
            credit=np.array(cs)
            inherited=sum((.5**i*r[k] for i,r in enumerate(reversed(raw),1)),start=np.zeros(3))
            curr,learn=policy(credit),policy(credit+inherited)
            basis_full[:,g==k]=basis(m.tokens(x[score][g==k]),np.array(bank))
            snap.append(dict(current=curr.round(8).tolist(),recursive=learn.round(8).tolist(),
                             credit=credit.round(8).tolist(),old_half=inherited.round(8).tolist(),
                             tv=round(float(abs(curr-learn).sum())/2,8)))
            scores.append(credit)
        history.append(block);raw.append(np.array(scores));parts.append((basis_full,g))
        review.append(y[score]);arms.append(snap)
    return parts,raw,arms,np.concatenate(review)

def mix(bank,weights):return (weights[:,None,None,None]*bank).sum(0)

def replay(parts,credit,labels,ref):
    # No labels enter forecasts. Only the evaluator of the archive of frozen alternatives receives them.
    branches={k:[] for k in ('recent','only_2','only_3','learn')}
    distributions=[]
    for u,(bank,g) in enumerate(parts):
        pool={k:np.empty((150,10,10)) for k in branches}
        slices=[]
        for j in (0,1):
            curr=credit[u][j]
            c2=.5**(u-1)*credit[1][j] if u>=2 else np.zeros(3)
            c3=.5*credit[2][j] if u==3 else np.zeros(3)
            # Round 1 has identical credits for all three histories and cancels in softmax.
            z=bank[:,g==j]
            for key,shift in zip(branches,[0,c2,c3,c2+c3]):
                pool[key][g==j]=mix(z,policy(curr+shift))
            def score(shift):
                return int(hit(route(mix(z,policy(curr+shift))),labels[150*u:150*u+150][g==j]).sum())
            # Each old block can only permute its three labels. The round-2 permutation persists.
            slices.append(np.array([[score(c2[list(p)]+c3[list(q)]) for q in PERM] for p in PERM]))
        distributions.append(slices)
        for k in branches:branches[k].append(pool[k])
        probs=[*bank,bank.mean(0),pool['recent'],pool['learn']]
        sig=m.digest([[w.tolist() for w in route(q)] for q in probs])
        need(sig==ref['rounds'][u]['actions'],'pinned six-arm decision digest')
    # Two blocks x two independent states, 6^4 complete permutations, including identity.
    hist=Counter()
    for p,q,r,s in product(range(6),repeat=4):
        total=sum(a[p,r]+b[q,s] for a,b in distributions)
        hist[int(total)]+=1
    need(sum(hist.values())==1296,'permutation count')
    return {k:np.concatenate(v) for k,v in branches.items()},hist

def summary(h,l,idx):
    return dict(rows=int(idx.sum()),both=int((idx&(h==1)&(l==1)).sum()),
                neither=int((idx&(h==0)&(l==0)).sum()),gain=int((idx&(l>h)).sum()),
                loss=int((idx&(l<h)).sum()),net=int((l-h)[idx].sum()))

def interval(A,B,i):
    # Exact first and last breakpoints of the upper envelope of all 1,200 affine action scores.
    a,b=A[i],B[i];r=int(a.argmax());s=int(b.argmax())
    def radius(x,y,k):
        return min(Fraction(int(x[k]-x[d]),int(x[k]-x[d])+int(y[d]-y[k]))
                   for d in np.flatnonzero(y>y[k]))
    left=radius(a,b,r);right=1-radius(b,a,s)
    need(0<left<=right<1,'open interval')
    return left,right

def report(q,labels,groups):
    A,B=[action_scores(q[k]) for k in ('recent','learn')]
    row=np.arange(len(A));a=A.argmax(1);b=B.argmax(1)
    site=(a//120)!=(b//120);changed=a!=b;within=changed&~site
    def win(z,r):
        j=z.reshape(len(z),10,120)[row,r].argmax(1)
        return hit((r,MASK[j]),labels)
    h=win(A,a//120);l=win(B,b//120)
    need(all(np.all(z.max(1)<.34*SCALE) for z in (A,B)),'unexpected act')
    need(all(np.array_equal(hit(route(q[k]),labels),v) for k,v in [('recent',h),('learn',l)]),'enumeration')
    need(all(((z==z.max(1,keepdims=True)).sum(1)==1).all() for z in (A,B)),'boundary tie')
    ab=win(B,a//120);ba=win(A,b//120)
    # Counterfactual: sites chosen by the first arm, within-site rankings chosen by the second.
    squares={'current_current':int(h.sum()),'current_recursive':int(ab.sum()),
             'recursive_current':int(ba.sum()),'recursive_recursive':int(l.sum())}
    site_part=int((ba-h+l-ab).sum())/2
    old=A[row,a]-A[row,b];new=B[row,b]-B[row,a]
    gap=np.sort(A.reshape(len(A),10,120).max(2),axis=1)
    loc=np.sort(A.reshape(len(A),10,120)[row,a//120],axis=1)
    local=loc[:,-1]-loc[:,-2];global_gap=gap[:,-1]-gap[:,-2]
    # Strict bound for label-invariant screening of changes.
    delta=np.abs(scaled(q['recent'])-scaled(q['learn'])).max((1,2))
    safe=(2*delta<local)&(6*delta<global_gap)
    need(not (safe&changed).any(),'false stability certificate')
    breaks=[interval(A,B,int(i)) for i in np.flatnonzero(changed)]
    def pp(x):return round(float(x)*100/SCALE,9)
    bins=[0,.001,.005,.01,.05,1]
    extremes={}
    for key,ix in [('changes',changed),('position',site),('within',within),('gains',l>h),('losses',h>l)]:
        def desc(arr):
            v=arr[ix];return dict(min=pp(v.min()),median=pp(np.median(v)),max=pp(v.max()),
                                  count_by_bin=np.histogram(v*100/SCALE,bins=bins)[0].tolist())
        extremes[key]=dict(before_pp=desc(old),after_pp=desc(new))
    bracket=Counter(min(3,int(v*4)) for v,_ in breaks)
    interpolation=[]
    for i in range(5):
        # Sensitivity check only, never sent back to the selector.
        c=((4-i)*A+i*B).argmax(1)
        candidate=hit((c//120,MASK[c%120]),labels)
        interpolation.append(dict(step=i,correct=int(candidate.sum()),delta=summary(h,candidate,c!=a)))
    group={}
    for u in range(4):
        for k in range(2):
            idx=(row//150==u)&(groups==k)
            group[str(u+1)+'_'+str(k)]=dict(all=summary(h,l,idx),changes=summary(h,l,idx&changed),
                position=summary(h,l,idx&site),within=summary(h,l,idx&within))
    return dict(current=int(h.sum()),recursive=int(l.sum()),all=summary(h,l,row>=0),
        changed=summary(h,l,changed),position=summary(h,l,site),within=summary(h,l,within),
        grid=squares,average_paths={'site':site_part,'row':int((l-h).sum())-site_part},
        current_site_row_swaps=summary(h,ab,row>=0),recursive_site_row_swaps=summary(ba,l,row>=0),
        rescored_under_recursive=dict(expected_extra_hits=round(float(new.sum())/SCALE,10)),
        rescored_under_current=dict(expected_lost_hits=round(float(old.sum())/SCALE,10)),
        margins=extremes,bins_pp=bins,group=group,
        robust=dict(fixed=int(safe.sum()),uncertain=int((~safe).sum()),changed_and_fixed=int((safe&changed).sum())),
        path=dict(interpolation=interpolation,min_break=round(float(min(x for x,y in breaks)),9),
                  max_break=round(float(max(y for x,y in breaks)),9),
                  direct=sum(x==y for x,y in breaks),first_break_quartiles=[bracket[i] for i in range(4)]),
        diagnostic_act=0)

def main(path):
    for name,d in PINS.items():need(sha256((P/name).read_bytes()).hexdigest()==d,'input '+name)
    m.verify_clock(path)
    ref=json.loads((P/'memory30.json').read_text())
    x,y,_=m.load414(path)
    parts,credit,arms,labels=forecast(x,y)
    need(np.allclose(credit[0],credit[0][:,:1]),'first block')
    q,perms=replay(parts,credit,labels,ref)
    z=report(q,labels,np.concatenate([g for _,g in parts]))
    check=ref['history']['recent->learn'];s=z['changed']
    need((z['current'],z['recursive'],s['rows'],s['gain'],s['loss'])==(166,165,check['change'],check['gain'],check['loss']),'archive')
    h=hit(route(q['recent']),labels)
    branches={}
    for k,v in q.items():
        d,masks=route(v);r,a=route(q['recent'])
        idx=(r!=d)|(a!=masks)
        l=hit((d,masks),labels)
        branches[k]=dict(hits=int(l.sum()),delta=summary(h,l,idx))
    need(perms[165]>0,'identity count')
    z.update(weights=arms,old_credit_ablation=branches,permutation=dict(count=sum(perms.values()),
             histogram=dict(sorted(perms.items())),below=sum(v for t,v in perms.items() if t<165),
             equal=perms[165],above=sum(v for t,v in perms.items() if t>165)),
             scope='414_DEV_MEMORY30_FROZEN_REVIEW',pinned_six_arms_reproduced=True,promotions=0)
    return z
if __name__=='__main__':
    print(json.dumps(main(sys.argv[1]),sort_keys=True,indent=2,allow_nan=False))

