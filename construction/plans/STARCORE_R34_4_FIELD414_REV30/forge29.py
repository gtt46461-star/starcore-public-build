"""Small offline program search. Each generation has unshared state and an inaccessible review target.
An engineering experiment, not an app certificate or evidence of an advantage in new data.
"""
import os
for key in ('OPENBLAS_NUM_THREADS','MKL_NUM_THREADS','OMP_NUM_THREADS'):os.environ[key]='1'
import argparse, itertools, json, zipfile
from concurrent.futures import ProcessPoolExecutor
import numpy as np
from route_lab import load414,need
from lab import ordinal
from evolution_lab import digest
FAMS=('lag','reflect','transport','switch')
ARMS=('fixed','retain','allocate','rewrite','ordered','adaptive','index')
LAGS=(1,2,3,4,6,8,15,20)
POOL=[[(name,*args) for args in itertools.permutations(LAGS,k)] for name,k in zip(FAMS,[1,2,3,3])]

CASES=('null','stable','related','redraw','blend')
R=24
def verify_clock(fn):
    with zipfile.ZipFile(fn) as z:doc=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    rows=sorted(next(x['rows'] for x in doc['recentEvidence'] if x['table']=='draws'),key=lambda r:r['issue'])
    k=np.array([ordinal(r['issue']) for r in rows])
    s=np.array([int(r['first_seen_at']) for r in rows]);c=np.array([int(r['open_time'])-5000 for r in rows])
    idx=np.array([i for i in range(24,len(k)) if k[i]-k[i-24]==24 and max(s[i-24:i])<c[i]])
    slacks=[int(c[idx[b+t]]-max(s[idx[b:b+t]])) for b in (0,615,1230,1845) for t in (240,370,465,615)]
    need(min(slacks)>0 and len(idx)==2463,'availability')
    return min(slacks)
def eval_one(x,p):
    # x shape [rows,24,10], newest first
    op,*lag=p;a=x[:,lag[0]-1]
    if op=='lag':return a
    b=x[:,lag[1]-1]
    if op=='switch':return np.where((x[:,lag[2]-1,:1]<5),a,b)
    c=a if op=='reflect' else x[:,lag[2]-1]
    return np.take_along_axis(a,np.take_along_axis(np.argsort(b,axis=1),c,1),1)
def make(case,j):
    # Held only in the evaluator, never passed to the search.
    rng=np.random.default_rng(np.random.SeedSequence([2950,CASES.index(case),j]))
    pool=POOL[2];seed=pool[int(rng.integers(len(pool)))]
    nearby=[s for s in pool if s[1:3]==seed[1:3] and s!=seed]
    rng.shuffle(nearby)
    rules=([seed]*4 if case in ('stable','null','blend') else
           [seed]+nearby[:3] if case=='related' else [pool[k] for k in rng.choice(len(pool),4,replace=False)])
    partner=POOL[1][int(rng.integers(len(POOL[1])))]
    prob=0. if case=='null' else .1
    z=np.array([rng.permutation(10) for i in range(2484)],dtype=np.int16)
    oracle=[]
    def one(p,t):
        if len(p)==3:_,a,b=p;c=a
        else:_,a,b,c=p
        return z[t-a,np.argsort(z[t-b])[z[t-c]]]
    for i in range(2460):
        t=i+24
        h=one(rules[i//615],t);k=one(partner,t) if case=='blend' else h
        oracle.append([h,k])
        if rng.random()<prob:z[t]=h if rng.random()<.5 else k
    return z[np.arange(24,2484)[:,None]-np.arange(1,25)],z[24:],(prob,np.array(oracle))
def retrieve(hist,labels,tape):
    # For A o Binv o C, compare inverse-A(label) with inverse-B(C) on fitting rows alone.
    need(len(hist)==len(labels)==240,'index boundary')
    inv={a:np.argsort(hist[:,a-1],1) for a in LAGS}
    left={a:np.take_along_axis(inv[a],labels,1) for a in LAGS}
    right={(b,c):np.take_along_axis(inv[b],hist[:,c-1],1) for b,c in itertools.permutations(LAGS,2)}
    totals=[np.count_nonzero(left[a]==right[b,c]) for _,a,b,c in POOL[2]]
    return sorted(tape,key=lambda j:-totals[j]),totals
def schedule(arm,state,tapes):
    caps=[8,16,48,48]
    anchor=tuple(state['anchor']) if arm!='fixed' and state.get('anchor') else None
    if anchor:
        f=FAMS.index(anchor[0])
        if arm in ('allocate','rewrite','ordered','adaptive') and f>0:
            donor=3 if f==2 else 2
            caps[f]+=24;caps[donor]-=24
    plan=[];insert=0
    for h,name in enumerate(FAMS):
        bag=[]
        if anchor and anchor[0]==name:
            bag.append(anchor)
            if arm in ('rewrite','ordered','adaptive'):
                # The last accepted constructor emits a typed rule for the next generation.
                for pattern in state['rule']:
                    for idx in tapes[h]:
                        p=POOL[h][idx]
                        if p not in bag and all(a==0 or a==b for a,b in zip(pattern,p[1:])):
                            bag.append(p);insert+=1
                        if len(bag)>=min(24 if arm=='rewrite' else 6,caps[h]):break
                    if len(bag)>=min(24 if arm=='rewrite' else 6,caps[h]):break
        for idx in tapes[h]:
            if len(bag)>=caps[h]:break
            p=POOL[h][idx]
            if p not in bag:bag.append(p)
        plan+=bag
    need(len(plan)==len(set(plan))==120,'budget')
    return plan,insert
def inherit(arm,state,p):
    if arm in ('fixed','index') or p is None:return dict(g=state['g']+1,anchor=None,rule=[],parent=digest(state))
    patterns=[]
    if arm in ('rewrite','ordered','adaptive'):
        changed=[];previous=state.get('anchor')
        if previous and previous[0]==p[0]:
            changed=[i for i,(a,b) in enumerate(zip(previous[1:],p[1:])) if a!=b]
        # A proven child can specialize a new wildcard order. Carry the prior order on exact repeats.
        old=state.get('rule',[]) if previous and previous[0]==p[0] else []
        order=changed+[pat.index(0) for pat in old]+list(range(len(p)-1))
        if arm=='ordered':order=list(range(len(p)-1))
        for k in dict.fromkeys(order):
            pat=list(p[1:]);pat[k]=0;patterns.append(pat)
    return dict(g=state['g']+1,anchor=list(p),rule=patterns,parent=digest(state))
def gain(matches,w):
    return 2*w*(matches-.1)-.9*w*w
def choose(plan,cache,dev,truth):
    need(len(dev)==len(truth)==465,'dev')
    for p in plan:
        if p not in cache:
            v=eval_one(dev,p)
            cache[p]=(v,(v==truth).mean(1))
    scores=np.array([cache[p][1] for p in plan])
    w=np.clip((scores[:,:240].sum(1)-24)/(.9*256),0,.5)
    select=gain(scores[:,240:370].mean(1),w)
    order=np.argsort(-select,kind='stable')
    i=order[0]
    def get(k):
        x,m=cache[plan[k]]
        return x,m,w[k]
    x,m,u=get(i)
    # Choose among top eight using SELECT only, including the one-parent endpoint.
    best=float(select[i]);alpha=1.;j=i
    for k in order[1:8]:
        z,r,v=get(k)
        overlap=(x[240:370]==z[240:370]).mean()-.1
        norm=.9*(u*u+v*v)-2*overlap*u*v
        if norm<=1e-15:continue
        a=float(np.clip(.5+.5*(select[i]-select[k])/norm,0,1))
        val=a*select[i]+(1-a)*select[k]+a*(1-a)*norm
        if val>best+1e-12:
            best=val;alpha=a;j=k
    z,r,v=get(j)
    j1=float(gain(m[370:].mean(),u));j2=float(gain(r[370:].mean(),v))
    overlap=(x[370:]==z[370:]).mean()-.1
    both=alpha*j1+(1-alpha)*j2+alpha*(1-alpha)*(.9*(u*u+v*v)-2*overlap*u*v)
    # Evaluate the same alternatives, never tune alpha on judge.
    kind=max(range(4),key=lambda h:(0.,j1,j2,both)[h])
    if kind==0:return [],None
    if kind==1:return [(plan[i],float(u))],plan[i]
    if kind==2:return [(plan[j],float(v))],plan[j]
    return [(plan[i],float(u)*alpha),(plan[j],float(v)*(1-alpha))],(plan[i] if u*alpha>=v*(1-alpha) else plan[j])
def act(program,past,tie):
    site,noise=tie
    prob=np.full((len(past),10,10),.1*(1-sum(w for _,w in program)))
    row=np.arange(len(past))[:,None]
    for p,w in program:
        need(w>0,'dead branch')
        v=eval_one(past,p)
        prob[row,np.arange(10),v]+=w
    need(np.allclose(prob.sum(1),1) and np.allclose(prob.sum(2),1) and prob.min()>=0,'permutation')
    top=np.take_along_axis(prob,np.argsort(-prob,axis=-1)[:,:,:3],-1).sum(2)
    idx=np.argmax(np.take_along_axis(top,site,1),axis=1)
    chosen=site[row[:,0],idx]
    q=prob[row[:,0],chosen]
    pick=np.take_along_axis(noise,np.argsort(-np.take_along_axis(q,noise,1),axis=1,kind='stable')[:,:3],1)
    return chosen,pick,np.take_along_axis(q,pick,1).sum(1)
def run(past,y,info,seed):
    states={a:dict(g=0,anchor=None,rule=[],parent='') for a in ARMS}
    rows=[]
    for e in range(4):
        b=615*e;t=b+465;end=b+615
        rng=np.random.default_rng(np.random.SeedSequence([2940,seed,e]))
        tapes=[rng.permutation(len(pool)) for pool in POOL]
        ties=[np.argsort(rng.random((150,10)),axis=1) for _ in range(2)]
        cache={};results={}
        for arm in ARMS:
            state=states[arm]
            inputs=list(tapes)
            if arm=='index':
                inputs[2],totals=retrieve(past[b:b+240],y[b:b+240],tapes[2])
            plan,n=schedule(arm,state,inputs)
            program,parent=choose(plan,cache,past[b:t],y[b:t])
            next_state=inherit(arm,state,parent)
            sealed=digest(next_state)
            restored=json.loads(json.dumps(next_state))
            need(sealed==digest(restored) and restored['parent']==digest(state),'resume')
            states[arm]=restored
            sel,action,q=act(program,past[t:end],ties)
            # No scoring label has been supplied before this point.
            idx=np.arange(150)
            hit=(action==y[t:end][idx,sel,None]).any(1)
            mask=q>=.34
            row=dict(action_digest=digest(np.column_stack((sel,np.sort(action,axis=1))).tolist()),
                     screened=336 if arm=='index' else 0,generation=e+1,prior=digest(state),saved=sealed,plan=digest(plan),proposed=len(plan),
                     rewritten=n,selected=len(program),model=digest(program),hits=int(hit.sum()),n=150,
                     act=int(mask.sum()),act_hit=int(hit[mask].sum()),brier_delta_sum=round(float(((.3-hit)**2-(q-hit)**2).sum()),9))
            if info is not None:
                rate,target=info
                good=(action[:,:,None]==target[t:end][idx,:,sel][:,None,:]).any(1).mean(1)
                row['known_mean']=round(float(.30*(1-rate)+rate*good.mean()),10)
            results[arm]=row
        if e==0:need(len(set(results[a]['model'] for a in ARMS[:-1]))==1,'common start')
        rows.append(results)
    return rows
def aggregate(runs):
    out={}
    for arm in ARMS:
        r=[e[arm] for run in runs for e in run]
        hits=sum(x['hits'] for x in r);n=len(r)*150
        z=dict(n=n,hits=hits,hit_rate=round(hits/n,8),act=sum(x['act'] for x in r),
               act_hit=sum(x['act_hit'] for x in r),fusions=sum(x['selected']==2 for x in r),
               uniform=sum(x['selected']==0 for x in r),injected_by_rule=sum(x['rewritten'] for x in r),
               mean_brier_gain=round(sum(x['brier_delta_sum'] for x in r)/n,8))
        if 'known_mean' in r[0]:
            z.update(known_mean=round(float(np.mean([x['known_mean'] for x in r])),8),
                     generation_known_means=[round(float(np.mean([run[j][arm]['known_mean'] for run in runs])),8) for j in range(4)])
        out[arm]=z
    gap=[sum(d['rewrite']['hits']-d['allocate']['hits'] for d in row[1:]) for row in runs]
    out['paired_after_first']=dict(rewrite_minus_allocate_hits=gap,
                w_t_l=[sum(v>0 for v in gap),sum(v==0 for v in gap),sum(v<0 for v in gap)])
    ds=[sum(d['adaptive']['hits']-d['ordered']['hits'] for d in row[1:]) for row in runs]
    out['priority_test']=dict(delta_hits=ds,w_t_l=[sum(k>0 for k in ds),sum(k==0 for k in ds),sum(k<0 for k in ds)],
        windows=len(runs)*3,
        differences={key:sum(d['adaptive'][key]!=d['ordered'][key] for run in runs for d in run[1:]) for key in ('plan','model','action_digest')})
    return out
def worker(pair):
    case,j=pair
    return case,run(*make(case,j),j+1)
def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('report');ap.add_argument('--workers',type=int,choices=range(1,7),default=2)
    args=ap.parse_args()
    past,y,_=load414(args.report)
    slack=verify_clock(args.report)
    # Algebra: simultaneous relabeling commutes with transport, unlike a numeric switch.
    q=np.random.default_rng(29001).permutation(10)
    for fam in range(3):
        for p in POOL[fam]:
            r=eval_one(past[:12],p)
            need(np.array_equal(q[r],eval_one(q[past[:12]],p)),'equivariance')
            need(np.all(np.sort(r,1)==np.arange(10)),'row')
    _,fast=retrieve(past[:240],y[:240],range(len(POOL[2])))
    need(fast==[int((eval_one(past[:240],p)==y[:240]).sum()) for p in POOL[2]],'factorization')
    # Positive control: a changed third input must reorder generation and change the actual child set.
    t0=dict(g=0,anchor=None,rule=[],parent='')
    s1=inherit('adaptive',t0,('transport',1,2,3))
    s2=inherit('adaptive',s1,('transport',1,2,4))
    s3=inherit('ordered',s1,('transport',1,2,4))
    tapes=[list(range(len(f))) for f in POOL]
    left=schedule('adaptive',s2,tapes)[0];right=schedule('ordered',s3,tapes)[0]
    # The rank-tape test uses reverse order so both rewrites are not swallowed by the random tail.
    if set(left)==set(right):
        tapes=[v[::-1] for v in tapes]
        left=schedule('adaptive',s2,tapes)[0];right=schedule('ordered',s3,tapes)[0]
    need(set(left)!=set(right),'dead production')
    base=run(past,y,None,0)
    changed=y.copy()
    for j in range(4):
        a=j*615+465;changed[a:a+150]=np.roll(y[a:a+150],1,1)
    alt=run(past,changed,None,0)
    need(all(x[arm][k]==z[arm][k] for x,z in zip(base,alt) for arm in ARMS for k in
             ('model','prior','saved','plan','act','action_digest')),'labels entered selection')
    with ProcessPoolExecutor(max_workers=args.workers) as pool:
        results=list(pool.map(worker,[(a,j) for a in CASES for j in range(R)]))
    synthetic={k:aggregate([v for c,v in results if c==k]) for k in CASES}
    out=dict(scope='DEV_FOUR_GENERATIONS_NO_AUTHORIZATION',programs_by_type=dict(zip(FAMS,map(len,POOL))),
        factorization_checks=len(fast),rule_positive_control=len(set(left)-set(right)),review_label_control='PASS_SEPARATE_SCORER_ARRAY',clock_min_ms=slack,synthetic_repetitions=R,
        retained=aggregate([base]),chain=base,synthetic=synthetic)
    print(json.dumps(out,indent=2))
if __name__=='__main__':main()
