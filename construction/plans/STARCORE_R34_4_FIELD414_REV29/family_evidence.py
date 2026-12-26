#!/usr/bin/env python3
"""414 report only. Read a pinned ZIP without extracting it. Emit aggregate diagnostics."""
import argparse
from collections import Counter
from hashlib import file_digest, sha256
import json
from zipfile import ZipFile

ZIP_SHA = "a6800c0bb8ec40815801bc364f5182e8aacac5c66918952a488eb50ace44fe59"

def check(ok, what):
    if not ok:
        raise ValueError(what)

def keyed(rows, field="target_issue"):
    result = {x[field]: x for x in rows}
    check(len(result) == len(rows), "nonunique " + field)
    return result

def registry(rows, epoch):
    result = {}
    for k in ["all"] + sorted({x["kind"] for x in rows}):
        g = [x for x in rows if k == "all" or x["kind"] == k]
        recent = [x for x in g if (x["lastRecordedRunAt"] or 0) >= epoch]
        result[k] = dict(registered=len(g), last_record_at_or_after_start=len(recent),
                         produced_and_recent=sum(x["produced"] is True for x in recent))
        for f in ["executable", "runtimeObserved", "produced", "consumed", "effective"]:
            result[k][f] = {s: sum(x[f] is b for x in g)
                            for s, b in [("yes",True),("no",False),("unknown",None)]}
    return result

def read_kinds(obj):
    if not isinstance(obj, list):
        return
    if len(obj) == 2 and obj[0] == "kind" and obj[1][0] == "str":
        yield obj[1][1]
    for item in obj:
        yield from read_kinds(item)

def identities(metrics, index, abi):
    defs = keyed(metrics("LOSSLESS_IDENTITY"), "policy_hash")
    policy = keyed(metrics("POLICY_IDENTITY"), "policy_hash")
    training = keyed(metrics("TRAINING"), "policy_hash")
    check(policy.keys() == training.keys() <= defs.keys(), "training identity mismatch")
    check(len(defs) == index[0]["rows"] == len(index)-1, "index count")
    check({h:x["numerical_abi"] for h,x in defs.items()} ==
          {x["policyHash"]:x["numericalAbi"] for x in index[1:]}, "index mismatch")
    kinds = {}
    for h, x in defs.items():
        body = x["canonical_policy"]
        check(h == sha256(body.encode("utf-8")).hexdigest(), "canonical mismatch")
        kind, = read_kinds(json.loads(body))
        kinds[h] = kind
    roots = {h for h,x in policy.items() if not x["parent"]}
    parents = {h:x["parent"] for h,x in policy.items() if x["parent"]}
    check(set(parents.values()) <= roots, "expected one generation")
    matches = [h for h,x in defs.items() if x["numerical_abi"] == abi]
    def profile(h):
        return dict(kind=kinds[h], operation=policy[h]["operation"],
                    **{k:training[h][k] for k in ("dev_n","dev_k","val_n","val_k","status","cursor")})
    return dict(index_body_included=index[0]["canonicalBodiesIncluded"],
                index_validation=index[0]["canonicalByteValidation"], matched_definition_hashes=len(defs),
                distinct_kinds=len(set(kinds.values())), training_identities=len(training),
                registered_roots=sum(policy[h]["operation"] == "REGISTERED_SEED" for h in roots),
                roots=len(roots), first_generation_edges=len(parents),
                distinct_parents=len(set(parents.values())), deeper_edges=0,
                rule_hash_matches=[profile(h) for h in matches],
                validation_nonzero=sum(x["val_n"]>0 for x in training.values()),
                dev_parent_pairs=sum(training[h]["dev_n"]>0 and training[p]["dev_n"]>0
                                     for h,p in parents.items()),
                development_nonzero=[profile(h) for h in sorted(training) if training[h]["dev_n"]]), defs.keys()-training.keys(), set(defs)

def experts(rows, additional, defs):
    members, scales, experiments = [], {}, []
    for x in rows:
        if x["expert_id"] == "E02":
            y = json.loads(x["receipt_json"])["result"]
            teacher = dict(binding=y["originalBinding"]["scope"], availability=y["probe"]["availability"],
                           natural=y["probe"]["naturalQualification"],
                           repeat_equal=y["sameInputOriginalVmRepeatEqual"],
                           frozen=y["oldFrozenNaturalRecords"])
        if not x["result_json"]:
            continue
        p = json.loads(x["result_json"])
        members.extend(p["members"])
        experiments.append(p)
        for horizon in p["scaleAvailability"]:
            a = [m["pastOnlySupportedPredictions"] for m in horizon["members"]
                 if m["implementationDeclaresScale"] is True]
            if a:
                scales.setdefault(x["expert_id"], {})[horizon["scale"]] = a
    hashes = {x["policyHash"] for x in members}
    check(additional <= hashes <= defs, "expert member identity mismatch")
    return dict(teacher_E02=teacher, results=len(experiments), members=len(members),
                member_definitions=len(hashes), member_definitions_outside_training=len(additional),
                statuses=Counter(x["status"] for x in rows),
                samples_sum=sum(p["samples"] for p in experiments),
                min_samples=min(p["samples"] for p in experiments),
                max_samples=max(p["samples"] for p in experiments),
                expected_per_experiment=sorted({p["expectedSamples"] for p in experiments}),
                novel_samples_sum=sum(p["behaviorNovelSamples"] for p in experiments),
                actions=sum(m["actions"] for m in members),
                undefined_rate_members=sum(m["rate"] is None for m in members),
                accepted=sum(p["completeExpertAcceptance"] is True for p in experiments),
                certified=sum(p["qualityCertificate"] is True for p in experiments),
                declared_scale_past_support_by_member=scales)

def matrices(rows):
    retained = [x for x in rows if x["retainedSnapshotPresent"]]
    return dict(static_binding_records=sum(x["bindingsVerified"] is True for x in rows),
                retained_rows=sum(x["retainedSnapshotCount"] for x in retained),
                last_produced_issue_by_object=Counter(x["lastProducedIssue"] for x in retained),
                by_evidence=Counter(x["evidenceState"] for x in rows),
                unconfirmed_receipt_status=Counter((x["historicalOrUnprovenReceiptR24"] or {}).get(
                    "status", "NO_RECEIPT") for x in rows),
                unconfirmed_receipt_blockers=Counter(
                    x["historicalOrUnprovenReceiptR24"]["reason"] for x in rows
                    if (x["historicalOrUnprovenReceiptR24"] or {}).get("reason")))

def shadows(table):
    O = keyed(table("v57_shadow_observation_r35"))
    S = keyed(table("v57_settlement_task_r36"))
    C = keyed(table("v57_draw_canonical_r811"))
    D = keyed(table("draws"), "issue")
    report = {}
    for version in ("R34-B12-2026-11-24-577311122", "R34.2-B12-2026-12-23-577311414"):
        keys = sorted(k for k,o in O.items() if o["runtime_version"] == version)
        settled = [k for k in keys if O[k]["settled"] == "1"]
        counts = Counter()
        hits = []
        for k in settled:
            x = O[k]
            vals = {int(x["n"+str(i)]) for i in range(1,4)}
            check(len(vals) == 3 and vals <= set(range(1,11)), "invalid K3")
            label = int(int(x["actual_number"]) in vals)
            counts["label_consistent"] += int(x["hit_label"]) == label
            counts["task_canonical_hash_match"] += bool(S[k]["draw_hash"]) and S[k]["draw_hash"] == C[k]["canonical_draw_hash"]
            counts["hot_draw"] += k in D
            counts["hot_draw_actual_match"] += k in D and D[k]["n"+x["position"]] == x["actual_number"]
            counts["model_not_proven"] += x["reject_code"] == "MODEL_NOT_PROVEN"
            counts["p_minus_one"] += float(x["selected_hit_p"]) == -1.0
            if 0 < int(x["commit_at"]) <= int(x["deadline_at"])-5000:
                counts["five_second_rows"] += 1
                counts["five_second_hits"] += label
            hits.append(label)
        n = len(hits)//2
        report[version] = dict(rows=len(keys), settled=len(settled), hits=sum(hits),
                               first_half_n=n, first_half_hits=sum(hits[:n]),
                               second_half_n=len(hits)-n, second_half_hits=sum(hits[n:]), **counts)
    return report

def analyze(path):
    with open(path,"rb") as f:
        check(file_digest(f, "sha256").hexdigest() == ZIP_SHA, "expected original 414 ZIP")
        with ZipFile(f) as z:
            d, r, report = [json.loads(z.read(n+".json")) for n in
                            ("DIAGNOSTIC_SCOPE","R30_REPORT","R26_REPORT")]
            index = [json.loads(line) for line in z.open("R26_POLICY_IDENTITIES.jsonl")]
    manifest = r["snapshotWatermark"]["sourceManifest"]
    check(d["snapshotSha256"] == manifest["snapshotSha256"] == report["snapshotHash"] ==
          index[0]["snapshotSha256"], "mixed snapshots")
    sec = keyed(report["sections"], "sectionId")
    tables = keyed(d["recentEvidence"], "table")
    def table(name):
        x = tables[name]
        check(x["complete"] and len(x["rows"]) == x["totalRows"], name)
        return x["rows"]
    def metrics(name):
        x = sec[name]
        check(not x["truncated"] and len(x["metrics"]) == x["availableRows"], name)
        return x["metrics"]
    epoch = int(keyed(table("v57_runtime_epoch_r925"),"epoch_id")["release-577311414"]["started_at"])
    cap = sec["R29_12_ACCEPTANCE_GAPS"]
    ids, additional, defs = identities(metrics,index,manifest["generatedRuleSha256"])
    training = cap["tenPositionTrainingR30"]
    capacity = r["lifecycleEvidenceR31"]["atomNetPublicationCapacityR33"]["value"]
    atoms = cap["atomContributionsR30"]["rows"]
    check(all(x["componentType"]=="MOLECULE" and x["periods"]==x["pairedComparisons"] for x in atoms), "pairing")
    evidence = sec["R27_02_EVOLUTION_TRUTH"]
    fault = sec["FAILURES"]
    return dict(zip_sha256=ZIP_SHA, scope="414 retained diagnostics only",
                capability=registry(cap["capabilityRegistryR30"]["rows"],epoch), identity=ids,
                experts=experts(metrics("EXPERTS"),additional,defs),
                matrices=matrices(cap["matrixTraceabilityR30"]["rows"]),
                evolution=metrics("EVOLUTION")[0],
                evolution_truth={k:evidence[k] for k in ("sevenCounters","verifiedGenerations")},
                ten_position={k:training[k] for k in (
                    "phase","displayPhase","materializedSamples","materializationRequiredSamples",
                    "samplesPerEligiblePeriod","formalHoldoutDatasetSampleCount","trainingSamplesProcessed",
                    "primaryTrainingSamplesCommitted","independentTrainingCalendarIssues","onlineSamples",
                    "legacyTrainedThroughIsInputBoundary","weightsTrainedThrough","trainingMs",
                    "materializeMs","consumable","publicationReady")},
                hot_samples=keyed(d["tables"],"table")["r30_atomnet_sample"]["rows"],
                capacity={k:capacity[k] for k in ("coldSampleArchiveRows","coldSampleArchiveSegments",
                                                "publishedPublicationRows","publishedModelRows")},
                molecules=dict(source=cap["atomContributionsR30"]["source"], rows=len(atoms),
                               by_periods=Counter(x["periods"] for x in atoms),
                               by_state=Counter(x["legacyState"] for x in atoms),
                               positive=sum(x["meanBrierGain"]>0 for x in atoms),
                               best_gain=max(x["meanBrierGain"] for x in atoms),
                               positive_lower=sum(x["lower95OneSided"]>0 for x in atoms),
                               best_lower=max(x["lower95OneSided"] for x in atoms)),
                failures=dict(available=fault["availableRows"], omitted=fault["omittedRows"],
                              exported=Counter(x["task_id"] for x in fault["metrics"]),
                              exported_since_start=Counter(x["task_id"] for x in fault["metrics"]
                                                           if x["recorded_at"] >= epoch)),
                shadows=shadows(table))

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("zip")
    print(json.dumps(analyze(parser.parse_args().zip), ensure_ascii=False, indent=2, sort_keys=True))
