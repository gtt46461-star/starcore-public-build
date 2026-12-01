#!/usr/bin/env python3
"""Recheck the distributed plan, host tests and the exact 211 and 220 reports offline."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile

PLAN = Path(__file__).resolve().parents[1]
ARCHIVE211 = "STARCORE_R34_4_211_Delivery/complete_plan/evidence/ORIGINAL_DIAGNOSTIC_211.zip"
REPORT211 = "e0e3ffdb5a58a33175d6ee305d788bfaea3bd6186495c1828a0e1edddb6112b0"
REPORT220 = "adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf"


def check(condition, message):
    if not condition:
        raise ValueError(message)


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"))


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def run(script, *args):
    print("RUN", script.name, file=sys.stderr, flush=True)
    result = subprocess.run(
        [sys.executable, "-B", str(script), *map(str, args)],
        cwd=PLAN, check=False, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if result.returncode:
        sys.stderr.write(result.stdout)
        raise RuntimeError(f"{script.name} exited with {result.returncode}")
    return result.stdout


def checked_file(root, name):
    path = (root / name).resolve()
    check(not Path(name).is_absolute() and path.is_relative_to(root) and path.is_file(),
          f"missing or invalid manifest path {name}")
    return path


def verify_seal():
    rows = read_json(PLAN / "MANIFEST.json")["files"]
    entries = {row["path"]: row["sha256"] for row in rows}
    check(len(entries) == len(rows), "duplicate plan entry")
    entries["MANIFEST.json"] = digest(PLAN / "MANIFEST.json")
    listed = {}
    for line in (PLAN / "MANIFEST.sha256").read_text(encoding="utf-8").splitlines():
        expected, name = line.split("  ", 1)
        check(name not in listed, f"duplicate SHA line {name}")
        listed[name] = expected
    check(listed == entries, "the plan manifest and checksum list differ")
    for name, expected in listed.items():
        check(digest(checked_file(PLAN, name)) == expected, f"plan hash mismatch {name}")
    return len(rows)


def verify_old_inputs(temporary, rev2):
    package = PLAN.parents[1] / "packages/STARCORE_R34_4_211_20261128"
    archive = temporary / "legacy-package.zip"
    run(package / "restore_package.py", "--output", archive)
    expected_legacy_seal = read_json(PLAN / "EXECUTION_POLICY.json")["basePlanSha256"]
    check(digest(rev2 / "MANIFEST.json") == expected_legacy_seal, "REV2 manifest pin mismatch")
    with zipfile.ZipFile(archive) as original:
        check(sum(i.filename == ARCHIVE211 for i in original.infolist()) == 1, "211 report missing or duplicated")
        info = original.getinfo(ARCHIVE211)
        check(info.file_size == 19_471_817, "211 byte count changed")
        with original.open(info) as member:
            check(hashlib.file_digest(member, "sha256").hexdigest() == REPORT211, "211 report changed")
    rows = read_json(rev2 / "MANIFEST.json")["files"]
    for row in rows:
        if row["path"] == "evidence/ORIGINAL_DIAGNOSTIC_211.zip":
            check(row["sha256"] == REPORT211 and row["bytes"] == info.file_size, "211 manifest identity changed")
            continue
        path = checked_file(rev2, row["path"])
        check(path.stat().st_size == row["bytes"] and digest(path) == row["sha256"],
              f"REV2 member changed {row['path']}")
    return len(rows)


def main():
    rev2 = PLAN.parent / "STARCORE_R34_4_REPAIR_20261128_COMPLETE"
    with tempfile.TemporaryDirectory(prefix="starcore-offline-") as directory:
        temporary = Path(directory)
        count = verify_seal()
        verified = json.loads(run(PLAN / "tools/verify_plan.py"))
        check(verified["status"] == "PASS", "plan verification did not pass")
        scripts = sorted((PLAN / "validation").glob("test_*.py"))
        expected = {"test_batch_guard.py", "test_registry_candidate.py", "test_b01_report_semantics.py",
                    "test_report_comparison.py"}
        check(expected.issubset({path.name for path in scripts}), "required host test missing")
        for script in scripts:
            run(script)
        legacy_count = verify_old_inputs(temporary, rev2)
        report = temporary / "report220.zip"
        run(PLAN / "tools/restore_report.py", "--output", report)
        check(report.stat().st_size == 19_650_830 and digest(report) == REPORT220, "220 report changed")
        audit = temporary / "220-audit.json"
        run(PLAN / "tools/audit_report.py", report, "--check-registry",
            rev2 / "coverage/CHECK_RESPONSIBILITY.json", "--output", audit)
        facts = read_json(audit)
        check(facts["verifiedRawMembers"] == 56 and facts["checkExecution"] == {"EXECUTED": 95, "READ_ERROR": 1}
              and len(facts["metrics"]) == 44 and facts["outerSha256"] == REPORT220, "unexpected 220 evidence")
        family = json.loads(run(PLAN / "tools/audit_220_family_pipeline.py", report))
        check(family == read_json(PLAN / "audit/FAMILY_PIPELINE_220.json"), "220 family trace differs")
        self_comparison = temporary / "220-comparison.json"
        run(PLAN / "tools/compare_user_report.py", "--report", report, "--delivery",
            PLAN / "audit/baseline220/DELIVERY.json", "--output", self_comparison)
        comparison = read_json(self_comparison)
        check(comparison["scope"] == "SAME_REPORT" and len(comparison["checks"]) == 96
              and len(comparison["metrics"]) == 44
              and all(row["changed"] is False for row in comparison["checks"] + comparison["metrics"]),
              "the same 220 report produced a false change")
    print(json.dumps({"status": "PASS", "scope": "OFFLINE_PLAN_HOST_AND_REPORTS",
                      "planMembers": count, "legacyManifestMembers": legacy_count,
                      "hostTestPrograms": [s.name for s in scripts], "restored211Sha256": REPORT211,
                      "restored220Sha256": REPORT220, "verified220Payloads": 56, "reproducedFamilies": len(family["families"]),
                      "selfComparison": comparison["scope"],
                      "androidExecuted": False}, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
