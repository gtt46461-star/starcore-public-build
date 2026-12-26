"""Credit carried vs actions changed. Historical and generated controls; no promotion."""
from itertools import combinations,product
from collections import Counter
import json,sys
import numpy as np
import breed32 as b
import router32 as r
from grammar31 import hit,need
PAIRS=tuple(combinations(range(4),2))
KEYS=[''.join(map(str,p)) for p in PAIRS]
def idx(a):return PAIRS.index(tuple(sorted(np.argsort(-a,kind='stable')[:2])))

def pair(a,d,y,mask=None):
    if mask is not None:a,d,y=a[mask],d[mask],y[mask]
    q=b.compare(a,d,y)
    h=hit(np.stack([a,d],1),y)
    q.update(n=len(y),before=int(h[:,0].sum()),after=int(h[:,1].sum()),
             both_hit_changed=int(((a!=d)&(h.sum(1)==2)).sum()),
             both_miss_changed=int(((a!=d)&(h.sum(1)==0)).sum()))
    need(q['won']+q['lost']+q['both_hit_changed']+q['both_miss_changed']==q['changed'],'disjoint')
    return q

def partition(a,d,y,v):
    h=hit(v,y)
    miss=h[:,:2].max(1)==0;none=h.max(1)==0
    need([int(miss.sum()),int(none.sum())]==[432,97],'cohort')
    return {n:pair(a,d,y,m) for n,m in [('all',None),('common',miss),('old_union',~miss),('seven_miss',none),
          ('available',miss&~none),('same_position',(a>>10)==(d>>10)),('other_position',(a>>10)!=(d>>10))]}

def allocate(x,y,full=False):
    z=b.roots(x);g=b.predicates(x)
    cr=np.zeros(4);adj=np.zeros(4);series=[];hist=[];acted=[];base=[]
    for t in range(4):
        sl=slice(615*t,615*(t+1));xx,zz,gg,yy=x[sl],z[sl],g[sl],y[sl][:465]
        ids=b.choose(zz[:240],yy[:240],'residual')
        parent,child=b.cross(xx,zz,ids)
        # Exactly the original order (partner, operator, predicate). No extra action reaches the experimental branch.
        def trial(q):
            on=np.zeros((4,8),bool);on[:,:3]=True;on[list(q),3:]=True
            op,gate=np.where(on);length=len(op)
            choices=np.where(gg[:,None,gate],child[:,:,op],parent[:,None,None]).reshape(615,-1)
            score=hit(choices[240:370],yy[240:370]).sum(0)
            judge=hit(choices[370:465],yy[370:465]).sum(0)
            code=np.tile(op,4)
            reps=np.array([np.where(code==j)[0][score[code==j].argmax()] for j in range(4)])
            best=int(score.argmax());par=int(hit(parent[370:465,None],yy[370:465]).sum())
            yes=bool(judge[best]>max(par,.3*95))
            return dict(trial=choices[465:,best],out=(choices[465:,best] if yes else parent[465:]),
                accepted=yes,judge=judge[reps].astype(int),gain=judge[reps]-par,
                winner=[int(best//length),int(op[best%length]),int(gate[best%length])],ties=int((score==score[best]).sum()))
        a=idx(cr);d=idx(adj)
        base48=trial(())
        arms=[trial(q) for q in PAIRS]
        active=arms[a];other=arms[d]
        if full:
            ref=b.evaluate(xx,zz,gg,yy,'recurse',cr)
            need(tuple(ref['extra'])==PAIRS[a] and np.array_equal(active['trial'],ref['trial'][465:])
                 and np.array_equal(active['out'],ref['out'][465:]) and np.array_equal(.5*cr+active['gain'],ref['credit']),'rebuild')
        # Matched control: compare each active operator's own representative with the same operator lacking its bonus.
        delta=other['judge']-base48['judge']
        need(all(not delta[k] for k in range(4) if k not in PAIRS[d]),'unpaid')
        row=dict(budget=KEYS[a],adjusted=KEYS[d],starting=cr.tolist(),old_reward=active['gain'].tolist(),
            marginal_reward=(active['judge']-base48['judge']).tolist(),adjusted_reward=delta.tolist(),
            fixed=arms[0]['winner'],active=active['winner'],ties=active['ties'],fixed_ties=arms[0]['ties'],
            accepted=[arms[0]['accepted'],active['accepted']],all_accepted=[w['accepted'] for w in arms])
        cr=.5*cr+active['gain'];adj=.5*adj+delta
        hist.append(row);series.append(np.stack([w['out'] for w in arms],1))
        base.append(np.stack([arms[0]['trial'],active['trial']],1));acted.append((a,d))
    # Review labels are first consulted only after all choices are locked.
    y=y[np.arange(len(y))%615>=465]
    bank=np.vstack(series);h=hit(bank,y).reshape(4,150,6).sum(1)
    fixed=bank[:,0];dyn,new=(bank[np.arange(600),np.repeat(k,150)] for k in np.array(acted).T)
    stats={k:pair(fixed,s,y) for k,s in [('recurse',dyn),('adjusted',new)]}
    if not full:return stats
    for t,row in enumerate(hist):
        u=slice(t*150,(t+1)*150);both=base[t]
        row.update(hits=h[t].tolist(),distinct_outputs=len(set(map(tuple,series[t].T))),
          trial_effect=pair(both[:,0],both[:,1],y[u]),actual_effect=pair(fixed[u],dyn[u],y[u]))
    paths=list(product(range(6),repeat=4))
    values=np.array([sum(h[t,k] for t,k in enumerate(seq)) for seq in paths])
    need(int(values.max())==int(h.max(1).sum()) and len(values)==1296,'enumerate')
    return dict(pairs=KEYS,rounds=hist,stats=stats,fixed_totals=h.sum(0).tolist(),
        hindsight=dict(paths=len(paths),range=[int(values.min()),int(values.max())],by_round=h.max(1).tolist(),
          distinct_policies=int(np.prod([q['distinct_outputs'] for q in hist])),distinct_values=len(set(values)),
          best_fixed=int(h.sum(0).max()),first_locked=int(h[0,0]+h[1:].max(1).sum()))),fixed,dyn,new

def unroll(v,c,y,full=False):
    j,p,prior=r.bank();M=len(r.RATE)
    rho=np.tile(prior,(M,1));master=np.ones(M)/M
    # A controlled alternative. Only the top-level update changes. Outcome score has a fixed 34% alternative.
    alt=np.ones(M)/M;geom=r.geometry(v)-.30
    top=[];outs=[]
    for i,s in enumerate(c):
        agent=j[:,s]
        mass=np.stack([np.bincount(agent,weights=row*((p-.30)/.70),minlength=7) for row in rho])
        q=.30+mass@geom[i]
        top.append(master.copy());outs.append(np.vstack([q,q.mean(0),master@q,alt@q]))
        votes=r.action(np.tile(v[i],(M,1)),q)[0]
        # The current outcome can change only the next action.
        h=hit(v[i:i+1],y[i:i+1])[0]
        u=hit(votes[None,:],y[i:i+1])[0]
        alt*=np.where(u,.34/.30,.66/.70);alt/=alt.sum()
        joint=rho*np.where(h[agent],p/.3,(1-p)/.7)
        z=joint.sum(1);master*=z;master/=master.sum()
        rho=(1-r.RATE[:,None])*joint/z[:,None]+r.RATE[:,None]*prior
    q=np.stack(outs);w=np.stack(top);ph=q[:,3:];table=np.stack([r.action(v,a)[0] for a in q.transpose(1,0,2)],1)
    equal,dyn,new=table[:,3:].T
    stats={k:pair(equal,s,y) for k,s in [('recurse',dyn),('adjusted',new)]}
    if not full:return stats
    orig,_=r.filter_scores(v,c,y)
    need(np.array_equal(orig,q[:,[0,3,4]]),'router reconstruction')
    grid=np.array([(a,b,10-a-b) for a in range(11) for b in range(11-a)])/10
    mix=np.stack([r.action(v,np.einsum('i,tij->tj',a,q[:,:3]))[0] for a in grid],1)
    h=hit(mix,y).reshape(4,150,-1).sum(1)
    change=np.abs(ph[:,0]-ph[:,1]).max(1)
    # A different top choice requires the equal-weight margin to be no larger than twice the largest perturbation.
    gaps=ph[:,0].max(1)-np.where(v!=equal[:,None],ph[:,0],-np.inf).max(1)
    wide=gaps>2*change+2e-12
    need(not (wide&(equal!=dyn)).any(),'margin bound')
    rounds=[pair(e,d,yy) for e,d,yy in zip(np.split(equal,4),np.split(dyn,4),np.split(y,4))]
    h0=hit(table[:,:3],y).sum(0)
    details=dict(stats=stats,rounds=rounds,rate_hits=h0.tolist(),locked=int(wide.sum()),
        weight_min=w.min(0).round(6).tolist(),weight_max=w.max(0).round(6).tolist(),
        mean_max_score_change_pp=round(float(100*change.mean()),8),
        identical_state_winners=int(((table[:,0]==table[:,1])&(table[:,1]==table[:,2])).sum()),
        hindsight_grid=dict(size=len(grid),static=int(h.sum(0).max()),by_round=h.max(1).tolist(),adaptive=int(h.max(1).sum())))
    return details,equal,dyn,new

def study(path):
    b.verify_clock(path);x,y,_=b.load414(path);v,c,labels=b.old.collect(path)
    need(np.array_equal(y[np.arange(len(y))%615>=465],labels),'calendar')
    a,af,ad,an=allocate(x,y,True);z,zf,zd,zn=unroll(v,c,labels,True)
    for arm,f,d,n in [(a,af,ad,an),(z,zf,zd,zn)]:
        arm['slices']=partition(f,d,labels,v)
        arm['intervention']=partition(f,n,labels,v)
    repl=y.copy();mask=np.arange(len(y))%615>=465;repl[mask]=(repl[mask]+1)%10
    _,*rev=allocate(x,repl,True)
    need(all(np.array_equal(u,t) for u,t in zip([af,ad,an],rev)),'quota time')
    yy=labels.copy();yy[300:]=(yy[300:]+1)%10
    _,*rev=unroll(v,c,yy,True)
    need(all(np.array_equal(u[:301],t[:301]) for u,t in zip([zf,zd,zn],rev)),'router time')
    _,ta=b.study(x,y)
    need(np.array_equal(ta[:,2,:].ravel(),af) and np.array_equal(ta[:,3,:].ravel(),ad),'breed trace')
    # Slice coincidence does not mean pre-outcome complementarity.
    base=(af!=ad);op=(zf!=zd)
    sign=hit(np.column_stack([af,ad,zf,zd]),labels)
    common=dict(both_changed=int((base&op).sum()),both_effect=int(((sign[:,0]!=sign[:,1])&(sign[:,2]!=sign[:,3])).sum()))
    need(a['hindsight']['range']==[180,185] and a['hindsight']['distinct_policies']==6 and
         a['slices']['common']['net']==-z['slices']['common']['net']==3 and
         a['slices']['all']['net']==z['slices']['all']['net']==0,'paired')
    return dict(overlap=common,controls=bench(v,c),scope='DEV_414_ONLY',promotions=0,checked=True,suffix=True,quota=a,router=z)

def bench(v,c):
    out={}
    for case,p,drift in [('null',0.,False),('weak',.1,False),('strong',.3,False),('flip',.3,True)]:
        rows={}
        for i in range(12):
            generated=b.plant(i,p,drift)
            sim,_=r.control(v,c,case,i)
            for label,stats in [('quota',allocate(*generated)),('router',unroll(v,c,sim))]:
                bank=rows.setdefault(label,{})
                for k,counts in stats.items():
                    bank.setdefault(k,Counter()).update(counts)
        out[case]=rows
    for family,reference in [('quota',[21,9,-1,-11]),('router',[-8,15,-1,19])]:
        need([t[family]['recurse']['net'] for t in out.values()]==reference,'controls')
    return out

if __name__=='__main__':
    out=study(sys.argv[1]);print(json.dumps(out,sort_keys=True,indent=2,allow_nan=False))
