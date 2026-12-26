#!/usr/bin/env python3
"""Isolated fixed/adaptive replay. Diagnostic only. Never exports decisions."""
import argparse
from collections import Counter
import hashlib
from itertools import combinations
import json
import re
from pathlib import Path

TRIPLES = list(combinations(range(10), 3))
M = 1000000


class Invalid(ValueError):
    pass


def need(ok, reason):
    if not ok:
        raise Invalid(reason)


def obj(v, keys):
    need(type(v) is dict and set(v) == set(keys.split()), 'schema')


def arr(v, n=None):
    need(type(v) is list and (n is None or len(v) == n), 'length')
    return v


def num(v, high=2**63 - 1):
    need(type(v) is int and 0 <= v <= high, 'integer')
    return v


def sha(v):
    return hashlib.sha256(json.dumps(v, sort_keys=True, separators=(',', ':'),
                                     ensure_ascii=False).encode()).hexdigest()


def digest(v, n=64):
    need(type(v) is str and re.fullmatch('[0-9a-f]{%d}' % n, v), 'digest')
    return v


def rule(v, n, budget):
    # A deliberately restricted intervention: executable allocation by generator.
    need(sum(num(x, budget) for x in arr(v, n)) == budget, 'budget')
    return v


def pick(q, threshold):
    best = -1
    for i, row in enumerate(arr(q, 10)):
        need(sum(num(p, M) for p in arr(row, 10)) == M, 'probability')
        k = sorted(range(10), key=lambda j: (-row[j], j))[:3]
        mass = sum(row[j] for j in k)
        if mass > best:
            best = mass
            proposal = 1 + i * 120 + TRIPLES.index(tuple(sorted(k)))
    return proposal, proposal if best >= threshold else 0


def hit(a, y):
    if not a:
        return 0
    i, k = divmod(a - 1, 120)
    return int(y[i] in TRIPLES[k])


def arm(g, spec, read, fixed, n, slots, jobs, dev, all_scores):
    obj(g, 'plan data read write calls selected rows')
    digest(g['data'])
    need(g['plan'] == sha(spec), 'different_design')
    need(rule(g['read'], n, slots) == read, 'stale_read')
    update = rule(g['write'], n, slots)
    need(not fixed or update == read, 'control_changed')
    # Keep rejected attempts in the dispatch sequence. Source-local RNG keyed
    # by (registered seed, generator, occurrence) fixes shared work across arms.
    counts, scores = [0] * n, {}
    for call in arr(g['calls'], slots):
        source, graph, state, actions = arr(call, 4)
        num(source, n - 1)
        key = (source, counts[source])
        counts[source] += 1
        if graph is not None or state is not None:
            member = (digest(graph), digest(state))
            acts = arr(actions, len(dev))
            score = sum(10*hit(num(a, 1200), y)-3*int(bool(a)) for a, y in zip(acts, dev))
            need(all_scores.setdefault(member, acts) == acts, 'candidate_drift')
            scores[member] = score
        else:
            arr(actions, 0)
        need(jobs.setdefault(key, call) == call, 'unpaired_job')
    need(counts == read, 'dispatch')
    selected = tuple(arr(g['selected'], 2))
    need(selected in scores, 'unknown_model')
    need(selected == min(scores, key=lambda k: (-scores[k], k)), 'selection')
    arr(g['rows'], spec['last'] - spec['first'] + 1)
    return set(scores), selected, update


def observation(r, j, x, visible, cutoff, model, threshold):
    oid, inp, frozen, used, grid, proposal, final = arr(r, 7)
    need(num(oid) == j and inp == x, 'input')
    need(visible <= num(frozen) < cutoff, 'post_cutoff')
    need(used == sha(model), 'wrong_reader')
    p, a = pick(grid, threshold)
    need((num(proposal), num(final)) == (p, a), 'decision')
    return grid, p, a


def summary(c):
    out = dict(c)
    out['all_delta10'] = 10*(c['right_hit']-c['left_hit']) - 3*(c['right_act']-c['left_act'])
    out['path_net'] = c['path_gain']-c['path_loss']
    need(out['all_delta10'] == 10*(c['gain']-c['loss'])+c['right_only10']+c['left_only10'], 'accounting')
    if not c['final_changed']:
        status = 'UNCHANGED'
    elif not c['both_changed']:
        status = 'COVERAGE_ONLY'
    elif not c['path_changed']:
        status = 'NO_PATH'
    elif out['path_net'] <= 0 or out['all_delta10'] <= 0:
        status = 'NO_JOINT_GAIN'
    else:
        status = 'POSITIVE_DESCRIPTIVE_ONLY'
    out['status'] = status
    return out


def check(reg, left, right, calendar, commit):
    obj(reg, 'scope stage run commit registered sources init threshold rounds')
    need(reg['stage'] in ('REPLAY_FROZEN', 'FORWARD_SHADOW'), 'stage')
    need(reg['scope'] == 'CONTROLLED_PAIR_30' and reg['commit'] == digest(commit, 40), 'scope_commit')
    digest(reg['run'])
    clock = num(reg['registered'])
    n = len(arr(reg['sources']))
    need(n >= 2 and len(set(map(digest, reg['sources']))) == n, 'sources')
    slots = sum(num(x) for x in arr(reg['init'], n))
    need(slots > 0, 'empty')
    threshold = num(reg['threshold'], M)
    rounds = arr(reg['rounds'])
    need(len(rounds) >= 4, 'generations')
    for stream, role in [(left, 'fixed'), (right, 'adaptive'), (calendar, 'calendar')]:
        obj(stream, 'role registry rounds')
        need(stream['role'] == role and stream['registry'] == sha(reg), 'binding')
        arr(stream['rounds'], len(rounds))
    prev = -1
    next_rule = reg['init']
    total, details = Counter(), []
    for i, s in enumerate(rounds):
        obj(s, 'generation train_first train_last first last sealed seed')
        need(num(s['generation']) == i + 1, 'generation')
        digest(s['seed'])
        need(prev < num(s['train_first']) <= num(s['train_last']) < num(s['first']) - 1 <= num(s['last']), 'overlap')
        need(s['first'] <= s['last'], 'empty_review')
        need(clock < num(s['sealed']), 'seal')
        dev_clock, clock, prev = clock, s['sealed'], s['last']
        la, ra, cal = [v['rounds'][i] for v in (left, right, calendar)]
        obj(cal, 'dev rows')
        dev = []
        for k, label in enumerate(arr(cal['dev'], s['first'] - s['train_last'] - 1)):
            o, reveal, y = arr(label, 3)
            need(dev_clock < num(reveal) < s['sealed'], 'dev_time')
            dev_clock = reveal
            need(num(o) == s['train_last'] + k + 1, 'development_range')
            need(sorted(num(z, 9) for z in arr(y, 10)) == list(range(10)), 'dev_label')
            dev.append(y)
        jobs, all_scores = {}, {}
        lp, lm, _ = arm(la, s, reg['init'], True, n, slots, jobs, dev, all_scores)
        rp, rm, new = arm(ra, s, next_rule, False, n, slots, jobs, dev, all_scores)
        need(la['data'] == ra['data'], 'training_data')
        same = next_rule == reg['init']
        next_rule = new
        gl, gr = [{p[0] for p in pool} for pool in (lp, rp)]
        need(lp != rp or lm == rm, 'selection_confounded')
        need(not same or lp == rp, 'baseline')
        path = not same and gl != gr and lm != rm and (rm[0] not in gl or lm[0] not in gr)
        c = Counter(generations=1, rule_changed=int(not same), update_written=int(new != ra['read']),
                    update_consumed=int(i > 0 and ra['read'] != right['rounds'][i-1]['read']),
                    graph_added=len(gr-gl),
                    graph_removed=len(gl-gr), pool_changed=int(lp != rp), model_changed=int(lm != rm),
                    selected_graph_turnover=int(path))
        for offset, entry in enumerate(arr(cal['rows'], s['last'] - s['first'] + 1)):
            j, x, visible, cutoff, opened, y = arr(entry, 6)
            need(num(j) == s['first'] + offset, 'calendar')
            digest(x)
            need(clock < num(visible) < num(cutoff) < num(opened), 'chronology')
            clock = opened
            need(sorted(num(z, 9) for z in arr(y, 10)) == list(range(10)), 'label')
            q, p, a = observation(la['rows'][offset], j, x, visible, cutoff, lm, threshold)
            r, u, b = observation(ra['rows'][offset], j, x, visible, cutoff, rm, threshold)
            need(lm != rm or q == r, 'same_model_drift')
            h, k = hit(a, y), hit(b, y)
            both = bool(a and b)
            changed = both and a != b
            strict = path and changed
            c.update(targets=1, grid_changed=int(q != r), proposal_changed=int(p != u),
                     final_changed=int(a != b), both_changed=int(changed), both_act=int(both),
                     left_act=int(bool(a)), right_act=int(bool(b)), left_hit=h, right_hit=k,
                     gain=int(both and k > h), loss=int(both and k < h),
                     left_only=int(bool(a and not b)), right_only=int(bool(b and not a)),
                     left_only10=3 - 10*h if a and not b else 0,
                     right_only10=10*k - 3 if b and not a else 0,
                     path_changed=int(strict), path_gain=int(strict and k > h), path_loss=int(strict and k < h))
        total.update(c)
        details.append(dict(generation=i + 1, **summary(c)))
    return dict(scope=reg['scope'], stage=reg['stage'], registry=sha(reg), authorized=False, total=summary(total), rounds=details)


def fixture(mode):
    reg = dict(scope='CONTROLLED_PAIR_30', stage='REPLAY_FROZEN', run=sha('fixture'), commit='c'*40, registered=1,
               sources=list(map(sha, range(3))), init=[1, 1, 0], threshold=340000, rounds=[])
    left, right, cal = [dict(role=r, rounds=[]) for r in ('fixed', 'adaptive', 'calendar')]
    for i in range(4):
        t, j = 100*(i+1), 10*(i+1)
        s = dict(generation=i+1, train_first=j-3, train_last=j-2, first=j, last=j+1,
                 sealed=t, seed=sha(['seed', i]))
        reg['rounds'].append(s)
        labels = [3, 3] if mode == 'gain' else [0, 0] if mode == 'loss' else [0, 3]
        cal['rounds'].append(dict(dev=[[j-1, t-2, list(range(10))]], rows=[]))
        for z, value in enumerate(labels):
            y = list(range(10))
            y[0], y[value] = y[value], 0
            cal['rounds'][-1]['rows'].append([j+z, sha(j+z), t+10*z+1, t+10*z+4, t+10*z+5, y])
        for log in (left, right):
            adapt = log is right and mode != 'order'
            cur = adapt and i > 0
            old, new = reg['init'], [1, 0, 1]
            src = 2 if cur else 1
            calls = [[k, sha(['g', k]), sha(['w', k, i]), [1 if bool(k) == (mode != 'unused') else 120]] for k in (0, src)]
            selected = calls[int(mode != 'unused')][1:3]
            if log is right:
                calls.reverse()
            g = dict(plan=sha(s), data=sha(['dev', i]), read=new if cur else old, write=new if adapt else old,
                     calls=calls, selected=selected, rows=[])
            log['rounds'].append(g)
            for z in range(2):
                grid = [[100000]*10 for _ in range(10)]
                grid[0] = [200000, 200000, 180000] + [60000]*7
                if cur and mode in ('gain', 'loss', 'zero'):
                    grid[0] = grid[0][-3:] + grid[0][:-3]
                if cur and mode == 'gate':
                    grid[0] = [100000]*10
                p, a = pick(grid, reg['threshold'])
                g['rows'].append([j+z, sha(j+z), t+10*z+2, sha(selected), grid, p, a])
    for log in (left, right, cal):
        log['registry'] = sha(reg)
    return reg, left, right, cal, reg['commit']


def selftest():
    examples = {}
    for case, expected in [('order', (0, 0, 0, 0, 0, 0)), ('unused', (3, 0, 0, 0, 0, 0)),
                           ('gate', (3, 3, 0, 6, 0, -12)), ('zero', (3, 3, 6, 6, 0, 0)),
                           ('loss', (3, 3, 6, 6, -6, -60)), ('gain', (3, 3, 6, 6, 6, 60))]:
        actual = check(*fixture(case))['total']
        keys = 'pool_changed model_changed proposal_changed final_changed path_net all_delta10'.split()
        need(tuple(actual[k] for k in keys) == expected, 'selftest_' + case)
        examples[case] = {k: actual[k] for k in keys + 'rule_changed update_consumed path_changed path_gain path_loss status'.split()}
    rejected = []
    for case in ('scope_commit', 'binding', 'different_design', 'dispatch', 'stale_read', 'length',
                 'calendar', 'label', 'chronology', 'input', 'post_cutoff', 'wrong_reader',
                 'probability', 'decision', 'schema', 'unpaired_job', 'overlap', 'same_model_drift',
                 'selection', 'training_data', 'stage', 'dev_time', 'control_changed', 'empty_review'):
        fields = fixture('gain')
        reg, left, right, cal, commit = fields
        g, e = right['rounds'][1], cal['rounds'][1]['rows'][0]
        r = g['rows'][0]
        if case == 'dev_time': cal['rounds'][1]['dev'][0][1] = reg['rounds'][1]['sealed']
        if case == 'control_changed': left['rounds'][1]['write'] = [0, 0, 2]
        if case == 'selection': g['selected'] = g['calls'][1][1:3]
        if case == 'training_data': g['data'] = sha('other_dev')
        if case == 'stage': reg['stage'] = 'SIM'
        if case == 'scope_commit': reg['commit'] = 'b'*40
        if case == 'binding': reg['threshold'] += 1
        if case == 'different_design': g['plan'] = sha('other')
        if case == 'dispatch': g['calls'][1] = g['calls'][0]
        if case == 'stale_read': g['read'] = reg['init']
        if case == 'length': g['rows'].pop()
        if case == 'calendar': e[0] += 1
        if case == 'label': e[-1][0] = e[-1][1]
        if case == 'chronology': e[4] = e[3]
        if case == 'input': r[1] = sha('other')
        if case == 'post_cutoff': r[2] = e[3]
        if case == 'wrong_reader': r[3] = sha('other')
        if case == 'probability': r[4][0][0] += 1
        if case == 'decision': r[6] = 0
        if case == 'schema': g['hit'] = True
        if case == 'unpaired_job': g['calls'][1][2] = sha('other')
        if case == 'empty_review':
            reg['rounds'][1]['last'] = reg['rounds'][1]['first']-1
            for stream in (left, right, cal):
                stream['registry'] = sha(reg)
                stream['rounds'][1]['rows'] = []
            for stream in (left, right):
                stream['rounds'][1]['plan'] = sha(reg['rounds'][1])
        if case == 'overlap':
            reg['rounds'][1]['train_first'] = reg['rounds'][0]['last']
            for stream in (left, right, cal):
                stream['registry'] = sha(reg)
        if case == 'same_model_drift':
            q = right['rounds'][0]['rows'][0][4][1]
            q[0], q[1] = 99999, 100001
        try:
            check(*fields)
        except Invalid as err:
            need(str(err) == case, 'unexpected_rejection_' + case)
            rejected.append(case)
        else:
            raise Invalid('accepted_' + case)
    return dict(synthetic=True, authorized=False, generations=4, targets=8, examples=examples, rejected=rejected)


def unique(items):
    d = dict(items)
    need(len(d) == len(items), 'duplicate_key')
    return d


def load(path):
    return json.loads(Path(path).read_text(encoding='utf8'), object_pairs_hook=unique)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    mode = p.add_mutually_exclusive_group(required=True)
    mode.add_argument('--selftest', action='store_true')
    mode.add_argument('--check', metavar='REGISTRY')
    for arg in ('left', 'right', 'calendar', 'commit'):
        p.add_argument('--' + arg)
    a = p.parse_args()
    try:
        if a.selftest:
            need(not any((a.left, a.right, a.calendar, a.commit)), 'unexpected_arguments')
            result = selftest()
        else:
            need(all((a.left, a.right, a.calendar, a.commit)), 'missing_arguments')
            result = check(load(a.check), load(a.left), load(a.right), load(a.calendar), a.commit)
    except (OSError, ValueError, TypeError, LookupError, RecursionError) as e:
        print(json.dumps(dict(authorized=False, error=str(e) if isinstance(e, Invalid) else 'invalid_input')))
        return 1
    print(json.dumps(result, ensure_ascii=False, sort_keys=True, indent=2))
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
