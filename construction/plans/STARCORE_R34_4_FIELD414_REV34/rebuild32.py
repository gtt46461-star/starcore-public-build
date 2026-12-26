"""Rebuild all seven proposal streams, including past features, on each independent simulated draw history.
Replay event calendars are fixed ex post. No exports of raw events or per-period actions.
"""
import selector31 as old
from selector31 import g,roll,f,base,need,np
from concurrent.futures import ProcessPoolExecutor
from lab import ordinal
import argparse,json,zipfile,hashlib
from pathlib import Path

SEEDS=tuple(range(3104,3112))
COUNT={'null':64,'fixed10':12,'fixed30':12,'drift30':12}
def calendar(path):
    x,y,k,meta=roll.load(path)
    with zipfile.ZipFile(path) as z:doc=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    a=sorted(next(v['rows'] for v in doc['recentEvidence'] if v['table']=='draws'),key=lambda v:v['issue'])
    s=np.array([int(v['first_seen_at']) for v in a]);c=np.array([int(r['open_time'])-5000 for r in a])
    seq=np.array([ordinal(r['issue']) for r in a])
    ids=np.array([i for i in range(24,len(a)) if seq[i]==seq[i-24]+24 and s[i-24:i].max()<c[i]])[:2460]
    need(np.array_equal(seq[ids],k) and meta['min_slack_ms']>0,'calendar')
    return (x,y,k),ids

def proposals(x,y,clock):
    # selector31.collect without the 414-specific hit check. All reviewed labels remain private.
    ix=np.flatnonzero(np.arange(len(x))%615>=465)
    a,c=g.atoms(x)
    st=[(np.zeros((3,160,10)),np.zeros(3),np.zeros(3)) for _ in range(2)];trace=[]
    for u in range(4):
        j=615*u;tr=slice(j,j+240);dv=slice(j+240,j+370);rv=slice(j+465,j+615)
        model=g.fit(a[tr],c[tr],y[tr])
        win=g.choose(g.produce(a[dv],c[dv],model),y[dv])
        offers=g.produce(a[rv],c[rv],model)
        st,bank=base.train(x[j:j+465],y[j:j+465],st)
        q=np.empty((2,150,10,10))
        for k in (0,1):
            mask=base.cond(x[rv])==k
            for i in range(2):q[i,mask]=base.marginal(base.tokens(x[rv][mask]),bank[k][4+i])
        left=[]
        for p in q:
            (d,m,_,_),_=base.actions(p);left.append((d<<10)|m)
        trace.append(np.column_stack(left+[offers[k][:,win[k]] for k in ('graft','joint')]))
    _,_,fact=f.run(x,y)
    d,m,_,_=roll.replay(x,y,clock)
    return np.column_stack([np.vstack(trace),fact['recursive'],(d[ix,5:]<<10)|m[ix,5:]]),c[ix],y[ix]

def stream(ids,case,j):
    r=np.random.default_rng([3208,j])
    z=r.random((5000,10)).argsort(1);coin=r.random(len(ids));rank=r.integers(3,size=len(ids))
    prob={'null':0.,'fixed10':.10,'fixed30':.30,'drift30':.30}[case]
    # Test distribution only. The hidden conditional action is never passed to proposals or learners.
    for i,t in enumerate(ids):
        if coin[i]>=prob:continue
        f1=np.argmax(z[t-19]==z[t-20,0])<5
        f2=np.argmax(z[t-21]==z[t-22,1])<5
        flip=(i//615)%2==1 and case=='drift30'
        if (f1==f2)!=flip:d=0;k=z[t-1,(rank[i]+9)%10]
        else:d=int(np.argmax(z[t-2]==z[t-1,1]));k=z[t-3,rank[i]]
        p=int(np.argmax(z[t]==k));z[t,d],z[t,p]=z[t,p],z[t,d]
    x=z[ids[:,None]-np.arange(1,25)]
    y=z[ids]
    need(np.all(np.sort(y,1)==np.arange(10)),'support')
    return x,y

def results(v,c,y):
    sims=[old.run(v,c,y,j) for j in SEEDS]
    series=np.array([s[4] for s in sims])[:,:,3];wins=series.sum(1)
    q=np.mean([s[5] for s in sims],axis=0)
    h=g.hit(v,y);avg=int(h[np.arange(len(h)),q.argmax(1)].sum())
    selected=series[0,0]
    for i in range(1,4):
        winner=series[:,:i].sum(1).argmax()
        selected+=series[winner,i]
    need(len(y)==600,'review')
    return dict(wins=wins.tolist(),best=int(wins.max()),single=int(wins[0]),sum8=int(wins.sum()),avg=avg,
          prior_choice=int(selected),available=int(h.max(1).sum()),common=sims[0][0]['visibility']['neither'],
          best_input=int(h.sum(0).max()),raw=sims[0][0]['deep']['raw'],raw_hits=sims[0][0]['deep']['raw_hits'])
def run(job):
    case,j,ids,clock=job
    return case,results(*proposals(*stream(ids,case,j),clock))
def aggregate(tab):
    arrays={k:np.array([row[k] for row in tab]) for k in tab[0] if k!='wins'}
    stats={k:int(v.sum()) for k,v in arrays.items()}
    stats.update(panels=len(tab),best_ge202=int((arrays['best']>=202).sum()),best_ge204=int((arrays['best']>=204).sum()),
             fixed_ge202=int((arrays['single']>=202).sum()),
             gap_ge129=int((8*arrays['best']-arrays['sum8']>=129).sum()),
             best_range=[int(arrays['best'].min()),int(arrays['best'].max())])
    return stats
def main(path,workers):
    (x,y,clock),ids=calendar(path)
    original=old.collect(path); rebuilt=proposals(x,y,clock)
    need(all(np.array_equal(v,w) for v,w in zip(original,rebuilt)),'old offers')
    ref=results(*rebuilt)
    need(ref['wins']==[202,184,188,184,181,190,175,183] and ref['avg']==188,'scores')
    # Change a target at the midpoint of a review and all future inputs consistently.
    z=y.copy();xx=x.copy();cut=2*615+465+49
    z[cut:]=(z[cut:]+1)%10
    for t in range(cut+1,len(ids)):
        mask=ids[t]-np.arange(1,25)>=ids[cut]
        xx[t,mask]=(xx[t,mask]+1)%10
    alt=proposals(xx,z,clock)
    need(np.array_equal(alt[0][:350],rebuilt[0][:350]) and not np.array_equal(alt[0][350:],rebuilt[0][350:]),'causal')
    cases={name:[] for name in COUNT}
    with ProcessPoolExecutor(max_workers=workers) as pool:
        for case,out in pool.map(run,[(nm,j,ids,clock) for nm,n in COUNT.items() for j in range(n)]):cases[case].append(out)
    print(json.dumps(dict(scope='DEV_REBUILD_7',original=ref,identical=True,suffix=True,promotions=0,
          controls={n:aggregate(v) for n,v in cases.items()},panel_totals={n:[r['wins'] for r in v] for n,v in cases.items()}),
          sort_keys=True,indent=2,allow_nan=False))
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('path');p.add_argument('--workers',type=int,default=1)
    a=p.parse_args();main(a.path,a.workers)
