#!/usr/bin/env python3
"""DEV only. Diagnose the Rev27 historical winner, no production decisions, no new labels."""
import sys,json
from pathlib import Path
from hashlib import sha256
import mechanism_lab as lab
from mechanism_lab import need,np
from sensitivity import SEEDS,small
BASE=Path(__file__).resolve().parent
GATES=('all','reference30','reference15','absolute34')
ARMS=('fixed','adaptive')
def read(name,key):
    b=(BASE/name).read_bytes()
    need(sha256(b).hexdigest()==key,'frozen material mismatch')
    return json.loads(b)
def r(x):return round(float(x),9)
def rate(a):return r(a.mean()) if len(a) else None
def freeze(prob,counts,j):
    # Inputs span SELECT + JUDGE + REVIEW, no outcomes. Preserve original actions exactly.
    need(prob.shape==(480,10,10) and np.allclose(prob.sum(2),1) and prob.min()>=0,'shape')
    _,sites,chosen=lab.actions(prob)
    top=np.sort(np.argsort(-prob,kind='stable')[:,:,:3],axis=2)
    quality=np.take_along_axis(prob,top,axis=2).sum(2)
    ix=np.arange(len(prob))
    q=quality[ix,sites]
    need(np.array_equal(chosen,top[ix,sites]) and np.array_equal(q,quality.max(1)),'action')
    # A diagnostic, not a replacement policy. Define near equality explicitly.
    third=np.sort(prob,axis=2)[:,:,-3,None]
    above=(prob-third)>1e-12
    ties=np.abs(prob-third)<=1e-12
    slots=3-above.sum(2)
    inclusion=above+ties*(slots/ties.sum(2))[:,:,None]
    high=(quality.max(1,keepdims=True)-quality)<=1e-12
    need(high[ix,sites].all(),'top site')
    need(np.allclose(inclusion.sum(2),3) and inclusion.min()>=0 and inclusion.max()<=1,'ties')
    rng=np.random.default_rng(29414+j)
    u=rng.random(len(q))
    # Target coverage on 280 development examples, never a quantile of review data.
    ref=sorted(zip(q[:280],u[:280]),reverse=True)
    cut={}
    masks={'all':np.ones(len(prob),bool),'absolute34':q>=.34}
    for fraction in (30,15):
        k=280*fraction//100
        v,w=ref[k-1];name='reference'+str(fraction)
        masks[name]=(q>v)|((q==v)&(u>=w))
        need(masks[name][:280].sum()==k,'gate')
        cut[name]=r(v)
    old=np.zeros_like(prob)
    old[ix[:,None],sites[:,None],chosen]=1
    _,bs,ba=lab.actions(counts)
    base=np.zeros_like(prob)
    base[ix[:,None],bs[:,None],ba]=1
    rows=dict(q=q,sites=sites,inclusion=inclusion,high=high,old=old,base=base,
              site_tie=high.sum(1)>1,label_tie=(ties.sum(2)>slots)[ix,sites],
              exact_label_tie=(np.sort(prob,axis=2)[:,:,-4,None]==third)[ix,sites,0],**masks)
    return cut,{k:v[280:] for k,v in rows.items()}
def measure(f,y):
    need(y.shape==(200,10,10),'isolation')
    ix=np.arange(len(y))
    h=(f['old']*y).sum((1,2)).astype(int)
    b=(f['base']*y).sum((1,2)).astype(int)
    by_site=(f['inclusion']*y).sum(2)
    top=(by_site*f['high']).sum(1)/f['high'].sum(1)
    one=by_site[ix,f['sites']]
    return dict(h=h,b=b,q=f['q'],number=by_site.mean(1),high=top,one=one,
                **{k:f[k] for k in GATES+('site_tie','label_tie','exact_label_tie')})
def auc(v,y):
    # P(out-of-sample hit scores above miss) + half of ties, within a review segment.
    a=v[y==1][:,None];b=v[y==0][None,:]
    return r(((a>b)+.5*(a==b)).mean()) if a.size*b.size else None
def stats(z,g):
    a=z[g];n=int(a.sum());h=z['h'][a];b=z['b'][a];q=z['q'][a]
    hits=int(h.sum());wins=int(sum(h>b));losses=int(sum(h<b))
    need(wins-losses==hits-int(b.sum()),'paired')
    out=dict(n=n,hits=hits,coverage=r(a.mean()),rate=rate(h),avg_forecast=rate(q),
        same_mask_count24_hits=int(b.sum()),won=wins,lost=losses,
        omitted_n=len(a)-n,omitted_hits=int(z['h'][~a].sum()),omitted_rate=rate(z['h'][~a]))
    if n:
        h0=z['number'][a];h1=z['high'][a];h2=z['one'][a]
        out.update(integrated_rate=rate(h1),uniform_site_rate=rate(h0),
            chosen_site_tie_avg=rate(h2),gain_brier=rate((h-.3)**2-(h-q)**2),
            effects_pp=[r(100*x) for x in (h0.mean()-.30,(h1-h0).mean(),(h2-h1).mean(),(h-h2).mean())])
        need(abs(sum(out['effects_pp'])-100*(h.mean()-.3))<1e-6,'additivity')
    return out
def analyze(x,y,game,arm):
    vals=[];epochs=[]
    for j,row in enumerate(game['rounds']):
        w=row[arm]['champion']
        a=j*820+340;b=a+480
        v=lab.execute(w['expression'],{k:lab.clean(t[a:b]) for k,t in x.items()})
        p=lab.infer(v,w['model'],w['weights'])
        c=(x['count'][a:b]/3+.1)*34
        need(np.allclose(c,c.round()),'integer counts')
        cut,f=freeze(p,c.round().astype(int),j)
        changed=p.copy();changed[-1]=.10
        cut2,g=freeze(changed,c.round().astype(int),j)
        need(cut==cut2 and all(np.array_equal(f[k][:-1],g[k][:-1]) for k in f),'future contamination')
        z=measure(f,y[b-200:b])
        need(z['h'].reshape(-1,50).sum(1).tolist()==row[arm]['review']['blocks50'],'saved blocks')
        epochs.append(dict(gates=cut,auc=auc(z['q'],z['h']),rates={k:stats(z,k) for k in GATES}))
        vals.append(z)
    acc={k:np.concatenate([v[k] for v in vals]) for k in vals[0]}
    st={k:stats(acc,k) for k in GATES}
    need(st['all']['same_mask_count24_hits']==185,'simple count baseline')
    return dict(seed=int(game['seed']),epochs=epochs,rates=st,auc=r(np.mean([t['auc'] for t in epochs])),
            max_forecast=r(acc['q'].max()),site_tie=int(acc['site_tie'].sum()),
            label_tie=int(acc['label_tie'].sum()),exact_label_tie=int(acc['exact_label_tie'].sum())),acc
def overview(rows):
    out={}
    for k in GATES:
        groups=[a['rates'][k] for a in rows]
        have=[v for v in groups if v['n']];wh=[v for v in have if v['omitted_n']]
        out[k]=dict(denominators=[v['n'] for v in groups],hits=[v['hits'] for v in groups],
            same_mask_count24_hits=[v['same_mask_count24_hits'] for v in groups],
            defined=len(have),meets_point_34=sum(v['rate']>=.34 for v in have),
            beats_count24=sum(v['hits']>v['same_mask_count24_hits'] for v in have),
            beats_omitted=sum(v['rate']>v['omitted_rate'] for v in wh) if wh else None)
        out[k]["avg_coverage"]=r(np.mean([v["coverage"] for v in groups]))
        if have:
            for stat in ['rate','integrated_rate','avg_forecast','gain_brier','effects_pp']:
                out[k]['avg_'+stat.removeprefix('avg_')]=np.mean([v[stat] for v in have],axis=0).round(8).tolist()
            out[k]['min_max']=[min(v['rate'] for v in have),max(v['rate'] for v in have)]
    out['within_epoch_auc']=r(np.mean([x['auc'] for x in rows]))
    out['max_forecast']=max(x['max_forecast'] for x in rows)
    for item in ('site_tie','label_tie','exact_label_tie'):
        out['mean_'+item]=r(np.mean([x[item] for x in rows]))
    return out
def compare(rec,fix):
    # Only epochs 2 and 3; the 200 common-start observations cannot identify adaptation.
    h=rec['h'][200:];b=fix['h'][200:]
    out={}
    for g in GATES:
        a=rec[g][200:];c=fix[g][200:]
        bands=(a&c,a&~c,~a&c,~a&~c)
        value=(a*(h-.30)-c*(b-.30))
        parts=[int(np.rint(value[m].sum()*10)) for m in bands]
        need(sum(int(m.sum()) for m in bands)==400 and parts[-1]==0 and abs(sum(parts)/10-value.sum())<1e-8,'decomposition')
        out[g]=dict(support=[int(m.sum()) for m in bands],delta_tenths=parts,net_tenths=sum(parts),
            recursive=[int(h[a].sum()),int(a.sum())],fixed=[int(b[c].sum()),int(c.sum())])
    return out
def main(fn):
    saved=read('mechanism.json','5205af03b108c0b1ad5b5d57b2652b4f2ce8006a990c9e9469b61530c18da7ea')
    sens=read('sensitivity.json','4b900b63276fdacf85a41f1380f9d23d0093f765b19ace86dbcd23f5466231fd')
    need(sha256(Path(lab.__file__).read_bytes()).hexdigest()=='a89b7a61b22c13b07dc9d92ce87a6e0effb52cf289f73437fdef34b506b88bb2','lab mismatch')
    x,y,_,_=lab.checked_data(fn)
    # Analytic controls for uniform tie resolution and a positive confidence discriminator.
    tie=np.ones((480,10,10))*.1
    _,f=freeze(tie,np.ones_like(tie,dtype=int),0)
    z=measure(f,y[:200])
    need(np.allclose(z['number'],.30) and np.allclose(z['high'],.30),'null')
    need(auc(np.array([1,0]),np.array([1,0]))==1 and auc(np.ones(2),np.array([1,0]))==.5,'auc')
    book={a:[] for a in ARMS};comparisons=[]
    for i,seed in enumerate(SEEDS):
        game=lab.run_duel(x,y,seed) if i else saved['series']['retained']
        need(small(game)==sens['summary']['retained']['per_seed'][i],'old score')
        curves={}
        for arm in ARMS:
            table,curves[arm]=analyze(x,y,game,arm)
            book[arm].append(table)
        comparisons.append(compare(curves['adaptive'],curves['fixed']))
    after={}
    for g in GATES:
        ts=[v[g] for v in comparisons];ds=[t['net_tenths'] for t in ts]
        after[g]=dict(w_t_l=[sum(v>0 for v in ds),ds.count(0),sum(v<0 for v in ds)],
            average_pp=r(np.mean(ds)/40),components_pp=(np.mean([t['delta_tenths'] for t in ts],0)/40).round(9).tolist(),
            mean_support=np.mean([t['support'] for t in ts],0).tolist(),by_seed=ts)
    return dict(scope='DEV_414_REUSED_WINNERS_ONLY',review_targets=600,seeds=SEEDS,later_400=after,
         terms=['number_vs_uniform','site_vs_mean','old_site_vs_integrated','old_labels_vs_integrated_at_old_site'],
         overview={k:overview(v) for k,v in book.items()},primary={k:v[0] for k,v in book.items()},
         controls='null tie, AUC, suffix invariance and historical score parity')
if __name__=='__main__':print(json.dumps(main(sys.argv[1]),indent=2,sort_keys=True,allow_nan=False))
