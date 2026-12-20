"""Rebuild historical parent cohorts from frozen programs. Use from a
JointLibraryR24 output directory after check_formula_history24.py. First
run 'prepare', then pipe the archive through DiversityReplayR24 with
the resulting parents.jsonl file, redirect its stdout to pairs.jsonl
and run 'verify'. No future evidence or gates are written."""
from pathlib import Path
import hashlib
import json
import math
import sys

KEY = 'proposalDiversityR24'


def require(value, code):
    if not value:
        raise ValueError(code)


def read(path):
    with path.open(encoding='utf-8') as f:
        return [json.loads(line) for line in f]


def same(a, b):
    return type(a) in (float, int) and math.isfinite(a) and math.isclose(
        a, b, rel_tol=2e-12, abs_tol=1e-13)


def cohort(root):
    events = {}
    for e in read(root / 'events.jsonl'):
        if e['part'] != 'DEVELOP':
            continue
        key = e['frame'], e['hash']
        require(e['origin'] == e['frame'] and key not in events, 'DUPLICATE')
        events[key] = e
    frozen, born, reports, use, previous = {}, {}, [], {}, {}
    populations = {}
    for row in read(root / 'log'):
        f = row['frame']
        if row['kind'] == 'frame':
            require(row['holdoutAccesses'] == 0, 'HOLDOUT')
            frozen[f] = row
        if row['kind'] == 'birth':
            born[f, row['hash']] = row
        if row['kind'] != 'generation':
            continue
        g = row['generation']
        require(g == previous.get(f, -1) + 1 and row['holdoutAccesses'] == 0, 'ORDER')
        previous[f] = g
        before = populations.get(f, 0)
        populations[f] = row['population']
        samples = row['mutationInvocations'] + 2 * row['crossoverInvocations']
        if g == 0 or samples == 0:
            require(KEY not in row, 'EMPTY')
            continue
        if KEY not in row:
            require(before < 2, 'MISSING')

            continue
        m = row[KEY]
        require(m['scope'] == 'EXPOSED_PARENT_SAMPLING' and m['formal'] is False
                and m['abi'] == 'R24_ASSIGNMENT_GEOMETRY_1', 'SCOPE')
        require(m['generation'] == g and m['dataset'] == frozen[f]['identity']
                and m['rows'] == frozen[f]['select'], 'WINDOW')
        n = m['size']
        length = m['rows']
        words = ((length + 1) // 2 + 63) // 64
        units = n * length * 24 + (2 * words * 11 * 9 + 192) * n * (n-1) // 2 + 64 * samples * n
        require(n == before and n >= 2 and units == m['units'], 'CHARGE')
        if m['state'] == 'BUDGET_WAIT':
            require('roster' not in m and 'weights' not in m and 'picks' not in m, 'WAIT')
            reports.append(row)
            continue
        ids = m['roster']
        require(m['state'] == 'MEASURED' and len(set(ids)) == len(ids) == n, 'ROSTER')
        for h in ids:
            key = f, h
            require(key in born and key in events and born[key]['generation'] < g, 'FUTURE')
            if key in use:
                continue
            e = events[key]
            require(len(e['tape']) == length and hashlib.sha256(e['formula'].encode()).hexdigest() == h
                    and e['position'] == json.loads(e['formula'])['selector']['position'], 'IDENTITY')
            require(e['actions'] == born[key]['actions'] and e['hits'] == born[key]['hits']
                    and math.isfinite(float.fromhex(e['temperature'])) and float.fromhex(e['temperature']) > 0, 'PROGRAM')
            use[key] = e
        reports.append(row)

    require(len(previous) == 3 and len(set(previous.values())) == 1 and use, 'FRAMES')
    return use, reports, previous


def bind(use, actual):
    require(list(use.values()) == actual, 'INPUT')


def scalar(use, pairs):
    out = {}
    require(len(pairs) == len(set(f for f, _ in use)), 'PARTITION')
    for p in pairs:
        f = p['frame']
        ids = [h for k, h in use if k == f]
        require(p['interval'] == len(use[f, ids[0]]['tape']) and f == p['origin']
                and p['formal'] is False and p['independent'] is False
                and p['ids'] == ids, 'TRACE')
        n = len(ids)
        require(len(p['pairCounts']) == n * (n-1) // 2, 'PAIRS')
        masks = {}
        for h in ids:
            t = use[f, h]['tape']
            u = len(t)//2
            masks[h] = tuple(int('1'+''.join('1' if b in '01' else '0' for b in a), 2)
                             ^ (1 << len(a)) for a in (t[:u], t[u:]))
        for i, j, counts in p['pairCounts']:
            require(0 <= j < i < n and len(counts) == 10 and all(type(x) is int and x >= 0 for x in counts), 'COUNT')
            a, b = ids[i], ids[j]
            require((f, a, b) not in out, 'PAIR_DUPLICATE')
            cor = []
            for side in (0, 1):
                x, y = masks[a][side], masks[b][side]
                na, nb, joint, total, equal = counts[5*side:5*side+5]
                require((na, nb, joint) == (x.bit_count(), y.bit_count(), (x & y).bit_count()), 'CLOCK')
                require(0 <= equal <= joint and 3*equal <= total <= 2*joint+equal, 'TRIPLES')
                # P(both hits) summed over co-issued rows for ordered
                # assignments of distinct digits to distinct positions.
                same_pos = use[f, a]['position'] == use[f, b]['position']
                both = total / 10 if same_pos else (9*joint-total) / 90
                cov = (both - .09 * joint) / (.21 * math.sqrt(na * nb)) if joint and 10*total != 9*joint else 0.
                cor.append(max(0., cov))
            r = cor[0]*cor[1]
            out[f, a, b] = r, counts
            out[f, b, a] = r, [counts[i] for i in (1,0,2,3,4,6,5,7,8,9)]
    return out

def verify(row, use, pairs):
    f = row['frame']
    m = row[KEY]
    if m['state'] == 'BUDGET_WAIT':
        return None
    ids = m['roster']
    n = len(ids)
    def active(h):
        tape = use[f, h]['tape']
        end = len(tape)//2
        return all('1' in a or '0' in a for a in (tape[:end], tape[end:]))
    eligible = {a for a in ids if active(a)}
    u = len(eligible)
    require(m['supported'] == u, 'SUPPORT')
    weights, total, peak, count = [], 0., 0., 0
    for i, a in enumerate(ids):
        if a not in eligible:
            weights.append(None)
            continue
        correlations = []
        for j, b in enumerate(ids):
            if i == j or b not in eligible:
                continue
            r, _ = pairs[f, a, b]
            correlations.append(r)
            if i < j and r > 0:
                count += 1
                peak = max(peak, r)
        w = 1. / (1. + math.fsum(correlations))
        weights.append(w)
        total += w
    require(same(m['mass'], total) and count == m['pairs'], 'MASS')
    neutral = total/u if u else 1.
    require(len(m['weights']) == n and all(same(v, w or neutral) for v, w in zip(m['weights'], weights)), 'WEIGHTS')
    if count:
        i, j = m['indices']
        require(0 <= i < j < n and m['locations'] == [use[f, ids[k]]['position'] for k in (i,j)], 'POSITIONS')
        strongest, decoded = pairs[f, ids[i], ids[j]]
        require(m['counts'] == decoded and same(m['maximum'], peak) and same(strongest, peak), 'PEAK')
    else:
        require(all(k not in m for k in ('maximum', 'indices', 'locations', 'counts')), 'EXCESS')
    require(len(m['picks']) == 3 and all(len(q) == n and all(type(t) is int and t >= 0 for t in q)
                                            for q in m['picks']), 'DRAWS')
    mu, first, second = [sum(t) for t in m['picks']]
    cx = row['crossoverInvocations']
    require(mu == row['mutationInvocations'] and first == second and max(0,cx-1) <= first <= cx, 'USES')
    require(all(x+y <= first for x, y in zip(m['picks'][1], m['picks'][2])), 'SELF')
    return dict(frame=f, generation=row['generation'], size=n, supported=u, mass=total,
                positive=count, maximum=peak, mutations=mu, crosses=first)


def main(mode, dst):
    parents = dst / 'parents.jsonl'
    use, reports, previous = cohort(Path('.'))
    if mode == 'prepare':
        with parents.open('x', encoding='utf-8') as f:
            for e in use.values():
                print(json.dumps(e, ensure_ascii=False, separators=(',', ':')), file=f)
        return
    require(mode == 'verify', 'MODE')
    bind(use, read(parents))
    pairs = scalar(use, read(dst / 'pairs.jsonl'))
    results = [verify(r, use, pairs) for r in reports]
    completed = [r for r in results if r]
    require(completed, 'UNMEASURED')
    counts = {k:sum(r[k] for r in completed) for k in ('size','supported','mass','positive','mutations','crosses')}
    counts.update(generations=sum(g+1 for g in previous.values()), programs=len(use), replayedPairs=len(pairs)//2,
                  formal=False, independent=False, exposed=True, measured=len(completed), deferred=results.count(None),
                  holdoutAccesses=0)
    with (dst / 'diversity.json').open('x') as f:
        print(json.dumps(dict(totals=counts, measured=completed), sort_keys=True), file=f)
    print(json.dumps(counts, sort_keys=True))


if __name__ == '__main__':
    main(sys.argv[1], Path(sys.argv[2]))
