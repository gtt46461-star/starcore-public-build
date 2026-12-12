#!/usr/bin/env python3
"""Check all REV18 entries. With --report, reopen the fixed original and recompute all eight audits."""
import sys, argparse, json, tempfile, subprocess as sp, io, zipfile, hashlib
from pathlib import Path as P
ROOT=P(__file__).resolve().parents[1]
OLD=ROOT.with_name('STARCORE_R34_4_FIELD294_REV17')
RAW='48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264'
SUITES='registry reads timeline writer research chart ability gates'.split()
def require(x,why):
 if not x:raise ValueError(why)
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def run(*cmd):return sp.check_output(list(map(str,cmd)))
def py(*args):return json.loads(run(sys.executable,'-B',*args))
def git(p,*cmd):return run('git','-C',p,*cmd).decode().strip()
def manifest():
 files={'SHA256SUMS'}
 for row in (ROOT/'SHA256SUMS').read_text().splitlines():
  h,n=row.split('  ',1);p=ROOT/n
  require(n not in files and p.resolve().is_relative_to(ROOT) and not p.is_symlink() and sha(p)==h,n)
  files.add(n)
 require(files=={p.relative_to(ROOT).as_posix() for p in ROOT.rglob('*') if p.is_file() and '__pycache__' not in p.parts},'extra or missing plan file')
 return len(files)-1
def raw(path,out):
 require(sha(path)==RAW,'wrong field archive')
 with zipfile.ZipFile(path) as z:
  names=[n for n in z.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip')]
  require(len(names)==1 and not z.testzip(),'outer integrity')
  buf=z.read(names[0])
 with zipfile.ZipFile(io.BytesIO(buf)) as z:
  require(len(z.namelist())==len(set(z.namelist()))==91 and sum(p.file_size for p in z.infolist())==125888207,'member inventory')
  for n in z.namelist():
   require(P(n).name==n and n not in ('.','..') and '\\' not in n,'path')
   (out/n).write_bytes(z.read(n))
def compare(repo,trial):
 cfg=json.loads((OLD/'patch/identity.json').read_text())
 for folder,what in [(repo,'baseTree'),(trial,'candidateTree')]:
  require(git(folder,'rev-parse','HEAD')==cfg['base'] and git(folder,'write-tree')==cfg[what],'tree '+what)
  require(not git(folder,'diff','--name-only'),'unstaged changes')
  require(not git(folder,'ls-files','--others','--exclude-standard','--','app/src/main'),'untracked source')
 for n,d in json.loads((OLD/'patch/files.json').read_text()).items():
  for folder,k in [(repo,'before'),(trial,'after')]:
   p=folder/n
   require((sha(p) if p.is_file() else None)==d[k],n)
def main():
 require(not sys.flags.optimize,'disable optimization')
 ap=argparse.ArgumentParser()
 for n in ['source','candidate','report']:ap.add_argument('--'+n,type=P)
 a=ap.parse_args()
 require(len([e for e in vars(a).values() if e]) in (0,3),'supply all three paths or none')
 summary={'entries':manifest(),'android':'NOT_RUN_BY_THIS_TOOL','business':'NOT_ACCEPTED','recomputed':[]}
 old=py(OLD/'tools/replay17.py')
 require(old['contracts']==1504 and old['syntheticGate'],'prior regression')
 specs=[py(ROOT/'tools/wave18.py','work','W%02d'%k) for k in range(1,11)]
 keys=[c['key'] for b in specs for c in b['cases']]
 require(len(keys)==len(set(keys))==1504,'work')
 require(sum(k.removeprefix('FINAL/').startswith(('CHECK/','METRIC/')) for k in keys)==275,'gate scope')
 summary.update(waves=len(specs),contracts=len(keys),reportKeys=275)
 for name in SUITES:json.loads((ROOT/'audit'/(name+'.json')).read_text())
 require(run(sys.executable,'-B',ROOT/'tools/index18.py')==(ROOT/'INDEX.html').read_bytes(),'stale HTML')
 if a.report:
  compare(a.source,a.candidate)
  with tempfile.TemporaryDirectory() as d:
   raw(a.report,P(d))
   for name in SUITES:
    args=['--plan',OLD] if name in ('gates','registry') else []
    result=py(ROOT/name/'test.py','--source',a.source.resolve(),'--candidate',a.candidate.resolve(),'--field',d,*args)
    canonical=lambda v:json.dumps(v,sort_keys=True,allow_nan=False,separators=(',',':'))
    require(canonical(result)==canonical(json.loads((ROOT/'audit'/(name+'.json')).read_text())),'replay drift '+name)
    summary['recomputed'].append(name)
 return summary
if __name__=='__main__':print(json.dumps(main(),sort_keys=True,indent=2))
