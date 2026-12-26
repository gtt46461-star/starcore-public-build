#!/usr/bin/env python3
"""Retrospective trace of Rev27's 8 search seeds. Does not modify the original experiment.
Run beside the original scripts, or with PYTHONPATH pointing to them. No raw actions exported.
"""
from collections import Counter, defaultdict
from concurrent.futures import ProcessPoolExecutor
from hashlib import sha256
from pathlib import Path
import argparse
import json
import sys
import mechanism_lab as m
from sensitivity import SEEDS, small
from mechanism_lab import np, need

SIDE = ('fixed','adaptive')
PARTS = ('select','judge','review')
SIZE = (160,120,200)
ROOT = Path(m.__file__).resolve().parent

def trace(seed,x,y):
    # Store the already-computed model tuples only at the return of each freeze.
    rows=[]
    def collect(frame,event,value):
        if event=='return' and frame.f_code is m.freeze.__code__ and value:
            d=frame.f_locals
            rows.append((d['adaptive'],d['arms'],tuple(value[1])))
    old=sys.getprofile()
    try:
        sys.setprofile(collect)
        game=m.run_duel(x,y,seed)
    finally:
        sys.setprofile(old)
    need(len(rows)==6,'missing rounds')
    return rows,game

def setup(x,y):
    global X,Y
    X=x;Y=y

def worker(seed):
    rows,game=trace(seed,X,Y)
    saved=json.loads((ROOT/'sensitivity.json').read_text())['summary']['retained']['per_seed'][SEEDS.index(seed)]
    need(small(game)==saved,'sensitivity mismatch')
    if seed==SEEDS[0]:
        ref=json.loads((ROOT/'mechanism.json').read_text())['series']['retained']
        need(json.loads(json.dumps(game))==ref,'main mismatch')
    result=[]
    # Common diagnostic probe includes only early historical features. Not used to select anything.
    for i,(adaptive,arms,nxt) in enumerate(rows):
        e=i//2
        need(adaptive==(i%2==1),'arm order')
        side=SIDE[i%2];r=game['rounds'][e][side]
        base=m.N*e
        # 160 common probes + 160 SELECT + 120 JUDGE + 200 REVIEW.
        inputs={k:m.clean(np.concatenate((v[:160],v[base+340:base+m.N]))) for k,v in X.items()}
        label=Y[base+340:base+m.N]
        chosen=r['champion']
        children=[]
        for g,cohort in enumerate(arms):
            finalist=min(cohort)
            for item in cohort:
                rank,tree,model,op,line,w,which=item
                need(g==which,'controller identity')
                p=m.infer(m.execute(tree,inputs),model,w)
                decisions=m.actions(p[:160])[0].astype('<i4')
                brier=[];hits=[];lift=[];mass=[];skill=[]
                for lo,hi in ((0,160),(160,280),(280,480)):
                    pred=p[160+lo:160+hi]
                    (loss,minus),_,hit=m.metrics(pred,label[lo:hi])
                    brier.append(loss);hits.append(-minus)
                    lift.append(float(np.abs(pred-.1).mean()))
                    _,s,a=m.actions(pred)
                    ph=pred[np.arange(hi-lo)[:,None],s[:,None],a].sum(1)
                    mass.append(float(ph.mean()))
                    skill.append(float(np.mean((hit-.3)**2-(hit-ph)**2)))
                need(rank[:2]==(brier[0],-hits[0]),'select score mismatch')
                selected=chosen['expression']==tree and chosen['model']==model
                if selected:
                    need(item is finalist and chosen['weights']==w and r['judge_hits']==hits[1]
                         and r['review']['hits']==hits[2] and r['review']['brier']==brier[2],'winner mismatch')
                children.append(dict(g=g,origin=op,model=model,tree=m.digest(tree),id=m.digest([tree,model]),
                     parents=tuple(map(m.digest,line)),next_pool=tree in nxt,probe=decisions.tobytes(),
                     hits=hits,brier=brier,skill=skill,abs_deviation=lift,top_mass=mass,finalist=item is finalist,winner=selected))
        need(sum(c['winner'] for c in children)==1 and len(children)==r['action_clusters'],'count')
        result.append({'arm':side,'epoch':e+1,'children':children,'fates':r['fates'],'fit':sum(r['train_by_model'].values()),
                       'next_pool':list(map(m.digest,nxt)),'seed':seed,'rules':r['rules']})
    return result

def mean(seq):
    return round(float(np.mean(list(seq))),10)

def profile(rows):
    if not rows:return {'count':0}
    z={'count':len(rows),'models':dict(Counter(x['model'] for x in rows)),
       'operators':dict(Counter(x['origin'] for x in rows))}
    for i,(part,n) in enumerate(zip(PARTS,SIZE)):
        z[part]=dict(mean_rate=mean(x['hits'][i]/n for x in rows),
                     mean_brier=mean(x['brier'][i] for x in rows),
                     event_loss_improvement=mean(x['skill'][i] for x in rows),
                     above_uniform_brier_skill=sum(x['brier'][i]<.9 for x in rows),
                     rate_ge_34=sum(100*x['hits'][i]>=34*n for x in rows),
                     mean_abs_deviation_from_uniform=mean(x['abs_deviation'][i] for x in rows),
                     max_k3_mass_mean=mean(x['top_mass'][i] for x in rows))
    return z

def corr(u,v):
    if min(np.std(u),np.std(v))==0:return None
    return float(np.corrcoef(u,v)[0,1])

def geometry(rows):
    # Off-line description of paired, centered hit functions on 160 common probe inputs,
    # under an independent uniform output permutation for each input. No outcomes read.
    codes=np.stack([np.frombuffer(x['probe'],dtype='<i4') for x in rows])
    site,mask=np.divmod(codes,1024)
    need(((site>=0)&(site<10)).all(),'position')
    count=np.asarray([i.bit_count() for i in range(1024)],dtype='i1')
    need((count[mask]==3).all(),'action')
    same=site[:,None,:]==site[None,:,:]
    common=count[mask[:,None,:]&mask[None,:,:]]
    # 90*Pr(both hits) = 9*intersection for equal sites, 9-intersection otherwise.
    joint90=np.where(same,9*common,9-common).mean(2)
    gram=(joint90/90-.09)/.21
    n=len(rows)
    need(np.allclose(gram.diagonal(),1) and np.allclose(gram,gram.T),'Gram matrix')
    return float(n*n/np.square(gram).sum())

def multirun(cohorts):
    allrows=[x for q in cohorts for x in q['children']]
    wins=[x for x in allrows if x['winner']]
    finals=[x for x in allrows if x['finalist']]
    survived=[x for x in allrows if x['hits'][0]*100>=34*SIZE[0] and x['hits'][1]*100>=34*SIZE[1]]
    # Cumulative summary weighted by trial count. Rank associations separately within search runs.
    sets=defaultdict(set)
    for a in allrows:sets[a['id']].add(a['probe'])
    shape=defaultdict(set)
    for a in allrows:shape[a['probe']].add(a['id'])
    ranks=[geometry(q['children']) for q in cohorts]
    z={'mean_geometric_rank':mean(ranks),'geometric_rank_range':[round(min(ranks),4),round(max(ranks),4)],
       'mean_cells_per_cohort':mean(len(q['children']) for q in cohorts),
       'slots':120*len(cohorts),'fits':sum(q['fit'] for q in cohorts),
       'fates':dict(sum((Counter(q['fates']) for q in cohorts),Counter())),
       'distinct_trees':len(set(x['tree'] for x in allrows)),
       'distinct_tree_model':len(set(x['id'] for x in allrows)),
       'distinct_common_behavior':len(set(x['probe'] for x in allrows)),
       'same_graph_with_different_probe_responses':sum(len(s)>1 for s in sets.values()),
       'same_probe_response_with_different_graphs':sum(len(s)>1 for s in shape.values()),
       'distinct_rules':len({tuple(v) for q in cohorts for v in q['rules']}),
       'rule_slots':3*len(cohorts),'cohorts':len(cohorts),
       'identical_rule_in_same_cohort':sum(len(set(map(tuple,q['rules'])))<3 for q in cohorts),
       'accepted':profile(allrows),'finalists':profile(finals),'chosen':profile(wins),
       'two_dev_windows_ge34':profile(survived),
       'chosen_by_epoch':[profile([x for q in cohorts if q['epoch']==k for x in q['children'] if x['winner']]) for k in (1,2,3)]}
    for stage in ('hits','brier','skill'):
        r=[]
        for q in cohorts:
            aa=np.array([x[stage] for x in q['children']])
            bb=np.array([x['hits'][2] for x in q['children']])
            u=corr(aa[:,0],bb)
            if u is not None:r.append(u)
        z[stage+'_select_vs_hits_review_mean_r']=mean(r)
    for a,b,name in ((0,2,'select_to_review'),(1,2,'judge_to_review')):
        for field in ('hits','brier'):
            ccs=[]
            for q in cohorts:
                arr=np.array([x[field] for x in q['children']])
                value=corr(arr[:,a],arr[:,b])
                if value is not None:ccs.append(value)
            z[field+'_'+name+'_between_candidate_mean_r']=mean(ccs)
    # Trace whether the winning prediction graph, not just its operator, contributed to later novel children.
    wmap={};pmap={};use=Counter()
    for q in cohorts:
        seed=q['seed']
        winner=next(x for x in q['children'] if x['winner'])
        if q['epoch']<=2:
            use['handoffs']+=1
            use['winner_tree_in_next_pool']+=winner['tree'] in q['next_pool']
        if q['epoch']>=2:
            prev=wmap[seed]
            pool=pmap[seed]
            need(all(set(x['parents'])<=set(pool) for x in q['children']),'stale parent')
            use['preceding_win_in_some_accepted_parent']=use.get('preceding_win_in_some_accepted_parent',0)+int(any(prev in x['parents'] for x in q['children']))
            use['preceding_win_is_explicit_parent_of_winner']+=prev in winner['parents']
            use['any_parent_of_winner']+=bool(winner['parents'])
            use['winner_no_parent_new']+=not winner['parents']
        wmap[seed]=winner['tree'];pmap[seed]=q['next_pool']
    z['lineage']=dict(use)
    z['per_operator']={k:profile([x for x in allrows if x['origin']==k]) for k in ('new','mut','cross','resid')}
    return z

def run(path,workers):
    need(sha256(Path(m.__file__).read_bytes()).hexdigest()=='a89b7a61b22c13b07dc9d92ce87a6e0effb52cf289f73437fdef34b506b88bb2','unrecognized Rev27 lab')
    x,y,_,_=m.checked_data(path)
    with ProcessPoolExecutor(max_workers=workers,initializer=setup,initargs=(x,y)) as jobs:
        output=[q for game in jobs.map(worker,SEEDS) for q in game]
    need(len(output)==48,'scope')
    return {'role':'RETROSPECTIVE_DIAGNOSTIC_ONLY','same_review_targets':600,'review_after_initialization':400,
            'replayed_search_seeds':list(SEEDS),'shared_initial_epoch':True,
            'arms':{arm:multirun([q for q in output if q['arm']==arm]) for arm in SIDE}}

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('zip');parser.add_argument('--workers',type=int,default=2,choices=range(1,9))
    args=parser.parse_args()
    print(json.dumps(run(args.zip,args.workers),indent=2,sort_keys=True,allow_nan=False))
