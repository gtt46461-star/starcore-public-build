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
    if any('factorSlotsR24' in step for _, step in records):
        m, law = next((i, name) for i, (_, step) in enumerate(records)
                      for name in ROLES[3:6] if step.get('surfaceResultR24_'+name, {}).get('controls'))
        fit, actual = 'surfaceFitR24_'+law+'.', 'surfaceResultR24_'+law+'.'
        e, backup = actual+'learning.factors.', 'profile.'+law+'.'
        tests.extend([
            (m, 's', 'factorSlotsR24.0', -1, 'SLOTS'),
            (m, 's', fit+'train.1.reference', 'LAG_ONLY', 'TRAIN'),
            (m, 's', fit+'steps.7', -5, 'BUDGET'),
            (m, 's', fit+'learning.factors.program', '(2/7+..', 'TREE_FORMAT'),
            (m, 's', e+'issued.1', 10001, 'TREE_ISSUE'),
            (m, 's', e+'search.0', 0, 'TREE_SEARCH'),
            (m, 's', e+'paired.0', 10001, 'TREE_ISSUE'),
            (m, 's', e+'branches.2', 10, 'TREE_MASS'),
            (m, 's', e+'program', '(2/9+.(1/1+..))', 'TREE_FORMAT'),
            (m, 's', e+'training.2', -1, 'TREE_COUNTS'),
            (m, 's', actual+'calendar.attempt', 1, 'ATTEMPTS'),
            (m, 'r', backup+'factors.program', 'invalid', 'TREE_REPLAY'),
            (m, 'r', backup+'restoredCells', 0, 'PREDECESSOR'),
            (m, 'r', backup+'previous', 'changed', 'PREDECESSOR'),
            (m, 'r', backup+'arms.NO_RULES.0', -1, 'REPLAY'),
            (m, 'r', backup+'arms.NO_RESTART.4.0', -1, 'REPLAY'),
            (m, 'r', backup+'arms.NO_AXES.1', -1, 'REPLAY'),
            (m, 'r', backup+'arms.ONE_SPLIT.3', '', 'REPLAY'),
        ])
    for name in ROLES[6:8]:
        positions = [i for i, (_, step) in enumerate(records) if step.get('surfaceFitR24_'+name,{}).get('state') == 'PROPOSED']
        if not positions:
            continue
        i = positions[0]
        fit = 'surfaceFitR24_'+name+'.'
        e, backup = fit+'learning.assignment.', 'profile.'+name+'.'
        tests.extend([
            (i, 's', 'allocationSlotsR24.0', -1, 'SLOTS'),
            (i, 's', d+'.assignmentWork', -1, 'PILOT'),
            (i-1, 's', d+'.conditionalAssignments.'+name+'.allocationScreen.term', -1, 'SCREEN'),
            (i-1, 's', d+'.conditionalAssignments.'+name+'.allocationScreen.sums.0', 1e23, 'SCREEN'),
            (i, 's', fit+'allocationScreen.rows.0', -1, 'BASIS'),
            (i, 's', fit+'train.1.reference','NO_WORD','TRAIN'),
            (i, 's', fit+'steps.11', 0, 'BUDGET'),
            (i, 's', e+'offers.0', 10001, 'ASSIGNMENT'),
            (i, 's', e+'arrivals.5', 1, 'ARRIVALS'),
            (i, 's', e+'updates.3', 9, 'CAPACITY'),
            (i, 's', e+'word', '07z', 'WORD'),
            (i, 's', e+'whole.4', 20000, 'BREAK'),
            (i, 's', e+'validation.3', 2, 'BREAK'),
            (i, 's', e+'exchanges.5', -1, 'EDITS'),
            (i, 's', e+'exchanges.13', 1.e11, 'CREDIT'),
            (i, 's', e+'exposures.0', 1, 'EXPOSURES'),
            (i, 's', e+'lossReduction.0', 1.e9, 'LOSS'),
            (i, 's', e+'capacity.2', 9999, 'ASSIGNMENT' if records[i][1][fit[:-1]]['bounds'][-1]<9999 else 'CAPACITY'),
            (i, 'r', backup+'restoredCells', -1, 'PREDECESSOR')
        ])
        executed = [j for j in positions if records[j][1]['surfaceResultR24_'+name].get('controls')]
        if executed:
            j = executed[0]
            tests.extend([
                (j, 'r', backup+'assignment.word','788','ALLOCATION_REPLAY'),
                (j, 'r', backup+'arms.NO_WORD.0', -1, 'REPLAY'),
                (j, 'r', backup+'arms.NO_EDIT.2', -1, 'REPLAY'),
                (j, 'r', backup+'arms.BASE_EDIT.0', -1, 'REPLAY'),
                (j, 'r', backup+'arms.LINEAR_EDIT.4.0', -1, 'REPLAY'),
                (j, 'r', backup+'arms.LOCAL_ONLY.3', 'contradiction', 'REPLAY'),
                (j, 'r', backup+'arms.REORDER.4.0', -1, 'REPLAY'),
                (j, 'r', backup+'arms.OLD_SURFACE.0', -1, 'REPLAY'),
                (j, 'r', backup+'arms.NO_ASSIGNMENT.0', -1, 'REPLAY'),
                (j, 's', 'surfaceResultR24_'+name+'.calendar.attempt', 0, 'ATTEMPTS'),
            ])
    for name in ROLES[8:]:
        positions = [i for i, (_, step) in enumerate(records)
                     if step.get('surfaceFitR24_'+name,{}).get('state') == 'PROPOSED']
        if not positions:
            continue
        i = positions[0]
        fit,actual,proof = 'surfaceFitR24_'+name+'.', 'surfaceResultR24_'+name+'.', 'profile.'+name+'.'
        screen = d+'.momentDesigns.'+name+'.transferMode.'
        record = records[i][1]['surfaceFitR24_'+name]
        limit = record['bounds'][4]
        declared = record['transferMode']
        triple = (declared['schedule'][0][:3] if 'schedule' in declared else
                  [declared[k] for k in ('created','fitted','expression')])
        slot = record['learning']['temporal']['templates'].index(triple)
        tests.extend([
            (i, 's', fit+'learning.temporal.extension.5', -1, 'EXTENSION'),
            (i, 's', fit+'learning.temporal.extension.9', 2, 'EXTENSION_JOIN'),
            (i, 's', fit+'learning.temporal.extension.8', 39, 'EXTENSION_JOIN'),
            (i, 's', fit+'learning.temporal.conditional.2', -1, 'CONDITIONAL'),
            (i, 's', fit+'learning.temporal.conditional.11', 1.e12, 'CONDITIONAL_JOIN'),
            (i, 's', fit+'learning.temporal.conditional.8', limit, 'CONDITIONAL_JOIN'),
            (i, 's', fit+'learning.temporal.boundary.2', -1, 'MARGIN'),
            (i, 's', fit+'learning.temporal.boundary.9', limit, 'MARGIN_MATCH'),
            (i, 's', fit+'learning.temporal.boundary.12', 1.e12, 'MARGIN_GAIN'),
            (i, 's', fit+'learning.temporal.windows.0', -1, 'BAND'),
            (i, 's', fit+'learning.temporal.windows.16', limit, 'BAND_MATCH'),
            (i, 's', fit+'learning.temporal.templates.'+str(slot)+'.2', '0'*64, 'TRAINED_DIRECTION'),
        ])
        tests.extend([
            (i, 's', 'momentSlotsR24.0', -1, 'SLOTS'),
            (i, 's', d+'.momentWork', -1, 'MOMENT_WORK'),
            (i-1, 's', screen+'schedule.0.1', 0, 'TRANSFER'),
            (i-1, 's', screen+'projection', -1000000, 'TRANSFER'),
            (i-1, 's', screen+'schedule.0.2', 'forged', 'TRANSFER'),
            (i, 's', fit+'transferMode.evaluated', -1, 'MOMENT_ORIGIN'),
            (i, 's', fit+'learning.temporal.issued.3', -1, 'TEMPORAL'),
            (i, 's', fit+'learning.temporal.clock.0', 1, 'TEMPORAL_CLOCK'),
            (i, 's', fit+'learning.temporal.hypotheses.5', 4, 'MOMENT_BIRTH'),
            (i, 's', fit+'learning.temporal.terms.0', 12, 'MOMENT_BIRTH'),
            (i, 's', fit+'learning.temporal.likelihood.1', 1e12, 'MOMENT_LIKELIHOOD'),
            (i, 's', fit+'learning.temporal.overlap.3', records[i][1]['surfaceFitR24_'+name]['bounds'][4], 'MOMENT_MATCH'),
            (i, 's', fit+'learning.temporal.structure', {}, 'MOMENT_STRUCTURE'),
            (i, 's', fit+'steps.24', 1, 'BUDGET'),
            (i, 's', fit+'train.3.reference', 'LINEAR', 'TRAIN'),
            (i, 'r', proof+'oldField', 'forged', 'PREDECESSOR'),
        ])
        executed = [j for j in positions if records[j][1]['surfaceResultR24_'+name].get('controls')]
        if executed:
            j = executed[0]
            tests.extend([
                (j, 'r', proof+'temporal.extension.4', -1, 'MOMENT_REPLAY'),
                (j, 'r', proof+'temporal.conditional.3', -1, 'MOMENT_REPLAY'),
                (j, 'r', proof+'temporal.boundary.9', -1, 'MOMENT_REPLAY'),
                (j, 'r', proof+'temporal.settled.1', -1, 'MOMENT_REPLAY'),
                (j, 's', actual+'calendar.attempt', 0, 'ATTEMPTS'),
            ])
            for label in ('POOLED','LINEAR','RAW_LINEAR','NO_LINEAR','FIRST_ORDER','OLD_FIELD',
                          'OLD_SURFACE','NO_REUSE','NO_REFIT','NO_PRUNE','RECENT','ONE_LEVEL','OTHER','NO_RANGE','NO_LONG','NO_RENEWAL','NO_RETRACT','NO_BOUNDARY','NO_SUBSET','NO_CHANGE','NO_CONDITIONAL','NO_SITE','NO_MINOR','NO_EXTENSION'):
                tests.append((j, 'r', proof+'arms.'+label+'.4.1', -1, 'REPLAY'))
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
