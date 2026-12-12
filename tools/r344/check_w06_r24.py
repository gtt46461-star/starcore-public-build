"""Independent engineering readback of W06 Android, JVM and historical controls.
This never writes an R19 release observation, approval or formal result.
"""
import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path
import re


def check(condition, label):
    if not condition:
        raise ValueError(label)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def read(path):
    return json.loads(path.read_bytes())


def require_digest(value):
    check(isinstance(value, str) and re.fullmatch('[0-9a-f]{64}', value), 'digest')
    return value


def transaction(work, observed):
    expected = work['revision23']['A17']
    cases = {}
    for line in observed.read_text().splitlines():
        declaration, result, business, resolution, steps, status = line.split('|')
        key = '|'.join([declaration, result, business])
        check(key not in cases and key in expected['ids'], 'duplicate or unregistered transaction')
        check(resolution == expected['pinned'][key], 'declaration or external receipt')
        resume = resolution == 'RESUME_PINNED_ONCE'
        check(steps == ('steps=1' if resume else 'steps=0'), 'duplicate numerical step')
        if resume:
            check(result == 'ROLLED_BACK' and business == 'MISSING', 'wrong resume owner')
        state = 'YIELDED' if resume or resolution == 'ACK_ONLY' else 'WAIT_INPUT'
        check(status == 'task='+state, 'task readback')
        cases[key] = dict(resolution=resolution, newSteps=int(steps[-1]), task=state)
    check(len(cases) == 45 and sorted(cases) == sorted(expected['ids']), 'incomplete transaction matrix')
    return dict(counts=dict(Counter(x['resolution'] for x in cases.values())), scenarios=cases,
                readbackSHA=sha(observed.read_bytes()))


def cursors(work, output):
    cases = {}
    text = output.read_text()
    check(re.search(r'^OK \(\d+ tests\)$', text, re.M) and 'FAILURES!!!' not in text, 'JUnit failed')
    for key, state, weights in re.findall(r'R24_REVIEW (\w+) (\w+) (\w+)', text):
        check(key not in cases, 'duplicate cursor case')
        cases[key] = dict(checkpointDigest=require_digest(state), model=require_digest(weights))
    check(sorted(cases) == sorted(work['revision23']['A18']['ids']) and len(cases) == 6, 'cursor case ids')
    check(cases['continuous'] == cases['resumed'], 'restart drift')
    for key in ['changedInput', 'reordered', 'repeatedPosition']:
        check(cases[key] == cases['rewind'] != cases['resumed'], 'invalid cursor moved')
    return dict(scope='SYNTHETIC_CONTROL', scenarios=cases, junitSHA=sha(output.read_bytes()))


def archived(path):
    out = {}
    for s in path.read_text().splitlines():
        key, obj = s.split(' ', 1)
        check(key not in out, 'duplicate archive')
        out[key] = json.loads(obj)
    return out


def paired(work, current, prior, reconstructed):
    names = dict(frequency='frequency', frozen='frozen', noFeedback='replayOnlyNoNewLabels', updated='onlineDual')
    check(sorted(names) == sorted(work['revision23']['A19']['ids']), 'paired labels')
    new, previous, inputs = map(archived, (current, prior, reconstructed))
    check(len(new) == 7 and new.keys() == previous.keys() == inputs.keys(), 'archive keys')
    results = {}
    for k, row in new.items():
        check(row['future'] is False and row['plan'] == inputs[k]['plan'], 'source or timing mismatch')
        check(row['calendar'] == previous[k]['calendar'], 'calendar moved')
        periods = row['calibration']+row['scored']
        check(periods == row['calibration']+previous[k]['scored'] and periods > 0, 'empty period')
        arms = {}
        for case, name in list(names.items()) + [('binaryControl', 'binaryOnly')]:
            a = row[name]
            check(a['postUpdates'] == (0 if case in ('frequency', 'frozen') else periods*10), 'step count')
            check(a['withNewLabels'] == (periods*10 if case in ('updated', 'binaryControl') else 0), 'feedback leak')
            check(a['failures'] == 0 and a['positions'] == 10, 'missing arm')
            if case != 'frequency':
                first, last = require_digest(a['firstConsumed']), require_digest(a['lastConsumed'])
                check((first == last) == (case == 'frozen') and a['reopenedModels'] >= 2, 'unverified model use')
            else:
                check(a['firstConsumed'] is None and a['lastConsumed'] is None, 'phantom frequency weights')
            for metric in ['chosen', 'rotation'] + ['position'+str(j) for j in range(1, 11)]:
                score = a[metric]
                check(score == previous[k][name][metric], 'reopened prediction or action changed')
                check(sum(score['nAtPosition']) == row['scored'] == score['actions'], 'target count')
                check(sum(score['hitsAtPosition']) == score['hits'] <= score['actions'], 'outcome count')
                require_digest(score['actionHash'])
            arms[case] = {field: a[field] for field in ('firstConsumed', 'lastConsumed', 'postUpdates',
                    'withNewLabels', 'reopenedModels', 'elapsedTrainingMs', 'elapsedCompareMs', 'chosen', 'rotation')}
            arms[case]['modelReadback'] = require_digest(a['modelReadback'])
        results[k] = dict(calendar=require_digest(row['calendar']), observations=row['scored'],
                          plan=row['plan'], arms=arms)
    return dict(scope='OVERLAPPING_HISTORICAL_DEVELOPMENT_ONLY', archives=results,
                priorSHA=sha(prior.read_bytes()), replaySHA=sha(current.read_bytes()))


def build(args):
    root = args.folder
    work = read(root/'work.json')
    check(work['wave'] == 'W06' and len(work['cases']) == 84, 'wave')
    return dict(scope='ENGINEERING_RESULTS_FROM_SEPARATELY_IDENTIFIED_RUNS', independentFuture=False,
                officialSettlements=None, field294Verified=False, published=False,
                A17=transaction(work, args.cells), A18=cursors(work, args.junit),
                A19=paired(work, args.replay, root/'PairedAtomsR24.log', root/'RecordedAtomsR24.log'))


if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    for key in ('folder', 'cells', 'junit', 'replay'):
        p.add_argument('--'+key, type=Path, required=True)
    print(json.dumps(build(p.parse_args()), ensure_ascii=False, indent=1, sort_keys=True, allow_nan=False))
