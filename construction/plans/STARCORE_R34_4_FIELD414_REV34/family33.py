"""Typed permutation programs and condition-specific fusion. Development only."""
from grammar31 import verify_clock,load414,hit,need,np
import selector31,shared32
from rescue32 import blocked,permanent,pair
from collections import Counter
import sys,json

# Capitals denote maps, lowercase inverse. Read from left to right.
WORDS=('AA','BB','AB','BA','ABa','BAb','ABab','BAba','ABbaAA','AaAB')
FAMILY=('repeat','order','conjugate','loop','cycle','agreement')
OFFSETS=(0,4,8)
ARMS=('site','board','spread','switch')
REPS=10

def normalize(w):
    p=[]
    for k in w:
        if p and p[-1]==k.swapcase():p.pop()
        else:p.append(k)
    return ''.join(p)

def compile_bank():
    basis=list(dict.fromkeys(map(normalize,WORDS)))
    need(basis==list(WORDS[:8]),'free reduction')
    return [(offset,op,j//2 if j<8 else j-4) for offset in OFFSETS for j,op in enumerate(basis+['cycle','agreement'])]

BANK=compile_bank()
def take(v,j):
    return np.take_along_axis(v,j,1)
def transition(x,i):
    return take(x[:,i+1].argsort(1),x[:,i])
def parity(p):
    i,j=np.triu_indices(10,1)
    return ((p[:,i]>p[:,j]).sum(1)&1).astype(bool)
def forecast(x):
    n=len(x);site=np.broadcast_to(np.arange(10),(n,10))
    out=[];info=[]
    for i in OFFSETS:
        a,b=transition(x,i),transition(x,i+2)
        maps={'A':a,'B':b,'a':a.argsort(1),'b':b.argsort(1)}
        words=[]
        for w in WORDS:
            m=site
            for k in w:m=take(maps[k],m)
            words.append(m)
        need(np.array_equal(words[8],words[0]) and np.array_equal(words[9],words[2]),'canonical')
        # Match an old positional transport; use its chronological successor.
        past=np.stack([transition(x,i+j) for j in range(7)],1)
        powers=past.copy();matches=[]
        for k in range(3):
            ct=(powers==site[:,None]).sum(2)
            matches.append(abs(ct[:,2:]-ct[:,:1]))
            powers=np.take_along_axis(past,powers,2)
        cyc=sum(matches).argmin(1)
        agree=(past[:,2:]!=a[:,None]).sum(2).argmin(1)
        serial=np.arange(n)
        out.extend(words[:8]+[past[serial,cyc+1],past[serial,agree+1]])
        info.append((words[2]!=words[3]).any(1))
    perm=np.stack(out,1)
    need(np.all(np.sort(perm,2)==site[:,None]),'mapping')
    # Neighbor stencil in destination space. All three entries come from the same board.
    mapped=np.take_along_axis(x[:,0:1],perm,2)
    bits=1<<mapped
    raw=(site[:,None]<<10)|bits|np.roll(bits,1,2)|np.roll(bits,-1,2)
    tickets=raw.reshape(n,-1)
    need(((selector31.BITS[tickets&1023])==3).all(),'K')
    return tickets,parity(transition(x,20)),int(np.sum(info))

def split(ticket,state,train):
    # Only the first 465 labels are visible. The held-out 150 outcomes never select parents or gates.
    need(len(train)==465 and len(ticket)==615,'clock')
    z=hit(ticket[:465],train).astype(int)
    h=z[:240].sum(0)
    glob=h.reshape(-1,10).sum(1).repeat(10)
    types=np.repeat([u[2] for u in BANK],10)
    rank=np.argsort(-h,kind='stable')
    # Collapse equal action traces using training inputs exclusively.
    seen=set();unique=[]
    for j in rank:
        key=ticket[:240,j].tobytes()
        if key not in seen:unique.append(j);seen.add(key)
    need(len(unique)>=6,'parents')
    site=unique[:6]
    board=sorted(unique,key=lambda k:-glob[k])[:6]
    # One representative per idea with the same number of parent slots.
    spread=[next(k for k in unique if types[k]==f) for f in range(len(FAMILY))]
    # Two directions for every unordered pair: 30 routes. The switch can return a different site.
    ii,jj=np.where(~np.eye(6,dtype=bool))
    def augment(ids):
        ids=np.array(ids)
        return np.where(state[:,None],ticket[:,ids[ii]],ticket[:,ids[jj]])
    # All cohorts pay for the same number of trials. Single-parent control uses the same six only.
    cards={a:augment(p) for a,p in (('site',site),('board',board),('spread',spread))}
    cards['switch']=cards['spread']
    result={};offers={};flow={}
    for arm,parents in zip(ARMS,[site,board,spread,spread]):
        seats=cards[arm]
        ss=ticket[:,parents]
        parents_h=z[240:370,parents].sum(0)
        anchor=ss[:,parents_h.argmax()]
        # In 'spread' only the six single-parent routes can be used, the same crossovers are diagnostic.
        good=hit(seats[240:370],train[240:370]).sum(0)
        best=seats[:,good.argmax()]
        parent=hit(anchor[370:465,None],train[370:465]).sum()
        trial=hit(best[370:465,None],train[370:465]).sum()
        accept=bool(trial>parent and arm!='spread')
        result[arm]=(best if accept else anchor)[465:]
        offers[arm]=np.column_stack([ss,seats] if arm!='spread' else [ss])[465:]
        flow[arm]=dict(parent_types=len(set(types[parents])),accepted=accept,judge_gap=int(trial-parent),
               distinct_routes=len(set(k.tobytes() for k in seats[:370].T)))
    return np.stack(list(result.values()),1),offers,dict(unique=len(unique),flow=flow),[site,board,spread,spread]

def solve(x,y):
    v,c,m=forecast(x);result=[];log=[];picked=[];menus={a:[] for a in ARMS}
    for i in range(0,2460,615):
        t,s=v[i:i+615],c[i:i+615]
        table,o,r,ids=split(t,s,y[i:i+465])
        result.append(table);log.append(r);picked.append(ids)
        for a in ARMS:menus[a].append(o[a])
    return np.vstack(result),{k:np.vstack(v) for k,v in menus.items()},log,m,np.array(picked),v

def compare(u,v,y):
    h,k=hit(np.column_stack([u,v]),y).T
    return dict(changed=int((u!=v).sum()),won=int((k>h).sum()),lost=int((k<h).sum()),net=int(k.sum()-h.sum()))

def rescue(prior,label,menu,out):
    cond=np.bitwise_or.reduce(blocked(prior),axis=1)
    miss=~hit(prior,label).any(1)
    d=cond[miss];den=permanent(d)
    need(np.all(den>0),'joint')
    res={}
    for name,b in (('available',menu),('selected',out[:,None])):
        q=np.bitwise_or.reduce(blocked(b[miss]),axis=1)
        ref=1-permanent(d|q)/den
        res[name]=pair(hit(b[miss],label[miss]).max(1),ref)
    return dict(n=int(miss.sum()),**res)

REVIEW=np.arange(2460)%615>=465
def plant(k,scenario):
    # Rebuild all historical inputs after injection. Only the evaluator knows which rule was planted.
    rng=np.random.default_rng([3309,k]);z=rng.random((2484,10)).argsort(1)
    u=rng.random(2460);r=rng.integers(-1,2,size=2460)
    p={'null':0.,'weak':.10,'strong':.30,'sparse':.30}[scenario]
    d=int(rng.integers(10))
    for i in np.flatnonzero(u<p):
        t=24+i
        a=np.argsort(z[t-2])[z[t-1]];b=np.argsort(z[t-4])[z[t-3]]
        # Active word ABab, witness checked against generated ticket at a random site.
        v=z[t-1,np.argsort(b)[np.argsort(a)[b[a]]]]
        if scenario=='sparse':
            j=int(np.argmax(z[t]==v[(d+r[i])%10]))
            z[t,j],z[t,d]=z[t,d],z[t,j]
        else:z[t]=np.roll(v,r[i])
    return z[np.arange(24,2484)[:,None]-np.arange(1,25)],z[24:],u<p,d

def main(path):
    verify_clock(path)
    x,y,_=load414(path);p,state,label=selector31.collect(path)
    need(np.array_equal(y[REVIEW],label),'aligned')
    a,menu,log,m,_,v=solve(x,y)
    h=hit(a,label);base=p[:,1]
    summary={}
    for j,name in enumerate(ARMS):
        summary[name]=dict(hits=int(h[:,j].sum()),by_round=h[:,j].reshape(4,150).sum(1).tolist(),
          paired_learn=compare(base,a[:,j],label),
          old2=rescue(p[:,:2],label,menu[name],a[:,j]),old7=rescue(p,label,menu[name],a[:,j]))
    # Conditional on fixed inputs, scoring outcomes are inaccessible to training.
    other=y.copy();other[REVIEW]=(other[REVIEW]+3)%10
    need(np.array_equal(solve(x,other)[0],a),'suffix')
    names=np.array([3,9,4,7,1,5,6,2,0,8])
    renamed=solve(names[x],names[y])
    convert=np.array([sum(1<<int(names[k]) for k in range(10) if z&(1<<k)) for z in range(1024)])
    for l,r in [(a,renamed[0]),(v,renamed[-1])]:
        need(np.array_equal(r,(l&~1023)|convert[l&1023]),'rename')
    # Count behavioral collisions independently on public random histories.
    probe=np.random.default_rng(330711).random((256,24,10)).argsort(2)
    probe_actions=forecast(probe)[0]
    reps=len(set(t.tobytes() for t in probe_actions.T))
    contrasts={n+'_to_switch':compare(a[:,i],a[:,-1],label) for i,n in enumerate(ARMS[:-1])}
    shared=shared32.replay(p,state,label)[0][2*shared32.N]
    h0=hit(p[:,:2],label).max(1)
    need(hit(shared[:,None],label).sum()==200 and h0.sum()==168,'shared')
    for group,keep in [('all',np.ones(len(label),bool)),('both_miss',h0==0),('either_hits',h0==1)]:
        contrasts['shared_to_switch_'+group]=compare(shared[keep],a[keep,-1],label[keep])
    need(contrasts['shared_to_switch_all']['net']==sum(contrasts['shared_to_switch_'+m]['net'] for m in ['both_miss','either_hits']),'partition')
    controls={}
    for case in ('null','weak','strong','sparse'):
        scores=Counter();nets=[];witness=Counter()
        for k in range(REPS):
            x1,y1,signal,d=plant(k,case)
            o,_,_,_,picks,votes=solve(x1,y1)
            in_bank=(picks==60+d) if case=='sparse' else (picks//10==6)
            witness.update({n:int(t) for n,t in zip(ARMS,in_bank.any(2).sum(0))})
            known=hit(votes[:,[60+d]],y1)[:,0]
            need(known[signal].all(),'witness')
            target=y1[REVIEW]
            scores.update({n:int(t) for n,t in zip(ARMS,hit(o,target).sum(0))})
            scores['known']+=int(known[REVIEW].sum())
            nets.append(compare(o[:,2],o[:,3],target)['net'])
        controls[case]=dict(hits=scores,net_per_panel=nets,rounds_with_witness=witness)
    print(json.dumps(dict(scope='DEV_33',promotions=0,programs=len(BANK),slots=10*len(BANK),
           raw_slots=len(OFFSETS)*(len(WORDS)+2)*10,representatives=reps,noncommuting=m,
           history=summary,contrasts=contrasts,flow=log,suffix=True,renamed=True,
           reps=REPS,controls=controls),sort_keys=True,indent=2,allow_nan=False))

if __name__=='__main__':main(sys.argv[1])
