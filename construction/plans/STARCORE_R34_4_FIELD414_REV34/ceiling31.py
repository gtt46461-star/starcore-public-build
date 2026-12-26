"""Retrospective upper bound, never a usable selector. All labels for diagnosis. No fitted choices exported."""
from margins31 import forecast,mix,route,hit,TRI,m,need,scaled
import sys,json,heapq
import numpy as np

DEPTH=12
S=2**DEPTH
PAD=10
def bound(x,y):
    # Three frozen experts. Integer sums differ from the rounded mixed 3-score by <= 3 ticks plus float error.
    scores=scaled(x)[:,:,:,TRI].sum(4).reshape(3,len(y),1200)
    ok=(TRI[None,None,:,:]==y[:,:,None,None]).any(-1).reshape(len(y),1200)
    need((ok.sum(1)==360).all() and abs(scores).max()<2*10**12,'scores')
    points={}
    def evaluate(t):
        if t not in points:
            pred=route(mix(x,np.array(t)/S))
            points[t]=int(hit(pred,y).sum())
        return points[t]
    # Best incorrect is a feasible rival independent of w once its ID is fixed.
    bad=np.where(ok[None,:,:],-10**12,scores)
    good=scores[:,ok].reshape(3,len(y),360)
    def upper(tr):
        a=np.array(tr,dtype=np.int64)
        false=(a@bad.reshape(3,-1)).reshape(3,len(y),1200)
        indices=np.vstack([false.argmax(2),false.sum(0).argmax(1)])
        rivals=false[:,np.arange(len(y)),indices] # 3 vertices x 4 rival choices x n
        cap=(a@good.reshape(3,-1)).reshape(3,len(y),360).max(2)
        # If ONE incorrect rival strictly dominates ALL correct proposals at ALL corners there can be no hit.
        impossible=((rivals>cap[:,None,:]+S*PAD).all(0)).any(0)
        return int((~impossible).sum())
    tr=tuple(tuple(S if j==i else 0 for i in range(3)) for j in range(3))
    pure=[evaluate(t) for t in tr]
    if np.array_equal(x[0],x[1]) and np.array_equal(x[1],x[2]):
        # Still verify there is no numerical tie in the bound.
        need(upper(tr)==max(pure),'constant near tie')
    size=8
    grid=max(evaluate((a*S//size,b*S//size,(size-a-b)*S//size)) for a in range(size+1) for b in range(size-a+1))
    best=grid
    root=upper(tr)
    queue=[(-root,0,tr)]
    tested=1
    while queue and -queue[0][0]>best and tested<16000:
        neg,level,t=heapq.heappop(queue)
        if level==DEPTH:
            heapq.heappush(queue,(neg,level,t))
            break
        a,b,c=t
        def mid(p,r):return tuple((i+j)//2 for i,j in zip(p,r))
        i=mid(a,b);j=mid(a,c);k=mid(b,c)
        best=max(best,evaluate(i),evaluate(j),evaluate(k))
        for child in [(a,i,j),(b,i,k),(c,j,k),(i,j,k)]:
            u=upper(child);tested+=1
            need(u>=max(evaluate(q) for q in child),'invalid bound')
            if u>best:heapq.heappush(queue,(-u,level+1,child))
    limit=max(best,-queue[0][0] if queue else 0)
    need(max(pure)<=grid<=best<=limit<=root,'envelope')
    return dict(rows=len(y),vertices=pure,grid=grid,witness=best,upper=limit,tests=tested)

def run(path):
    x,y,_=m.load414(path)
    parts,_,_,labels=forecast(x,y)
    rows={}
    for i,(a,g) in enumerate(parts):
        for s in (0,1):
            rows[str(i+1)+'_'+str(s)]=bound(a[:,g==s],labels[i*150:i*150+150][g==s])
    sums={k:sum(z[k] for z in rows.values()) for k in ('rows','grid','witness','upper')}
    return dict(scope='LABEL_AWARE_DIAGNOSTIC_ONLY',promotions=0,depth=DEPTH,tick_guard=PAD,groups=rows,totals=sums)
if __name__=='__main__':print(json.dumps(run(sys.argv[1]),indent=2,sort_keys=True))
