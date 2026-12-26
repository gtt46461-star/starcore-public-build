"""Rebuild all source histories for the switch experiment, including the neural selector and family."""
import os
for k in ('OPENBLAS_NUM_THREADS','OMP_NUM_THREADS','MKL_NUM_THREADS'):os.environ[k]='1'
import rebuild32 as data
import switch33 as study
from switch33 import np,need,shared32,family,old,NAMES
from concurrent.futures import ProcessPoolExecutor
import argparse,json

COUNT={'null':64,'fixed10':12,'drift30':12}
def run(x,y,k):
    menu,c,target=data.proposals(x,y,k)
    shared=shared32.replay(menu,c,target)[0][2*shared32.N]
    fresh=family.solve(x,y)[0][:,-1]
    v=np.column_stack([menu[:,:2],shared,fresh])
    q=study.summarize(v,target,c,study.geometry(v))
    raw=old.g.hit(v,target)
    h=np.where(raw[:,:2].sum(1)==0,raw[:,3],raw[:,2])
    return dict(hits=[q[key]['hits'] for key in NAMES],after=int(h.sum()),
          risk_net=q['risk']['gain']-q['risk']['loss'],risk_blocks=q['risk']['by_round'])
def sample(job):
    case,i,ids,k=job
    return case,run(*data.stream(ids,case,3300+i),k)
def main(path,workers):
    (x,y,k),ids=data.calendar(path)
    ref=run(x,y,k)
    need(ref['hits']==[200,198,207,186,199,193,179] and ref['after']==224,'alignment')
    controls={k:[] for k in COUNT}
    with ProcessPoolExecutor(max_workers=workers) as pool:
        for case,r in pool.map(sample,[(c,i,ids,k) for c,n in COUNT.items() for i in range(n)]):controls[case].append(r)
    result={}
    for c,series in controls.items():
        h=np.array([r['hits'] for r in series])
        diff=h[:,2]-h[:,0]
        result[c]=dict(n=600*len(h),totals=dict(zip(NAMES,h.sum(0).tolist())),max_ge207=int((h.max(1)>=207).sum()),
          risk_ge207=int((h[:,2]>=207).sum()),delta_ge7=int((diff>=7).sum()),min_max=[int(diff.min()),int(diff.max())],
          positive=int((diff>0).sum()),retrospective_ge224=int(sum(r['after']>=224 for r in series)),panels=series)
    print(json.dumps(dict(scope='DEV_REBUILT',promotions=0,source=ref,names=NAMES,controls=result),sort_keys=True,indent=2,allow_nan=False))
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('path');p.add_argument('--workers',type=int,default=1)
    a=p.parse_args();main(a.path,a.workers)
