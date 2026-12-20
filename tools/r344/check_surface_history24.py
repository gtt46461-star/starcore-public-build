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

BASE = ('rank_surface', 'rank_area', 'intensity_tensor')
PROGRAMS = ('split_surface', 'split_path', 'split_tensor')
ORIGIN = dict(zip(PROGRAMS + BASE, BASE + BASE))
ALLOCATIONS = ('swap_field', 'cycle_field')
ROLES = BASE + PROGRAMS + ALLOCATIONS
ORIGIN.update({k:k for k in ALLOCATIONS})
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


def factors(audit):
    e = audit['factors']
    require(set(e) == {'issued', 'training', 'branches', 'paired', 'program', 'search', 'logGain'}, 'TREE_FORMAT')
    for key, length in (('issued', 6), ('training', 4), ('branches', 4), ('paired', 3), ('search', 4)):
        require(len(e[key]) == length and all(type(i) is int and i >= 0 for i in e[key]), 'TREE_COUNTS')
    decisions, used, votes, unsupported, restored, changed = e['issued']
    observed, tested, stale, shifts = e['training']
    issued, removed, active, depth = e['branches']
    joined, won, lost = e['paired']
    candidates, restarts, projected, eras = e['search']
    require(used <= decisions <= audit['inputs'][0] - audit['routing']['confidence'][2]
            and used <= votes <= 9 * used and votes + unsupported <= 9 * decisions
            and restored + changed <= min(used, audit['inputs'][2])
            and won + lost <= joined <= min(changed, audit['settled'][0])
            and math.isfinite(e['logGain']) and (used or e['logGain'] == 0), 'TREE_ISSUE')
    children = candidates - 90 * eras - restarts
    require(observed <= min(audit['settled'][0], decisions)
            and tested + stale <= 450 * observed and shifts <= min(removed, restarts)
            and restarts <= tested and projected <= issued and 1 <= eras <= 10001
            and 0 <= children <= issued * 80 and children % 10 == 0, 'TREE_SEARCH')
    require(issued - removed == active <= 9 and issued <= observed * 9
            and depth <= min(9, issued) and bool(depth) == bool(issued)
            and (issued or used + unsupported == 0), 'TREE_MASS')
    text = e['program']
    require(isinstance(text, str) and 0 < len(text) <= 64, 'TREE_FORMAT')

    def walk(index, size, level):
        if text[index:index+1] == '.':
            return index + 1, 0, 0
        test = re.match(r'\(([0-9])/([1-9])[+-]', text[index:])
        require(test and 0 < int(test[2]) < size and level <= depth, 'TREE_FORMAT')
        split = int(test[2])
        index, a, x = walk(index + 5, split, level + 1)
        index, b, y = walk(index, size - split, level + 1)
        require(text[index:index+1] == ')', 'TREE_FORMAT')
        return index + 1, a + b + 1, x + y + int(int(test[1]) >= 8)

    end, n, axes = walk(0, 10, 1)
    require(end == len(text) and n == active and axes <= projected, 'TREE_FORMAT')
    return used > 0 and e['logGain'] > 0 and won >= lost


def transfer(role, plan, ticket):
    a = plan['allocationScreen']
    width = 6 if role == ALLOCATIONS[1] else 3
    n = ticket['end'] - ticket['from']
    rows, sums = a['rows'], a['sums']
    require(len(rows) == len(sums) == 2*width and set(a) == {'term','sums','transfer','rows'}, 'SCREEN')
    best, term = 0., -1
    for j, count in enumerate(rows):
        require(type(count) is int and 0 <= count <= (n//2 if j < width else n-n//2)
                and math.isfinite(sums[j]) and abs(sums[j]) <= 10*count, 'SCREEN')
        if j >= width or min(count, rows[width+j]) < 10:
            continue
        beta = sums[j]/(1+count)
        gain = beta*(2*sums[j+width]-beta*rows[j+width])
        if gain > best:
            best, term = gain, j
    require(type(a['term']) is int and a['term'] == term >= 0
            and abs(best - a['transfer']) < 1.e-10, 'SCREEN')


def assignment(audit, n, role):
    require(set(audit) == {'assignment'}, 'ASSIGNMENT')
    a = audit['assignment']
    require(len(a) == 11 and 0 < n <= 10000, 'ASSIGNMENT')
    for k, size, multiplier in (('offers',5,1), ('arrivals',6,1), ('updates',6,1), ('exposures',4,120),
                                ('clocks',7,32), ('capacity',4,1), ('whole',5,640), ('validation',5,1)):
        require(len(a[k]) == size and all(type(v) is int and 0 <= v <= n*multiplier for v in a[k]), 'ASSIGNMENT')
    missing, ready, issued, used, judged = a['offers']
    visible, late, cleared, expired, pending, overdue = a['arrivals']
    learned, stale, opened, retained, retired, deep = a['updates']
    instances, questions, attempts, eligible = a['exposures']
    trained, selected, changes, choices, segments, left, right = a['clocks']
    full, empty, revoked, shifted = a['capacity']
    require(missing + ready == n and used <= issued <= ready and judged <= min(issued, visible)
            and visible + cleared + expired + pending == ready and pending <= 128 and overdue == 0
            and late <= visible == learned + stale, 'ARRIVALS')
    require(retained == opened - retired <= deep <= min(opened, 3) and opened <= learned
            and revoked + shifted <= retired and eligible + full + empty + revoked == learned, 'CAPACITY')
    cycle = role == ALLOCATIONS[1]
    require(instances == (120 if cycle else 45)*visible and attempts <= questions
            and eligible <= questions <= 6*eligible and selected <= trained <= learned
            and changes <= ready + shifted and 1 <= segments <= n and left == right <= 10*n and left % 10 == 0,
            'EXPOSURES')
    weighed, supported, searches, selected_breaks, dependence = a['whole']
    proposed, rejected, abandoned, pending_break, compared = a['validation']
    require(supported <= weighed <= 5*ready and searches <= 20*choices
            and dependence <= selected_breaks <= searches and proposed <= min(ready,searches)
            and pending_break <= 1 and proposed == selected_breaks + rejected + abandoned + pending_break
            and 2*(selected_breaks+rejected) <= compared <= learned, 'BREAK')
    word = a['word']
    require(isinstance(word, str) and len(word) == retained
            and all(v in '012345'[:6 if cycle else max(3,j+2)] for j,v in enumerate(word)), 'WORD')
    gains = a['lossReduction']
    require(len(gains) == 4 and all(math.isfinite(x) for x in gains)
            and all(x <= judged*math.log(b)+1.e-8 for x,b in zip(gains,(3,10,3628800))), 'LOSS')
    inactive = set()
    if not revoked + shifted:
        inactive.add('NO_PRUNE')
    if not changes+selected_breaks:
        inactive.add('UNSPLIT')
    if not left + right + late + expired:
        inactive.add('ON_TIME')
    e = a['exchanges']
    require(len(e) == 14 and all(type(k) is int and 0 <= k <= 3*n for k in e[:-1]), 'EDITS')
    valid, diff, seats, adopted, settled, labelled, fit, obsolete, aw, al, rw, rl, tied, delta = e
    require(valid+tied == used and diff <= valid and diff <= seats <= 3*diff
            and adopted <= seats and labelled == fit+obsolete <= settled <= min(diff,judged)
            and fit <= learned and aw+al <= adopted and rw+rl <= seats-adopted
            and labelled == aw+al+rw+rl and math.isfinite(delta)
            and abs(delta) <= 4*math.log(10)*(rw+rl)+1.e-8, 'CREDIT')
    return used > 0 and min(gains) > 0 and aw > al and rw > rl and delta > 0, inactive


def receipt(plan, gen, role, ticket, gate, cohort):
    allocated = role in ALLOCATIONS
    design = ticket['conditionalAssignments' if allocated else 'designs'][ORIGIN[role]]
    if allocated:
        require(plan['allocationScreen'] == design['allocationScreen']
                and plan['assignmentPilots'] == ticket['assignmentPilots'], 'BASIS')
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
    require(all(type(x) is int and 0 < x <= 1 << 32 for x in steps) and sum(steps) == plan['cost'], 'BUDGET')
    tests = plan['train']
    if allocated:
        require(len(steps) == 25 and steps[:2] == steps[2:4] == steps[13:15]
                and steps[4:13] == steps[15:24] and steps[0] == bounds[4]*81920
                and steps[-1] == plan['until']*(143360+8192+32768+3072+3)
                and steps[5:12] == [2*steps[-1]]*7 and steps[12] >= 3072*plan['until'], 'BUDGET')
        assignment(plan['learning'], bounds[4], role)
        expected = ['NO_WORD','OLD_SURFACE'] + expected
    else:
        start = 7 if role in PROGRAMS else 5
        require(len(steps) == 2*start and steps[0] == steps[1] == steps[start]
                and steps[2:start] == steps[start+1:-1], 'BUDGET')
        if role in PROGRAMS:
            factors(plan['learning'])
            expected = ['NO_RULES'] + expected
        else:
            require('factors' not in plan['learning'], 'TREE_FORMAT')
        expected = ['LAG_ONLY'] + expected
    require([z['reference'] for z in tests] == expected, 'TRAIN')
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
    if role in ALLOCATIONS:
        arms += ['NO_WORD','OLD_SURFACE','NO_PRUNE','UNSPLIT','NO_ASSIGNMENT','OTHER','REORDER','ON_TIME','LOCAL_ONLY','NO_EDIT','BASE_EDIT','LINEAR_EDIT','FROZEN']
    else:
        if ORIGIN[role] == BASE[2]:
            arms += ['NO_THIRD', 'PAIR_ONLY']
        arms += ['MAIN_ONLY', 'JOINT_ONLY', 'LAG_ONLY', 'NO_LINK']
        if role in PROGRAMS:
            arms += ['NO_SWAP', 'NO_TIME', 'NO_RULES', 'ONE_SPLIT', 'NO_AXES', 'NO_RESTART',
                     'DENSE_ONLY', 'RAW_RESPONSE']
        else:
            arms += ['DENSE_ONLY', 'RAW_RESPONSE', 'NO_SWAP', 'NO_TIME']
        arms += ['OTHER', 'UNSPLIT', 'ON_TIME', 'UNCALIBRATED', 'FROZEN']
    require(arms == [x['arm'] for x in result['controls']] and set(witness['arms']) == set(arms), 'CONTROL_ORDER')
    audit = result['learning']
    pair = audit.get('sameReceipt')
    calendar = result['calendar']
    choices, tree_ok = 3 * plan['pilots'], True
    inactive = {'ON_TIME', 'UNSPLIT', 'NO_LINK', 'DENSE_ONLY', 'NO_SWAP', 'NO_TIME'}
    if role in PROGRAMS:
        tree_ok = factors(audit)
        tree = audit['factors']
        require(tree == witness.get('factors'), 'TREE_REPLAY')
        choices = len(ROLES)*plan['pilots'] + 2*tree['search'][0]
        if tree['branches'][3] <= 1:
            inactive.add('ONE_SPLIT')
        if tree['search'][1] == 0:
            inactive.add('NO_RESTART')
        if tree['search'][2] == 0:
            inactive.add('NO_AXES')
        for k, value in zip(('created', 'retired', 'activeEnd'), tree['branches']):
            counts[k] += value
        counts['nested'] += tree['branches'][3] > 1
        counts['used'] += tree['issued'][1]
        counts['newForecast'] += tree['issued'][4]
        counts['corrected'] += tree['paired'][1]
        counts['damaged'] += tree['paired'][2]
    elif role in ALLOCATIONS:
        tree_ok, inactive = assignment(audit, plan['until'], role)
        a = audit['assignment']
        require(a == witness.get('assignment'), 'ALLOCATION_REPLAY')
        choices = 8*plan['pilots'] + 9*plan['assignmentPilots'] + 2*a['exposures'][2] + a['whole'][2]
        choices += 28 + 2*a['exchanges'][2]
        for key,value in zip(('comparedRows','disagreements','challengedSeats','adopted','resolved','exclusive',
                              'labelledPairs','stalePairs','adoptedWon','adoptedLost','reversedWon','reversedLost','ties'),
                             a['exchanges']):
            counts[key] += value
        for key, value in zip(('updates','obsolete','created','activeEnd','retired'),a['updates']):
            counts[key] += value
        counts['used'] += a['offers'][3]
        counts['nested'] += a['updates'][5] > 1
        counts['newWindows'] += a['capacity'][3]
        counts['settled'] += a['arrivals'][0]
        counts['delayed'] += a['arrivals'][1]
        counts['positiveAllLoss'] += tree_ok
        for key, value in zip(('weighed','supported','searched','acceptedCuts','dependencyBreaks'),a['whole']):
            counts[key] += value
        for key, value in zip(('proposals','refused','void','pendingBreaks','comparedAfter'),a['validation']):
            counts[key] += value
    else:
        require('factors' not in audit and 'factors' not in witness, 'TREE_FORMAT')
    require(calendar['attempt'] == (gen + 1) * (1 + len(arms) + choices), 'ATTEMPTS')
    good = (tree_ok and plan['trainGain'] and n > 0 and 100*h >= 35*n and 100*n >= 15*full['opportunities']
            and longest(full) <= 6 and (role in ALLOCATIONS or audit['inputs'][4] > 0 and pair[2] > pair[3]
            and audit['allForecastLogGain'] > 0 and audit['allForecastBrierGain'] >= 0)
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
        if role in ALLOCATIONS and name in ('NO_EDIT','BASE_EDIT','LINEAR_EDIT'):
            require(x['opened'] == x['held'] == x['timeGain'] == 0 and n == q['actions']
                    and h - q['hits'] == x['rankGain'] and q['valid'] == full['valid'], 'TIMING')
        stable = fold(control['quality'])[1]
        if name == 'FROZEN':
            require(control['state'] == 'FROZEN_EMPTY' and q['valid'] == q['actions'] == 0 and gain is False, 'FREEZE')
        elif same:
            require(gain is False and full == q and m['changed'] == 0 and name in inactive, 'IDENTITY')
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
                and set(ticket['designs']) <= set(BASE), 'PILOT')
        proposed = ticket['conditionalAssignments']
        require(set(proposed) <= set(ALLOCATIONS) and 0 <= ticket['assignmentPilots'] <= ticket['pilots']
                and (not proposed or ticket['assignmentPilots'])
                and ticket['assignmentWork'] == ticket['assignmentPilots']*ticket['end']*81920
                and checked['nominated'] == len(ticket['designs']) + len(proposed), 'PILOT')
        for law, d in {**ticket['designs'],**proposed}.items():
            if law in ALLOCATIONS:
                transfer(law,d,ticket)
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
            extra, programs = step.get('factorSlotsR24', [left - consumed, 0])
            places, allocations = step.get('allocationSlotsR24', [extra - programs, 0])
            require(offered == consumed + programs + allocations and 0 <= consumed <= left <= step['births']
                    and 0 <= allocations <= places == extra - programs
                    and allocations == sum(x in ALLOCATIONS for x in checked['profile'])
                    and 0 <= programs <= extra == left - consumed
                    and programs == sum(x in PROGRAMS for x in checked['profile']), 'SLOTS')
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
            if role in ALLOCATIONS:
                require(proof.get('restoredCells') == plan['until'] * 10 and
                        re.fullmatch('[a-f0-9]{64}',proof.get('previous','')), 'PREDECESSOR')
            if role in PROGRAMS:
                require(proof.get('restoredCells') == plan['until'] * 10 and proof.get('previous')
                        == step['surfaceFitR24_' + ORIGIN[role]]['child'], 'PREDECESSOR')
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
