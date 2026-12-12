"""Offline read-only W06 investigation. Feed verified sources to RestoreFiveR24.

The 173 and 211 archives predate 294. Reconstruct SCDEV1 from the actual
header and historical rows, and accept only a byte-exact SHA match. The last
five-task snapshot is replayed in a disposable database. No phone files,
real-world outcomes, certification or release observations are generated.
"""
import argparse
import base64
import hashlib
import io
import json
from pathlib import Path
import struct
import subprocess
import zipfile


def require(condition, context):
    if not condition:
        raise ValueError(context)


def sha(raw):
    return hashlib.sha256(raw).hexdigest()


def one(rows):
    item, = rows
    return item


def read_report(root, manifest, name):
    meta = manifest['archives'][name]
    raw = (root / (name+'.zip')).read_bytes()
    require(sha(raw) == meta['outer'], 'outer')
    with zipfile.ZipFile(io.BytesIO(raw)) as z:
        packed = z.read(one(k for k in z.namelist() if k.endswith('/STARCORE_FULL_REPORT.zip')))
    require(sha(packed) == meta['inner'], 'inner')
    with zipfile.ZipFile(io.BytesIO(packed)) as z:
        require(sha(z.read('R30_REPORT.json')) == meta['report'], 'identity')
        evidence = json.loads(z.read('DIAGNOSTIC_SCOPE.json'))['recentEvidence']
    def rows(key):
        t = one(a for a in evidence if a['table'] == key)
        require(t['complete'] and len(t['rows']) == int(t['totalRows']), 'partial '+key)
        return t['rows']
    return rows


def reconstruct(entry, protocol, history, before):
    header = protocol['header'].encode('utf-8')
    meta = json.loads(header)
    require(meta['revision'] == 'SCDEV1' and not meta['bindings'] and not protocol['boundFiles']
            and meta['sourceManifestHash'] == entry['source_manifest_hash'], 'header')
    draws = sorted((d for d in history if entry['first_issue'] <= d['issue'] <= entry['last_issue']),
                   key=lambda d: d['issue'])
    require(int(entry['row_count']) == len(draws) and draws[0]['issue'] == entry['first_issue']
            and draws[-1]['issue'] == entry['last_issue'], 'range')
    data = bytearray(b'SCDEV1'+struct.pack('>HI', 1, len(header))+header+struct.pack('>I', len(draws)))
    last, last_time = '', 0
    for d in draws:
        issue = d['issue'].encode('ascii')
        opened, seen = int(d['open_time']), int(d['first_seen_at'])
        digits = bytes(int(d['n'+str(k)]) for k in range(1, 11))
        require(last < d['issue'] and d['dirty'] == '0' and last_time < opened <= seen <= before
                and sorted(digits) == list(range(1, 11)), 'visibility')
        wire = bytes([len(issue)])+issue+struct.pack('>q', opened)+digits
        data += wire + hashlib.sha256(b'SCDRAW1'+wire).digest()
        last, last_time = d['issue'], opened
    data += hashlib.sha256(data).digest()
    require(len(data) == int(entry['byte_count']) and sha(data) == entry['input_hash'] == protocol['inputHash'],
            'CAS original mismatch')
    return bytes(data)


def project(rows, expected, archive):
    tasks = rows('v57_research_task_r967')
    ps = rows('research_training_protocol_v2')
    actions = rows('research_action_v2')
    draws = rows('draws')
    require(len(actions) == 7 and len(ps) == 5 and len(expected) == 5
            and all(a['action_type'] == 'NEW_FAMILY' for a in actions), 'proposals')
    require(len({x['failed'] for x in expected}) == 5, 'original identity')
    recovered = [] if archive == '173' else rows('research_training_recovery_r343')
    outputs = []
    for e in expected:
        f = one(t for t in tasks if t['task_id'] == e['failed'])
        p = one(r for r in ps if r['protocol_hash'] == f['stream_seq'])
        c = one(r for r in rows('r952_candidate') if r['candidate_id'] == e['candidate'])
        require(p['candidate_id'] == c['candidate_id'] == f['candidate_id'] and c['future_n'] == '0'
                and c['may_create_real'] == '0' and f['kind'] == 'TRAIN_CANDIDATE', 'candidate owner')
        if archive == '173' and e['family'] == 'RULE':
            require(f['status'] == 'RUNNING', 'early rule not terminal yet')
        else:
            require(f['status'] == 'FAILED_TERMINAL' and f['last_error'] == e['reason'], 'termination')
        a = one(r for r in actions if r['action_id'] == f['authority_ref'] and r['child_id'] == c['candidate_id'])
        require(a['operator'] == 'CREATE', 'operator')
        q = json.loads(p['protocol_json'])
        require(p['model_kind'] == q['modelKind'] == 'FIXED_GRAPH' and sha(p['protocol_json'].encode()) == f['stream_seq']
                and p['train_n'] == '1200' and p['validation_n'] == '120'
                and p['ast_hash'] == q['astHash'] == c['structural_hash']
                and p['input_hash'] == f['input_hash'] == e['inputHash'], 'contract')
        source = one(r for r in rows('research_training_input_v2') if r['input_hash'] == p['input_hash'])
        require(source['byte_count'] == e['sourceBytes'] and source['row_count'] == e['sourceRows'], 'source facts')
        binary = reconstruct(source, q, draws, int(p['created_at']))
        previous = [r for r in rows('research_training_feature_cursor_cp12') if r['task_id'] == f['task_id']]
        if previous:
            r = one(previous)
            require(f['cursor'] == 'FEATURES|'+r['next_index']+'|'+r['prefix_hash']
                    and r['protocol_hash'] == f['stream_seq'] and r['input_hash'] == f['input_hash'], 'cursor')
        else:
            require(not f['cursor'], 'missing page')
        later = [r for r in recovered if r['failed_task_id'] == f['task_id']]
        child = None
        if later:
            rec = one(later)
            child = one(t for t in tasks if t['task_id'] == rec['successor_task_id'])
            require(child['task_id'] == e['successor'] and child['candidate_id'] == c['candidate_id']
                    and child['stream_seq'] == f['stream_seq'] and child['input_hash'] == f['input_hash']
                    and rec['action_id'] == a['action_id'] and sha(rec['receipt_json'].encode()) == rec['receipt_hash'],
                    'successor')
        outputs.append(dict(family=e['family'], candidate=f['candidate_id'], failed=f['task_id'], target=f['target_issue'],
                            protocol=f['stream_seq'], action=f['authority_ref'], input=f['input_hash'], status=f['status'],
                            cursor=f['cursor'] or '', archiveSuccessor=child and child['task_id'],
                            archiveSuccessorStatus=child and child['status'], bytes=len(binary), rows=int(source['row_count']),
                            ast=c['ast'], declaration=p['protocol_json'], payload=base64.b64encode(binary).decode()))
    require(len({v['input'] for v in outputs}) == 4, 'shared raw input')
    return outputs


def run(args):
    expected = json.loads(args.cases.read_bytes())
    manifest = json.loads(args.manifest.read_bytes())
    prior = {}
    for name in ['173', '0a0f', '211']:
        table = read_report(args.archives, manifest, name)
        prior[name] = project(table, expected, name)
    wire = []
    for n, row in enumerate(prior['211']):
        for source in prior.values():
            require(all(row[k] == source[n][k] for k in ['failed', 'candidate', 'protocol', 'input',
                    'declaration', 'ast', 'target', 'payload', 'action']), 'changed historical source')
        require(prior['0a0f'][n]['cursor'] == row['cursor'], 'snapshot moved')
        fields = [row[k] for k in ['family', 'failed', 'candidate', 'target', 'protocol', 'input', 'action', 'cursor']]
        fields.extend([prior['173'][n]['cursor'], row['ast'], row['declaration'], row['payload']])
        require(all('\n' not in x and '\t' not in x and '\r' not in x for x in fields), 'wire')
        wire.append('\t'.join(fields))
    # Only the child receives the originals, including the 4 SCDEV1 files.
    # Do not use stdout or a worktree file as a transport.
    cmd = ['java', '-Xmx896m', '-cp', args.cp, 'com.ethk3.novaonepro.r952.RestoreFiveR24', str(args.registry)]
    answer = subprocess.run(cmd, input=('\n'.join(wire)+'\n').encode(), stdout=subprocess.PIPE, check=True)
    results = [json.loads(x[7:]) for x in answer.stdout.splitlines() if x.startswith(b'REPLAY ')]
    require(len(results) == 5, 'incomplete replay')
    for i, r in enumerate(results):
        require(r['failed'] == expected[i]['failed'] and r['family'] == expected[i]['family']
                and r['input'] == expected[i]['inputHash'] and r['gradientSteps'] == 0
                and r['validation'] == 120 and r['train'] == 1200, 'wrong output')
        print(r['family'], r['checkedPrefix'], r['model'][:12], r['receipt'][:12], flush=True)
    output = dict(scope='DISPOSABLE_HOST_REPLAY_OF_EXACT_ARCHIVE_BYTES', phone294Verified=False,
                  independentFuture=None, formalSettlement=None, realAuthority=False, recoveryApplied=False,
                  sources={name:dict(identity=manifest['archives'][name],
                           tasks=[{k: v for k, v in row.items() if k not in ('ast', 'declaration', 'payload')}
                                  for row in rows]) for name, rows in prior.items()},
                  revision10CaseFile=sha(args.cases.read_bytes()), outputs=results)
    args.out.write_text(json.dumps(output, indent=2, sort_keys=True)+'\n')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    for flag in ('archives', 'manifest', 'cases', 'registry', 'out'):
        parser.add_argument('--'+flag, type=Path, required=True)
    parser.add_argument('--cp', required=True)
    run(parser.parse_args())
