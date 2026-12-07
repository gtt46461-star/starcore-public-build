#!/usr/bin/env python3
"""Reconcile release-Java paths and paired evidence in a construction receipt. Integrity only."""
import argparse
from collections import Counter
import csv
from functools import lru_cache
import gzip
from hashlib import sha1, sha256
import json
import os
from pathlib import Path, PurePosixPath
import re
import subprocess
import sys
import zipfile

BASE = '3d1743718be7905fd700856f6a336e26afe9f7c9'
PLAN = Path(__file__).resolve().parents[1]
PAIRS = {
    'BUSINESS': ('COMMITTED', 'CONSUMER_READBACK'),
    'RESEARCH': ('ARTIFACT_EMITTED', 'RESEARCH_CONSUMED'),
    'UI': ('QUERY_RETURNED', 'UI_OBSERVED'),
    'DIAGNOSTICS': ('SECTION_EMITTED', 'EXPORTED_REOPENED'),
    'COMPAT': ('LEGACY_LOADED', 'COMPAT_REPLAY_READBACK'),
    'PROTECTION': ('GUARD_TRIGGERED', 'EFFECT_OBSERVED'),
    'SUPPORT': ('CALL_RESULT', 'CALLER_USED_RESULT'),
    'GENERATED': ('GENERATED_BYTES', 'PACKAGED_SEMANTICS_READBACK'),
    'READ_ONLY': ('READ_RESULT', 'READ_RESULT_OBSERVED'),
    'RETIRED': ('PRIOR_CONTRACT_PROBED', 'SUCCESSOR_OR_REJECTION_OBSERVED'),
}


def require(value, message):
    if not value:
        raise ValueError(message)


def rel(path):
    require(isinstance(path, str) and path and '\\' not in path and
            not PurePosixPath(path).is_absolute() and '..' not in PurePosixPath(path).parts and
            str(PurePosixPath(path)) == path, 'invalid relative path: ' + repr(path))
    return path


def git(repo, *args):
    return subprocess.check_output(['git', '-C', str(repo), *args], env=dict(os.environ,GIT_NO_REPLACE_OBJECTS='1'))


def source_tree(repo, commit):
    rows = git(repo, 'ls-tree', '-rz', '--full-tree', commit).split(b'\0')
    result = {}
    for row in rows:
        if not row:
            continue
        meta, path = row.split(b'\t', 1)
        mode, kind, digest = meta.split()
        if kind == b'blob' and path.endswith(b'.java'):
            result[path.decode()] = digest.decode()
    return result


def tracked_app(path):
    return path.startswith(('app/src/main/java/', 'app/src/release/java/', 'app/build/generated/source/r967/'))


def baseline(repo):
    with gzip.open(PLAN/'audit/java_inventory_app.tsv.gz', 'rt', encoding='utf-8') as source:
        rows = list(csv.DictReader(source, delimiter='\t'))
    recorded = {r['path']: r['git_blob'] for r in rows}
    require(len(rows) == len(recorded) == 1409, 'baseline count/duplicate')
    actual = {k: v for k, v in source_tree(repo, BASE).items() if tracked_app(k)}
    require(actual == recorded, 'baseline paths/blobs vs Git')
    return recorded


def unique_json(text):
    def pairs(items):
        out = {}
        for key, value in items:
            require(key not in out, 'duplicate JSON property '+key)
            out[key] = value
        return out
    def invalid(value):
        raise ValueError('invalid JSON number '+value)
    return json.loads(text, object_pairs_hook=pairs, parse_constant=invalid)


def canonical_hash(value):
    encoded = json.dumps(value, sort_keys=True, ensure_ascii=False, separators=(',', ':'), allow_nan=False)
    return sha256(encoded.encode('utf-8')).hexdigest()


def file_blob(path):
    h = sha1(b'blob ' + str(path.stat().st_size).encode('ascii') + bytes([0]))
    with path.open('rb') as reader:
        for block in iter(lambda: reader.read(1<<20), b''):
            h.update(block)
    return h.hexdigest()


def verify(repo, receipt, head, inventory_only=False, generated_root=None):
    require(re.fullmatch('[a-f0-9]{40}', head), 'candidate must be full commit SHA')
    require(git(repo, 'rev-parse', head+'^{commit}').decode().strip() == head, 'candidate commit')
    require(git(repo, 'merge-base', BASE, head).decode().strip() == BASE, 'candidate ancestry')
    base_tree = baseline(repo)
    current = source_tree(repo, head)
    manifest = unique_json(receipt.read_text())
    root = receipt.resolve().parent
    require(manifest['source'] == head and manifest['base'] == BASE, 'receipt identity')
    apk_hash = manifest['apk']['sha256']
    @lru_cache(maxsize=None)
    def artifact(name, expected):
        require(re.fullmatch('[0-9a-f]{64}', expected), 'SHA-256: '+str(name))
        target = (root/rel(name)).resolve()
        require(root in target.parents and target.is_file() and target.stat().st_size > 0, 'missing/empty: '+name)
        digest = sha256()
        with target.open('rb') as stream:
            for data in iter(lambda: stream.read(1<<20), b''):
                digest.update(data)
        require(digest.hexdigest() == expected, 'evidence digest: '+name)
        return target
    def resolve(ref):
        return artifact(ref['path'], ref['sha256'])

    @lru_cache(maxsize=None)
    def check_apk(name, digest, commit):
        with zipfile.ZipFile(artifact(name,digest)) as archive:
            names=archive.namelist()
            require(len(names)==len(set(names)) and 'AndroidManifest.xml' in names and 'classes.dex' in names, 'APK contents')
            with archive.open('classes.dex') as dex:
                require(dex.read(4)==b'dex\n','APK DEX missing')
            identity=unique_json(archive.read('assets/diagnostics/build-identity-r31.json'))
        require(identity['format']=='R31_BUILD_IDENTITY_V1' and identity['source_dirty'] is False
                and identity['source_commit']==commit, 'APK embedded source/dirty identity')
        require(identity['source_tree']==git(repo,'rev-parse',commit+'^{tree}').decode().strip(), 'APK embedded Git tree')
        return commit
    def build_identity(ref,commit):
        require(re.fullmatch('[a-f0-9]{40}', commit), 'build commit')
        return check_apk(ref['path'],ref['sha256'],commit)
    build_identity(manifest['apk'],head)
    builds={(head,apk_hash)}
    for build in manifest.get('priorBuilds',[]):
        prior=build['source']
        build_identity(build['apk'], prior)
        require(prior!=head and git(repo,'merge-base',prior,head).decode().strip()==prior,
                'prior APK is not from a distinct ancestor')
        builds.add((prior,build['apk']['sha256']))
    inputs = unique_json(resolve(manifest['compilerInputs']).read_text())
    require(inputs['source'] == head and inputs['apk'] == apk_hash and inputs['variant'] == 'release',
            'wrong build/variant')
    compile_log = unique_json(resolve(inputs['raw']).read_text())
    require(compile_log['source'] == head and compile_log['task'] == ':app:compileReleaseJavaWithJavac',
            'release compiler observation identity')
    require(isinstance(compile_log['buildRun'],str) and compile_log['buildRun'].strip() and
            compile_log['buildRun']==inputs['buildRun'],'compiler session')
    observed = compile_log['sources']
    raw_inputs = {r['path']:(r['blob'],r['kind'],r.get('generator')) for r in observed}
    require(len(raw_inputs)==len(observed),'duplicate raw compiler input')
    compiler = {}
    for row in inputs['sources']:
        path = rel(row['path'])
        require(path.endswith('.java') and path not in compiler, 'duplicate or non-Java compiler path '+path)
        blob = row['blob']
        require(re.fullmatch('[0-9a-f]{40}', blob) and row['kind'] in ('TRACKED','GENERATED'), 'bad compiler source '+path)
        if path.startswith('app/build/generated/'):
            require(row['kind'] == 'GENERATED', 'generated compiler path mislabeled '+path)
        if row['kind'] == 'TRACKED':
            require(current.get(path) == blob, 'compiler/commit blob mismatch '+path)
        else:
            generator = row.get('generator')
            require(isinstance(generator, str) and generator.strip(), 'missing generator '+path)
            if path in current and tracked_app(path) and not path.startswith('app/build/generated/'):
                # Standard versioned source in main/release participates as its
                # application role. Its generation (if any) can be additional evidence.
                raise ValueError('source in tracked main/release roots must retain its application role '+path)
            if path in current and not path.startswith('app/build/generated/'):
                require(blob==current[path], 'tracked source relabeled generated '+path)
            if path not in current or blob!=current[path]:
                generated = (generated_root or repo).resolve()
                local = (generated/path).resolve()
                require(generated in local.parents and local.is_file() and file_blob(local)==blob,
                        'generated compiler bytes unavailable/mismatched '+path)
        compiler[path] = row
    require(compiler and raw_inputs == {p:(r['blob'],r['kind'],r.get('generator')) for p,r in compiler.items()},
            'missing or different raw compiler inputs')

    def delta(path):
        if path not in compiler:
            return 'REMOVED' if path not in current else 'EXCLUDED'
        if path not in base_tree:
            return 'NEW_GENERATED' if compiler[path]['kind']=='GENERATED' else 'NEW'
        return 'UNCHANGED' if base_tree[path] == compiler[path]['blob'] else 'MODIFIED'

    paths = set(base_tree) | compiler.keys() | {p for p in current if tracked_app(p)}
    changes = {p:delta(p) for p in sorted(paths)}
    summary = dict(scope=len(paths), base=len(base_tree), compiled=len(compiler), disposition=dict(Counter(changes.values())))
    if inventory_only:
        return dict(result='INVENTORY_ONLY', **summary, rows=[
            dict(path=p, change=d, baseBlob=base_tree.get(p), gitBlob=current.get(p),
                 compiledBlob=compiler.get(p,{}).get('blob')) for p,d in changes.items()])

    rows = manifest['roles']
    require({r['path'] for r in rows} == paths and len(rows) == len(paths), 'path missing/extra/duplicate')
    @lru_cache(maxsize=None)
    def events(filename, digest):
        source = artifact(filename, digest)
        mapping = {}
        with source.open(encoding='utf-8') as reader:
            for line in reader:
                event = unique_json(line)
                require(event['eventId'] not in mapping, 'duplicate event in '+filename)
                mapping[event['eventId']] = event
        return mapping

    input_files = {receipt.resolve(), resolve(manifest['apk']),resolve(manifest['compilerInputs']),resolve(inputs['raw'])}
    input_files.update(resolve(b['apk']) for b in manifest.get('priorBuilds',[]))

    def observation_slice(ref, *, json_record=False):
        raw = resolve(ref)
        off,length=ref['offset'],ref['length']
        require(type(off) is int and type(length) is int and off>=0 and 0<length<=raw.stat().st_size-off,
                'bad evidence byte range')
        h=sha256()
        data=bytearray()
        if json_record:
            require(length<=1<<20, 'observation metadata too large; use a detached record for binary captures')
        with raw.open('rb') as stream:
            stream.seek(off)
            remaining=length
            while remaining:
                block=stream.read(min(1<<20,remaining))
                require(block,'unexpected end of raw')
                remaining-=len(block)
                h.update(block)
                if json_record:
                    data.extend(block)
        require(h.hexdigest()==ref['sliceSha256'], 'raw observation digest')
        return unique_json(data.decode('utf-8')) if json_record else None

    @lru_cache(maxsize=None)
    def prior_subject(commit,path):
        return source_tree_cached(commit).get(path)

    @lru_cache(maxsize=None)
    def source_tree_cached(commit):
        return source_tree(repo,commit)

    used=set()
    by_role=Counter()
    # Resolve the exact native/collector record. A key or value carried
    # by the summary alone cannot stand in for an original observation.
    for row in rows:
        path=row['path']
        state=changes[path]
        role=row['role']
        require(role in PAIRS and row['change']==state,'role/change '+path)
        require(row['gitBlob']==current.get(path) and row['baseBlob']==base_tree.get(path) and
                row['compiledBlob']==compiler.get(path,{}).get('blob'),'file identity '+path)
        retirement=None
        if state in ('EXCLUDED','REMOVED'):
            require(role=='RETIRED' and row.get('reason','').strip(),'excluded/removed needs retirement proof '+path)
            require(row['transition'] in ('PRESERVED','REPLACED','REJECTED'),'retirement transition '+path)
            require(bool(row['successorOrGuard'].strip()), 'retirement successor/guard '+path)
            retirement=unique_json(resolve(row['retirementContract']).read_text())
            require(retirement['subject']==path and retirement['transition']==row['transition'] and
                    retirement['successorOrGuard']==row['successorOrGuard'],'retirement contract '+path)
        elif compiler[path]['kind']=='GENERATED':
            require(role=='GENERATED','generated proof required '+path)
        else:
            require(role not in ('GENERATED','RETIRED'),'active role '+path)
        pair=[]
        for pos,(kind,ref) in enumerate(zip(PAIRS[role],(row['produced'],row['observed']))):
            event=events(ref['path'],ref['sha256'])[ref['eventId']]
            ident=(event['source'],event['apk'])
            require(ident in builds and (ident==(head,apk_hash) or (role=='RETIRED' and pos==0)),
                    'different APK/commit on unauthorized leg '+path)
            if ident[0]!=head:
                require(prior_subject(ident[0],path) is not None,'prior subject was not tracked '+path)
            require(event['subject']==path and event['kind']==kind,'wrong event subject/kind '+path)
            for field in ('run','key','entry'):
                require(isinstance(event[field],str) and event[field].strip(),'missing '+field+' '+path)
            capture={**event['raw'],**{k:event[k] for k in ('offset','length','sliceSha256')}}
            index_file=artifact(ref['path'],ref['sha256'])
            raw_file=resolve(capture)
            require(raw_file not in input_files and raw_file!=index_file,'self/static evidence '+path)
            require(raw_file.suffix.lower() not in ('.java','.md','.tsv','.class','.dex','.apk'),
                    'static file used as observation '+path)
            obs=event.get('observation',capture)
            require(resolve(obs) not in input_files and resolve(obs)!=index_file,'index substitutes for observation '+path)
            record=observation_slice(obs,json_record=True)
            if 'observation' in event:
                observation_slice(capture)
                locator={k:capture[k] for k in ('sha256','offset','length','sliceSha256')}
                require(record['capture']==locator,'detached artifact not bound by original observation '+path)
            # Distinct facts need distinct collector records. Many files may still
            # refer to the same screen, query result or unsigned generator output.
            witness=(obs['sha256'],obs['offset'],obs['length'],record['id'])
            require(witness not in used,'collector observation reused '+path)
            used.add(witness)
            fields=('source','subject','kind','run','key','entry')
            if role=='GENERATED' and pos==0 and 'apk' not in record:
                require(record['buildRun']==compile_log['buildRun'] and record['compiledBlob']==compiler[path]['blob'],
                        'unbound pre-package generated observation '+path)
            else:
                require(event['apk']==record['apk'],'observation APK mismatch '+path)
            require(all(event[f]==record[f] for f in fields) and record['id']==ref['eventId'],
                    'observation/index mismatch '+path)
            require(record['domain']=='ENGINEERING', 'field-only evidence cannot sign engineering '+path)
            require(canonical_hash(record['value'])==event['valueHash'],'business value and digest disagree '+path)
            pair.append((record,witness))
        first,second=(item[0] for item in pair)
        require(first['key']==second['key'] and pair[0][1]!=pair[1][1], 'objects do not join '+path)
        if role=='RETIRED':
            require(first['contractSha256']==second['contractSha256']==row['retirementContract']['sha256'] and
                    canonical_hash(first['input'])==canonical_hash(second['input'])==retirement['inputHash'] and
                    first['inputHash']==retirement['inputHash'], 'retirement contract/input binding '+path)
            require(first['caseId']==second['caseId'] and isinstance(first['caseId'],str) and first['caseId'].strip() and
                    re.fullmatch('[0-9a-f]{64}',first['inputHash']) and first['inputHash']==second['inputHash'] and
                    second['transition']==row['transition'] and second['successorOrGuard']==row['successorOrGuard'],
                    'retirement replays different input or wrong successor '+path)
            if row['transition']=='PRESERVED':
                require(canonical_hash(first['value'])==canonical_hash(second['value']), 'retained contract differs '+path)
            else:
                require(second['value']==retirement['expectedValue'], 'unexpected retirement result '+path)
                if row['transition']=='REJECTED':
                    require(second['value'].get('status')=='REJECTED' and second['value']['reason'].strip(),
                            'retired guard rejection not observed '+path)
        else:
            same_case = first['run']==second['run'] or (role=='GENERATED' and first.get('buildRun')==second.get('buildRun')==compile_log['buildRun'])
            require(same_case and first['entry']!=second['entry'] and
                    canonical_hash(first['value'])==canonical_hash(second['value']), 'broken producer/consumer join '+path)
        by_role[role]+=1
    return dict(result='FILE_ROLE_EVIDENCE_INTEGRITY_ONLY', **summary, roleCounts=dict(by_role))


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',required=True,type=Path,help='application Git repository')
    parser.add_argument('--commit',required=True,help='candidate commit (40 lowercase hex)')
    parser.add_argument('--receipt',required=True,type=Path)
    parser.add_argument('--generated-root',type=Path,help='private replay directory for untracked/regenerated javac inputs')
    parser.add_argument('--inventory-only',action='store_true',help='list expected file identities and disposition, no role verdict')
    args=parser.parse_args()
    try:
        print(json.dumps(verify(args.source,args.receipt,args.commit,args.inventory_only,args.generated_root),ensure_ascii=False,indent=2))
    except (ValueError,KeyError,TypeError,OSError,zipfile.BadZipFile,subprocess.CalledProcessError) as e:
        sys.exit('FAILED: '+str(e))
