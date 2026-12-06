#!/usr/bin/env python3
"""Reconcile release-Java paths and paired evidence in a construction receipt. Integrity only."""
import argparse
from collections import Counter
import csv
from functools import lru_cache
import gzip
from hashlib import sha256
import json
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
    return subprocess.check_output(['git', '-C', str(repo), *args])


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


def verify(repo, receipt, head, inventory_only=False):
    require(re.fullmatch('[a-f0-9]{40}', head), 'candidate must be full commit SHA')
    require(git(repo, 'rev-parse', head+'^{commit}').decode().strip() == head, 'candidate commit')
    require(git(repo, 'merge-base', BASE, head).decode().strip() == BASE, 'candidate ancestry')
    base_tree = baseline(repo)
    current = source_tree(repo, head)
    manifest = json.loads(receipt.read_text())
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

    with zipfile.ZipFile(resolve(manifest['apk'])) as archive:
        require('AndroidManifest.xml' in archive.namelist() and 'classes.dex' in archive.namelist(), 'APK contents')
        with archive.open('classes.dex') as dex:
            require(dex.read(4)==b'dex\n','APK DEX missing')
    inputs = json.loads(resolve(manifest['compilerInputs']).read_text())
    require(inputs['source'] == head and inputs['apk'] == apk_hash and inputs['variant'] == 'release',
            'wrong build/variant')
    compile_log = json.loads(resolve(inputs['raw']).read_text())
    require(compile_log['source'] == head and compile_log['task'] == ':app:compileReleaseJavaWithJavac',
            'release compiler observation identity')
    observed = compile_log['sources']
    raw_inputs = {r['path']:r['blob'] for r in observed}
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
            require(isinstance(row.get('generator'),str) and row['generator'].strip(), 'missing generator '+path)
        compiler[path] = row
    require(compiler and raw_inputs == {p:r['blob'] for p,r in compiler.items()},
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
                event = json.loads(line)
                require(event['eventId'] not in mapping, 'duplicate event in '+filename)
                mapping[event['eventId']] = event
        return mapping

    used = set()
    slices = set()
    by_role = Counter()
    for row in rows:
        path = row['path']
        state = changes[path]
        role = row['role']
        require(role in PAIRS and row['change'] == state, 'role/change '+path)
        require(row['gitBlob'] == current.get(path) and row['baseBlob'] == base_tree.get(path) and
                row['compiledBlob'] == compiler.get(path,{}).get('blob'), 'file identity '+path)
        if path not in compiler:
            require(role == 'RETIRED' and row.get('reason','').strip(), 'excluded/removed needs retirement proof '+path)
        elif compiler[path]['kind']=='GENERATED':
            require(role == 'GENERATED', 'generated proof required '+path)
        else:
            require(role not in ('RETIRED','GENERATED'), 'active source needs actual role '+path)
        pair=[]
        for kind, ref in zip(PAIRS[role], (row['produced'],row['observed'])):
            key = (ref['sha256'], ref['eventId'])
            require(key not in used,'same event reused '+path)
            used.add(key)
            event = events(ref['path'],ref['sha256'])[ref['eventId']]
            require(event['source'] == head and event['apk'] == apk_hash and event['subject'] == path
                    and event['kind'] == kind, 'wrong event identity/kind '+path)
            for field in ('run','key','entry'):
                require(isinstance(event[field],str) and event[field].strip(), 'missing '+field+' '+path)
            require(re.fullmatch('[0-9a-f]{64}',event['valueHash']), 'invalid valueHash '+path)
            # Raw captures can be shared, each record points at concrete source bytes.
            raw = resolve(event['raw'])
            require(raw != receipt.resolve() and raw != resolve(manifest['apk']) and raw != resolve(manifest['compilerInputs'])
                    and raw != artifact(ref['path'],ref['sha256']), 'self/static evidence '+path)
            require(raw.suffix.lower() not in ('.java','.md','.tsv','.class','.dex','.apk'), 'static file used as observation '+path)
            off, length = event['offset'],event['length']
            require(type(off) is int and type(length) is int and off>=0 and 0<length<=raw.stat().st_size-off,
                    'observation byte range '+path)
            span = (event['raw']['sha256'],off,length)
            require(span not in slices,'identical evidence slice claimed twice '+path)
            slices.add(span)
            with raw.open('rb') as reader:
                reader.seek(off)
                h=sha256()
                remaining=length
                while remaining:
                    block=reader.read(min(1<<20,remaining))
                    require(block,'unexpected end of raw')
                    h.update(block)
                    remaining-=len(block)
            require(h.hexdigest()==event['sliceSha256'],'raw observation digest '+path)
            pair.append(event)
        first, second = pair
        require(all(first[f]==second[f] for f in ('run','key','valueHash')), 'broken producer/consumer join '+path)
        require(first['entry']!=second['entry'] and
                (first['raw']['sha256'],first['offset'],first['length'])!=(second['raw']['sha256'],second['offset'],second['length']),
                'no independent observation '+path)
        by_role[role]+=1
    return dict(result='FILE_ROLE_EVIDENCE_INTEGRITY_ONLY', **summary, roleCounts=dict(by_role))


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',required=True,type=Path,help='application Git repository')
    parser.add_argument('--commit',required=True,help='candidate commit (40 lowercase hex)')
    parser.add_argument('--receipt',required=True,type=Path)
    parser.add_argument('--inventory-only',action='store_true',help='list expected file identities and disposition, no role verdict')
    args=parser.parse_args()
    try:
        print(json.dumps(verify(args.source,args.receipt,args.commit,args.inventory_only),ensure_ascii=False,indent=2))
    except (ValueError,KeyError,TypeError,OSError,zipfile.BadZipFile,subprocess.CalledProcessError) as e:
        sys.exit('FAILED: '+str(e))
