"""Rev29 replay and controlled distribution changes. No deployment, no exported actions or labels."""
from pathlib import Path
import hashlib, argparse, json
from concurrent.futures import ProcessPoolExecutor
import forge29 as f
import numpy as np
from quality import need
from evolution_lab import digest
BANK=f.POOL[2]
REPS=24
CASES=('null','stable','scatter','single_site','outside','site_shift')
SITE=('single_site','site_shift')
FILES={'forge29.py':'19a52c5af63362f53c6ffbab6a2aeef9c45ac610463405e82e381e7ea4ddeae0',
       'forge29.json':'38c0df4f1c6c5cf4a10de3c2b7a55f7e5ffa0c6b2f3df19e0998271c631f913e',
       'route_lab.py':'e6c098c318736a4a86de6e18281fa0363e56818b6212ff07cdb3fa16e5513dd6'}

def generate(case,j):
    if case=='null':
        past,y,(q,target)=f.make('null',j)
        return past,y,(target[:,0],None,None)
    # Use the *identical* generator tape, initial rows and constructor as Rev29 stable.
    rng=np.random.default_rng(np.random.SeedSequence([2950,f.CASES.index('stable'),j]))
    prog=BANK[int(rng.integers(len(BANK)))]
    near=[p for p in BANK if p[1:3]==prog[1:3] and p!=prog]
    rng.shuffle(near);rng.integers(len(f.POOL[1]))
    z=np.array([rng.permutation(10) for _ in range(2484)],dtype=np.int16)
    coin=[]
    for i in range(2460):
        coin.append(rng.random())
        if coin[-1]<.1:rng.random()
    extra=np.random.default_rng(np.random.SeedSequence([3003,j]))
    first=int(extra.integers(10))
    sites=[first]*4
    if case=='site_shift':
        sites[1:]=extra.permutation([i for i in range(10) if i!=first])[:3].tolist()
    if case=='outside':prog=(*prog[:3],7)
    _,a,b,c=prog
    target=[]
    for i,u in enumerate(coin):
        t=i+24
        row=z[t-a,np.argsort(z[t-b])[z[t-c]]]
        target.append(row)
        if case in ('stable','outside') and u<.1:z[t]=row
        if (case=='scatter' and u<.9) or (case in SITE and u<.1):
            s=sites[i//615] if case in SITE else int(extra.integers(10))
            j2=int(np.argmax(z[t]==row[s]))
            z[t,s],z[t,j2]=z[t,j2],z[t,s]
    x=z[np.arange(24,2484)[:,None]-np.arange(1,25)]
    y=z[24:]
    target=np.array(target)
    if case=='stable':
        orig,labels,(_,law)=f.make(case,j)
        need(np.array_equal(x,orig) and np.array_equal(y,labels) and np.array_equal(law[:,0],target),'old tape')
    need((np.sort(y,axis=1)==np.arange(10)).all(),'permutations')
    return x,y,(target,sites,prog)

def matches(x,y):
    inv={a:np.argsort(x[:,a-1],1) for a in f.LAGS}
    left={a:np.take_along_axis(inv[a],y,1) for a in f.LAGS}
    right={(b,c):np.take_along_axis(inv[b],x[:,c-1],1) for b,c in f.itertools.permutations(f.LAGS,2)}
    return np.array([left[a]==right[b,c] for _,a,b,c in BANK])

def one_rank(counts,x,tie):
    k,s=np.unravel_index(np.argmax(counts),counts.shape)
    top=f.eval_one(x,BANK[k])[:,s]
    order=tie[1]
    rem=order[order!=top[:,None]].reshape(len(x),9)
    return np.full(len(x),s),np.column_stack([top,rem[:,:2]])

def score(y,site,act,case,info):
    n=len(y);idx=np.arange(n)
    need(site.shape==(n,) and act.shape==(n,3) and (np.diff(np.sort(act,1),axis=1)>0).all(),'action')
    hits=int((act==y[idx,site,None]).any(1).sum())
    if case=='history':return dict(hits=hits)
    target,hidden=info
    covered=(act==target[idx,site,None]).any(1)
    if case=='null':q=np.full(n,.3)
    elif case in SITE:
        # Conditional on a forced match at hidden, all other positions are uniform over 9 numbers.
        banned=(act==target[:,hidden,None]).any(1)
        q=.27+.1*np.where(site==hidden,covered,(3-banned)/9)
    else:q=.27+.1*covered
    need(q.max()<=.37+1e-12 and q.min()>=.27-1e-12,'conditional law')
    out=dict(hits=hits,expected_sum=round(float(q.sum()),10))
    if case in SITE:out['picked_site']=int((site==hidden).sum())
    return out

def simulate(x,y,truth,case,seed):
    need(len(y)==2460 and x.shape==(2460,24,10),'N')
    cumul=np.zeros((len(BANK),10),dtype=np.int64)
    winner_fit=[];winner_score=[];rows=[];corr=[]
    selected=0;hidden_fit=0;hidden_in_final=0
    for e in range(4):
        b=615*e;t=b+465;end=b+615
        rng=np.random.default_rng(np.random.SeedSequence([2940,seed,e]))
        tapes=[rng.permutation(len(pool)) for pool in f.POOL]
        ties=[np.argsort(rng.random((150,10)),axis=1) for _ in range(2)]
        xf=x[b:b+240];yf=y[b:b+240]
        tapes[2],totals=f.retrieve(xf,yf,tapes[2])
        plan,_=f.schedule('index',{},tapes)
        program,_=f.choose(plan,{},x[b:t],y[b:t])
        pos,pick,q=f.act(program,x[t:end],ties)
        selected+=int((q>=.34).sum())
        # Position-localized comparators use only the 240-row fitting blocks, never the reviews.
        counts=matches(xf,yf).sum(axis=1)
        need(np.array_equal(totals,counts.sum(1)),'bank identity')
        cumul+=counts
        policies=dict(index=(pos,pick),reset_site=one_rank(counts,x[t:end],ties),
                      cumulative_site=one_rank(cumul,x[t:end],ties))
        law=None
        if truth:
            target,sites,p=truth
            law=(target[t:end],sites[e] if case in SITE else None)
            if p in plan:hidden_fit+=1
            if any(p==k for k,w in program):hidden_in_final+=1
        review=y[t:end]
        stats={key:score(review,s,a,case,law) for key,(s,a) in policies.items()}
        if case=='history':
            stats['digest']={key:digest(np.column_stack((s,np.sort(a,axis=1))).tolist())
                             for key,(s,a) in policies.items()}
        rows.append(stats)
        # Label diagnostics only after all policies are frozen.
        a=np.array(totals)
        val=matches(x[t:end],review).sum((1,2))
        top=tapes[2][0]
        winner_fit.append(int(a[top]));winner_score.append(int(val[top]))
        corr.append(round(float(np.corrcoef(a,val)[0,1]),8))
    m=matches(x,y).sum(2,dtype=np.int16)
    if case=='history':
        for k,rule in enumerate(BANK):
            need(np.array_equal((f.eval_one(x,rule)==y).sum(1),m[k]),'count parity')
    need(not (m==9).any(),'9 impossible')
    d=dict(any_exact=int((m.max(0)==10).sum()),any_8_or_more=int((m.max(0)>=8).sum()),
           best_exact=int((m==10).sum(1).max()),fit_max=winner_fit,review_for_fit=winner_score,
           fit_review_correlation=corr,selected=selected,hidden_in_plan=hidden_fit,hidden_in_final=hidden_in_final)
    if case=='history':
        d.update(histogram=np.bincount(m.ravel(),minlength=11).tolist(),
                 reviewed_actions=[z['digest'] for z in rows])
    for arm in ('index','reset_site','cumulative_site'):
        d[arm]={name:sum(z[arm][name] for z in rows) for name in rows[0][arm]}
        d[arm].update(hits_by_round=[z[arm]['hits'] for z in rows])
    return d

def trial(spec):
    k,j=spec
    return k,simulate(*generate(k,j),k,j+1)

def total(samples):
    n=len(samples);out=dict(panels=n)
    for k in ('any_exact','any_8_or_more','best_exact','hidden_in_plan','hidden_in_final','selected'):
        vals=[s[k] for s in samples]
        out[k]=dict(min=min(vals),max=max(vals),total=sum(vals))
    for k in ('fit_max','review_for_fit'):
        out[k]=sum(sum(s[k]) for s in samples)
    out['mean_correlation']=round(float(np.mean([s['fit_review_correlation'] for s in samples])),8)
    for arm in ('index','reset_site','cumulative_site'):
        v=[s[arm] for s in samples]
        z=dict(n=n*600,hits=sum(i['hits'] for i in v),by_round=np.sum([i['hits_by_round'] for i in v],axis=0).tolist())
        z.update(hit_rate=round(z['hits']/z['n'],8),expected_rate=round(sum(i['expected_sum'] for i in v)/z['n'],8))
        if 'picked_site' in v[0]:z['picked_site']=sum(i['picked_site'] for i in v)
        out[arm]=z
    delta=[z['cumulative_site']['hits']-z['reset_site']['hits'] for z in samples]
    out['cum_minus_reset_wtl']=[sum(i>0 for i in delta),sum(i==0 for i in delta),sum(i<0 for i in delta)]
    return out

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('report');ap.add_argument('--workers',type=int,default=2,choices=range(1,5))
    a=ap.parse_args()
    for name,ident in FILES.items():
        need(hashlib.sha256(Path(__file__).with_name(name).read_bytes()).hexdigest()==ident,name)
    original=json.loads(Path(__file__).with_name('forge29.json').read_text())
    x,y,_=f.load414(a.report);need(f.verify_clock(a.report)==10989,'clock')
    hist=simulate(x,y,None,'history',0)
    frozen=hist.pop('reviewed_actions')
    need([d['index'] for d in frozen]==[e['index']['action_digest'] for e in original['chain']],'index parity')
    changed=y.copy()
    for e in range(4):
        t=615*e+465
        changed[t:t+150]=np.roll(y[t:t+150],1,1)
    need(frozen==simulate(x,changed,None,'history',0)['reviewed_actions'],'review leakage')
    with ProcessPoolExecutor(max_workers=a.workers) as pool:
        runs=list(pool.map(trial,[(k,j) for k in CASES for j in range(REPS)]))
    sim={k:total([z for c,z in runs if c==k]) for k in CASES}
    for k in ('null','stable'):
        prev=original['synthetic'][k]['index'];current=sim[k]
        need(prev['hits']==current['index']['hits'] and prev['known_mean']==current['index']['expected_rate']
             and prev['act']==current['selected']['total'],'old synthetic')
    print(json.dumps(dict(scope='RETAINED_DEVELOPMENT_ONLY',bank=336,calendar_subset=2460,history=hist,
                          controls=sim,parity='all 4 retained action blocks, 24 stable and 24 null tapes'),
                     indent=2,sort_keys=True))
if __name__=='__main__':main()
