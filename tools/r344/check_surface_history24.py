"""Reconcile R24 rank / path / tensor replays with original gate drafts.

Run from the archive with the output directory of SurfaceReplayR24.
No future sample, selection authority or execution is obtained here.
"""
import hashlib
import json
import math
import re
import sys
from collections import Counter
from pathlib import Path

ROLES = ('rank_surface', 'rank_area', 'intensity_tensor')
COUNTS = ('compared', 'changed', 'won', 'lost', 'one', 'added', 'removed',
          'opened', 'openedHits', 'held', 'heldHits', 'third', 'thirdWon', 'thirdLost')
SCOPE = 'EXPOSED_RANK_RESEARCH'


def require(ok, code):
    if not ok:
        raise ValueError(code)


def pairs(parts):
    result = dict(parts)
    require(len(parts) == len(result), 'DUPLICATE_KEY')
    return result


def bad_number(value):
    raise ValueError('NONFINITE')


def read(line):
    return json.loads(line, object_pairs_hook=pairs, parse_constant=bad_number)


def load(directory):
    with open('log', 'rb') as src:
        records = [(hashlib.sha256(s.strip()).hexdigest(), read(s))
                   for s in src if b'"kind":"generation"' in s]
    with (directory / 'replayed').open('rb') as src:
        evidence = [read(s) for s in src]
    with (directory / 'panels').open('rb') as src:
        frames = [read(s) for s in src]
    return records, evidence, frames


def fold(d):
    available, acts, hits, net, streak, draw = d['trial']
    other, ref, before, old, run, peak = d['base']
    for scanned, n, won, pnl, loss, decline in (d['base'], d['trial']):
        require(0 <= won <= n <= scanned <= d['due'] and pnl == 99 * won - 30 * n
                and 0 <= loss <= n - won and 30 * loss <= decline <= 30 * (n - won), 'PNL')
    require(acts - ref == d['added'] - d['removed'] and
            0 <= d['overlap'] <= min(available, other) and
            d['changes'] <= d['due'] and 0 <= d['squaredUtilityDelta'] <= d['due'] * 9801, 'OVERLAP')
    ready = d['due'] >= 64 and d['overlap'] >= 32 and min(acts, ref) >= 8 and d['changes'] > 0
    base = 99 * max(1, d['due'])
    margin = (net - old - math.sqrt(d['squaredUtilityDelta'])) / base
    value = margin + min(0., d['logGain'] / max(1, d['overlap']))
    value += min(0., d['brierGain'] / max(1, d['overlap']))
    value -= (max(0, draw - peak) + 30 * max(0, streak - run)) / base
    strong = (ready and margin > 0 and net > 0 and d['logGain'] > 0 and d['brierGain'] >= 0
              and d['overUniform'] > 0 and hits * ref > before * acts and streak <= run and draw <= peak)
    require(abs(d['pairedMargin'] - margin) < 1.e-10 and abs(d['quality'] - value) < 1.e-10
            and d['passed'] is strong, 'FOLD')
    return ready and value > 0, strong


def receipt(plan, gen, role, ticket, gate, cohort):
    design = ticket['designs'][role]
    require(plan['generation'] == gen and plan['law'] == role and plan['scope'] == SCOPE
            and plan['formal'] is False and plan['state'] == 'PROPOSED'
            and plan['dataset'] == ticket['dataset'] and plan['source'] == ticket['seal']
            and plan['shape'] == design['shape'] and plan['key'] == design['key']
            and plan['pilots'] == ticket['pilots'] and plan['matrix'] == design['matrix'], 'ORIGIN')
    expected = list(dict.fromkeys(design[x]['id'] for x in ('path', 'context', 'interval') if x in design))
    p = read(plan['formula'])
    require(plan['formula'] == gate[0] and p['meta']['generation'] == gen
            and p['meta']['parents'] == expected == plan['parents']
            and p['model']['ast'].startswith('(' + role + ' '), 'FORMULA')
    bounds = plan['bounds']
    require(len(set(bounds)) == 5 and sorted(bounds) == bounds and bounds[:2] == [ticket['from'], ticket['end']]
            and bounds[-1] + cohort['rows'] == plan['until'] <= 10000, 'CLOCK')
    steps = plan['steps']
    require(len(steps) == 10 and all(type(x) is int and 0 < x <= 1 << 32 for x in steps)
            and steps[0] == steps[1] == steps[5] and steps[2:5] == steps[6:9]
            and sum(steps) == plan['cost'], 'BUDGET')
    tests = plan['train']
    require([z['reference'] for z in tests] == ['LAG_ONLY'] + expected, 'TRAIN')
    for test in tests:
        trials = [fold(x) for x in test['folds']]
        require(len(trials) == 3 and test['passed'] is
                (trials[0][0] and trials[1][0] and trials[2][1]), 'TRAIN')
    require(plan['trainGain'] is all(x['passed'] for x in tests), 'TRAIN')


def longest(q):
    if not q['actions']:
        require(q['longestObservedActionLosses'] is None and q['rate'] is None, 'NO_SAMPLE')
        # The low-level accumulator starts at zero. A displayed zero
        # would be misleading when there are no actions.
        return 0
    require(type(q['longestObservedActionLosses']) is int and
            0 <= q['longestObservedActionLosses'] <= q['actions'] - q['hits'], 'STREAK')
    return q['longestObservedActionLosses']


def action(role, gen, plan, result, witness, counts):
    full = result['full']
    require(witness['summary'] == full and witness['status'] == 'BORN', 'ACTION')
    n, h = full['actions'], full['hits']
    require(0 <= h <= n <= full['valid'] <= full['opportunities'] and
            full['valid'] + full['unscored'] == full['opportunities'] and
            full['holds'] == full['valid'] - n and
            longest(full) <= n - h, 'SCORE')
    counts['actions'] += n
    counts['hits'] += h
    counts['executed'] += 1
    counts['min250'] += n >= 250
    counts['above35At250'] += n >= 250 and 100*h >= 35*n
    counts['trainedGain'] += plan['trainGain']
    counts['streakWithinSix'] += n > 0 and longest(full) <= 6
    arms = plan['parents'] + ['NO_LEFT', 'NO_RIGHT']
    if role == ROLES[2]:
        arms += ['NO_THIRD', 'PAIR_ONLY']
    arms += ['MAIN_ONLY', 'JOINT_ONLY', 'LAG_ONLY', 'NO_LINK', 'DENSE_ONLY', 'RAW_RESPONSE',
             'NO_SWAP', 'NO_TIME', 'OTHER', 'UNSPLIT', 'ON_TIME', 'UNCALIBRATED', 'FROZEN']
    require(arms == [x['arm'] for x in result['controls']] and set(witness['arms']) == set(arms), 'CONTROL_ORDER')
    audit = result['learning']
    pair = audit['sameReceipt']
    calendar = result['calendar']
    require(calendar['attempt'] == (gen + 1) * (1 + len(arms) + 3 * plan['pilots']), 'ATTEMPTS')
    good = (plan['trainGain'] and n > 0 and 100*h >= 35*n and 100*n >= 15*full['opportunities']
            and longest(full) <= 6 and audit['inputs'][4] > 0 and pair[2] > pair[3]
            and audit['allForecastLogGain'] > 0 and audit['allForecastBrierGain'] >= 0
            and calendar['verdict'] == 'NO_REFUTATION')
    for control in result['controls']:
        name = control['arm']
        counts['controls'] += 1
        q = control['control']
        x = control['exchanges']
        expected = [q['actions'], q['hits'], longest(q), q['actionHash'], [x[k] for k in COUNTS]]
        require(witness['arms'][name] == expected, 'REPLAY')
        same, gain = control['state'] == 'INACTIVE_IDENTICAL', control['gain']
        m = control['paired']
        require(x['won'] + x['lost'] <= x['changed'] <= x['compared'] <= n and
                x['rankGain'] == x['won'] - x['lost'] and
                abs(x['timeGain'] - (x['openedHits'] - x['heldHits'] - .3 * (x['opened'] - x['held']))) < 1.e-9
                and abs((m['meanUtilityDifference'] or 0.)*m['valid'] - x['rankGain'] - x['timeGain']) < 1.e-8, 'EXCHANGE')
        stable = fold(control['quality'])[1]
        if name == 'FROZEN':
            require(control['state'] == 'FROZEN_EMPTY' and q['valid'] == q['actions'] == 0 and gain is False, 'FREEZE')
        elif same:
            require(gain is False and full == q and m['changed'] == 0 and name in
                    ('ON_TIME', 'UNSPLIT', 'NO_LINK', 'DENSE_ONLY', 'NO_SWAP', 'NO_TIME'), 'IDENTITY')
        else:
            windows = (full['opportunities'] < 720 or
                       full['completeScoredBlocks720'] == q['completeScoredBlocks720'] > 0 and
                       full['minimumRate720'] >= max(q['minimumRate720'], .3))
            better = (stable and m['valid'] >= 200 and m['commonActions'] >= 30 and m['changed'] > 0 and
                      m['hitDifference'] > 0 and m['meanUtilityDifference'] > 0 and h > .3*n and
                      full['meanClassLogLoss'] < q['meanClassLogLoss'] and windows and
                      longest(full) <= q['longestObservedActionLosses'] and
                      h*q['actions'] > n*q['hits'] and full['meanTop3Brier'] < q['meanTop3Brier'] and x['rankGain'] > 0)
            require(gain is better and control['state'] == ('PAIRED_GAIN' if better else 'NO_PAIRED_GAIN'), 'VETO')
            good &= better
    require(result['passed'] is good and result['state'] == ('DEVELOPMENT_GAIN' if good else 'NO_RELIABLE_GAIN'), 'PROMOTION')
    counts['developmentGain'] += good



def verify(records, evidence, frames, partial=False):
    require(len(records) == len(evidence) and len(records) > 0 and
            (partial or len(records) == 36 and len(frames) == 3), 'SIZE')
    counts = {k: Counter() for k in ROLES}
    totals = Counter()
    previous, recent, panels, used = {}, {}, {}, set()
    for (source, step), checked in zip(records, evidence):
        frame, gen = step['frame'], step['generation']
        require((frame, gen) not in used and step['births'] == 128 and step['holdoutAccesses'] == 0, 'HOLDOUT')
        used.add((frame, gen))
        require(checked['frame'] == frame and checked['generation'] == gen and checked['formal'] is False
                and checked['independent'] is False, 'IDENTITY')
        stats = panels.setdefault(frame, Counter())
        require(gen == stats['generations'] and step.get('priorSurfaceDonorsR24') == previous.get(frame), 'PRIOR')
        stats['generations'] += 1
        batch, ticket = step['birthOutcomesR24'], step['surfaceDonorsR24']
        require(ticket['formal'] is False and ticket['cohort'] == batch['digest'] and
                ticket['generation'] == batch['generation'] == gen and ticket['dataset'] == batch['dataset']
                and len(set(step['birthPolicyHashes'])) == len(step['birthPolicyHashes']) == len(batch['outcomes'])
                and step['survivors'] == batch['outcomes'].count('SURVIVED')
                and ticket['build'] == batch['build'] == step['birthBuildR24'] and batch['role'] == 'H_SELECT', 'COHORT')
        require(ticket['work'] == ticket['end']*(16384*ticket['pilots'] + 14336*ticket['measuredTriples'])
                and 0 <= ticket['measuredTriples'] <= min(ticket['pilots'], ticket['triples'])
                and checked['nominated'] == len(ticket['designs']) and set(ticket['designs']) <= set(ROLES), 'PILOT')
        for law, d in ticket['designs'].items():
            require((law == ROLES[2]) == ('interval' in d), 'ARITY')
            matrix = d['matrix']
            require(len(matrix['lower']) == 20 and matrix['value'] > 0 and
                    sum(matrix['span']) == ticket['end'] - ticket['from'], 'MATRIX')
            for key in ('path', 'context', 'interval'):
                if key not in d:
                    continue
                item = d[key]
                idx = item['index']
                require(0 <= idx < len(batch['outcomes']) and item['id'] == step['birthPolicyHashes'][idx]
                        and item['outcome'] == batch['outcomes'][idx], 'DONOR')
        stats['matrices'] += checked['nominated']
        memory = recent.setdefault(frame, [])
        drafts = {v[0]: v for v in step['surfaceGateR24']}
        offered = len(drafts)
        require(len(step['surfaceGateR24']) == offered == len(checked['profile']), 'GATE')
        if offered:
            left, consumed = step['surfaceSlotsR24']
            require(0 < offered == consumed <= left <= step['births'], 'SLOTS')
        for role in ROLES:
            plan = step.get('surfaceFitR24_' + role)
            result = step.get('surfaceResultR24_' + role)
            if plan is None or plan['state'] != 'PROPOSED':
                require(result is None and role not in checked['profile'], 'ABSENT')
                continue
            require(plan['formula'] in drafts, 'DRAFT')
            draft = drafts.pop(plan['formula'])
            receipt(plan, gen, role, previous[frame], draft, batch)
            proof = checked['profile'][role]
            require(proof['formula'] == plan['child'] and proof['status'] == draft[1]
                    and result['formal'] is False and result['scope'] == SCOPE
                    and re.fullmatch('[0-9a-f]{64}', proof['controlHash']), 'BIND')
            stats['trained'] += 1
            if draft[1] != 'BORN':
                require(result['state'] == 'NOT_EXECUTED' and result['passed'] is False
                        and result['gate'] == draft[1] and draft[2] and result['reason'] == draft[2]
                        and result['policy'] == plan['child'] and 'controls' not in result and
                        'full' not in result and 'arms' not in proof, 'UNISSUED')
                totals[result['stop']] += 1
                continue
            require(draft[3] == 1. and not draft[2], 'TAU')
            action(role, gen, plan, result, proof, counts[role])
            stats['replayed'] += 1
            stats['arms'] += len(result['controls'])
            memory.append([role, plan['shape'], plan['key'], result['passed']])
            del memory[:-32]
        require(not drafts, 'EXTRA')
        require(memory == ticket['recent'], 'FEEDBACK')
        previous[frame] = ticket
        require(checked['source'] == source, 'RAW_HASH')
    require(len(panels) == len(frames), 'FRAME')
    for panel in frames:
        stats = panels.pop(panel['frame'])
        require(panel['formal'] is False and panel['independent'] is False and panel['holdoutAccesses'] == 0
                and (partial or panel['generations'] == 12) and panel['programs'] >= panel['replayed']
                and all(panel[k] == stats[k] for k in ('generations', 'matrices', 'trained', 'replayed', 'arms')), 'SUMMARY')
        totals.update(stats)
    require(not panels and totals['replayed'] == sum(v['executed'] for v in counts.values()) and
            totals['arms'] == sum(v['controls'] for v in counts.values()), 'TOTAL')
    return dict(totals=totals, laws=counts, holdoutAccesses=0, formal=False, independent=False, scope=SCOPE)


if __name__ == '__main__':
    print(json.dumps(verify(*load(Path(sys.argv[1]))), sort_keys=True, separators=(',', ':')))
