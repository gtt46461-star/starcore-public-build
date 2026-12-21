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
MOMENTS = ('moment_square', 'moment_area')
ROLES = BASE + PROGRAMS + ALLOCATIONS + MOMENTS
ORIGIN.update({k:k for k in ALLOCATIONS + MOMENTS})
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


def moment_probe(role, design, ticket):
    m = design['transferMode']
    require(set(m) == {'oriented','schedule','evaluated','projection','energy','transfer'}
            and m['oriented'] is (role==MOMENTS[1]),'TRANSFER')
    n,best=0,0
    gain=energy=0.
    until=ticket['from']-1
    for at,width,key,start,last,held,x,q in m['schedule']:
        require(until<at<=start<=last<ticket['end'] and 70<=width<=at-ticket['from']
                and width%70==0 and (width//70).bit_count()==1 and re.fullmatch('[a-f0-9]{64}',key)
                and 0<held<=last-start+1 and 0<=q<=held and x*x<=100.*held*q, 'TRANSFER')
        n+=held
        best=max(best,held)
        gain+=x
        energy+=q
        until=last
    require(best>=70 and n==m['evaluated'] and gain==m['projection'] and energy==m['energy']>0
            and 2*gain-energy==m['transfer']>0, 'TRANSFER')


def ranges(audit,plan,n):
    a = audit['temporal']
    w, templates = a['windows'],a['templates']
    require(len(w)==19 and all(type(x)is int and 0<=x<=
            (16*n if i in (7,9,10) else n) for i,x in enumerate(w[:17])), 'BAND')
    require(w[1]<=w[0] and w[0]*70<=4*n and 0<=w[1]-w[2]<=16 and
            w[4]<=w[3]<=w[2]<=w[1] and (w[5]==0)==(w[1]==0)
            and (w[5]==0 or (w[5]%70==0 and (w[5]//70).bit_count()==1)), 'BAND_BIRTH')
    require(w[8]<=w[6]<=w[7]<=16*w[6] and w[7]>=w[9]+w[10]+w[3]
            and w[13]+w[14]<=w[12]<=w[11]<=w[8] and w[16]<=w[8]
            and (w[15]>0 or w[16]==0) and w[15]+len(templates)==w[1]
            and all(abs(x)<=100*w[8]+1.e-8 for x in w[-2:]), 'BAND_MATCH')
    previous=-1
    for at,num,key in templates:
        require(previous<=at<n and at>=num>=70 and num<=w[5] and num%70==0
                and (num//70).bit_count()==1 and re.fullmatch('[a-f0-9]{64}',key), 'TEMPLATE')
        previous=at
    m=plan['transferMode']
    schedule=m['schedule']
    cursor=0
    for stamp in templates:
        if cursor<len(schedule) and schedule[cursor][:3]==stamp:
            cursor+=1
    require(cursor and cursor==len(schedule),'TRAINED_DIRECTION')
    return min(w[17:])>0 and w[8]>0 and w[13]>w[14]


def verify_boundary(z, active, receipts, n):
    require(len(z)==14 and all(type(v) is int and 0<=v<=n*(
        32 if j==11 else 3 if j in (3,5) else 1) for j,v in enumerate(z[:12])), 'MARGIN')
    require(z[1]+z[2]<=z[0]<=active and z[2]<=z[3]<=3*z[2]
            and z[4]<=z[2] and z[4]<=z[5]<=min(3*z[4],z[3])
            and z[6]<=min(z[2], receipts) and z[7]<=z[6] and z[8]<=min(z[4],z[7])
            and z[9]+z[10]==z[8] and 32*(z[7]>0)<=z[11]<=32*z[7], 'MARGIN_MATCH')
    require(abs(z[12])<=100*z[7] and abs(z[13])<=100*z[8]
            and (z[9] or z[13]<=0) and (z[10] or z[13]>=0), 'MARGIN_GAIN')
    return z[9]>z[10] and min(z[12:])>0.


def moment_log(audit, n, plan):
    require(set(audit) == {'temporal'}, 'TEMPORAL')
    a = audit['temporal']
    require(set(a) == {'issued','settled','clock','training','hypotheses','terms','overlap',
                       'likelihood','structure','windows','templates','boundary','conditional','extension'}, 'TEMPORAL')
    for key, size in zip(('issued','settled','clock','training','hypotheses','terms','overlap'),(6,7,3,6,6,9,4)):
        require(len(a[key]) == size and all(type(x) is int and 0 <= x <= (max(16383,n*10) if key == 'clock' else n)
                                            for x in a[key]), 'TEMPORAL')
    i,s,c,d,h,t,o = (a[k] for k in ('issued','settled','clock','training','hypotheses','terms','overlap'))
    require(i[0]+i[1] == n and i[1] == i[2]+i[3] and i[5] <= i[4] <= i[3]
            and s[0]+sum(s[3:6]) == i[3] and s[1] <= min(s[0],i[4]) and s[2] <= s[0]
            and s[5] <= 128 and s[6] and c[0] == c[1] <= n*10 and c[0]%10 == 0 and c[2] < 16384
            and (not c[2] or (1 << (c[2].bit_length()-1)) < n), 'TEMPORAL_CLOCK')
    require(d[1]<=s[0] and h[0]*70<=d[0] and h[1]<=h[0]+t[3] and h[5]<=2
            and t[1]<=t[0]<=min(4,h[2]) and t[1]+t[2]==h[2] and t[3]==d[5]
            and t[4]<=min(t[3],h[2]) and t[7]<=t[6]<=min(t[4],h[0]) and t[8]<=d[0]
            and t[2]>=d[5]+t[5]+t[7] and t[4]+t[7]<=h[2], 'MOMENT_BIRTH')
    require(o[0]<=min(i[5],s[1]) and o[1]<=o[0] and o[2]+o[3]<=o[1], 'MOMENT_MATCH')
    ll = a['likelihood']
    require(len(ll)==5 and all(math.isfinite(v) for v in ll) and ll[0]<=s[1]*math.log(3628800)+1.e-7
            and ll[1]<=s[1]*math.log(10)+1.e-7 and 0<=ll[4]<=100*d[1]
            and (ll[4]>0) == (h[2]>0) and max(map(abs,ll[2:4]))<=100*i[5]+1.e-7, 'MOMENT_LIKELIHOOD')
    require(isinstance(a['structure'], list) and bool(a['structure'])==(i[5]>0)
            and len(a['structure'])<=t[0], 'MOMENT_STRUCTURE')
    last, when = 0, -1
    for level, item in enumerate(a['structure']):
        require(len(item)==11 and type(item[10]) is bool and item[10]==a['structure'][0][10]
                and last<item[0]<=h[1] and when<item[1]<n
                and type(item[2]) is type(item[3]) is bool and not all(item[2:4])
                and re.fullmatch('[0-9a-f]{64}', item[4]) and abs(item[5])<=1+1.e-8
                and abs(item[6]**2+item[7]**2-1)<1.e-8, 'MOMENT_STRUCTURE')
        for j,p,k,q in item[8:10]:
            require(0<=j<70+level and 0<=k<70+level and j!=k
                    and abs(q)<=abs(p)<=100+1.e-8 and p!=0, 'MOMENT_STRUCTURE')
        last,when = item[:2]
    inactive = set()
    if not s[2]+s[3]+c[0]+c[1]:
        inactive.add('ON_TIME')
    if not d[5]:
        inactive.add('NO_PRUNE')
    if not t[3]:
        inactive.add('NO_REUSE')
    if not t[4]:
        inactive.add('NO_REFIT')
    if t[0]<2:
        inactive.add('ONE_LEVEL')
    x=a['extension']
    require(isinstance(x,list) and len(x)==13 and all(type(v) is int and 0<=v<=10000 for v in x), 'EXTENSION')
    idle,park,send,read,paid,failed,outdated,cancel,plan_length,held,rev,early,local=x
    require(rev<=h[3] and max(early,local)<=idle and rev+early+t[4]<=t[3]
            and held<=1 and held<=h[5]<=held+1 and not(held and t[1])
            and park==paid+failed+outdated+cancel+held and idle<=h[1] and park<=h[0] and send<=i[3]
            and paid+failed+outdated<=read<=min(d[1],send) and 70*park+read<=d[1]
            and paid<=h[2] and failed<=h[3] and outdated<=idle and cancel<=h[4]
            and ((not park and not plan_length and not send) or (park and plan_length>=140 and n>=140))
            and (plan_length==10000 or plan_length%70==0 and (plan_length//70).bit_count()<=1), 'EXTENSION_JOIN')
    if not park:
        inactive.add('NO_EXTENSION')
    require(h[1]==sum(h[2:])+idle,'MOMENT_BIRTH')
    require(sum(d)==s[0]+read-paid,'MOMENT_BIRTH')
    v=a['conditional']
    require(len(v)==12 and all(type(x) is int and 0<=x<=n for x in v[:11]),'CONDITIONAL')
    require(v[0]<=h[3]+park+idle and v[2]<=v[1]<=i[3] and v[3]<=min(v[1],s[0])
            and v[4]<=h[1] and v[5]<=min(v[3],d[1]) and v[6]<=h[2] and v[7]<=h[3]
            and v[6]+v[7]+local<=min(v[5],v[4]) and v[9]+v[10]<=v[8]<=min(i[5],v[3])
            and abs(v[11])<=100*v[8] and (v[0] or not v[1]) and (v[6] or not v[8])
            and (v[4] or not v[5]), 'CONDITIONAL_JOIN')
    if not v[5]:
        inactive.update(('NO_CONDITIONAL','NO_SITE','NO_MINOR'))
    benefit=ranges(audit,plan,n) and (not v[8] or v[11]>0 and v[9]>v[10])
    z=a['boundary']
    boundary=verify_boundary(z,i[4],s[1],n)
    if z[7]<2:
        inactive.add('NO_CHANGE')
    if not z[7]:
        inactive.add('NO_SUBSET')
    w=a['windows']
    if w[3]:
        inactive.discard('NO_PRUNE')
    else:
        inactive.add('NO_RETRACT')
    if not w[15]:
        inactive.add('NO_RENEWAL')
    return boundary and benefit and i[5]>0 and min(ll[:4])>0 and o[2]>o[3], inactive


def receipt(plan, gen, role, ticket, gate, cohort):
    allocated = role in ALLOCATIONS
    design = ticket['momentDesigns' if role in MOMENTS else 'conditionalAssignments' if allocated else 'designs'][ORIGIN[role]]
    if role in MOMENTS:
        require(plan['transferMode'] == design['transferMode'] and
                plan['momentPilots'] == ticket['momentPilots'] and
                plan['assignmentPilots'] == ticket['assignmentPilots'], 'MOMENT_ORIGIN')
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
    if role in MOMENTS:
        u,b,price = plan['until'],bounds[4],402432+3072+3
        require(len(steps)==91 and steps[:10]==steps[10:20]==steps[50:60]
                and steps[20:50]==steps[60:90] and steps[0]==b*(229376+16384)
                and steps[2:10]==[b*price]*8 and steps[21:49]==[u*price]*28
                and steps[-1]==u*price and steps[49]==4096*u+9*(u-b)
                and steps[1]*u == (steps[20]+12288*u)*b, 'BUDGET')
        moment_log(plan['learning'],b,plan)
        expected = ['LINEAR','RAW_LINEAR','NO_RANGE','NO_BOUNDARY','NO_CONDITIONAL','NO_EXTENSION','OLD_SURFACE','OLD_FIELD'] + expected
    elif allocated:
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
    if role in MOMENTS:
        arms += ['FIRST_ORDER','LINEAR','RAW_LINEAR','NO_LINEAR','ONE_LEVEL',
                 'NO_ASSIGNMENT','OTHER','RECENT','NO_PRUNE','NO_REUSE',
                 'NO_REFIT','POOLED','NO_RANGE','NO_RENEWAL','NO_LONG','NO_RETRACT','NO_BOUNDARY','NO_SUBSET','NO_CHANGE',
                 'NO_CONDITIONAL','NO_SITE','NO_MINOR','NO_EXTENSION',
                 'ON_TIME','OLD_SURFACE','OLD_FIELD','FROZEN']
    elif role in ALLOCATIONS:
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
        choices = 8*plan['pilots'] + 2*tree['search'][0]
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
    elif role in MOMENTS:
        tree_ok, inactive = moment_log(audit,plan['until'],plan)
        a = audit['temporal']
        require(a == witness.get('temporal'), 'MOMENT_REPLAY')
        choices = 10*plan['pilots']+9*plan['assignmentPilots']
        w=a['windows']
        choices += (2*(plan['bounds'][1]//70)*plan['momentPilots']+a['hypotheses'][0]+w[0])*(74*75+10)
        z=a['boundary']
        v=a['conditional']
        x=a['extension']
        choices += x[1]+x[2]
        for key,k in [('unresolved',0),('extended',1),('tickets',2),('tested',3),('accepted',4),('failed',5),('expired',6),('void',7)]:
            counts['continuation_'+key]+=x[k]
        choices += w[7]+w[12]+z[3]+z[11]+32*z[7]+v[0]+2*v[1]
        for key,i in [('switched',0),('rankTwo',2),('contracts',4),('trials',5),('accepted',6),('applied',8)]:
            counts['conditional_'+key]+=v[i]
        for key,i in [('questions',2),('changedRanks',4),('learnedPairs',7),('corrected',9),('spoilt',10)]:
            counts[key]+=z[i]
        for key,i in [('spans',1),('resets',4),('influenced',8),('later',9),('outdated',10),('changes',12),
                      ('gains',13),('losses',14),('local',16)]:
            counts[key] += w[i]
        choices += 2*a['training'][1]+a['hypotheses'][1]+a['overlap'][1]
        for key,value in zip(('refits','proposals','accepted','rejected','abandoned','activeTrial'),a['hypotheses']):
            counts[key] += value
        for key,value in zip(('both','edits','helped','hurt'),a['overlap']):
            counts[key] += value
        counts['inversions'] += a['terms'][3]
        counts['recovered'] += a['terms'][4]
        counts['rebuilt'] += a['terms'][6]
        counts['emitted'] += a['issued'][4]
        counts['withLearnedTerms'] += a['issued'][5]
        counts['settled'] += a['settled'][0]
        counts['stale'] += a['training'][4]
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
            and longest(full) <= 6 and (role in ALLOCATIONS + MOMENTS or audit['inputs'][4] > 0 and pair[2] > pair[3]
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
        moment = ticket['momentDesigns']
        require(set(moment)<=set(MOMENTS) and 0<=ticket['momentPilots']<=ticket['pilots']
                and (not moment or ticket['momentPilots'])
                and ticket['momentWork']==ticket['momentPilots']*ticket['end']*229376,'MOMENT_WORK')
        proposed = ticket['conditionalAssignments']
        require(set(proposed) <= set(ALLOCATIONS) and 0 <= ticket['assignmentPilots'] <= ticket['pilots']
                and (not proposed or ticket['assignmentPilots'])
                and ticket['assignmentWork'] == ticket['assignmentPilots']*ticket['end']*81920
                and checked['nominated'] == len(ticket['designs']) + len(proposed) + len(moment), 'PILOT')
        for law, d in {**ticket['designs'],**proposed,**moment}.items():
            if law in MOMENTS:
                moment_probe(law,d,ticket)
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
            remaining, learned = step.get('momentSlotsR24', [places - allocations,0])
            require(offered == consumed + programs + allocations + learned and 0 <= consumed <= left <= step['births']
                    and 0 <= learned <= remaining == places-allocations
                    and learned == sum(x in MOMENTS for x in checked['profile'])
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
            if role in MOMENTS:
                old = step.get('surfaceFitR24_'+ALLOCATIONS[MOMENTS.index(role)],{})
                require(re.fullmatch('[a-f0-9]{64}',proof.get('oldField','')) and
                        (plan['key']!=old.get('key') or not old.get('child') or proof['oldField']==old['child']),
                        'PREDECESSOR')
            if role in ALLOCATIONS + MOMENTS:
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
