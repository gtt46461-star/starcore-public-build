#!/usr/bin/env python3
"""Supplement diversity.py on one common controlled fixture. Never authorizes use."""
import argparse
import csv
import json
import random
import re
import sys
from collections import Counter
from itertools import combinations
import math
from pathlib import Path
from diversity import evaluate, fixture, must, check_hash, measure, sha

N = 500
TRIPLES = tuple(combinations(range(10), 3))
SCOPE = 'CONTROLLED_REPLAY_ONLY'
REV = re.compile('[a-f0-9]{40}')


def unique(pairs):
    d = dict(pairs)
    must(len(d) == len(pairs), 'duplicate field')
    return d


def read(path):
    def reject(_):
        raise ValueError('invalid number')
    return json.loads(path.read_bytes(), object_pairs_hook=unique, parse_constant=reject)


def vector(a, minimum=1):
    must(type(a) is list and len(a) == N and
         all(type(n) is int and minimum <= n <= 1200 for n in a), 'action encoding')
    return a


def bits(a):
    # Packing disjoint index ranges retains each probe, site and token axis.
    pos = val = pair = 0
    for t, action in enumerate(a):
        site, triple = divmod(action - 1, 120)
        p = t*10 + site
        pos |= 1 << p
        for k in TRIPLES[triple]:
            val |= 1 << (t*10 + k)
            pair |= 1 << (p*10 + k)
    return pos, val, pair


def inner(a, b):
    # 189 * sum of uniform-permutation standardized hit covariances.
    s, k, j = ((x & y).bit_count() for x, y in zip(a, b))
    return 9*N - 10*k + 100*j - 90*s


def dimension(bank):
    if not bank:
        return None
    z = len(bank) * (189*N)**2
    total = z + 2*sum(inner(x, y)**2 for x, y in combinations(bank, 2))
    return round(z * len(bank) / total, 6)


def match(a, b):
    return sum(i == j for i, j in zip(a, b))


def response(pair):
    # Four independent state-reset challenges. Compare changes, not initialization.
    must(type(pair) is list and len(pair) == 4, 'kernel challenges')
    diff = []
    for item in pair:
        must(type(item) is list and len(item) == 2, 'kernel transition')
        for v in item:
            must(type(v) is list and len(v) == 10 and
                 all(type(x) is int and x >= 0 for x in v) and sum(v) == 1000000,
                 'kernel simplex')
        diff.extend(y-x for x, y in zip(*item))
    # Normalize away positive global gain. This is a collision alarm, not a proof.
    g = math.gcd(*diff)
    return tuple(x//g for x in diff) if g else None


def verify(doc, replay, commit):
    must(type(commit) is str and REV.fullmatch(commit), 'app revision')
    must(doc['commit'] == replay['commit'] == commit, 'app revision')
    must(doc['run'] == replay['run'] and check_hash(doc['run']), 'run')
    must(replay['scope'] == 'INDEPENDENT_REPLAY_29' and doc['probe'] == replay['probe'], 'scope')
    must(all(check_hash(x) for x in (doc['writer'], replay['reader']))
         and doc['writer'] != replay['reader'], 'reader identity')
    must(type(doc['rounds']) is list and type(replay['rows']) is list, 'collections')
    must(check_hash(doc['challenge']) and doc['challenge'] == replay['challenge'], 'challenge')
    old = evaluate(doc)
    index = {x['trial']: x for x in replay['rows']}
    must(len(index) == len(replay['rows']), 'duplicate replay')
    ideas = {}
    for name in ('mechanisms.csv', 'blueprints.csv'):
        with Path(__file__).with_name(name).open(encoding='utf8') as f:
            ideas.update((x['机制'], x['思路']) for x in csv.DictReader(f))
    old_graphs, old_sets = set(), []
    accepted, proposals, all_bits = {}, [], []
    mechanisms, kernels, hypotheses, operations = Counter(), Counter(), Counter(), Counter()
    signatures = {k:response(v) for k,v in replay['kernels'].items()}
    must(all(check_hash(k) for k in signatures), 'kernel identity')
    matched = set()
    epochs = []
    failures = {'legacy_' + k for k in old['failures']}
    for epoch, group in enumerate(doc['rounds'], 1):
        must(type(group['generation']) is int and type(group['trials']) is list, 'round')
        seen, first, qualified, dropped = 0, None, {}, Counter()
        # trials is in dispatch order, not worker completion order.
        for row in group['trials']:
            kind = row['status']
            if kind in ('FITTED', 'TRAIN_REJECT') and first is None:
                first = row['execution']
            if kind != 'FITTED':
                continue
            # Reconstruct the original representatives exactly, including its order.
            graph = row['phenotype']
            if graph in old_graphs:
                continue
            old_graphs.add(graph)
            actions = vector(row['actions'], 0)
            mask = {(i, n) for i, n in enumerate(actions) if n}
            if not mask or any(39*len(mask & prev) >= 19*(len(mask)+len(prev))
                               for prev in old_sets):
                continue
            old_sets.append(mask)
            seen += 1
            trial = row['trial']
            must(trial in index, 'missing representative')
            w = index.pop(trial)
            matched.add(row['kernel'])
            must(w['execution'] == row['execution'] and w['phenotype'] == graph and
                 w['kernel'] == row['kernel'] and w['mechanism'] == row['mechanism'] and
                 w['op'] == row['op'], 'replay binding')
            must(vector(w['actions'], 0) == actions, 'reloaded selector changed')
            must(w['state'] == row['reload'] and w['state'] == row['step']
                 and check_hash(w['before']) and type(w['updates']) is int and
                 w['updates'] >= 0, 'state receipt')
            parents = row['parents']
            must(type(parents) is list and w['parents'] == parents and
                 type(w['drops']) is list and len(w['drops']) == len(parents), 'parent order')
            must(all(x['parent'] == p and check_hash(x['state'])
                     for x, p in zip(w['drops'], parents)), 'drop identity')
            if w['proposal'] is None:
                dropped['no_shadow_proposal'] += 1
                continue
            proposed = vector(w['proposal'])
            must(all(a == 0 or a == p for a, p in zip(actions, proposed)), 'masked action changed')
            all_bits.append(bits(proposed))
            if w['updates'] == 0 or w['before'] == w['state']:
                dropped['no_effective_step'] += 1
                continue
            changed = vector(w['untrained'])
            if match(changed, proposed) >= 475 or not any(
                    a and a != q for a,q in zip(actions, changed)):
                dropped['weak_training_action_change'] += 1
                continue
            if any(p not in accepted for p in parents):
                dropped['unverified_parent'] += 1
                continue
            must(all(x['state'] == accepted[p][1] for x, p in zip(w['drops'], parents)),
                 'stale parent')
            if any(match(vector(x['without']), proposed) >= 475 or
                   not any(a and a != q for a,q in zip(actions,x['without']))
                   for x in w['drops']):
                dropped['weak_parent_action_change'] += 1
                continue
            if any(match(v, proposed) >= 475 for v in proposals):
                dropped['same_unmasked_vote'] += 1
                continue
            proposals.append(proposed)
            depth = 1 + max((accepted[p][0] for p in parents), default=0)
            qualified[trial] = (depth, w['state'])
            mechanisms[row['mechanism']] += 1
            hypotheses[ideas[row['mechanism']]] += 1
            kernels[row['kernel']] += 1
            operations[row['op']] += 1
        must(group['first_use'] == first, 'first execution is not first')
        must(seen == old['stats'][epoch-1]['accepted'] == len(qualified)+sum(dropped.values()),
             'accounting')
        accepted.update(qualified)
        if len(qualified) < 10:
            failures.add('action_evidence')
        epochs.append(dict(legacy=seen, witnessed=len(qualified), excluded=dict(dropped)))
    must(not index, 'unbound replay rows')
    must(matched == set(signatures), 'kernel inventory')
    active = {signatures[k] for k in kernels} - {None}
    if len(active) < 4:
        failures.add('kernel_response')
    length = max((t[0] for t in accepted.values()), default=0)
    if length < 3 or not operations['FUSE'] or not operations['MUTATE']:
        failures.add('ancestry')
    if len(mechanisms) < 20 or len(hypotheses) < 6 or len(kernels) < 4:
        failures.add('registered_coverage')
    return dict(scope=SCOPE, kernel_response_count=len(active), epochs=epochs, legacy_failures=old['failures'],
                failures=sorted(failures), depth=length, witnessed=len(accepted),
                reported_kernel_keys=measure(kernels), mechanism_cards=measure(mechanisms),
                hypothesis_labels=measure(hypotheses), operations=dict(operations),
                proposals_measured=len(all_bits), reference_dimension=dimension(all_bits),
                statistical_gain='NOT_TESTED', implementation_identity='REVIEW_REQUIRED',
                authorized=False)


def mock(scenario='fixture'):
    # Test-only witnesses, unrelated to any production actor, model, asset or outcome.
    doc = fixture()
    doc.update(commit='a'*40, run=sha(17), writer=sha('writer'))
    out = dict(scope='INDEPENDENT_REPLAY_29', rows=[], reader=sha('reader'),
               run=doc['run'], commit=doc['commit'], probe=doc['probe'])
    doc['challenge'] = out['challenge'] = sha('fixture only')
    out['kernels'] = {}
    rng = random.Random(171)
    states = {}
    base = [rng.randint(1, 1200) for _ in range(N)]
    for e, group in enumerate(doc['rounds']):
        for j, row in enumerate(group['trials']):
            if scenario == 'fixture':
                if j >= 10:
                    ekey = row['execution']
                    row.clear()
                    row.update(trial=sha(['failed',ekey]), execution=ekey, status='TRAIN_REJECT')
                    continue
                if e:
                    row['parents'] = [sha([e,(j+i)%10]) for i in range(1+j%2)]
                idx = (e*10+j)%20
                row['mechanism'] = 'H%02d'%(idx+1 if idx < 18 else idx+3)
                vote = [i or 1 for i in row['actions']]
            elif scenario == 'tail13':
                vote = row['actions'] = base[:-13]+[1+100*e+j]*13
            elif scenario == 'gate_only':
                vote = base[:]
                hold = set(rng.sample(range(N), 25))
                row['actions'] = [v if t not in hold else 0 for t, v in enumerate(vote)]
            else:
                raise ValueError('scenario')
            w = {k:row[k] for k in ('trial','execution','phenotype','kernel','mechanism','op','parents')}
            states[row['trial']] = row['step']
            w.update(state=row['step'], before=sha(['before',row['trial']]), updates=1,
                     actions=row['actions'][:], proposal=vote,
                     untrained=[(a%1200)+1 for a in vote],
                     drops=[dict(parent=p, state=states[p], without=[(a+i+1)%1200+1 for a in vote])
                            for i,p in enumerate(row['parents'])])
            out['rows'].append(w)
            if w['kernel'] not in out['kernels']:
                i = len(out['kernels'])
                seq = []
                for test in range(4):
                    start = [100000]*10
                    end = start[:]
                    end[(i+test)%10] += 5000
                    end[-1] -= 5000
                    seq.append([start, end])
                out['kernels'][w['kernel']] = seq
    return doc, out


def selftest():
    for i,j in ((1,1),(1,2),(1,120),(1,121),(1,240)):
        k = len(set(TRIPLES[(i-1)%120]) & set(TRIPLES[(j-1)%120]))
        true = 90*k-81 if (i-1)//120 == (j-1)//120 else 9-10*k
        must(inner(bits([i]*N),bits([j]*N)) == N*true, 'Gram')
    controls = {}
    for name in ('tail13','gate_only'):
        d, w = mock(name)
        result = verify(d,w,d['commit'])
        must(not result['legacy_failures'] and result['witnessed'] == 1
             and result['failures'] and result['proposals_measured'] == 300, 'illusion')
        controls[name] = result
    d, w = mock()
    run = lambda:verify(d,w,d['commit'])
    good = run()
    must(not good['failures'] and good['witnessed'] == 30 and not good['authorized'], 'valid fixture')
    checks = []
    def bad(obj,key,value,why,hard=True):
        original = obj[key]
        obj[key] = value
        try:
            if hard:
                try:
                    run()
                except ValueError as exc:
                    must(str(exc) == why, 'unexpected refusal')
                else:
                    raise ValueError('unrejected '+why)
            else:
                result = run()
                must(result['failures'] and any(x['excluded'].get(why) for x in result['epochs']),
                     'unhandled '+why)
        finally:
            obj[key] = original
        checks.append(why)
    g = d['rounds'][0]
    b = w['rows'][11]
    bad(g,'first_use',g['trials'][4]['execution'],'first execution is not first')
    bad(w,'reader',d['writer'],'reader identity')
    bad(w,'probe',sha(2),'scope')
    bad(w,'rows',w['rows'][:-1],'missing representative')
    bad(w,'rows',w['rows']+[b],'duplicate replay')
    bad(b,'state',sha('wrong'),'state receipt')
    bad(b,'actions',[0]*N,'reloaded selector changed')
    bad(b['drops'][0],'state',sha('wrong'),'stale parent')
    bad(b,'updates',0,'no_effective_step',False)
    bad(b,'untrained',b['proposal'],'weak_training_action_change',False)
    bad(b['drops'][1],'without',b['proposal'],'weak_parent_action_change',False)
    same = next(iter(w['kernels'].values()))
    w['kernels'] = {k:same for k in w['kernels']}
    duplicate = run()
    must(duplicate['failures'] == ['kernel_response'] and duplicate['kernel_response_count'] == 1,
         'unrejected kernel aliases')
    checks.append('kernel aliases')
    return dict(scope='SYNTHETIC_COUNTEREXAMPLES_ONLY', controls=controls,
                positive_fixture=good, negative_checks=checks)


if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    group = p.add_mutually_exclusive_group(required=True)
    group.add_argument('--selftest', action='store_true')
    group.add_argument('--check', type=Path)
    p.add_argument('--replay', type=Path)
    p.add_argument('--commit')
    a = p.parse_args()
    try:
        if a.selftest:
            must(not a.replay and not a.commit, 'unexpected option')
            result = selftest()
        else:
            must(a.replay and a.commit and not a.replay.samefile(a.check), 'independent replay required')
            result = verify(read(a.check), read(a.replay), a.commit)
        print(json.dumps(result, sort_keys=True, indent=2, allow_nan=False))
        if result.get('failures'):
            sys.exit(2)
    except (ValueError, KeyError, TypeError, IndexError, OSError, AttributeError, OverflowError) as exc:
        sys.exit('INVALID_REPLAY '+str(exc))
