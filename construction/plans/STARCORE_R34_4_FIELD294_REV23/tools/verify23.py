#!/usr/bin/env python3
"""Plan and reproducibility checks only. Never issue production status from this program."""
import argparse,hashlib,json,sys,subprocess as sp,re
from pathlib import Path as P
sys.dont_write_bytecode=True
import selftest,scenarios
root=P(__file__).resolve().parents[1]
old=root.with_name(root.name[:-2]+'22')
def need(v,msg):
    if not v:raise ValueError(msg)
def read(n):return json.loads((root/'audit'/(n+'.json')).read_bytes())
def run(*args):return sp.check_output([sys.executable,'-B',*map(str,args)])
def scan():
    names={'SHA256SUMS'}
    for line in (root/'SHA256SUMS').read_text().splitlines():
        sha,f=line.split('  ',1);p=root/f
        need(f not in names and p.resolve().is_relative_to(root) and p.is_file() and not p.is_symlink()
             and hashlib.sha256(p.read_bytes()).hexdigest()==sha,'hash '+f)
        names.add(f)
    need(names=={p.relative_to(root).as_posix() for p in root.rglob('*') if p.is_file() and '__pycache__' not in p.parts},'inventory')
    for f in root.glob('*.md'):
        for href in re.findall(r'\]\(([^)#]+)(?:#[^)]*)?\)',f.read_text()):
            need((root/href).exists(),str(f)+' broken link '+href)
    return len(names)
def verify():
    ap=argparse.ArgumentParser()
    ap.add_argument('--source',type=P);ap.add_argument('--report',type=P)
    args=ap.parse_args()
    need(args.source or not args.report,'missing source')
    total=scan()
    prior=json.loads(run(old/'tools/verify22.py'))
    need(prior['cards']==31 and prior['contracts']==1504,'prior')
    wvs=[json.loads(run(root/'tools/wave23.py','work','W%02d'%i))for i in range(1,11)]
    sizes=[len(w['cases'])for w in wvs]
    need(sizes==[80,38,69,96,30,84,171,237,177,522] and len({k for w in wvs for k in w['capture19']})==1504,'keys')
    need([c for w in wvs for c in w['cards']]==list(read('scenarios')),'cards')
    for w in wvs:
        need(set(w['revision23'])==set(w['revision22'])==set(w['cards']) and w['status']=='WORKLIST_ONLY','old detail')
        for k,v in w['revision23'].items():
            need(v==read('scenarios')[k] and v['measure']==w['revision22'][k]['measure'],'binding '+k)
    a=selftest.run();need([a[k]for k in ('accepted','oldUnboundAccepted','rejected','total','pinned')]==[31,31,316,1562,892],'shape')
    c=read('clock');p=c['plan']
    need(c['gridMaterializedRows']==p['train']+p['select']+p['skipped']==4924 and c['denseReadback']==2777
         and p['skipped']==2147 and c['gridFeatureDifference']==1745 and c['flipViolations']==0 and c['flips']==25,'calendar')
    b=read('book')
    need(len(b['registry'])==len(b['cp12'])==20 and sum(x['specs'] for x in b['cp12'].values())==91 and
        sum(x['checkpoints'] for x in b['cp12'].values())==49 and b['r952']['joinedFeedbackHash']==48,'book')
    x=read('cross')['after']
    need(x['crossNew']==120 and x['crossUnique']==50 and x['crossOutsideSet']==0 and not
         any(x[n] for n in 'badMutation crossCollapsed crossSelfAccepted contextDrift invalidR02 foreignR01 nestedCollapsed'.split()),'cross')
    d=read('discover')
    need(d['observationLabelsRotatedWithoutReselection'] and d['frequencyHits'][-1]==260 and d['seedHits'][-1]==280,'baselines')
    for r,n,h in zip(d['rounds'],[140,132,111],[237,236,234],strict=True):
        need(r['distinct']==n and r['hits'][-1]==h and r['invalidOrRegistered']+r['repeatBehavior']+n==r['proposals']==140,'generation')
        for p in ('left','right','frequency128','seedChampion'):
            y=r[p];need(h-y['otherHits']==y['onlyChild']-y['onlyOther'] and sum(y['childQuarters'])==h,'paired')
    q=read('index')
    need(q['missingCellRejected']==[w['wave'] for w in wvs] and list(q['accepted'].values())==[3*n for n in sizes],'integration')
    locked=set(read('additional'))|set(scenarios.get(old,'source'))
    need(len(locked)==127 and all(x.endswith('.java') for x in locked),'files')
    info=dict(cards=31,contracts=sum(sizes),perWave=sizes,roleRecords=3*sum(sizes),members=total,probe=a,
              device=False,release=False,sourceReplayed=False,reportReplayed=False,scope='PLAN_ONLY')
    if args.source:
        log=run(root/'lab/reproduce.py',args.source,*([args.report] if args.report else [])).decode().splitlines()
        info.update(replay=json.loads(log[-1]),sourceReplayed=True,reportReplayed=bool(args.report),checks=log[:-1],scope='PLAN_AND_HOST_ONLY')
    return info
if __name__=='__main__':print(json.dumps(verify(),indent=2,sort_keys=True))
