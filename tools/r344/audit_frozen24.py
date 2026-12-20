"""Replay-free diagnostics of legacy frozen predictions in overlapping reports.
No label in this tool can qualify an experiment, authorize play, or settle a ledger.
Only aggregated counts leave memory. No phone logs or predictions are written.
"""
from collections import Counter, defaultdict
from datetime import datetime
from hashlib import sha256
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile
import argparse
import json
import math


def digest(raw):
    return sha256(raw).hexdigest()


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def number(i):
    d = datetime.strptime(i[:8], '%Y%m%d').toordinal()
    require(len(i) == 12 and 1 <= int(i[8:]) <= 1440, 'issue')
    return 1440 * d + int(i[8:])


def open_report(path, expected):
    raw = path.read_bytes()
    require(digest(raw) == expected['outer'], 'outer')
    with ZipFile(BytesIO(raw)) as z:
        key, = (name for name in z.namelist() if name.endswith('/STARCORE_FULL_REPORT.zip'))
        data = z.read(key)
    require(digest(data) == expected['inner'], 'inner')
    with ZipFile(BytesIO(data)) as z:
        require(digest(z.read('R30_REPORT.json')) == expected['report'], 'report')
        tables = json.loads(z.read('DIAGNOSTIC_SCOPE.json'))['recentEvidence']
    selected = {}
    for x in tables:
        if x['table'] in ('draws', 'v57_shadow_observation_r35', 'r952_candidate_predraw'):
            require(x['table'] not in selected and x['complete'] and
                    int(x['totalRows']) == len(x['rows']), 'partial or repeated table')
            selected[x['table']] = x['rows']
    require('draws' in selected and len(selected['draws']) == 5000, 'incomplete draws')
    return selected


def extract(kind, row):
    issue, p = row['target_issue'], int(row['position'])
    require(1 <= p <= 10 and row['settled'] in ('0', '1'), 'location')
    if kind == 'shadow':
        require(row['lane'] == 'SHADOW' and row['decision_action'] == 'SHADOW', 'lane')
        signature = (row['bundle_hash'], row['contract_hash'], row['runtime_version'])
        picks = tuple(sorted(int(row['n'+str(i)]) for i in (1, 2, 3)))
        committed = int(row['commit_at'])
        require(row['pre_draw_frozen'] == '1' and 0 < int(row['created_at']) <= committed,
                'incomplete freeze')
        require(number(row['base_issue']) + 1 == number(issue) and row['history_max_issue'] == row['base_issue'],
                'prefix')
        require(bool(row['record_hash']) and 0 < int(row['request_at']) <= committed <= int(row['deadline_at']),
                'deadline')
        proof = row['record_hash']
    else:
        signature = (row['candidate_id'], row['structure_hash'], row['code_hash'], row['model_hash'])
        mask = int(row['prediction_mask'])
        require(0 < mask < 1024 and not row['proof_error'], 'mask or proof')
        picks = tuple(i+1 for i in range(10) if mask & (1 << i))
        committed = int(row['captured_at'])
        require(committed > 0 and row['snapshot_hash'] and row['input_hash'], 'candidate capture')
        proof = row['snapshot_hash']
    require(all(signature) and len(picks) == len(set(picks)) == 3 and 1 <= min(picks) <= max(picks) <= 10,
            'identity or picks')
    result = None
    if row['settled'] == '1':
        actual = int(row['actual_number'])
        hit = int(row['hit_label' if kind == 'shadow' else 'hit'])
        require(1 <= actual <= 10 and int(actual in picks) == hit and row['settlement_hash'], 'outcome')
        if kind == 'shadow':
            settled = int(row['settled_at'])
            require(settled > committed, 'sequence')
        else:
            stamp = 'R958_LABEL|' + '|'.join(map(str, (issue, row['candidate_id'], mask, p, actual,
                                                      row['settlement_hash'], row['snapshot_hash'])))
            require(digest(stamp.encode()) == row['label_hash'], 'label digest')
            settled = None
        result = (actual, hit, settled, row['settlement_hash'])
    return (issue, signature, p, picks, committed, proof), result


def summarize(scores):
    n = len(scores)
    if not n:
        return {'n': 0, 'hits': 0, 'rate': None, 'longestRun': 0}
    y = sum(scores.values())
    z = 1.959963984540054
    avg = y / n
    base = avg + z*z/(2*n)
    half = z * math.sqrt((avg*(1-avg) + z*z/(4*n))/n)
    last, run, longest = None, 0, 0
    for issue in sorted(scores):
        k = number(issue)
        run = run+1 if last == k-1 else 1
        last = k
        longest = max(run, longest)
    return {'n': n, 'hits': y, 'rate': round(avg, 6), 'longestRun': longest,
            'descriptiveWilson95': [round((base+x*half)/(1+z*z/n), 6) for x in (-1, 1)]}


def window_check(scores, times, sizes=(16, 32, 64, 128, 250, 720)):
    """Nonoverlapping action blocks. A decision to follow uses the preceding block only.
    Partition before comparing. No backfill across incompatible candidate identities.
    """
    keys = sorted(scores)
    ordered = [scores[i] for i in keys]
    results = []
    for size in sizes:
        blocks = [sum(ordered[i:i+size]) for i in range(0, len(ordered)-size+1, size)]
        triggered = []
        unavailable = 0
        for index, (a, b) in enumerate(zip(blocks, blocks[1:])):
            boundary = (index+1)*size
            evidence = [times[k][1] for k in keys[boundary-size:boundary]]
            if None in evidence or max(evidence) >= times[keys[boundary]][0]:
                unavailable += 1
                continue
            if 35*size <= 100*a <= 50*size:
                triggered.append((a, b))
        results.append({'width': size, 'completeBlocks': len(blocks), 'pendingAtBoundary': unavailable,
                        'previous35To50': len(triggered), 'hitsBefore': sum(x for x, y in triggered),
                        'hitsAfter': sum(y for x, y in triggered), 'nextN': size*len(triggered),
                        'nextAtLeast35': sum(100*b >= 35*size for a, b in triggered)})
    return results


def collect(sources):
    draws = defaultdict(set)
    predictions = {kind: defaultdict(lambda: defaultdict(set)) for kind in ('shadow', 'candidate')}
    counts = {k: Counter() for k in predictions}
    invalid = {k: set() for k in predictions}
    for data in sources:
        for x in data['draws']:
            values = tuple(int(x['n'+str(i+1)]) for i in range(10))
            require(x['dirty'] == '0' and sorted(values) == list(range(1, 11)) and
                    int(x['first_seen_at']) >= int(x['open_time']) > 0, 'invalid draw')
            draws[x['issue']].add((values, int(x['open_time'])))
        for kind, table in [('shadow', 'v57_shadow_observation_r35'), ('candidate', 'r952_candidate_predraw')]:
            for row in data.get(table, []):
                key = row['target_issue'], row.get('candidate_id', '')
                counts[kind]['raw'] += 1
                try:
                    forecast, result = extract(kind, row)
                except ValueError as e:
                    counts[kind]['rejectedRow.' + str(e)] += 1
                    invalid[kind].add(key)
                    continue
                bucket = predictions[kind][key][forecast]
                if result is not None:
                    bucket.add(result)
    out = {'scope': 'EXPOSED_ARCHIVES_DESCRIPTIVE_ONLY', 'futureEvidence': False,
           'release': False, 'authorization': False, 'formalSettlement': False,
           'drawIssues': len(draws), 'drawConflicts': sum(len(v) != 1 for v in draws.values())}
    for kind, rows in predictions.items():
        linked, timely, reported = (defaultdict(dict) for _ in range(3))
        chronology = defaultdict(dict)
        metrics = counts[kind]
        metrics['distinctKeys'] = len(set(rows) | invalid[kind])
        metrics['invalidKeys'] = len(invalid[kind])
        for key, bucket in rows.items():
            if key in invalid[kind]:
                continue
            if len(bucket) != 1 or len(next(iter(bucket.values()))) > 1:
                metrics['disagreement'] += 1
                continue
            (issue, signature, pos, picks, timestamp, proof), results = next(iter(bucket.items()))
            if not results:
                metrics['unsettled'] += 1
                continue
            actual, hit, settled, _ = next(iter(results))
            reported[signature][issue] = hit
            if len(draws.get(issue, ())) != 1:
                metrics['unavailableDraw'] += 1
                continue
            values, opened = next(iter(draws[issue]))
            if actual != values[pos-1] or timestamp >= opened or (settled is not None and settled < opened):
                metrics['timeOrLabelConflict'] += 1
                continue
            linked[signature][issue] = hit
            if timestamp <= opened - 5000:
                timely[signature][issue] = hit
                chronology[signature][issue] = (timestamp, settled)
        def group(block):
            summaries = [summarize(x) for x in block.values()]
            return {'identities': len(block), 'n': sum(s['n'] for s in summaries),
                    'hits': sum(s['hits'] for s in summaries),
                    'atLeast35': sum(100*s['hits'] >= 35*s['n'] for s in summaries),
                    'atLeast35With250': sum(100*s['hits'] >= 35*s['n'] and s['n'] >= 250 for s in summaries),
                    'largestBySample': sorted(summaries, key=lambda s: (-s['n'], s['hits']))[:8]}
        # The runtime, candidate lineage and code hashes are separate
        # descriptive levels. A changing bundle is not a fixed formula.
        runtime = defaultdict(dict)
        timing = defaultdict(dict)
        for sig, rows_by_issue in timely.items():
            family = sig[-1] if kind == 'shadow' else sig[:3]
            for i, hit in rows_by_issue.items():
                require(i not in runtime[family], 'reused target')
                runtime[family][i] = hit
                timing[family][i] = chronology[sig][i]
        out[kind] = {'counts': dict(metrics), 'runtimeOrLineage': group(runtime),
                     'followPriorBlock': [window_check(s, timing[k]) for k, s in runtime.items() if len(s) >= 32], 'settlementRows': group(reported),
                     'drawMatched': group(linked), 'fiveSecondsEarly': group(timely)}
    return out


if __name__ == '__main__':
    arg = argparse.ArgumentParser()
    arg.add_argument('folder', type=Path)
    arg.add_argument('manifest', type=Path)
    args = arg.parse_args()
    archives = json.loads(args.manifest.read_bytes())['archives']
    print(json.dumps(collect(open_report(args.folder/(name+'.zip'), value)
                             for name, value in sorted(archives.items())), sort_keys=True))
