"""Research-only executable comparisons. No deployment decision. Pure Python 3.12."""
from field import audit,raw,need,sha
import itertools,math,json,sys
from pathlib import Path as P
from functools import lru_cache
from collections import Counter
K=range(10)
def z(x):
    m=sum(x)/10; st=(sum((v-m)**2 for v in x)/10)**.5
    return tuple((v-m)/st for v in x) if st>1e-12 else (0.,)*10
def action(x):
    return sum(1<<i for i in sorted(K,key=lambda i:(-x[i],i))[:3])
def atom(h):
    need(len(h)==128,'window')
    def freq(start,pos=0):
        cnt=Counter(a[pos] for a in h[-start:]);return tuple(cnt[d] for d in K)
    last=h[-1]; order=[last.index(d) for d in K]; F=freq(120)
    # by source position and digit, one-step lag, same clock
    flow=[[0]*10 for _ in K]; tr=[[0]*10 for _ in K]
    nearest=[0]*10; gaps=[128]*10; regimes=[0]*10
    for j,(a,b) in enumerate(zip(h,h[1:])):
        tr[a[0]][b[0]]+=1;flow[a.index(b[0])][b[0]]+=1
        sim=sum(x==y for x,y in zip(a,last))
        nearest[b[0]]+=(1+sim)**2
        if (a[0]>=5)==(last[0]>=5) and (a[0]%2)==(last[0]%2):regimes[b[0]]+=1
    for k,a in enumerate(reversed(h)):gaps[a[0]]=min(gaps[a[0]],k)
    return {k:z(v) for k,v in dict(F120=F,DIFF=[a-b for a,b in zip(z(freq(8)),z(freq(32)))],
      FLOW=[(flow[order[d]][d]+.5)/(sum(flow[order[d]])+5) for d in K],
      NEIGHBOR=[x+y for x,y in zip(freq(120,1),freq(120,9))],
      GAP=gaps,TRANSITION=tr[last[0]],SIMILAR=nearest,REGIME=regimes).items()}
def input_rows(rows):
    d=[]
    for i,r in enumerate(rows):
        if not r[4]:continue
        past=rows[i-128:i]
        need(len(past)==128 and past[0][1]+128==r[1] and max(x[3] for x in past)<r[2]-5000,'time')
        if d:need(d[-1][3]<r[2]-5000,'label')
        d.append((atom([tuple(v-1 for v in x[5:])for x in past]),1<<(r[5]-1),r[1],r[3]))
    return d
def combine(op,a,b):
    if op=='SUM':return z([x+y for x,y in zip(a,b)])
    if op=='PRODUCT':return z([x*y for x,y in zip(a,b)])
    if op=='MIN':return z([min(x,y)for x,y in zip(a,b)])
    if op=='RESIDUAL':
        proj=sum(x*y for x,y in zip(a,b))/10
        return z([x-proj*y for x,y in zip(a,b)])
    raise ValueError('unregistered operator')
def expr(op,a,b):
    if op in ['SUM','MIN','PRODUCT']:a,b=sorted([a,b],key=str)
    need(a!=b,'self fusion');return (op,a,b)
def key(t):return sha(json.dumps(t,separators=(',',':')).encode())
def compare(x,y,labels):
    need(len(x)==len(y)==len(labels)>0,'incomplete pair')
    a=b=c=d=same=run=worst=0
    for i,j,k in zip(x,y,labels):
        need(0<i<1024 and i.bit_count()==3 and 0<j<1024 and j.bit_count()==3,'K3')
        same+=int(i==j)
        if i&k:run=0
        else:run+=1;worst=max(worst,run)
        if i&k and j&k:a+=1
        elif i&k:b+=1
        elif j&k:c+=1
        else:d+=1
    return dict(both=a,onlyChild=b,onlyControl=c,neither=d,delta=b-c,changed=len(x)-same,childHits=a+b,controlHits=a+c,longestMiss=worst)
def support(t):
    return {t} if isinstance(t,str) else support(t[1])|support(t[2])
def run(data,diverse=False):
    # Scores are not grantable probabilities. Discovery and tests never share a target within one round.
    need(len(data)==2057,'calendar')
    @lru_cache(maxsize=8192)
    def score(t,i):
        if isinstance(t,str):return data[i][0][t]
        op,a,b=t
        return combine(op,score(a,i),score(b,i))
    def path(t,l,u):return [action(score(t,i)) for i in range(l,u)]
    def labels(l,u):return [v[1] for v in data[l:u]]
    def hits(t,l,u):return sum(bool(a&b)for a,b in zip(path(t,l,u),labels(l,u)))
    names=sorted(data[0][0])
    prior={a:hits(a,0,900)for a in names}
    parents=sorted(names,key=lambda a:(-prior[a],a))
    seen=set();cold=set();alltraces=set();report=[];pivot=None;failed=Counter()
    for gen,(start,stop) in enumerate([(1200,1480),(1480,1760),(1760,2057)],1):
        eligible=[a for a in parents if key(a) not in cold]
        proposal=[];strikes=Counter()
        # A fresh seed pair or an actual subtree of the previous research candidate.
        pairs=list(itertools.combinations(eligible,2))
        if pivot is not None:pairs.extend((pivot,other) for other in eligible)
        for x,y in pairs:
            for op in ['MIN','PRODUCT','RESIDUAL','SUM']:
                if gen==1 and op in ('MIN','RESIDUAL'):continue
                a=expr(op,x,y);k=key(a)
                if k in seen:strikes['alreadyProposed']+=1;continue
                seen.add(k)
                if diverse and support(x)&support(y):strikes['sharedPrimitive']+=1;continue
                if diverse and failed[op]>0 and any(isinstance(t,tuple) for t in (x,y)):
                    strikes['coolingOperator']+=1;continue
                l=start-300
                ps=path(a,l,start);px=path(x,l,start);py=path(y,l,start)
                if px==py or ps in (px,py):strikes['inactiveBranch']+=1;continue
                if all(min(score(a,i))==max(score(a,i)) for i in range(l,start)):
                    strikes['flat']+=1;continue
                trace=sha(json.dumps(ps).encode())
                if (start,trace) in alltraces:strikes['sameBehavior']+=1;continue
                alltraces.add((start,trace))
                lab=labels(l,start)
                folds=[sum(bool(i&j) for i,j in zip(ps[u:u+100],lab[u:u+100]))for u in (0,100,200)]
                diff=min(compare(ps,p,lab)['delta']for p in (px,py))
                proposal.append(((diff,min(folds),sum(folds),-failed[op],k),a))
        need(len(proposal)>0,'empty research pool')
        if gen>1 and any(not isinstance(a[1],str) or not isinstance(a[2],str) for _,a in proposal):
            # Reserve a slot for actual alteration of a retained structure, independently of the next block.
            pool=[item for item in proposal if any(isinstance(t,tuple)for t in item[1][1:])]
        else:pool=proposal
        merit,chosen=max(pool)
        op,x,y=chosen
        com=path(chosen,start,stop); lab=labels(start,stop)
        controls={'A':x,'B':y,'F120':'F120'}
        chk={k:compare(com,path(t,start,stop),lab)for k,t in controls.items()}
        # Predefined memory intervention: weights of the two parents updated only after labels.
        weight=0.;live=[];frozen=[]
        for i in range(start,stop):
            a,b=score(x,i),score(y,i)
            dynamic=action([(.5+weight)*u+(.5-weight)*v for u,v in zip(a,b)])
            live.append(dynamic);frozen.append(action([u+v for u,v in zip(a,b)]))
            hit=data[i][1];weight=max(-.4,min(.4,.96*weight+.04*(int(bool(action(a)&hit))-int(bool(action(b)&hit)))))
        observed=compare(live,frozen,lab)
        # Laboratory prefilter only, never the full Q verdict. No formal promotion is reachable.
        fail=[]
        if chk['A']['childHits']*100<34*len(lab):fail.append('BELOW_34')
        if chk['A']['longestMiss']>6:fail.append('LOSS_RUN_OVER_6')
        if any(c['changed']==0 or c['delta']<=0 for c in chk.values()):fail.append('NO_JOINT_GAIN')
        if fail:failed[op]+=1;cold.add(key(chosen))
        # For the next exploratory round keep the stronger executable branch on failure.
        # If the winning branch is still primitive, revise the failed subtree as a repair control.
        if fail:
            better=max((x,y),key=lambda z:(hits(z,start,stop),key(z)))
            pivot=better if isinstance(better,tuple) else chosen
            route='REPAIR_FAILED_GRAPH' if pivot==chosen else 'KEEP_PARENT_SUBTREE'
        else:pivot=chosen;route='RETEST_ON_NEW_CALENDAR'
        report.append(dict(generation=gen,selected=chosen,digest=key(chosen),parentKeys=[key(x),key(y)],
          generated=len(pairs)*(2 if gen==1 else 4),dropped=dict(strikes),usable=len(proposal),reservedPool=len(pool),
          devHitsOf300=merit[2],devMinParentGain=merit[0],evaluationSize=stop-start,comparisons=chk,adaptiveVsEqual=observed,
          stopReasons=fail,nextResearch=route,retainedForResearch=key(pivot),promoted=False))
    return dict(scope='REUSED_DEVELOPMENT_DATA_ONLY',primitives=prior,rounds=report,distinctProposals=len(seen),
                uniqueWithinCalendars=len(alltraces),formalActions=0,certificates=0)
def test(rows):
    data=input_rows(rows)
    a=run(data)
    altered=data[:1480]+[(x, (y<<1 if y<512 else 1),i,t)for x,y,i,t in data[1480:]]
    b=run(altered)
    need(a['rounds'][0]==b['rounds'][0] and a['rounds'][1]['selected']==b['rounds'][1]['selected'],'future label changed a selection')
    need(expr('SUM','GAP','F120')==expr('SUM','F120','GAP'),'commutative')
    need(expr('RESIDUAL','GAP','F120')!=expr('RESIDUAL','F120','GAP'),'orientation')
    need(sum(r['generated']-sum(r['dropped'].values())for r in a['rounds'])==a['uniqueWithinCalendars'],'accounting')
    alternative=run(data,True)
    need(alternative['rounds'][0]==a['rounds'][0],'pre-feedback change')
    need(all(not (support(v['selected'][1])&support(v['selected'][2])) for v in alternative['rounds']),'shared branch')
    need(sum(r['generated']-sum(r['dropped'].values())for r in alternative['rounds'])==alternative['uniqueWithinCalendars'],'accounting')
    return dict(baseline=a,disjoint=alternative)
if __name__=='__main__':
    print(json.dumps(test(audit(raw(P(sys.argv[1])))[1]),indent=2,sort_keys=True))
