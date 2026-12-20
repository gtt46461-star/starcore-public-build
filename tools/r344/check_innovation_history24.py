"""Read back an InnovationReplayR24 run from a JointLibraryR24 directory.
Run with the directory of panels and replayed as argument. Never exports
a raw draw or a credit. Totals count model-period pairs, not distinct periods.
"""
import json
import sys
from pathlib import Path


def require(cond, why):
    if not cond:
        raise ValueError(why)


def entries(file):
    with Path(file).open(encoding='utf-8') as data:
        for line in data:
            yield json.loads(line, parse_constant=lambda k: require(False, 'NONFINITE'))


def number(value):
    return type(value) is int and value >= 0


def plans():
    frames, fits, selected = {}, {}, set()
    end = None
    for r in entries('log'):
        if r['kind'] not in ('frame', 'generation'):
            continue
        f = r['frame']
        require(number(f) and r['holdoutAccesses'] == 0, 'HOLDOUT')
        if r['kind'] == 'frame':
            require(f not in frames and r['start'] <= r['end'], 'FRAME')
            if r['trainReady'] and r['selectReady'] and (end is None or r['start'] > end):
                frames[f] = r
                end = r['end']
            continue
        require(f in frames, 'EXPOSURE')
        selected.add(f)
        result = r.get('setResultR24_set_innovation')
        if not result or not result.get('executable'):
            continue
        a = r['setFitR24_set_innovation']
        key = f, a['child']
        require(a['formal'] is False and result['formal'] is False and
                a['dataset'] == frames[f]['identity'] and key not in fits and
                a['generation'] == r['generation'], 'FIT')
        fits[key] = a
    require(fits and selected == frames.keys(), 'EMPTY')
    return frames, fits


def event_key(q):
    return q['origin'], q['frame'], q['hash']


def originals(frames, fits):
    # Overlapping evaluation intervals never count as a later run.
    keys = {(g, f, h) for g, h in fits for f in frames
            if g == f or frames[g]['end'] < frames[f]['start']}
    out = {}
    for e in entries('events.jsonl'):
        g, f, h = key = event_key(e)
        if (g, h) not in fits:
            continue
        tape = e['tape']
        require(key in keys and key not in out and e['parent'] is None and
                e['part'] == ('DEVELOP' if f == g else 'LATER_EXPOSED') and
                e['arm'] == (fits[g, h]['generation'] if f == g else -1), 'SCOPE')
        require(len(tape) == frames[f]['select'] and set(tape) <= set('x-01') and
                tape.count('x') == e['unscored'] and tape.count('1') == e['hits'] and
                e['actions'] == tape.count('1') + tape.count('0'), 'TAPE')
        out[key] = e
    require(out.keys() == keys, 'INCOMPLETE')
    return out


COUNTERS = ('length', 'issued', 'breaks', 'settled', 'lagged', 'linked',
            'reversals', 'compared', 'changed', 'saved', 'lost')
AUDIT = ('emitted', 'unavailable', 'trained', 'late', 'resets', 'linked',
         'reversals', 'comparedLink', 'changedLink', 'savedLink', 'lostLink')


EDITS = ('treeOffers', 'treeRanked', 'treeAdded', 'treeDropped', 'treeReversed', 'treeAddsSettled', 'treeAddsHit', 'treeDropsSettled', 'treeDropsHit')
TREE = ('treeLearned', 'treeBulk', 'treeGrown', 'treePruned', 'treePredicted', 'treeCompared', 'treeChanged', 'treeSaved', 'treeLost')


def empty():
    return dict(cases=0, longest=0, maxDepth=0, tree=[0]*9, paired=[0]*13, edits=[0]*9, counts=[0]*8, ages=[0]*5,
                **dict.fromkeys(COUNTERS, 0))


def accumulate(item, row):
    item['cases'] += 1
    item['longest'] = max(item['longest'], row['longest'])
    for key in COUNTERS:
        item[key] += row[key]
    item['maxDepth'] = max(item['maxDepth'], row['maxDepth'])
    for key in ('ages', 'counts', 'tree', 'paired', 'edits'):
        if key not in row:
            continue
        item[key] = [a+b for a, b in zip(item[key], row[key])]


def panel(p, event, fit, frame):
    c, a = p['counts'], p['ages']
    require(len(c) == 8 and len(a) == 5 and all(number(v) for v in c+a) and
            all(number(p[k]) for k in COUNTERS+('longest',)) and
            p['formal'] is False and p['independent'] is False, 'FIELDS')
    require(sum(c) == p['length'] and sum(c[6:]) == p['issued'] and
            sum(c[5:]) == sum(a) and p['breaks'] <= p['length'] and
            p['lagged'] <= p['settled'] and p['linked'] <= sum(a) and
            p['saved'] + p['lost'] <= p['changed'] <= p['compared'] <= p['settled'], 'COUNTS')
    initial = p['origin'] == p['frame']
    tree, depth = p['tree'], p['maxDepth']
    require(len(tree) == 9 and all(number(v) for v in tree) and
            number(depth) and depth <= 12, 'TREE')
    learned, late, made, freed, predicted, compared, changed, saved, lost = tree
    require(late <= learned and freed <= made <= 10*learned and predicted <= sum(a)
            and saved+lost <= changed <= compared <= p['settled'], 'TREE')
    edits = p['edits']
    require(len(edits) == 9 and all(number(k) for k in edits), 'ROUTING')
    offers, accepted, add, drop, reversed_count, a_n, a_h, d_n, d_h = edits
    require(accepted <= offers <= predicted and add + drop <= predicted and
            a_h <= a_n and d_h <= d_n and a_n + d_n <= compared and
            reversed_count <= p['settled'] * 2, 'ROUTING')
    if p['part'] == 'TRAIN':
        if initial:
            require(edits == [fit['forward'][k] for k in EDITS], 'DECISIONS')
        require('paired' not in p, 'TREE_SCOPE')
        if initial:
            require([fit['forward'][k] for k in TREE] == tree and
                    fit['forward']['treeDepth'] == depth, 'TREE_LOG')
    else:
        z = p['paired']
        require(len(z) == 13 and all(number(v) for v in z), 'IMPACT')
        m, h, n, w, shared, x, y, identical, gained, dropped, both, u, v = z
        require(m == event['actions'] and h == event['hits'] and u == event['unscored']
                and x <= h <= x+m-shared and y <= w <= y+n-shared
                and max(x,y) <= shared <= min(m,n,both)
                and max(m,u) <= p['length'] and n+v <= p['length']
                and both+max(u,v) <= p['length'] <= both+u+v
                and x-y == gained-dropped and gained <= x and dropped <= y
                and identical + gained + dropped <= shared, 'IMPACT')
    if p['part'] == 'TRAIN':
        require(p['length'] == frame['train'] and p['settled'] <= sum(a), 'TRAIN')
        if initial:
            actual = [p['issued'], sum(c[:5]), p['settled'], p['lagged'], p['breaks'],
                      p['linked'], p['reversals'], p['compared'], p['changed'], p['saved'], p['lost']]
            require(all(fit['forward'][k] == v for k, v in zip(AUDIT, actual)), 'RECEIPTS')
            return 'TRAIN'
        return 'RETRAIN'
    require(p['part'] == 'SELECT' and p['length'] == frame['select'] and
            c[7] == len(event['tape']) - event['unscored'], 'SELECT')
    return event['part']

def verify(folder):
    frames, fits = plans()
    events = originals(frames, fits)
    unseen = set(events)
    for e in entries(folder / 'replayed'):
        key = event_key(e)
        require(key in unseen and events[key] == e, 'REPLAY')
        unseen.remove(key)
    require(not unseen, 'MISSING_REPLAY')
    pairs = {(k, side) for k in events for side in ('TRAIN', 'SELECT')}
    totals = {k: empty() for k in ('TRAIN', 'RETRAIN', 'DEVELOP', 'LATER_EXPOSED')}
    for p in entries(folder / 'panels'):
        g, f, h = key = event_key(p)
        require((key, p['part']) in pairs, 'REPEAT')
        pairs.remove((key, p['part']))
        label = panel(p, events[key], fits[g, h], frames[f])
        accumulate(totals[label], p)
    require(not pairs, 'MISSING_PANEL')
    for side in ('DEVELOP', 'LATER_EXPOSED'):
        selected = [e for e in events.values() if e['part'] == side]
        totals[side].update(actions=sum(e['actions'] for e in selected),
                            hits=sum(e['hits'] for e in selected))
    return dict(scope='EXPOSED_MODEL_PERIODS', formal=False, independent=False,
                programs=len(fits), traces=len(events), **totals)


if __name__ == '__main__':
    print(json.dumps(verify(Path(sys.argv[1])), sort_keys=True))
