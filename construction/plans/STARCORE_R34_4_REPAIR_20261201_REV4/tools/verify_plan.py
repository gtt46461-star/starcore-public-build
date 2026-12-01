#!/usr/bin/env python3
"""Verify the frozen revision-4 materials; never certify product acceptance."""
import hashlib
import json
from pathlib import Path
import re
from collections import Counter
from batch_guard import policy, need, digest


def read(path):
    return json.loads(Path(path).read_text())


def verify(plan):
    plan = Path(plan).resolve()
    p, seal = policy(plan)
    sealed = {row["path"] for row in read(plan / "MANIFEST.json")["files"]}
    actual = {f.relative_to(plan).as_posix() for f in plan.rglob("*") if f.is_file()
              and f.name not in {"MANIFEST.json", "MANIFEST.sha256"} and "__pycache__" not in f.parts}
    need(sealed == actual, "UNSEALED_OR_MISSING_PLAN_FILES")
    need(p["requireExecutionBinding"] is True, "EXECUTION_BINDING_MUST_BE_REQUIRED")
    original = read(plan.parent / "STARCORE_R34_4_REPAIR_20261128_COMPLETE/ISSUES.json")["issues"]
    current = read(plan / "ISSUES.json")["issues"]
    need({r["id"]: r["batch"] for r in original} == {r["id"]: r["batch"] for r in current}, "CARD_OWNERSHIP_CHANGED")
    need(len(current) == 46 and all(r["originContract"] and r["revision3"] and r["sourceFiles"] for r in current),
         "INCOMPLETE_46_CARD_DETAILS")
    controls = read(plan / "EXECUTION_CONTROLS.json")
    ids = {r["id"] for r in controls["controls"]}
    need(controls["count"] == len(ids) == 8, "CONTROL_COUNT")
    for batch in p["batches"]:
        need(set(batch["issueIds"]) == {r["id"] for r in current if r["batch"] == batch["id"]}, "BATCH_CARD_SET")
        need(set(batch["controlIds"]).issubset(ids) and batch["allowedFiles"], "BATCH_SCOPE_MISSING")
        need((plan / "batches" / (batch["id"] + ".md")).is_file(), "BATCH_DOCUMENT_MISSING")
    additions = read(plan / "REPORT_220_ADDITIONS.json")["subissues"]
    need(len(additions) == 1 and additions[0]["final_id"] == "R344-043-S01" and
         additions[0]["owning_batch"] == "B09", "NEW_REPORT_FINDING_LOST")
    need(all(set(names) <= set(p["batches"][9]["requiredOriginalsPerCase"]["R344-043"][pol])
             for pol, names in additions[0]["required_originals"].items()),
         "NEW_REPORT_FINDING_NOT_ENFORCED")
    registry = read(plan.parent / "STARCORE_R34_4_REPAIR_20261128_COMPLETE/coverage/CHECK_RESPONSIBILITY.json")
    receipt = read(plan / "audit/report220/R31_SEMANTIC_RECEIPT.json")
    coverage = read(plan / "audit/REPORT_220_COVERAGE.json")
    expected = {r["check_id"] for r in registry}
    need(len(expected) == 96 and expected == set(receipt["checks"]) == {r["check_id"] for r in coverage["checks"]},
         "EXACT_96_CHECK_COVERAGE")
    need(Counter(r["execution_state"] for r in receipt["checks"].values()) == {"EXECUTED": 95, "READ_ERROR": 1},
         "REPORT_COUNTS_CHANGED")
    metric_registry = read(plan.parent / "STARCORE_R34_4_REPAIR_20261128_COMPLETE/coverage/METRIC_RESPONSIBILITY.json")
    metric_ids = {r["metric_id"] for r in metric_registry}
    need(len(metric_ids) == 44 and {r["id"] for r in coverage["metrics"]} == metric_ids,
         "44_METRIC_COVERAGE")
    verified = read(plan / "audit/REPORT_220_VERIFIED.json")
    need(verified["outerSha256"] == coverage["outerSha256"] == p["report220Sha256"], "REPORT_COVERAGE_SOURCE")
    need(len(coverage["checks"]) == len(verified["checksById"]) == 96 and
         len(coverage["metrics"]) == len(verified["metrics"]) == 44, "DUPLICATE_COVERAGE_ROWS")
    for row in coverage["checks"]:
        key = row["check_id"]
        state = receipt["checks"][key]
        need(row["current220Execution"] == verified["checksById"][key]["execution"] == state["execution_state"] and
             row["current220Outcome"] == verified["checksById"][key]["outcome"] == state["domain_outcome"],
             "CHECK_SOURCE_DIFFERS:" + key)
    family = read(plan / "audit/FAMILY_PIPELINE_220.json")
    for position, (row, measurement) in enumerate(zip(coverage["metrics"], verified["metrics"])):
        key = row["id"]
        need(key == measurement["id"] and row["evidenceRef"] == "R30_REPORT.json#/metricResults/" + str(position)
             and row["status"] == measurement["status"] == family["metrics"][key]["status"]
             and row["r31Evaluation"] == measurement["r31Evaluation"]
             and row["r31Evaluation"]["status"] == family["metrics"][key]["r31EvaluationStatus"],
             "METRIC_SOURCE_DIFFERS:" + key)
    for name, field in (("metricStatusCounts", "status"), ("r31EvaluationStatusCounts", "r31EvaluationStatus")):
        need(coverage[name] == dict(Counter(row[field] for row in family["metrics"].values())), "METRIC_COUNTS:" + name)
    changes = read(plan / "audit/REV4_CARD_CHANGES.json")["items"]
    cards = {row["id"]: row for row in current}
    need(len(changes) == len({r["issue"] for r in changes}) == 13, "REV4_CHANGE_MAP")
    combined = (plan / "CONSTRUCTION_PLAN.md").read_text()
    for batch in p["batches"]:
        page = (plan / "batches" / (batch["id"] + ".md")).read_text()
        need(page.strip().replace("](../", "](") in combined, "BOUND_VOLUME_DIVERGED:" + batch["id"])
        tail = page.split("## 本批精确文件白名单")[1]
        need(re.findall(r"^- `([^`]+)`$", tail, re.M) == batch["allowedFiles"], "BATCH_SCOPE_DIVERGED:" + batch["id"])
    for item in changes:
        key, bid = item["issue"], item["batch"]
        card = cards[key]
        batch = p["batches"][int(bid[1:])]
        req = batch["requiredOriginalsPerCase"][key]
        need(card["batch"] == bid and card["revision4"]["changes"] == item["details"] and
             item["policyOriginals"] == req and all(req[part] for part in ("positive", "negative")),
             "REV4_CARD_CONTRACT:" + key)
        page = (plan / "batches" / (bid + ".md")).read_text()
        need(card["revision4"]["detailMarkdown"] in page and
             all(name in page for names in req.values() for name in names), "CARD_NOT_PRINTED:" + key)
    anchors = read(plan / "SOURCE_ANCHORS_222.json")
    files = {row["path"]: row for row in anchors["files"]}
    need(anchors["count"] == len(files) == len(anchors["files"]) and
         anchors["sourceCommit"] == p["sourceReviewed"], "SOURCE_ANCHOR_SET")
    for batch in p["batches"]:
        for path in batch["allowedFiles"]:
            need(path in files and batch["id"] in files[path]["batches"], "MISSING_SOURCE_OWNER:" + path)
    for path in read(plan / "audit/SOURCE_ANCHOR_CORRECTIONS.json")["previouslyMisclassified"]:
        need(files[path]["existsInReviewedSource"] and len(files[path]["gitBlob"]) == 40 and
             len(files[path]["sha256"]) == 64, "SOURCE_TRACKING_CORRECTION_LOST:" + path)
    slices = read(plan / "candidates/existing_branches/manifest.json")
    for row in slices["production_slices"] + slices["test_reference_patches"]:
        need(digest((plan / "candidates/existing_branches" / row["patch"]).read_bytes()) == row["patch_sha256"],
             "CANDIDATE_PATCH_CHANGED:" + row["patch"])
    need(len(slices["production_slices"]) == 29 and len(slices["test_reference_patches"]) == 15,
         "CANDIDATE_COUNTS")
    candidate = read(plan / "candidates/B01_CHECK_IDENTITIES.json")
    need(digest((plan / "candidates/B01_CHECK_IDENTITIES.patch").read_bytes()) == candidate["patchSha256"],
         "B01_CANDIDATE_CHANGED")
    results = read(plan / "validation/test_batch_guard_results.json")
    other = read(plan / "validation/test_registry_candidate_results.json")
    need(results["successful"] and other["successful"] and
         results["guardSha256"] == digest((plan / "tools/batch_guard.py").read_bytes()), "GUARD_TEST_IDENTITY")
    failures = []
    for doc in plan.rglob("*.md"):
        for target in re.findall(r"\]\(([^)]+)\)", doc.read_text()):
            if re.match(r"(?:https?://|sandbox:|#)", target):
                continue
            target = target.split("#", 1)[0]
            if target and not (doc.parent / target).exists():
                failures.append({"from": str(doc.relative_to(plan)), "target": target})
    need(not failures, "BROKEN_LOCAL_LINKS:" + json.dumps(failures, ensure_ascii=False))
    return {"status": "PASS", "scope": "PLAN_AND_HOST_TOOL_VERIFICATION_NOT_APPLICATION_ACCEPTANCE",
            "policySha256": seal, "originalCards": 46, "additionalSubissues": 1,
            "executionControls": 8, "batches": 12, "checks": 96, "metrics": 44,
            "productionCandidateSlices": 29, "testReferencePatches": 15,
            "amendedCards": len(changes), "sourcePaths": len(files),
            "guardTests": results["testsRun"], "registryCandidateTests": other["testsRun"],
            "androidExecutedThisRevision": False, "applicationCompleted": False}


if __name__ == "__main__":
    print(json.dumps(verify(Path(__file__).resolve().parents[1]), ensure_ascii=False, indent=2))
