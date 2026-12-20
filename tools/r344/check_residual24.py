"""Cross-check exposed historical probes against the independently inspected induction input.
Totals include overlapping archives and targets. Never use this file in the qualification path.
"""
import argparse
from collections import Counter
import json
import math
from pathlib import Path
import re


def check(value, key):
    if not value:
        raise ValueError("R24_HISTORY_" + key)


def records(path):
    out = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        code, raw = line.split(" ", 1)
        check(re.fullmatch("[a-f0-9]{1,8}", code) and code not in out, "DUPLICATE")
        out[code] = json.loads(raw)
    check(len(out) == 7, "ARCHIVE_COUNT")
    return out


def equal(x, y):
    return x is y if x is None or y is None else math.isclose(x, y, abs_tol=1.e-10, rel_tol=1.e-10)


def digest(s):
    return bool(re.fullmatch("[0-9a-f]{64}", s))


def check_record(a, size):
    v, n, h = a["valid"], a["actions"], a["hits"]
    blocks, worst = a["completeScoredBlocks720"], a["minimumRate720"]
    check(all(type(k) is int for k in (size, n, v, h, blocks)) and 0 <= h <= n <= v <= size, "DENOMINATOR")
    check(a["opportunities"] == size and a["unscored"] == size-v and a["holds"] == v-n, "UNKNOWN")
    check(0 <= blocks <= v//720 and ((worst is None) if not blocks else (0 <= worst <= 1)), "BLOCK")
    check(equal(a["rate"], h/n if n else None) and equal(a["coverage"], n/size), "HIT")
    check(equal(a["net"], h-.3*n), "UTILITY")
    check(all(digest(a[k]) for k in ("actionHash", "proof", "trace", "policy")), "SEAL")
    check((v == 0 and a["meanClassLogLoss"] is None and a["meanTop3Brier"] is None) or
          (v > 0 and 0 <= a["meanClassLogLoss"] <= -math.log(1.e-12) and 0 <= a["meanTop3Brier"] <= 1), "SCORE")
    check(a["longestObservedActionLosses"] is None if not n
          else 0 <= a["longestObservedActionLosses"] <= n-h, "LOSSES")


def pair(a, b, r, size):
    check_record(b, size)
    count, both = r["valid"], r["commonActions"]
    delta, gain = r["hitDelta"], r["utilityDelta"]
    check(r["against"] == b["policy"] and digest(r["digest"]), "AGAINST")
    check(max(0, a["valid"]+b["valid"]-size) <= count <= min(a["valid"], b["valid"]), "BOTH")
    check(0 <= both <= min(count, a["actions"], b["actions"]) and 0 <= r["changed"] <= count, "MATCH")
    check(-min(both, b["hits"]) <= delta <= min(both, a["hits"]), "DELTA")
    check(equal(r["hitDifference"], delta/both if both else None), "DIFFERENCE")
    check(abs(gain) <= count and equal(r["meanUtilityDifference"], gain/count if count else None), "GAIN")
    expected = (count >= 200 and both >= 30 and r["changed"] > 0 and delta > 0 and gain > 0 and
                a["net"] > 0 and a["meanClassLogLoss"] < b["meanClassLogLoss"] and
                (size < 720 or (a["completeScoredBlocks720"] == b["completeScoredBlocks720"] > 0
                 and a["minimumRate720"] >= max(.3, b["minimumRate720"]))))
    check(expected is r["advantage"], "VERDICT")
    return expected


def plan(block, origin):
    start, end = block["selectFrom"], block["selectEnd"]
    check(block["dataset"] == origin["source"] and block["split"] == origin["split"] and
          block["split"].startswith(f"train=[0,{start}) select=[{start},{end}) "), "SOURCE")
    check(block["formal"] is False and start == block["trainEnd"] and 0 < start < end <= 5000, "BOUNDARY")
    return start, end


def residual(block, origin):
    start, end = plan(block, origin)
    check(block["status"] == "EXPOSED_DEVELOPMENT_DIAGNOSTIC_ONLY" and
          block["version"] == "R24_STAGEWISE_RESIDUAL_1", "SCOPE")
    seen = set()
    states = Counter()
    totals = Counter()
    for row in block["trials"]:
        target, form = row["target"], row["form"]
        check((target, form) not in seen and target in range(1, 11) and form in range(6), "SCHEDULE")
        seen.add((target, form))
        check(row["arm"] == (form+target-1) % 4 and row["source"] == 1+(target+form) % 10, "EXPERIMENT")
        x = row["residualGrowthR24"]
        check(x["version"] == "R24_CATEGORICAL_RESIDUAL_2" and x["scope"] == "EXPLORATORY_TRAIN_ONLY" and
              x["dataset"] == block["dataset"] and x["formal"] is False and x["generation"] == 0, "PLAN")
        check(x["from"] == start-480 and x["to"] == start and x["cut"] == start-120 and
              row["cost"] == x["reservedCost"] and x["fitRows"] <= 360, "COST")
        if row["result"] == "NO_PROPOSAL":
            check(x["state"] != "PROPOSED" and "candidate" not in row, "NO_PROPOSAL")
            states[x["state"]] += 1
            continue
        child = row["candidate"]
        check(x["state"] == "PROPOSED" and 24 <= x["pairedRows"] <= 120 and x["searched"] == 1200 and
              x["parent"] == row["parent"]["policy"] and x["child"] == child["policy"], "PARENT")
        check(0 <= x["winner"] < 1200 and x["sign"] in (-1, 1) and
              equal(x["score"], x["gradient"]**2/(x["information"]+1)), "STATISTIC")
        rec = x["conditionalGrowth"]
        check(rec["fitFrom"] == x["from"] and rec["checkTo"] == x["cut"] and
              rec["fitRows"] + rec["checkRows"] == x["fitRows"] and
              rec["fitFrom"] < rec["checkFrom"] < rec["checkTo"] and rec["formal"] is False, "RECURSION")
        if rec["result"] == "FROZEN_FOR_OUTER_PROBE":
            check(rec["checkedScores"] == x["fitRows"]*10 and 2 <= rec["levels"] <= 3 and
                  rec["weakest"] == min(rec["dropParentThenEachStage"]) > 0 and
                  len(rec["dropParentThenEachStage"]) == rec["levels"]+1, "DELETION")
        states[rec["result"]] += 1
        check_record(child, end-start)
        outcomes = [pair(child, row[b], row[k], end-start) for b, k in
                    (("parent", "pairParent"), ("frequency", "pairFrequency"), ("intersection", "pairIntersection"))]
        check(row["liveComparisons"] == (end-start)*10, "LIVE_PARITY")
        check(row["result"] == ("DEVELOPMENT_GAIN_ONLY" if all(outcomes) else "DID_NOT_BEAT_ALL"), "IMPROVEMENT")
        totals.update(proposals=1, nonempty=int(child["actions"] > 0), hits=child["hits"], actions=child["actions"],
                      paired=int(all(outcomes)), scoreComparisons=row["liveComparisons"])
    check(len(seen) == 60, "RESIDUAL_COUNT")
    return totals, states


def transport(block, origin):
    start, end = plan(block, origin)
    check(block["version"] == "R24_SETTLED_SLOT_TRANSPORT_1" and block["independent"] is False, "KERNEL")
    check([x["target"] for x in block["positions"]] == list(range(1, 11)), "TARGETS")
    totals = Counter()
    for row in block["positions"]:
        train = row["fitLoss"]
        check(len(train) == 10 and all(math.isfinite(x) and x >= 0 for x in train), "ANCHORS")
        if row["training"] < 192:
            check(row["result"] == "INSUFFICIENT_TRAIN" and "candidate" not in row, "NO_TRAIN")
            totals.update(untrained=1)
            continue
        check(row["anchor"] == 1+train.index(min(train)), "ANCHOR")
        check(end == row["scheduled"] == row["held"] + row["frozen"] and
              row["frozen"] == row["updated"] + row["expired"] + row["pending"] and
              0 <= row["delayed"] <= row["updated"] and 0 <= row["pending"] <= 64, "QUEUE")
        check(row["prefixCells"] == (5000+start+(end-start)//2)*10, "PREFIX")
        cuts = row["beforeCalibration"]
        check(set(cuts) == {"FULL", "FROZEN", "NO_SWITCH", "NO_CONTEXT", "NO_COMPOSITION", "NO_DURATION", "LONG_ONLY"}
              and all(math.isfinite(x) and x >= 0 for x in cuts.values()), "REMOVALS")
        check(equal(cuts["FROZEN"], row["validBeforeCalibration"]*math.log(10)), "NO_UPDATE")
        a = row["candidate"]
        check_record(a, end-start)
        both = [pair(a, row[b], row[k], end-start) for b, k in
                (("frequency", "againstFrequency"), ("strict", "againstStrict"))]
        check(row["result"] == ("EXPOSED_PAIRED_GAIN" if all(both) else "NO_PAIRED_GAIN"), "TRANSPORT_VERDICT")
        high = a["actions"] > 0 and a["hits"]*100 >= a["actions"]*35
        totals.update(probes=1, nonempty=int(a["actions"] > 0), actions=a["actions"], hits=a["hits"],
                      paired=int(all(both)), point35=int(high), point35With250=int(high and a["actions"] >= 250),
                      delayedUpdates=row["delayed"], prefixAndScopeChecks=row["prefixCells"],
                      fullBlocks=a["completeScoredBlocks720"])
    return totals


def run(induction, growth, kernels):
    sources, curves, tests = (records(p) for p in (induction, growth, kernels))
    check(sources.keys() == curves.keys() == tests.keys(), "ALIGNMENT")
    derived, statuses, regimes = Counter(), Counter(), Counter()
    for name, src in sources.items():
        counts, states = residual(curves[name], src)
        derived.update(counts)
        statuses.update(states)
        regimes.update(transport(tests[name], src))
    return dict(exposedOverlappingHistory=True, independentFuture=False, formal=False, qualified=None,
                archives=len(sources), residual=dict(derived), stageOutcomes=dict(statuses), kernel=dict(regimes))


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    for key in ("induction", "residual", "transport"):
        ap.add_argument(key, type=Path)
    args = ap.parse_args()
    print(json.dumps(run(args.induction, args.residual, args.transport), sort_keys=True))
