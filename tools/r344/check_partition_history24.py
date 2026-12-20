"""Read back an PartitionReplayR24 run from a JointLibraryR24 directory.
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
        result = r.get('setResultR24_set_partition')
        if not result or not result.get('executable'):
            continue
        a = r['setFitR24_set_partition']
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


COUNTERS = ('unavailable', 'trained', 'late', 'partitionPaired', 'partitionTied',
            'partitionResolved', 'partitionGrowth', 'partitionPruned', 'partitionNested',
            'partitionJoint', 'partitionRestarts', 'partitionStale')
DIMS = {'counts': 12, 'groups': 4, 'overlap': 4, 'common': 4,
        'bins': 20, 'linear': 13, 'pair': 13}


def empty():
    return {'cases': 0, 'length': 0, **{k: [0]*n for k, n in DIMS.items()}}


def accumulate(item, row):
    item['cases'] += 1
    item['length'] += row['length']
    for k in DIMS:
        if k in row:
            item[k] = [a+b for a, b in zip(item[k], row[k])]


def panel(p, event, fit, frame):
    training = p['part'] == 'TRAIN'
    require(p['part'] in ('TRAIN', 'SELECT') and number(p['length'])
            and p['length'] == frame['train' if training else 'select']
            and p['formal'] is False and p['independent'] is False, 'FIELDS')
    for k, size in DIMS.items():
        if k in ('linear', 'pair') and training:
            require(k not in p, 'SCOPE')
        else:
            require(k in p and len(p[k]) == size and all(number(x) for x in p[k]), 'WIDTH')
    bins = p['bins']
    skipped, settled, late, both, tied, resolved, created, pruned, nested, joint, renew, stale = p['counts']
    require(sum(bins[0::4])+skipped == p['length'] and all(bins[i] >= bins[i+1] >= bins[i+2]
            >= bins[i+3] for i in range(0, 20, 4)), 'BINS')
    require(sum(p['groups']) == sum(p['overlap']) == both and p['common'][0] == 0
            and sum(p['common']) == p['groups'][3] and
            all(x <= y for x, y in zip(p['common'], p['overlap'])) and
            p['groups'][1]+p['groups'][2] <= both-p['overlap'][3], 'GROUPS')
    require(late <= settled == both+tied and resolved <= tied and renew+stale <= settled
            and joint+nested <= created <= 6*settled and -6 <= created-pruned <= 6, 'COUNTS')
    if training:
        require(settled <= p['length']-skipped and created >= pruned, 'TRAIN')
        if p['origin'] == p['frame']:
            target = fit['forward']
            require([target[k] for k in COUNTERS] == p['counts'] and
                    target['partitionGroups'] == p['groups'] and target['partitionOverlap'] == p['overlap']
                    and target['partitionCommonHits'] == p['common'], 'RECEIPTS')
            return 'TRAIN'
        return 'RETRAIN'
    require(sum(bins[1::4]) == p['length'] - event['unscored'] and
            sum(bins[2::4]) == event['actions'] and sum(bins[3::4]) == event['hits'], 'SELECT')
    for arm in ('linear','pair'):
        z = p[arm]
        m, h, n, w, shared, x, y, identical, gained, dropped, both, u, v = z
        require(m == event['actions'] and h == event['hits'] and u == event['unscored']
                and x <= h <= x+m-shared and y <= w <= y+n-shared
                and max(x,y) <= shared <= min(m,n,both)
                and m+u <= p['length'] and n+v <= p['length']
                and both+max(u,v) <= p['length'] <= both+u+v
                and x-y == gained-dropped and gained <= x and dropped <= y
                and identical + gained + dropped <= shared, 'IMPACT')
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
