"""Bounded cross-family archive on full-position, multiscale rank trajectories. Development only."""
from family33 import REVIEW,compare,hit,selector31,need,np,rescue
import sys,json
from collections import Counter
from concurrent.futures import ProcessPoolExecutor

IDEAS=['velocity','reverse','acceleration','period','slope','compress','expand','neighbor']
OPS=['borda','veto','either','contrast']
ARMS=['speed','local','parent','fixed','mutant','archive']
H=[1,3,6]
I=np.arange(10)
S=I[None,:,None]
REPS=6

def fold(x):
    return 9-np.abs((x%18)-9)
def rank(cost,tie):
    # lower cost wins; even tie positions originate in the most recent frozen board
    order=(cost*11+tie).argsort(-1)
    return order.argsort(-1).astype(np.int16)
def basis(x):
    loc=x.argsort(-1).astype(np.int16);p=loc[:,0];tie=p[:,None,:]
    scores=[]
    for h in H:
        q=loc[:,h];r=loc[:,2*h];v=p-q
        points=loc[:,:4*h]
        w=np.arange(4*h,dtype=np.int16);d=(points*(4*h-1-2*w)[None,:,None]).sum(1)
        avg=points.sum(1)
        center=4*h*p-avg
        lo,hi=points.min(1),points.max(1)
        def cost(z):return abs(S-z[:,None,:])
        # Retain the original output coordinates on an interval, not a cyclic track.
        trial=[cost(fold(p+v)),cost(fold(p-2*v)),cost(fold(p+v+v-(q-r))),
               sum(cost(loc[:,j*h-1]) for j in (2,3,4)),
               cost(fold(p+np.sign(d)*(1+(abs(d)>4*h)))),
               abs((8*h*S)-(4*h*p+avg)[:,None,:])+(hi-lo)[:,None,:],
               cost(fold(p+np.sign(center)*((hi-lo+1)//2)))]
        # Number at site s on the latest board. Count its close historical neighbors.
        perm=x[:,0]
        anchor=np.take_along_axis(points,perm[:,None,:],axis=2)
        proximity=(abs(points[:,:,:,None]-anchor[:,:,None,:])==1).sum(1).transpose(0,2,1)
        trial.append(-proximity)
        scores.append(np.stack([rank(z,tie) for z in trial],axis=1))
    return np.stack(scores,2),tie

ROOT=tuple(range(8))
def merge(a,b,o):
    if o==0:return a+b
    if o==1:return np.maximum(a,b)
    if o==2:return np.minimum(a,b)
    return a-b

def offspring(parents,credit,op):
    # Each niche supplies the first branch. Different ideas, cyclic tie order.
    genes=[]
    for i in ROOT:
        j=max(((i+k)%8 for k in range(1,8)),key=lambda t:credit[t])
        genes.append((op[i],i,parents[j]))
    return tuple(genes)
def tickets(bank,tie,genes):
    memo={}
    def work(t):
        if type(t)==int:return bank[:,t]
        if t not in memo:
            o,l,r=t
            mixed=merge(work(l),np.roll(work(r),-1,axis=1),o)
            memo[t]=rank(mixed,tie[:,None])
        return memo[t]
    ranks=np.stack([work(t) for t in genes],axis=1)
    v=((1<<I)*(ranks<3)).sum(-1)|(I<<10)
    need(np.all(selector31.BITS[v&1023]==3),'K')
    return v.reshape(len(bank),-1).astype(np.int16)
def pick(t,y,local=False):
    need(t.shape==(615,240) and len(y)==465,'training')
    z=hit(t[:465],y)
    m=z[:240].sum(0).reshape(8,3,10)
    scale=m.sum(2).argmax(1)
    best=30*I[:8]+10*scale+m[I[:8],scale].argmax(1)
    if local:best=30*I[:8]+m.reshape(8,-1).argmax(1)
    dev=z[240:370,best].sum(0)
    judge=z[370:465,best].sum(0)
    return dict(cards=t[:,best],dev=dev,judge=judge,choice=dev.argmax(),indices=best)
def panel(x,y,trace=False,site=None):
    a,b=basis(x)
    credit=[0]*8;ops=[k%4 for k in ROOT];parents=ROOT
    fixed=offspring(ROOT,credit,ops)
    output=[];off=[];log=[]
    seen=set();calculated=set();witness=Counter()
    if trace:
        probes=np.random.default_rng(340711).random((128,24,10)).argsort(2)
        pb,pt=basis(probes)
    for j in range(4):
        i=j*615;sl=slice(i,i+615);labels=y[i:i+465]
        def produce(genes):return tickets(a[sl],b[sl],genes)
        root_t=produce(ROOT);parent=pick(root_t,labels)
        k=parent['choice'];base=parent['cards'][:,k]
        bank=offspring(parents,credit,ops)
        proposals=[fixed,offspring(ROOT,credit,ops),bank]
        loc=pick(root_t,labels,True)
        actions=[root_t[:,0],loc['cards'][:,loc['choice']],base];record={}
        if site is not None:
            for model,obj in [('pool',parent),('local',loc)]:
                ix=int(obj['indices'][3]);exact=ix==100+site
                witness[model+'_correct_scale']+=int(ix//10==10)
                witness[model+'_correct_slot']+=int(exact)
                witness[model+'_correct_final']+=int(exact and obj['choice']==3)
        # The middle ablation remembers operators and mates of the archive but removes nested branches.
        for name,genes in zip(ARMS[3:],proposals):
            t=produce(genes);candidate=pick(t,labels);l=candidate['choice']
            accepted=candidate['judge'][l]>parent['judge'][k]
            actions.append(candidate['cards'][:,l] if accepted else base)
            record[name]=dict(accepted=bool(accepted),judge_delta=int(candidate['judge'][l]-parent['judge'][k]),submitted=int(l),base=int(k))
        off.append(np.hstack([parent['cards'],candidate['cards']])[465:])
        output.append(np.stack(actions,1)[465:])
        # For each idea evaluate its own submitted child against the original idea, never against a future winner.
        gain=candidate['judge']-parent['judge']
        def depth(tree):return 0 if type(tree)==int else 1+max(depth(tree[1]),depth(tree[2]))
        if trace:
            full=np.hstack([root_t,t]);history=full[:240]
            probes=tickets(pb,pt,ROOT+bank)
            keys={v.tobytes() for v in probes.T}
            unique=len({v.tobytes() for v in history.T})
            programs=set(ROOT+bank)
            record.update(seats=full.shape[1],train_unique=unique,probe_unique=len(keys),
                probe_new=len(keys-calculated),new_expressions=len(programs-seen),
                archived=int((gain>0).sum()),max_depth=max(depth(u) for u in bank),
                structure=bank,credit=gain.tolist())
            seen.update(programs);calculated.update(keys)
        log.append(record)
        credit=[.5*c+int(g) for c,g in zip(credit,gain)]
        parents=tuple(bank[j] if gain[j]>0 else j for j in ROOT)
        ops=[(o+int(g<=0))%4 for o,g in zip(ops,gain)]
    return np.vstack(output),np.vstack(off),log if site is None else witness

def plant(seed,scenario):
    rng=np.random.default_rng([3417,seed])
    z=rng.random((2484,10)).argsort(1)
    level={'null':0,'weak':.1,'strong':.3,'in_weak':.1,'in_strong':.3}[scenario]
    lag=3 if scenario.startswith('in_') else 2
    forced=rng.random(2460)<level
    choose=rng.integers(3,size=2460)
    # One hidden site with a period template on or off the registered scale grid.
    site=int(rng.integers(10))
    for i in np.flatnonzero(forced):
        t=24+i
        r=z[t-lag*np.arange(2,5)].argsort(1)
        cost=abs(r-site).sum(0)*11+z[t-1].argsort()
        token=cost.argsort()[choose[i]]
        other=np.argmax(z[t]==token)
        z[t,site],z[t,other]=z[t,other],z[t,site]
    return z[np.arange(24,2484)[:,None]-np.arange(1,25)],z[24:],forced,site

def simulation(job):
    scenario,k=job
    x,y,forced,site=plant(k,scenario)
    matched=scenario.startswith('in_')
    a,_,diag=panel(x,y,site=site if matched else None)
    witness_points=x[:,(3 if matched else 2)*np.arange(2,5)-1].argsort(2)
    cost=abs(witness_points-site).sum(1)*11+x[:,0].argsort(1)
    known=(cost.argsort(1)[:,:3]==y[:,site,None]).any(1)
    need(known[forced].all(),'witness')
    if matched:
        # h=3 is the second scale, idea 3 is period.
        root,tie=basis(x[:40]);card=tickets(root,tie,ROOT)[:,100+site]
        need(np.array_equal(hit(card[:,None],y[:40])[:,0],known[:40]),'matched')
    return scenario,hit(a,y[REVIEW]).sum(0).tolist()+[int(known[REVIEW].sum())],diag if matched else {}
def main(path):
    x,y,_,_=selector31.roll.load(path)
    old,_,truth=selector31.collect(path)
    need(np.array_equal(y[REVIEW],truth),'clock')
    a,m,log=panel(x,y,True)
    z=y.copy();z[REVIEW]=(z[REVIEW]+7)%10
    u,v,ll=panel(x,z,True)
    need(np.array_equal(u,a) and np.array_equal(v,m) and ll==log,'suffix')
    name=np.array([9,0,4,6,3,7,8,2,1,5])
    u,v,ll=panel(name[x],name[y],True)
    remap=np.array([sum(1<<int(name[k]) for k in I if t&(1<<k)) for t in range(1024)])
    for orig,alt in ((a,u),(m,v)):
        need(np.array_equal(alt,(orig&~1023)|remap[orig&1023]),'rename')
    need(ll==log,'trace rename')
    orig=hit(old,truth)
    miss=orig[:,:2].sum(1)==0
    none=orig.sum(1)==0
    score=hit(a,truth);history={}
    for k,item in enumerate(ARMS):
        h=score[:,k]
        history[item]=dict(hits=int(h.sum()),each=h.reshape(4,150).sum(1).tolist(),rescued432=int(h[miss].sum()),
            retained168=int(h[~miss].sum()),rescued97=int(h[none].sum()))
    contrasts={}
    for k in range(len(ARMS)-1):
        cx=contrasts[ARMS[k]]=dict(all=compare(a[:,k],a[:,-1],truth),
                    common=compare(a[miss,k],a[miss,-1],truth[miss]),
                    other=compare(a[~miss,k],a[~miss,-1],truth[~miss]))
        need(cx['all']['net']==cx['common']['net']+cx['other']['net'],'net')
    ref={key:rescue(old[:,:n],truth,m,a[:,-1]) for key,n in [('two',2),('seven',7)]}
    tests={k:Counter() for k in ('null','weak','strong','in_weak','in_strong')}
    flow={k:Counter() for k in ('in_weak','in_strong')}
    with ProcessPoolExecutor(max_workers=2) as worker:
        for k,h,d in worker.map(simulation,[(k,r) for k in tests for r in range(REPS)]):
            tests[k].update(dict(zip(ARMS+['known'],h)))
            if d:flow[k].update(d)
    result=dict(arms=ARMS,retention=flow,scope='DEV_ONLY',promotions=0,ideas=IDEAS,ops=OPS,scales=H,trace=log,
        history=history,contrasts=contrasts,controls=tests,targets_per_control=600*REPS,reference=ref,
        suffix=True,renamed=True,probe_unique_total=sum(r['probe_new'] for r in log))
    print(json.dumps(result,sort_keys=True,indent=2,allow_nan=False))
if __name__=='__main__':main(sys.argv[1])
