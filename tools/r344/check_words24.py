"""Independently reconstruct pre-draw permutation searches from verified legacy21 archives.

Usage: pipe check_recorded24.py's verified standard output to this program,
passing the matching InductionHistoryR24.log as its only argument. No raw
draw, actual action or individual ledger identity is printed.
"""
import bisect
import collections
import datetime as dt
import hashlib
import json
import math
from pathlib import Path
import re
import sys

PATH, CYCLE = "slot_word", "slot_cycle"
CHARGE = math.log(1080)


def require(flag, key):
    if not flag:
        raise ValueError("WORD_REPLAY_" + key)


def sha(s):
    return hashlib.sha256(s.encode("utf-8")).hexdigest()


def number(issue):
    date = dt.datetime.strptime(issue[:8], '%Y%m%d').date()
    part = int(issue[8:])
    require(len(issue) == 12 and 0 < part <= 1440, "ISSUE")
    return (date - dt.date(2020, 1, 1)).days * 1440 + part


def independent_rows(stream, *, with_continuity=False):
    issues, draws, opened, known, ordinal, segments, continuous = [], [], [], [], [], [], []
    for i in range(5000):
        token, instant, received, *row = next(stream).split()
        p = tuple(int(x) - 1 for x in row)
        require(sorted(p) == list(range(10)) and 0 < int(instant) <= int(received), "DRAW")
        issues.append(token)
        ordinal.append(number(token))
        draws.append(p)
        opened.append(int(instant))
        known.append(int(received))
        require(i == 0 or ordinal[i] > ordinal[i - 1], "ORDER")
        gap = i == 0 or ordinal[i] != ordinal[i - 1] + 1
        segments.append(0 if not i else segments[-1] + int(gap))
        continuous.append(0 if gap or known[i - 1] > opened[i] - 5000 else continuous[-1] + 1)

    body = 'R30_REPLAY_DATASET_V2|%s|%s|5000' % (issues[0], issues[-1])
    provenance = 'R31_REPLAY_KNOWLEDGE_1|SU1_2020_UTC_1440_1'
    for i, key in enumerate(issues):
        body += '|%s:%s:%s' % (key, ''.join(map(str, draws[i])), segments[i])
        provenance += '|%s:%d:%d:%d:R31_REPLAY_KNOWLEDGE_READER_1:DRAW_FIRST_SEEN:true' % (
            key, ordinal[i], opened[i], known[i])
    dataset = sha('R31_REPLAY_DATASET_V3|' + sha(body) + '|' + sha(provenance))
    end = ordinal[-1] // 720 * 720
    left = bisect.bisect_left(ordinal, end - 720)
    if bisect.bisect_left(ordinal, end) - left < 360:
        left = bisect.bisect_left(ordinal, end - 1440)
    train = math.floor(left * 60 / 85 + .5)
    rows = [i for i in range(train) if known[i] <= opened[train] - 5000 and continuous[i] >= 32][-384:]
    require(len(rows) >= 192, 'INSUFFICIENT')
    result = dataset, ordinal, draws, rows, train, left
    return (*result, continuous) if with_continuity else result


def frame(draws, t):
    links = {}
    for lag in (1, 2, 3):
        newer, older = draws[t - lag], draws[t - lag - 1]
        links[lag] = tuple(older.index(x) for x in newer)
        links[-lag] = tuple(newer.index(x) for x in older)
    return links


def encode(letters):
    return sum((2 * abs(v) - (v > 0)) * 8**k for k, v in enumerate(letters))


def accepted(op, seq):
    if op == PATH:
        return seq not in ((-2, -1), (-3, -2, -1))
    return encode(seq) < encode(tuple(-x for x in reversed(seq)))


def likelihood(summary, b):
    return b * summary[-1] - sum(m * math.log1p((math.exp(b)-1) * (i+1) / 10)
                                 for i, m in enumerate(summary[:10]) if m)


def fit(counts):
    b = 0.
    for _ in range(8):
        gradient, info, odds = counts[-1] - b, 1., math.exp(b)
        for k, n in enumerate(counts[:10], 1):
            if n:
                p = k * odds / (10 - k + k * odds)
                gradient -= n * p
                info += n * p * (1 - p)
        b = max(-4., min(4., b + gradient / info))
    return b, likelihood(counts, b) - b * b / 2


def singleton(n, hits):
    return [n] + [0] * 9 + [hits]


def measurement(inputs, op, anchor, word):
    summary = [0] * 11
    for actions, label in inputs:
        position = anchor
        cycle = 0
        while True:
            for symbol in word:
                position = actions[symbol][position]
            cycle |= 1 << position
            if op == PATH or position == anchor:
                break
        summary[cycle.bit_count() - 1] += 1
        summary[-1] += (cycle >> label) & 1
    return summary


def same(expected, actual, field):
    if isinstance(expected, float):
        require(type(actual) in (int, float) and math.isclose(expected, actual, abs_tol=1e-10), field)
    else:
        require(type(actual) is type(expected) and expected == actual, field)


def search(op, train, check, axis, base, base_hold, lane, omit):
    alphabet = (1, -1, 2, -2, 3, -3)
    previous = [(a,) for a in alphabet]
    count, path, best = 0, [], None
    for _ in range(2, 6):
        scores = []
        for seq in previous:
            if len(seq) == 1 and abs(seq[0]) == omit:
                continue
            for step in alphabet:
                if lane == 0 or (lane == 7 and len(seq) > 1):
                    candidate = seq + (step,)
                elif len(seq) == 1:
                    if abs(seq[0]) == abs(step):
                        continue
                    candidate = (seq[0], step, -seq[0]) + ((-step,) if lane == 7 else ())
                else:
                    if abs(seq[0]) == abs(step):
                        continue
                    candidate = (step, *seq, -step)
                if len(candidate) > 5 or any(x == -y for x, y in zip(candidate, candidate[1:])) or not accepted(op, candidate):
                    continue
                if len(seq) == 1 and op == CYCLE and abs(candidate[-1]) == omit:
                    continue
                stats = measurement(train, op, axis, candidate)
                tilt, evidence = fit(stats)
                scores.append((-evidence, encode(candidate), candidate, stats, tilt))
        if not scores:
            break
        count += len(scores)
        scores.sort()
        if best is None or scores[0] < best:
            best = scores[0]
        previous = [s[2] for s in scores[:4]]
        path.append([s[1] for s in scores[:4]])
    negative, code, winner, counts, tilt = best
    hold = measurement(check, op, axis, winner)
    a = -negative - base
    b = likelihood(hold, tilt) - max(0., base_hold)
    title = ('排列路径终点' if op == PATH else '排列循环分布') + '（第%d位' % (axis + 1)
    title += ''.join(' → 前%d%s' % (abs(x), '期回溯' if x > 0 else '期逆映射') for x in winner) + '）'
    return dict(frontiers=path, attempts=count, word=code, expression=title, growCounts=counts,
                checkCounts=hold, tilt=tilt, excessFitNats=a, excessCheckNats=b,
                acceptedInput=a > CHARGE and b > math.log(2))


def reference(draws, ordinal, inputs, frames, axis, lane, omit):
    total = len(inputs) * 2 // 3
    early = total * 2 // 3
    prefix = inputs[:total]
    simple = [sum(draws[t - lag][j] == draws[t][axis] for t in prefix[:early])
              for lag in (1, 2, 3) for j in range(10)]
    ranks = [fit(singleton(early, n)) for n in simple]
    winner = max(range(30), key=lambda i: ranks[i][1])
    hits = sum(draws[t - 1 - winner // 10][winner % 10] == draws[t][axis] for t in prefix[early:])
    tilt, score = ranks[winner]
    after = likelihood(singleton(total - early, hits), tilt)
    sample = [(frames[i], draws[t - 1].index(draws[t][axis])) for i, t in enumerate(prefix)]
    result = dict(version='R24_PERMUTATION_WORD_1', anchor=axis+1, target=axis+1, grow=early, check=total-early,
                  through=ordinal[prefix[-1]], growThrough=ordinal[prefix[early - 1]], checkFrom=ordinal[prefix[early]],
                  lagControls=simple, baseline=winner, baselineCheckHits=hits, chargeNats=CHARGE)
    result['grammar'] = {0: 'COMPOSITION', 3: 'CONJUGATION', 7: 'COMMUTATOR'}[lane]
    result['omittedRootLag'] = omit
    for name in (PATH, CYCLE):
        result[name] = search(name, sample[:early], sample[early:], axis, score, after, lane, omit)
    return result


def check_entry(row, expected):
    require(set(row) == set(expected), 'FIELDS')
    for field, value in expected.items():
        if field in (PATH, CYCLE):
            check_entry(row[field], value)
        else:
            same(value, row[field], field)


# This independent interpreter only accepts the descriptive sublanguage.
# Inputs, reset points, fitted scales and losses come from the pinned rows.
RELATION = re.compile(r'\((?:perm_route|renewal_odds|expert_share|route_mlp|slot_word|slot_cycle|'
                      r'regime_transport|slot_match|path_lift|trans1|trans2|crosscond|knn)(?= |\))')
GRID = (.25, .5, 1., 2., 4., 8., 16.)


def descriptor_tree(text):
    require(type(text) is str and 0 < len(text) <= 2048, 'DESC_LENGTH')
    tokens = iter(re.findall(r'\(|\)|[^()\s]+', text))
    arities = dict(c=1, cross=2, gap=1, lagdiff=1, zscore=1, neg=1, add=2, sub=2, mul=2,
                   min=2, max=2, **{'if': 4})

    def node(depth):
        require(depth < 32 and next(tokens, None) == '(', 'DESC_NESTING')
        kind = next(tokens, None)
        require(kind in arities, 'DESC_OPERATOR')
        if kind in ('c', 'cross', 'gap'):
            args = tuple(next(tokens, '') for _ in range(arities[kind]))
            if kind == 'c':
                require(math.isfinite(float(args[0])), 'DESC_CONSTANT')
            else:
                require(1 <= int(args[0]) <= 10 and (kind != 'cross' or 1 <= int(args[1]) <= 3), 'DESC_POSITION')
        else:
            args = tuple(node(depth+1) for _ in range(arities[kind]))
        require(next(tokens, None) == ')', 'DESC_END')
        return (kind, *args)

    tree = node(0)
    require(next(tokens, None) is None, 'DESC_TRAILING')
    return tree


def normalize(x):
    mean = sum(x)/10
    deviations = [v - mean for v in x]
    scale = math.sqrt(sum(v*v for v in deviations)/10)
    return [v/scale for v in deviations] if scale >= 1e-12 else [0.]*10


def probabilities(x, scale):
    logits = [a*scale for a in x]
    maximum = max(logits)
    weights = [math.exp(v-maximum) for v in logits]
    total = sum(weights)
    return [v/total for v in weights]


def loss(rows, labels, scale):
    return -sum(math.log(max(1e-12, probabilities(row, scale)[y])) for row, y in zip(rows, labels))


class ReferenceReplay:
    def __init__(self, draws, continuous, inputs):
        self.draws, self.continuous, self.inputs = draws, continuous, inputs
        self.fit = len(inputs)*2//3
        self.column, self.calibrated = {}, {}

    def one(self, tree, t):
        op, *args = tree
        if op == 'c':
            return [float(args[0])]*10
        if op == 'cross':
            value = self.draws[t-int(args[1])][int(args[0])-1]
            return [float(k == value) for k in range(10)]
        if op == 'gap':
            ages, pos = [1.]*10, int(args[0])-1
            for lag in range(min(99, self.continuous[t]), 0, -1):
                ages[self.draws[t-lag][pos]] = lag/100
            return ages
        row = self.one(args[0], t)
        if op == 'zscore':
            return normalize(row)
        if op == 'neg':
            return [-v for v in row]
        if op == 'lagdiff':
            require(args[0][0] in ('cross', 'gap'), 'DESC_DIFFERENCE')
            return [a-b for a, b in zip(row, self.one(args[0], t-1))]
        right = self.one(args[1], t)
        if op == 'if':
            return [a if x > cut else b for x, cut, a, b in zip(
                row, right, self.one(args[2], t), self.one(args[3], t))]
        fn = dict(add=float.__add__, sub=float.__sub__, mul=float.__mul__, min=min, max=max)[op]
        return [fn(a, b) for a, b in zip(row, right)]

    def score(self, tree, axis):
        key = (tree, axis)
        if key not in self.calibrated:
            # Never read the two held segments while choosing a control.
            times = self.inputs[:self.fit]
            if tree not in self.column:
                self.column[tree] = [normalize(self.one(tree, t)) for t in times]
            rows = self.column[tree]
            labels = [self.draws[t][axis] for t in times]
            self.calibrated[key] = min((loss(rows, labels, scale), scale) for scale in GRID)
        return self.calibrated[key]


    @staticmethod
    def close(x, y):
        return type(x) in (float, int) and math.isfinite(x) and abs(x-y) < 2e-8

    def check(self, phase, axis):
        r = phase['descriptorChallenge']
        pool, fit = r['compared'], self.fit
        require(r['fitRows'] == fit and phase['target'] == axis+1, 'DESC_FIT')
        tokens = ['descriptorChallenge', fit, pool, r['winner'], r['candidate']]
        require(sha(json.dumps(tokens, separators=(',', ':'), allow_nan=False)) == r['frozen'], 'DESC_FREEZE')
        require(RELATION.search(r['candidate']) and phase.get('expression', r['candidate']) == r['candidate'],
                'DESC_CANDIDATE')
        single = [descriptor_tree(atom) for atom in phase['atoms'] if not RELATION.search(atom)]
        expect = len(single)
        require(2 <= phase['maxInputs'] <= 4 and len(phase['search']) < phase['maxInputs'], 'DESC_LEVELS')
        for i, step in enumerate(phase['search'], 2):
            n, m = step['controlWidth'], step['relationWidth']
            require(step['inputs'] == i and type(n) is int and type(m) is int and
                    0 <= n <= 2 and 0 <= m <= 4 and n+m > 0, 'DESC_WIDTH')
            if m:
                require(RELATION.search(step['best']) and RELATION.search(step['chosen']), 'DESC_BEAM')
            expect += n
        expect += int(phase.get('conditional', {}).get('relation') is False)
        require(0 < expect == len(pool) <= 33, 'DESC_COUNT')
        losses, trees = [], []
        for i, (text, value, scale) in enumerate(pool):
            tree = descriptor_tree(text)
            if i < len(single):
                expect_one = ('zscore', single[i])
                require(tree in (expect_one, ('neg', expect_one)), 'DESC_ATOM')
            exact, calibrated = self.score(tree, axis)
            require(self.close(value, exact) and scale == calibrated, 'DESC_GRID')
            losses.append(value)
            trees.append(tree)
        winner = losses.index(min(losses))
        require(type(r['winner']) is int and winner == r['winner'], 'DESC_SELECTION')
        require(('arm' in r) == ('vetoGainNats' in phase), 'DESC_VETO')
        if 'arm' in r:
            self.held(r, phase, trees[winner], axis)
        else:
            require(len(r) == 5 and phase['result'] != 'SEND_TO_BIRTH_GATE', 'DESC_STOP')
        return len(pool)

    def held(self, r, phase, tree, axis):
        reference, _, scale = r['compared'][r['winner']]
        arm = r['arm']
        require(len(r) == 9 and arm['removed'] == 'DESCRIPTOR_REFERENCE' and
                arm['remaining'] == reference, 'DESC_REFERENCE')

        def margin(tau):
            gaps = []
            for row in self.column[tree]:
                p = sorted(probabilities(row, tau), reverse=True)
                gaps.append(sum(p[:3])-.3)
            cutoff = sorted(gaps)[self.fit-1-int(.30*self.fit)]
            return min(.70, max(.04, math.nextafter(cutoff, math.inf)))

        if margin(scale) > .5:
            lo, hi = .05, scale
            require(margin(lo) <= .5, 'DESC_FLOOR')
            for _ in range(18):
                mid = (lo+hi)/2
                if margin(mid) <= .5:
                    lo = mid
                else:
                    hi = mid
            scale = lo
        require(self.close(arm['fitTemperature'], scale) and self.close(arm['margin'], margin(scale)), 'DESC_CUT')
        tail = self.inputs[self.fit:]
        require(len(tail) == phase['vetoFullRows'] and len(r['controlLossNats']) == len(r['incrementNats']) ==
                len(phase['vetoGainNats']) == 2, 'DESC_HOLDOUT')
        gains = []
        for i, times in enumerate((tail[:len(tail)//2], tail[len(tail)//2:])):
            expected = loss([normalize(self.one(tree, t)) for t in times],
                            [self.draws[t][axis] for t in times], scale)
            gain = expected-(len(times)*math.log(10)-phase['vetoGainNats'][i])
            require(self.close(r['controlLossNats'][i], expected) and self.close(r['incrementNats'][i], gain),
                    'DESC_HELD_LOSS')
            gains.append(gain)
        require(r['bothImproved'] is (min(gains) > 0), 'DESC_BOTH')


def verify(stream, log):
    results = {}
    ledger = collections.Counter()
    for line in log.read_text().splitlines():
        code, text = line.split(' ', 1)
        require(re.fullmatch('[0-9a-f]{1,8}', code) and code == next(stream).strip() and code not in results, 'ORIGIN')
        record = json.loads(text)
        dataset, ordinal, draws, inputs, train, select, continuous = independent_rows(stream, with_continuity=True)
        replay = ReferenceReplay(draws, continuous, inputs)
        require(record['source'] == dataset and record['status'] == 'EXPOSED_TRAINING_DIAGNOSTICS_WITHOUT_POPULATION',
                'IDENTITY')
        require(record['split'].startswith(f'train=[0,{train}) select=[{train},{select}) '), 'SPLIT')
        guard = sha(json.dumps(inputs, separators=(',', ':')))
        frames = [frame(draws, t) for t in inputs]
        axes, events, previous, seen, summary = {}, set(), {}, set(), collections.Counter()
        omitted = {}
        for trial in record['experiments']:
            phase = trial['fit']
            axis, lane, generation = trial['position'] - 1, trial['offset'], trial['generation']
            key = (axis, lane)
            require(0 <= generation < 20 and lane in (0, 3, 7) and axis == (generation + lane) % 10
                    and (generation, lane) not in events, 'SCENARIO')
            require(trial['previous'] == previous.get(key) and trial['receipt'] not in seen, 'REPLAY')
            seen.add(trial['receipt'])
            previous[key] = trial['receipt']
            events.add((generation, lane))
            require(phase['scope'] == 'TRAIN_ONLY' and phase['formal'] is False and
                    phase['version'] == 'R24_SYMBOLIC_INDUCTION_' + ('10' if lane == 0 else '11'), 'STUDY')
            new_channel = '(regime_transport %s)' % phase['anchorSlot']
            if lane:
                require(phase['transportKernel'] == 'R24_SETTLED_SLOT_TRANSPORT_1', 'KERNEL')
                innovations = phase['fitInnovations']
                require(len(innovations) == 25 and len({row[0] for row in innovations}) == 25,
                        'INNOVATION_WIDTH')
                candidate, = (row for row in innovations if row[0] == new_channel)
                before, after = candidate[1:3]
                better = after is not None and after > max(0, before or 0) + math.log(2)
                require(candidate[3] == ('DIFFERENCE' if better else 'LEVEL'), 'REGIME_CHANNEL')
                atom = '(lagdiff '+new_channel+')' if better else new_channel
                require([item for item in phase['atoms'] if 'regime_transport' in item] ==
                        ([atom] if better or before is not None else []), 'REGIME_ATOM')
            else:
                require('transportKernel' not in phase and 'regime_transport' not in str(phase['atoms']),
                        'UNCHANGED_LEVELS')
            require(phase['rowsDigest'] == guard and phase['trainRows'] == len(inputs)
                    and phase['fitRows'] == len(inputs)*2//3 and phase['fitStart'] == ordinal[inputs[0]]
                    and phase['vetoStart'] == ordinal[inputs[len(inputs)*2//3]]
                    and phase['vetoEnd'] == ordinal[inputs[-1]], 'FIT')
            omit = omitted.get(key, 0)
            require(phase['excludedLag'] == omit and phase['primaryLag'] != omit, 'EXCLUSION')
            omitted[key] = phase['primaryLag']
            axes[axis] = True
            facts = reference(draws, ordinal, inputs, frames, axis, lane, omit)
            require(phase['fitEnd'] == facts['through'] < phase['vetoStart'], 'BOUNDARY')
            check_entry(phase['permutationGrammar'], facts)
            summary['descriptors'] += replay.check(phase, axis)
            summary['heldReferences'] += int('arm' in phase['descriptorChallenge'])
            summary['searches'] += 1
            summary[trial['result']] += 1
            for op in (PATH, CYCLE):
                part = facts[op]
                summary[op + '_comparisons'] += part['attempts']
                summary[op + '_accepted'] += int(part['acceptedInput'])
                nodes = [a for a in phase['atoms'] if op in a]
                require(not nodes or part['acceptedInput'] and
                        nodes == ['(%s %d %d)' % (op, axis + 1, part['word'])], 'UNAUTHORIZED_ATOM')
        require(len(events) == 60 and len(axes) == 10, 'COVERAGE')
        results[code] = dict(digest=dataset, positions=len(axes), totals=summary)
        ledger.update(summary)
    require(next(stream, None) is None and len(results) == 7, 'ARCHIVES')
    return dict(scope="EXPOSED_TRAIN_ONLY", sources=results, trials=ledger, separateFuture=None,
                paidActions=None, formalSettlements=None, logSha256=hashlib.sha256(log.read_bytes()).hexdigest())


if __name__ == '__main__':
    print(json.dumps(verify(iter(sys.stdin), Path(sys.argv[1])), sort_keys=True, separators=(',', ':')))
