#!/usr/bin/env python3
"""Reopen only the audited originals. No Android write, signing, deployment or formal decision."""
import argparse,concurrent.futures,contextlib,hashlib,importlib.util,json,subprocess as sp,sys,tempfile
from pathlib import Path as P
D=P(__file__).resolve().parents[1]
PRE='STARCORE_R34_4_FIELD294_REV'
R17=D.with_name(PRE+'17')
R20=D.with_name(PRE+'20')
R18=D.with_name(PRE+'18')
def load(name,file):
 m=importlib.util.spec_from_file_location(name,file)
 obj=importlib.util.module_from_spec(m)
 m.loader.exec_module(obj)
 return obj
old=load('verify18',R18/'tools/verify18.py')
r17=load('replay17',R17/'tools/replay17.py')
def run(*a):return sp.check_output([str(k) for k in a])
def git(dir,*a):return run('git','-C',dir,*a).decode().strip()
def py(file,*a):return json.loads(run(sys.executable,'-B',file,*a))
def read(p):return json.loads(p.read_bytes())
def h(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def need(ok,why):
 if not ok:raise ValueError(why)
def check(p,v):
 canonical=lambda a:json.dumps(a,allow_nan=False,sort_keys=True,separators=(',',':'))
 need(canonical(read(p))==canonical(v),'drift '+p.name)
def manifest():
 names={'SHA256SUMS'}
 for row in (D/'SHA256SUMS').read_text().splitlines():
  key,name=row.split('  ',1)
  p=D/name
  need(name not in names and p.resolve().is_relative_to(D) and not p.is_symlink() and h(p)==key,'member '+name)
  names.add(name)
 need({x.relative_to(D).as_posix() for x in D.rglob('*') if x.is_file() and '__pycache__' not in x.parts}==names,'inventory')
 return len(names)-1
@contextlib.contextmanager
def tempwork(repo,dir):
 git(repo,'worktree','add','--detach','--quiet',dir,r17.BASE)
 try:yield dir
 finally:git(repo,'worktree','remove','--force',dir)
def apply(dir,*inputs):
 for f in inputs:
  git(dir,'apply','--index','--check','--whitespace=error',f)
  git(dir,'apply','--index','--whitespace=error',f)
 git(dir,'diff','--cached','--check')
 return git(dir,'write-tree')
def audit(tree,cfg):
 need(git(tree,'write-tree')==cfg['after'] and not git(tree,'diff','--name-only'),'combined candidate')
 names=git(tree,'diff','--name-only','--cached',cfg['before'],'--').splitlines()
 need(set(names)==set(cfg['files']),'unexpected incremental change')
 for k in names:need(h(tree/k)==cfg['files'][k]['after'],k)
 sem=read(tree/'app/build/generated/r967/semantic_manifest.json')
 need(sem['training_rule_sha256']==cfg['rule']!=cfg['oldRule'],'rule')
def suite(name,repo,pre,field,inputs):
 z=py(D/name/'test.py','--source',repo,'--candidate',pre,'--plan',R20,'--field',field,*(['--originals',inputs] if name in ['compare','replay','lab'] else []))
 check(D/'audit'/(name+'.json'),z)
 return name
def main():
 need(not sys.flags.optimize,'disable optimization')
 ap=argparse.ArgumentParser()
 ap.add_argument('--vm',action='store_true')
 for n in ['source','report','android','plan-repo']:ap.add_argument('--'+n,type=P)
 a=ap.parse_args()
 need(bool(a.source)==bool(a.plan_repo) and (not a.vm or a.source),'provide --plan-repo alongside the originals')
 need(bool(a.source)==bool(a.report) and (not a.android or a.source),'provide --source with --report')
 out=dict(scope='HOST_ONLY',device=False,release=False,entries=manifest(),recomputed=[],typeChecked=False)
 need(run(sys.executable,'-B',D/'tools/index21.py')==(D/'INDEX.html').read_bytes(),'stale index')
 need(py(R20/'tools/verify20.py')['contracts']==1504,'original')
 waves=[py(D/'tools/wave21.py','work','W%02d'%i) for i in range(1,11)]
 need([len(w['cases'])for w in waves]==[80,38,69,96,30,84,171,237,177,522],'wave sizes')
 need(sum(len(w['revision21']) for w in waves)==31 and len({k for w in waves for k in w['capture19']})==1504,'inheritance')
 check(D/'audit/review.json',py(D/'tools/review21.py'))
 out.update(contracts=1504,cards=31,verifiedHostControls=['comparison','priorPlan'],vm=False)
 if not a.source:return out
 repo=a.source.resolve();need(git(repo,'rev-parse','HEAD')==r17.BASE,'use a clean 296 checkout')
 need(not git(repo,'status','--porcelain','--untracked-files=normal'),'unexpected change to source checkout')
 cfg=read(D/'patch/identity.json')
 with tempfile.TemporaryDirectory() as work:
  folder=P(work)
  field=folder/'private';field.mkdir()
  old.raw(a.report.resolve(),field)
  inputs=folder/'originals'
  check(D/'audit/originals.json',py(D/'origin/originals.py','--repo',a.plan_repo.resolve(),'--out',inputs))
  with tempwork(repo,folder/'single') as single,tempwork(repo,folder/'parts') as parts:
   need(apply(single,D/'patch/candidate21.patch')==cfg['after'],'one-step apply')
   need(apply(parts,R20/'patch/candidate20.patch')==cfg['before'],'prior apply')
   need(read(R20/'patch/identity.json')['after']==cfg['before'],'predecessor')
   for k,row in cfg['files'].items():need((h(parts/k) if (parts/k).exists() else None)==row['before'],'before '+k)
   if a.android:
    jar=a.android.resolve(strict=True)
   names=['legacy','controls','compare','gen','consumer','slice']
   if a.vm:names=['replay','lab']+names
   with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
    out['recomputed']=list(pool.map(lambda n:suite(n,repo,parts,field,inputs),names))
   out['vm']=a.vm
   need(apply(parts,*[D/k for k in ('gen/gen.patch','consumer/consumer.patch','consumer/score.patch','patch/identity.patch')])==cfg['after'],'incremental apply')
   for tree in (single,parts):audit(tree,cfg)
   check(D/'audit/anchors.json',py(D/'tools/anchors21.py',repo,single))
   updated=[x for i in range(1,11) for x in py(D/'tools/wave21.py','work','W%02d'%i,'--source',single)['anchors'] if x['state']=='REMAP_REQUIRED']
   need(len(updated)==335 and all(x['review21']['candidateBlob']==x.get('currentBlob') for x in updated),'anchor handoff')
   out['remapped']=len(updated)
   for script in ['r926_release_manifest','r967_semantic_identity']:
    sp.run([sys.executable,'-B','scripts/'+script+'.py','--check'],cwd=single,check=True,stdout=sys.stderr)
   out['priorTests']=r17.run_tests(single,True,read(R17/'audit/cases.json'))
   if a.android:
    check(D/'audit/compile.json',py(R17/'tools/compile17.py','--source',single,'--android',jar))
    check(D/'audit/trace.json',py(R17/'trace/test.py','--source',single,'--android',jar))
    out['typeChecked']=True
   audit(single,cfg)
   out.update(sameTree=cfg['after'],files=len(git(single,'diff','--cached','--name-only','HEAD').splitlines()))
 return out
if __name__=='__main__':print(json.dumps(main(),ensure_ascii=False,indent=2,sort_keys=True))
