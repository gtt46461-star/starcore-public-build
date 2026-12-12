"""Reproduce a candidate from a pinned baseline. No signing, publishing, device writes, or real decisions."""
from pathlib import Path as P
from hashlib import sha256
import argparse, concurrent.futures, json, os, subprocess, sys, tempfile
D=P(__file__).resolve().parents[1]
REV16=D.with_name('STARCORE_R34_4_FIELD294_REV16')
BASE='3d1743718be7905fd700856f6a336e26afe9f7c9'
def require(flag,msg):
    if not flag:raise ValueError(msg)
def h(p):return sha256(p.read_bytes()).hexdigest()
def git(p,*args):
    return subprocess.check_output(['git','-C',str(p),*map(str,args)],text=True).strip()
def check():
    seen=set(['SHA256SUMS'])
    for row in (D/'SHA256SUMS').read_text().splitlines():
        digest,name=row.split('  ',1)
        f=D/name
        require(name not in seen and f.resolve().is_relative_to(D) and not f.is_symlink() and h(f)==digest,name)
        seen.add(name)
    require({p.relative_to(D).as_posix() for p in D.rglob('*') if p.is_file() and '__pycache__' not in p.parts}==seen,'untracked files in plan')
def py(script,*args):
    return [sys.executable,'-B',str(script),*map(str,args)]
def read(p):return json.loads(p.read_text())
def run_json(script,*args):
    return json.loads(subprocess.check_output(py(script,*args),text=True))
def run_tests(source,patched,expect):
    def test(g):
        out=subprocess.run(py(D/g/'test.py','--source',source),capture_output=True,text=True)
        require(out.returncode==(0 if patched else 1),g+' unexpected return '+out.stderr[-500:])
        if g=='lanes' and not patched and not out.stdout.strip():
            require(out.stderr.strip()=='OW05 original whole-queue early return disabled shared owners','negative control failure')
            val=dict(reason=out.stderr.strip())
        else:
            if not out.stdout.strip():raise ValueError(g+' missing data '+out.stderr[-500:])
            val=json.loads(out.stdout)
        expected=expect[g]['candidate' if patched else 'base']
        require(val==expected,g+' changed results, re-review: '+str(val)[:300])
        return g
    with concurrent.futures.ThreadPoolExecutor(max_workers=3) as group:
        return list(group.map(test,sorted(expect)))
def patch(app,out,android,summary):
    require(not out.exists() and not out.is_symlink(),'use an absent output directory')
    require(not out.resolve().is_relative_to(app) and not out.resolve().is_relative_to(D),'output must be separate')
    subprocess.run(['git','-C',str(app),'worktree','add','--detach','--quiet',str(out),BASE],check=True)
    files=read(D/'patch/files.json')
    manifest=read(D/'patch/identity.json')
    require(git(out,'rev-parse','HEAD^{tree}')==manifest['baseTree'],'wrong source tree')
    def audit(key):
        for f,row in files.items():
            path=out/f
            require(path.resolve().is_relative_to(out) and not path.is_symlink(),f)
            require((h(path) if path.exists() else None)==row[key],key+' '+f)
    audit('before')
    ref=read(D/'audit/cases.json')
    require(set(ref)=={k['group'] for k in files.values()}-{'binding'},'uncovered group')
    summary['reproduced']=run_tests(out,False,ref)
    delta=D/'patch/candidate.patch'
    git(out,'apply','--index','--check','--whitespace=error',delta)
    git(out,'apply','--index','--whitespace=error',delta)
    audit('after')
    require(set(git(out,'diff','--cached','--name-only','HEAD').splitlines())==set(files),'patch set')
    require(git(out,'write-tree')==manifest['candidateTree'],'candidate tree drift')
    git(out,'diff','--cached','--check')
    for script in ['r926_release_manifest','r967_semantic_identity']:
        subprocess.run(py(out/('scripts/'+script+'.py'),'--check'),cwd=out,check=True,stdout=sys.stderr)
    semantic=read(out/'app/build/generated/r967/semantic_manifest.json')
    require(semantic['training_rule_sha256']==manifest['rule'] and manifest['rule']!=manifest['oldRule'],'unbound rule')
    require(not semantic.get('compatible_predecessor_rules_sha256'),'forbidden rule migration')
    summary['corrected']=run_tests(out,True,ref)
    if android:
        summary['compile']=run_json(D/'tools/compile17.py','--source',out,'--android',android)
        require(run_json(D/'trace/test.py','--source',out,'--android',android)['androidHelperCompile'],'test helper')
        summary['instrumentationHelperTypecheck']=True
    audit('after')
    require(not git(out,'diff','--name-only') and git(out,'write-tree')==manifest['candidateTree'],'post-test change')
    summary['tree']=manifest['candidateTree']
def main():
    if not __debug__:raise SystemExit('disable Python optimization')
    p=argparse.ArgumentParser()
    for k in ['source','keep','android','field']:
        p.add_argument('--'+k,type=P)
    a=p.parse_args()
    check()
    old=run_json(REV16/'tools/verify16.py')
    require(old['verified'] and old['cases']==1504,'prior plan')
    require(run_json(D/'audit/wave17.py','selftest')==read(D/'audit/results17.json'),'final object regression')
    summary=dict(contracts=old['cases'],syntheticGate=True,field=False,compile=None,device='NOT_RUN',publishedAPK=False,scope='PLAN_AND_HOST_ONLY')
    if a.field:
        require(run_json(D/'history/history17.py','--field',a.field.resolve())==read(D/'history/aggregate.json'),'294 history changed')
        summary['field']=True
    if a.source:
        repo=a.source.resolve()
        require(git(repo,'rev-parse',BASE+'^{commit}')==BASE,'baseline unavailable')
        android=a.android.resolve(strict=True) if a.android else None
        if a.keep:
            patch(repo,a.keep.resolve(),android,summary)
        else:
            with tempfile.TemporaryDirectory() as d:
                tmp=P(d)/'candidate'
                try:patch(repo,tmp,android,summary)
                finally:
                    if (tmp/'.git').is_file():git(repo,'worktree','remove','--force',tmp)
    elif a.keep or a.android:raise SystemExit('--keep and --android require --source')
    print(json.dumps(summary,indent=2,ensure_ascii=False))
if __name__=='__main__':main()
