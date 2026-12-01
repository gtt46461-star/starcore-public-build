#!/usr/bin/env python3
"""Host-only tests for report identity, metric roles and returned comparisons."""
import copy
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from compare_user_report import compare
from audit_report import strict_json, verify_check_summary


class ReportComparisonTests(unittest.TestCase):
    def setUp(self):
        self.delivery = {"sourceCommit": "source", "apk": {"sha256": "apk", "versionCode": 220,
                         "certificateSha256": "cert", "signatureVerified": True}}
        self.a = {"outerSha256": "a", "snapshotSha256": "snapshot", "installation": {
            "state": "VERIFIED_INSTALLATION", "sourceCommit": "source", "apkSha256": "apk",
            "certificateSha256": "cert", "installedVersionCode": 220},
            "checksById": {"RSEC-018": {"execution": "READ_ERROR", "outcome": "READ_ERROR"}},
            "metrics": [{"id": "M06", "status": "RECORDED_UNVALIDATED",
                         "r31Evaluation": {"id": "M06", "status": "INSUFFICIENT_ZERO_SAMPLES"}}]}
        self.b = copy.deepcopy(self.a)
        self.coverage = {"outerSha256": "a", "checks": [
            {"check_id": "RSEC-018", "batches": ["B01"], "issues": ["R344-003"], "evidenceRef": "receipt"}],
            "metrics": [{"id": "M06", "batches": ["B04"], "issues": ["R344-023"]}]}

    def get(self):
        return compare(self.a, self.b, self.delivery, self.coverage)

    def test_identical_report_no_credit(self):
        self.assertEqual("SAME_REPORT", self.get()["scope"])

    def test_reexport_same_snapshot(self):
        self.b["outerSha256"] = "re-export"
        self.assertEqual("SAME_SNAPSHOT", self.get()["scope"])

    def test_same_build_new_snapshot(self):
        self.b.update(outerSha256="new", snapshotSha256="new")
        self.assertEqual("SAME_APK_NEW_SNAPSHOT", self.get()["scope"])

    def test_new_build_requires_own_delivery(self):
        self.b.update(outerSha256="new", snapshotSha256="new")
        self.b["installation"].update(installedVersionCode=223, apkSha256="other", sourceCommit="next")
        with self.assertRaisesRegex(ValueError, "DELIVERY_IDENTITY"):
            self.get()
        self.delivery["sourceCommit"] = "next"
        self.delivery["apk"].update(versionCode=223, sha256="other")
        self.assertEqual("DIFFERENT_APK_SEPARATE_OBSERVATIONS", self.get()["scope"])

    def test_distinct_status_paths(self):
        self.b["metrics"][0]["r31Evaluation"]["status"] = "MEASURED_REQUIRES_VALIDATION"
        row = self.get()["metrics"][0]
        self.assertTrue(row["changed"])
        self.assertEqual(row["before"]["metricStatus"], row["after"]["metricStatus"])

    def test_duplicate_semantic_key(self):
        with self.assertRaisesRegex(ValueError, "DUPLICATE_JSON_KEY"):
            strict_json('{"checks":{"RSEC-018":1,"RSEC-018":2}}')

    def test_optimistic_execution_summary(self):
        rows = {"RSEC-018": {"execution_state": "READ_ERROR"}}
        with self.assertRaisesRegex(ValueError, "CHECK_SUMMARY"):
            verify_check_summary(rows, {"registeredCheckDenominator": 1, "execution": {"EXECUTED": 1}})

    def test_missing_check(self):
        self.b["checksById"] = {}
        with self.assertRaisesRegex(ValueError, "CHECK_SET"):
            self.get()

    def test_duplicated_or_missing_metric(self):
        self.b["metrics"] *= 2
        with self.assertRaisesRegex(ValueError, "DUPLICATE_METRIC"):
            self.get()
        self.b["metrics"] = []
        with self.assertRaisesRegex(ValueError, "METRIC_SET"):
            self.get()

    def test_mixed_evaluation_identity(self):
        self.b["metrics"][0]["r31Evaluation"]["id"] = "M07"
        with self.assertRaisesRegex(ValueError, "R31_EVALUATION_IDENTITY"):
            self.get()

    def test_source_identity(self):
        self.b["installation"]["sourceCommit"] = "wrong"
        with self.assertRaisesRegex(ValueError, "DELIVERY_IDENTITY"):
            self.get()

    def test_unbound_coverage(self):
        self.coverage["outerSha256"] = "wrong"
        with self.assertRaisesRegex(ValueError, "UNBOUND_BASELINE"):
            self.get()

    def test_unverified_installation(self):
        self.b["installation"]["state"] = "UNKNOWN"
        with self.assertRaisesRegex(ValueError, "UNVERIFIED"):
            self.get()

    def test_read_restored_does_not_award_natural_quality(self):
        self.b["checksById"]["RSEC-018"].update(execution="EXECUTED", outcome="OBSERVED")
        result = self.get()
        self.assertTrue(result["checks"][0]["changed"])
        self.assertEqual(result["naturalQuality"], "NO_INFERENCE_FROM_STATUS_TRANSITIONS")


if __name__ == "__main__":
    unittest.main()
