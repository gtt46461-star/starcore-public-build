#!/usr/bin/env python3
"""Verify the frozen revision-3 materials; never certify product acceptance."""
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
    need(p["batches"][9]["requiredOriginalsPerCase"]["R344-043"] == additions[0]["required_originals"],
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
            "guardTests": results["testsRun"], "registryCandidateTests": other["testsRun"],
            "androidExecutedThisRevision": False, "applicationCompleted": False}


if __name__ == "__main__":
    print(json.dumps(verify(Path(__file__).resolve().parents[1]), ensure_ascii=False, indent=2))
