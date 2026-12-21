"""Reconstruct development denominators, contrasts and ranking/timing changes.
No original digits or chosen sets leave the local Java reader. Input is the
same frozen event used by the production replay. A study-only arm cannot
be counted as a created or an executed formula.
"""
import hashlib
import json
import math
import sys
from collections import Counter
from pathlib import Path

MOTION = "IDENTITY OTHER NO_LEFT NO_RIGHT NO_WORD_A NO_WORD_B ONLY_ORIGIN FROZEN LIFETIME NO_BALANCE NO_DETAIL GLOBAL NO_PAIR NO_CAL_RANK NO_RANK NO_SHAPE NO_REVOKE NO_TARGET ONLY_TARGET STICKY NO_LONG NO_SHORT NO_COUPLING UNCENTERED ON_TIME".split()
FLOW = "SOURCE TRIAL_ORDER TRIAL_TIME NO_LEDGER FROZEN NO_SOURCE SOURCE_ONLY NO_DIRECTED NO_PATH NO_CONTEXT NO_PRODUCT LOCAL EXPANDING NO_TRUST NO_PROOF ORDER TIME NO_CONDITION".split()
REMAP = ('remap_outer', 'remap_inner')
RENEW = ('flow_partition', 'flow_projection')


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def unique(parts):
    d = dict(parts)
    require(len(parts) == len(d), 'DUPLICATE_KEY')
    return d


def reject(x):
    raise ValueError('NONFINITE')


def read(line):
    return json.loads(line, object_pairs_hook=unique, parse_constant=reject)


def lines(path):
    with path.open('rb') as f:
        yield from (read(line) for line in f)


def fraction(n, d):
    return n / d if d else None


def equal(value, expected, key):
    if type(expected) is float:
        require(type(value) in (float, int) and math.isfinite(value) and
                math.isclose(value, expected, rel_tol=1e-11, abs_tol=1e-13), key)
    else:
        require(type(value) is type(expected) and value == expected, key)


def fields(m, **values):
    for k, v in values.items():
        require(k in m, k)
        equal(m[k], v, k)


def run(t):
    return max(map(len, ''.join(c for c in t if c in '01').split('1')))


def verify_score(arm, raw, reset):
    n = len(reset)
    t = raw['tape']
    require(len(t) == len(raw['rank']) == n and set(t) <= set('AB10x'), 'MASK')
    require(n > 0 and set(reset) <= set('10') and set(raw['rank']) <= set('Ynx'), 'RANK')
    h = t.count('1')
    a = h + t.count('0')
    v = n - t.count('x')
    intervals = []
    for i in range(0, n-719, 720):
        w = t[i:i+720]
        if 'x' not in w and '1' not in reset[i+1:i+720] and ('1' in w or '0' in w):
            intervals.append(w.count('1') / (w.count('1')+w.count('0')))
    fields(arm, opportunities=n, unscored=n-v, valid=v, holds=v-a, hits=h, actions=a,
           coverage=a/n, rate=fraction(h, a), completeScoredBlocks720=len(intervals),
           minimumRate720=min(intervals, default=None), longestObservedActionLosses=run(t) if a else None,
           meanClassLogLoss=raw['log'], meanTop3Brier=raw['brier'])
    if v == 0:
        require(raw['log'] is raw['brier'] is None, 'MISSING_LOSS')
    else:
        require(math.isfinite(raw['log']) and raw['log'] >= 0 and 0 <= raw['brier'] <= 1, 'LOSS')
    return t


def counts(a, b, ranks=None):
    common = changed = won = lost = valid = 0
    for i, (x, y) in enumerate(zip(a, b, strict=True)):
        if 'x' in (x, y):
            continue
        valid += 1
        if x in '01' and y in '01':
            common += 1
            changed += ranks is not None and ranks[i] == 'Y'
            won += x > y
            lost += x < y
    ah, bh = a.count('1'), b.count('1')
    na, nb = ah+a.count('0'), bh+b.count('0')
    delta = 99*(ah-bh)-30*(na-nb)
    result = dict(actions=na, hits=ah, parentActions=nb, parentHits=bh, valid=valid, span=len(a),
                  joint=common, rescued=won, harmed=lost, longest=run(a), parentLongest=run(b),
                  netDeltaTenths=delta)
    if ranks is not None:
        result['changed'] = int(changed)
        result['pass'] = (valid >= 60 and common >= 6 and min(na, nb) >= 15 and changed > 0
                          and won >= lost and delta > 0 and ah*100 >= na*35
                          and ah*nb > bh*na and run(a) <= run(b))
    return result


def check_pair(arm, a, b, ranks, source):
    vals = counts(a, b, ranks)
    common = vals['joint']
    valid = vals['valid']
    retimed = 0
    difference = 0
    for x, y, r in zip(a, b, ranks, strict=True):
        require((r == 'x') == ('x' in (x, y)), 'COMMON_CALENDAR')
        if r == 'x':
            continue
        require(r == 'Y' or (x in 'B1') == (y in 'B1'), 'IDENTICAL_TOP3')
        retimed += (x in '01') != (y in '01')
        difference += {'0': -3, '1': 7}.get(x, 0)-{'0': -3, '1': 7}.get(y, 0)
    changed = retimed + vals['changed']
    fields(arm['pair'], commonActions=common, valid=valid, changed=changed,
           hitDifference=fraction(vals['rescued']-vals['harmed'], common),
           meanUtilityDifference=fraction(difference, 10*valid))
    if source is None:
        fields(arm, reorders=ranks.count('Y'), retimed=retimed)
        fields(arm['differences'], **vals)
        if arm['timeGain']:
            require(not arm['rankGain'] and not ranks.count('Y') and retimed > 0 and common >= 30
                    and valid >= 200 and valid == len(a)-a.count('x') == len(b)-b.count('x')
                    and vals['netDeltaTenths'] > 0 and difference > 0, 'TIMING')
    else:
        fields(arm['toParent'], **counts(b, source))
    return int(changed > 0)


CIRCUIT = ('graph_exchange', 'graph_rotation')
CUTS = ('BASE_ONLY NO_LEFT NO_RIGHT NO_MATRIX NO_NEURAL FROZEN NO_DETAIL NO_PATH NO_AGE '
        'NO_PROJECTION NO_ASSIGNMENT SWAP_LOSS ROTATION_LOSS ON_TIME IMMEDIATE LIFETIME '
        'AGGRESSIVE NO_TARGET NO_TRANSFER NO_EXCHANGE POOLED NO_SCALES UNGUARDED NO_OFFSET '
        'TANGENT INNOVATION NO_CALIBRATION RAW_INNOVATION ALWAYS_CALIBRATE NEVER_CALIBRATE '
        'NO_CONTEXT ADDITIVE').split()


def numbers(v, n):
    require(len(v) == n and all(type(x) is int and x >= 0 for x in v), 'NATURAL')
    return v


def circuit_process(process, op, length, valid):
    whole, missing, absent, held, issued, delay = numbers(process['calendar'], 6)
    part = numbers(process['selection'], 6)
    require(whole == missing+absent+held+issued and delay <= held+issued and
            part[0] == length == sum(part[1:5]) and part[5] <= part[3]+part[4]
            and part[4] >= valid and all(i <= j for i, j in zip(part, process['calendar'])), 'CALENDAR')
    closed, late, expired, lost, remain, moved = numbers(process['arrivals'], 6)
    require(closed+expired+lost+remain == held+issued and late <= closed and moved <= delay, 'MATURITY')
    use, cold, learned, stale, alt, steps, compared = numbers(process['training'], 7)
    require(use+cold+stale == closed and learned <= closed and alt <= closed and steps <= closed*3
            and compared == (use+cold)*(45 if op == CIRCUIT[0] else 240), 'COUPLED_LABEL')
    route = process['routing']
    require(len(route) == 8 and len(process['context']) == 2, 'ROUTE_LENGTH')
    seen, paid, won, failed = [numbers(z, 3) for z in route[:4]]
    require(sum(seen) == held+issued and won[0] == failed[0] == 0, 'ROUTE')
    for i in range(3):
        require(won[i]+failed[i] <= paid[i] <= min(seen[i], closed), 'ROUTE_PAID')
        if i == 0:
            continue
        a, b, c, d, e, _, f, w, l, s = numbers(process['context'][i-1], 10)
        require(b <= a <= held+issued and e <= d <= c <= a and
                f == w+l+s <= min(seen[i], b) and w <= won[i] and l <= failed[i], 'CONTEXT')
    t = numbers(process['timing'], 11)
    require(t[0] == issued and t[1] <= closed and max(t[2:6]) <= issued
            and t[6] == sum(t[7:]) <= min(t[3], t[4]), 'TIMING_ACCOUNT')
    trials = process['trials']
    require(len(trials) == 12 and all(math.isfinite(x) for x in trials), 'TRIAL_COUNT')
    a, b, p, r, n, w, l, _, _ = numbers(trials[:9], 9)
    require(b <= a and p+r <= a <= p+r+1 and w+l <= n <= alt, 'REPLACEMENT')


def circuit_design(step):
    p = step.get('exchangePlanR24')
    if p is None:
        require('exchangeReviewR24' not in step, 'NO_PROPOSAL')
        return {}
    op = CIRCUIT[step['generation'] % 2]
    fields(p, law=op, scope='TRAIN_INDUCTION', formal=False, independent=False,
           dataset=step['datasetHash'], generation=step['generation'], build=step['birthBuildR24'],
           version='R24_EXCHANGE_CIRCUIT_1')
    require(p['state'] in ('BUDGET_WAIT', 'NO_SUPPORTED_PRODUCT', 'CONTRACT', 'PROPOSED'), 'PLAN')
    require(p['cost'] == sum(p['operations']) and min(p['operations']) > 0, 'CHARGE')
    if p['state'] != 'PROPOSED':
        require('exchangeReviewR24' not in step, 'NONEXECUTABLE')
    if p['state'] == 'BUDGET_WAIT':
        return p
    a, select = p['bank'], p['selection']
    fields(select, role=op)
    require(0 <= a['first'] < a['middle'] < a['end'] and a['fit'] <= a['middle']-a['first']
            and a['transfer'] <= a['end']-a['middle'] and 0 <= a['identified'] <= a['tested']
            and a['phase'] == p['direction']['iteration'], 'BANK')
    n = a['end']-a['middle']
    best = None
    for row in select['proposals']:
        program, target, fit, slope, h, scale, support, gains, squares, low, value = row
        require(0 < program < (1 << 60) and 1 <= target <= 10 and 0 <= fit <= a['fit']
                and h >= 0 and len(gains) == len(squares) == 3, 'DIRECTION')
        equal(scale, max(-4., min(4., slope/(1+h))), 'SLOPE')
        spans = [((j+1)*n+2)//3 - (j*n+2)//3 for j in range(3)]
        require(sum(numbers(support, 3)) <= a['transfer'] and all(i <= j for i, j in zip(support, spans)),
                'ROWS')
        if min(support) == 0 or fit < 20 or h == 0 or not scale:
            require(low is value is None, 'UNSUPPORTED')
            continue
        equal(low, min((g-math.sqrt(s))/k for g, s, k in zip(gains, squares, spans)), 'WORST_FOLD')
        equal(value, sum(gains)/n, 'WHOLE')
        if best is None or (low, value) > best[:2]:
            best = low, value, target
    if best is None:
        fields(p, state='NO_SUPPORTED_PRODUCT')
    else:
        fields(select, floor=best[0], value=best[1], target=best[2])
        require(p['state'] in ('CONTRACT', 'PROPOSED'), 'RESOLVED')
    return p


def circuit_pair(arm, full, tape, mask, known):
    raw = counts(full, tape, mask)
    a, b, diff = [''.join(q if k == '1' else 'x' for q, k in zip(s, known, strict=True))
                  for s in (full, tape, mask)]
    paid = counts(a, b, diff)
    retimed = gaps = 0
    delta = 0
    for x, y, z in zip(full, tape, mask, strict=True):
        require((z == 'x') == ('x' in (x, y)), 'INTERSECTION')
        if 'x' not in (x, y):
            require(z == 'Y' or (x in '1B') == (y in '1B'), 'TOP3')
            retimed += (x in '01') != (y in '01')
            delta += {'0': -3, '1': 7}.get(x, 0)-{'0': -3, '1': 7}.get(y, 0)
    for x, y in zip(a, b):
        gaps += (x == 'x') != (y == 'x')
    clock = sum((x in '01') != (y in '01') for x, y in zip(a, b) if 'x' not in (x, y))
    ref = arm['paid']
    fields(ref, **paid, retimed=clock, known=known.count('1'), triples=diff.count('Y'), gaps=gaps)
    contributes = (paid['valid'] >= 60 and paid['joint'] >= 6 and paid['rescued'] > paid['harmed']
                   and paid['netDeltaTenths'] > 0 and paid['longest'] <= paid['parentLongest']
                   and ref['brierGain'] > 0 and ref['logGain'] > 0)
    fields(ref, contributes=contributes)
    changed = raw['changed']+retimed
    fields(arm['pair'], valid=raw['valid'], commonActions=raw['joint'], changed=changed,
           hitDifference=fraction(raw['rescued']-raw['harmed'], raw['joint']),
           meanUtilityDifference=fraction(delta, 10*raw['valid']))
    if arm['rankGain']:
        require(changed and not gaps and contributes and paid['pass'] and not arm['timeGain'], 'RANK_CLAIM')
    if arm['timeGain']:
        mid = len(full)//2
        require(not diff.count('Y') and clock > 0 and not gaps and paid['netDeltaTenths'] > 0
                and raw['valid'] >= 200 and raw['joint'] >= 30 and delta > 0
                and counts(a[:mid], b[:mid])['netDeltaTenths'] > 0
                and counts(a[mid:], b[mid:])['netDeltaTenths'] > 0, 'TIMING_CLAIM')
    return int(changed > 0)


def circuit_experiment(step, out, op, tally):
    p, review = step['exchangePlanR24'], step['exchangeReviewR24']
    trial = out['experiments'][op]
    active = review['admission'] == 'BORN'
    fields(p, child=trial['id'], law=op)
    fields(review, formal=False, independent=False, executed=active, dataset=step['datasetHash'],
           build=step['birthBuildR24'], generation=step['generation'], version=p['version'])
    require(active == (p['child'] in step['birthPolicyHashes']), 'CIRCUIT_BIRTH')
    require(p['tail']['from'] == p['bank']['end'] < p['tail']['to'], 'DISCLOSURE')
    tally['planned'] += 1
    tally['executed'] += int(active)
    if review['state'] == 'NOT_EXECUTED':
        require('masks' not in trial and not active and not review['passed'], 'NO_TRADES')
        return
    fields(review, state=('DEVELOPMENT_GAIN' if review['passed'] else 'NO_RELIABLE_GAIN')
           if active else 'STUDY_ONLY', scope='EXPOSED_SELECT')
    require(active or review['admission'] in ('NO_OP', 'DUPLICATE_BEHAVIOR') and not review['passed'],
            'CIRCUIT_STUDY')
    masks = trial['masks']
    controls = CUTS.copy()
    controls.remove('SWAP_LOSS' if op == CIRCUIT[0] else 'ROTATION_LOSS')
    if read(p['formula'])['selector']['rule'] == 'CONDITIONAL':
        controls.append('REFERENCE_CLOCK')
    prior = p['direction']['parent']
    if prior is not None:
        fields(review, previousPolicy=prior)
        controls.append('PARENT_AT_SAME_TARGET')
        verify_score(review['previousResult'], trial['previous'], out['reset'])
        tally['cold'] += 1
    else:
        require('previous' not in trial and 'previousPolicy' not in review, 'PREVIOUS')
    require(set(masks) == {'FULL', *controls}, 'CIRCUIT_COUNT')
    require([x['cut'] for x in review['controls']] == controls, 'CIRCUIT_ARM')
    tally['cold'] += len(masks)
    full = verify_score(review['result'], masks['FULL'], out['reset'])
    require(masks['FULL']['rank'] == ''.join('x' if z == 'x' else 'n' for z in full), 'REFERENCE')
    known = out['known']
    require(len(known) == len(full) and set(known) <= set('01'), 'KNOWN')
    process = review['process']
    circuit_process(process, op, len(full), review['result']['valid'])
    changed = improved = 0
    primary = {'BASE_ONLY', 'NO_LEFT', 'NO_RIGHT', 'NO_MATRIX', 'ROTATION_LOSS', 'SWAP_LOSS',
               'PARENT_AT_SAME_TARGET'}
    for arm in review['controls']:
        key = arm['cut']
        fields(arm, required=key in primary)
        cut = masks[key]
        tape = verify_score(arm['result'], cut, out['reset'])
        changed += circuit_pair(arm, full, tape, cut['rank'], known)
        improved += int(arm['rankGain'] or arm['timeGain'])
        if key == 'FROZEN':
            require(set(tape) == {'x'}, 'FROZEN')
        if review['passed'] and key in primary:
            require(arm['rankGain'], 'PRIMARY_GAIN')
        if review['passed'] and key == 'REFERENCE_CLOCK':
            require(arm['paid']['netDeltaTenths'] > 0 and arm['paid']['retimed'] > 0
                    and arm['paid']['triples'] == 0, 'NEW_CLOCK')
    fields(review, compared=changed, improved=improved)
    net = review['effects']
    fields(net, joint=review['controls'][0]['paid']['contributes'],
           left=net['leftOnly']['contributes'], right=net['rightOnly']['contributes'])
    require(not (net['left'] and net['right']), 'OPPOSITE')
    if review['passed']:
        acts = full.count('1')+full.count('0')
        require(active and acts*100 >= len(known)*15 and full.count('1')*100 >= 35*acts
                and run(full) <= 6 and changed == improved and p['tail']['passed'], 'CIRCUIT_PASS')


def experiment(step, out, op, tally):
    if op in CIRCUIT:
        return circuit_experiment(step, out, op, tally)
    remap = op in REMAP
    require(remap or op in RENEW, 'OPERATOR')
    plan = step['motionPlanR24' if remap else 'flowFitR24_'+op]
    review = step['motionReviewR24' if remap else 'flowReviewR24_'+op]
    payload = out['experiments'][op]
    fields(plan, law=op, formal=False, independent=False, state='PROPOSED',
           dataset=step['datasetHash'], generation=step['generation'], child=payload['id'])
    state = review['admission']
    active = state == 'BORN'
    fields(review, formal=False, independent=False, executed=active)
    require(active == (payload['id'] in step['birthPolicyHashes']), 'NOT_A_BIRTH')
    tally['planned'] += 1
    tally['executed'] += int(active)
    if review['state'] == 'NOT_EXECUTED':
        require('masks' not in payload and not active and not review['passed'], 'INELIGIBLE')
        return
    fields(review, state=('DEVELOPMENT_GAIN' if review['passed'] else 'NO_RELIABLE_GAIN')
           if active else 'STUDY_ONLY')
    require(active or state in ('NO_OP', 'DUPLICATE_BEHAVIOR') and not review['passed'], 'STUDY_ONLY')
    controls = MOTION if remap else FLOW
    masks = payload['masks']
    require(set(masks) == {'FULL', *controls}, 'ARM_COUNT')
    require([p['cut'] for p in review['controls']] == controls, 'CONTROL')
    tally['cold'] += len(masks)
    full = verify_score(review['result'], masks['FULL'], out['reset'])
    require(masks['FULL']['rank'] == ''.join('x' if z == 'x' else 'n' for z in full), 'REFERENCE')
    if remap:
        fields(review, generation=step['generation'], dataset=plan['dataset'], build=step['birthBuildR24'])
        require(0 <= plan['search']['from'] < plan['search']['mid'] < plan['search']['to']
                == plan['tail']['from'] < plan['tail']['to'], 'TRAIN_END')
        require(plan['law'] == REMAP[step['generation'] % 2], 'LAW')
        process = review['process']
        s = process['selection']
        require(len(s) == 7 and all(type(k) is int and k >= 0 for k in s)
                and s[0] == sum(s[1:]) == len(full) and s[6] >= len(full)-full.count('x'), 'COVERAGE')
        start, unavailable, ready, issued, flat, tie = process['calendar']
        settled, delayed, expired, dropped, outstanding, _ = process['payments']
        require(start == ready+unavailable and sum(process['unavailable']) == unavailable and
                ready == issued+flat+tie == settled+expired+dropped+outstanding and
                delayed <= settled, 'PAYMENT')
        source = None
    else:
        source = masks['SOURCE']['tape']
    changed = improved = 0
    for arm in review['controls']:
        mask = masks[arm['cut']]
        tape = verify_score(arm['result'], mask, out['reset'])
        changed += check_pair(arm, full, tape, mask['rank'], source)
        improved += int(arm['rankGain'] or arm['timeGain']) if remap else int(arm['improved'])
    fields(review, compared=changed)
    if remap:
        fields(review, improved=improved)
    if review['passed']:
        n = full.count('1')+full.count('0')
        require(active and n and full.count('1')*100 >= 35*n and run(full) <= 6
                and plan['tail']['passed'] and changed == improved, 'FALSE_POSITIVE')


def open_logs(directory):
    with (directory/'generation').open('rb') as f:
        raw = [(hashlib.sha256(s.strip()).hexdigest(), read(s))
               for s in f if b'"kind":"generation"' in s]
    return raw, list(lines(directory/'audit')), list(lines(directory/'log'))


def replay(raw, masks, panels):
    require(raw and len(raw) == len(masks), 'LENGTH')
    frames, last = {}, {}
    for (digest, step), out in zip(raw, masks, strict=True):
        frame = step['frame']
        tally = frames.setdefault(frame, Counter())
        gen = tally['generations']
        fields(step, generation=gen, holdoutAccesses=0, birthBuildR24='HOST_UNBOUND')
        fields(out, frame=frame, generation=gen, formal=False, independent=False, source=digest)
        require(len(out['reset']) == out['rows'] == step['birthOutcomesR24']['rows'], 'ROWS')
        prev = last.get(frame, {})
        require(step.get('motionOriginR24') == prev.get('motionNextR24')
                and step.get('exchangeOriginR24') == prev.get('exchangeNextR24')
                and step.get('rankPriorR24') == prev.get('rankQuestionR24'), 'ANCESTRY')
        if gen:
            require(out['origin'] == prev['_lineage'], 'LINEAGE')
            require(out['circuitSource'] == prev['_circuit'], 'CIRCUIT_LINEAGE')
        last[frame] = dict(step, _lineage=out['next'], _circuit=out['circuitNext'])
        plans = [step.get('motionPlanR24', {})] + [step.get('flowFitR24_'+k, {}) for k in RENEW]
        plans.append(circuit_design(step))
        expected = {x['law'] for x in plans if x.get('state') == 'PROPOSED'}
        require(set(out['experiments']) == expected and len(expected) == len(step['motionGateR24']), 'ORDERS')
        for op in sorted(expected):
            experiment(step, out, op, tally)
        tally['generations'] += 1
    require([x['frame'] for x in panels] == list(frames), 'FRAMES')
    for group in panels:
        counts = frames[group['frame']]
        fields(group, formal=False, independent=False, holdoutAccesses=0,
               **{k: counts[k] for k in ('generations', 'planned', 'executed', 'cold')})
    return dict(sum(frames.values(), Counter()), formal=False, independent=False, holdoutAccesses=0)


if __name__ == '__main__':
    print(json.dumps(replay(*open_logs(Path(sys.argv[1]))), sort_keys=True))
