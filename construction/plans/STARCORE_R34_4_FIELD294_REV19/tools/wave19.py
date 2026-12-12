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
a=module('workplan18',ROOT.with_name(PREFIX+'18')/'tools/wave18.py')
v,g,gate,ensure=a.v,a.g,a.gate,a.ensure
chain=module('chain19',ROOT/'chain/guard.py')
report=module('report19',ROOT/'report/guard.py')
sim=module('capture19',ROOT/'sim/guard.py')

def plan(repo, commit):
    original = a.plan(repo, commit)
    folder = 'construction/plans/'+PREFIX+'19/'
    manifest = ROOT/'SHA256SUMS'
    ensure(g.git(repo, 'show', commit+':'+folder+'SHA256SUMS') == manifest.read_bytes(),
           'revision 19 manifest differs from committed plan')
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
               and not p.is_symlink() and g.digest(p)==h, 'revision 19 member '+name)
        seen.add(name)
        buf = p.read_bytes()
        ensure(hashlib.sha1(b'blob '+str(len(buf)).encode()+b'\0'+buf).hexdigest()==tracked.get(name),
               'uncommitted revision 19 member '+name)
    ensure(seen == set(tracked) and 'tools/wave19.py' in seen, 'incomplete revision 19 inventory')
    return {**original, 'planSha256': g.digest(manifest)}

def cases(base,job,spec):
    prior=a.cases(base,job,spec)
    report.enforce_cases(base,job,spec,v,gate)
    sim.enforce(base,job,spec,v,gate)
    return prior

def reports(base,job,spec):
    prior=a.reports(base,job,spec)
    report.enforce_reports(base,job,spec,v,gate)
    return prior

def run():
    g.plan=plan
    g.cases=cases
    g.verify_reports=reports
    chain.install(g)
    check_hash=None
    if 'index' in sys.argv[1:]:
        ap=argparse.ArgumentParser(add_help=False,allow_abbrev=False)
        ap.add_argument('mode')
        ap.add_argument('wave')
        for name in ('source','evidence','build-tools','plan-repo','field-dir','plan-commit'):
            ap.add_argument('--'+name)
        args=ap.parse_args()
        if args.mode=='index' and args.evidence:
            spec=g.specs(args.wave)
            check_hash=sim.preflight(g,g.folder(Path(args.evidence),args.wave),spec,cases)
    result=g.main()
    if check_hash is not None:ensure(result['hash']==check_hash,'index modified during validation')
    if result.get('status')=='WORKLIST_ONLY':
        additions=g.load(a.ROOT/'audit/work18.json')
        extra={k:x for k,x in additions.items() if x['wave']==result['wave']}
        ensure(set(extra)==set(result['cards']),'missing adjustments')
        for k,row in extra.items():
            ensure(all((a.ROOT/i).is_file() for i in row['sources']),k)
            result['actions'][k]+='\n修订18追加　'+row['change']+'\n反测　'+row['acceptance']
        result['revision18']=extra
        result['reportRoleKeys']=[r['key'] for r in gate.rows(result)]
        module('anchors19',ROOT/'tools/anchors19.py').attach(result)
        current=g.load(ROOT/'audit/work19.json')
        now={c:current[c] for c in result['cards']}
        for k,item in now.items():
            ensure(item['wave']==result['wave'] and all((ROOT/f).is_file() for f in item['sources']),k)
            result['actions'][k]+='\n修订19追加　'+item['change']+'\n验收　'+item['proof']
        result['revision19']=now
        result['capture19']={r['key']:{'mode':sim.group(r),'binding':sim.design(r,gate)} for r in result['cases']}
    return result

if __name__=='__main__':
    try:print(json.dumps(run(),ensure_ascii=False,indent=2))
    except Exception as e:sys.exit('NOT_VERIFIED: '+type(e).__name__+' '+str(e))
