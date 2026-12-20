"""Local negative tests on in-memory copies. Run with the same bounded,
exposed inputs as check_action_history24.py. Never edit the evidence files.
"""
import json
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import check_action_history24 as checker


def main():
    records = [json.loads(line) for line in Path('log').read_text().splitlines()]
    events = [json.loads(line) for line in Path('events.jsonl').read_text().splitlines()]
    _, expected = checker.evaluate(records, events)
    tests = []

    def probe(obj, field, value, error):
        previous = obj[field]
        obj[field] = value
        try:
            checker.evaluate(records, events)
        except ValueError as ex:
            if str(ex) != 'R24_ACTION_HISTORY_' + error:
                raise
            tests.append(error)
        else:
            raise AssertionError('tampering accepted: ' + error)
        finally:
            obj[field] = previous

    fit = next(r for r in records if 'setResultR24_set_cover' in r and
               'controls' in r['setResultR24_set_cover'])
    plan, result = fit['setFitR24_set_cover'], fit['setResultR24_set_cover']
    probe(plan, 'formal', True, 'SCOPE')
    probe(plan['basis'], 'stop', plan['cuts'][1] + 1, 'PREFIX')
    probe(result, 'execution', '0' * 64, 'EXECUTION')
    probe(result, 'controls', result['controls'][:-1], 'PANEL')
    probe(result, 'passed', not result['passed'], 'VERDICT')
    ref = result['controls'][0]
    probe(ref['exchanges'], 'timeGain', ref['exchanges']['timeGain'] + 1, 'ATTRIBUTION')
    probe(ref['exchanges'], 'rankGain', ref['exchanges']['rankGain'] + 1, 'ATTRIBUTION')
    probe(ref['exchanges'], 'third', ref['exchanges']['one'] + 1, 'SUBSET')
    probe(ref['paired'], 'valid', ref['paired']['valid'] + 1, 'PAIR_valid')
    member = next(r for r in records if r.get('hash') == plan['child'] and r['frame'] == fit['frame'])
    probe(member, 'scoreAllR24', 'x' * member['scheduled'], 'HELD_OUTCOME')
    probe(fit, 'holdoutAccesses', 1, 'FUTURE')
    repair = next(r['conditionalInductionR24'] for r in records
                  if r.get('conditionalInductionR24', {}).get('timingRepair') and
                  'verifiedExecution' in r['conditionalInductionR24'])
    probe(repair, 'ticket', '0' * 64, 'REPAIR_TICKET')
    if expected['timingDeferred']:
        wait = next(k for r in records if (k := r.get('conditionalInductionR24', {})).get('timingRepair')
                    and k['state'] == 'BUDGET_WAIT' and 'verifiedExecution' not in k)
        probe(wait, 'units', 4294967296, 'UNEXECUTED')
        probe(wait, 'formal', True, 'REPAIR_TICKET')
    probe(repair, 'verifiedExecution', '0' * 64, 'REPAIR_REPLAY')
    if expected['timingChildren']:
        child = next(r for r in records if 'child' in r.get('conditionalInductionR24', {}) and
                     'timingRepair' in r['conditionalInductionR24'])
        probe(child['conditionalInductionR24'], 'trainSelectors', 1, 'SHARED_SCORES')
        probe(child['conditionalControlR24'], 'selectionSelectors', 0, 'SHARED_SCORES')
    if expected['trainingPartition']:
        risk = next(r['setFitR24_set_partition'] for r in records
                    if r.get('setFitR24_set_partition', {}).get('state') == 'PROPOSED')
        flow = risk['forward']
        probe(risk['basis'], 'laggedDimension', 12, 'PARTITION_ABI')
        probe(flow, 'partitionStale', -1, 'PARTITION_COUNT')
        probe(flow, 'partitionResolved', flow['partitionTied']+1, 'PARTITION_TIE')
        probe(flow, 'partitionPaired', flow['partitionPaired']+1, 'PARTITION_TIE')
        probe(flow, 'partitionPruned', flow['partitionGrowth']+1, 'PARTITION_TREE')
        probe(flow, 'partitionNested', flow['partitionGrowth']+1, 'PARTITION_TREE')
        probe(flow, 'partitionGroups', flow['partitionGroups'][:-1], 'PARTITION_BINS')
        probe(flow['partitionOverlap'], 1, flow['partitionOverlap'][1]+1, 'PARTITION_WINNER')
        probe(flow['partitionCommonHits'], 0, 1, 'PARTITION_WINNER')
    if expected['trainingInnovation']:
        study = next(r['setFitR24_set_innovation'] for r in records
                     if r.get('setFitR24_set_innovation', {}).get('state') == 'PROPOSED')
        base = study['basis']
        probe(base, 'laggedDimension', 12, 'LAG_ABI')
        probe(base, 'laggedSamples', [0, 0], 'LAG_SUPPORT')
        probe(base, 'response', [v[:-1] for v in base['response']], 'WIDTH')
        probe(base, 'response', [[0.]*48, [0.]*48], 'ALIGNMENT')
        probe(study['forward'], 'reversals', -1, 'COUNT')
        probe(study['forward'], 'positions', 1024, 'RENEWAL')
        probe(study['forward'], 'lostLink', study['forward']['changedLink'] + 1, 'TILT')
        probe(study['forward'], 'treePredicted', -1, 'COUNT')
        probe(study['forward'], 'treeBulk', study['forward']['treeLearned']+1, 'BLOCK')
        probe(study['forward'], 'treeDepth', 13, 'BLOCK')
        probe(study['forward'], 'treeSaved', study['forward']['treeChanged']+1, 'ROUTE')
        probe(study['forward'], 'treeRanked', study['forward']['treeOffers']+1, 'DECISION')
        probe(study['forward'], 'treeDropsHit', study['forward']['treeDropsSettled']+1, 'DECISION')
    if expected['thirdOrder']:
        fits = (r.get('conditionalInductionR24', {}) for r in records)
        broad = (f.get('unrestricted', f) for f in fits)
        ledger = next(m['thirdOrderStudyR24'] for m in broad if 'thirdOrderStudyR24' in m)
        probe(ledger, 'formal', True, 'TENSOR_SIZE')
    if expected['localDecisions']:
        probe(repair['localDecisionRepairR24'], 'formal', True, 'LOCAL_SPLIT')
        full = [m['conditionalInductionR24'] for m in records if 'cells' in
                m.get('conditionalInductionR24', {}).get('localDecisionRepairR24', {})]
        if full:
            cells = full[0]['localDecisionRepairR24']
            probe(cells, 'opened', cells['opened'] + 1, 'LOCAL_DECISIONS')
        children = [m['conditionalControlR24'] for m in records if 'maskChanges' in
                    m.get('conditionalControlR24', {})]
        if children:
            delta = children[0]['maskChanges']
            probe(delta, 4, not delta[4], 'MASK_CROSS_SUBSIDY')
    if checker.evaluate(records, events)[1] != expected:
        raise AssertionError('non-reproducible')
    print(json.dumps({'rejected': tests, 'restored': True, 'formal': False}, sort_keys=True))


if __name__ == '__main__':
    main()
