"""Joint-error laboratory. No live write, no per-draw export. Reports development diagnostics only."""
import selector31 as old
import rescue32 as geometry
from grammar31 import verify_clock,load414,hit,need
import numpy as np
from collections import Counter
import json,sys

BITS=old.BITS
ARMS=('solo','cover','residual','recurse')
OPS=('switch','novel','veto','move')
REPS=12

def predicates(x):
    # The identity of a token should not matter, except through equality and its position.
    b=np.argmax(x[:,12]==x[:,13,:1],axis=1)<5
    c=np.argmax(x[:,14]==x[:,15,1:2],axis=1)<5
    d=np.argmax(x[:,16]==x[:,17,2:3],axis=1)<5
    return np.column_stack([np.ones(len(b),bool),b^c,~(b^c),b,~b,c,~c,d])

def roots(x):
    n=len(x);a=[];site=np.arange(10)[None,:]
    eye=np.eye(10,dtype=int)
    # Lexicographic tie break by the order of the most recent row, never the numeric ID.
    inv=np.argsort(x[:,0],axis=1)[:,None,:]
    for lag in (6,12):
        v=x[:,:lag]
        freq=eye[v].sum(1)
        # Nearest historical contexts are matched by site agreement, then their one-step outcomes vote.
        sim=(v[:,1:]==v[:,:1]).sum(2)
        vote=(eye[v[:,:-1]]*(sim+1)[:,:,None,None]**2).sum(1)
        # Penalize a long path on the site axis; score is specific to each possible destination.
        loc=np.argsort(v,axis=2)
        travel=np.abs(np.diff(loc,axis=1)).sum(1)
        quiet=-travel[:,None,:]-np.abs(loc[:,0,None,:]-site[:,:,None])
        for score in (freq,-freq,vote,quiet):
            rank=np.argsort(11*score-inv,axis=2)[:,:,-3:]
            a.append((site<<10)|(1<<rank).sum(2))
    out=np.hstack(a)
    need((BITS[out & 1023]==3).all(),'root K')
    return out

def expect(a,b):
    # Exact numerator out of 63 of P(B wins | A misses) for two frozen K3 proposals.
    same=(a>>10)==(b>>10);r=BITS[(a&b)&1023]
    return np.where(same,9*(3-r),18+r)

def choose(z,y,mode):
    need(len(z)==len(y)==240,'training')
    h=hit(z,y);rank=h.sum(0)
    root=int(rank.argmax());others=[]
    base=z[:,root:root+1]
    miss=1-h[:,root:root+1]
    excess=(miss*(63*h-expect(base,z))).sum(0)
    for _ in range(4):
        if mode=='solo':score=rank.copy()
        elif mode=='cover':score=(h*(1-h[:,[root]+others].max(1))[:,None]).sum(0)
        else:score=excess.copy()
        score[[root]+others]=-10**9
        others.append(int(score.argmax()))
    return [root]+others

def cross(x,z,ids):
    first=z[:,ids[:1]];other=z[:,ids[1:]]
    l=first&1023;r=other&1023
    # Rank by age-zero token order. Fill only outside both parents when replacing all shared atoms.
    raw=x[:,0,None,:]
    bits=1<<raw
    outside=(bits&(l|r)[:,:,None])==0
    only=((bits&r[:,:,None])!=0)&((bits&l[:,:,None])==0)
    agree=((bits&r[:,:,None])!=0)&((bits&l[:,:,None])!=0)
    # 1 incoming token from B replaces the last A token unless the two masks coincide.
    newest=(bits*only*(np.cumsum(only,axis=2)==1)).sum(2)
    least=(bits*((bits&l[:,:,None])!=0)*(np.cumsum((bits&l[:,:,None])!=0,axis=2)==3)).sum(2)
    novel=(first&~1023)|np.where(newest==0,l,(l^least)|newest)
    veto=(first&~1023)|(l&~r)|(bits*outside*(np.cumsum(outside,axis=2)<=agree.sum(2,keepdims=True))).sum(2)
    move=(other&~1023)|l
    v=np.stack([other,novel,veto,move],axis=2)
    need((BITS[v&1023]==3).all(),'crossover K')
    return first[:,0],v

def evaluate(x,z,g,y,mode,credit):
    fixed=np.array([0,1])
    ids=choose(z[:240],y[:240],mode)
    a,v=cross(x,z,ids)
    # Three common predicates for each operator. The same 2 extra operator blocks are replaced in each arm.
    extra=np.sort(np.argsort(-credit,kind='stable')[:2]) if mode=='recurse' else fixed
    bank=np.zeros((4,8),bool);bank[:,:3]=True;bank[extra,3:]=True
    op,gate=np.where(bank)
    choices=np.where(g[:,None,gate],v[:,:,op],a[:,None,None]).reshape(len(g),-1)
    need(choices.shape==(615,88),'budget')
    code=np.tile(op,4)
    # Selection cannot use the final 95 development draws or review outcomes.
    select=hit(choices[240:370],y[240:370]).sum(0)
    best=int(select.argmax())
    judge=hit(choices[370:465],y[370:465]).sum(0)
    parent=int(hit(a[370:465,None],y[370:465]).sum())
    change=np.array([judge[np.where(code==j)[0][select[code==j].argmax()]]-parent for j in range(4)])
    accept=bool(judge[best]>parent and judge[best]>.30*95)
    trial=choices[:,best]
    out=trial if accept else a
    offers=np.column_stack([z[:,ids],choices])
    return dict(parent=a,out=out,trial=trial,offers=offers,credit=.5*credit+change,accepted=accept,
                extra=extra,ids=ids,distinct=len(set(tuple(i) for i in choices[:370].T)))

def compare(a,b,y):
    h=hit(a[:,None],y)[:,0];k=hit(b[:,None],y)[:,0]
    return Counter(changed=int((a!=b).sum()),won=int((k>h).sum()),lost=int((k<h).sum()),net=int(k.sum()-h.sum()))

def study(x,y,prior=None):
    a=roots(x);g=predicates(x);bank={k:np.zeros(4) for k in ARMS}
    stats={k:Counter() for k in ARMS};pairs={};history=[];traces=[]
    for u in range(4):
        s=slice(u*615,u*615+615)
        z=a[s];h=y[s];gs=g[s]
        # The ranking and recursive updater have no access to review labels.
        stage={k:evaluate(x[s],z,gs,h[:465],k,bank[k]) for k in ARMS}
        out={};row={}
        root=stage['solo']['parent'][465:]
        for k in ARMS:
            b=stage[k];bank[k]=b['credit']
            need((b['parent'][465:]==root).all(),'paired root')
            out[k]=b['out'][465:]
            r=Counter(rows=150,train_parent_coverage=int(hit(z[:240,b['ids']],h[:240]).max(1).sum()),
                      review_parent_coverage=int(hit(z[465:,b['ids']],h[465:]).max(1).sum()),
                      train_gate_hits=int(hit(b['out'][:465,None],h[:465]).sum()),
                      accepted=int(b['accepted']),distinct_sum=b['distinct'],
                      parent_hits=int(hit(root[:,None],h[465:]).sum()),
                      trial_hits=int(hit(b['trial'][465:,None],h[465:]).sum()),
                      hits=int(hit(out[k][:,None],h[465:]).sum()))
            if prior is not None:
                oldhits=hit(prior[150*u:150*u+150],h[465:])
                miss=oldhits[:,:2].max(1)==0
                nooffer=oldhits.max(1)==0
                action_hit=hit(out[k][:,None],h[465:])[:,0]
                b5=hit(z[465:,b['ids']],h[465:]).max(1)
                bh=hit(b['offers'][465:],h[465:]).max(1)
                r.update(dict(old_joint_misses=int(miss.sum()),seven_misses=int(nooffer.sum()),
                    parent_set_rescue432=int(b5[miss].sum()),any_rescue432=int(bh[miss].sum()),
                    any_rescue97=int(bh[nooffer].sum()),actual_rescue432=int(action_hit[miss].sum()),
                    actual_rescue97=int(action_hit[nooffer].sum())))
                pairs.setdefault('old_to_'+k,Counter()).update(compare(prior[150*u:150*u+150,1],out[k],h[465:]))
            stats[k].update(r)
            row[k]=dict(hits=r['hits'],accepted=r['accepted'],extra=b['extra'].tolist())
        out['parent']=root
        for l,r in [('solo','cover'),('solo','residual'),('residual','recurse'),('parent','recurse')]:
            pairs.setdefault(l+'_to_'+r,Counter()).update(compare(out[l],out[r],h[465:]))
        traces.append(np.stack(list(out.values())))
        history.append(row)
    return dict(result=stats,paired=pairs,rounds=history),np.stack(traces)

def plant(j,p,drift):
    rng=np.random.default_rng([3207,j]);z=np.array([rng.permutation(10) for _ in range(2484)])
    coin=rng.random(2460);pick=rng.integers(3,size=2460)
    # Only the evaluator knows these source IDs. Support and gate remain inside the grammar.
    d=rng.choice(10,8,replace=False).reshape(4,2)
    if not drift:d[1:]=d[0]
    for i in np.flatnonzero(coin<p):
        t=i+24;x=z[t-24:t][::-1]
        gate=int((np.argmax(x[12]==x[13,0])<5)^(np.argmax(x[14]==x[15,1])<5))
        site=d[i//615,gate]
        count=np.bincount(x[:6,site],minlength=10)
        key=(1-2*gate)*11*count-np.argsort(x[0])
        token=np.argsort(key)[-3+pick[i]]
        j0=int(np.argmax(z[t]==token));z[t,site],z[t,j0]=z[t,j0],z[t,site]
    x=z[np.arange(24,2484)[:,None]-np.arange(1,25)]
    y=z[24:]
    g=predicates(x)[:,1].astype(int)
    ids=10*g+d[np.arange(2460)//615,g]
    actual=roots(x)[np.arange(2460),ids]
    need((hit(actual[:,None],y)[coin<p]==1).all(),'artificial signal')
    return x,y

def conditional(prior,labels,actions):
    # Uniform permutation reference conditional on the same prior ballot(s) having missed.
    result={};masks=geometry.blocked(prior);h=hit(prior,labels)
    for count in (2,7):
        common=h[:,:count].max(1)==0
        oldmask=np.bitwise_or.reduce(masks[common,:count],axis=1)
        den=geometry.permanent(oldmask)
        need((den>0).all(),'observable common failure')
        table={}
        for j,name in enumerate(ARMS):
            votes=actions[:,j,:].ravel()[common,None]
            mask=geometry.blocked(votes)[:,0]
            num=geometry.permanent(oldmask|mask)
            need((num<=den).all(),'geometry')
            truth=hit(votes,labels[common])[:,0]
            table[name]=geometry.pair(truth,1-num/den)
        result[str(count)]=table
    return result

def main(path):
    verify_clock(path);x,y,_=load414(path)
    prior,_,labels=old.collect(path)
    need(np.array_equal(y[np.arange(len(y))%615>=465],labels),'review alignment')
    history,a=study(x,y,prior)
    lift=conditional(prior,labels,a)
    for arm in ARMS:
        need(lift['2'][arm]['observed']==history['result'][arm]['actual_rescue432'] and
             lift['7'][arm]['observed']==history['result'][arm]['actual_rescue97'],'paired rescue')
    alt=y.copy();mask=np.arange(len(y))%615>=465
    alt[mask]=(alt[mask]+1)%10
    _,b=study(x,alt)
    need(np.array_equal(a,b),'review leak')
    # Equivariance check by renaming all tokens, aligning masks back after scoring.
    key=np.array([4,6,2,7,0,9,8,5,3,1])
    _,r=study(key[x],key[y])
    conv=np.array([sum(1<<int(key[j]) for j in range(10) if v&(1<<j)) for v in range(1024)])
    need(np.array_equal((a&~1023)|conv[a&1023],r),'token rename')
    controls={}
    for ca,p,drift in [('null',0.,False),('weak',.10,False),('strong',.30,False),('redraw',.30,True)]:
        scores={k:Counter() for k in ARMS};cmp={};net=[]
        for j in range(REPS):
            out,_=study(*plant(j,p,drift))
            for k,v in out['result'].items():scores[k].update(v)
            for k,v in out['paired'].items():cmp.setdefault(k,Counter()).update(v)
            net.append(out['paired']['residual_to_recurse']['net'])
        controls[ca]=dict(result=scores,paired=cmp,net_per_run=net)
    print(json.dumps(dict(scope='DEV_414',promotions=0,history=history,conditional=lift,reps=REPS,controls=controls,
        suffix=True,renamed=True,operators=OPS),indent=2,sort_keys=True,allow_nan=False))
if __name__=='__main__':main(sys.argv[1])
