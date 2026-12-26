"""Direct, single-position K3 action grammar. DEV only. No issue-level data exported."""
from forge29 import load414, verify_clock, need
from collections import Counter
import json, sys
import numpy as np

FAMILIES = ('neighborhood', 'backlink', 'motion', 'reroute')
ARMS = ('parent', 'graft', 'add', 'joint', 'combined')
BLOCKS, ANCHORS, REPS = 6, 10, 16
EVEN = np.array([1., -1., -1., 1.])
FIRST, SECOND = np.array([1., -1., 1., -1.]), np.array([1., 1., -1., -1.])


def take(a,k):
    return np.take_along_axis(a,k,axis=1)


def atoms(x):
    # t x lag x (physical site -> token). Nuisance token names must not matter.
    n=len(x);p=np.broadcast_to(np.arange(10),(n,10))
    rev=x.argsort(axis=2)
    def route(i,j):
        return take(rev[:,i],x[:,j])
    cell=(route(18,19)[:,0]<5).astype(int)+2*(route(20,21)[:,1]<5)
    def make(d,t,index,offset):
        mask=sum(1<<take(t,(index+k)%10) for k in offset)
        return (d<<10)+mask
    blocks=[]
    for a in range(0,18,3):
        b=a+1;c=b+1
        z=route(b,a)
        blocks.append(np.stack([
            make(p,x[:,a],p,(-1,0,1)),
            make(z,x[:,c],p,(-1,0,1)),
            make((2*p-z)%10,x[:,a],p,(0,2,4)),
            make(route(c,b),x[:,b],route(c,a),(-3,0,3))
        ],axis=1))
    actions=np.stack(blocks,axis=1).reshape(n,-1).astype(np.int32)
    need(actions.shape==(n,240),'atom count')
    return actions,cell


def hit(a,y):
    ix=np.arange(len(y))[:,None]
    return (((a & 1023)>>y[ix,a>>10]) & 1).astype(np.int16)


def direct(a,cell,u,v,op):
    left,right=a[:,u],a[:,v]
    if op in ('graft','combined'):
        right=(left & ~1023)|(right & 1023)
    return left,right


def fit(a,cell,y,local=False):
    need(len(a)==len(cell)==len(y)==240,'fit segment')
    marks=hit(a,y)
    matches=marks.sum(0)
    if local:
        # Same seat count, six comparisons per parent. A follow-up exploratory intervention.
        halves=np.array([s*sign[cell]>0 for sign in [FIRST,SECOND,EVEN] for s in [-1,1]])
        n=halves.sum(1)[:,None]
        need(n.min()>0,'empty half')
        matches=((halves.astype(float)@marks-.30*n)/np.sqrt(n)).max(0)
    elite=10*np.arange(24)+matches.reshape(24,10).argmax(1)
    edges=[(elite[i],elite[i//4*4+j]) for i in range(24) for j in range(4) if i%4!=j]
    u,v=np.array(edges).T
    counts=np.bincount(cell,minlength=4)
    need(counts.min()>0,'empty partition')
    def score(op):
        left,right=direct(a,cell,u,v,op)
        delta=hit(left,y)-hit(right,y)
        return np.array([delta[cell==s].sum(0)/(counts[s]+24) for s in range(4)])
    joint=score('joint')
    # Orthogonal projection under equal cell weights. All signs are fixed on TRAIN.
    interaction=EVEN[:,None]*((EVEN@joint)/4)
    masks={'joint':joint, 'add':joint-interaction, 'combined':score('combined')}
    for name,sign in [('first',FIRST),('second',SECOND)]:
        masks[name]=joint.mean(0)+sign[:,None]*((sign@joint)/4)
    return dict(elite=elite,u=u,v=v,masks={k:s>=-1.e-12 for k,s in masks.items()},
                min_support=int(counts.min()))


def produce(a,cell,model):
    u,v=model['u'],model['v']
    left,right=direct(a,cell,u,v,'joint')
    graft=direct(a,cell,u,v,'graft')[1]
    result={'parent':a[:,model['elite']],'graft':graft,'left':left,'right':right}
    for op,m in model['masks'].items():
        result[op]=np.where(m[cell],left,graft if op=='combined' else right)
    return result


def choose(p,y):
    need(len(y)==130,'selection segment')
    return {k:int(hit(p[k],y).sum(0).argmax()) for k in ARMS}


def report(a,y):
    return int(hit(a[:,None],y).sum())


def diff(a,b,y):
    delta=hit(b[:,None],y)-hit(a[:,None],y)
    need(not np.any((delta[:,0]!=0)&(a==b)),'action')
    return dict(change=int((a!=b).sum()),site=int(((a>>10)!=(b>>10)).sum()),
                won=int((delta>0).sum()),lost=int((delta<0).sum()),net=int(delta.sum()))


def trace_planted(b,e,z,model,best,gate):
    # Evaluator-only diagnosis. Does not feed back to the candidate bank.
    t=b[:240];g=e[:240];y=z[:240]
    d=hit(t[:,[0]],y)[:,0]-hit(t[:,[11]],y)[:,0]
    route=np.array([d[g==s].sum()>=0 for s in range(4)])
    known=EVEN>0;rev=e[465:]
    def wins(rule):
        return report(np.where(rule[rev],b[465:,0],b[465:,11]),z[465:])
    retained={0,11}<=set(model['elite'])
    exact=[]
    for i,(u,v) in enumerate(zip(model['u'],model['v'])):
        if {u,v}=={0,11} and (model['masks']['joint'][:,i]==(known if u==0 else ~known)).all():
            exact.append(i)
    selected=best['joint'] in exact
    return Counter(rounds=1,retained=int(retained),reconstructed=int(bool(exact)),selected=int(selected),
                   passed=int(selected and gate),known_pair_fitted_gate= wins(route),known_pair_known_gate=wins(known))


def tournament(x,y,probe=None,diagnose=False,local=False):
    a,c=atoms(x)
    rows=[];all_votes=[];totals=Counter();effects={};fate=Counter()
    for j in range(4):
        loc=j*615
        b,e,z=a[loc:loc+615],c[loc:loc+615],y[loc:loc+615]
        model=fit(b[:240],e[:240],z[:240],local)
        best=choose(produce(b[240:370],e[240:370],model),z[240:370])
        def picked(part):
            actions=produce(b[part],e[part],model)
            ans={k:actions[k][:,i] for k,i in best.items()}
            for k in ('left','right','add','first','second'):
                ans['same_'+k]=actions[k][:,best['joint']]
            ans['on_add_pair_joint']=actions['joint'][:,best['add']]
            # Incremental, additional ablations of the recombined family.
            for k in ('left','graft'):
                ans['comb_'+k]=actions[k][:,best['combined']]
            return ans
        # Before seeing any review labels, require a strict win in JUDGE.
        judges={k:report(v,z[370:465]) for k,v in picked(slice(370,465)).items()}
        gate=judges['joint']>max(.3*95,judges['same_left'],judges['same_right'],judges['same_add'])
        awarded=picked(slice(465,615))
        if probe is not None:
            pp=produce(*probe,model)
            all_votes.append(np.column_stack([pp[k] for k in ARMS[1:]]))
        # All review labels are evaluator-only. No information enters the next round.
        review=z[465:]
        actual={k:report(v,review) for k,v in awarded.items()}
        if diagnose:fate.update(trace_planted(b,e,z,model,best,gate))
        if local:
            ref=fit(b[:240],e[:240],z[:240])
            ib=choose(produce(b[240:370],e[240:370],ref),z[240:370])['joint']
            old=produce(b[465:],e[465:],ref)['joint'][:,ib]
            effects.setdefault('global_to_local',Counter()).update(diff(old,awarded['joint'],review))
        extra={'hits_'+k:h for k,h in actual.items()}
        extra.update(rows=150,accepted=150*int(gate),accepted_hits=actual['joint']*int(gate))
        totals.update(extra)
        traces={}
        for left,right in [('parent','graft'),('parent','joint'),('parent','combined'),('add','joint'),
                           ('same_left','joint'),('same_right','joint'),('same_add','joint'),
                           ('add','on_add_pair_joint'),('on_add_pair_joint','joint'),('add','same_add'),
                           ('same_first','joint'),('same_second','joint'),
                           ('comb_left','combined'),('comb_graft','combined')]:
            key=left+'_to_'+right
            cmp=diff(awarded[left],awarded[right],review)
            effects.setdefault(key,Counter()).update(cmp)
            traces[key]=cmp
        gate_types={}
        for k in ('add','joint','combined'):
            table=model['masks'][k]
            gate_types[k]=dict(use_both=int((table.any(0)&(~table).any(0)).sum()),
                               selected_leaves_left=int(table[:,best[k]].sum()))
        rows.append(dict(round=j+1,min_support=model['min_support'],gates=gate_types,
                         judged=judges,review=extra,paired=traces))
    # Two by two factorial contrast. Interaction is retained, not attributed to either factor alone.
    aa,aj,ja,jj=(totals['hits_'+name] for name in ('add','on_add_pair_joint','same_add','joint'))
    need(sum([ja-aa,aj-aa,jj-ja-aj+aa])==jj-aa,'factorial')
    ret=dict(totals=totals,paired=effects,
             factorial=dict(pair=ja-aa,gate=aj-aa,interaction=jj-ja-aj+aa,all=jj-aa))
    if diagnose:ret['fate']=fate
    if probe is not None:
        ret.update(rounds=rows,flow=funnel(probe[0],all_votes))
    return ret


def funnel(base,blocks):
    # Exact and ordered >=95%-similarity accounting on independent synthetic inputs only.
    arrays=[base]+blocks
    all_rows=np.column_stack(arrays).T
    need(len(all_rows)==240+4*288 and all_rows.shape[1]==500,'behavior audit')
    need(np.all((all_rows>>10)<10) and np.all(np.array([int(m).bit_count() for m in range(1024)])[all_rows&1023]==3),'K3')
    reps=[];seen=set();idx=0;counts=[]
    for block in arrays:
        old=len(reps);prev=len(seen)
        for _ in range(block.shape[1]):
            key=all_rows[idx].tobytes()
            if key not in seen:
                seen.add(key)
                if not reps or not np.any((all_rows[reps]==all_rows[idx]).sum(1)>=475):
                    reps.append(idx)
            idx+=1
        counts.append(dict(added=block.shape[1],exact_new=len(seen)-prev,far_new=len(reps)-old))
    return dict(parent_evaluations=240*4,retained_parent_slots=24*4,child_evaluations=288*4,
                evaluation_slots=4*(240+288),executable=4*(240+288),
                panel_size=500,distinct_actions=len(seen),representatives=len(reps),additions=counts)


def planted(seed,prob):
    # Two known action families selected by the parity of two remote graph predicates.
    rng=np.random.default_rng([3111,seed])
    z=np.array([rng.permutation(10) for _ in range(2484)])
    coins=rng.random(2460);choice=rng.integers(3,size=2460)
    hidden=[]
    for i in range(2460):
        t=i+24
        u=np.argmax(z[t-19]==z[t-20,0])<5
        v=np.argmax(z[t-21]==z[t-22,1])<5
        if bool(u)==bool(v):
            d=0;s=z[t-1,[9,0,1]]
        else:
            d=int(np.argmax(z[t-2]==z[t-1,1]));s=z[t-3,[0,1,2]]
        hidden.append((d<<10)+sum(1<<s))
        if coins[i]<prob:
            p=int(np.argmax(z[t]==s[choice[i]]))
            z[t,d],z[t,p]=z[t,p],z[t,d]
    x=z[np.arange(24,2484)[:,None]-np.arange(1,25)]
    y=z[24:]
    a,c=atoms(x)
    need((np.where((c==0)|(c==3),a[:,0],a[:,11])==hidden).all(),'hidden mechanism')
    need((np.sort(y,axis=1)==np.arange(10)).all(),'draws')
    return x,y


def controls(local=False):
    controls={}
    for case,prob in [('null',0.),('weak',.1),('joint',.3)]:
        agg=Counter();cmp={};sign=[];fate=Counter()
        for j in range(REPS):
            x,y=planted(j,prob);out=tournament(x,y,diagnose=True,local=local)
            fate.update(out['fate'])
            agg.update(out['totals'])
            for key,v in out['paired'].items():
                cmp.setdefault(key,Counter()).update(v)
            sign.append(out['paired']['same_add_to_joint']['net'])
        controls[case]=dict(plant=prob,panels=REPS,totals=agg,paired=cmp,fate=fate,
                            vs_same_add_wtl=[sum(np.sign(val)==k for val in sign) for k in [1,0,-1]])
    return controls


def main(path):
    ms=verify_clock(path);x,y,_=load414(path)
    rng=np.random.default_rng(3109)
    raw=rng.random((500,24,10)).argsort(2)
    probe=atoms(raw)
    relabel=rng.permutation(10)
    anew,cnew=atoms(relabel[raw])
    a,c=probe
    remap=np.array([sum((1<<relabel[i]) for i in range(10) if (k>>i)&1) for k in range(1024)])
    need((c==cnew).all() and (anew==((a&~1023)|remap[a&1023])).all(),'equivariance')
    real=tournament(x,y,probe)
    # One and only one action per opportunity. Exact checks on all paired totals.
    for name,comp in real['paired'].items():
        left,right=name.split('_to_')
        need(comp['won']+comp['lost']<=comp['change']<=600 and comp['won']-comp['lost']==
             real['totals']['hits_'+right]-real['totals']['hits_'+left],'paired total')
    # Label intervention with X fixed, for the selection boundary only.
    b,e=atoms(x)
    def frozen(truth):
        out=[]
        for j in range(4):
            s=j*615;a=b[s:s+615];g=e[s:s+615];q=truth[s:s+615]
            model=fit(a[:240],g[:240],q[:240])
            best=choose(produce(a[240:370],g[240:370],model),q[240:370])
            pred=produce(a[465:],g[465:],model)
            out.append(np.column_stack([pred[k][:,best[k]] for k in ARMS]))
        return np.vstack(out)
    z=y.copy()
    for j in range(4):z[615*j+465:615*j+615]=(z[615*j+465:615*j+615]+1)%10
    need((frozen(z)==frozen(y)).all(),'review changed votes')
    local=dict(history=tournament(x,y,local=True),controls=controls(True))
    base=controls()
    for a,b in [(real,local['history'])]+[(base[k],local['controls'][k]) for k in base]:
        net=b['totals']['hits_joint']-a['totals']['hits_joint']
        need(net==b['paired']['global_to_local']['net'],'retention intervention')
    print(json.dumps(dict(scope='414_DEVELOPMENT_ONLY',clock_margin_ms=ms,history=real,local=local,
                          controls=base,checks=dict(equivariant=True,fixed_X=True),promotions=0),
                     sort_keys=True,indent=2,default=int,allow_nan=False))


if __name__=='__main__':
    main(sys.argv[1])
