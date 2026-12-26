#!/usr/bin/env python3
"""Read only the saved winner weights, no training or policy search here."""
from pathlib import Path
import sys,json,zipfile
from mechanism_lab import (checked_data,controls,clean,execute,metrics,infer,actions,N,np,digest,
                           restore,LEAVES,RULES,need)
from lab import ordinal
def check_state(r,arm,i,prior):
    state=r['next_state']
    need(state['arm']==arm and state['epoch']==i+1 and state['parent']==r['pool'],'arm/epoch/parent')
    need(r['pool']==prior[0] and r['rules']==prior[1],'wrong prior')
    pool,rules=restore(state,r['checkpoint'])
    need(digest(pool)==r['next_pool'] and rules==r['next_rules'],'wrong consumer')
    return r['next_pool'],rules
def run(fn):
    saved=json.loads(Path(__file__).with_name('mechanism.json').read_text())
    x,y,s,c=checked_data(fn)
    with zipfile.ZipFile(fn) as z:doc=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    rows=sorted(next(t['rows'] for t in doc['recentEvidence'] if t['table']=='draws'),key=lambda t:t['issue'])
    k=[ordinal(t['issue']) for t in rows];seen=[int(t['first_seen_at']) for t in rows]
    idx=[i for i in range(24,len(k)) if k[i]-k[i-24]==24 and max(seen[i-24:i])<int(rows[i]['open_time'])-5000]
    need(len(idx)==len(y),'targets')
    gapchecks=[]
    for i in range(3):
        lo=i*N+620;hi=lo+200;sel=idx[lo:hi]
        v=x['count'][lo:hi]/3+.1
        numerator=np.rint(v*34).astype(int)
        need(np.allclose(v*34,numerator) and (numerator.sum(2)==34).all(),'count inverse')
        mass=np.sort(numerator,axis=2)[:,:,-3:].sum(2)
        ca,sa,aa=actions(v);cb,sb,ab=actions(numerator)
        exact=y[lo:hi][np.arange(200)[:,None],sb[:,None],ab].sum()
        approx=y[lo:hi][np.arange(200)[:,None],sa[:,None],aa].sum()
        gapchecks.append(dict(review_n=200,retained_span=sel[-1]-sel[0]+1,
            ordinal_span=k[sel[-1]]-k[sel[0]]+1,skips=int(sum(np.diff(sel)>1)),
            tied_max_positions=int(((mass==mass.max(1,keepdims=True)).sum(1)>1).sum()),
            differing_actions=int((ca!=cb).sum()),count_exact_hits=int(exact),float_hits=int(approx)))
    checked=0
    for j,kind in enumerate(('retained','null','switch')):
        if j:x,y=controls(kind,27099+j)
        for arm in ('fixed','adaptive'):
            state=digest(list(LEAVES)),RULES
            for i,g in enumerate(saved['series'][kind]['rounds']):
                r=g[arm];state=check_state(r,arm,i,state)
                a=r['champion'];low=i*N+620;high=low+200
                v=execute(a['expression'],{k:clean(f[low:high]) for k,f in x.items()})
                rank,_,h=metrics(infer(v,a['model'],a['weights']),y[low:high])
                observed=dict(hits=-rank[1],brier=rank[0],blocks50=h.reshape(4,50).sum(1).tolist())
                need(observed==r['review'],'score mismatch')
                checked+=1
    r=saved['series']['retained']['rounds'][0]['fixed']
    for bad in ('arm','epoch','parent','digest'):
        z=json.loads(json.dumps(r))
        if bad=='digest':z['checkpoint']='0'*64
        else:
            z['next_state'][bad]='bad'
            z['checkpoint']=digest(z['next_state'])
        try:check_state(z,'fixed',0,(digest(list(LEAVES)),RULES))
        except ValueError:continue
        raise ValueError('failed to reject '+bad)
    return dict(scope='SERIALIZED_DEV_ONLY_NO_REFIT',checked=checked,invalid_rejected=4,review=gapchecks,
                min_boundary_margin_ms=int(min(c[base+b]-s[base+a:base+b].max()
                    for base in (0,820,1640) for a,b in ((0,340),(340,500),(500,620),(620,820)))))
if __name__=='__main__':print(json.dumps(run(sys.argv[1]),indent=2))
