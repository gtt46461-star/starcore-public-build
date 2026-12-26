"""Calendar-sensitive prequential DEV replay. One prediction per eligible point, no deployment or per-period export."""
import memory30 as prev
import numpy as np
import json,zipfile,argparse
from lab import ordinal
from quality import ZIP,need
from concurrent.futures import ProcessPoolExecutor
from collections import Counter

H=np.array([32,128,512])
WN=np.array([.05,.1,.2])
ARMS=('short','mid','long','flat','whole','credit','switch')
SCENARIOS=('null','same10','reset20')
N=2460
START=465
REPS=8
def load(path):
    # Exact cohort, no silently renumbered gaps.
    x,y,_=prev.load414(path)
    with zipfile.ZipFile(path) as z:doc=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    a=sorted(next(v['rows'] for v in doc['recentEvidence'] if v['table']=='draws'),key=lambda r:r['issue'])
    s=np.array([int(v['first_seen_at']) for v in a]);c=np.array([int(r['open_time'])-5000 for r in a])
    k=np.array([ordinal(r['issue']) for r in a])
    ix=np.array([i for i in range(24,len(k)) if k[i]==k[i-24]+24 and s[i-24:i].max()<c[i]])
    need(len(ix)==2463,'cohort')
    ids=ix[:N]
    lag=c[ids[1:]]-np.maximum.accumulate(s[ids[:-1]])
    need(lag.min()>0,'delayed review')
    return x,y,k[ids],dict(evaluation_span=int(k[ids[-1]]-k[ids[START]]+1),evaluation_holes=int((np.diff(k[ids[START:]])>1).sum()),visible=len(ix),used=N,holes=int((np.diff(k[ids])>1).sum()),
        largest_step=int(np.diff(k[ids]).max()),min_slack_ms=int(lag.min()),span=int(k[ids[-1]]-k[ids[0]]+1),
        max_run=int(max(map(len,np.split(ids,np.where(np.diff(k[ids])!=1)[0]+1)))))
def soft(z):
    v=np.exp(z-z.max());return v/v.sum()
def pick(a):
    p=np.rint(a*1e12).astype('int64')
    indices=np.argsort(-p,axis=2,kind='stable')[:,:,:3]
    sums=np.take_along_axis(p,indices,2).sum(2)
    d=sums.argmax(1);r=np.arange(len(d))
    return d,(1<<indices[r,d]).sum(1),sums[r,d]/1e12

def replay(x,y,clock,length=None):
    # Same prior and conditional expert columns as memory30. Three discounted source statistics.
    cols=prev.tokens(x);groups=prev.cond(x)
    assert len(x)==len(y)==len(clock)
    T=length or len(x)
    d=np.empty((T,len(ARMS)),dtype='int64');m=d.copy();q=np.empty_like(m,dtype=float);hit=d.copy()
    last=[None,None];counts=np.zeros((2,3));match=np.zeros((2,3,160,10))
    wt=np.full((2,2,3),1/3);grid=np.eye(10);ln0=np.log1p(-WN);diff=np.log1p(9*WN)-ln0
    for i in range(T):
        g=groups[i];tok=cols[i]
        step=1 if last[g] is None else int(clock[i]-last[g])
        need(step>=1,'clock')
        last[g]=clock[i];decay=np.exp2(-step/H)
        counts[g]*=decay;match[g]*=decay[:,None,None]
        n=counts[g];saved=match[g]
        ll=saved[:,:,:,None]*diff+n[:,None,None,None]*ln0
        z=ll.reshape(3,-1).max(1).clip(min=0)
        raw=np.exp(ll-z[:,None,None,None])
        total=4800*np.exp(-z)+raw.sum((1,2,3))
        bank=(raw@WN)/total[:,None,None]
        a=bank.transpose(0,2,1)@grid[tok]
        prob=.1+(10/9)*(a-a.mean(1,keepdims=True)-a.mean(2,keepdims=True)+a.mean((1,2),keepdims=True))
        mix=np.vstack([np.eye(3),np.full(3,1/3),wt[g],np.eye(3)[wt[g,1].argmax()]])
        p=(mix@prob.reshape(3,-1)).reshape(-1,10,10)
        need(np.isfinite(p).all() and p.min()>=0 and np.max(abs(p.sum(2)-1))<1e-9 and np.max(abs(p.sum(1)-1))<1e-9,'matrix')
        d[i],m[i],q[i]=pick(p)
        # Reveal i only here. The next eligible target is checked to come after all preceding labels.
        hit[i]=(m[i]>>y[i,d[i]])&1
        h=(tok[:,None]==y[i])
        ratio=1-bank.sum((1,2))+10*(bank*h).sum((1,2))
        score=np.vstack([np.log(ratio),.25*(hit[i,:3]-hit[i,3])])
        for j in (0,1):wt[g,j]=(63/64)*soft(np.log(wt[g,j])+score[j])+1/192
        counts[g]+=1;match[g]+=h
    return d,m,q,hit
def slice_metrics(data,idx):
    d,m,q,h=data
    out={}
    for j,name in enumerate(ARMS):
        yh=h[idx,j];p=q[idx,j];n=len(idx);raw=p>=.34
        r=Counter(n=n,hits=int(yh.sum()),mass=float(p.sum()),sse=float(((yh-p)**2).sum()),
                  raw=int(raw.sum()),raw_hits=int(yh[raw].sum()))
        if name in ('flat','whole','credit','switch'):
            for k in (30,15):
                # strictly past observations only. Same rule for all arms, never pick a quantile in the scored block.
                prevq=np.lib.stride_tricks.sliding_window_view(q[:,j],240)[idx-240]
                pos=int((1-k/100)*240)-1
                act=p>np.partition(prevq,pos,axis=1)[:,pos]
                r['select'+str(k)]=int(act.sum());r['hits'+str(k)]=int(yh[act].sum())
        out[name]=r
    for l,r in [(3,4),(3,5),(4,5),(5,6)]:
        change=(d[idx,l]!=d[idx,r])|(m[idx,l]!=m[idx,r]);base=h[idx,l];new=h[idx,r]
        need(not ((base!=new)&~change).any(),'invariant')
        wins=(new>base);loss=(new<base);joint=change&(q[idx,l]>=.34)&(q[idx,r]>=.34)
        out[ARMS[l]+'->'+ARMS[r]]=Counter(changes=int(change.sum()),gain=int(wins.sum()),loss=int(loss.sum()),
                     stuck=int(((base==0)&(new==0)).sum()),joint=int(joint.sum()),
                     joint_gain=int((joint&wins).sum()),joint_loss=int((joint&loss).sum()))
    return out
def metrics(data):
    ix=np.arange(START,N)
    return dict(all=slice_metrics(data,ix),matched=slice_metrics(data,ix[ix%615>=465]))
def run_sim(job):
    case,j=job;x,y,_=prev.synthetic(case,j)
    return case,metrics(replay(x,y,np.arange(N)))
def clean(o):
    if isinstance(o,dict):return {k:clean(v) for k,v in o.items()}
    if isinstance(o,list):return [clean(v) for v in o]
    if type(o)==float:return round(o,8)
    return o
def main(path,workers):
    x,y,k,meta=load(path)
    a=replay(x,y,k);b=replay(x,y,np.arange(N))
    ix=np.arange(START,N);matched=ix[ix%615>=465]
    # Counterfactual: change the complete event suffix and target at boundary, compare decisions through the boundary.
    end=550
    xx=x.copy();yy=y.copy()
    xx[end+1:]=(xx[end+1:]+3)%10;yy[end:]=(yy[end:]+3)%10
    c=replay(xx,yy,k,end+1)
    need(all(np.array_equal(u[:end+1],v) for u,v in zip(a[:3],c[:3])),'suffix')
    def compare(t):
        return {name:dict(change=int(((a[0][t,j]!=b[0][t,j])|(a[1][t,j]!=b[1][t,j])).sum()),
                   gain=int((a[3][t,j]>b[3][t,j]).sum()),loss=int((a[3][t,j]<b[3][t,j]).sum())) for j,name in enumerate(ARMS)}
    differences=compare(ix)
    results=dict(scope='414_DEV_PREQUENTIAL',metadata=meta,source=ZIP,cal=metrics(a),compressed=metrics(b),
                 compressed_to_cal=differences,matched_compressed_to_cal=compare(matched),
                 cal_hits_by_quarter=[[int(a[3][i,j].sum()) for j in range(len(ARMS))] for i in np.array_split(ix,4)],
                 quarter_sizes=[len(i) for i in np.array_split(ix,4)],arms=ARMS,review_suffix_test=True,
                 cases={},panels=REPS,promotions=0)
    jobs=[(ca,j) for ca in SCENARIOS for j in range(REPS)]
    with ProcessPoolExecutor(max_workers=workers) as pool:
        for ca,v in pool.map(run_sim,jobs):
            row=results['cases'].setdefault(ca,dict(all={},matched={},paired=[]))
            for key in ('all','matched'):prev.add(row[key],v[key])
            row['paired'].append(v['all']['credit']['hits']-v['all']['whole']['hits'])
    print(json.dumps(clean(results),sort_keys=True,indent=2,allow_nan=False))
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('report');p.add_argument('--workers',type=int,default=1)
    a=p.parse_args();main(a.report,a.workers)
