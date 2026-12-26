"""Audit rank concentration and one-step algebra without writing target-level records."""
import sys,json
from windows34 import load,index,score,need,np
from pathlib import Path
def main(path):
    t,c,seen,y=load(path);r=y.argsort(1)
    tab=json.loads(Path(__file__).with_name('windows34.json').read_text())
    results={}
    for w in tab['windows']:
        ids=index(t,c,seen,w)[0]
        if not len(ids):continue
        base=tab["cases"]["natural"][str(w)]["scores"]["slope"]
        rows=ids[:,None]+np.arange(-w,0)
        a=score(y[rows],r[rows]);freq=a[:,0];s=a[:,2]
        z=np.sort(s,axis=2)[:,:,-3:].sum(2)
        b=np.argmax(z,axis=1);ordered=np.sort(z,axis=1)
        counts=np.bincount(b,minlength=10)
        need(counts.tolist()==base['chosen_counts'],'position')
        pairs=np.flatnonzero(np.diff(t[ids])==1)
        eye=np.eye(10,dtype=np.int64)
        expected=s[pairs]-2*freq[pairs]+(w+1)*eye[y[ids[pairs]-w]]+(w-1)*eye[y[ids[pairs]]]
        need(np.array_equal(expected,s[pairs+1]),'shift')
        gaps=ordered[:,-1]-ordered[:,-2]
        need((gaps==0).sum()==base['ties'],'ties')
        # Top-3 site score for centred linear trend. Scores are not probabilities.
        results[str(w)]=dict(n=len(b),occupied=int(np.sum(counts>0)),
                selected=counts.tolist(),concentration=round(float(np.sum((counts/len(b))**2)),6),
                max_ties=int((gaps==0).sum()),adjacent=len(pairs),same_site=int((b[pairs]==b[pairs+1]).sum()),
                median_gap=float(np.median(gaps)),mean_top3=z.mean(0).round(2).tolist(),
                min_deficit=(ordered[:,-1,None]-z).min(0).tolist())
    print(json.dumps(dict(scope='SLOPE_AUDIT_414',authorized=False,details=results),sort_keys=True,indent=2))
if __name__=='__main__':main(sys.argv[1])
