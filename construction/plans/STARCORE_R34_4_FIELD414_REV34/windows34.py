"""Window availability, per-position diagnostics and a separate single-action replay on report 414."""
from quality import ZIP,need
from lab import ordinal
from hashlib import file_digest
import numpy as np
import sys,json,zipfile
W=(3,5,10,20,24,30,50,64,100,120,200,300,500,1000,2000,3400,5000)
ARMS=('count','omission','slope','flow','shape')
S=np.arange(10)
def load(path):
    with open(path,'rb') as f:need(file_digest(f,'sha256').hexdigest()==ZIP,'snapshot')
    with zipfile.ZipFile(path) as z:o=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    rows=sorted(next(x['rows'] for x in o['recentEvidence'] if x['table']=='draws'),key=lambda r:r['issue'])
    t=np.array([ordinal(r['issue']) for r in rows])
    c=np.array([int(r['open_time'])-5000 for r in rows])
    seen=np.array([int(r['first_seen_at']) for r in rows])
    y=np.array([[int(r['n'+str(j)])-1 for j in range(1,11)] for r in rows])
    need(len(y)==5000 and (np.diff(t)>0).all() and (np.diff(c)>0).all() and np.all(seen>=c+5000)
         and np.all(np.sort(y,1)==S) and all(r['dirty']=='0' for r in rows),'source')
    return t,c,seen,y

def index(t,c,seen,w):
    # Current outcome is unavailable. Check each included source, not just the latest.
    mature=np.lib.stride_tricks.sliding_window_view(seen,w)[:-1].max(1)<c[w:]
    full=t[w:]-t[:-w]==w
    ids=np.flatnonzero(full&mature)+w
    return ids,dict(past_windows=int(np.count_nonzero(t[w-1:]-t[:len(t)-w+1]==w-1)),
        early=w,gapped=int((~full).sum()),late=int((full&~mature).sum()),eligible=len(ids),
        span=int(t[ids[-1]]-t[ids[0]]+1) if len(ids) else None)

def score(x,inv):
    # x: [issue,history,position], oldest first. inv maps a token back to its physical position.
    n,w,_=x.shape
    base=np.arange(n)[:,None,None]*100
    ind=(base+10*S+x).ravel()
    def board(ind,weights=None):
        return np.bincount(ind,weights=weights,minlength=n*100).astype(np.int64).reshape(n,10,10)
    def bytime(weights,xx):
        return np.broadcast_to(weights[:,:,None],xx.shape).ravel()
    v=board(ind)
    age=np.full(100*n,-1,dtype=np.int64)
    np.maximum.at(age,ind,bytime(np.arange(w)[None,:],x))
    absence=w-1-age.reshape(n,10,10)
    slope=board(ind,bytime((2*np.arange(w)+1-w)[None,:],x))
    flow=board((base+10*inv[:,:-1]+inv[:,1:]).ravel())
    migration=flow[np.arange(n)[:,None],inv[:,-1]].transpose(0,2,1)
    need(np.all(v.sum(1)==w) and np.all(v.sum(2)==w) and np.all(slope.sum(2)==0) and
         np.all(migration.sum(2)==w-1) and np.all(migration.sum(1)==w-1),'axis')
    out=[v,absence,slope,migration]
    if w>=4:
        sign=np.sign(np.diff(inv,axis=1))
        form=3*(sign[:,:-1]+1)+sign[:,1:]+1
        sim=(form[:,:-1]==form[:,-1:]).sum(2)
        weights=(1+sim)**2
        vote=board((base+10*S+x[:,3:]).ravel(),bytime(weights,x[:,3:]))
        need(np.all(vote.sum(1)==weights.sum(1)[:,None]) and
             np.all(vote.sum(2)==weights.sum(1)[:,None]),'shape')
        out.append(vote)
    return np.stack(out,1)
def predict(y,rev,ids,w):
    src=ids[:,None]+np.arange(-w,0)
    v=score(y[src],rev[src])
    # Prefer earlier positions in the last known board when token scores tie.
    k=np.argsort(rev[ids-1,None,None,:]-11*v,axis=-1)[:,:,:,:3]
    masks=(1<<k).sum(-1)
    total=np.take_along_axis(v,k,axis=3).sum(3)
    maxima=total==total.max(2,keepdims=True)
    return masks,total.argmax(2),maxima.sum(2),9-total[:,:,::-1].argmax(2)
def tests(y,rev,ids,w):
    ix=ids[[0,len(ids)//2,-1]]
    m,d,e,last=predict(y,rev,ix,w)
    label=np.array([4,6,1,8,0,3,7,5,9,2])
    z=label[y]
    a,b,f,u=predict(z,z.argsort(1),ix,w)
    need(np.array_equal(a,((((m[...,None]>>S)&1)<<label).sum(-1))) and
         np.array_equal(d,b) and np.array_equal(e,f) and np.array_equal(last,u),'rename')
    for i,j in enumerate(ix):
        z=y.copy();z[j:]=(z[j:]+2)%10
        alt=predict(z,z.argsort(1),ix[i:i+1],w)
        need(all(np.array_equal(u[i],v[0]) for u,v in zip((m,d,e,last),alt)),'future')
    # Independent scalar implementation on one window.
    j=ix[1];x=y[j-w:j];q=rev[j-w:j];v=score(x[None],q[None])[0]
    sv=np.zeros_like(v)
    for r in range(10):
        for k in range(10):
            dates=[i for i in range(w) if x[i,r]==k]
            sv[0,r,k]=len(dates)
            sv[1,r,k]=w-1-dates[-1] if dates else w
            sv[2,r,k]=sum(2*i+1-w for i in dates)
            sv[3,r,k]=sum(q[i,k0]==q[-1,k] and q[i+1,k0]==r for i in range(w-1) for k0 in S)
    if w>=4:
        def form(i):
            return np.sign(q[i-1]-q[i-2])+3*np.sign(q[i]-q[i-1])
        u=form(w-1)
        for i in range(2,w-1):
            sv[4,S,x[i+1]]+=(1+np.count_nonzero(form(i)==u))**2
    need(np.array_equal(sv,v),'scalar')
def report(m,d,e,last,label):
    hits=(m>>label[:,None,:])&1
    select=np.take_along_axis(hits,d[:,:,None],axis=2)[:,:,0]
    other=np.take_along_axis(hits,last[:,:,None],axis=2)[:,:,0]
    out={}
    for j in range(d.shape[1]):
        h=select[:,j];n=len(h)
        four=np.array_split(h,4)
        values=hits[:,j].sum(0)
        out[ARMS[j]]=dict(hits=int(h.sum()),pct=round(float(h.mean()*100),4),tie_other=int(other[:,j].sum()),
           slot_hits=values.tolist(),slot_mean_pct=round(float(values.sum()*10/n),4),
           chosen_counts=np.bincount(d[:,j],minlength=10).tolist(),ties=int((e[:,j]>1).sum()),
           four_hits=[int(t.sum()) for t in four])
    return out
def main(path):
    t,c,seen,y=load(path);rev=y.argsort(1)
    segments=np.split(t,np.flatnonzero(np.diff(t)!=1)+1)
    ids={};coverage={}
    for w in W:
        ids[w],cov=index(t,c,seen,w);coverage[w]=cov
        need(cov['past_windows']==sum(max(len(s)-w+1,0) for s in segments)
             and sum(cov[k] for k in ['early','gapped','late','eligible'])==len(y),'availability')
        direct=np.array([j for j in range(w,len(t)) if t[j]-t[j-w]==w and seen[j-w:j].max()<c[j]])
        need(np.array_equal(direct,ids[w]),'timing')
    need(len(ids[24])==2463 and len(ids[1000])==190 and len(ids[2000])==0,'cohort')
    # Equality at the cut must fail, including an earlier-than-last source.
    cp=seen.copy();j=ids[24][-1];cp[j-6]=c[j]
    need(j not in index(t,c,cp,24)[0],'strict')
    cases={'natural':{},'same300':{},'same1000':{}}
    ledger={t:{} for t in (300,1000)}
    for w,ii in ids.items():
        if not len(ii):
            cases['natural'][w]=None
            continue
        tests(y,rev,ii,w)
        blocks=[predict(y,rev,ii[i:i+64],w) for i in range(0,len(ii),64)]
        m,d,e,last=[np.concatenate(col) for col in zip(*blocks)]
        need(np.all(np.array([a.bit_count() for a in range(1024)])[m]==3),'K3')
        for name,b in [('natural',w),('same300',300),('same1000',1000)]:
            if w>b:continue
            target=ids[b]
            take=np.searchsorted(ii,target)
            need(np.array_equal(ii[take],target),'intersection')
            cases[name][w]=dict(n=len(target),four_n=[len(i) for i in np.array_split(target,4)],
                  scores=report(m[take],d[take],e[take],last[take],y[target]))
            if name!='natural':
                z=(d[take]<<10)|np.take_along_axis(m[take],d[take,:,None],axis=2)[:,:,0]
                for j in range(z.shape[1]):
                    ledger[b][str(w)+'/'+ARMS[j]]=z[:,j]
    distinct={}
    for lim,values in ledger.items():
        groups={}
        for key,z in values.items():groups.setdefault(z.tobytes(),[]).append(key)
        tabs=np.column_stack(list(values.values()))
        sizes=[len(set(row)) for row in tabs]
        distinct[lim]=dict(groups=len(groups),rules=len(values),clones=[t for t in groups.values() if len(t)>1],
           min_distinct=min(sizes),max_distinct=max(sizes),avg_distinct=round(float(np.mean(sizes)),4))
    print(json.dumps(dict(scope='HISTORICAL_DEV_ONLY',promotions=0,raw=len(t),span=int(t[-1]-t[0]+1),
        segments=len(segments),longest=max(map(len,segments)),windows=list(W),arms=ARMS,
        coverage=coverage,cases=cases,distinct=distinct,checks=dict(renamed=True,suffix=True,boundary=True,scalar=True)),
        ensure_ascii=False,allow_nan=False,sort_keys=True,separators=(',',':')))
if __name__=='__main__':main(sys.argv[1])
