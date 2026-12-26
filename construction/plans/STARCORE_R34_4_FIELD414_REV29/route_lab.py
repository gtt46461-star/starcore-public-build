#!/usr/bin/env python3
"""DEV diagnosis. Permutation routes trained before scoring. Does not export actions."""
import os
for name in ('OPENBLAS_NUM_THREADS','MKL_NUM_THREADS','OMP_NUM_THREADS'):os.environ[name]='1'
from hashlib import file_digest
from pathlib import Path
from concurrent.futures import ProcessPoolExecutor
from scipy.optimize import linear_sum_assignment
from quality import ZIP,need
from lab import ordinal,features
from evolution_lab import LEAVES,digest
from mechanism_lab import run_duel
from collections import Counter
import numpy as np
import argparse,sys,zipfile,json
CASES=('null','weak34','global37','sparse40','drift37')
ARMS=('copy','unconditional','reset','carry','adaptive')
LAGS=(1,2,4,8)
REPS=24
REPLAY=4
B=820
def load414(path):
    with open(path,'rb') as f:need(file_digest(f,'sha256').hexdigest()==ZIP,'source')
    with zipfile.ZipFile(path) as z:doc=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    rows=sorted(next(x['rows'] for x in doc['recentEvidence'] if x['table']=='draws'),key=lambda r:r['issue'])
    k=np.array([ordinal(r['issue']) for r in rows])
    s=np.array([int(r['first_seen_at']) for r in rows]);c=np.array([int(r['open_time'])-5000 for r in rows])
    pos=np.array([[int(r['n'+str(i)])-1 for i in range(1,11)] for r in rows])
    need(len(rows)==5000 and (np.diff(k)>0).all() and (np.diff(c)>0).all() and (s>=c+5000).all()
      and (np.sort(pos,1)==np.arange(10)).all() and all(r['dirty']=='0' for r in rows),'input')
    sel=np.array([i for i in range(24,len(k)) if k[i]-k[i-24]==24 and max(s[i-24:i])<c[i]])
    need(len(sel)==2463,'cohort')
    for b in (0,B,2*B):
        for a,t in ((0,340),(340,500),(500,620),(620,820)):
            need(s[sel[b+a:b+t]].max()<c[sel[b+t]],'availability')
    sel=sel[:3*B]
    return pos[sel[:,None]-np.arange(1,25)],pos[sel],None

def make(case,j):
    # Different source streams; routes are not passed to search or fitting.
    seed=np.random.SeedSequence([2801,CASES.index(case),j])
    rng=np.random.default_rng(seed)
    def derange():
        while True:
            q=rng.permutation(10)
            if (q!=np.arange(10)).all():return q
    maps=[derange() for _ in range(3)]
    x=np.array([rng.permutation(10) for _ in range(3*B+24)])
    w=[];truth=[]
    for i in range(3*B):
        t=i+24;era=i//B
        p={'null':0.,'weak34':.04/.7,'global37':.1,'sparse40':(.10/.7 if x[t-3,0]<3 else 0.),'drift37':.1}[case]
        idx=era if case=='drift37' else 0
        target=x[t-2,maps[idx]]
        truth.append(target.copy());w.append(p)
        if rng.random()<p:x[t]=target
    return x[np.arange(24,len(x))[:,None]-np.arange(1,25)],x[24:],(np.array(w),np.array(truth))
def old27(past,y,j):
    row=[]
    for a in past:
        c,g,h,x=features(np.eye(10)[a[::-1]])
        row.append([*x.transpose(2,0,1),x[:,:,1]-x[:,:,0],(g@c.T@h-.1)*3])
    x=dict(zip(LEAVES,np.array(row).transpose(1,0,2,3)))
    d=run_duel(x,np.eye(10)[y],27414+100*j)
    return d['hits']

def masks(past):
    a=past[:,2,0]<3;b=past[:,4,1]>=7
    return np.stack([np.ones(len(a),bool),a,~a,b,~b])
def route(counts):
    # Hungarian assignment on a ten by ten empirical association matrix.
    r,c=linear_sum_assignment(-counts)
    need((r==np.arange(10)).all() and len(set(c))==10,'route')
    return c
def score(matches,w,mask):
    # Delta over uniform in the mean multiclass Brier, averaged per target.
    return float(np.mean(np.where(mask,2*w*(matches-.1)-.9*w*w,0.)))
def pick(arm,dev,y,last):
    need(len(y)==len(dev)==620,'review isolation')
    mask=masks(dev)
    rules=range(1) if arm=='unconditional' else range(5)
    parent=[];pool=[];account=Counter()
    for lag in LAGS:
        aff=(y[:340,:,None]==dev[:340,lag-1,None,:])
        for q in rules:
            m=mask[q];a=aff[m[:340]].sum(0);tail=aff[170:][m[170:340]].sum(0)
            key=(lag,q);here=route(a)
            alt=tail;op='local'
            if last and arm in ('carry','adaptive'):
                z=last[key]
                if arm=='carry' or z['evidence']>0:
                    # Fuse past and current sufficient statistics, not winner scores.
                    alt=a+.50*z['memory'];op='inherit'
            account[op]+=1
            memory=np.asarray(alt if op=='inherit' else a,float)
            candidates=[]
            for source,mapping in [('fit',here),(op,route(alt))]:
                target=dev[:,lag-1,:][:,mapping]
                matches=(target==y).mean(1)
                train=m[340:500]
                raw=matches[340:500][train]
                weight=0. if len(raw)<16 else float(np.clip((raw.sum()-.1*len(raw))/(.9*(len(raw)+16)),0,.5))
                gain=score(matches[500:],weight,m[500:])
                candidates.append((gain,(lag,q,source,tuple(map(int,mapping)),weight)))
            # The evidence is for the intervention vs a fresh full fit in the same cell.
            both=candidates
            if both[0][1][3]==both[1][1][3]:account['same_map']+=1
            evidence=both[1][0]-both[0][0]
            parent.append((key,dict(memory=memory,evidence=evidence)))
            pool.extend(candidates)
    # Same-panel comparison across repeated route hypotheses is exploratory.
    best=max(pool,key=lambda x:x[0])
    if best[0]<=0:best=(0.,(1,0,'uniform',tuple(range(10)),0.))
    return best,dict(parent),dict(account)
def state_id(state):
    return digest([[list(k),v['memory'].tolist(),v['evidence']] for k,v in sorted(state.items())])
def decide(spec,past,tie):
    lag,q,source,order,w=spec
    active=masks(past)[q] & (w>0)
    site,rand=tie
    atom=past[np.arange(len(site)),lag-1,np.asarray(order)[site]]
    chosen=rand[:,:3].copy()
    # Uniform tie order. Preserve a top-3 set if the route token already lies in it.
    change=active & ~(chosen==atom[:,None]).any(1)
    chosen[change,2]=atom[change]
    pred=np.where(active,.3+.7*w,.3)
    return site,chosen,pred,active
def evaluate(spec,past,labels,tie,oracle):
    site,a,p,active=decide(spec,past,tie)
    y=labels[np.arange(len(site)),site]
    hit=(a==y[:,None]).any(1)
    select=p>=.34
    lag,_,_,order,_=spec
    matches=(past[:,lag-1,:][:,order]==labels).mean(1)
    tie_mean=np.where(active,2/9+(7/9)*matches,.30)
    res=dict(hits=int(hit.sum()),eligible=len(hit),forecast_sum=round(float(p.sum()),8),
        tie_average_sum=round(float(tie_mean.sum()),8),tie_selected_sum=round(float(tie_mean[select].sum()),8),
        gain_vs_same_actions_constant=round(float(np.sum((.30-hit)**2-(p-hit)**2)),10),
        selected=int(select.sum()),selected_hits=int(hit[select].sum()),
        brier_sum=round(float(((p-hit)**2).sum()),8),blocks50=hit.reshape(-1,50).sum(1).tolist())
    if oracle is not None:
        prob,target=oracle
        actual=target[np.arange(len(site)),site]
        ex=.3*(1-prob)+prob*(a==actual[:,None]).any(1)
        best=.3+.7*prob
        res.update(expected_sum=round(float(sum(ex)),8),oracle_sum=round(float(sum(best)),8),
            expected_selected_sum=round(float(ex[select].sum()),8))
    if spec[2]=='copy':
        for k in ('forecast_sum','selected','selected_hits','tie_selected_sum','brier_sum','gain_vs_same_actions_constant','expected_selected_sum'):
            if k in res:res[k]=None
    return res,hit
def duel(past,y,truth,j):
    states={k:{} for k in ARMS};epochs=[]
    for i in range(3):
        a=i*B;b=a+620;c=a+B
        rng=np.random.default_rng(np.random.SeedSequence([2802,j,i]))
        tie=rng.integers(0,10,c-b),np.argsort(rng.random((c-b,10)),axis=1)
        rows={};scores={}
        for name in ARMS:
            prev=states[name]
            if name=='copy':
                chosen=(0.,(1,0,'copy',tuple(range(10)),1.));state={};f={}
            else:chosen,state,f=pick(name,past[a:b],y[a:b],prev)
            delta,spec=chosen
            review=None if truth is None else (truth[0][b:c],truth[1][b:c])
            results,h=evaluate(spec,past[b:c],y[b:c],tie,review)
            rows[name]=dict(program=digest(spec),brier_gain_on_judge=round(delta,12),op=spec[2],prior=state_id(prev),out=state_id(state),
                 comparison=f,review=results)
            states[name]=state;scores[name]=h
        if i==0:need(np.array_equal(scores['adaptive'],scores['reset']) and np.array_equal(scores['reset'],scores['carry']),'common start')
        diff=scores['adaptive'].astype(int)-scores['reset']
        rows['paired']=[int((diff>0).sum()),int((diff<0).sum())]
        epochs.append(rows)
    return epochs
def summarize(runs):
    summary={}
    for arm in ARMS:
        rows=[r[arm]['review'] for rr in runs for r in rr]
        n=sum(x['eligible'] for x in rows);m=sum(x['selected'] or 0 for x in rows)
        rate=lambda k:round(sum(x[k] for x in rows)/n,8)
        out=dict(n=n,hits=sum(x['hits'] for x in rows),rate=rate('hits'),
            selected=m,selected_hits=sum(x['selected_hits'] or 0 for x in rows),brier=rate('brier_sum') if arm!='copy' else None,
            tie_average=rate('tie_average_sum'),tie_selected=round(sum(x['tie_selected_sum'] for x in rows)/m,8) if m else None,
            gain_vs_constant=rate('gain_vs_same_actions_constant') if arm!='copy' else None,
            mean_forecast=rate('forecast_sum') if arm!='copy' else None)
        if arm=='copy':out.update(selected=None,selected_hits=None,brier=None)
        if 'oracle_sum' in rows[0]:
            out.update(expected=rate('expected_sum'),oracle=rate('oracle_sum'),
                expected_selected=round(sum(x['expected_selected_sum'] for x in rows)/m,8) if m and arm!='copy' else None)
        summary[arm]=out
    return summary
def worker(job):
    kind,j=job
    past,y,oracle=make(kind,j)
    return kind,j,duel(past,y,oracle,j),old27(past,y,j) if j<REPLAY else None
def main(fn,workers):
    past,y,oracle=load414(fn)
    base=duel(past,y,oracle,0)
    runs=[duel(past,y,oracle,i) for i in range(8)]
    out=dict(scope='DEV_ONLY_NO_AUTHORITY',retained=base,retained_primary=summarize([base]),
         retie_same_targets={arm:[sum(e[arm]['review']['hits'] for e in r) for r in runs] for arm in ARMS},simulated={})
    # The alternative tie seeds do not affect any selected route or checkpoint.
    for run in runs:
        for old,new in zip(base,run):
            for k in ARMS:need(old[k]['program']==new[k]['program'] and old[k]['out']==new[k]['out'] and old[k]['review']['tie_average_sum']==new[k]['review']['tie_average_sum'],'tie changed fit')
    # Negative controls. A label perturbation strictly after the decision cutoff must not change the fit.
    swapped=y.copy();swapped[620:820]=np.roll(swapped[620:820],1,axis=1)
    alt=duel(past,swapped,oracle,0)
    for arm in ARMS:need(all(base[0][arm][k]==alt[0][arm][k] for k in ('program','op','prior','out','brier_gain_on_judge')),'label access')
    with ProcessPoolExecutor(max_workers=workers) as ex:
        items=list(ex.map(worker,[(k,j) for k in CASES for j in range(REPS)]))
    for k in CASES:
        data=[v for v in items if v[0]==k]
        z=[r for _,_,r,_ in data];sim=summarize(z)
        sub=[r for _,_,r,b in data if b is not None]
        match=[b for _,_,r,b in data if b is not None]
        f=np.array([[sum(e[arm]['review']['hits'] for e in rr) for arm in ('reset','adaptive')] for rr in z])
        out['simulated'][k]=dict(panels=len(z),arms=sim,matched_panels=REPLAY,rev27_hits=np.sum(match,axis=0).tolist(),
            new_matched_hits={name:v['hits'] for name,v in summarize(sub).items()},
            per_panel_hits_reset_adaptive=f.tolist(),adaptive_vs_reset_w_t_l=[int(sum(f[:,1]>f[:,0])),int(sum(f[:,1]==f[:,0])),int(sum(f[:,1]<f[:,0]))])
    return out
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('zip')
    p.add_argument('--workers',type=int,default=2,choices=range(1,9))
    args=p.parse_args();print(json.dumps(main(args.zip,args.workers),indent=2,sort_keys=True))
