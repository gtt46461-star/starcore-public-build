"""PIT development study, not a promotion procedure. Soft partial permutations, adaptive forgetting."""
from branch30 import *
D=np.array([0.,.5,1.])
W=np.array([.05,.10,.20])
NAMES=['reset','half','carry','flat','recent','learn']

def soft(a):
    t=np.exp(a-a.max())
    return t/t.sum()

def posterior(matches,n):
    # Uniform prior on a no-effect model (1/2) and the bank (1/2 total).
    ll=matches[...,None]*np.log1p(9*W)+(n-matches[...,None])*np.log1p(-W)
    p=soft(np.r_[np.log(ll.size),ll.ravel()])
    out=(p[1:].reshape(ll.shape)*W).sum(-1)
    need(out.sum()<=.20000000001,'prior')
    return out  # source-program x destination

def marginal(t,w):
    # Center indicator products on both axes. w.T times a set of one-hot source rows.
    r=np.arange(len(t))[:,None]
    ix=(10*r+t).ravel()
    a=np.empty((len(t),10,10))
    for d in range(10):
        a[:,d,:]=np.bincount(ix,weights=np.tile(w[:,d],len(t)),minlength=len(t)*10).reshape(len(t),10)
    q=.1+(10/9)*(a-a.mean(2,keepdims=True)-a.mean(1,keepdims=True)+a.mean((1,2),keepdims=True))
    need(q.min()>=0 and np.allclose(q.sum(2),1) and np.allclose(q.sum(1),1),'marginals')
    return q

def train(x,y,state):
    need(len(x)==len(y)==465,'train end')
    group=cond(x)
    next_state=[];bundle=[]
    for g,(past,n,meta) in enumerate(state):
        ids=np.flatnonzero(group==g)
        a=ids[ids<240];b=ids[ids>=240]
        need(len(a)>0 and len(b)>0,'empty state')
        t=tokens(x[ids])
        hits=t[:,:,None]==y[ids,None,:]
        cur=hits[:len(a)].sum(axis=0)
        h=past*D[:,None,None]+cur
        counts=n*D+len(a)
        bank=np.stack([posterior(i,j) for i,j in zip(h,counts)])
        # Held development rows, no reuse for specialist fitting. Joint permutation likelihood ratios.
        obs=hits[len(a):].reshape(len(b),-1).astype(float)
        ratio=1-bank.sum((1,2))+10*(obs@bank.reshape(3,-1).T)
        need(ratio.min()>0,'ratios')
        credit=np.log(ratio).sum(0)
        scores=.5*meta+credit
        mix=np.vstack([np.eye(3),np.ones((1,3))/3,soft(credit),soft(scores)])
        next_state.append((h,counts,scores))
        bundle.append((mix[:, :, None, None]*bank).sum(1))
    return next_state,bundle

def actions(q):
    # deterministic low-index tie key at a fixed numerical resolution
    p=np.rint(q*1e12).astype(np.int64)
    rank=np.argsort(-p,axis=2,kind='stable')[:,:,:3]
    mass=np.take_along_axis(p,rank,2).sum(2)
    d=mass.argmax(1);i=np.arange(len(q))
    k=rank[i,d];m=(1<<k).sum(1)
    edge=p[i,d];threshold=edge[i,k[:,2]]
    a=(edge>threshold[:,None]).sum(1);b=(edge==threshold[:,None]).sum(1)
    v=(mass==mass.max(1)[:,None]).sum(1)
    return (d,m,mass[i,d]/1e12,None),Counter(tied_site=int((v>1).sum()),tie34=int((a+b>3).sum()))
def estimate(q,act,y):
    d,m,s,_=act
    hit=(m>>(y[np.arange(len(y)),d]))&1
    gate=s>=.34
    # Exact marginal expectation of the hit after averaging site and boundary ties.
    p=np.rint(q*1e12).astype(np.int64);r=np.sort(p,axis=2)[:,:,7:]
    boundary=r[:,:,0];tot=r.sum(2)
    winners=tot==tot.max(1,keepdims=True)
    above=(p>boundary[:,:,None]).sum(2)
    eq=(p==boundary[:,:,None]).sum(2)
    at=np.take_along_axis(p,y[:,:,None],2)[:,:,0]
    h=(at>boundary)+(at==boundary)*((3-above)/eq)
    avg=((h*winners).sum(1)/winners.sum(1)).sum()
    return Counter(rows=len(q),hits=int(hit.sum()),act=int(gate.sum()),act_hits=int(hit[gate].sum()),
           mean_tie_hits=float(avg),sum_q=float(s.sum()),sum_sq=float(((hit-s)**2).sum()),
           brier_rows=float(((q-np.eye(10)[y])**2).sum()/10)),hit
def study(x,y):
    state=[(np.zeros((3,160,10)),np.zeros(3),np.zeros(3)) for _ in range(2)]
    tab={};rounds=[]
    for u in range(4):
        base=u*615;sl=slice(base+465,base+615)
        state,bundle=train(x[base:base+465],y[base:base+465],state)
        q=np.empty((6,150,10,10));gates=cond(x[sl])
        for g in range(2):
            ix=gates==g;t=tokens(x[sl][ix])
            for i,w in enumerate(bundle[g]):q[i,ix]=marginal(t,w)
        a={};p={};hit={}
        for name,prob in zip(NAMES,q):
            p[name],counts=actions(prob)
            a[name],hit[name]=estimate(prob,p[name],y[sl])
            a[name].update(counts)
        for name in NAMES[:-1]:
            c=compare(p[name],p['learn'],hit[name],hit['learn'])
            c['mass_changed']=int((p[name][2]!=p['learn'][2]).sum())
            a[name+'->learn']=c
        mix=[np.round(soft(s[2]),8).tolist() for s in state]
        h=digest([[v.tolist() for v in p[name][:2]] for name in NAMES])
        rounds.append({'round':u+1,'weights':mix,'actions':h,'results':tidy(a)})
        if u==0:need(not any(a[n+'->learn']['change'] for n in NAMES[:-1]),'cold match')
        if u==1:need(a['recent->learn']['change']==0,'first update')
        add(tab,a)
    return tab,rounds

def main(path):
    verify_clock(path)
    x,y,_=load414(path)
    r,h=study(x,y)
    z=y.copy()
    for u in range(4):z[u*615+465:u*615+615]=(z[u*615+465:u*615+615]+1)%10
    _,hz=study(x,z)
    need(all(a['weights']==b['weights'] and a['actions']==b['actions'] for a,b in zip(h,hz)),'review changed actions')
    rng=np.random.default_rng(300)
    t=tokens(x[:1])
    w=np.zeros((160,10));q=.1
    for i in range(20):
        col,d=int(rng.integers(160)),int(rng.integers(10));w[col,d]+=.01
        q=q+matrix(d,t[0,col],.01)-.1
    need(np.allclose(marginal(t,w)[0],q),'slow mixture')
    ans=dict(scope='414_DEV',history=tidy(r),rounds=h,panels=PANELS,simulation={},promotions=0,
             review_fixed_X_pass=True,reference_pass=True)
    for case in CASES:
        total={};pairs=[]
        for j in range(PANELS):
            x,y,_=synthetic(case,j)
            one,_=study(x,y)
            add(total,one);pairs.append(one['learn']['hits']-one['flat']['hits'])
        ans['simulation'][case]={'total':tidy(total),'above_equal_below_flat':[sum(np.sign(w)==s for w in pairs) for s in (1,0,-1)]}
    print(json.dumps(ans,ensure_ascii=False,indent=2,allow_nan=False,default=int,sort_keys=True))
if __name__=='__main__':main(sys.argv[1])
