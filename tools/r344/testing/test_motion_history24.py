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
    assert known == replay(raw, evidence, panels)
    print(json.dumps(dict(report=known, mutations=len(checks)), sort_keys=True))


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
