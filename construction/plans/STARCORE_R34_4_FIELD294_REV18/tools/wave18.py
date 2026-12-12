#!/usr/bin/env python3
"""One CLI for W01..W10. Add semantic receipt checks to the complete REV17 pipeline."""
import hashlib, json, sys, importlib.util
from pathlib import Path
sys.dont_write_bytecode=True
ROOT=Path(__file__).resolve().parents[1]
PREFIX='STARCORE_R34_4_FIELD294_REV'
module=importlib.util.spec_from_file_location('report18',ROOT/'gates/test.py')
gate=importlib.util.module_from_spec(module)
module.loader.exec_module(gate)
v=gate.load_plan(ROOT.with_name(PREFIX+'17'))
g=v.g
ensure=v.ensure
previous_reports=g.verify_reports

def plan(repo, commit):
    original = v.plan(repo, commit)
    folder = 'construction/plans/'+PREFIX+'18/'
    manifest = ROOT/'SHA256SUMS'
    ensure(g.git(repo, 'show', commit+':'+folder+'SHA256SUMS') == manifest.read_bytes(),
           'revision 18 manifest differs from committed plan')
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
               and not p.is_symlink() and g.digest(p)==h, 'revision 18 member '+name)
        seen.add(name)
        buf = p.read_bytes()
        ensure(hashlib.sha1(b'blob '+str(len(buf)).encode()+b'\0'+buf).hexdigest()==tracked.get(name),
               'uncommitted revision 18 member '+name)
    ensure(seen == set(tracked) and 'tools/wave18.py' in seen, 'incomplete revision 18 inventory')
    return {**original, 'planSha256': g.digest(manifest)}

def cases(base,job,spec):
    prior=v.cases(base,job,spec)
    gate.enforce_cases(base,job,spec,v)
    return prior

def reports(base,job,spec):
    prior=previous_reports(base,job,spec)
    gate.enforce_reports(base,job,spec,v)
    return prior

def run():
    g.plan=plan
    g.cases=cases
    g.verify_reports=reports
    result=g.main()
    if result.get('status')=='WORKLIST_ONLY':
        additions=g.load(ROOT/'audit/work18.json')
        extra={k:x for k,x in additions.items() if x['wave']==result['wave']}
        ensure(set(extra)==set(result['cards']),'missing adjustments')
        for k,row in extra.items():
            ensure(all((ROOT/i).is_file() for i in row['sources']),k)
            result['actions'][k]+='\n修订18追加　'+row['change']+'\n反测　'+row['acceptance']
        result['revision18']=extra
        result['reportRoleKeys']=[r['key'] for r in gate.rows(result)]
    return result

if __name__=='__main__':
    try: print(json.dumps(run(),ensure_ascii=False,indent=2))
    except Exception as e: sys.exit('NOT_VERIFIED: '+type(e).__name__+' '+str(e))
