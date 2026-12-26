#!/usr/bin/env python3
"""DEV-only chronological controls. NumPy. No network, raw predictions or production writes."""
from datetime import date
from hashlib import file_digest
from itertools import combinations
import json,sys,zipfile
import numpy as np
from quality import ZIP,stats,need

def ordinal(key):
    return date(int(key[:4]),int(key[4:6]),int(key[6:8])).toordinal()*1440+int(key[8:])
def softmax(z):
    a=np.exp(z-z.max(axis=1,keepdims=True))
    return a/a.sum(axis=1,keepdims=True)
def features(past):
    # input has 24 previous permutation matrices [time,site,number]
    need(past.shape==(24,10,10),'shape')
    count=(past.sum(axis=0)+1)/34
    fast=(past[-6:].sum(axis=0)+1)/16
    # Transition from last known site of each token to next site
    flow=(np.einsum('tjn,tin->ji',past[:-1],past[1:])+1)/33
    transport=flow.T@past[-1]
    # A separate local categorical Markov estimator conditioned on last token
    same=(past[:-1]*past[-1]).sum(axis=2)
    conditional=(1+np.einsum('ti,tin->in',same,past[1:]))/(10+same.sum(axis=0)[:,None])
    x=np.stack((count,fast,transport,conditional,past[-1],past[-2]),axis=-1)
    return count,transport,conditional,(x-.1)*3

def run(filename):
    with open(filename,'rb') as stream: need(file_digest(stream,'sha256').hexdigest()==ZIP,'snapshot')
    with zipfile.ZipFile(filename) as z: doc=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    rows=sorted(next(s['rows'] for s in doc['recentEvidence'] if s['table']=='draws'),key=lambda r:r['issue'])
    n=len(rows);cut=2500
    keys=[ordinal(r['issue']) for r in rows]
    opened=[int(r['open_time']) for r in rows]; seen=[int(r['first_seen_at']) for r in rows]
    values=np.array([[int(r['n'+str(i)])-1 for i in range(1,11)] for r in rows])
    need(n==5000 and np.all(np.diff(keys)>0) and np.all(np.sort(values,axis=1)==np.arange(10)),'input')
    need(all(r['dirty']=='0' for r in rows) and np.all(np.diff(opened)>0) and min(np.subtract(seen,opened))>=0,'clock')
    rows3=np.array(list(combinations(range(10),3)))
    encoded=np.eye(10)[values]
    rng=np.random.default_rng(414)
    w1=rng.normal(0,.10,(6,12)); w2=rng.normal(0,.10,(12,8)); w3=rng.normal(0,.10,(8,))
    init=[a.copy() for a in (w1,w2,w3)]
    def net(x):
        a=np.tanh(x@w1);b=np.tanh(a@w2)
        return a,b,softmax(b@w3)
    def actions(p):
        # all 1200 scores in lexicographic order, argmax never looks at outcomes
        return np.argmax(p[:,rows3[:,0]]+p[:,rows3[:,1]]+p[:,rows3[:,2]])
    names=['count24','transport','conditional','mixture','network','network_no_flow']
    choices=[]; labels=[]; scores=[];used=0;eligible=0;excluded=0
    for t in range(24,n):
        if keys[t]-keys[t-24]!=24 or max(seen[t-24:t])>=opened[t]-5000:continue
        if t<cut:
            # fit once in chronological order with labels already available at the boundary
            if seen[t]>=opened[cut]-5000:
                excluded+=1; continue
            _,_,_,x=features(encoded[t-24:t]); a,b,p=net(x)
            dz=(p-encoded[t])/10
            db=dz[:,:,None]*w3*(1-b*b)
            da=(db@w2.T)*(1-a*a)
            w3-=.08*np.einsum('ijh,ij->h',b,dz)
            w2-=.08*np.einsum('ijh,ijk->hk',a,db)
            w1-=.08*np.einsum('ijh,ijk->hk',x,da)
            used+=1; continue
        eligible+=1
        f,g,h,x=features(encoded[t-24:t]); off=x.copy();off[:,:,2]=0
        ps=[f,g,h,.5*(g+h),net(x)[-1],net(off)[-1]]
        need(all(np.allclose(p.sum(1),1) for p in ps),'marginals')
        choice=np.array([actions(p) for p in ps]);choices.append(choice)
        y=values[t];labels.append([int(y[c//120] in rows3[c%120]) for c in choice])
        scores.append([float(np.square(p-encoded[t]).sum()/10) for p in ps])
    choices=np.asarray(choices);labels=np.asarray(labels)
    result={'role':'DEV_DIAGNOSTIC_ONLY','train':used,'train_late_excluded':excluded,'later':eligible,
            'later_no_window':n-cut-eligible,'weight_delta_L2':[round(float(np.linalg.norm(a-b)),8) for a,b in zip(init,(w1,w2,w3))]}
    for i,name in enumerate(names):
        result[name]=dict(**stats(int(labels[:,i].sum()),eligible),
            distinct_actions=int(len(set(choices[:,i]))),mean_multiclass_brier=round(float(np.mean(scores,0)[i]),6),
            changed_vs_count24=int(sum(choices[:,i]!=choices[:,0])))
    for i,j in ((3,1),(3,2),(4,5)):
        d=labels[:,i]-labels[:,j]
        result[names[i]+'_vs_'+names[j]]=dict(different=int(sum(choices[:,i]!=choices[:,j])),
            gained=int(sum(d>0)),lost=int(sum(d<0)),tied=int(sum(d==0)))
    return result
if __name__=='__main__':print(json.dumps(run(sys.argv[1]),indent=2))
