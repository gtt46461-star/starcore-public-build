"""Tamper copies of real archived cohort receipts. Keep all originals intact."""
from copy import deepcopy
from pathlib import Path
import json
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import check_parent_history24 as audit


def exercise(path):
    use, reports, _ = audit.cohort(Path('.'))
    actual, rows = audit.read(path / 'parents.jsonl'), audit.read(path / 'pairs.jsonl')
    audit.bind(use, actual)
    pairs = audit.scalar(use, rows)
    for r in reports:
        audit.verify(r, use, pairs)
    rejected = []

    def block(code, run):
        try:
            run()
        except ValueError as error:
            audit.require(str(error) == code, 'WRONG_FAILURE_' + str(error))
            rejected.append(code)
            return
        raise AssertionError(code)

    changed = deepcopy(actual)
    changed[0]['temperature'] = '0x1.2p+0' if actual[0]['temperature'] != '0x1.2p+0' else '0x1.4p+0'
    block('INPUT', lambda: audit.bind(use, changed))
    for code, change in (
        ('TRACE', lambda p: p.update(independent=True)),
        ('PARTITION', None),
        ('PAIRS', lambda p: p['pairCounts'].pop()),
        ('PAIR_DUPLICATE', lambda p: p['pairCounts'].__setitem__(1, p['pairCounts'][0])),
        ('CLOCK', lambda p: p['pairCounts'][0][2].__setitem__(2, 999999)),
        ('TRIPLES', lambda p: p['pairCounts'][0][2].__setitem__(4, 999999))):
        arr = deepcopy(rows)
        if change is None:
            arr.pop()
        else:
            change(max(arr, key=lambda p: len(p['pairCounts'])))
        block(code, lambda: audit.scalar(use, arr))
    best = next(r for r in reports if r[audit.KEY].get('pairs', 0) and sum(r[audit.KEY]['picks'][1]))
    for code, edit in (
        ('SUPPORT', lambda m:m.update(supported=-1)),
        ('MASS', lambda m:m.update(mass=m['mass']+1.)),
        ('WEIGHTS', lambda m:m['weights'].__setitem__(0, 0.)),
        ('POSITIONS', lambda m:m['locations'].__setitem__(0, 11)),
        ('PEAK', lambda m:m['counts'].__setitem__(0, -1)),
        ('DRAWS', lambda m:m['picks'][0].pop()),
        ('VOLUME',lambda m:m.pop('conditionalSlots')),
        ('TICKET',lambda m:m['conditionalSlots'][1][0].pop()),
        ('DRAW',lambda m:m['conditionalSlots'][1][0].__setitem__(2,'not a word')),
        ('PARTNER',lambda m:m['conditionalSlots'][1][0].__setitem__(1,17)),
        ('LEVERAGE',lambda m:m['conditionalSlots'][1][0].__setitem__(6,1.25)),
        ('VOLUME_STATS',lambda m:m['conditionalSlots'][0].__setitem__(0,123456)),
        ('ALLOCATION',lambda m:m['conditionalSlots'][1].clear()),
        ('USES', lambda m:m['picks'][1].__setitem__(0, 99999)),
        ('SELF', lambda m:m['picks'].__setitem__(slice(1,3), [[sum(q)]+[0]*(len(q)-1) for q in m['picks'][1:]]))):
        r = deepcopy(best)
        edit(r[audit.KEY])
        block(code, lambda: audit.verify(r, use, pairs))
    audit.bind(use, actual)
    audit.require(audit.scalar(use, rows) == pairs, 'RESTORE')
    print(json.dumps(dict(rejected=rejected, restored=True, formal=False), sort_keys=True))


if __name__ == '__main__':
    exercise(Path(sys.argv[1]))
