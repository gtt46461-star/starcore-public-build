#!/usr/bin/env python3
"""REV17. Run the original batch pipeline with stricter final-object and projection checks."""
import argparse, hashlib, json, sys
from pathlib import Path

sys.dont_write_bytecode = True
ROOT = Path(__file__).resolve().parents[1]
PREFIX = 'STARCORE_R34_4_FIELD294_REV'
pre = argparse.ArgumentParser(add_help=False, allow_abbrev=False)
pre.add_argument('--plan', type=Path, default=ROOT.with_name(PREFIX+'16'))
options, rest = pre.parse_known_args()
if not (options.plan/'tools/wave16.py').is_file():
    sys.exit('Provide --plan /path/to/'+PREFIX+'16')
sys.path.insert(0, str(options.plan.resolve()/'tools'))
import wave16 as g
import objectgate16 as objects
import integration15 as chain
from catalog16 import ensure

old_plan, old_cases = g.plan, g.cases

def plan(repo, commit):
    original = old_plan(repo, commit)
    folder = 'construction/plans/'+PREFIX+'17/'
    manifest = ROOT/'SHA256SUMS'
    ensure(g.git(repo, 'show', commit+':'+folder+'SHA256SUMS') == manifest.read_bytes(),
           'revision 17 manifest differs from committed plan')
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
               and not p.is_symlink() and g.digest(p)==h, 'revision 17 member '+name)
        seen.add(name)
        buf = p.read_bytes()
        ensure(hashlib.sha1(b'blob '+str(len(buf)).encode()+b'\0'+buf).hexdigest()==tracked.get(name),
               'uncommitted revision 17 member '+name)
    ensure(seen == set(tracked) and 'audit/wave17.py' in seen, 'incomplete revision 17 inventory')
    return {**original, 'planSha256': g.digest(manifest)}

def final_objects(spec):
    """Apply the original object test contract under each final key without changing the stored catalog."""
    if spec['wave']!='W10':
        return spec, {}
    source = objects.registry()
    index = {k:v for k,v in source.items() if k.startswith('OBJECT/')}
    extra, changed = {}, []
    for row in spec['cases']:
        key = row['key']
        if key.startswith('FINAL/OBJECT/'):
            origin = key[len('FINAL/'):]
            info = index[origin]
            ensure(row['origin']==origin and row['caseKey']==info['currentCaseKey']
                   and row['owner']=='A30' and row['kind']=='report_regression', 'wrong final '+key)
            extra[key] = {**info, 'key':key, 'owner':row['owner']}
            row = {**row, 'kind':'object'}
        changed.append(row)
    ensure(len(index)==len(extra)==165 and set(extra)=={'FINAL/'+k for k in index},
           'missing or unmapped final objects')
    return {**spec, 'cases':changed}, extra

def timing(x):
    chain.verify(x)
    # One normalized engineering clock. An early unpublished label cannot be counted as observed.
    excluded = {'drawNumbers','drawHash','position','actual','numbers','hit','settlement',
                'freeze','deadline','frozenAt','firstSeenAt','settledAt'}
    rows = x['independent']['rows']
    for row in rows:
        if row['status']=='EXCLUDED':
            ensure(not excluded.intersection(row), 'excluded projection includes outcome or timing data')
    scored = [r for r in rows if r['status']=='SCORED']
    for r in [x['draw'], *scored, x['settlement']]:
        ensure(r['firstSeenAt']>=r['openedAt'], 'result seen before authoritative open')

def strict_values(obs):
    v = obs['value']
    if obs['kind']=='negative':
        ensure(v['rejected']==obs['id'], 'wrong rejection key '+obs['id'])
        rb = v['readback']
        if 'unauthorizedWrites' in rb:
            ensure(type(rb['unauthorizedWrites'])==int and rb['unauthorizedWrites']==0,
                   'contradictory negative readback '+obs['id'])
    elif obs['id']=='XR04':
        timing(v['facts'])

def cases(base, job, spec):
    effective, additional = final_objects(spec)
    original_registry = objects.registry()
    ensure(not set(additional).intersection(original_registry), 'object collision')
    original_registry.update(additional)
    try:
        # One registry and one extract-deduplication set across the whole batch, including XR04.
        output = old_cases(base, job, effective)
        for row in g.lines(base/'observations.jsonl'):
            strict_values(row)
        return output
    finally:
        for k in additional:
            del original_registry[k]

def main():
    if rest==['selftest']:
        from regression17 import run
        return run(sys.modules[__name__])
    g.plan = plan
    g.cases = cases
    sys.argv = [sys.argv[0], *rest]
    return g.main()

if __name__=='__main__':
    try:
        print(json.dumps(main(),ensure_ascii=False,indent=2))
    except Exception as e:
        sys.exit('NOT_VERIFIED: '+type(e).__name__+' '+str(e))
