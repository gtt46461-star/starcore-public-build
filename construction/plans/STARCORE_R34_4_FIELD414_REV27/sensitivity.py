#!/usr/bin/env python3
"""Sensitivity experiment. Same retained opportunities across search seeds, never pooled as extra evidence."""
from mechanism_lab import clean,train,metrics,execute,actions,run_duel,checked_data,controls,N,need,np
from concurrent.futures import ProcessPoolExecutor
from collections import Counter
import argparse,json
from pathlib import Path
SEEDS=tuple(27414+100*j for j in range(8))
def as_tree(x):return x if isinstance(x,str) else (x[0],as_tree(x[1]),as_tree(x[2]))
def controls_on_winners(x,y,result):
    # The controls do not re-select a model. Keep one review per occurrence.
    all_rows=[]
    for i,g in enumerate(result['rounds']):
        start=i*N
        label=y[start:start+N];full={k:clean(v[start:start+N]) for k,v in x.items()}
        freq=x['count'][start:start+N]/3+.1
        base=metrics(freq[620:],label[620:])[2]
        row={'count24_hits':int(sum(base))}
        for name in ('fixed','adaptive'):
            model=g[name]['champion']
            pred,w=train(execute(as_tree(model['expression']),full),label[:340],model['model'])
            need(model['weights']==list(map(float,w)),'weight replay')
            h=metrics(pred[620:],label[620:])[2];need(h.sum()==g[name]['review']['hits'],'review replay')
            _,s,a=actions(pred)
            mass=np.round(pred[np.arange(N)[:,None],s[:,None],a].sum(1),12)
            res={'gained_vs_count':int(sum(h>base)),'lost_vs_count':int(sum(h<base))}
            for target in (15,30):
                cutoff=np.quantile(mass[340:500],1-target/100,method='higher')
                act=mass[620:]>=cutoff
                res['dev_mass_'+str(target)]={'n':int(act.sum()),'hits':int(h[act].sum()),'threshold':float(cutoff)}
            row[name]=res
        all_rows.append(row)
    return all_rows
def run_job(job):
    seed,j,pilot=job
    if seed==SEEDS[0]:return None
    a=run_duel(X,Y,seed)
    null=run_duel(*controls('null',27100+(2*j if pilot else 0)),seed)
    switch=run_duel(*controls('switch',27101+(2*j if pilot else 0)),seed)
    return {k:small(v) for k,v in [('retained',a),('null',null),('switch',switch)]}
def small(d):
    r=d['rounds']
    return {'seed':d['seed'],'hits':d['hits'],
            'after_first':[[g[a]['review']['hits'] for g in r[1:]] for a in ('fixed','adaptive')],
            'adaptive_winners':[g['adaptive']['champion']['model'] for g in r],
            'different':sum(g['paired']['different'] for g in r),
            'adaptive_mean_brier':round(np.mean([g['adaptive']['review']['brier'] for g in r]),10)}
def init(x,y):
    global X,Y
    X=x;Y=y
def run(fn,workers,pilot):
    seeds=tuple(range(27414,27422)) if pilot else SEEDS
    if not pilot:need(len({s+i for s in seeds for i in range(3)})==24,"overlap")
    x,y,s,c=checked_data(fn)
    old=json.loads(Path(__file__).with_name('mechanism.json').read_text())['series']
    need(old['retained']==json.loads(json.dumps(run_duel(x,y,seeds[0]))),'primary replay')
    first=controls_on_winners(x,y,old['retained'])
    out={'role':'DEV_ONLY_SAME_600_REAL_TARGETS_REPEATED','main_controls':first,
         'seeds':list(seeds),'summary':{}}
    with ProcessPoolExecutor(max_workers=workers,initializer=init,initargs=(x,y)) as pool:
        samples=[{k:small(v) for k,v in old.items()}]+list(pool.map(run_job,[(s,j,pilot) for j,s in enumerate(seeds) if j]))
    for k in old:
        a=[r[k] for r in samples]
        diffs=[g['hits'][1]-g['hits'][0] for g in a]
        out['summary'][k]=dict(per_seed=a,delta=diffs,
            wins=sum(v>0 for v in diffs),ties=diffs.count(0),losses=sum(v<0 for v in diffs),
            mean_delta_hits=float(np.mean(diffs)),median_delta_hits=float(np.median(diffs)),
            adaptive_min_max=[min(g['hits'][1] for g in a),max(g['hits'][1] for g in a)],
            adaptive_ge_34=sum(g['hits'][1]>=204 for g in a))
    return out
if __name__=='__main__':
    ap=argparse.ArgumentParser()
    ap.add_argument('zip');ap.add_argument('--workers',type=int,default=2,choices=range(1,9))
    ap.add_argument('--pilot',action='store_true')
    args=ap.parse_args()
    print(json.dumps(run(args.zip,args.workers,args.pilot),sort_keys=True,indent=2))
