#!/usr/bin/env python3
"""Frozen 414 DEV sandbox. Separate equal-slot generator branches. Never authorizes live action."""
from collections import Counter
from hashlib import sha256,file_digest
import json,sys,zipfile
import numpy as np
from lab import ordinal,features
from quality import ZIP,need
LEAVES=('count','fast','flow','conditional','last','lag2','pulse','transferred')
OPS=('graft','contrast','interact','fuse')
SLOTS=120
def key(x):return json.dumps(x,sort_keys=True,separators=(',',':'))
def digest(x):return sha256(key(x).encode()).hexdigest()
def nodes(t):return 1 if type(t)==str else 1+nodes(t[1])+nodes(t[2])
def join(k,a,b):
    if k!='sub' and key(a)>key(b):a,b=b,a
    return (k,a,b)
def expr(t,x):
    if type(t)==str:return x[t]
    k,a,b=t
    return dict(add=np.add,sub=np.subtract,mul=np.multiply,peak=np.maximum)[k](expr(a,x),expr(b,x))
def restore(state,expected):
    obj=json.loads(key(state))
    need(digest(obj)==expected,'stale budget')
    p=np.array(obj['weights'])
    need(len(p)==4 and p.min()>=.25/4-1e-9 and abs(p.sum()-1)<1e-8,'budget')
    return p
def prefer(ch,base):
    return ch['brier']<base['brier'] and ch['hits']>base['hits'] and ch['worst50']>=base['worst50']
def data(fn):
    with open(fn,'rb') as f:need(file_digest(f,'sha256').hexdigest()==ZIP,'414 input')
    with zipfile.ZipFile(fn) as z:doc=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    rows=sorted(next(s['rows'] for s in doc['recentEvidence'] if s['table']=='draws'),key=lambda r:r['issue'])
    y=np.array([[int(r['n'+str(i)])-1 for i in range(1,11)] for r in rows])
    t=np.array([ordinal(r['issue']) for r in rows])
    cut=np.array([int(r['open_time'])-5000 for r in rows])
    seen=np.array([int(r['first_seen_at']) for r in rows])
    need(len(t)==5000 and (np.diff(t)>0).all() and (np.diff(cut)>0).all() and (seen>=cut+5000).all()
        and (np.sort(y,1)==np.arange(10)).all() and all(r['dirty']=='0' for r in rows),'bad data')
    idx=np.array([i for i in range(24,len(t)) if t[i]-t[i-24]==24 and max(seen[i-24:i])<cut[i]])
    need(len(idx)==2463,'scope')
    encoded=np.eye(10)[y]
    inputs=[]
    for i in idx:
        c,g,h,x=features(encoded[i-24:i])
        inputs.append([*x.transpose(2,0,1),x[:,:,1]-x[:,:,0],(g@c.T@h-.1)*3])
    return dict(zip(LEAVES,np.array(inputs).transpose(1,0,2,3))),encoded[idx],seen[idx],cut[idx]
def fit(tree,x,y,fit_rows,actions):
    v=expr(tree,x)
    v=v-v.mean(axis=2,keepdims=True)
    v=v/np.maximum(1e-10,abs(v).max(axis=2,keepdims=True))
    u=v[fit_rows]
    beta=float(np.clip((u*(y[fit_rows]-.1)).sum()/((u*u).sum()+10),-.09,.09))
    p=.1+v[actions]*beta
    need(p.min()>0 and np.allclose(p.sum(2),1),'simplex')
    # For additive K=3 utility, the three largest entries maximize each site's mass.
    triples=np.sort(np.argsort(-p,axis=2,kind='stable')[:,:,:3],axis=2)
    site=np.take_along_axis(p,triples,axis=2).sum(2).argmax(1)
    j=np.arange(len(site))
    a=np.c_[site,triples[j,site]]
    return p,a,beta
def score(p,a,y):
    h=y[np.arange(len(y))[:,None],a[:,0,None],a[:,1:]].sum(1).astype(int)
    return int(h.sum()),float(np.square(p-y).sum()/len(y)/10),h
def branch(pool,x,y,train,select,weights,tape):
    cache={};beh=set();counts=Counter();reward={k:[] for k in OPS}
    def evaluate(tree):
        p,a,b=fit(tree,x,y,train,select)
        hits,loss,_=score(p,a,y[select])
        return (loss,-hits,nodes(tree),key(tree)),a.tobytes(),b
    for t in pool:
        rank,sig,b=evaluate(t)
        cache[t]=(rank,b,())
        beh.add(sig)
    choices=[];accepted=[];alltrees=set(cache);outcomes=Counter();lineage=[]
    for v,i,j,m,l in tape:
        op=OPS[min(3,int(np.searchsorted(weights.cumsum(),v)))]
        choices.append(op);counts[op]+=1
        a,b=pool[i%len(pool)],pool[(i+1+(j%(len(pool)-1)))%len(pool)]
        leaf=LEAVES[m%len(LEAVES)]
        parents=(a,b) if op=='fuse' else (a,)
        if op=='graft':t=join('peak',a,leaf)
        elif op=='contrast':t=join('sub',a,leaf)
        elif op=='interact':t=join('mul',a,leaf)
        else:t=join(('add','mul')[l%2],a,b)
        if nodes(t)>31:outcomes['limit']+=1;continue
        if t in alltrees:outcomes['same_tree']+=1;continue
        alltrees.add(t)
        rank,sig,beta=evaluate(t)
        if sig in beh:outcomes['same_actions']+=1;continue
        beh.add(sig);accepted.append(t);cache[t]=(rank,beta,parents)
        gain=min(cache[parent][0][0] for parent in parents)-rank[0]
        reward[op].append(float(np.clip(gain/.0001,-1,1)))
        outcomes['paired']+=1
        lineage.append([op,t,parents,round(beta,12),round(gain,12)])
    rank=lambda t:cache[t][0]
    # Always keep an exploratory breeding pool, independent of which policy won.
    breeders=sorted(accepted,key=rank)[:6]
    for p in sorted(pool,key=rank):
        if len(breeders)>=8:break
        breeders.append(p)
    champion=min(cache,key=rank)
    advantage=np.array([sum(reward[k])/(counts[k]+4) if len(reward[k])>=3 else 0. for k in OPS])
    proposed=np.exp(4*advantage)
    proposed=.25/4+.75*proposed/proposed.sum()
    out={'draws':[counts[k] for k in OPS],'fates':dict(outcomes),'paired_by_op':[len(reward[k]) for k in OPS],
         'gain_per_slot_shrunk':advantage.round(8).tolist(),'paired_lineage_digest':digest(lineage),
         'selected':champion,'selected_beta':round(cache[champion][1],12),'selected_parents':cache[champion][2],
         'breeders':len(breeders),'child_breeders':sum(t in accepted for t in breeders)}
    need(sum(outcomes.values())==SLOTS and len(breeders)==8,'conservation')
    return out,breeders,choices,proposed
def run(fn):
    x,y,seen,cut=data(fn)
    pool=list(LEAVES);fixed=np.full(4,.25);state={'epoch':0,'weights':fixed.tolist()};stamp=digest(state)
    rounds=[]
    for e in range(3):
        start=e*820
        a,b,c=start+420,start+620,start+820
        train=np.arange(start,a);train=train[seen[train]<cut[a]]
        select=np.arange(a,b);select=select[seen[select]<cut[b]]
        review=np.arange(b,c)
        rng=np.random.default_rng(41400+e)
        tape=[(float(rng.random()),*map(int,rng.integers(0,65536,4))) for _ in range(SLOTS)]
        weights=restore(state,stamp)
        need(state['epoch']==e,'wrong generation')
        rec={'epoch':e+1,'fit':len(train),'select':len(select),'review':len(review),'pool':digest(pool),
             'read_budget':stamp,'weights':weights.tolist(),'review_late_asof_next':int(sum(seen[review]>=cut[c]))}
        fixed_arm,_,control_draws,_=branch(pool,x,y,train,select,fixed,tape)
        adapt_arm,newpool,draws,proposed=branch(pool,x,y,train,select,weights,tape)
        rec['changed_draws']=sum(u!=v for u,v in zip(control_draws,draws))
        rec['fixed']=fixed_arm;rec['adaptive']=adapt_arm
        # Only SELECT drives the next experimental proposal. Seal both winners before REVIEW.
        state={'epoch':e+1,'weights':proposed.round(12).tolist(),'pool':digest(newpool),'previous':stamp}
        stamp=digest(state);rec['proposed']=state;rec['written_budget']=stamp
        if e==0:
            need(fixed_arm==adapt_arm and not rec['changed_draws'],'same tape')
            z=y.copy();z[b:]=np.roll(z[b:],1,axis=2)
            again=branch(pool,x,z,train,select,weights,tape)
            need(adapt_arm==again[0] and newpool==again[1] and np.array_equal(proposed,again[3]),'label leak')
        pair=[]
        for out in (fixed_arm,adapt_arm):
            p,act,beta=fit(out['selected'],x,y,train,review)
            n,loss,hit=score(p,act,y[review])
            out['review']={'hits':n,'brier':round(loss,10),'worst50':int(hit.reshape(4,50).sum(1).min())}
            pair.append((act,hit))
        diff=pair[1][1]-pair[0][1]
        rec['paired_review']={'different':int((pair[0][0]!=pair[1][0]).any(1).sum()),
                             'gained':int(sum(diff>0)),'lost':int(sum(diff<0))}
        rec['diagnosis']='HOLD_FOR_MORE_TESTS' if prefer(adapt_arm['review'],fixed_arm['review']) else 'KEEP_BASELINE'
        pool=newpool;rounds.append(rec)
    return {'scope':'DEV_ONLY_LOCAL_OPERATOR_ABLATION','slots_per_branch':SLOTS,'operators':OPS,'eligible':len(y),
            'unused':len(y)-2460,'review_all_known_by_final_snapshot':True,'rounds':rounds,'production_promotions':0}
def selftest():
    need(join('mul','flow','last')==join('mul','last','flow') and join('sub','a','b')!=join('sub','b','a'),'canonical')
    b=dict(hits=65,brier=.9,worst50=12)
    need(not prefer(b,b) and not prefer(dict(hits=75,brier=.89,worst50=11),b)
         and prefer(dict(hits=75,brier=.89,worst50=12),b),'fallback')
    try:restore({'weights':[.25]*4},'corrupt')
    except ValueError:return
    raise ValueError('bad budget accepted')
if __name__=='__main__':
    selftest()
    print(json.dumps(run(sys.argv[1]),indent=2))
