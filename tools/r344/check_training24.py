"""Join retained training originals without treating older reports as field 294 or future observations."""
import argparse
import collections
import hashlib
import io
import json
from pathlib import Path
import re
import zipfile


def require(test, code):
    if not test:
        raise ValueError(code)


def digest(s):
    return hashlib.sha256(s).hexdigest()


def read_original(path, meta):
    raw = path.read_bytes()
    require(digest(raw) == meta['outer'], 'historical file changed')
    with zipfile.ZipFile(io.BytesIO(raw)) as outer:
        entry, = [n for n in outer.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip')]
        inner = outer.read(entry)
    require(digest(inner) == meta['inner'], 'historical report changed')
    with zipfile.ZipFile(io.BytesIO(inner)) as report:
        require(digest(report.read('R30_REPORT.json')) == meta['report'], 'index hash')
        return json.loads(report.read('DIAGNOSTIC_SCOPE.json'))


def measure(source, owner):
    tables = {row['table']: row for row in source['recentEvidence']}
    def rows(name):
        block = tables[name]
        require(block['complete'] and int(block['totalRows']) == len(block['rows']), name + ' partial')
        return block['rows']

    def indexed(name, key):
        data = rows(name)
        index = {x[key]: x for x in data}
        require(len(data) == len(index), name + ' duplicated')
        return index

    actions = indexed('research_action_v2', 'action_id')
    protos = indexed('research_training_protocol_v2', 'protocol_hash')
    attempts = {t['task_id']: t for t in rows('v57_research_task_r967') if t['kind'] == 'TRAIN_CANDIDATE'}
    prefixes = indexed('research_training_feature_cursor_cp12', 'task_id')
    receipts = rows('research_development_receipt_v2')
    candidates = indexed('r952_candidate', 'candidate_id')
    successors = indexed('research_training_recovery_r343', 'failed_task_id') if 'research_training_recovery_r343' in tables else None
    holds = {x['key']: x for x in source.get('researchSchedulerState', [])}
    summary = {'actionType': dict(collections.Counter(x['action_type'] for x in actions.values())),
               'operator': dict(collections.Counter(x['operator'] for x in actions.values())),
               'models': dict(collections.Counter(x['model_kind'] for x in protos.values())),
               'developmentReceipts': len(receipts), 'tasks': dict(collections.Counter(x['status'] for x in attempts.values())),
               'recoveries': None if successors is None else len(successors), 'failures': [], 'notFuture': True}
    for key, t in sorted(attempts.items()):
        if t['status'] != 'FAILED_TERMINAL':
            continue
        p, a = protos[t['stream_seq']], actions[t['authority_ref']]
        c = candidates.get(t['candidate_id'])
        require(a['child_id'] == p['candidate_id'] == t['candidate_id'] and p['input_hash'] == t['input_hash'],
                'action input mismatch')
        hold = holds.get('r343_recovery_hold_' + key)
        reason = 'NOT_COLLECTED' if hold is None else hold.get('status', 'NO_STATUS')
        if hold and hold.get('value'):
            reason = str(hold['value']).partition('|')[-1].split(':')[0]
            if not re.fullmatch('[A-Z_0-9]+', reason):
                reason = 'VALUE_REDACTED'
        family = next(f['family'] for f in rows('research_family_creation_cp12')
                      if f['candidate_id'] == t['candidate_id'] and f['action_id'] == t['authority_ref']
                      and f['ast_hash'] == p['ast_hash'])
        known = tuple(t[n] for n in ('task_id', 'candidate_id', 'stream_seq', 'input_hash', 'authority_ref')) in owner
        v = prefixes.get(key)
        if v is not None:
            require(v['protocol_hash'] == t['stream_seq'] and v['input_hash'] == t['input_hash']
                    and t['cursor'] == 'FEATURES|{}|{}'.format(v['next_index'], v['prefix_hash']), 'cursor mismatch')
        entry = {'family': family, 'identityMatch': known, 'hold': reason,
                 'candidate': c['state'] if c is not None else 'MISSING',
                 'prefix': int(v['next_index']) if v is not None else None, 'successor': None}
        if successors and key in successors:
            rec = successors[key]
            y = attempts[rec['successor_task_id']]
            require(all(y[k] == t[k] for k in ('candidate_id', 'stream_seq', 'input_hash', 'authority_ref'))
                    and rec['candidate_id'] == t['candidate_id'] and rec['input_hash'] == t['input_hash']
                    and rec['protocol_hash'] == t['stream_seq'] and rec['action_id'] == t['authority_ref']
                    and rec['ast_hash'] == p['ast_hash']
                    and digest(rec['receipt_json'].encode()) == rec['receipt_hash'], 'recovery identity')
            entry['successor'] = {'status': y['status'], 'attempts': int(y['attempt_count']),
                                  'development': sum(row['protocol_hash'] == y['stream_seq'] for row in receipts)}
        summary['failures'].append(entry)
    return summary


if __name__ == '__main__':
    a = argparse.ArgumentParser()
    a.add_argument('folder', type=Path)
    a.add_argument('manifest', type=Path)
    args = a.parse_args()
    java = Path('app/src/main/java/com/ethk3/novaonepro/r952/TrainingRecoveryR343.java').read_text()
    constants = java.split('String[][] KNOWN={')[1].split('};')[0]
    owner = {tuple(re.findall(r'"([^"]+)"', x)) for x in constants.splitlines() if 'CP12-FAMILY-' in x}
    require(len(owner) == 5 and all(len(x) == 5 for x in owner), 'known keys')
    for code, identity in sorted(json.loads(args.manifest.read_bytes())['archives'].items()):
        original = read_original(args.folder / (code + '.zip'), identity)
        print(code, json.dumps(measure(original, owner), sort_keys=True), flush=True)
