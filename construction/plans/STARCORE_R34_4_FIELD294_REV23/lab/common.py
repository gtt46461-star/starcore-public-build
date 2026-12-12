from pathlib import Path as P
import sys,hashlib,subprocess as sp,tempfile,shutil,json,contextlib
R=P(__file__).resolve().parents[1]
P22=R.with_name(R.name[:-2]+'22')
P21=R.with_name(R.name[:-2]+'21')
sys.path.insert(0,str(P22/'lab'))
import host,field
J,V,part,need=host.J,host.V,host.part,field.need
def read(p):return json.loads(p.read_bytes())
def filehash(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def git(base,*opts):return sp.check_output(['git','-C',base,*opts]).decode().strip()
def checked(src):
    src=src.resolve()
    lock=read(P22/'audit/source.json')
    lock.update(read(R/"audit/additional.json"))
    for name,digest in lock.items():
        f=src/name
        need(f.resolve().is_relative_to(src) and not f.is_symlink() and filehash(f)==digest,'source '+name)
    return lock
def apply(base,p,*opts):
    git(base,'apply','--check',*opts,p)
    git(base,'apply',*opts,p)
@contextlib.contextmanager
def staged(src):
    lock=checked(src)
    with tempfile.TemporaryDirectory() as temp:
        base=P(temp);git(base,'init','-q')
        for name in lock:
            (base/name).parent.mkdir(parents=True,exist_ok=True)
            shutil.copyfile(src/name,base/name)
        apply(base,P21/'patch/candidate21.patch','--include=*ResearchContextR30R1.java')
        for p in sorted((P22/'patch').glob('*.patch')):apply(base,p)
        for f,row in read(P22/'audit/patches.json').items():
            need(git(base,'hash-object',f)==row['resultBlob'],'prior '+f)
        yield base
