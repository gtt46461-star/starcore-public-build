"""An isolated retrospective teaching trial. Reads the sealed 294 report, never writes an app DB."""
import argparse, json, math, hashlib
from collections import Counter
from pathlib import Path
from copy import deepcopy
def must(ok,msg):
    if not ok:raise ValueError(msg)
def digest(x):return hashlib.sha256(json.dumps(x,sort_keys=True,separators=(',',':')).encode()).hexdigest()
def samples(field):
    raw=(field/'DIAGNOSTIC_SCOPE.json').read_bytes()
    d=json.loads(raw)
    rows=next(x['rows'] for x in d['recentEvidence'] if x['table']=='draws')
    ds={}
    for r in rows:
        issue=r['issue']
        vals=tuple(int(r['n'+str(i)])-1 for i in range(1,11))
        must(issue not in ds and sorted(vals)==list(range(10)) and r['dirty']=='0','draw')
        ds[issue]=(vals,int(r['open_time']),int(r['first_seen_at'] or 0))
    keep=[];cont=0
    for i in sorted(ds):
        t=int(i[-4:])
        past=[ds.get(i[:8]+f'{j:04d}') for j in range(t-128,t)]
        if any(x is None for x in past):continue
        cont+=1
        cutoff=past[-1][1]+55000
        if not all(0<x[1]<=x[2]<cutoff for x in past):continue
        y,opened,seen=ds[i]
        must(opened==cutoff+5000 and seen>=opened,'clock')
        keep.append((i,cutoff,seen,features([x[0] for x in past]),y[0]))
    return keep,dict(retained=len(ds),sameDay128=cont,eligible=len(keep),excludedLateOrUnknown=cont-len(keep),
                     digest=hashlib.sha256(raw).hexdigest())
def features(h):
    # Position 1 is fixed before evaluation. All ten classes share the same fitted coefficients.
    own=[a[0] for a in h]
    outs=[]
    for j in range(10):
        f=(own[-32:].count(j)-3.2)/1.7
        tr=[b for a,b in zip(own,own[1:]) if a==own[-1]]
        transition=(tr.count(j)-len(tr)*.1)/math.sqrt(1+len(tr)*.09)
        neigh=sum((a[1]==j)+(a[9]==j) for a in h)
        spatial=(neigh-25.6)/4.5
        lag=next((k for k,a in enumerate(reversed(own)) if a==j),128)
        survival=math.log1p(lag)-2.
        reg=(own[-16:].count(j)-own[-64:-16].count(j)/3)/1.4
        outs.append([f,transition,spatial,survival,reg,transition*reg,spatial*survival])
    return outs
def probs(x,ids,w):
    a=[sum(row[k]*v for k,v in zip(ids,w)) for row in x]
    e=[math.exp(z-max(a)) for z in a];return [z/sum(e) for z in e]
def train(x,y,ids,w,n):
    p=probs(x,ids,w)
    return [v-.10/math.sqrt(1+n/60)*(sum((p[j]-(j==y))*row[k] for j,row in enumerate(x))+.01*v) for k,v in zip(ids,w)]
def loss(p,y):
    top=sorted(range(10),key=lambda j:(-p[j],j))[:3]
    return int(y in top),-math.log(max(p[y],1e-15))
def measure(panel,ids,w):
    v=[loss(probs(x,ids,w),y) for _,_,_,x,y in panel]
    h=sum(a for a,b in v)
    return dict(n=len(v),hits=h,rate=round(h/len(v),6),meanLogLoss=round(sum(b for a,b in v)/len(v),7))
def rolling(panel,ids,w,split=None):
    w=list(w);q=[];n=0;history=[];scores=[]
    for i,(issue,cut,seen,x,y) in enumerate(panel):
        if split is not None and i==split:
            w,q,n,history,scores=json.loads(json.dumps([w,q,n,history,scores]))
        ready=sorted((r for r in q if r[0]<cut),key=lambda r:(r[0],r[1]))
        q=[r for r in q if r[0]>=cut]
        for _,_,x0,y0 in ready:
            w=train(x0,y0,ids,w,n);n+=1
        p=probs(x,ids,w);history.append(digest([issue,w,p]))
        scores.append(loss(p,y))
        q.append([seen,issue,x,y])
    return dict(n=len(panel),hits=sum(h for h,l in scores),steps=n,pendingAtLastCut=len(q),predictions=digest(history),weights=digest(w)),history
def trial(field):
    series,meta=samples(field)
    test=[s for s in series if s[0][:8]>='20261201']
    tune=[s for s in series if '20261127'<=s[0][:8]<'20261201' and s[2]<test[0][1]]
    fit=[s for s in series if s[0][:8]<'20261127' and s[2]<tune[0][1]]
    must(max(s[2] for s in fit)<min(s[1] for s in tune) and max(s[2] for s in tune)<min(s[1] for s in test),'PIT')
    structures={'frequency':[0],'transition':[1],'spatial':[2],'waiting':[3],'regime':[4],
      'conditionalTransition':[1,4,5],'spatialWaiting':[2,3,6],'linearFusion':[0,1,2,3,4]}
    models={};wts={}
    for key,ids in structures.items():
        w=[0.]*len(ids)
        for n,(_,_,_,x,y) in enumerate(fit):w=train(x,y,ids,w,n)
        wts[key]=w;models[key]=dict(structure=ids,fitSteps=len(fit),weights=digest(w),selection=measure(tune,ids,w))
    # Score on the selection window only, lock the model before scoring the last block.
    winner=min(models,key=lambda k:(models[k]['selection']['meanLogLoss'],k))
    for k in structures:models[k]['check']=measure(test,structures[k],wts[k])
    ids=structures[winner];weights=wts[winner]
    replay,a=rolling(test,ids,weights)
    restarted,b=rolling(test,ids,weights,len(test)//2)
    must(restarted==replay and a==b,'restart')
    mid=len(test)//2
    altered=deepcopy(test);altered[mid:]=[(i,c,s,x,(y+1)%10) for i,c,s,x,y in test[mid:]]
    _,c=rolling(altered,ids,weights)
    must(c[:mid+1]==a[:mid+1] and c[mid+1:]!=a[mid+1:],'label channel isolation')
    return dict(scope='294_RETAINED_HISTORY_DEVELOPMENT_ONLY',sample=meta,fit=len(fit),selection=len(tune),check=len(test),
        models=models,selectedByLogLoss=winner,selectedCheckByDay={day:measure([r for r in test if r[0][:8]==day],ids,weights) for day in sorted({r[0][:8] for r in test})},
        uniformLogLoss=round(math.log(10),7),onlineShadow=replay,restartEqual=True,changedLabelsPrefixUnchanged=mid+1,
        independentFuture=0,certificatesIssued=0)
if __name__=='__main__':
    ap=argparse.ArgumentParser();ap.add_argument('--field',type=Path,required=True)
    print(json.dumps(trial(ap.parse_args().field),indent=2,sort_keys=True))
