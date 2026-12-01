#!/usr/bin/env python3
"""FIXTURE_ONLY: fault injection for the execution ledger, not Android acceptance.

Uses real temporary Git commits, a sealed synthetic policy, a real ZIP of
synthetic originals, and the actual guard. Android inspection and the existing
large publication verifier are boundary mocks except explicit subprocess tests.
No application source, real plan, real ledger, release, or network is changed.
"""
import argparse
import contextlib
import copy
import datetime as dt
import hashlib
import importlib.util
import io
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest import mock
import zipfile

sys.dont_write_bytecode = True
SCOPE = "FIXTURE_ONLY_HOST_GUARD_REGRESSION_NOT_ANDROID_OR_PRODUCT_ACCEPTANCE"
BASE = Path(__file__).resolve().parent
DEFAULT_GUARD = BASE.parent / "tools/batch_guard.py"
ARGS = None
guard = None


def raw_json(value):
    return (json.dumps(value, sort_keys=True, indent=2) + "\n").encode()


def sha(data):
    return hashlib.sha256(data).hexdigest()


def write(path, value):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(raw_json(value))


class Fixture:
    """All identities and APK-like bytes below are intentionally synthetic."""
    def __init__(self):
        self.temp = tempfile.TemporaryDirectory(prefix="FIXTURE_ONLY_r344_guard_")
        self.root = Path(self.temp.name)
        self.repo = self.root / "source"
        self.plan = self.root / "plans/REV3_FIXTURE_ONLY"
        self.evidence = self.root / "evidence"
        self.ledger_path = self.root / "state/ledger.json"
        self.sdk = self.root / "FIXTURE_ONLY_sdk"
        for path in (self.repo, self.plan, self.evidence, self.sdk):
            path.mkdir(parents=True)
        self.git("init", "-q")
        self.git("config", "user.name", "FIXTURE_ONLY")
        self.git("config", "user.email", "fixture-only@example.invalid")
        self.git("config", "core.hooksPath", "/dev/null")
        self.release = {
            "fixtureOnly": True, "applicationId": "com.example.r344_fixture_only",
            "versionCode": 100, "versionName": "FIXTURE_ONLY_100",
            "databaseName": "FIXTURE_ONLY.db", "schema": {"userVersion": 36},
            "runtimeContract": {"decisionOwner": "FIXTURE_ONLY_OWNER"},
        }
        write(self.repo / "release/release_manifest.json", self.release)
        (self.repo / "app").mkdir()
        (self.repo / "app/report.py").write_text("# FIXTURE_ONLY baseline\n")
        (self.repo / "app/preserved.py").write_text("# FIXTURE_ONLY must be preserved\n")
        verifier = self.repo / "tools/r342/release_delivery.py"
        verifier.parent.mkdir(parents=True)
        verifier.write_text("import sys\nprint('FIXTURE_ONLY_REAL_CHILD_PROCESS_REJECTED')\nsys.exit(7)\n")
        self.commit("FIXTURE_ONLY baseline")
        self.baseline = self.git("rev-parse", "HEAD")
        (self.repo / "app/report.py").write_text("# FIXTURE_ONLY preserved reviewed B01 changes\n")
        self.commit("FIXTURE_ONLY reviewed B01 source distinct from accepted B00")
        self.reviewed = self.git("rev-parse", "HEAD")
        sizes = [2, 6] + [4] * 9 + [2]
        cursor = 1
        batches = []
        for i, size in enumerate(sizes):
            batches.append({
                "id": f"B{i:02d}", "previous": f"B{i-1:02d}" if i else None,
                "requiredGate": "SIGNED_ENGINEERING_ACCEPTED",
                "issueIds": [f"R344-{n:03d}" for n in range(cursor, cursor + size)],
                "allowedFiles": ["app/report.py"], "controlIds": [],
            })
            cursor += size
        self.p = {
            "fixtureOnly": True, "batches": batches, "schema": "R344_STRICT_EXECUTION_POLICY_4", "policyRevision": 4,
            "sourceReviewed": self.reviewed,
            "physicalDeviceBeforeApk": False, "naturalQualityBeforeApk": False,
            "realQualificationUnchanged": True, "allowParallelBatches": False,
            "basePlanCommit": "c" * 40, "basePlanSha256": "d" * 64,
            "applicationId": self.release["applicationId"], "signerSha256": "f" * 64,
            "databaseName": self.release["databaseName"], "baselineSchemaVersion": 36,
            "preservedRuntimeContract": self.release["runtimeContract"],
            "commonDeliveryFiles": ["release/release_manifest.json"],
            "acceptedBaseline": {"sourceCommit": self.baseline, "apkSha256": "a" * 64},
        }
        self.baseline_record = {
            "fixtureOnly": True, "batch": "B00", "scope": "SIGNED_ENGINEERING_ORIGINALS_ONLY",
            "sourceCommit": self.baseline, "apkSha256": "a" * 64,
            "versionCode": 100, "schemaVersion": 36,
            "issueIds": batches[0]["issueIds"],
            "checkedFiles": [{"path": "audit/FIXTURE_ONLY.txt", "sha256": sha(b"FIXTURE_ONLY\n")}],
        }
        self.p["acceptedBaselineReceiptSha256"] = guard.digest(guard.encode(self.baseline_record))
        write(self.plan / "audit/B00_ACCEPTED_BASELINE.json", self.baseline_record)
        (self.plan / "audit/FIXTURE_ONLY.txt").write_bytes(b"FIXTURE_ONLY\n")
        write(self.plan / "EXECUTION_POLICY.json", self.p)
        self.seal_plan()
        guard.init_ledger(self.plan, self.ledger_path)
        guard.begin(self.plan, self.ledger_path, "B01", self.repo)
        self.release.update(versionCode=101, versionName="FIXTURE_ONLY_101")
        write(self.repo / "release/release_manifest.json", self.release)
        (self.repo / "app/report.py").write_text("def report():\n    return 'FIXTURE_ONLY B01'\n")
        self.commit("FIXTURE_ONLY B01")
        self.ids = batches[1]["issueIds"]
        self.apk_path = self.evidence / "FIXTURE_ONLY_not_an_installable_apk.apk"
        with zipfile.ZipFile(self.apk_path, "w") as archive:
            archive.writestr("AndroidManifest.xml", b"FIXTURE_ONLY_NOT_ANDROID_BINARY")
            archive.writestr("classes.dex", b"FIXTURE_ONLY_NOT_DEX")
        self.originals = {}
        case_map = {}
        for case in self.ids:
            positive = f"{case}-positive.json"
            negative = f"{case}-negative.json"
            self.originals[positive] = raw_json({"fixtureOnly": True, "case": case, "observation": "POSITIVE"})
            self.originals[negative] = raw_json({"fixtureOnly": True, "case": case, "observation": "NEGATIVE_REJECTED"})
            case_map[case] = {positive: sha(self.originals[positive]), negative: sha(self.originals[negative])}
        self.pin = {"repairBatch": "B01", "transportStage": "B02",
                    "planCommit": self.p["basePlanCommit"], "planSha256": self.p["basePlanSha256"]}
        self.field = {"repairBatch": "B01", "scope": "SIGNED_ENGINEERING_ORIGINALS_ONLY",
                      "reportJobs": ["FIXTURE_ONLY_JOB"]}
        self.apk = {"file": self.apk_path.name, "bytes": self.apk_path.stat().st_size,
                    "sha256": sha(self.apk_path.read_bytes()), "package": self.p["applicationId"],
                    "versionCode": 101, "versionName": "FIXTURE_ONLY_101",
                    "certificateSha256": self.p["signerSha256"], "signatureVerified": True}
        self.delivery = {"fixtureOnly": True, "fieldRepair211": self.pin, "apk": self.apk,
                         "ciRun": "99990001", "fieldEngineeringEvidence": self.field}
        self.build = {"fixtureOnly": True, "exitCode": 0, "wrapperExitCode": 0,
                      "gradleRelease": "PASS", "sourceClean": True, "sourceCleanBeforeBuild": True,
                      "sourceUnchangedDuringBuild": True, "ciRun": "99990001",
                      "apkSha256": self.apk["sha256"], "fieldRepair211": self.pin}
        self.cases = {"fixtureOnly": True, "repairBatch": "B01", "apkSha256": self.apk["sha256"],
                      "buildRun": "99990001", "cases": case_map}
        self.catalog = {"fixtureOnly": True, "cases": [
            {"caseId": case, "batch": "B01", "runnerStatus": "REGISTERED", "host": ["FIXTURE_ONLY"]}
            for case in self.ids]}
        ledger = self.ledger()
        self.review = {"fixtureOnly": True, "schema": "R344_BATCH_REVIEW_4", "templateOnly": False,
                       "batch": "B01", "policySha256": ledger["policySha256"],
                       "previousAcceptanceSha256": ledger["batches"]["B00"]["acceptanceSha256"],
                       "remainingEngineeringBlockers": [], "controls": {},
                       "userReportReview": "PENDING_USER_REPORT", "naturalQuality": "NOT_PROVEN",
                       "issues": {case: {"engineering": "PASS", "positive": [f"{case}-positive.json"],
                                         "negative": [f"{case}-negative.json"], "productionMethods": ["app/report.py::report"],
                                         "disposition": "FIXED_AND_VERIFIED"} for case in self.ids}}
        self.rebind()
        self.save()
        self.apksigner = self.sdk / "apksigner"
        self.aapt = self.sdk / "aapt"
        for tool in (self.apksigner, self.aapt):
            tool.write_text("#!/bin/sh\necho FIXTURE_ONLY_TOOL_NOT_ANDROID\nexit 19\n")
            tool.chmod(0o755)

    def close(self):
        self.temp.cleanup()

    def git(self, *args):
        return subprocess.check_output(["git", "-C", str(self.repo), *args], stderr=subprocess.STDOUT).decode().strip()

    def commit(self, message):
        self.git("add", "-A")
        self.git("commit", "-q", "-m", message)

    def seal_plan(self):
        rows = []
        for rel in ("EXECUTION_POLICY.json", "audit/B00_ACCEPTED_BASELINE.json", "audit/FIXTURE_ONLY.txt"):
            data = (self.plan / rel).read_bytes()
            rows.append({"path": rel, "bytes": len(data), "sha256": sha(data)})
        write(self.plan / "MANIFEST.json", {"fixtureOnly": True, "files": rows})

    def ledger(self):
        return json.loads(self.ledger_path.read_text())

    def rebind(self):
        self.head, self.tree = self.git("rev-parse", "HEAD"), self.git("rev-parse", "HEAD^{tree}")
        for obj in (self.delivery, self.build, self.cases, self.pin):
            obj.update(sourceCommit=self.head, sourceTree=self.tree)
        self.cases["executionId"] = f'{self.cases["buildRun"]}/{self.head}/B01/{self.cases["apkSha256"]}'
        self.review["sourceCommit"] = self.head
        changes = self.git("diff", "--name-only", self.baseline, self.head).splitlines()
        self.review["fileMap"] = {name: {"reason": "FIXTURE_ONLY current batch regression", "issueIds": [self.ids[0]]}
                                  for name in changes}

    def enable_execution_binding(self):
        """Real Git policy bytes and binding; only Android/publisher remain mocks."""
        policy_path = "construction/FIXTURE_ONLY_POLICY"
        self.p.update(requireExecutionBinding=True, policyPath=policy_path,
                      report220Sha256="e" * 64)
        self.p["commonDeliveryFiles"] += [policy_path + "/EXECUTION_POLICY.json", policy_path + "/MANIFEST.json",
                                         "release/field211_execution_policy.json"]
        write(self.plan / "EXECUTION_POLICY.json", self.p)
        self.seal_plan()
        seal = sha((self.plan / "EXECUTION_POLICY.json").read_bytes())
        ledger = self.ledger()
        ledger["policySha256"] = seal
        write(self.ledger_path, ledger)
        self.review["policySha256"] = seal
        pinned = self.repo / policy_path / "EXECUTION_POLICY.json"
        pinned.parent.mkdir(parents=True)
        pinned.write_bytes((self.plan / "EXECUTION_POLICY.json").read_bytes())
        (pinned.parent / "MANIFEST.json").write_bytes((self.plan / "MANIFEST.json").read_bytes())
        self.commit("FIXTURE_ONLY pin exact execution policy bytes")
        policy_commit = self.git("rev-parse", "HEAD")
        binding = {"schema": "R344_STRICT_EXECUTION_BINDING_4", "policyRevision": 4,
                   "policyCommit": policy_commit, "policyPath": policy_path,
                   "policySha256": seal, "report220Sha256": self.p["report220Sha256"],
                   "repairBatch": "B01",
                   "previousAcceptanceSha256": ledger["batches"]["B00"]["acceptanceSha256"]}
        write(self.repo / "release/field211_execution_policy.json", binding)
        self.commit("FIXTURE_ONLY bind source to committed execution policy")
        self.delivery["fieldExecutionR344"] = copy.deepcopy(binding)
        self.build["fieldExecutionR344"] = copy.deepcopy(binding)
        write(self.evidence / "build-identity-r334.json",
              {"fixtureOnly": True, "fieldExecutionR344": copy.deepcopy(binding)})
        self.rebind()
        self.save()
        return binding

    def require_report_addition_originals(self):
        # Exercise the generic per-card guard on the existing B01 fixture.
        # This does not reassign the real R344-043-S01/B09 product responsibility.
        case = self.ids[0]
        required = {"positive": ["field211-b09-registry-valid.json"],
                    "negative": ["field211-b09-registry-errors.json"]}
        self.p["batches"][1]["requiredOriginalsPerCase"] = {case: required}
        write(self.plan / "EXECUTION_POLICY.json", self.p)
        self.seal_plan()
        ledger = self.ledger()
        ledger["policySha256"] = sha((self.plan / "EXECUTION_POLICY.json").read_bytes())
        write(self.ledger_path, ledger)
        self.review["policySha256"] = ledger["policySha256"]
        self.save()
        return case, required

    def add_required_original(self, case, polarity, name):
        self.originals[name] = raw_json({"fixtureOnly": True, "case": case, "polarity": polarity})
        self.cases["cases"][case][name] = sha(self.originals[name])
        self.review["issues"][case][polarity].append(name)
        self.save()

    def save(self):
        self.originals["field211-cases.json"] = raw_json(self.cases)
        self.originals["field211-case-catalog.json"] = raw_json(self.catalog)
        self.field["receiptSha256"] = sha(self.originals["field211-cases.json"])
        with zipfile.ZipFile(self.evidence / "engineering-originals.zip", "w") as archive:
            for name, data in self.originals.items():
                archive.writestr(name, data)
        for name, value in (("DELIVERY.json", self.delivery), ("CI_BUILD_RECEIPT.json", self.build),
                            ("batch-review.json", self.review)):
            write(self.evidence / name, value)

    def fake_delivery_result(self, *args, **kwargs):
        return {"fixtureOnly": True, "fieldEngineeringEvidence": copy.deepcopy(self.field),
                "indexSha256": sha(b"FIXTURE_ONLY_PUBLICATION_INDEX"), "assetSha256": {},
                "publicationReadback": {"status": "DOWNLOADED_AND_REOPENED_BY_EXISTING_PUBLICATION_OWNER",
                                         "fixtureOnly": True} if kwargs.get("published") else None}

    @contextlib.contextmanager
    def boundaries(self, real_delivery=False, delivery_result=None, delivery_error=None):
        with contextlib.ExitStack() as stack:
            stack.enter_context(mock.patch.object(guard, "verify_apk_tools", return_value={"fixtureOnly": True}))
            if not real_delivery:
                stack.enter_context(mock.patch.object(guard, "verify_delivery",
                    side_effect=delivery_error or (self.fake_delivery_result if delivery_result is None else None),
                    return_value=delivery_result))
            yield

    def check(self, **kwargs):
        with self.boundaries(real_delivery=kwargs.pop("real_delivery", False),
                             delivery_result=kwargs.pop("delivery_result", None),
                             delivery_error=kwargs.pop("delivery_error", None)):
            return guard.validate_evidence(self.plan, self.ledger(), "B01", self.repo, self.evidence,
                                           self.apksigner, self.aapt, **kwargs)

    def cli(self, command, batch="B01", extra=()):
        argv = [str(ARGS.guard), command, "--plan", str(self.plan), "--ledger", str(self.ledger_path),
                "--repo", str(self.repo), "--batch", batch, "--evidence", str(self.evidence),
                "--apksigner", str(self.apksigner), "--aapt", str(self.aapt), *map(str, extra)]
        stdout, stderr = io.StringIO(), io.StringIO()
        with mock.patch.object(sys, "argv", argv), contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
            code = guard.main()
        return code, stdout.getvalue(), stderr.getvalue()


class GuardFaultInjection(unittest.TestCase):
    def setUp(self):
        self.f = Fixture()
        self.addCleanup(self.f.close)

    def reject(self, code, **kwargs):
        self.f.save()
        with self.assertRaisesRegex(guard.GateError, code):
            self.f.check(**kwargs)

    def test_pending_phone_and_natural_quality_allow_engineering_check(self):
        result = self.f.check()
        self.assertEqual(result["userReportReview"], "PENDING_USER_REPORT")
        self.assertEqual(result["naturalQuality"], "NOT_PROVEN")
        self.assertEqual(result["schemaVersion"], 36)
        self.assertEqual(self.f.ledger()["batches"]["B01"]["status"], "ACTIVE")

    def test_begin_cannot_skip_to_B02(self):
        with self.assertRaisesRegex(guard.GateError, "NEXT_BATCH_ONLY:B01"):
            guard.begin(self.f.plan, self.f.ledger_path, "B02", self.f.repo)

    def test_two_active_batches_rejected(self):
        ledger = self.f.ledger()
        ledger["batches"]["B02"]["status"] = "ACTIVE"
        with self.assertRaisesRegex(guard.GateError, "MULTIPLE_ACTIVE_BATCHES"):
            guard.validate_ledger(ledger, self.f.p, ledger["policySha256"])

    def test_predecessor_acceptance_chain_break_rejected(self):
        ledger = self.f.ledger()
        acceptance = self.f.check()
        acceptance["previousAcceptanceSha256"] = "0" * 64
        ledger["batches"]["B01"] = {"status": "SIGNED_ENGINEERING_ACCEPTED", "acceptance": acceptance,
                                     "acceptanceSha256": guard.digest(guard.encode(acceptance))}
        with self.assertRaisesRegex(guard.GateError, "ACCEPTANCE_CHAIN_BROKEN:B01"):
            guard.validate_ledger(ledger, self.f.p, ledger["policySha256"])

    def test_same_batch_block_resume_persists_and_cannot_skip(self):
        blocker = self.f.root / "FIXTURE_ONLY_blocker.json"
        write(blocker, {"reason": "FIXTURE_ONLY fault", "evidence": "FIXTURE_ONLY original",
                        "nextCommand": ["python3", "FIXTURE_ONLY_retry.py"]})
        rc, _, err = self.f.cli("block", extra=("--blocker", blocker))
        self.assertEqual((rc, err), (0, ""))
        self.assertEqual(self.f.ledger()["batches"]["B01"]["status"], "BLOCKED")
        self.reject("BATCH_NOT_ACTIVE")
        rc, _, err = self.f.cli("resume", batch="B02")
        self.assertEqual(rc, 2)
        self.assertIn("ONLY_CURRENT_BATCH_CAN_CHANGE_STATE", err)
        rc, _, err = self.f.cli("resume")
        self.assertEqual((rc, err), (0, ""))
        self.assertEqual(self.f.ledger()["batches"]["B01"]["status"], "ACTIVE")
        self.f.check()

    def test_missing_current_card_rejected(self):
        self.f.cases["cases"].pop(self.f.ids[-1])
        self.reject("ALL_CURRENT_BATCH_CASES_REQUIRED")

    def test_unregistered_runner_rejected(self):
        self.f.catalog["cases"][0]["runnerStatus"] = "PENDING_IMPLEMENTATION"
        self.reject("CURRENT_BATCH_RUNNERS_NOT_IMPLEMENTED")

    def test_missing_runner_entry_rejected(self):
        self.f.catalog["cases"].pop()
        self.reject("CURRENT_BATCH_RUNNERS_NOT_IMPLEMENTED")

    def test_wrong_source_commit_rejected(self):
        self.f.delivery["sourceCommit"] = "0" * 40
        self.reject("SOURCE_IDENTITY_MISMATCH")

    def test_wrong_source_tree_rejected(self):
        self.f.build["sourceTree"] = "0" * 40
        self.reject("SOURCE_IDENTITY_MISMATCH")

    def test_apk_bytes_tamper_rejected(self):
        with self.f.apk_path.open("ab") as stream:
            stream.write(b"FIXTURE_ONLY_CORRUPTION")
        self.reject("APK_BYTES_MISMATCH")

    def test_wrong_build_apk_binding_rejected(self):
        self.f.build["apkSha256"] = "0" * 64
        self.reject("BUILD_APK_RUN_MISMATCH")

    def test_wrong_transport_batch_rejected(self):
        self.f.pin["transportStage"] = "B03"
        self.reject("REPAIR_BATCH_TRANSPORT_MISMATCH")

    def test_version_not_greater_than_prior_rejected(self):
        self.f.release.update(versionCode=100, versionName="FIXTURE_ONLY_100")
        write(self.f.repo / "release/release_manifest.json", self.f.release)
        self.f.commit("FIXTURE_ONLY downgrade")
        self.f.apk.update(versionCode=100, versionName="FIXTURE_ONLY_100")
        self.f.rebind()
        self.reject("VERSION_MUST_INCREASE")

    def test_schema_37_to_36_rejected_even_above_baseline_floor(self):
        ledger = self.f.ledger()
        prior = ledger["batches"]["B00"]
        prior["acceptance"]["schemaVersion"] = 37
        prior["acceptanceSha256"] = guard.digest(guard.encode(prior["acceptance"]))
        self.f.p["acceptedBaselineReceiptSha256"] = prior["acceptanceSha256"]
        write(self.f.plan / "EXECUTION_POLICY.json", self.f.p)
        self.f.seal_plan()
        seal = sha((self.f.plan / "EXECUTION_POLICY.json").read_bytes())
        ledger["policySha256"] = self.f.review["policySha256"] = seal
        ledger["batches"]["B01"]["previousAcceptanceSha256"] = prior["acceptanceSha256"]
        write(self.f.ledger_path, ledger)
        self.f.review["previousAcceptanceSha256"] = prior["acceptanceSha256"]
        self.reject("DATABASE_OR_RUNTIME_CONTRACT_CHANGED")

    def test_corrupt_case_original_rejected(self):
        self.f.originals[f"{self.f.ids[0]}-positive.json"] += b"FIXTURE_ONLY_CORRUPTION"
        self.reject("CASE_ORIGINAL_CHANGED")

    def test_out_of_batch_file_rejected_even_if_reviewed(self):
        (self.f.repo / "app/unrelated.py").write_text("# FIXTURE_ONLY unrelated edit\n")
        self.f.commit("FIXTURE_ONLY out of batch")
        self.f.rebind()
        self.reject("OUT_OF_BATCH_FILE:app/unrelated.py")

    def test_deleted_preserved_file_rejected_even_if_reviewed(self):
        (self.f.repo / "app/preserved.py").unlink()
        self.f.commit("FIXTURE_ONLY deletion")
        self.f.rebind()
        self.reject("FILE_DELETION_REQUIRES_PLAN_REVIEW:app/preserved.py")

    def test_missing_positive_rejected(self):
        self.f.review["issues"][self.f.ids[0]]["positive"] = []
        self.reject("ISSUE_ENGINEERING_NOT_COMPLETE")

    def test_missing_negative_rejected(self):
        self.f.review["issues"][self.f.ids[0]]["negative"] = []
        self.reject("ISSUE_ENGINEERING_NOT_COMPLETE")

    def test_unbound_positive_reference_rejected(self):
        self.f.review["issues"][self.f.ids[0]]["positive"] = ["FIXTURE_ONLY_unbound.json"]
        self.reject("UNBOUND_CASE_ASSERTION")

    def test_content_verifier_failure_cannot_be_overridden_by_manual_pass(self):
        self.assertTrue(all(row["engineering"] == "PASS" for row in self.f.review["issues"].values()))
        self.reject("ORIGINAL_CONTENT_VERIFIER_REJECTED", delivery_error=guard.GateError("ORIGINAL_CONTENT_VERIFIER_REJECTED:FIXTURE_ONLY"))

    def test_actual_child_process_failure_rejected_inside_full_validation(self):
        self.reject("ORIGINAL_CONTENT_VERIFIER_REJECTED:FIXTURE_ONLY_REAL_CHILD_PROCESS_REJECTED", real_delivery=True)

    def test_actual_android_tool_child_failure_rejected(self):
        with self.assertRaisesRegex(guard.GateError, "ACTUAL_APK_SIGNATURE_FAILED"):
            guard.verify_apk_tools(self.f.apk_path, self.f.apk, self.f.apksigner, self.f.aapt)

    def test_published_acceptance_requires_readback(self):
        fixture_result = {"fixtureOnly": True, "fieldEngineeringEvidence": self.f.field,
                          "publicationReadback": None}
        self.reject("PUBLISHED_READBACK_REQUIRED", published=True, delivery_result=fixture_result)

    def test_check_does_not_require_publication(self):
        fixture_result = {"fixtureOnly": True, "fieldEngineeringEvidence": self.f.field,
                          "publicationReadback": None}
        result = self.f.check(published=False, delivery_result=fixture_result)
        self.assertEqual(result["batch"], "B01")

    def test_cli_accept_requires_publication_and_keeps_ledger_on_rejection(self):
        with self.f.boundaries():
            self.assertEqual(self.f.cli("check")[0], 0)
        before = self.f.ledger_path.read_bytes()
        fixture_result = {"fixtureOnly": True, "fieldEngineeringEvidence": self.f.field,
                          "publicationReadback": None}
        with self.f.boundaries(delivery_result=fixture_result):
            rc, _, err = self.f.cli("accept")
        self.assertEqual(rc, 2)
        self.assertIn("PUBLISHED_READBACK_REQUIRED", err)
        self.assertEqual(before, self.f.ledger_path.read_bytes())

    def test_cli_accept_with_boundary_mocks_advances_only_after_acceptance(self):
        with self.f.boundaries():
            self.assertEqual(self.f.cli("check")[0], 0)
            rc, _, err = self.f.cli("accept")
        self.assertEqual((rc, err), (0, ""))
        ledger = self.f.ledger()
        self.assertEqual(ledger["batches"]["B01"]["status"], "SIGNED_ENGINEERING_ACCEPTED")
        self.assertEqual(guard.validate_ledger(ledger, self.f.p, ledger["policySha256"]), "B02")
        self.assertEqual(ledger["batches"]["B01"]["acceptance"]["userReportReview"], "PENDING_USER_REPORT")

    def test_required_execution_binding_valid_actual_git_policy_passes(self):
        binding = self.f.enable_execution_binding()
        result = self.f.check()
        self.assertTrue(self.f.p["requireExecutionBinding"])
        self.assertEqual(result["executionBinding"], binding)
        self.assertEqual(result["executionBinding"]["policySha256"], result["policySha256"])

    def test_required_execution_binding_missing_source_file_rejected(self):
        self.f.enable_execution_binding()
        (self.f.repo / "release/field211_execution_policy.json").unlink()
        self.f.commit("FIXTURE_ONLY remove required execution binding")
        self.f.rebind()
        self.reject("MISSING_FILE:release/field211_execution_policy.json")

    def test_required_execution_binding_wrong_embedded_identity_rejected(self):
        binding = self.f.enable_execution_binding()
        changed = copy.deepcopy(binding)
        changed["repairBatch"] = "B02"
        write(self.f.evidence / "build-identity-r334.json",
              {"fixtureOnly": True, "fieldExecutionR344": changed})
        self.reject("BUILD_EXECUTION_BINDING_MISMATCH")

    def test_required_execution_binding_wrong_policy_hash_rejected(self):
        binding = self.f.enable_execution_binding()
        changed = copy.deepcopy(binding)
        changed["policySha256"] = "0" * 64
        write(self.f.repo / "release/field211_execution_policy.json", changed)
        self.f.commit("FIXTURE_ONLY wrong execution policy hash")
        self.f.rebind()
        self.reject("SOURCE_EXECUTION_BINDING_MISMATCH")

    def test_new_report_required_positive_and_negative_omission_rejected(self):
        case, required = self.f.require_report_addition_originals()
        with self.subTest(polarity="positive"):
            self.reject("REPORT_ADDITION_ASSERTIONS_MISSING:" + case + ":positive")
        self.f.add_required_original(case, "positive", required["positive"][0])
        with self.subTest(polarity="negative"):
            self.reject("REPORT_ADDITION_ASSERTIONS_MISSING:" + case + ":negative")

    def test_new_report_required_originals_present_and_case_bound_pass(self):
        case, required = self.f.require_report_addition_originals()
        for polarity, names in required.items():
            for name in names:
                self.f.add_required_original(case, polarity, name)
        result = self.f.check()
        self.assertEqual(result["issueIds"], self.f.ids)
        self.assertEqual(len(result["issueIds"]), 6)

    def test_accept_without_prior_check_rejected_before_publication(self):
        before = self.f.ledger_path.read_bytes()
        with self.f.boundaries():
            rc, _, err = self.f.cli("accept")
        self.assertEqual(rc, 2)
        self.assertIn("PREPUBLICATION_CHECK_REQUIRED", err)
        self.assertEqual(before, self.f.ledger_path.read_bytes())

    def test_review_changed_between_check_and_accept_rejected(self):
        with self.f.boundaries():
            self.assertEqual(self.f.cli("check")[0], 0)
            before = self.f.ledger_path.read_bytes()
            self.f.review["userReportReview"] = "RECEIVED_REVIEWED"
            self.f.save()
            rc, _, err = self.f.cli("accept")
        self.assertEqual(rc, 2)
        self.assertIn("PUBLISHED_CANDIDATE_DIFFERS_FROM_CHECK", err)
        self.assertEqual(before, self.f.ledger_path.read_bytes())

    def test_idempotent_check_and_explicit_recheck_after_block(self):
        with self.f.boundaries():
            self.assertEqual(self.f.cli("check")[0], 0)
            before = self.f.ledger_path.read_bytes()
            self.assertEqual(self.f.cli("check")[0], 0)
            self.assertEqual(before, self.f.ledger_path.read_bytes())
            self.f.review["userReportReview"] = "RECEIVED_REVIEWED"
            self.f.save()
            self.assertIn("CHECKED_CANDIDATE_CHANGED_BLOCK_AND_RESUME", self.f.cli("check")[2])
            blocker = self.f.root / "blocker.json"
            write(blocker, {"reason": "FIXTURE_ONLY review changed", "evidence": ["fixture log"],
                            "nextCommand": ["python3", "fix_case.py"]})
            self.assertEqual(self.f.cli("block", extra=("--blocker", blocker))[0], 0)
            self.assertEqual(self.f.cli("resume")[0], 0)
            self.assertIn("PREPUBLICATION_CHECK_REQUIRED", self.f.cli("accept")[2])
            self.assertEqual(self.f.cli("check")[0], 0)
            self.assertEqual(self.f.cli("accept")[0], 0)
        self.assertEqual([e["blocker"]["reason"] for e in self.f.ledger()["events"] if e["operation"]=="BLOCK"],
                         ["FIXTURE_ONLY review changed"])

    def test_changed_public_asset_index_rejected_after_check(self):
        with self.f.boundaries():
            self.assertEqual(self.f.cli("check")[0], 0)
        result = self.f.fake_delivery_result(published=True)
        result["indexSha256"] = "0" * 64
        with self.f.boundaries(delivery_result=result):
            self.assertIn("PUBLISHED_CANDIDATE_DIFFERS_FROM_CHECK", self.f.cli("accept")[2])

    def test_diverged_source_at_begin_rejected(self):
        # Both tips descend from the accepted B00. Only one descends from the actual BEGIN tip.
        self.f.git("checkout", "-q", "-b", "sibling", self.f.baseline)
        self.f.git("commit", "-q", "--allow-empty", "-m", "alternate begin")
        sibling = self.f.git("rev-parse", "HEAD")
        self.f.git("checkout", "-q", "--detach", self.f.head)
        ledger = self.f.ledger()
        ledger["batches"]["B01"]["sourceAtBegin"] = sibling
        write(self.f.ledger_path, ledger)
        self.reject("GIT_CHECK_FAILED:merge-base --is-ancestor")

    def test_b01_source_floor_rejects_released_baseline_and_sibling_before_opening(self):
        self.f.git("checkout", "-q", "--detach", self.f.baseline)
        self.f.git("commit", "-q", "--allow-empty", "-m", "unreviewed sibling from B00")
        sibling = self.f.git("rev-parse", "HEAD")
        for tip in (self.f.baseline, sibling):
            with self.subTest(tip=tip):
                self.f.git("checkout", "-q", "--detach", tip)
                path = self.f.root / tip / "ledger.json"
                with self.assertRaisesRegex(guard.GateError, "B01_REVIEWED_SOURCE_OR_DESCENDANT_REQUIRED"):
                    guard.init_ledger(self.f.plan, path, self.f.repo)
                self.assertFalse(path.exists())
                guard.init_ledger(self.f.plan, path)
                before = path.read_bytes()
                with self.assertRaisesRegex(guard.GateError, "B01_REVIEWED_SOURCE_OR_DESCENDANT_REQUIRED"):
                    guard.begin(self.f.plan, path, "B01", self.f.repo)
                self.assertEqual(before, path.read_bytes())

    def test_b01_reviewed_source_and_descendant_both_open(self):
        for tip in (self.f.reviewed, self.f.head):
            with self.subTest(tip=tip):
                self.f.git("checkout", "-q", "--detach", tip)
                path = self.f.root / tip / "ledger.json"
                result = guard.init_ledger(self.f.plan, path, self.f.repo)
                self.assertEqual(result["b01SourceFloor"], self.f.reviewed)
                guard.begin(self.f.plan, path, "B01", self.f.repo)
                self.assertEqual(guard.read(path)["batches"]["B01"]["sourceAtBegin"], tip)

    def test_b01_ledger_cannot_select_a_different_reviewed_source(self):
        ledger = self.f.ledger()
        ledger["b01SourceFloor"] = self.f.baseline
        with self.assertRaisesRegex(guard.GateError, "B01_REVIEWED_SOURCE_FLOOR_CHANGED"):
            guard.validate_ledger(ledger, self.f.p, ledger["policySha256"])

    def test_b00_resealed_replacement_rejected(self):
        ledger = self.f.ledger()
        prior = ledger["batches"]["B00"]
        prior["acceptance"]["sourceCommit"] = self.f.head
        prior["acceptanceSha256"] = guard.digest(guard.encode(prior["acceptance"]))
        write(self.f.ledger_path, ledger)
        self.reject("B00_RECEIPT_NOT_FROZEN_BASELINE")

    def test_duplicate_current_runner_rejected(self):
        self.f.catalog["cases"].append(self.f.catalog["cases"][0].copy())
        self.reject("CURRENT_BATCH_RUNNERS_NOT_IMPLEMENTED")

    def test_finished_template_and_production_entry_required(self):
        self.f.review["templateOnly"] = True
        self.reject("COMPLETED_REV4_REVIEW_REQUIRED")
        self.f.review["templateOnly"] = False
        row = self.f.review["issues"][self.f.ids[0]]
        row["productionMethods"] = []
        self.reject("MISSING_PRODUCTION_METHOD")
        row["productionMethods"] = ["app/report.py::absent"]
        self.reject("PRODUCTION_SYMBOL_ABSENT")

    def test_same_positive_negative_bytes_rejected(self):
        case = self.f.ids[0]
        row = self.f.review["issues"][case]
        self.f.originals[row["negative"][0]] = self.f.originals[row["positive"][0]]
        self.f.cases["cases"][case][row["negative"][0]] = sha(self.f.originals[row["negative"][0]])
        self.reject("IDENTICAL_POSITIVE_AND_NEGATIVE")

    def test_shared_signed_json_distinct_observations_supported(self):
        case = self.f.ids[0]
        row = self.f.review["issues"][case]
        name = row["positive"][0]
        row["negative"] = [name]
        self.f.originals[name] = raw_json({"full": [{"rows": 12}], "rejected": {"cause": "INPUT_MISSING"}})
        self.f.cases["cases"][case][name] = sha(self.f.originals[name])
        row["sharedObservations"] = {"positive": {"file": name, "path": ["full", 0, "rows"], "equals": 12},
                                     "negative": {"file": name, "path": ["rejected","cause"], "equals":"INPUT_MISSING"}}
        self.f.save()
        self.f.check()
        row["sharedObservations"]["negative"]["equals"] = "PASSED"
        self.reject("SHARED_ASSERTION_VALUE")
        row["sharedObservations"]["negative"] = row["sharedObservations"]["positive"].copy()
        self.reject("IDENTICAL_POSITIVE_AND_NEGATIVE")

    def test_missing_source_and_misbound_execution_id_rejected(self):
        self.f.delivery.pop("sourceCommit")
        self.reject("SOURCE_IDENTITY_MISMATCH")
        self.f.rebind()
        self.f.cases["executionId"] = "wrong"
        self.reject("CASE_EXECUTION_IDENTITY_MISMATCH")

    def test_independently_pinned_plan_manifest_must_match(self):
        self.f.enable_execution_binding()
        manifest = self.f.plan / "MANIFEST.json"
        data = json.loads(manifest.read_bytes())
        data["locallyEdited"] = True
        write(manifest, data)
        self.reject("EXECUTION_MANIFEST_GIT_BYTES_MISMATCH")

    def test_controls_require_sealed_delivery_or_archived_original(self):
        self.f.p["batches"][1]["controlIds"] = ["CTRL-01"]
        write(self.f.plan / "EXECUTION_POLICY.json", self.f.p)
        self.f.seal_plan()
        ledger = self.f.ledger()
        seal = sha((self.f.plan / "EXECUTION_POLICY.json").read_bytes())
        ledger["policySha256"] = self.f.review["policySha256"] = seal
        write(self.f.ledger_path, ledger)
        loose = self.f.evidence / "loose.txt"
        loose.write_text("FIXTURE_ONLY loose assertion")
        self.f.review["controls"]["CTRL-01"] = {"status": "PASS", "originals": {loose.name: sha(loose.read_bytes())}}
        self.reject("CONTROL_ORIGINAL_UNSEALED_OR_CHANGED")
        name = self.f.review["issues"][self.f.ids[0]]["positive"][0]
        self.f.review["controls"]["CTRL-01"]["originals"] = {"engineering-originals.zip::"+name: sha(self.f.originals[name])}
        self.f.save()
        self.f.check()


class RecordedResult(unittest.TextTestResult):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, **kwargs)
        self.passed = []

    def addSuccess(self, test):
        self.passed.append(test.id())
        super().addSuccess(test)


def main():
    global ARGS, guard
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--guard", type=Path, default=DEFAULT_GUARD)
    parser.add_argument("--result-json", type=Path)
    ARGS = parser.parse_args()
    ARGS.guard = ARGS.guard.resolve()
    before = sha(ARGS.guard.read_bytes())
    spec = importlib.util.spec_from_file_location("fixture_only_actual_batch_guard", ARGS.guard)
    guard = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(guard)
    print(SCOPE, flush=True)
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(GuardFaultInjection)
    result = unittest.TextTestRunner(verbosity=2, resultclass=RecordedResult).run(suite)
    unchanged = sha(ARGS.guard.read_bytes()) == before
    record = {"scope": SCOPE, "guardPath": str(ARGS.guard), "guardSha256": before,
              "guardUnchangedDuringTests": unchanged, "testedAtUtc": dt.datetime.now(dt.timezone.utc).isoformat(),
              "testsRun": result.testsRun, "passed": result.passed,
              "failures": [{"test": t.id(), "traceback": v} for t, v in result.failures],
              "errors": [{"test": t.id(), "traceback": v} for t, v in result.errors],
              "successful": result.wasSuccessful() and unchanged,
              "mockedBoundaries": ["Android APK validation except explicit failure subprocess test",
                                   "existing full publication verifier except explicit failure subprocess test"],
              "productAcceptance": False, "networkUsed": False}
    if ARGS.result_json:
        write(ARGS.result_json, record)
    return 0 if record["successful"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
