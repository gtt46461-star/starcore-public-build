#!/usr/bin/env python3
"""Run in a disposable copy of the exact 296 inputs. No Android, APK or release actions."""
import argparse, re, hashlib
from host import *
import host,field,window,matrix,gate,evolve,receipts
ROOT=D.parent
PREV=ROOT.with_name(ROOT.name[:-2]+'21')
def snapshot(n):return json.loads((ROOT/'audit'/(n+'.json')).read_bytes())
def check(n,x):
    need(json.dumps(x,sort_keys=True,allow_nan=False)==json.dumps(snapshot(n),sort_keys=True,allow_nan=False),'diff '+n)
    print(n+' matched',flush=True)
def replay(src,report):
    lock=snapshot('source')
    for name,digest in lock.items():
        f=src/name
        need(f.resolve().is_relative_to(src) and not f.is_symlink() and sha(f.read_bytes())==digest,'296 source '+name)
    out={'scope':'HOST_ONLY','release':False,'device':False,'sourceFiles':len(lock)}
    with tempfile.TemporaryDirectory() as td:
        tmp=P(td)
        for name in lock:
            (tmp/name).parent.mkdir(parents=True,exist_ok=True)
            shutil.copyfile(src/name,tmp/name)
        def git(*args):return sp.check_output(['git','-C',td,*map(str,args)]).decode().strip()
        git('init','-q')
        def apply(p,*args):
            git('apply','--check',*args,p)
            git('apply',*args,p)
        apply(PREV/'patch/candidate21.patch','--include=*ResearchContextR30R1.java')
        changes={}
        for p in sorted((ROOT/'patch').glob('*.patch')):
            edits=re.findall(r'^diff --git a/(\S+) b/\1\nindex ([a-f0-9]{40})\.\.([a-f0-9]{40}) ',p.read_text(),re.M)
            need(edits and len(edits)==p.read_text().count('diff --git '),'patch structure')
            for f,a,b in edits:need(f in lock and f not in changes and git('hash-object',f)==a,'patch base '+f)
            apply(p)
            for f,a,b in edits:
                need(git('hash-object',f)==b,'patch output '+f)
                changes[f]=b
        need(len(changes)==6,'patch count')
        out['patchedFiles']=len(changes)
        check('window',dict(before=window.check(src,False),after=window.check(tmp,True)))
        check('matrix',matrix.run(src,tmp))
        check("receipts",receipts.run(src,tmp))
        check('gate',gate.run(src))
        if report:
            stats,rows=field.audit(field.raw(report))
            check('field',stats)
            check('baseline',host.run(src,rows))
            check('deep',host.run(tmp,rows))
            check('number',host.run(tmp,rows,True))
            check('evolution',evolve.test(rows))
        out['rawReportReplayed']=bool(report)
    return out
if __name__=='__main__':
    ap=argparse.ArgumentParser()
    ap.add_argument('--source',type=P,required=True)
    ap.add_argument('--report',type=P)
    args=ap.parse_args()
    print(json.dumps(replay(args.source.resolve(),args.report),sort_keys=True))
