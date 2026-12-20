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

ROLES = ('set_cover', 'set_exchange', 'set_innovation', 'set_partition')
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


def evidence(values, threshold, issued):
    n, h, later, wins = values
    require(0 <= h <= n and 0 <= wins <= later, 'LOCAL_COUNTS')
    if min(n, later) < 24:
        return 0
    frozen = (h + .5) / (n + 1.)
    # Score test at the reference is equivalent to comparing the
    # corresponding Wilson bound. No dependence on the Java routine.
    z = (wins - later * threshold) / math.sqrt(later * threshold * (1 - threshold))
    direction = -1 if issued else 1
    if direction * z <= 1.6448536269514722 or direction * (frozen - threshold) <= 0:
        return 0
    return wins * math.log(frozen / threshold) + (later - wins) * math.log((1 - frozen) / (1 - threshold))


def recover(ops, leaves):
    if not ops:
        return [leaves[0]]
    split = len(leaves) // 2
    yes, no = recover(ops[1:], leaves[split:]), recover(ops[1:], leaves[:split])
    return yes if yes == no else [ops[0]] + yes + no


def verify_local(fit):
    local = fit['localDecisionRepairR24']
    n = fit['available']
    require(local['formal'] is False and local['available'] == n and local['split'] == n // 2,
            'LOCAL_SPLIT')
    before = fit['unrestricted']
    require(n == before['available'], 'LOCAL_ORIGIN')
    if n < 96:
        require(local['state'] == 'NO_SUPPORT', 'LOCAL_SMALL')
        return local['state']
    projections = local['projections']
    require([p['path'] for p in projections] == [0, 1] and
            all(p['tables'] == 252 for p in projections) and
            fit['comparisons'] == before['comparisons'] + 512 +
            fit.get('withoutGeometry', {}).get('comparisons', 0), 'LOCAL_COST')
    ops = list(dict.fromkeys(p['op'] for p in projections if p['op'] not in (0, local['forbidden'])))
    if not ops:
        require(local['state'] == 'NO_DIRECTION', 'LOCAL_DIRECTION')
        return local['state']
    require(local['axes'] == ops and len(local['cells']) == 2 ** len(ops), 'LOCAL_AXES')
    actions = []
    opened = closed = unchanged = first = second = 0
    cost = math.log(2 * len(local['cells']))
    for cell in local['cells']:
        require(len(cell) == 8, 'LOCAL_CELL')
        first += cell[0] + cell[4]
        second += cell[2] + cell[6]
        add = evidence(cell[:4], .35, False) > cost
        drop = evidence(cell[4:], .30, True) > cost
        if add == drop:
            actions.append(-3)
            unchanged += cell[2] + cell[6]
        elif add:
            actions.append(-2)
            opened += cell[2]
        else:
            actions.append(-1)
            closed += cell[6]
    require(actions == local['instructions'] and [opened, closed, unchanged] ==
            [local['opened'], local['closed'], local['retained']], 'LOCAL_DECISIONS')
    require(first <= n // 2 and second <= n - n // 2 and
            first + second + local['unknown'] == n, 'LOCAL_COVERAGE')
    change = opened + closed > 0 and unchanged >= 24 and 2 * first >= n // 2 and 2 * second >= n - n // 2
    if change:
        require(local['state'] == 'LOCAL_CHANGE' and local['program'] == fit['code']
                == recover(ops, actions), 'LOCAL_RULE')
    else:
        require(local['state'] == 'NO_REPRODUCIBLE_CHANGE' and not local.get('program') and
                fit.get('code') == before.get('code'), 'LOCAL_REJECT')
    return local['state']


def check_differences(mask, fold, passed):
    opened, added, closed, lost, ok = mask
    require(opened + closed == fold[5] and opened - closed == fold[1] - fold[3] and
            added - lost == fold[2] - fold[4] and 0 <= added <= opened and 0 <= lost <= closed,
            'CHANGES')
    expect = opened + closed > 0 and 100 * added >= 35 * opened and (not closed or 100 * lost < 30 * closed)
    require(ok == expect and (not passed or ok), 'MASK_CROSS_SUBSIDY')


def check_field(plan):
    basis, f = plan['basis'], plan['forward']
    role = plan['role']
    transfer = role in ('set_innovation', 'set_partition')
    dimension = 48 if transfer else 12
    if role == 'set_partition':
        require(f['partition'] == 'R24_CONDITIONAL_PARTITION_1' and
                basis['laggedDimension'] == dimension and len(basis['laggedSamples']) == 2, 'PARTITION_ABI')
        require(all(24 <= n <= prior <= total for n, prior, total in zip(
                basis['common'], basis['laggedSamples'], basis['samples'])), 'PARTITION_SUPPORT')
        require(all(type(f[k]) is int and f[k] >= 0 for k in (
            'trained', 'emitted', 'changed', 'same', 'wins', 'losses', 'localLead',
            'partitionGrowth', 'partitionPruned', 'partitionJoint', 'partitionNested',
            'partitionRestarts', 'partitionStale', 'partitionPaired', 'partitionTied', 'partitionResolved')), 'PARTITION_COUNT')
        require(f['partitionTied'] + f['partitionPaired'] == f['trained'] and
                f['partitionResolved'] <= f['partitionTied'], 'PARTITION_TIE')
        require(f['localLead'] <= f['emitted'] == f['changed'] + f['same'] <= plan['cuts'][4]
                and f['wins'] + f['losses'] <= min(f['trained'], f['emitted'])
                and f['partitionStale']+f['partitionRestarts'] <= f['trained'] <= plan['cuts'][4]
                and f['partitionJoint']+f['partitionNested'] <= f['partitionGrowth'] <= 6*f['trained']
                and 0 <= f['partitionGrowth']-f['partitionPruned'] <= 6, 'PARTITION_TREE')
        shared, overlap, labels = (f['partition'+s] for s in ('CommonHits', 'Overlap', 'Groups'))
        require(all(len(xs) == 4 and all(type(v) is int and v >= 0 for v in xs)
                    for xs in (shared, overlap, labels)), 'PARTITION_BINS')
        require(sum(labels) == sum(overlap) == f['partitionPaired'] <= f['trained'] and not shared[0]
                and sum(shared) == labels[3] and all(a <= b for a, b in zip(shared, overlap))
                and labels[1] + labels[2] <= sum(overlap[:3]), 'PARTITION_WINNER')
    if role == 'set_innovation':
        require(f['transition'] == 'R24_INNOVATION_TRANSPORT_3' and
                basis['laggedDimension'] == dimension and len(basis['laggedSamples']) == 2, 'LAG_ABI')
        require(all(24 <= n <= prior <= total for n, prior, total in zip(
                basis['common'], basis['laggedSamples'], basis['samples'])), 'LAG_SUPPORT')
        require(all(type(f[k]) is int and f[k] >= 0 for k in (
            'trained', 'emitted', 'linked', 'positions', 'priorEpoch', 'restarts', 'reversals',
            'localLead', 'oriented', 'comparedLink', 'changedLink', 'savedLink', 'lostLink',
            'treeLearned', 'treeBulk', 'treeGrown', 'treePruned', 'treePredicted', 'treeDepth',
            'treeCompared', 'treeChanged', 'treeSaved', 'treeLost',
            'treeOffers', 'treeRanked', 'treeAdded', 'treeDropped', 'treeReversed', 'treeAddsSettled', 'treeAddsHit', 'treeDropsSettled', 'treeDropsHit')), 'COUNT')
        require(0 <= f['positions'] < 1024 and (f['positions'] != 0) == (f['linked'] > 0)
                and f['positions'].bit_count() <= f['linked'] <= plan['cuts'][4]
                and f['reversals'] <= min(f['linked'], f['restarts'])
                and f['restarts'] + f['priorEpoch'] <= f['trained']
                and max(f['localLead'], f['oriented']) <= f['emitted'], 'RENEWAL')
        require(f['savedLink'] <= f['wins'] and f['lostLink'] <= f['losses']
                and f['lostLink'] + f['savedLink'] <= f['changedLink'] <= f['comparedLink']
                <= min(f['localLead'], f['linked'], f['trained']), 'TILT')
        require(f['treeBulk'] <= f['treeLearned'] <= plan['cuts'][4]
                and f['treePruned'] <= f['treeGrown'] <= 10*f['treeLearned']
                and f['treeGrown']-f['treePruned'] <= (1+f['resets'])*(1536-10)
                and f['treeDepth'] <= min(12, f['treeGrown'])
                and f['treePredicted'] <= plan['cuts'][4], 'BLOCK')
        require(f['treeSaved'] <= f['wins'] and f['treeLost'] <= f['losses']
                and f['treeLost'] + f['treeSaved'] <= f['treeChanged'] <= f['treeCompared']
                <= min(f['emitted'], f['treePredicted'], f['trained']), 'ROUTE')
        require(f['treeChanged'] <= f['treeRanked'] <= f['treeOffers'] <= f['treePredicted']
                and f['treeAddsHit'] <= f['treeAddsSettled'] <= f['treeAdded']
                and f['treeDropsHit'] <= f['treeDropsSettled'] <= f['treeDropped']
                and f['treeAddsSettled']+f['treeDropsSettled'] <= f['treeCompared']
                and f['treeAdded'] + f['treeDropped'] <= f['treePredicted']
                and f['treeReversed'] <= 2*f['trained'], 'DECISION')
    require(len(basis['response']) == len(basis['common']) == len(basis['samples']) == 2
            and all(len(w) == dimension and all(math.isfinite(z) for z in w)
                    for w in basis['response']), 'WIDTH')
    left, right = basis['response']
    dot = math.fsum(a*b for a,b in zip(left, right))
    denominator = math.sqrt((1+math.fsum(a*a for a in left))*(1+math.fsum(a*a for a in right)))
    require(basis['choice'][1:3] == basis['common'] and near(basis['choice'][3], dot/denominator), 'ALIGNMENT')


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
    changes = Counter()
    innovation, partition = Counter(), Counter()
    repairs_run, deferred = [], []
    tickets = {(r['frame'], r['generation']): r['ruleSearchR24'] for r in steps if 'ruleSearchR24' in r}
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
            check_field(p)
            if role == 'set_partition':
                partition.update({k:p['forward'][k] for k in (
                    'trained','emitted','wins','losses','partitionGrowth','partitionPruned',
                    'partitionJoint','partitionNested','partitionRestarts','partitionStale','partitionPaired',
                    'partitionTied','partitionResolved')})
                partition['proposed'] += 1
                partition['executed'] += int(q['state'] != 'NOT_EXECUTED')
            if role == 'set_innovation':
                innovation.update({k:p['forward'][k] for k in (
                    'trained', 'emitted', 'linked', 'priorEpoch', 'restarts', 'reversals', 'oriented',
                    'comparedLink', 'changedLink', 'savedLink', 'lostLink')})
                innovation['proposed'] += 1
                innovation['executed'] += int(q['state'] != 'NOT_EXECUTED')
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
            ticket = tickets[frame, g-1]
            require(fit['generation'] == g and fit['ticket'] == ticket['seal'] and fit['dataset'] == ticket['dataset']
                    and fit['split'] == ticket['split'] and fit['scope'] == 'EXPOSED_RULE_COMPARISON'
                    and ticket['formal'] is False and fit['parent'] == ticket['hash']
                    and fit['timingRepair'] == f['seal'] and fit['parent'] == f['hash']
                    and fit['formal'] is False and fit['effects'] == f['effects'], 'REPAIR_TICKET')
            if fit['state'] == 'BUDGET_WAIT' and 'verifiedExecution' not in fit:
                allowed = set('abi dataset effects family formal generation parent previousRule scope split state ticket timingRepair units'.split())
                require(set(fit) == allowed and type(fit['units']) is int and fit['units'] > 4294967296
                        and 'conditionalControlR24' not in step, 'UNEXECUTED')
                deferred.append(dict(parent=fit['parent'], generation=g, units=fit['units'], segment=frames.index(frame)))
                continue
            require(fit['timingRepair'] == f['seal'] and fit['parent'] == f['hash'] and
                    fit['verifiedExecution'] == f['execution'] and fit['effects'] == f['effects']
                    and fit['formal'] is False, 'REPAIR_REPLAY')
            if 'localDecisionRepairR24' in fit:
                changes[verify_local(fit)] += 1
            if 'child' in fit:
                source, child = (frame, f['hash']), (frame, fit['child'])
                y, z = issued[source], issued[child]
                require(births[child]['parents'] == [source[1]] and z['arm'] == g and
                        y['ast'] == z['ast'] and y['temperature'] == z['temperature'] and
                        births[source]['scoreAllR24'] == births[child]['scoreAllR24'] and
                        json.loads(z['formula'])['selector']['conditionalRuleR24'] == fit['code'],
                        'REPAIR_EXECUTED')
                result = step['conditionalControlR24']
                require(fit['trainSelectors'] == 2 and result['selectionSelectors'] == len(result['arms']),
                        'SHARED_SCORES')
                require(result['formal'] is False and
                        [result['full'][k] for k in ['hits', 'actions', 'longestObservedActionLosses', 'unscored']]
                        == segment(z), 'REPAIR_SUMMARY')
                if 'localDecisionRepairR24' in fit:
                    require(len(fit['held']) == len(fit['maskChanges']) == 3, 'MASK_FOLDS')
                    for fold, mask in zip(fit['held'], fit['maskChanges']):
                        check_differences(mask, fold, fit['trainGain'])
                    parent, = [x for x in result['arms'] if x['control'] == 'PARENT']
                    check_differences(result['maskChanges'], parent['changed'], result['passed'])
                    changed = [(i, j) for i, j in zip(y['tape'], z['tape']) if i != j and 'x' not in (i, j)]
                    require(all('-' in pair for pair in changed), 'MASK_IDENTITY')
                    for name, k in (('added', 0), ('avoided', 1)):
                        subset = [pair[1 - k] for pair in changed if pair[k] == '-']
                        require([len(subset), subset.count('1')] == [parent[name], parent[name + 'Wins']],
                                'MASK_ATTRIBUTION')
                    if 'program' in fit['localDecisionRepairR24'] and 'code' in fit['unrestricted']:
                        require('FREE_RULE' in [x['control'] for x in result['arms']], 'MASK_CONTROL')
                if result['passed']:
                    panel = result['retestedActionR24']
                    require(panel['formal'] is False and panel['passed'] and panel['policy'] == z['hash']
                            and [arm['arm'] for arm in panel['controls']] == ARMS, 'REPAIR_CONTROLS')
                repairs_run.append(dict(parent=source[1], child=child[1], segment=frames.index(frame),
                                        parentCounts=segment(y), childCounts=segment(z),
                                        state=result['state']))
            broad = fit.get('unrestricted', fit)
            if 'thirdOrderStudyR24' in broad:
                m = broad['thirdOrderStudyR24']
                require(m['formal'] is False and m['available'] == fit['available'], 'TENSOR_SIZE')
                if m['available'] >= 192:
                    require(0 <= m['supported'] <= math.prod(m['dimensions']) <= broad['comparisons'], 'TENSOR_COST')
                if 'counts' in m:
                    require(len(m['counts']) == len(m['hits']) == 8 and
                            all(n >= max(24, s) and s >= 0 for n, s in zip(m['counts'], m['hits']))
                            and sum(m['counts']) == m['support'] <= m['available'], 'TENSOR_CELLS')
                    sufficient = m['conditionalGain'] > m['conditionalCost'] and m['gain'] > m['cost']
                    require(sufficient == (m['state'] in ('FORMED', 'NO_DISTINCT_RULE')), 'TENSOR_GAIN')
                tensor[m['state']] += 1
    require(output and len(output) == len(proofs), 'EMPTY')
    return output, dict(exposed=True, formal=False, independent=False, generationCount=len(steps),
                        executed=len(output), trainingInnovation=innovation, trainingPartition=partition, timingDeferred=deferred, timingChildren=repairs_run, decisions=decisions, timingFailures=len(repairs),
                        localDecisions=changes, thirdOrder=tensor, conditionalRepairs=sum('timingRepair' in x.get(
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
