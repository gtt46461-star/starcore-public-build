"""Developer-only multiple comparisons audit over every tested window, arm and physical slot."""
import windows34 as w
from windows34 import np,need
from scipy.stats import binom
from pathlib import Path
import sys,json

def holm(p):
    p=np.asarray(p)
    a=np.argsort(p,kind='stable')
    r=np.empty(len(p))
    r[a]=np.minimum(1,np.maximum.accumulate(p[a]*(len(p)-np.arange(len(p)))))
    return r

def pct(a,b):
    return round(100*int(a)/int(b),5) if b else None
def top(h,n,ix):
    ranks=h[ix]/n[ix]
    return int(ix[ranks.argmax()])
def validity(p):
    x=holm(p)
    return dict(hypotheses=len(p),min_p=round(float(min(p)),10),min_holm=round(float(min(x)),10),
       raw05=int((p<=.05).sum()),holm05=int((x<=.05).sum()))

def summarize(items,view,c,seen,nref,span):
    keys=list(items)
    h=np.array([int(h.sum()) for ix,h in items.values()])
    n=np.array([len(ix) for ix,h in items.values()])
    p=binom.sf(h-1,n,.30)
    def record(j):
        ix,vals=items[keys[j]]
        pieces=np.array_split(vals,4)
        counts=[int(piece.sum()) for piece in pieces]
        sizes=[len(piece) for piece in pieces]
        return dict(key=keys[j],n=int(n[j]),hits=int(h[j]),pct=pct(h[j],n[j]),parts=counts,sizes=sizes,
            worst=min(pct(u,v) for u,v in zip(counts,sizes)),
            raw_coverage=pct(n[j],nref),span_coverage=pct(n[j],span),p30=round(float(p[j]),10))
    full=np.arange(len(h))
    peak=top(h,n,full)
    results=dict(peak=record(peak),strongest=record(p.argmin()),tests=validity(p),
        at34=int((100*h>=34*n).sum()),at37=int((100*h>=37*n).sum()),at40=int((100*h>=40*n).sum()))
    for tag,f in [('short',lambda v:v<=30),('mid',lambda v:50<=v<=300),('long',lambda v:v>=500)]:
        ids=np.array([j for j,k in enumerate(keys) if f(int(k.split('/')[0]))])
        if len(ids):results[tag]=record(top(h,n,ids))
    stable=0
    for ix,values in items.values():
        stable+=int(all(100*z.sum()>=34*len(z) for z in np.array_split(values,4)))
    results['all_four_at34']=stable
    if view!='natural':
        idx=next(iter(items.values()))[0]
        mat=np.column_stack([h for q,h in items.values()])
        need(all(np.array_equal(idx,q) for q,h in items.values()),'shared calendar')
        rounds=np.array_split(np.arange(len(idx)),4)
        trace=[]
        for stage in range(1,4):
            block=rounds[stage]
            prior=np.arange(block[0])
            use=prior[seen[idx[prior]]<c[idx[block[0]]]]
            need(len(use)>0 and np.all(seen[idx[use]]<c[idx[block[0]]]),'visibility')
            j=int(mat[use].sum(0).argmax())
            trace.append(dict(key=keys[j],train_n=len(use),purged=len(prior)-len(use),
              train_hit=int(mat[use,j].sum()),next_n=len(block),next_hit=int(mat[block,j].sum()),
              retrospective_only=int(mat[block].sum(0).max())))
        s=sum(d['next_hit'] for d in trace);cnt=sum(d['next_n'] for d in trace)
        results['rolling']=dict(trace=trace,n=cnt,hits=s,pct=pct(s,cnt))
    return results,p

def main(path):
    need(np.allclose(holm([.03,.01,.04,.9]),[.09,.04,.09,.9]),'adjust')
    t,c,seen,y=w.load(path);rev=y.argsort(1)
    doc=json.loads(Path(__file__).with_name('windows34.json').read_text())
    coverage={i:w.index(t,c,seen,i) for i in w.W}
    views={'natural':None,'same300':300,'same1000':1000}
    tables={v:{'selected':{},'slots':{}} for v in views}
    for k,(ids,meta) in coverage.items():
        need(doc['coverage'][str(k)]==meta,'counts')
        if len(ids)==0:continue
        blocks=[w.predict(y,rev,ids[i:i+64],k) for i in range(0,len(ids),64)]
        masks,chosen,_,_=[np.concatenate(s) for s in zip(*blocks)]
        hits=(masks>>y[ids,None,:])&1
        selected=np.take_along_axis(hits,chosen[:,:,None],axis=2)[:,:,0]
        for view,bound in views.items():
            if bound and k>bound:continue
            ref=coverage[bound][0] if bound else ids
            pos=np.searchsorted(ids,ref)
            need(np.array_equal(ids[pos],ref),'alignment')
            for ai in range(hits.shape[1]):
                rule=w.ARMS[ai]
                predicted=selected[pos,ai];fixed=hits[pos,ai]
                old=doc['cases'][view][str(k)]['scores'][rule]
                need(int(predicted.sum())==old['hits'] and fixed.sum(0).tolist()==old['slot_hits'] and
                     [int(s.sum()) for s in np.array_split(predicted,4)]==old['four_hits'],'reproduce')
                key=str(k)+'/'+rule
                tables[view]['selected'][key]=ref,predicted
                for s in range(10):tables[view]['slots'][key+'/'+str(s+1)]=ref,fixed[:,s]
    out=dict(authorized=False,scope='REPEATED_DEV_SELECTION',calendar_span=int(t[-1]-t[0]+1),verified=True)
    tests=[]
    for v in views:
        out[v]={}
        for mode,bank in tables[v].items():
            out[v][mode],p=summarize(bank,v,c,seen,len(y),out['calendar_span'])
            tests.append(p)
    out['natural']['pooled']=validity(np.concatenate(tests[:2]))
    out['overall']=validity(np.concatenate(tests))
    out['transfer']={}
    for mode in ('selected','slots'):
        best=out['same1000'][mode]['peak']['key']
        ids,h=tables['natural'][mode][best];ref,score=tables['same1000'][mode][best]
        keep=~np.isin(ids,ref)
        need(int(score.sum()+h[keep].sum())==int(h.sum()),'split')
        out['transfer'][mode]=dict(key=best,total=int(h.sum()),n=len(h),rest_n=int(keep.sum()),
            rest_hits=int(h[keep].sum()),rest_pct=pct(h[keep].sum(),keep.sum()))
    need(out['natural']['pooled']['hypotheses']==759 and out['overall']['hypotheses']==2167,'search size')
    print(json.dumps(out,indent=2,sort_keys=True,allow_nan=False))
if __name__=='__main__':main(sys.argv[1])
