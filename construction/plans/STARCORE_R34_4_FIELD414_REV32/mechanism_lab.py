#!/usr/bin/env python3
"""Retrospective DEV, no production decision. Python 3.11+, NumPy. No per-draw export."""
import os
for var in ('OPENBLAS_NUM_THREADS','OMP_NUM_THREADS','MKL_NUM_THREADS'):os.environ[var]='1'
import json,sys
from collections import Counter
import numpy as np
from quality import need
from lab import features
from evolution_lab import data,digest,LEAVES
N=820
MODELS=('ridge','bucket','logit','mlp')
# Each rule is a cyclic program. A gene is a constructor, not a learning rate.
RULES=[['new','mut','new','cross'],['cross','mut','cross','new'],['new','resid','cross','resid']]
BINS=('sum','dif','mul','max','gate')
def form(k,a,b):
    if k in ('sum','mul','max') and repr(a)>repr(b):a,b=b,a
    return (k,a,b)
def size(g):return 1 if isinstance(g,str) else 1+size(g[1])+size(g[2])
def clean(a):
    a=a-a.mean(-1,keepdims=True)
    return a/np.maximum(.000001,np.max(abs(a),-1,keepdims=True))
def execute(g,x):
    if isinstance(g,str):return x[g]
    op,a,b=g
    a=execute(a,x);b=execute(b,x)
    if op=='gate':return clean(np.where(a>0,b,0.0))
    return clean({'sum':np.add,'dif':np.subtract,'max':np.maximum,'mul':np.multiply}[op](a,b))
def soft(z):
    z=np.exp(z-z.max(-1,keepdims=True))
    return z/z.sum(-1,keepdims=True)
def train(v,y,model):
    # One scalar feature per site/number, four different fitting rules.
    a=v[:len(y)]
    if model=='ridge':
        beta=np.clip(np.sum(a*(y-.1))/(np.sum(a*a)+10),-.09,.09)
        return .1+beta*v,[float(beta)]
    if model=='bucket':
        k=np.searchsorted([-.6,-.2,.2,.6],v)
        m=k[:len(y)].ravel()
        w=(np.bincount(m,weights=y.ravel(),minlength=5)+4)/(40+np.bincount(m,minlength=5))
        p=w[k]
        return p/p.sum(-1,keepdims=True),w.tolist()
    if model=='logit':
        b=0.
        for _ in range(4):
            p=soft(a*b);b-=float(np.sum((p-y)*a)/(np.sum(p*a*a)+50))
        return soft(v*b),[b]
    # Two nonlinear hidden layers with shared coefficients and full-batch updates.
    w1,b1,w2,b2,w3=.9,-.1,1.1,.1,.02
    for _ in range(4):
        h1=np.tanh(a*w1+b1);h2=np.tanh(h1*w2+b2)
        dl=(soft(h2*w3)-y)/(len(y)*10)
        d2=dl*w3*(1-h2*h2);d1=d2*w2*(1-h1*h1)
        w1-=float((d1*a).sum());b1-=float(d1.sum())
        w2-=float((d2*h1).sum());b2-=float(d2.sum());w3-=float((dl*h2).sum())
    return soft(np.tanh(np.tanh(v*w1+b1)*w2+b2)*w3),[w1,b1,w2,b2,w3]
def infer(v,model,w):
    if model=='ridge':return .1+w[0]*v
    if model=='bucket':
        p=np.asarray(w)[np.searchsorted([-.6,-.2,.2,.6],v)]
        return p/p.sum(-1,keepdims=True)
    if model=='logit':return soft(v*w[0])
    need(model=='mlp','model')
    w1,b1,w2,b2,w3=w
    return soft(np.tanh(np.tanh(v*w1+b1)*w2+b2)*w3)
def actions(p):
    k=np.sort(np.argsort(-p,kind='stable')[:,:,:3],axis=2)
    site=np.take_along_axis(p,k,axis=2).sum(2).argmax(1)
    idx=np.arange(len(p));a=k[idx,site]
    code=site*1024+np.left_shift(1,a).sum(1)
    return code,site,a
def metrics(p,y):
    need(np.isfinite(p).all() and p.min()>=0 and np.allclose(p.sum(2),1),'bad probability')
    c,s,a=actions(p)
    h=y[np.arange(len(y))[:,None],s[:,None],a].sum(1).astype(int)
    loss=np.square(p-y).sum(2).mean(1)
    return (round(float(loss.mean()),12),-int(h.sum())),c,h
def tape(seed):
    return np.random.default_rng(seed).integers(0,2**30,(120,8)).tolist()
def make(gene,t,pool):
    i,j,k,l,m,n,_,_=t
    a=pool[i%len(pool)];b=pool[(i+1+j%(len(pool)-1))%len(pool)]
    leaf=LEAVES[k%len(LEAVES)];other=LEAVES[(k+1+l%(len(LEAVES)-1))%len(LEAVES)]
    op=BINS[m%len(BINS)]
    if gene=='new':return form(op,leaf,other),()
    if gene=='mut':return form(op,a,leaf),(a,)
    if gene=='cross':return form(op,a,b),(a,b)
    return form('dif',a,form('gate',leaf,b)),(a,b)
def freeze(pool,rules,deck,x,learn,adaptive):
    # No access to REVIEW labels. All fitted weights use FIT labels only.
    seen=set();novel=[];ids=set();lost=Counter();archive={};marks=[]
    attempts=Counter();train_by=Counter();useful=Counter();proposals=Counter()
    arms=[[] for _ in rules];parents=Counter();shape=set();changes=Counter()
    for i,t in enumerate(deck):
        g=i//40;ii=i%40
        gene=rules[g][(ii//4+ii%4)%4];model=MODELS[ii%4];attempts[gene]+=1
        tree,line=make(gene,t,pool);proposals[model]+=1
        if size(tree)>31:lost['size']+=1;continue
        if (tree,model) in ids:lost['duplicate_graph']+=1;continue
        ids.add((tree,model));shape.add(tree)
        v=execute(tree,x)
        if np.max(abs(v[:340]))<.00001:lost['constant']+=1;continue
        p,w=train(v,learn[:340],model);train_by[model]+=1
        need(np.isfinite(w).all(),'state')
        origin={'ridge':[0.],'bucket':[.1]*5,'logit':[0.],'mlp':[.9,-.1,1.1,.1,.02]}[model]
        if max(abs(a-b) for a,b in zip(w,origin))<1e-12:lost['no_update']+=1;continue
        changes[model]+=1
        rank,c,h=metrics(p[340:500],learn[340:500])
        if c.tobytes() in seen:lost['same_actions']+=1;continue
        if any(np.count_nonzero(c!=old)<=8 for old in novel):lost['near_actions']+=1;continue
        seen.add(c.tobytes());novel.append(c)
        tag=digest([tree,model]);useful[model]+=1;parents[str(len(line))]+=1
        rank=rank+(size(tree),tag)
        # Distinct structures for breeding, distinct model and root cells for preservation.
        cell=(model,tree[0])
        item=(rank,tree,model,gene,line,w,g)
        if cell not in archive or rank<archive[cell][0]:archive[cell]=item
        arms[g].append(item)
        marks.append([tag,rank[:2],gene,list(map(digest,line)),digest(np.round(w,10).tolist())])
    need(sum(lost.values())+len(marks)==120,'slot loss')
    # Unsuccessful rule programs have no automatic win; avoid using REVIEW to replace them.
    judge=[]
    for j,lst in enumerate(arms):
        if not lst:continue
        rank,tree,model,gene,line,w,g=min(lst)
        p=infer(execute(tree,x),model,w)
        loss,c,h=metrics(p[500:620],learn[500:620])
        judge.append((loss,j,tree,model,w))
    need(judge,'no candidate');judge.sort()
    score,best,choice,model,w=judge[0]
    next_pool=[]
    for item in sorted(archive.values())+sorted([k for l in arms for k in l]):
        if item[1] not in next_pool:next_pool.append(item[1])
        if len(next_pool)==8:break
    need(len(next_pool)==8,'collapsed pool')
    if adaptive:
        u=rules[best];v=rules[judge[1][1]] if len(judge)>1 else RULES[0]
        # Keep best, splice two programs, mutate a constructor to cover the least attempted operation.
        sparse=min(('new','mut','cross','resid'),key=lambda k:(attempts[k],k))
        child=u[:2]+v[2:];mutated=[sparse]+u[:3]
        next_rules=[u[:],child,mutated]
    else:next_rules=[a[:] for a in RULES]
    spec=dict(expression=choice,model=model,weights=list(map(float,w)),controller=best)
    rec=dict(attempts=dict(attempts),slots_by_model=dict(proposals),train_by_model=dict(train_by),
             changed_by_model=dict(changes),accepted_by_model=dict(useful),parent_arity=dict(parents),
             distinct_trees=len(shape),fates=dict(lost),action_clusters=len(novel),filled=len(archive),
             trial_digest=digest(marks),champion=spec,judge_hits=-score[1],judge_brier=score[0],
             finalists=len(judge),next_rules=next_rules,next_pool=digest(next_pool))
    return rec,next_pool,next_rules
def restore(obj,expected):
    need(digest(obj)==expected,'corrupt')
    def tree(s):return s if isinstance(s,str) else (s[0],tree(s[1]),tree(s[2]))
    return list(map(tree,obj['pool'])),obj['rules']
def controls(kind,seed):
    gen=np.random.default_rng(seed)
    y=[]
    for i in range(24+2460):
        fresh=gen.permutation(10)
        if i>=24 and kind=='switch' and gen.random()<.30:
            era=(i-24)//820
            fresh=(y[-1].copy(),np.roll(y[-1],1),y[-2].copy())[era]
        y.append(fresh)
    encoded=np.eye(10)[np.array(y)]
    rows=[]
    for i in range(24,len(encoded)):
        c,g,h,x=features(encoded[i-24:i])
        rows.append([*x.transpose(2,0,1),x[:,:,1]-x[:,:,0],(g@c.T@h-.1)*3])
    return dict(zip(LEAVES,np.array(rows).transpose(1,0,2,3))),encoded[24:]
def run_duel(x,y,seed):
    states={};out=[];allhits={False:[],True:[]}
    for arm in (False,True):states[arm]=(list(LEAVES),[r[:] for r in RULES])
    for e in range(3):
        start=e*N
        y0=y[start:start+N]
        dev={k:clean(v[start:start+620]) for k,v in x.items()}
        full={k:clean(v[start:start+N]) for k,v in x.items()}
        entry={};deck=tape(seed+e);reviews=[];codes=[]
        for arm in (False,True):
            pool,rules=states[arm];name='adaptive' if arm else 'fixed'
            rec,next_pool,next_rules=freeze(pool,rules,deck,dev,y0[:620],arm)
            ck=dict(parent=digest(pool),pool=next_pool,rules=next_rules,epoch=e+1,arm=name)
            raw=json.dumps(ck);states[arm]=restore(json.loads(raw),digest(ck))
            rec.update(pool=digest(pool),rules=rules,checkpoint=digest(ck),next_state=ck)
            win=rec['champion']
            p=infer(execute(win['expression'],full),win['model'],win['weights'])
            rank,code,h=metrics(p[620:],y0[620:])
            rec['review']=dict(hits=-rank[1],brier=rank[0],blocks50=h.reshape(4,50).sum(1).tolist())
            reviews.append(h);codes.append(code);allhits[arm].extend(h.tolist());entry[name]=rec
        diff=reviews[1]-reviews[0]
        if e==0:need(np.array_equal(codes[0],codes[1]) and entry['adaptive']['trial_digest']==entry['fixed']['trial_digest'],'first-round mismatch')
        entry['paired']=dict(gained=int((diff>0).sum()),lost=int((diff<0).sum()),different=int((codes[0]!=codes[1]).sum()))
        out.append(entry)
    return dict(seed=seed,review_n=600,comparison_after_common_start_n=400,
                hits=[sum(allhits[a]) for a in (False,True)],rounds=out)
def checked_data(fn):
    x,y,s,c=data(fn)
    for base in range(0,2460,N):
        for a,b in ((0,340),(340,500),(500,620),(620,820)):
            need(s[base+a:base+b].max()<c[base+b],'late labels')
    return x,y,s,c
def run(fn):
    x,y,s,c=checked_data(fn)
    out={'role':'DEV_SANDBOX_ONLY','scope':'fixed vs adaptive, equal proposal slots, not equal CPU',
         'seed':27414,'split':[340,160,120,200],'versions_promoted':0,'series':{}}
    out['series']['retained']=run_duel(x,y,27414)
    for j,kind in enumerate(('null','switch')):
        q,z=controls(kind,27100+j)
        out['series'][kind]=run_duel(q,z,27414)
    return out
if __name__=='__main__':print(json.dumps(run(sys.argv[1]),indent=2,sort_keys=True))
