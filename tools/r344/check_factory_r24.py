#!/usr/bin/env python3
"""Independent engineering audit of registered synthetic experiments.

Reproduce the streams and the diagnostic signal probe from slot identities,
then check immutable search ledgers, staged counts, the complete roster and
one-sided exact bounds. This is neither a field sample nor a permission path.
"""
from collections import Counter
from pathlib import Path
from math import comb, sqrt, log, isclose, isfinite
import argparse
import copy
import hashlib
import json
import re

ARMS = ("NULL_UNIFORM", "NULL_TIME_SHUFFLED", "SIGNAL", "SIGNAL_DISABLED", "DRIFT", "GAPS")
NULLS = {"NULL_UNIFORM", "NULL_TIME_SHUFFLED", "SIGNAL_DISABLED"}
VERSION = "R24_FACTORY_DISJOINT_1"
PROGRAM = "R24_FULL_FACTORY_3_INDEPENDENT_FUTURE"
SCOPE = "ENGINEERING_ONLY_SYNTHETIC_FULL_FACTORY"
TIERS = (0, 34, 37, 40)
MASK = (1 << 64) - 1
GAMMA = 0x9E3779B97F4A7C15


def check(ok, reason):
    if not ok:
        raise ValueError(reason)


def sha(blob):
    return hashlib.sha256(blob).hexdigest()


def fields(items):
    result = dict(items)
    check(len(result) == len(items), "DUPLICATE_JSON_FIELD")
    return result


def reject_nan(value):
    raise ValueError("NONFINITE_JSON_VALUE:" + value)


def finite(value):
    result = float(value)
    if not isfinite(result):
        reject_nan(value)
    return result


def parse(blob):
    return json.loads(blob, object_pairs_hook=fields, parse_constant=reject_nan, parse_float=finite)


def section(blob, name):
    key = ('"' + name + '":').encode()
    check(blob.count(key) == 1, "AMBIGUOUS_FIELD_" + name)
    text = blob.split(key, 1)[1].decode()
    value, end = json.JSONDecoder().raw_decode(text)
    return value, sha(text[:end].encode())


def close(a, b):
    return type(a) in (int, float) and isfinite(a) and isclose(a, b, rel_tol=1e-11, abs_tol=1e-12)


def seed(domain, tier, arm, slot):
    text = f"{VERSION}|{domain}|{tier}|{arm}|{slot}"
    return int(sha(text.encode())[:13], 16)


def splitmix(seed_value):
    v = (seed_value * GAMMA + 31) & MASK
    while True:
        v = (v + GAMMA) & MASK
        x = ((v ^ (v >> 30)) * 0xBF58476D1CE4E5B9) & MASK
        x = ((x ^ (x >> 27)) * 0x94D049BB133111EB) & MASK
        x ^= x >> 31
        # Java Math.floorMod receives a signed long.
        yield x if x < 1 << 63 else x - (1 << 64)


def strength(tier):
    return (tier / 100 - .30) / .70 if tier else .30


def stream(tier, arm, slot):
    rng = splitmix(seed("DATA", tier, arm, slot))
    rate = 0.0 if arm in ("NULL_UNIFORM", "SIGNAL_DISABLED") else strength(tier)
    rows = []
    for t in range(9000):
        row = list(range(1, 11))
        for i in range(9, 0, -1):
            j = next(rng) % (i + 1)
            row[i], row[j] = row[j], row[i]
        if rate and t and (arm != "DRIFT" or t < 4500):
            if ((next(rng) & MASK) >> 11) / (1 << 53) < rate:
                j = row.index(rows[-1][2])
                row[2], row[j] = row[j], row[2]
        rows.append(bytes(row))
    if arm == "NULL_TIME_SHUFFLED":
        for i in range(8999, 0, -1):
            j = next(rng) % (i + 1)
            rows[i], rows[j] = rows[j], rows[i]
    hits = 0
    for i in range(3000, 9000):
        previous = rows[i-1][2]
        choices = [previous] + [k for k in (1, 2, 3) if k != previous][:2]
        hits += rows[i][2] in choices
    return sha(b"".join(rows)), hits


def lower(k, n):
    if not k:
        return 0.0
    lo, hi = 0.0, 1.0
    for _ in range(80):
        mid = (lo + hi) / 2
        tail = sum(comb(n, j) * mid**j * (1-mid)**(n-j) for j in range(k, n+1))
        if tail < .05:
            lo = mid
        else:
            hi = mid
    return (lo+hi)/2


def upper(k, n):
    return 1 - lower(n-k, n)


def preflight(doc, tier):
    p = tier/100 if tier else .51
    states = [1.0] + [0.0]*6
    for _ in range(250):
        states = [p*sum(states)] + [x*(1-p) for x in states[:-1]]
    prob = sum(states)
    need = min(k for k in range(21) if lower(k, 20) >= .70)
    design = sum(comb(20, j) * prob**j * (1-prob)**(20-j) for j in range(need, 21))
    check(need == doc["minimumDetectedForPowerLower95"] == 18 and doc["minimumActions"] == 250
          and doc["maximumLossStreak"] == 6 and close(doc["maximumK3Probability"], p)
          and close(doc["probabilityCeilingFromStreakAlone"], prob)
          and isclose(doc["probabilityOfMeetingDesignUpperBound"], design, rel_tol=1e-9)
          and doc["designWarning"] == "POWER_FLOOR_INCOMPATIBLE_WITH_NECESSARY_STREAK_BOUND",
          "DESIGN_PREFLIGHT_CHANGED")

def valid_gate_set(row):
    window = row["fixedFutureWindow"]
    check(window["observedPeriods"] == window["registeredPeriods"] == 6000
          and window["earlyStopping"] is False
          and window["riskAndControlsEvaluatedThrough"] == row["futureThrough"], "TRUNCATED_FUTURE")
    gates = row["certificateGates"]
    rules = {
        "gateVersion": lambda x: x == "R27_GATE_V1",
        "sequentialTest": lambda x: x == "EVIDENCE_ABOVE_RANDOM",
        "hitRate>=0.34": lambda x: .34 <= x <= 1,
        "futureActs>=250": lambda x: 250 <= x <= 6000,
        "ece<=0.04": lambda x: 0 <= x <= .04,
        "worst720Block>=0.26": lambda x: .26 <= x <= 1,
        "losingStreak<=6": lambda x: 0 <= x <= 6,
        "semanticAbiEquivalent": lambda x: x is True,
        "betterThanI00": lambda x: x > 0,
        "betterThanShuffledControl": lambda x: x > 0,
    }
    check(set(rules) == set(gates), "GATE_ROSTER")
    score, seq = row["futureScore"], row["qualification"]
    hits, acts = score["hits"], score["nAct"]
    check(type(hits) is type(acts) is int and 0 <= hits <= acts <= 6000
          and seq["acts"] == acts and seq["hits"] == hits
          and score["split"] == "SYNTHETIC_FUTURE"
          and seq["n"] == seq["opportunities"] == score["nSched"] == 6000
          and seq["globalIndex"] == 1 and close(seq["alpha"], .024663776297916815)
          and close(seq["threshold"], -log(seq["alpha"]))
          and seq["state"] in ("EVIDENCE_ABOVE_RANDOM", "ACCUMULATING", "NOT_BETTER_THAN_TARGET")
          and (close(score["hitRate"], hits/acts) if acts else score.get("hitRate") is None),
          "FUTURE_SCORE_OR_QUALIFICATION")
    def ordinal(t):
        return 2000000 + t + (2*(t//97) if row["arm"] == "GAPS" else 0)
    check(row["futureFrom"] == ordinal(3000) and row["futureThrough"] == ordinal(8999), "WINDOW_ORIGIN")
    for gate, value in {
        "sequentialTest": seq["state"],
        "hitRate>=0.34": score["hitRate"],
        "futureActs>=250": acts,
        "ece<=0.04": score["ece"],
        "worst720Block>=0.26": score["worstBlockHr"],
        "losingStreak<=6": score["maxLosingStreak"],
    }.items():
        check(gates[gate]["value"] == value, "SCORE_DISAGREES:" + gate)
    failed = []
    for name, rule in rules.items():
        item = gates[name]
        outcome = item["value"] is not None and rule(item["value"])
        check(item["pass"] is outcome and (item["state"] == "PASS") == outcome, "GATE_DISAGREES:" + name)
        if not outcome:
            failed.append(name)
    check(row["certificateFailures"] == failed, "GATE_FAILURES_DISAGREE")
    return not failed


def verify_row(raw, item, registration, tier, seen, randomizers):
    source = registration["sourceCommit"]
    record = parse(raw)
    ledger = record.pop("candidateLedger")
    value, digest = section(raw, "candidateLedger")
    check(record == item and value == ledger and digest == item["candidateLedgerSha256"], "TRIAL_LEDGER")
    arm, slot = record["arm"], record["seed"]
    check(record["sourceCommit"] == source and record["protocolHash"] == registration["protocolHash"]
          and record["namespace"] == "SYNTHETIC_FULL_FACTORY_R31"
          and record["realPermission"] is record["naturalQualityEligible"] is False
          and record["randomization"] == VERSION and record["tier"] == tier
          and record["computeWallNanos"] > 0 and record["candidates"] == len(ledger["policies"])
          and record["searchEvents"] == len(ledger["events"]) and (record["searchEvents"] > 0 or record["status"] == "FAILED"), "FIELD_OR_TRIAL_DRIFT")
    for label in ("DATA", "SEARCH"):
        key = seed(label, tier, arm, slot)
        check(record[label.lower()+"Seed"] == key and key not in randomizers, "RANDOMIZATION_UNIT_REUSED")
        randomizers.add(key)
    check(record["inputSha256"] not in seen, "INPUT_REUSED")
    content, hits = stream(tier, arm, slot)
    check(record["inputSha256"] == content, "STREAM_COMMITMENT")
    seen.add(content)
    signal = record["generatorCheck"]
    limit = hits/6000 - sqrt(log(180/.05)/12000)
    check(signal["actions"] == 6000 and signal["factoryInput"] is False and signal["hits"] == hits
          and close(signal["lower"], limit) and signal["recognizable"] is (limit > .30), "GENERATOR_PROBE")
    if record["status"] == "FAILED":
        check(record.get("fault"), "UNEXPLAINED_FAILURE")
        return record
    check(record["status"] in ("DETECTED", "NOT_DETECTED"), "RUN_FAILURE_NOT_INFERENCE")
    confirmation = record.get("confirmation", {})
    if confirmation:
        check(record["selectedHash"] in ledger["policies"], "NOT_IN_CANDIDATE_LEDGER")
    if confirmation.get("status") == "COMPLETED":
        checks = ["pairedLcbVsNull", "pairedLcbVsI00"]
        if "previousHoldout" in confirmation:
            checks.append("pairedLcbVsPrevious")
        approved = all((confirmation.get(k) or 0) > 0 for k in checks)
        check(confirmation["verified"] is approved and confirmation["confirmationOutsideEvolution"] is True,
              "CONFIRMATION_ABI")
    else:
        check(confirmation.get("verified", False) is False, "CONFIRMATION_MISSING")
    confirmed = confirmation.get("verified", False)
    if not confirmed:
        check("futureScore" not in record and "certificateGates" not in record, "UNCONFIRMED_FUTURE")
    success = confirmed and valid_gate_set(record)
    check(success == (record["status"] == "DETECTED"), "WRONG_DETECTION")
    return record


def audit_stages(rows, item):
    n = len(rows)
    faults = sum(r["status"] == "FAILED" for r in rows)
    check(n == item["attempted"] == item["required"] == 20 and item["faults"] == faults, "SHORT_ARM")
    counts = dict(signalReadable=sum(r["generatorCheck"]["recognizable"] for r in rows),
                  confirmation=sum(r.get("confirmation", {}).get("verified", False) for r in rows),
                  allOriginalGates=sum(r["status"] == "DETECTED" for r in rows))
    for label, k in counts.items():
        stage = item[label]
        check(stage["passed"] == k and stage["observed"] == n and close(stage["rate"], k/n)
              and (stage["lower95"] is stage["upper95"] is None if faults
                   else close(stage["lower95"], lower(k, n)) and close(stage["upper95"], upper(k, n))),
              "STAGE_OR_INTERVAL:" + label)
    why = Counter()
    for r in rows:
        why.update(r.get("certificateFailures", [r["reason"]] if "reason" in r else []))
    check(why == item["rejectionCounts"], "REJECTION_BREAKDOWN")
    return dict(arm=item["arm"], n=n, faults=faults, **counts, rejected=dict(why),
                confirmationReasons=dict(Counter(r.get("confirmation", {}).get("reason", "MISSING") for r in rows)),
                proposed=sum(r["candidates"] for r in rows), searchEvents=sum(r["searchEvents"] for r in rows))

def check_protocol(p, tier):
    # Pin the complete protocol, including all 21 factory generators, the null
    # controls, certificate thresholds and the future-window stopping rule.
    # The generated training code identity is specific to the compiled source.
    fixed = copy.deepcopy(p)
    check(fixed["design"].pop("targetTier") == tier and
          re.fullmatch("[0-9a-f]{64}", fixed.pop("semantics")), "WRONG_DESIGN")
    fixed.pop("arms")
    fixed.pop("signalStrength")
    expected = "a245401a4cb2da0f162c08cb2e9aade2e1460b1fce5811f2555726c3ab6d486c"
    check(sha(json.dumps(fixed, sort_keys=True, separators=(",", ":")).encode()) == expected,
          "PROTOCOL_CONTRACT_DRIFT")


def audit_reader(get, source, tier, seen, randomizers):
    check(tier in TIERS, "TIER")
    reg_raw = get("registration.json")
    reg, summary = parse(reg_raw), parse(get("summary.json"))
    p, protocol_hash = section(reg_raw, "protocol")
    arms = ARMS if tier == 0 else ("SIGNAL",)
    doc = p["design"]
    check(reg["sourceCommit"] == summary["sourceCommit"] == source
          and reg["protocolHash"] == summary["protocolHash"] == protocol_hash
          and reg["scope"] == summary["scope"] == SCOPE and summary["version"] == p["version"] == PROGRAM
          and p == summary["protocol"] == reg["protocol"] and tuple(p["arms"]) == arms
          and doc["version"] == VERSION and doc["targetTier"] == tier and doc["closedFamilySize"] == 180
          and doc["predeclaredTargetTiers"] == [34, 37, 40] and doc["domains"] == ["DATA", "SEARCH"]
          and p["warmRows"] == 3000 and p["futureRows"] == 6000 and p["generations"] == 3
          and p["replicatesPerArm"] == 20 and p["seedBase"] == 710000 and p["signalPosition"] == 3
          and close(p["signalStrength"], strength(tier)) and p["recursiveNullControl"] is True
          and close(p["farUpper95Budget"], .15) and close(p["powerLower95Floor"], .70)
          and reg["preflight"] == summary["designSensitivity"]
          and reg["naturalQualityEligible"] is reg["productionWritable"] is False
          and p["realPermission"] is summary["realPermission"] is False
          and summary["naturalQuality"] == "NOT_PROVEN_SYNTHETIC_ONLY", "PROTOCOL_SOURCE_OR_SCOPE")
    check_protocol(p, tier)
    preflight(reg["preflight"], tier)
    roster = [(a, s) for a in arms for s in range(710000, 710020)]
    trials = summary["trialResults"]
    check(summary["distinctRandomizationUnits"] is True
          and summary["plannedTrials"] == summary["completedTrials"] == len(trials) == len(roster)
          and [(x["arm"], x["seed"]) for x in trials] == roster, "ROSTER_OR_DENOMINATOR")
    evidence = {}
    for item in trials:
        key = f'{item["arm"]}-{item["seed"]}.json'
        data = get("trials/" + key)
        verify_row(data, item, reg, tier, seen, randomizers)
        evidence[key] = sha(data)
    check([r["arm"] for r in summary["detectionStages"]] == list(arms), "ARM_BREAKDOWN")
    stages = [audit_stages([r for r in trials if r["arm"] == d["arm"]], d) for d in summary["detectionStages"]]
    failures = [dict(arm=t["arm"], slot=t["seed"], fault=t["fault"]) for t in trials if t["status"] == "FAILED"]
    check(len(failures) == summary["failedTrials"], "FAILURE_COUNT")
    alarms = sum(t["status"] == "DETECTED" for t in trials if t["arm"] in NULLS)
    detected = sum(t["status"] == "DETECTED" for t in trials if t["arm"] == "SIGNAL")
    far = None if tier or failures else upper(alarms, 60)
    power = None if failures else lower(detected, 20)
    for name, limit in (("falseAlarmUpper95", far), ("signalPowerLower95", power)):
        check(summary[name] is None if limit is None else close(summary[name], limit), "INFERENCE_" + name)
    qualifies = far is not None and far <= .15 and power >= .70
    check(summary["meetsRegisteredExperiment"] is qualifies and
          summary["status"] == ("FAULTED" if failures else "COMPLETE_MEASURED_REQUIRES_REGISTERED_POWER_ASSESSMENT"),
          "DECISION")
    return dict(tier=tier, semantics=p["semantics"], registration=sha(reg_raw), experiment=protocol_hash, stages=stages, failed=failures,
                falseAlarmUpper95=far, signalPowerLower95=power, meetsPrimary=qualifies, originals=evidence)


def audit(root, source):
    check(re.fullmatch("[0-9a-f]{40}", source), "SOURCE_COMMIT_REQUIRED")
    seen, randomizers = set(), set()
    results = []
    for tier in TIERS:
        folder = root / str(tier)
        check(not folder.is_symlink(), "REDIRECTED_TIER")
        r = audit_reader(lambda name: (folder / name).read_bytes(), source, tier, seen, randomizers)
        files = list((folder / "trials").iterdir())
        check(all(x.is_file() and not x.is_symlink() for x in files)
              and {x.name for x in files} == set(r["originals"]), "ORIGINAL_SET_CHANGED")
        results.append(r)
    check(len({r["semantics"] for r in results}) == 1, "CROSS_TIER_TRAINING_CODE")
    check(len(seen) == 180 and len(randomizers) == 360, "UNITS")
    return dict(scope=SCOPE, sourceCommit=source, uniqueDraws=len(seen), uniqueSeeds=len(randomizers),
                dataIntegrity="REPRODUCED_INPUTS_PROBES_AND_RECEIPT_ARITHMETIC",
                cleanRun=not any(r["failed"] for r in results), primaryPassed=results[0]["meetsPrimary"],
                realPermission=False, naturalQuality="NOT_PROVEN", results=results)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("source")
    args = parser.parse_args()
    print(json.dumps(audit(args.folder, args.source), indent=2, sort_keys=True, allow_nan=False))
