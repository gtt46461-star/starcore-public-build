#!/usr/bin/env python3
"""Exact finite counterexamples about information loss in the frozen Rev27 DEV language."""
from itertools import combinations
from fractions import Fraction
from lab import features
from mechanism_lab import clean,LEAVES,train,MODELS
from quality import need
import json
import numpy as np

def contexts():
    # Three directed loops returning to zero and six self-loops. 19 vertices then a fixed suffix.
    loops=[[1,2,3,0],[4,5,6,0],[7,8,9,0]]
    seq=[[0]+loops[0]+[0]+loops[1]+loops[2]+[0]*5+[0]*5]
    for h in range(3):
        for j in range(1,4):
            pre=5-j
            seq.append([0]+loops[(h+1)%3]+[0]*pre+loops[h]+loops[(h+2)%3]+[0]*(6-pre)+[0]*5)
    need(all(len(q)==24 and q[9]==i for i,q in enumerate(seq)),'construction')
    return (np.array(seq)[:,:,None]+np.arange(10))%10
def evaluate():
    z=contexts()
    bank=[]
    for p in np.eye(10)[z]:
        c,g,h,x=features(p)
        bank.append([*x.transpose(2,0,1),x[:,:,1]-x[:,:,0],(g@c.T@h-.1)*3])
    bank=clean(np.array(bank))
    need(bank.shape==(10,len(LEAVES),10,10) and (bank==bank[0]).all(),'leaf alias')
    outputs={}
    for key in MODELS:
        p,_=train(bank[:,0],np.eye(10)[z[:,9]],key)
        outputs[key]=len({v.tobytes() for v in p})
    reference=z[:,9]
    counts=[sum(int(n) in c for n in reference[:,i]) for i in range(10) for c in combinations(range(10),3)]
    need(len(counts)==1200 and min(counts)==max(counts)==3,'action count')
    need(len({q.tobytes() for q in reference})==10,'lag15 distinguishes')
    # Three valid profiles. Each one doubly stochastic and realizable by random permutations.
    def biased(site,tok,rho):
        p=np.full((10,10),1/9);p[site]=0;p[:,tok]=0;p[site,tok]=1
        return (1-rho)*.1+rho*p
    truth=biased(0,0,.1)
    a=biased(1,0,.015)
    b=biased(0,0,.30)
    def test(p):
        need(np.allclose(p.sum(0),1) and np.allclose(p.sum(1),1),'marginals')
        top=np.argsort(-p,kind='stable')[:,:3]
        pick=np.take_along_axis(p,top,axis=1).sum(1).argmax()
        # Excess of the expected multiclass Brier over the Bayes value.
        return dict(excess_brier=round(float(((p-truth)**2).sum()/10),9),
                    true_selected_hit=round(float(truth[pick,top[pick]].sum()),9))
    r1,r2=test(a),test(b)
    need(r1['excess_brier']<r2['excess_brier'] and r1['true_selected_hit']<r2['true_selected_hit'],'reversal')
    return dict(scope='SYNTHETIC_ONLY_FIXED_PARAMETERS',histories=len(z),old_distinct_inputs=len({x.tobytes() for x in bank}),
       new_distinct_inputs=len({x.tobytes() for x in reference}),fitted_output_counts=outputs,actions=len(counts),
       min_hits=min(counts),max_hits=max(counts),hidden_copy_mixture=.10,
       old_expected=float(Fraction(3,10)),new_optimal=float(Fraction(9,10)*Fraction(3,10)+Fraction(1,10)),
       loss_reversal={'A':r1,'B':r2})
if __name__=='__main__':print(json.dumps(evaluate(),indent=2))
