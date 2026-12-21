"""Mutate the local masked replay. No live or stored records are modified."""
import json
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_motion_history24 import open_logs, replay


def verify(directory):
    raw, evidence, panels = open_logs(directory)
    known = replay(raw, evidence, panels)
    checks = []

    def bad(at, name, value, ident):
        old = at[name]
        assert old != value
        at[name] = value
        try:
            replay(raw, evidence, panels)
        except ValueError as error:
            assert str(error) == ident or str(error) == name, (name, str(error))
            checks.append((name, ident))
        else:
            raise AssertionError((name, ident))
        finally:
            at[name] = old
    source = raw[0][1]
    m = source["motionReviewR24"]
    arm = m["controls"][0]
    bad(m, "formal", True, "formal")
    bad(m, "independent", True, "independent")
    bad(m, "admission", "NO_OP", "executed")
    bad(m, "controls", m["controls"][1:], "CONTROL")
    bad(arm, "reorders", arm["reorders"]+1, "reorders")
    bad(arm, "retimed", arm["retimed"]+1, "retimed")
    bad(arm["differences"], "harmed", -1, "harmed")
    bad(arm["pair"], "changed", -1, "changed")
    bad(arm["pair"], "commonActions", -1, "commonActions")
    bad(m["result"], "hits", -1, "hits")
    bad(m["result"], "longestObservedActionLosses", -1, "longestObservedActionLosses")
    bad(m["process"], "payments", [1, 2, 3, 4, 5, 6], "PAYMENT")
    bad(m["process"], "selection", [0]*7, "COVERAGE")
    bad(evidence[0], "source", "altered", "source")
    bad(evidence[0], "experiments", {}, "ORDERS")
    bad(evidence[0], "formal", True, "formal")
    bad(panels[0], "cold", -1, "cold")
    bad(panels[0], "executed", -1, "executed")
    if len(raw) > 1:
        bad(raw[1][1], "motionOriginR24", {}, "ANCESTRY")
        bad(evidence[1], "origin", "alien", "LINEAGE")
    for j, (_, step) in enumerate(raw):
        if "flowReviewR24_flow_partition" in step:
            review = step["flowReviewR24_flow_partition"]
            if "controls" not in review:
                continue
            bad(review["controls"][0]["toParent"], "parentHits", -1, "parentHits")
            bad(review["controls"][0], "cut", "OTHER", "CONTROL")
            bad(step["flowFitR24_flow_partition"], "formal", True, "formal")
            bad(step["flowFitR24_flow_partition"], "dataset", "other", "dataset")
            break
    for j, (_, step) in enumerate(raw):
        plan = step.get('exchangePlanR24')
        if plan is not None:
            bad(plan, 'law', 'unpriced', 'law')
            bad(plan, 'formal', True, 'formal')
            bad(plan, 'independent', True, 'independent')
            bad(plan, 'cost', plan['cost']+1, 'CHARGE')
            if plan.get('bank') is not None:
                bad(plan['bank'], 'fit', 10001, 'BANK')
            if plan['state'] == 'NO_SUPPORTED_PRODUCT':
                bad(plan, 'state', 'PROPOSED', 'state')
            break
    if len(raw) > 1 and raw[0][1]['frame'] == raw[1][1]['frame']:
        bad(evidence[1], 'circuitSource', 'other', 'CIRCUIT_LINEAGE')
    for j, (_, step) in enumerate(raw):
        review = step.get('exchangeReviewR24')
        if not review or not review.get('controls'):
            continue
        process = review['process']
        probe = review['controls'][0]
        bad(review, 'independent', True, 'independent')
        bad(review, 'controls', review['controls'][1:], 'CIRCUIT_ARM')
        bad(probe, 'required', False, 'required')
        bad(probe['paid'], 'hits', -1, 'hits')
        bad(probe['paid'], 'triples', -1, 'triples')
        bad(probe['paid'], 'known', -1, 'known')
        bad(probe['paid'], 'netDeltaTenths', 123456778, 'netDeltaTenths')
        bad(probe['paid'], 'contributes', not probe['paid']['contributes'], 'contributes')
        bad(probe['pair'], 'changed', -1, 'changed')
        bad(process, 'selection', [0]*6, 'CALENDAR')
        bad(process, 'training', process['training'][:6]+[process['training'][6]+1], 'COUPLED_LABEL')
        bad(process, 'arrivals', [0]*6, 'MATURITY')
        bad(process, 'timing', [0]*11, 'TIMING_ACCOUNT')
        bad(process, 'context', [process['context'][0], [0]*7+[1,0,0]], 'CONTEXT')
        bad(evidence[j], 'known', 'other', 'KNOWN')
        bad(review['effects'], 'joint', not review['effects']['joint'], 'joint')
        if not review['passed']:
            bad(review, 'passed', True, 'state' if review['executed'] else 'CIRCUIT_STUDY')
        break
    assert known == replay(raw, evidence, panels)
    print(json.dumps(dict(report=known, mutations=len(checks)), sort_keys=True))


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
