"""Check the exposed design, its next use and signed memory.

Run from the same directory as log and events.jsonl, with a directory
containing the independent DesignReplayR24 pairs. No individual predictions
or bank information are exported. This fixture has 128 proposals per step.
"""
import hashlib
import json
import re
import sys
from collections import Counter
from pathlib import Path


ROLES = ('set_cover', 'set_exchange', 'set_innovation', 'set_partition')


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def digest(obj):
    return hashlib.sha256(json.dumps(obj, sort_keys=True, ensure_ascii=False,
                                    separators=(',', ':')).encode()).hexdigest()


def entries(f):
    with open(f, encoding='utf8') as stream:
        for line in stream:
            obj = json.loads(line)
            if Path(f).name == 'log' and obj['kind'] == 'birth':
                continue
            yield obj


def interval(q, limit, role):
    require(len(q) == 8 and all(type(n) is int and abs(n) <= 6 * limit for n in q), 'WIDTH')
    require(all(n >= 0 or i == 6 for i, n in enumerate(q)), 'SIGN')
    n = sum(q[:4])
    power = sum(2 * (3-i) * p for i, p in enumerate(q[:4]))
    require(24 <= n <= limit and 0 <= q[7] < n and
            all(p % 2 == 0 and p <= min(power, 6*q[7]) for p in q[4:6]), 'LIMIT')

    # Add all ten centred slots' covariance matrices directly for each k.
    a = [[0]*3 for _ in range(3)]
    for k, mass in enumerate(q[:4]):
        for x, y, count in ((1, 1, k), (1, 0, 3-k), (0, 1, 3-k), (0, 0, 4+k)):
            features = [10*x-3, 10*y-3, 10*x*y-k]
            for i in range(3):
                for j in range(3):
                    a[i][j] += mass * count * features[i] * features[j]
    determinant = sum(a[0][j]*(a[1][(j+1) % 3]*a[2][(j+2) % 3] -
                                a[1][(j+2) % 3]*a[2][(j+1) % 3]) for j in range(3))
    require(determinant % 1000 == 0, 'SCALE')
    joint, lag = determinant // 1000, q[4]*q[5] - q[6]**2
    require(joint >= 0 and lag >= 0 and (n-q[3], q[2], lag, joint)[ROLES.index(role)] > 0, 'RANK')
    return n, n-q[3], joint, lag


def geometry(choice, role, replayed, width):
    ids = [choice[side]['id'] for side in ('left', 'right')]
    require(ids[0] != ids[1] and all(re.fullmatch('[0-9a-f]{64}', h) for h in ids)
            and ids == [replayed['left'], replayed['right']] and digest(ids) == choice['programs'], 'BIND')
    info = choice['pairedDesignR24']
    require(info['abi'] == 'R24_TRIPLE_INFORMATION_1' and info['role'] == role, 'KIND')
    observed = changed = 0
    for part, limit in (('first', width//2), ('second', width - width//2)):
        require(info[part] == replayed[part], 'REPLAY')
        n, count, joint, lag = interval(info[part], limit, role)
        require(info[part+'Joint'] == joint and info[part+'Lag'] == lag, 'DETERMINANT')
        observed += n
        changed += count
    require(choice['overlap'] == observed and choice['disagreements'] == changed, 'SUPPORT')
    return tuple(sorted(ids))


def verify(folder):
    replay = {}
    for obs in entries(folder / 'pairs'):
        key = (obs['frame'], obs['generation'], obs['role'])
        require(obs['formal'] is False and obs['independent'] is False, 'SCOPE')
        require(key not in replay and key[2] in ROLES, 'DUPLICATE')
        replay[key] = obs

    steps, frames, previous, memories, next_gen = {}, {}, {}, {}, Counter()
    for row in entries('log'):
        require(row.get('holdoutAccesses') == 0, 'HOLDOUT')
        f = row['frame']
        if row['kind'] == 'frame':
            require(f not in frames, 'FRAME')
            frames[f] = row
        else:
            g = row['generation']
            require(row['kind'] == 'generation' and f in frames and g == next_gen[f], 'ORDER')
            steps[f, g] = row
            next_gen[f] += 1
    require(len(next_gen) == 3 and len(set(next_gen.values())) == 1 and min(next_gen.values()) > 1, 'PHASE')
    roles, different, counters, seen = Counter(), Counter(), Counter(), set()
    paid = used = confirmed = 0
    for (f, g), row in steps.items():
        frame = frames[f]
        require(row['births'] == row['submittedProposals'] == 128, 'QUOTA')
        for op in ('mutation', 'crossover', 'fusion', 'expert'):
            n = row[op+'Invocations']
            require(type(n) is int and 0 <= n <= 128, 'CALLS')
            counters[op] += n
        old = previous.get(f, {})
        memory = memories.setdefault(f, [])
        new_jobs = 0
        expected_roles = set(old)
        fits = {key[len('setFitR24_'):]: val for key, val in row.items() if key.startswith('setFitR24_')}
        require(set(fits) == expected_roles, 'TASK')
        for role in ROLES:
            if role not in old:
                continue
            x, job = old[role], fits[role]
            require(job['source'] == old[ROLES[0]]['seal'] and job['formal'] is False and
                    job['dataset'] == frame['identity'] and job['role'] == role and
                    job['generation'] == g and all(job['target'] == json.loads(x[side]['formula'])['selector']['position']
                                                   for side in ('left', 'right')) and
                    all(job[side] == x[side]['id'] for side in ('left', 'right')), 'BRIDGE')
            paid += 1
            new_jobs += role in ROLES[2:] and job['state'] == 'PROPOSED'
            if 'path' in job:
                passed = row.get('setResultR24_'+role, {}).get('passed') is True
                memory.append([x['family'], x['programs'], role, job['path'] if passed else -job['path']])
                confirmed += int(passed)
                del memory[:-32]
        if old:
            free, spent = row['actionSlotsR24']
            require(0 <= new_jobs == spent <= min(2, free) and free <= 128, 'SLOTS')
            used += spent
        else:
            require('actionSlotsR24' not in row, 'ORIGIN')

        note = row['setSearchR24']
        require(note['generation'] == g and note['dataset'] == frame['identity']
                and note['formal'] is False and note['pairs'] > 0, 'TICKET')
        require(note['recent'] == memory, 'FEEDBACK')
        choices = dict(note['roleDesignsR24'])
        require(set(choices).issubset(ROLES[1:]), 'UNKNOWN')
        choices[ROLES[0]] = note
        pairs = set()
        for role, choice in choices.items():
            entry = replay.pop((f, g, role), None)
            require(entry is not None, 'MISSING')
            pairs.add(geometry(choice, role, entry, frame['select']))
            roles[role] += 1
        require(note['seal'] == digest({k: v for k, v in note.items() if k != 'seal'}), 'SEAL')
        different[len(pairs)] += 1
        seen.update(pairs)
        previous[f] = choices
    require(not replay and set(roles) == set(ROLES) and min(counters.values()) > 0, 'COMPLETE')
    return {'scope': 'EXPOSED', 'formal': False, 'independent': False, 'generations': len(steps),
            'pairs': sum(roles.values()), 'unique': len(seen), 'byRole': roles,
            'perGeneration': different, 'compared': paid, 'spareProposals': used,
            'passed': confirmed, 'calls': counters}


if __name__ == '__main__':
    print(json.dumps(verify(Path(sys.argv[1])), sort_keys=True))
