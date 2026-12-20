"""Reject changes to R24 exposed-study provenance, gates, outcomes and raw replay."""
import copy
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_surface_history24 import ROLES, load, verify


def test(directory):
    records, proofs, panels = load(directory)
    original = verify(records, proofs, panels)
    role = ROLES[2]
    k = next(i for i, (_, r) in enumerate(records) if r.get('surfaceResultR24_'+role, {}).get('controls'))
    j = next(i for i, (_, r) in enumerate(records) if any(
        r.get('surfaceResultR24_'+name, {}).get('state') == 'NOT_EXECUTED' for name in ROLES))
    stopped = next(name for name in ROLES if
                   records[j][1].get('surfaceResultR24_'+name, {}).get('state') == 'NOT_EXECUTED')
    p, q, d = 'surfaceFitR24_'+role, 'surfaceResultR24_'+role, 'surfaceDonorsR24'
    h = 'profile.'+role+'.'
    tests = [
        (k, 's', 'holdoutAccesses', 1, 'HOLDOUT'),
        (k, 's', 'births', 999, 'HOLDOUT'),
        (k, 's', 'surfaceSlotsR24.1', 0, 'SLOTS'),
        (k, 's', 'priorSurfaceDonorsR24.build', 'swapped', 'PRIOR'),
        (k, 's', d+'.cohort', '', 'COHORT'),
        (k, 's', d+'.work', 0, 'PILOT'),
        (k, 's', d+'.recent', [], 'FEEDBACK'),
        (k, 's', d+'.designs.'+role+'.matrix.lower', [], 'MATRIX'),
        (k, 's', d+'.designs.'+role+'.interval.id', 'wrong', 'DONOR'),
        (k, 's', p+'.law', ROLES[0], 'ORIGIN'),
        (k, 's', p+'.formal', True, 'ORIGIN'),
        (k, 's', p+'.shape', 'wrong', 'ORIGIN'),
        (k, 's', p+'.parents', [], 'FORMULA'),
        (k, 's', p+'.matrix', {}, 'ORIGIN'),
        (k, 's', p+'.source', 'broken', 'ORIGIN'),
        (k, 's', p+'.until', 1, 'CLOCK'),
        (k, 's', p+'.steps.3', 0, 'BUDGET'),
        (k, 's', p+'.train.0.folds.1.pairedMargin', -50, 'FOLD'),
        (k, 's', p+'.train.1.folds.0.trial.3', -1, 'PNL'),
        (k, 's', p+'.train.0.folds.2.overlap', -1, 'OVERLAP'),
        (k, 's', p+'.train.1.reference', 'wrong', 'TRAIN'),
        (k, 's', q+'.formal', True, 'BIND'),
        (k, 's', q+'.full.hits', -1, 'ACTION'),
        (k, 's', q+'.passed', not records[k][1][q]['passed'], 'PROMOTION'),
        (k, 's', q+'.controls.0.arm', 'NO_LINK', 'CONTROL_ORDER'),
        (k, 's', q+'.controls.0.exchanges.won', 6001, 'REPLAY'),
        (k, 's', q+'.controls.0.exchanges.timeGain', 10000, 'EXCHANGE'),
        (k, 's', q+'.calendar.attempt', 1, 'ATTEMPTS'),
        (k, 's', q+'.controls.-1.state', 'PAIRED_GAIN', 'FREEZE'),
        (j, 's', 'surfaceResultR24_'+stopped+'.reason', 'another', 'UNISSUED'),
        (j, 's', 'surfaceResultR24_'+stopped+'.passed', True, 'UNISSUED'),
        (k, 'r', h+'arms.NO_THIRD.0', -5, 'REPLAY'),
        (k, 'r', h+'arms.UNSPLIT.3', '', 'REPLAY'),
        (k, 'r', h+'arms.NO_TIME.4.1', 0.5, 'REPLAY'),
        (k, 'r', h+'status', 'HOLD', 'BIND'),
        (k, 'r', 'source', '', 'RAW_HASH'),
        (k, 'r', 'independent', True, 'IDENTITY'),
        (0, 'f', 'arms', 1, 'SUMMARY'),
        (0, 'f', 'formal', True, 'SUMMARY'),
    ]
    for n, kind, path, replacement, expected in tests:
        steps, replay, summaries = list(records), list(proofs), list(panels)
        if kind == 's':
            line = copy.deepcopy(steps[n][1])
            steps[n] = (steps[n][0], line)
        elif kind == 'r':
            line = replay[n] = copy.deepcopy(replay[n])
        else:
            line = summaries[n] = copy.deepcopy(summaries[n])
        keys = path.split('.')
        for field in keys[:-1]:
            line = line[int(field) if isinstance(line, list) else field]
        key = int(keys[-1]) if isinstance(line, list) else keys[-1]
        if line[key] == replacement:
            raise AssertionError('unchanged ' + path)
        line[key] = replacement
        try:
            verify(steps, replay, summaries)
        except ValueError as error:
            if str(error) != expected:
                raise AssertionError((path, str(error), expected)) from error
        else:
            raise AssertionError('accepted ' + path)
    if original != verify(*load(directory)):
        raise AssertionError('archive modified')
    print('PASS SurfaceReplayR24', len(tests), 'mutations', original['totals']['arms'], 'interventions')


if __name__ == '__main__':
    test(Path(sys.argv[1]))
