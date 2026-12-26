#!/usr/bin/env python3
"""F05-F07: audit a controlled, common probe fixture. Never a win-rate certificate."""
from collections import Counter
import hashlib, json, argparse, re, csv, random
from pathlib import Path
def must(v,tag):
    if not v:raise ValueError(tag)
def sha(v):
    return hashlib.sha256(json.dumps(v,sort_keys=True,separators=(',',':')).encode()).hexdigest()
def check_hash(v):
    return isinstance(v,str) and bool(re.fullmatch('[a-f0-9]{64}',v))
def measure(c):
    n=sum(c.values())
    return dict(count=len(c),effective=round(n*n/sum(v*v for v in c.values()),4) if n else 0,
                top_share=round(max(c.values())/n,4) if n else None)
def evaluate(doc):
    ideas={}
    for name in ('mechanisms.csv','blueprints.csv'):
        with Path(__file__).with_name(name).open(encoding='utf8') as f:
            for x in csv.DictReader(f):
                must(x['机制'] not in ideas,'mechanism collision')
                ideas[x['机制']]=x['思路']
    must(doc['scope']=='CONTROLLED_3_ROUNDS' and check_hash(doc['probe']) and len(doc['rounds'])==3,'scope')
    seen=set();graphs=set();actions=[];inverted={};traces=set();models=Counter();families=Counter();designs=Counter()
    eligible={};stats=[];fail=set();prior=None;fusion=False;mutation=False;longest=0
    for epoch,current in enumerate(doc['rounds'],1):
        must(current['generation']==epoch and current['probe']==doc['probe'],'generation/probe')
        must(check_hash(current['read']) and check_hash(current['write']) and current['read']==(prior or doc['init']),'budget not consumed')
        must(current['write']!=current['read'] and check_hash(current['first_use']),'missing version or execution')
        prior=current['write'];reasons=Counter();run=Counter();first=False;child={}
        for row in current['trials']:
            ident=row['trial']
            must(check_hash(ident) and ident not in seen,'duplicate attempt');seen.add(ident)
            reason=row['status'];must(reason in ('COMPILE_REJECT','TRAIN_REJECT','NO_PRODUCT','FITTED'),'state')
            if reason in ('COMPILE_REJECT','NO_PRODUCT'):
                reasons[reason]+=1;continue
            must(check_hash(row['execution']) and row['execution'] not in traces,'execution')
            traces.add(row['execution']);run['executable']+=1
            if current['first_use']==row['execution']:first=True
            if reason=='TRAIN_REJECT':reasons[reason]+=1;continue
            mechanism=row['mechanism'];model=row['kernel'];graph=row['phenotype']
            must(mechanism in ideas and mechanism not in ('H19','H20','H32') and all(check_hash(k) for k in [model,graph,row['step'],row['reload']]),'missing proof')
            must(row['step']==row['reload'],'no readback')
            must(row['op'] in ('SEED','MUTATE','FUSE'),'operator')
            parents=row['parents']
            must(len(parents)==len(set(parents))=={'SEED':0,'MUTATE':1,'FUSE':2}[row['op']]
                 and all(p in eligible for p in parents),'parent or order')
            a=row['actions']
            must(len(a)==500 and all(type(n)==int and 0<=n<=1200 for n in a),'action')
            if graph in graphs:reasons['same_graph']+=1;continue
            graphs.add(graph)
            act={(i,n) for i,n in enumerate(a) if n}
            if not act:reasons['no_act']+=1;continue
            shared=Counter(k for pair in act for k in inverted.get(pair,()))
            if any(20*n>=19*(len(act)+actions[k]-n) for k,n in shared.items()):
                reasons['near_clone']+=1;continue
            for pair in act:inverted.setdefault(pair,[]).append(len(actions))
            actions.append(len(act))
            child[ident]=1+max((eligible[p] for p in parents),default=0)
            longest=max(longest,child[ident])
            fusion|=row['op']=='FUSE';mutation|=row['op']=='MUTATE'
            models[model]+=1;families[ideas[mechanism]]+=1;designs[mechanism]+=1
        must(first,'first use not found')
        eligible.update(child)
        if run['executable']<100:fail.add('executable')
        if len(child)<10:fail.add('accepted')
        stats.append(dict(attempts=len(current['trials']),executable=run['executable'],accepted=len(child),other=dict(reasons)))
        must(len(child)+sum(reasons.values())==len(current['trials']),'conservation')
    if len(designs)<20 or len(families)<6 or len(models)<4:fail.add('coverage')
    if not fusion or not mutation or longest<3:fail.add('lineage')
    # Production counts must audit hypotheses and algorithms separately. IDs are only references.
    return dict(scope='STRUCTURAL_SANITY_ONLY',failures=sorted(fail),stats=stats,depth=longest,
                hypotheses=measure(families),mechanisms=measure(designs),kernels=measure(models))
def fixture():
    rng=random.Random(121)
    d={'scope':'CONTROLLED_3_ROUNDS','probe':sha('test'),'init':sha(0),'rounds':[]}
    for e in range(1,4):
        part=dict(generation=e,read=sha(e-1),write=sha(e),first_use=sha([e,0,'run']),probe=d['probe'],trials=[])
        for j in range(100):
            p=0 if e==1 else 1+j%2
            ident=sha([e,j])
            part['trials'].append(dict(trial=ident,execution=sha([e,j,'run']),status='FITTED',
                op=['SEED','MUTATE','FUSE'][p],parents=[sha([e-1,(j+i)%100]) for i in range(p)],
                mechanism='H%02d'%(1+j%20 if j%20<18 else 3+j%20),kernel=sha(['k',j%5]),phenotype=sha(['graph',ident]),
                actions=[rng.randrange(1201) for _ in range(500)],step=sha(['w',ident]),reload=sha(['w',ident])))
        d['rounds'].append(part)
    return d
def selftest():
    d=fixture();must(not evaluate(d)['failures'],'positive')
    a,b,c=d['rounds'];t=c['trials']
    t[0]['actions']=a['trials'][0]['actions'][:];t[0]['actions'][0]=0
    t[1]['phenotype']=a['trials'][1]['phenotype']
    t[2]['actions']=[0]*500
    must(evaluate(d)['stats'][-1]['accepted']==97,'clone count')
    def reject(obj,k,bad):
        old=obj[k];obj[k]=bad
        try:evaluate(d)
        except ValueError:pass
        else:raise ValueError('accepted '+k)
        obj[k]=old
    reject(c,'read',sha('stale'));reject(t[4],'reload',sha('stale'))
    reject(t[3],'parents',[t[0]['trial']]*2);reject(t[4],'actions',[1201]*500)
    reject(b,'probe',sha('wrong'));reject(c,'first_use',sha('missing'))
    for k in ('H19','H20','H32','H33'):
        reject(t[5],'mechanism',k)
    t[5]['mechanism']='H31'
    must(not evaluate(d)['failures'],'new direction')
    for row in t:row['status']='TRAIN_REJECT'
    must(set(evaluate(d)['failures'])=={'accepted','lineage'},'no effective offspring')
    print('SYNTHETIC_DIVERSITY_SELFTEST_OK')
if __name__=='__main__':
    ap=argparse.ArgumentParser(description=__doc__)
    mode=ap.add_mutually_exclusive_group(required=True)
    mode.add_argument('--selftest',action='store_true');mode.add_argument('--check',type=Path)
    args=ap.parse_args()
    if args.selftest:selftest()
    else:
        result=evaluate(json.loads(args.check.read_text('utf8')))
        print(json.dumps(result,indent=2))
        if result['failures']:raise SystemExit(2)
