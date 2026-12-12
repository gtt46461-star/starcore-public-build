#!/usr/bin/env python3
import argparse, hashlib, json, sys, importlib.util
from pathlib import Path
sys.dont_write_bytecode=True
ROOT=Path(__file__).resolve().parents[1]
PREFIX='STARCORE_R34_4_FIELD294_REV'
def module(n,f):
    s=importlib.util.spec_from_file_location(n,f)
    m=importlib.util.module_from_spec(s)
    sys.modules[n]=m
    s.loader.exec_module(m)
    return m
prev=module('wave19_parent',ROOT.with_name(PREFIX+'19')/'tools/wave19.py')
g,v,gate,ensure=prev.g,prev.v,prev.gate,prev.ensure
proof=module('source_guard20',ROOT/'gate/guard.py')
oldplan,oldcases,oldreports=prev.plan,prev.cases,prev.reports

def plan(repo, commit):
    original = oldplan(repo, commit)
    folder = 'construction/plans/'+PREFIX+'20/'
    manifest = ROOT/'SHA256SUMS'
    ensure(g.git(repo, 'show', commit+':'+folder+'SHA256SUMS') == manifest.read_bytes(),
           'revision 20 manifest differs from committed plan')
    tracked = {}
    for row in g.git(repo, 'ls-tree', '-rz', commit, '--', folder).split(b'\0'):
        if not row:
            continue
        spec, path = row.split(b'\t', 1)
        mode, kind, blob = spec.split()
        ensure(kind == b'blob' and mode in (b'100644', b'100755'), 'non-file in plan')
        tracked[path.decode()[len(folder):]] = blob.decode()
    seen = {'SHA256SUMS'}
    for line in manifest.read_text(encoding='utf8').splitlines():
        h, name = line.split('  ', 1)
        p = ROOT/name
        ensure(name not in seen and p.resolve().is_relative_to(ROOT) and p.is_file()
               and not p.is_symlink() and g.digest(p)==h, 'revision 20 member '+name)
        seen.add(name)
        buf = p.read_bytes()
        ensure(hashlib.sha1(b'blob '+str(len(buf)).encode()+b'\0'+buf).hexdigest()==tracked.get(name),
               'uncommitted revision 20 member '+name)
    ensure(seen == set(tracked) and 'tools/wave20.py' in seen, 'incomplete revision 20 inventory')
    return {**original, 'planSha256': g.digest(manifest)}

def cases(base,job,spec):
    original=oldcases(base,job,spec)
    proof.enforce_cases(base,job,spec,v,gate)
    return original

def reports(base,job,spec):
    original=oldreports(base,job,spec)
    ensure(proof.enforce_reports(base,job,spec,v,gate)==7,'expected two exports and five preserved archives')
    return original

def run():
    prev.plan,prev.cases,prev.reports=plan,cases,reports
    res=prev.run()
    if res.get('status')=='WORKLIST_ONLY':
        module('remap20',ROOT/'tools/anchors20.py').attach(res)
        work=g.load(ROOT/'audit/work20.json')
        latest={k:v for k,v in work.items() if v['wave']==res['wave']}
        ensure(set(latest)==set(res['cards']),'partial adjustment')
        for k,entry in latest.items():
            ensure(all((ROOT/f).is_file() for f in entry['sources']), k)
            res['actions'][k]+='\n修订20追加　'+entry['change']+'\n验收　'+entry['proof']
        res['revision20']=latest
    return res

if __name__=='__main__':
    try:print(json.dumps(run(),ensure_ascii=False,indent=2))
    except Exception as e:sys.exit('NOT_VERIFIED: '+type(e).__name__+' '+str(e))
