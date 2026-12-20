"""Recompute exposed K3 comparisons on both parents' common issue sets.

Run next to events.jsonl and log after check_formula_history24.py. The
score tape includes unissued predictions. It stays local, as do formulas
and archived per-period outcomes. Summaries contain only aggregate counts.
No access to confirmation, real-time forecasts or wallet records.
"""
import csv
import hashlib
import json
import math
import sys
from collections import Counter
from pathlib import Path

ROLES = ('set_cover', 'set_exchange')
ARMS = 'LEFT RIGHT NO_LEFT NO_RIGHT NO_ORBIT LINEAR QUADRATIC CLASS_ONLY OTHER_LOSS LONG_ONLY SHORT_ONLY'.split()


def require(ok, name):
    if not ok:
        raise ValueError('R24_ACTION_HISTORY_' + name)


def near(a, b):
    return math.isfinite(a) and abs(a - b) < 1e-8


def verify_tapes(event, birth):
    tape = event['tape']
    outcome = birth['scoreAllR24']
    require(len(tape) == len(outcome) == birth['scheduled'], 'PAIRED_LENGTH')
    for x, y in zip(tape, outcome):
        require(y in '10x' and (x == y or (x == '-' and y != 'x')), 'HELD_OUTCOME')
    require(event['actions'] == birth['actions'] == sum(c in '10' for c in tape), 'ACTIONS')
    require(event['hits'] == birth['hits'] == tape.count('1'), 'HITS')
    require(len(tape) - tape.count('x') == birth['scored'], 'SCORED')
    require(event['arm'] == birth['generation'], 'BIRTH')


def recompute(x, y, parent_outcome, control):
    """Hold the parent's triple fixed to price changes in the issue mask.
    Change the triple on the new mask to isolate the replacement effect.
    """
    s = Counter()
    for a, b, hit in zip(x, y, parent_outcome):
        if 'x' in (a, b):
            continue
        s['valid'] += 1
        left, right = a in '10', b in '10'
        s['commonActions'] += left and right
        if left and not right:
            s['opened'] += 1
            s['openedHits'] += int(hit)
        if not left and right:
            s['held'] += 1
            s['heldHits'] += int(hit)
        if left:
            s['compared'] += 1
            s['won'] += a > hit
            s['lost'] += a < hit
        s['delta'] += (10 * ((a == '1') - (b == '1')) - 3 * (left - right))
    act = control['exchanges']
    pair = control['paired']
    for field in ('opened', 'openedHits', 'held', 'heldHits', 'compared', 'won', 'lost'):
        require(s[field] == act[field], 'EXCHANGE_' + field)
    for field in ('valid', 'commonActions'):
        require(s[field] == pair[field], 'PAIR_' + field)
    gain = s['won'] - s['lost']
    time = s['openedHits'] - s['heldHits'] - .3 * (s['opened'] - s['held'])
    require(near(gain, act['rankGain']) and near(time, act['timeGain']), 'ATTRIBUTION')
    require(near(gain + time, s['delta'] / 10), 'PAIRED_DELTA')
    require(near(gain + time, s['valid'] * pair['meanUtilityDifference']), 'PAIRED_MEAN')
    # Input tapes have no digits. The third-only subset can be bounded
    # here, but its exact member identity is checked by the Java replay.
    require(0 <= act['third'] <= act['one'] <= act['changed'] <= s['compared'], 'SUBSET')
    require(0 <= act['thirdWon'] <= act['added'] <= s['won'], 'WON_SUBSET')
    require(0 <= act['thirdLost'] <= act['removed'] <= s['lost'], 'LOST_SUBSET')
    for a, b, c in [('won', 'lost', 'changed'), ('added', 'removed', 'one'),
                    ('thirdWon', 'thirdLost', 'third')]:
        require(act[a] + act[b] <= act[c], 'COUNTS')
    return gain, time


def exact(event, model):
    doc = json.loads(model)
    meta = doc.pop('meta')
    require(doc == json.loads(event['formula']), 'MODEL')
    require(hashlib.sha256(event['formula'].encode()).hexdigest() == event['hash'], 'HASH')
    return meta


def segment(row):
    if row is None:
        return [None] * 4
    r = row['tape'].replace('x', '').replace('-', '')
    require(row['actions'] == len(r) and row['hits'] == r.count('1')
            and row['longest'] == max(map(len, r.split('1'))), 'SEGMENT')
    return [row['hits'], len(r), row['longest'], row['unscored']]


def evaluate(records, events):
    births = {(m['frame'], m['hash']): m for m in records if m['kind'] == 'birth'}
    issued = {(m['frame'], m['hash']): m for m in events if m['part'] == 'DEVELOP'}
    require(issued.keys() == births.keys(), 'ISSUED')
    for key in issued:
        verify_tapes(issued[key], births[key])
    all_rows = {(m['origin'], m['hash'], m['frame']): m for m in events}
    require(len(all_rows) == len(events), 'DUPLICATE')
    steps = [m for m in records if m['kind'] == 'generation']
    frames = list(dict.fromkeys(m['frame'] for m in steps))
    require(len(frames) == 3 and all(m.get('holdoutAccesses') == 0 for m in steps), 'FUTURE')
    output, proofs, repairs, tensor, decisions = [], {}, {}, Counter(), Counter()
    repairs_run = []
    for step in steps:
        frame, g = step['frame'], step['generation']
        for role in ROLES:
            p = step.get('setFitR24_' + role)
            q = step.get('setResultR24_' + role)
            if not p or p.get('state') != 'PROPOSED':
                require(q is None, 'UNPROPOSED')
                continue
            require(p['formal'] is False and q['formal'] is False
                    and p['scope'] == q['scope'] == 'EXPOSED_ACTION_COMPARISON', 'SCOPE')
            child, parents = p['child'], [p['left'], p['right']]
            require(p['generation'] == g and p['role'] == role and len(set(parents)) == 2, 'IDENTITY')
            basis = p['basis']
            require(basis['state'] == 'ALIGNED_RESIDUAL' and basis['stop'] == p['cuts'][1]
                    and p['cuts'][0] < basis['middle'] < basis['stop'], 'PREFIX')
            require(len(basis['periods']) == 2 and basis['periods'][0] < basis['periods'][1]
                    and basis['path'] == p['path'] and (p['path'] & 32767) == basis['choice'][0]
                    and basis['choice'][3] > 0, 'BASIS')
            require(len(p['held']) == 3 and all(m['passed'] for m in p['held']) == p['trainGain'], 'FOLDS')
            decisions[q['state']] += 1
            if q['state'] == 'NOT_EXECUTED':
                require(not q['passed'], 'UNEXECUTED')
                continue
            key = frame, child
            b, e = births[key], issued[key]
            require(b['generation'] == g and b['proof'] == q['execution']
                    and b['parents'] == parents and p['target'] == e['position'], 'EXECUTION')
            require(exact(e, q['executable'])['parents'] == parents and
                    e['ast'].startswith('(' + role + ' '), 'PROGRAM')
            ctrl, full = q['controls'], q['full']
            require([arm['arm'] for arm in ctrl] == ARMS, 'PANEL')
            require([full[k] for k in ['hits', 'actions', 'longestObservedActionLosses', 'unscored']]
                    == segment(e) and full['valid'] == b['scored']
                    and full['opportunities'] == len(e['tape']), 'SUMMARY')
            require(q['passed'] == (q['state'] == 'DEVELOPMENT_GAIN'), 'VERDICT')
            if q['passed']:
                require(p['trainGain'] and all(arm['gain'] for arm in ctrl) and
                        100 * e['hits'] >= 35 * e['actions'] and e['longest'] <= 6
                        and 100 * e['actions'] >= 15 * len(e['tape']), 'GATE')
            effects = []
            for j, name in enumerate(('primary', 'secondary')):
                parent = frame, parents[j]
                old = issued[parent]
                require(old['position'] == e['position'] and old['arm'] < g
                        and ctrl[j]['id'] == parents[j] and ctrl[j]['tau'] == float.fromhex(old['temperature']),
                        'PARENT')
                exact(old, q[name])
                effects.append(recompute(e['tape'], old['tape'], births[parent]['scoreAllR24'], ctrl[j]))
            proofs[(frame, g, role)] = (q, p, effects)
            row = [frames.index(frame), g, role, child, *parents, e['position'], p['path'],
                   *basis['periods'], *basis['common'], sum(m['passed'] for m in p['held']),
                   sum(arm['gain'] for arm in ctrl), q['state']]
            for rank, time in effects:
                row.extend((rank, round(time, 6)))
            for n in range(3):
                idx = frames.index(frame) + n
                later = all_rows[frame, child, frames[idx]] if idx < len(frames) else None
                if later:
                    require(later['formula'] == e['formula'] and later['temperature'] == e['temperature']
                            and (not n or later['part'] == 'LATER_EXPOSED'), 'FROZEN')
                row.extend(segment(later))
            output.append(row)

        failure = step.get('ruleSearchR24', {}).get('actionTimingFailureR24')
        if failure:
            q, p, effects = proofs[frame, g, failure['role']]
            require(failure['formal'] is False and failure['execution'] == q['execution']
                    and failure['plan'] == q['plan'] and failure['hash'] == p['child']
                    and not q['passed'], 'REPAIR_ORIGIN')
            require(len(failure['effects']) == 2 and all(rank == pair[0] and near(time, pair[1])
                    for (rank, time), pair in zip(effects, failure['effects']))
                    and any(rank > 0 and time < 0 for rank, time in effects), 'REPAIR_EFFECT')
            repairs[frame, g] = failure
        fit = step.get('conditionalInductionR24', {})
        if 'timingRepair' in fit:
            f = repairs[frame, g - 1]
            require(fit['timingRepair'] == f['seal'] and fit['parent'] == f['hash'] and
                    fit['verifiedExecution'] == f['execution'] and fit['effects'] == f['effects']
                    and fit['formal'] is False, 'REPAIR_REPLAY')
            if 'child' in fit:
                source, child = (frame, f['hash']), (frame, fit['child'])
                y, z = issued[source], issued[child]
                require(births[child]['parents'] == [source[1]] and z['arm'] == g and
                        y['ast'] == z['ast'] and y['temperature'] == z['temperature'] and
                        births[source]['scoreAllR24'] == births[child]['scoreAllR24'] and
                        json.loads(z['formula'])['selector']['conditionalRuleR24'] == fit['code'],
                        'REPAIR_EXECUTED')
                result = step['conditionalControlR24']
                require(result['formal'] is False and
                        [result['full'][k] for k in ['hits', 'actions', 'longestObservedActionLosses', 'unscored']]
                        == segment(z), 'REPAIR_SUMMARY')
                if result['passed']:
                    panel = result['retestedActionR24']
                    require(panel['formal'] is False and panel['passed'] and panel['policy'] == z['hash']
                            and [arm['arm'] for arm in panel['controls']] == ARMS, 'REPAIR_CONTROLS')
                repairs_run.append(dict(parent=source[1], child=child[1], segment=frames.index(frame),
                                        parentCounts=segment(y), childCounts=segment(z),
                                        state=result['state']))
            if 'thirdOrderStudyR24' in fit:
                m = fit['thirdOrderStudyR24']
                require(m['formal'] is False and m['available'] == fit['available'], 'TENSOR_SIZE')
                if m['available'] >= 192:
                    require(0 <= m['supported'] <= math.prod(m['dimensions']) <= fit['comparisons'], 'TENSOR_COST')
                if 'counts' in m:
                    require(len(m['counts']) == len(m['hits']) == 8 and
                            all(n >= max(24, s) and s >= 0 for n, s in zip(m['counts'], m['hits']))
                            and sum(m['counts']) == m['support'] <= m['available'], 'TENSOR_CELLS')
                    sufficient = m['conditionalGain'] > m['conditionalCost'] and m['gain'] > m['cost']
                    require(sufficient == (m['state'] in ('FORMED', 'NO_DISTINCT_RULE')), 'TENSOR_GAIN')
                tensor[m['state']] += 1
    require(output and len(output) == len(proofs), 'EMPTY')
    return output, dict(exposed=True, formal=False, independent=False, generationCount=len(steps),
                        executed=len(output), timingChildren=repairs_run, decisions=decisions, timingFailures=len(repairs),
                        thirdOrder=tensor, conditionalRepairs=sum('timingRepair' in x.get(
                            'conditionalInductionR24', {}) for x in steps),
                        comparisons=2 * len(output), holdoutAccesses=0)


def main(dst):
    records = [json.loads(line) for line in Path('log').read_text().splitlines()]
    events = [json.loads(line) for line in Path('events.jsonl').read_text().splitlines()]
    rows, report = evaluate(records, events)
    fields = ('segment generation role hash left right position path period1 period2 support1 support2 '
              'trainFoldsPassed controlsPassed status rankLeft timeLeft rankRight timeRight').split()
    for phase in ('first', 'next', 'last'):
        fields += [phase + k for k in ('Hits', 'Actions', 'LongestLosses', 'Unscored')]
    require(all(len(r) == len(fields) for r in rows), 'EXPORT')
    dst.mkdir(parents=True, exist_ok=True)
    with (dst / 'actions.csv').open('w', newline='', encoding='utf-8') as handle:
        out = csv.writer(handle)
        out.writerow(fields)
        out.writerows(rows)
    report['actionsSHA256'] = hashlib.sha256((dst / 'actions.csv').read_bytes()).hexdigest()
    payload = json.dumps(report, ensure_ascii=False, sort_keys=True)
    (dst / 'action-report.json').write_text(payload + '\n', encoding='utf-8')
    print(payload)


if __name__ == '__main__':
    main(Path(sys.argv[1]))
