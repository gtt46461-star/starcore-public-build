"""Controlled representation audit of the Rev32 shared selector. Development and synthetic only."""
import sys,json,itertools
from collections import Counter
from shared32 import old,need,np,encode,initial,forward,backward,replay,N,L,ETA
from math import factorial

# The same functions and seed bank as Rev32. Unused channels are zeroed before training and scoring.
def run(v,c,y,keys='CGS',extra=False):
    bank=initial()
    state=np.full((2,L),.3)
    rate=1-np.exp2(-1/np.array([12.,80.])[:,None])
    z0=[m.copy() for m in bank]
    decisions=[];predictions=[];tie=[];ties=[];pair_brier=[];gaps=[];rank=[]
    for a,cell,draw in zip(v,c,y):
        u,inv,x=encode(a,state,cell)
        if 'C' not in keys:x[:,:6]=0
        if 'G' not in keys:x[:,6:11]=0
        if 'S' not in keys:x[:,11:13]=0
        if extra:
            need(np.all(x[:,8]==0),'unused geometry')
            x[:,8]=2*((u>>5)&1)-1
        p,cache=forward(x,bank)
        q=p[:N].mean(0)
        even=p[N:].mean(0)
        selected=np.r_[p.argmax(1),q.argmax(),even.argmax(),(x[:,0]+x[:,3]).argmax(),0]
        decisions.append(u[selected]);predictions.append(p[:,inv])
        # Check equality to the untouched model, not a learned readout.
        need(np.all(forward(x,z0)[0]==.3) and selected[-1]==0,'cold')
        gaps.append((q.max()-np.sort(q)[-2])*100)
        ties.append((q==q.max()).sum()>1)
        tie.append(len(np.unique(x,axis=0))<len(u))
        # Outcome used only after decisions are immutable.
        h=((u&1023)>>draw[u>>10])&1
        pair_brier.append(np.mean((q-h)**2-(.3-h)**2))
        diff=q[h==1,None]-q[None,h==0]
        if diff.size:rank.append(np.mean((diff>0)+.5*(diff==0)))
        grad=backward(x,bank,cache,p,h)
        for k in range(3):
            stop=2*N if k==2 else N
            bank[k][:stop]-=ETA*grad[k][:stop]
        state+=rate*(h[inv]-state)
    return np.stack(decisions,axis=1),np.stack(predictions,axis=1),dict(
        tied=int(sum(ties)),aliased=int(sum(tie)),gap50_pp=round(float(np.median(gaps)),8),
        at_most_1pp=int((np.array(gaps)<=1).sum()),rank_rows=len(rank),
        rank_win=round(float(np.mean(rank)),8) if rank else None,
        brier_minus_flat=round(float(np.mean(pair_brier)),8))

def paired(a,b,y,common):
    x=old.g.hit(a.T,y).T;z=old.g.hit(b.T,y).T
    need(not ((a==b)&(x!=z)).any(),'hit mismatch')
    def one(ix):
        saved=int((z[:,ix]>x[:,ix]).sum());lost=int((z[:,ix]<x[:,ix]).sum())
        return dict(changed=int((a[:,ix]!=b[:,ix]).sum()),saved=saved,lost=lost,net=saved-lost)
    return dict(all=one(slice(None)),common=one(common),outside=one(~common))

def tally(d,y,common):
    h=old.g.hit(d.T,y).T
    return dict(hits=h.sum(1).tolist(),avg=float(h.sum(1).mean()),rescued=h[:,common].sum(1).tolist(),
        lost=(1-h[:,~common]).sum(1).tolist(),blocks=h.reshape(len(h),4,150).sum(2).tolist())

def factorial_terms(results,which):
    def val(keep):return results[''.join(sorted(keep)) or 'off'][which]['avg']
    terms={}
    for axis in 'CGS':
        others=[a for a in 'CGS' if a!=axis]
        total=0
        for i in range(3):
            for subset in itertools.combinations(others,i):
                total+=(val((*subset,axis))-val(subset))*factorial(i)*factorial(2-i)/6
        terms[axis]=round(total,8)
    need(abs(sum(terms.values())-val('CGS')+val(''))<1e-6,'sum')
    return terms

def archive(v,c,y):
    anchor=old.g.hit(v,y)
    common=(anchor[:,:2].sum(1)==0)
    actions,prob=replay(v,c,y)
    results={};arms={}
    for k in ('CGS','CG','CS','GS','C','G','S',''):
        d,p,stats=run(v,c,y,k)
        if k=='CGS':
            need(np.array_equal(d[:-1],actions) and np.array_equal(p,prob),'original')
            arms={'ensemble':d[2*N:2*N+1],'simple':d[-2:-1],'cold':d[-1:],
                'head':d[N:2*N],'full':d[:N],'head_mean':d[2*N+1:2*N+2]}
            altered=y.copy();altered[300:]=(altered[300:]+1)%10
            z,q,_=run(v,c,altered,k)
            need(np.array_equal(z[:,:301],d[:,:301]) and np.array_equal(q[:,:301],p[:,:301])
                 and not np.array_equal(q[:,301:],p[:,301:]),'suffix')
        if k in ('','S'):
            need(np.max(np.ptp(p,axis=2))<1e-12,'no ticket-specific input')
            # Equally scored rows can differ at the last bit under matrix reductions.
            stats['roundoff_choices']=int((d[2*N]!=arms['cold'][0]).sum())
            stats['spread_under_one_trillionth']=True
            d[:]=arms['cold'][0];stats['tied']=len(c)
            stats['rank_win']=.5
        results[k or 'off']=dict(full=tally(d[:N],y,common),ensemble=tally(d[2*N:2*N+1],y,common),
            stats=stats,to_full=paired(d[2*N:2*N+1],arms['ensemble'],y,common))
    contrasts={a+'->'+b:paired(arms[a],arms[b],y,common) for a,b in
        [('simple','ensemble'),('head','full'),('head_mean','ensemble'),('cold','ensemble')]}
    return dict(results=results,reference={k:tally(a,y,common) for k,a in arms.items()},paired=contrasts,
        effect={k:factorial_terms(results,k) for k in ('full','ensemble')})

def alias(j,case):
    r=np.random.default_rng([3351,j])
    # A uniform, independent context is encoded only by which of two positions in the *sorted menu*
    # holds digit 5. Both physical tickets are at draw position 0. Candidate multiplicities 4 and 3.
    tickets=np.array([[35]*4+[140]*3,[19]*4+[164]*3])
    context=r.integers(2,size=600);v=tickets[context]
    c=r.integers(4,size=600);y=r.random((600,10)).argsort(1)
    choice=r.integers(150,size=600)
    if case!='null':
        for t in np.flatnonzero(choice>=115):
            digit=5 if choice[t]<136 else 9
            # For reversed routing use a digit unique to the non-cued option.
            if case=='flip' and t>=300 and choice[t]<136:digit=7 if context[t]==0 else 4
            ix=np.argmax(y[t]==digit)
            y[t,0],y[t,ix]=y[t,ix],y[t,0]
    need(np.all(np.sort(y,1)==np.arange(10)),'permutation')
    z=np.linspace(.14,.51,L*2).reshape(2,L)
    for i in range(4):
        a,b,x=encode(tickets[0],z,i);g,h,w=encode(tickets[1],z,i)
        need(np.array_equal(b,h) and np.array_equal(x,w) and np.all(a!=g),'collision')
    full,_,_=run(v,c,y,'CGS');fixed,_,_=run(v,c,y,'CGS',True)
    cue=v[np.arange(len(c)),context*4]
    need(np.all(((cue>>5)&1)==1),'cue')
    oracle=cue.copy()
    if case=='flip':oracle[300:]=v[np.arange(300,len(c)),(1-context[300:])*4]
    d=np.stack([oracle,cue,full[2*N],fixed[2*N],full[-2]])
    h=old.g.hit(d.T,y).T
    acc=Counter(n=600)
    for k,row in zip(('oracle','cue','blind','augmented','simple'),h):
        acc[k]=int(row.sum());acc[k+'_first']=int(row[:300].sum());acc[k+'_last']=int(row[300:].sum())
    acc['augmented_saved']=int((h[3]>h[2]).sum());acc['augmented_lost']=int((h[3]<h[2]).sum())
    return acc

def main(path):
    v,c,y=old.collect(path)
    report=archive(v,c,y);ctrl={}
    for case in ('null','fixed','flip'):
        acc=Counter()
        for j in range(8):acc.update(alias(j,case))
        need(acc['augmented']-acc['blind']==acc['augmented_saved']-acc['augmented_lost'],'alias pairs')
        ctrl[case]=dict(acc)
    print(json.dumps(dict(scope='DEV_414_FIXED_PROPOSALS',history=report,controls=ctrl,
        suffix=True,matched=True,collision=True,promotions=0),indent=2,sort_keys=True,allow_nan=False))
if __name__=='__main__':main(sys.argv[1])
