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


def experiment(step, out, op, tally):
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
                and step.get('rankPriorR24') == prev.get('rankQuestionR24'), 'ANCESTRY')
        if gen:
            require(out['origin'] == prev['_lineage'], 'LINEAGE')
        last[frame] = dict(step, _lineage=out['next'])
        plans = [step.get('motionPlanR24', {})] + [step.get('flowFitR24_'+k, {}) for k in RENEW]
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
