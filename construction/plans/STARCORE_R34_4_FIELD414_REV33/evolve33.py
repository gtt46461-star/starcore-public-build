"""Counterfactual replay of a generator's words, not a production writer or a strategy release."""
from family33 import np,need,verify_clock,load414,selector31,hit,compare,plant,REVIEW,take,transition,normalize,OFFSETS,WORDS
import tempfile,json,sys
from pathlib import Path
from collections import Counter

CORE=WORDS[:8]
SEED=['AA','BA']
ARMS=['fixed_local','mutant_local','fixed_pool','mutant_pool']
REPS=8

def invert(s):
    return s[::-1].swapcase()

def generate(state):
    # Always keep the same eight old hypotheses. Allocate exactly eight rewrites.
    p,q=state
    need(p and q and p!=q and max(len(p),len(q))<=12,'state')
    P,Q=invert(p),invert(q)
    draft=[p,q,p+q,q+p,p+q+P,q+p+Q,p+q+P+Q,q+p+Q+P,
           p[:(len(p)+1)//2]+q[len(q)//2:],q[:(len(q)+1)//2]+p[len(p)//2:]]
    draft.extend(t+s for t in (p,q,P,Q) for s in 'ABab')
    draft.extend(['A','B','a','b','aB','bA','Ab','Ba'])
    bank=list(CORE)
    for raw in draft:
        w=normalize(raw)
        if w and w not in bank and len(w)<=12:bank.append(w)
        if len(bank)==16:break
    need(len(set(bank))==16,'slots')
    return bank

def expand(x,words):
    # Dimensions: issue, word, offset, physical position.
    site=np.broadcast_to(np.arange(10),(len(x),10))
    coll=[]
    for i in OFFSETS:
        a,b=transition(x,i),transition(x,i+2)
        ops={'A':a,'B':b,'a':a.argsort(1),'b':b.argsort(1)}
        cache={'':site}
        def rec(w):
            if w not in cache:cache[w]=take(ops[w[-1]],rec(w[:-1]))
            return cache[w]
        bits=1<<np.stack([take(x[:,0],rec(w)) for w in words],1)
        coll.append((site[:,None]<<10)|bits|np.roll(bits,1,2)|np.roll(bits,-1,2))
    v=np.stack(coll,2).reshape(len(x),16,30)
    need((selector31.BITS[v&1023]==3).all(),'k')
    return v

def run(x,y,state):
    need(len(y)==465 and len(x)==615,'no review')
    bank=generate(state);v=expand(x,bank)
    # Only training rows define equivalence classes.
    traces=v[:240].reshape(240,-1).T
    distinct=len({t.tobytes() for t in traces})
    marks=hit(v[:465].reshape(465,-1),y).reshape(465,16,30)
    h=marks[:240].sum(0)
    ctrl=marks[370:465].sum(0).reshape(16,3,10).sum(2)
    # Word credit receives one preregistered offset per word, selected solely on training data.
    pooled=h.reshape(16,3,10).sum(2)
    ix=np.arange(16)
    judge=ctrl[ix,pooled.argmax(1)]
    ids=np.argsort(-judge,kind='stable')[:2]
    nextstate=[bank[j] for j in ids]
    selected=[]
    for rule in (h,pooled.repeat(10,axis=1)*241+h):
        # Select one offset and site per word, then compare two independently chosen blocks.
        best=rule.argmax(1)
        dv=marks[240:370,ix,best].sum(0)
        ref=int(dv[:8].argmax());challenger=int(dv[8:].argmax())+8
        verdict=marks[370:465,ix,best].sum(0)
        accept=bool(verdict[challenger]>verdict[ref])
        winner=challenger if accept else ref
        selected.append(dict(action=v[465:,winner,best[winner]],proposal=v[465:,challenger,best[challenger]],
             identity=(bank[winner],int(best[winner])),trial=(bank[challenger],int(best[challenger])),accept=accept))
    return dict(bank=bank,unique=distinct,nextstate=nextstate,carry=int((ids>=8).sum()),selected=selected)

def passage(x,y,restore=False):
    tape=[];series=[];preview=[];reads=0;state=SEED
    with tempfile.TemporaryDirectory() as root:
        for j in range(4):
            sl=x[615*j:615*(j+1)];train=y[615*j:615*j+465]
            if j:
                snap=Path(root)/str(j)
                obj=json.loads(snap.read_text())
                need(obj['round']==j and obj['state']==state,'readback')
                reads+=1;state=obj['state']
            control=run(sl,train,SEED);dynamic=run(sl,train,state)
            if restore and j:
                # Suppress the previous write, then restore its exact value in the same entry context.
                keep=snap.read_bytes()
                snap.write_text(json.dumps(dict(round=j,state=SEED)))
                for want in (control,dynamic):
                    if want is dynamic:snap.write_bytes(keep)
                    actual=run(sl,train,json.loads(snap.read_text())['state'])
                    need(actual['bank']==want['bank'] and actual['nextstate']==want['nextstate'] and
                         all(a['identity']==b['identity'] and np.array_equal(a['action'],b['action'])
                             and np.array_equal(a['proposal'],b['proposal']) for a,b in zip(actual['selected'],want['selected'])),'restore')
            rulelog={};entries=[]
            for i,k in enumerate(['local','pool']):
                p=control['selected'][i];q=dynamic['selected'][i]
                rulelog[k]=dict(trial_changed=int(p['trial']!=q['trial']),winner_changed=int(p['identity']!=q['identity']),
                    fixed_adopt=int(p['accept']),mutant_adopt=int(q['accept']))
                entries.extend([p,q])
            series.append(np.stack([e['action'] for e in entries],1))
            preview.append(np.stack([e['proposal'] for e in entries],1))
            tape.append(dict(additions=len(set(dynamic['bank'])-set(control['bank'])),
                     inherited_dynamic_slots=int(sum(i not in CORE for i in state)),
                     dynamic_survive=dynamic['carry'],unique=[control['unique'],dynamic['unique']],branches=rulelog,
                     transition=[state,dynamic['nextstate']]))
            state=dynamic['nextstate']
            if j<3:(Path(root)/str(j+1)).write_text(json.dumps(dict(round=j+1,state=state)))
    need(reads==3,'reads')
    return np.vstack(series),np.vstack(preview),tape

def audit(x,y,prior):
    a,b,tape=passage(x,y,True);labels=y[REVIEW]
    changed=y.copy();changed[REVIEW]=(changed[REVIEW]+1)%10
    t,u,c=passage(x,changed)
    need(np.array_equal(a,t) and np.array_equal(u,b) and c==tape,'labels')
    origin=hit(prior,labels)
    common=origin[:,:2].sum(1)==0
    seven=origin.sum(1)==0
    totals={}
    for arm,col in zip(ARMS,a.T):
        score=hit(col[:,None],labels)[:,0]
        totals[arm]=dict(hits=int(score.sum()),rescued432=int(score[common].sum()),held168=int(score[~common].sum()),
             rescued97=int(score[seven].sum()),by_round=score.reshape(4,150).sum(1).tolist())
    contrasts={}
    for k,i in [('local',0),('pool',2)]:
        def cmp(h,sub):
            return compare(h[sub,i],h[sub,i+1],labels[sub])
        contrasts[k]=dict(proposed=cmp(b,slice(None)),actual=cmp(a,slice(None)),common=cmp(a,common),held=cmp(a,~common),
            each=[cmp(a,slice(150*r,150*(r+1))) for r in range(4)])
        need(contrasts[k]['actual']['net']==contrasts[k]['common']['net']+contrasts[k]['held']['net'],'conservation')
    return dict(totals=totals,contrasts=contrasts,interaction=contrasts['pool']['actual']['net']-contrasts['local']['actual']['net'],tape=tape)

def main(path):
    verify_clock(path)
    x,y,_=load414(path);prior,_,labels=selector31.collect(path)
    need(np.array_equal(y[REVIEW],labels),'align')
    history=audit(x,y,prior)
    control={}
    for k in ['null','weak','sparse']:
        total=Counter();deltas=[]
        for r in range(REPS):
            v,w,_,_=plant(r,k)
            acts=passage(v,w)[0]
            h=hit(acts,w[REVIEW]).sum(0)
            total.update({a:int(b) for a,b in zip(ARMS,h)})
            deltas.append([int(h[1]-h[0]),int(h[3]-h[2])])
        control[k]=dict(hits=total,delta=deltas)
    print(json.dumps(dict(scope='DEV_WORDS',history=history,arms=ARMS,controls=control,reps=REPS,
        reads=3,undo_restore=3,suffix=True,promotions=0),indent=2,sort_keys=True,allow_nan=False))
if __name__=='__main__':main(sys.argv[1])
