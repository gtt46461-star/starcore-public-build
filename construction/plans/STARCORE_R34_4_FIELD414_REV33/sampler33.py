"""Reproduce the unconditional board and diagnose calendar subsets. Development only."""
import board33 as q
from board33 import np,need
from scipy.stats import binom,hypergeom
import json,sys
I=np.arange(10)
REVIEW=np.arange(2460)%615>=465
LATER=np.arange(2460)>=465
REST=LATER&~REVIEW
PANELS=512

def batch(a,b,y):
    # a,b,y have shape (time,panels,10). The time updates remain sequential.
    n,m,_=a.shape
    gather=lambda x,j:np.take_along_axis(x,j,axis=1)
    ii=np.arange(m)[:,None,None]
    spans=np.arange(3)[None,:,None]*10
    coef=np.zeros((m,30))
    actions=np.empty((n,m),int)
    for t in range(n):
        # Each position-token pair has one matching shift among each set of ten.
        A=a[t];B=b[t];inv=A.argsort(1);second=B.argsort(1)
        third=gather(inv,gather(B,inv))
        ranks=np.stack([inv,second,third],axis=1)
        weights=q.prob(coef)
        marginal=sum(weights[ii,10*j+(ranks[:,j,None,:]-I[None,:,None])%10] for j in range(3))
        raw=np.rint(marginal*1.e12).astype(np.int64)
        place=np.partition(raw,7,axis=2)[:,:,7:].sum(2).argmax(1)
        order=raw[np.arange(m),place]*11-inv
        top=np.argsort(-order,axis=1)[:,:3]
        actions[t]=(place<<10)|(1<<top).sum(1)
        # Reveal. Use each true position's three offsets, never the rest of the current permutation in the forecast.
        ids=spans+(ranks[ii, np.arange(3)[None,:,None],y[t,:,None,:]]-I)%10
        mass=weights[ii,ids].sum(1)
        grad=np.bincount((ids+30*ii).ravel(),np.broadcast_to(1/mass[:,None,:],ids.shape).ravel(),minlength=30*m).reshape(m,30)
        coef-=.14*weights*(1-grad/10)
    return actions

def wins(tickets,y):
    return ((tickets&1023)>>np.take_along_axis(y,(tickets>>10)[:,:,None],axis=2)[:,:,0])&1

def cyclic(h):
    # Rotate the fixed four-window mask through all 1,995 eligible targets, preserving the denominator.
    a=h[LATER]
    prefix=np.cumsum(np.vstack([np.zeros((1,h.shape[1]),int),a,a]),axis=0)
    ix=np.arange(len(a))
    result=sum(prefix[ix+i*615+150]-prefix[ix+i*615] for i in range(4))
    need(np.array_equal(result[0],h[REVIEW].sum(0)) and np.array_equal(result.sum(0),600*a.sum(0)),'shift')
    return result

def events(u,w,maximum):
    return dict(review=int((u>=209).sum()),later=int((u+w>=624).sum()),
        joint=int(((u>=209)&(u+w>=624)).sum()),
        difference=int((1395*u-600*w>=1395*209-600*415).sum()),
        some_phase=int((maximum>=209).sum()))
def closed_form():
    # Under a fixed calendar with iid uniform outcomes and a predictable valid K=3 action.
    u=np.arange(601);p=binom.pmf(u,600,.30)
    cutoff=(1395*u-(1395*209-600*415))//600
    def dec(z):return round(float(z),10)
    return dict(given_624=dec(hypergeom.sf(208,1995,624,600)),review=dec(binom.sf(208,600,.30)),later=dec(binom.sf(623,1995,.30)),
        joint=dec(np.sum(p[209:]*binom.sf(623-u[209:],1395,.30))),
        difference=dec(np.sum(p*binom.cdf(cutoff,1395,.30))))
def simulate(ids):
    result=[];verified=0
    for j in range(0,PANELS,64):
        z=np.random.default_rng([33047,j]).random((5000,64,10)).argsort(2)
        a=batch(z[ids-1],z[ids-2],z[ids])
        if j==0:
            x=z[ids[:,None]-np.arange(1,25),0]
            v,c=q.atoms(x);w=q.train(v,c,z[ids,0])[:,:1]
            original=q.select(q.margins(v,w),x[:,0].argsort(1))[0][:,0]
            need(np.array_equal(original,a[:,0]),'generated ticket trace')
            verified=len(a)
        h=wins(a,z[ids]);shift=cyclic(h)
        result.append(np.stack([h[REVIEW].sum(0),h[REST].sum(0),shift.max(0)]))
    u,w,mx=np.hstack(result)
    return dict(n=PANELS,verified=verified,counts=events(u,w,mx),
        review_total=int(u.sum()),rest_total=int(w.sum()),later_total=int((u+w).sum()),
        review_range=[int(u.min()),int(u.max())],largest_phase=int(mx.max()))
def real(x,y,clock):
    v,c=q.atoms(x);w=q.train(v,c,y)[:,:1];orig,score=q.select(q.margins(v,w),x[:,0].argsort(1))
    a=batch(x[:,0,None],x[:,1,None],y[:,None])
    need(np.array_equal(orig,a),'414 tickets')
    hits=wins(a,y[:,None]);h=hits[:,0];s=score[:,0]
    need([int(h[m].sum()) for m in (REVIEW,REST,LATER)]==[209,415,624],'board scores')
    shifts=cyclic(hits)[:,0]
    # Freeze coefficients at the start of each forward fold. Fresh permutations still update visible inputs.
    frozen=w.copy()
    for t in (465,1130,1795):frozen[t:t+665]=w[t]
    fixed=q.select(q.margins(v,frozen),x[:,0].argsort(1))[0]
    f=wins(fixed,y[:,None])[:,0]
    def summarize(m):
        take=m&(s>=.34)
        return dict(n=int(m.sum()),hits=int(h[m].sum()),raw=int(take.sum()),raw_hits=int(h[take].sum()),
                mean_mass=round(float(s[m].mean()),8),frozen=int(f[m].sum()),changed=int((a[m]!=fixed[m]).sum()),
                net=int((h[m]-f[m]).sum()),saved=int((h[m]>f[m]).sum()),lost=int((h[m]<f[m]).sum()))
    row=np.arange(len(y))
    disjoint=[summarize((row>=t)&(row<t+665)) for t in (465,1130,1795)]
    intervals=[]
    for i in range(4):
        same=(row//615)==i
        intervals.append(dict(review=summarize(same&REVIEW),other=summarize(same&REST) if i else None))
    gap=np.r_[False,np.diff(clock)>1]
    # A timeline can have missing opportunities between two otherwise individually eligible records.
    need(np.array_equal(h,q.g.hit(orig,y)[:,0]),'scoring')
    need(sum(a['net'] for a in disjoint)==int(h[LATER].sum()-f[LATER].sum()),'freezing')
    return dict(review=summarize(REVIEW),rest=summarize(REST),later=summarize(LATER),
        thirds=disjoint,rounds=intervals,
        after_gap=dict(review=summarize(REVIEW&gap),rest=summarize(REST&gap)),
        phases=dict(total=len(shifts),minimum=int(shifts.min()),maximum=int(shifts.max()),
               ge209=int((shifts>=209).sum()),median=float(np.median(shifts))))
if __name__=='__main__':
    (x,y,k),ids=q.data.calendar(sys.argv[1])
    hist=real(x,y,k)
    print(json.dumps(dict(scope='DEV_BOARD_UNCONDITIONAL',history=hist,analytic=closed_form(),
        simulated=simulate(ids),promotions=0,matching_actions=len(y)),sort_keys=True,indent=2,allow_nan=False))
