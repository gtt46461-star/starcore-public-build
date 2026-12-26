"""Pinned DEV audit of selector31. No raw rows, issued numbers or production writes."""
from pathlib import Path
import sys, json, hashlib
from itertools import combinations
import selector31 as s
import numpy as np
from quality import need

ROOT=Path(__file__).resolve().parent
PIN={'selector31.py':'4adb185399ff0f7e594ee3a3713acb5b6b60711286aea2395743acf18c4279ac',
     'selector31.json':'2d6fda944e4a7af2ffa0007ac55849dc898630b417f9200ada73d7aa798ad134'}
SEEDS=range(3104,3112)
R=np.arange(600)

def prepare(v,c,y):
    """Independent reconstruction of the source features and label weights."""
    features=[];weights=[];hits=[]
    for offers,cell,result in zip(v,c,y):
        votes=[(int(w>>10),set(i for i in range(10) if (w>>i)&1)) for w in offers]
        feature=[];weight=[];hit=[]
        for j,(pos,numbers) in enumerate(votes):
            same=sum((pos,numbers)==x for x in votes)
            w=[float(i==j) for i in range(7)]
            w.extend([2*(int(cell)&1)-1,2*(int(cell)>>1)-1,same/7,
                      sum(pos==p for p,_ in votes)/7,
                      sum(len(numbers&q) for p,q in votes if pos==p)/21,
                      sum(len(numbers&q) for _,q in votes)/21,1])
            feature.append(w);weight.append(1/same);hit.append(int(result[pos] in numbers))
        features.append(feature);weights.append(np.array(weight)/sum(weight));hits.append(hit)
    return np.array(features),np.array(weights),np.array(hits)

def train(data,first,second,active=(True,True,True),rename=False):
    x,weight,labels=data
    if rename:
        x=x.copy()
        x[:,:,:7]=x[:,:,:7][:,:,::-1]
    init=[]
    for seed in SEEDS:
        rand=np.random.default_rng(seed)
        init.append((rand.standard_normal((14,16))/np.sqrt(14),rand.standard_normal((17,8))/np.sqrt(17)))
    start=[np.stack([init[i][0] for i in first]),np.stack([init[j][1] for j in second]),
           np.zeros((len(first),9,1))]
    a,b,d=[u.copy() for u in start];one=np.ones((len(first),7,1))
    preds=[];movement=[];initial=[]
    for t,z in enumerate(x):
        u=np.tanh(z@a)
        h=np.concatenate((u,one),axis=2)
        v=np.tanh(h@b)
        k=np.concatenate((v,one),axis=2)
        p=1/(1+np.exp(-(k@d+np.log(3/7))))
        preds.append(p[:,:,0])
        # One gradient step after recording all seven probabilities. No label in the pre-update pass.
        delta=(p-labels[t,:,None])*weight[t,:,None]
        dy=(delta@d[:,:-1].transpose(0,2,1))*(1-v*v)
        dx=(dy@b[:,:-1].transpose(0,2,1))*(1-u*u)
        gradients=(z.T@dx,h.transpose(0,2,1)@dy,k.transpose(0,2,1)@delta)
        if t<2:initial.append([float(np.linalg.norm(g[0])) for g in gradients])
        for on,m,g in zip(active,(a,b,d),gradients):
            if on:m-=.08*g
        if (t+1)%150==0:
            movement.append([float(np.linalg.norm((m-w)[0])) for m,w in zip((a,b,d),start)])
    return np.stack(preds,axis=1),dict(first_two_gradient_norms=initial,displacement_150=movement)

def project(v,h,p):
    i=p.argmax(2)
    return v[R,i],h[R,i]

def contrast(a,b,u,w):
    changed=a!=b
    need(not ((u!=w)&~changed).any(),'same ticket mismatch')
    return dict(changed=int(changed.sum()),saved=int((w>u).sum()),lost=int((w<u).sum()),
                net=int(w.sum()-u.sum()))

def moments(x):
    return dict(min=float(x.min()),avg=float(x.mean()),max=float(x.max()))

def summary(v,h,p):
    a,r=project(v,h,p)
    return dict(hits=r.sum(1).tolist(),mean_hits=float(r.sum(1).mean()),
                by_round=r.reshape(len(p),4,150).sum(2).tolist())

def run(path):
    for name,sig in PIN.items():need(hashlib.sha256((ROOT/name).read_bytes()).hexdigest()==sig,name)
    baseline=json.loads((ROOT/'selector31.json').read_text())
    v,c,y=s.collect(path)
    x,w,h=prepare(v,c,y)
    need(np.array_equal(h,s.g.hit(v,y)) and np.allclose(w.sum(1),1),'label construction')
    ref=[s.run(v,c,y,i) for i in SEEDS]
    all_p,logs=train((x,w,h),np.repeat(np.arange(8),8),np.tile(np.arange(8),8))
    p=all_p[::9]
    a,r=project(v,h,p)
    need(max(float(abs(p[i]-o[-1]).max()) for i,o in enumerate(ref))<1e-11,'replay probabilities')
    need(all(np.array_equal(a[i],o[1][:,3]) for i,o in enumerate(ref)),'replay proposals')
    need(r.sum(1).tolist()==baseline['seeds'],'pinned hit counts')
    # Compare each separate layer's initialization over the entire preselected 8 x 8 crossing.
    table=project(v,h,all_p)[1].sum(1).reshape(8,8)
    z=table.astype(float);mu=z.mean();d1=z.mean(1,keepdims=True)-mu;d2=z.mean(0,keepdims=True)-mu
    pieces=np.array([(d1*d1).mean(),(d2*d2).mean(),np.square(z-mu-d1-d2).mean()])
    need(np.isclose(pieces.sum(),z.var()),'factorial accounting')
    controls={}
    for setting,(flags,rename) in {
        'head_only':((0,0,1),False),'freeze_first':((0,1,1),False),'freeze_second':((1,0,1),False),
        'rename_sources':((1,1,1),True)}.items():
        alt,_=train((x,w,h),range(8),range(8),flags,rename)
        b,t=project(v,h,alt)
        controls[setting]=dict(**summary(v,h,alt),to_full=contrast(b,a,t,r),
                               first_to_full=contrast(b[0],a[0],t[0],r[0]))
    # Verify that the original estimator is independent of the order of offered rows if
    # the source features and tie break order are preserved. The rename arm instead changes input IDs alone.
    undo=np.arange(6,-1,-1)
    rev,unused=train((x[:,undo],w[:,undo],h[:,undo]),range(8),range(8))
    need(np.max(abs(rev[:,:,undo]-p))<1e-11 and np.array_equal(project(v,h,rev[:,:,undo])[0],a),'order')
    pairs=np.array([[(a[i]!=a[j]).sum(),(r[i]!=r[j]).sum()] for i,j in combinations(range(8),2)])
    issue_diff=np.array([len(set(row)) for row in a.T])
    margin=p.max(2)-np.where(a[:,:,None]!=v[None,:,:],p,-1).max(2)
    need((margin>=0).all() and (margin<=1).all(),'distinct alternative')
    # Compare a stronger-looking initialization with the others on exactly the same rows.
    common=(h[:,0]+h[:,1])==0
    inside=(h.max(1)>0)&common
    old=((a==v[:,0])|(a==v[:,1]))
    inherited=old.sum(1).tolist()
    retained=(r*(old&~common)).sum(1).tolist()
    need(np.array_equal(r.sum(1),168-(1-r[:,~common]).sum(1)+r[:,inside].sum(1)),'failure buckets')
    mixtures=(p.mean(0).argmax(1))
    pooled=h[R,mixtures]
    blocks=r.reshape(8,4,150).sum(2)
    # At each boundary, choose one initialization on past disclosed outcomes only.
    forward=[]
    for end in (1,2,3):
        score=blocks[:,:end].sum(1);i=int(score.argmax())
        forward.append(dict(prefix=end*150,chosen=SEEDS[i],prefix_hits=int(score[i]),prefix_ties=int((score==score.max()).sum()),
            next_hits=int(blocks[i,end]),next_mean=float(blocks[:,end].mean()),
            next_best_retrospective=int(blocks[:,end].max()),remaining_hits=int(blocks[i,end:].sum()),
            remaining_mean=float(blocks[:,end:].sum(1).mean())))
    # The feature and proposal stream is fixed, including future base forecasts. This tests upper-layer causality only.
    zz=h.copy()
    zz[300:]=1-zz[300:]
    probe,_=train((x,w,zz),range(8),range(8))
    need(np.array_equal(probe[:,:301],p[:,:301]) and not np.array_equal(probe[:,301:],p[:,301:]),'timing')
    head0=np.array(logs['first_two_gradient_norms'])
    need(not head0[0,:2].any() and head0[0,2]>0 and (head0[1]>0).all(),'first update')
    # A fixed source baseline, no data-dependent tuning. All thresholds are only DEV diagnostics.
    anchored={}
    for bps in [0,50,100,200,400]:
        take=p.max(2)>p[:,:,1]+bps/10000
        vote=np.where(take,a,v[:,1])
        result=np.where(take,r,h[:,1])
        anchored[str(bps)]={'hits':result.sum(1).tolist(),'avg':float(result.sum(1).mean()),
                'old_to_trial':contrast(np.broadcast_to(v[:,1],a.shape),vote,np.broadcast_to(h[:,1],r.shape),result),
                'on_common':int(result[:,common].sum())}
    # Weighted CE over all proposals, versus hit of one chosen proposal.
    ce=(-np.log(p)*h-np.log1p(-p)*(1-h))*w
    fixed=(-np.log(.3)*h-np.log(.7)*(1-h))*w
    info=dict(scope='414_SELECTOR_DEV',promotions=0,replay_rows=int(a.size),round_order=list(SEEDS),
        full=summary(v,h,p),max_hits=int(r.sum(1).max()),min_hits=int(r.sum(1).min()),
        first_minus_average_by_round=(blocks[0]-blocks.mean(0)).tolist(),
        old_miss_rescues=r[:,inside].sum(1).tolist(),loss_outside_common=(1-r[:,~common]).sum(1).tolist(),
        seed_pairs=dict(proposal=moments(pairs[:,0]),hit=moments(pairs[:,1])),
        distinct_votes={str(int(t)):int((issue_diff==t).sum()) for t in np.unique(issue_diff)},
        winning_votes=np.bincount(r.sum(0),minlength=9).tolist(),
        unique_agreement_with_mean=int((a==v[R,mixtures]).all(0).sum()),
        old_pair_common=int(common.sum()),covered=int(inside.sum()),
        first_to_mean=contrast(a[0],v[R,mixtures],r[0],pooled),
        first_vs_low=contrast(a[int(r.sum(1).argmin())],a[0],r[int(r.sum(1).argmin())],r[0]),
        ce_uniform=float(fixed.sum()/600),weighted_ce=(ce.sum((1,2))/600).tolist(),
        top_two_gap_pp=np.percentile(margin*100,[10,50,90]).tolist(),
        exact_ties=int((margin==0).sum()),one_point=int((margin*100<=1).sum()),controls=controls,
        cross=dict(hit_table=table.tolist(),average=float(mu),sum_of_squares_share=(pieces/pieces.sum()).tolist()),
        old_action=inherited,old_action_hits=retained,first_gradients=logs,forward=forward,anchored_bps=anchored,
        prefix_pick_total=sum(o['next_hits'] for o in forward),prefix_uniform_expected=sum(o['next_mean'] for o in forward),
        prefix_test=True,order_check=True)
    def reduce(x):
        if isinstance(x,float):return round(x,9)
        if isinstance(x,dict):return {k:reduce(v) for k,v in x.items()}
        if isinstance(x,list):return [reduce(v) for v in x]
        return x
    return reduce(info)

if __name__=='__main__':
    print(json.dumps(run(sys.argv[1]),sort_keys=True,indent=2,allow_nan=False))
