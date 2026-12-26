"""Rev29 exact tie counterfactual. Conditional on the same outcomes and frozen programs.
Does not generate a live recommendation or test any natural win rate.
"""
import itertools
import hashlib
from pathlib import Path
import sys,json
import forge29 as f
import numpy as np

ROOT=Path(__file__).resolve().parent
ARM=('uniform','fixed','index')
ORDERS=np.asarray(list(itertools.permutations(range(10),3)),dtype=int)
def need(b,msg):
    if not b:raise ValueError(msg)
def rnd(a):
    return round(float(a),10) or 0.0

def lookups():
    # Ordered first three tokens always contain at least 3-r unpromoted tokens.
    table=np.zeros((1024,10,len(ORDERS)),dtype=bool)
    for r in range(3):
        for ids in itertools.combinations(range(10),r):
            forced=np.zeros(10,dtype=bool)
            forced[list(ids)]=True
            key=sum(1<<i for i in ids)
            extra=~forced[ORDERS]
            bits=extra & (np.cumsum(extra,1)<=3-r)
            pick=np.broadcast_to(forced,(len(ORDERS),10)).copy()
            mask,slot=np.nonzero(bits)
            pick[mask,ORDERS[mask,slot]]=True
            need((pick.sum(1)==3).all(),'K3')
            need(np.allclose(pick.mean(0),np.where(forced,1.,(3-r)/(10-r))),'analytic identity')
            table[key]=pick.T
    return table

def refit(past,y,tape,arm):
    if arm=='uniform':return [],''
    inputs=list(tape)
    if arm=='index':inputs[2],_=f.retrieve(past[:240],y[:240],tape[2])
    plan,_=f.schedule(arm,{},inputs)
    program,_=f.choose(plan,{},past,y)
    return program,f.digest(plan)

def replay(x,y,p,ties,table):
    n=len(x)
    rr=np.arange(n)
    site,pick,q=f.act(p,x,ties)
    hit=(pick==y[rr,site,None]).any(1)
    forced=np.zeros((n,10,10),dtype=bool)
    weight=sum(w for _,w in p)
    full=np.full((n,10,10),.1*(1-weight))
    for op,w in p:
        v=f.eval_one(x,op)
        forced[rr[:,None],np.arange(10),v]=True
        full[rr[:,None],np.arange(10),v]+=w
    top=np.sort(full,2)[:,:,-1:-4:-1].sum(2)
    need(len(p)<=2 and np.allclose(top,.3+.7*weight) and (top==top[0,0]).all(),'nonconstant top mass')
    need(np.array_equal(site,ties[0][:,0]) and (q==q[0]).all() and np.allclose(q,top[0,0]),'site')
    hot=forced[rr,site]
    core=hot[rr,y[rr,site]]
    need((hot[rr[:,None],pick].sum(1)==hot.sum(1)).all() and np.all(hit>=core),'protected token')
    r=forced.sum(2)
    m=forced[rr[:,None],np.arange(10),y]
    conditional=np.where(m,1.,(3-r)/(10-r))
    all_hits=table[forced@(1<<np.arange(10)),y]
    need(np.allclose(all_hits.mean(2),conditional),'enumeration')
    slots=int(hot.sum())
    return dict(model=f.digest(p),action_digest=f.digest(np.column_stack((site,np.sort(pick))).tolist()),
        site=site,action=np.sort(pick),hit=hit,core=core,r=hot.sum(1),slots=slots,weight=weight,
        q=q[0],hits=all_hits,tie=conditional.mean(1),token=conditional[rr,site])

def count_summary(records):
    n=sum(len(t['hit']) for t in records)
    observed=sum(int(t['hit'].sum()) for t in records)
    base=.3*n
    token=sum(float(t['token'].sum()) for t in records)
    avg=sum(float(t['tie'].sum()) for t in records)
    counts={}
    for r in range(3):
        size=sum(int((t['r']==r).sum()) for t in records)
        core=sum(int((t['core']&(t['r']==r)).sum()) for t in records)
        filled=sum(int((t['hit']&~t['core']&(t['r']==r)).sum()) for t in records)
        counts[str(r)]=dict(n=size,core_hits=core,other_hits=filled)
    need(sum(t['core_hits']+t['other_hits'] for t in counts.values())==observed,'counts')
    return dict(n=n,actual=observed,slots_promoted=sum(t['slots'] for t in records),
       site_and_token_mean=rnd(avg),rate_tie_averaged=rnd(avg/n),site_fixed_mean=rnd(token),
       contribution_hits=dict(promoted_over_uniform=rnd(avg-base),site_order=rnd(token-avg),
                              token_order=rnd(observed-token)),by_number_promoted=counts)

def dist_summary(z,origin,observed):
    need(np.isclose(z.sum(),1),'dist')
    z=z/z.sum()
    values=np.arange(len(z))-origin
    mu=float(values@z)
    sd=np.sqrt(float(((values-mu)**2)@z))
    quantiles=values[np.searchsorted(z.cumsum(),[.025,.5,.975])].tolist()
    return dict(observed=observed,mean=rnd(mu),sd=rnd(sd),quantiles=quantiles,
                chance_ge_observed=rnd(sum(z[values>=observed])),chance_positive=rnd(sum(z[values>0])))
def distribution(rows):
    z=np.ones(1)
    for t in rows:
        for p in t['tie']:
            z=np.convolve(z,[1-p,p])
    return dist_summary(z,0,sum(int(t['hit'].sum()) for t in rows))

def pair(left,right):
    z=np.ones(1);delta=gain=loss=changed=0;cycles=[]
    for a,b in zip(left,right):
        need(np.array_equal(a['site'],b['site']),'distinct sites')
        counts=[int((a['action']!=b['action']).any(1).sum()),int((a['hit']&~b['hit']).sum()),
                int((b['hit']&~a['hit']).sum())]
        changed+=counts[0];gain+=counts[1];loss+=counts[2]
        # Two arms consume the same site and the same token ordering, not independent draws.
        plus=(a['hits']&~b['hits']).mean((1,2))
        minus=(b['hits']&~a['hits']).mean((1,2))
        need(np.allclose(plus-minus,a['tie']-b['tie']),'paired means')
        for u,v in zip(plus,minus):z=np.convolve(z,[v,1-u-v,u])
        cycles.append(dict(changed=counts[0],gained=counts[1],lost=counts[2],mean_net=rnd((plus-minus).sum())))
    delta=gain-loss
    return dict(changed=changed,gained=gain,lost=loss,by_generation=cycles,
                conditional_net=dist_summary(z,(len(z)-1)//2,delta))

def controls():
    # The small counterexamples below contain no historical inputs.
    rows=np.arange(10)
    def synth(weights,overlap):
        prob=np.full((10,10),.1*(1-sum(weights)))
        for k,w in enumerate(weights):
            perm=(rows+k)%10
            if k==3 and overlap is not None:
                j=(overlap-k)%10
                perm[[overlap,j]]=perm[[j,overlap]]
            prob[rows,perm]+=w
        need(np.allclose(prob.sum(0),1.) and np.allclose(prob.sum(1),1.),'marginals')
        return prob
    def mass(q):return np.sort(q,1)[:,-3:].sum(1)
    a,b=[synth(w,None) for w in ((.006,.004),(.060,.040))]
    need(not np.allclose(a,b) and np.array_equal(np.argsort(a,axis=1,kind='stable'),
        np.argsort(b,axis=1,kind='stable')) and np.all(mass(a)<.34) and np.all(mass(b)>.34),'rescale')
    weights=(.04,.03,.02,.01)
    c=mass(synth(weights,None))
    d,e=[mass(synth(weights,key)) for key in (0,1)]
    need(np.allclose(c,.36) and np.allclose(d[1:],.36) and np.isclose(d[0],.37)
        and d.argmax()==0 and e.argmax()==1 and np.allclose(np.roll(d,1),e),'position control')
    return dict(rescaled_mass=[rnd(mass(q)[0]) for q in (a,b)],rescaled_order_same=True,
                four_disjoint_spread=rnd(np.ptp(c)),single_overlap_spread=rnd(np.ptp(d)),
                shifted_overlap_changes_argmax=True)

def main(fn):
    for ext,pin in (('py','19a52c5af63362f53c6ffbab6a2aeef9c45ac610463405e82e381e7ea4ddeae0'),
                    ('json','38c0df4f1c6c5cf4a10de3c2b7a55f7e5ffa0c6b2f3df19e0998271c631f913e')):
        need(hashlib.sha256((ROOT/('forge29.'+ext)).read_bytes()).hexdigest()==pin,'baseline')
    base=json.loads((ROOT/'forge29.json').read_bytes())
    x,y,_=f.load414(fn)
    need(f.verify_clock(fn)==base['clock_min_ms'],'clock')
    need(f.run(x,y,None,0)==base['chain'],'seven-arm replay')
    table=lookups()
    runs={arm:[] for arm in ARM}
    for e in range(4):
        b=615*e;t=b+465;end=b+615
        rng=np.random.default_rng(np.random.SeedSequence([2940,0,e]))
        tape=[rng.permutation(len(pool)) for pool in f.POOL]
        ties=[np.argsort(rng.random((150,10)),axis=1) for _ in range(2)]
        for arm in ARM:
            p,plan=refit(x[b:t],y[b:t],tape,arm)
            r=replay(x[t:end],y[t:end],p,ties,table)
            if arm!='uniform':
                old=base['chain'][e][arm]
                need(old['model']==r['model'] and old['plan']==plan and old['action_digest']==r['action_digest']
                     and old['hits']==int(r['hit'].sum()) and old['act']==0 and r['q']<.34,'action mismatch')
            runs[arm].append(r)
    d={}
    for arm,records in runs.items():
        d[arm]=dict(total=count_summary(records),tie_distribution=distribution(records),
                    generations=[dict(weight=rnd(t['weight']),mass=rnd(t['q']),**count_summary([t])) for t in records])
    pairs={'index_vs_fixed':pair(runs['index'],runs['fixed']),
           'index_vs_uniform':pair(runs['index'],runs['uniform']),
           'fixed_vs_uniform':pair(runs['fixed'],runs['uniform'])}
    out=dict(scope='DEV_FROZEN_LABELS_CONDITIONAL_ON_UNIFORM_TIE_ORDERS_ONLY',targets=600,positions=10,
             ordered_token_prefixes=len(ORDERS),tie_positions_all_targets=10,distinct_mass_per_window=1,
             min_weight_for_34=rnd(.04/.7),synthetic_controls=controls(),arms=d,pairs=pairs)
    print(json.dumps(out,indent=2))
if __name__=='__main__':main(sys.argv[1])
