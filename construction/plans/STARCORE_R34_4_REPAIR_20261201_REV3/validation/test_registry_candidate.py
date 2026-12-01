#!/usr/bin/env python3
"""FIXTURE_ONLY host regression of the actual proposed read_semantics method.

Applies the candidate patch to a temporary copy, extracts that actual function
via AST, and executes it using the frozen registry and the received 220 report.
This neither modifies application code nor performs Android/product acceptance.
"""
import argparse
import ast
import copy
import datetime as dt
import hashlib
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
SCOPE = "FIXTURE_ONLY_CANDIDATE_FUNCTION_HOST_REGRESSION_NOT_ANDROID_ACCEPTANCE"
REV3 = Path(__file__).resolve().parents[1]
BASE = REV3
REV2 = REV3.parent / "STARCORE_R34_4_REPAIR_20261128_COMPLETE"
EXPECTED_REGISTRY_SHA = "e2e3cdafdf3adc9194f156912234628402f796c8c49bc52ced21c86682d4331e"
ARGS = None


def require(condition, message):
    if not condition:
        raise ValueError(message)


def extract_function(text, filename):
    module = ast.parse(text, filename=filename)
    method, = [node for node in module.body if isinstance(node, ast.FunctionDef) and node.name == "read_semantics"]
    only = ast.fix_missing_locations(ast.Module(body=[method], type_ignores=[]))
    namespace = {"json": json, "hashlib": hashlib, "os": os, "Path": Path, "require": require}
    exec(compile(only, filename, "exec"), namespace)
    return namespace["read_semantics"]


class ActualCandidateRegression(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory(prefix="FIXTURE_ONLY_r344_registry_")
        cls.addClassCleanup(cls.temp.cleanup)
        cls.root = Path(cls.temp.name)
        cls.source_root = cls.root / "patch-copy"
        target = cls.source_root / "tools/r344/b01_report_cases.py"
        target.parent.mkdir(parents=True)
        cls.source_bytes = ARGS.source.read_bytes()
        target.write_bytes(cls.source_bytes)
        subprocess.run(["git", "init", "-q", str(cls.source_root)], check=True, capture_output=True)
        subprocess.run(["git", "-C", str(cls.source_root), "apply", "--check", str(ARGS.patch)], check=True, capture_output=True)
        subprocess.run(["git", "-C", str(cls.source_root), "apply", str(ARGS.patch)], check=True, capture_output=True)
        cls.candidate_bytes = target.read_bytes()
        cls.candidate = staticmethod(extract_function(cls.candidate_bytes.decode(), str(target)))
        cls.original = staticmethod(extract_function(cls.source_bytes.decode(), str(ARGS.source)))
        cls.registry_bytes = ARGS.registry.read_bytes()
        assert hashlib.sha256(cls.registry_bytes).hexdigest() == EXPECTED_REGISTRY_SHA
        cls.receipt_bytes = (ARGS.report_dir / "R31_SEMANTIC_RECEIPT.json").read_bytes()
        cls.receipt = json.loads(cls.receipt_bytes)
        cls.manifest = json.loads((ARGS.report_dir / "source-manifest.json").read_bytes())
        expected = {row["check_id"] for row in json.loads(cls.registry_bytes)}
        assert len(expected) == 96 and set(cls.receipt["checks"]) == expected

    def setUp(self):
        self.plan = self.root / self._testMethodName
        (self.plan / "coverage").mkdir(parents=True)
        self.registry_path = self.plan / "coverage/CHECK_RESPONSIBILITY.json"
        self.registry_path.write_bytes(self.registry_bytes)

    def evaluate(self, receipt=None, original=False):
        raw = self.receipt_bytes if receipt is None else json.dumps(receipt).encode()
        buf = io.BytesIO()
        with zipfile.ZipFile(buf, "w") as archive:
            archive.writestr("R31_SEMANTIC_RECEIPT.json", raw)
        # The report API's delivery index is outside the supplied ZIP. This
        # minimal index is explicitly synthetic; no delivery assertion follows.
        index = {"evidenceComplete": False, "fixtureOnly": True}
        with mock.patch.dict(os.environ, {"STARCORE_FIELD211_PLAN_ROOT": str(self.plan)}):
            with zipfile.ZipFile(io.BytesIO(buf.getvalue())) as archive:
                method = self.original if original else self.candidate
                return method(archive, self.manifest, index)

    def test_original_function_reproduces_frozen_registry_false_rejection(self):
        with self.assertRaisesRegex(ValueError, "B01_REPORT_CHECK_IDENTITIES"):
            self.evaluate(original=True)

    def test_real_frozen_96_ids_and_report_pass_candidate(self):
        result = self.evaluate()
        self.assertEqual(result["receiptSha256"], hashlib.sha256(self.receipt_bytes).hexdigest())
        self.assertEqual(result["assessment"]["execution"], {"EXECUTED": 95, "READ_ERROR": 1})
        self.assertEqual(result["observedChecks"]["RSEC-018"]["execution_state"], "READ_ERROR")
        self.assertFalse(result["indexEvidenceComplete"])

    def test_continuous_fake_001_to_096_rejected(self):
        changed = copy.deepcopy(self.receipt)
        changed["checks"] = {f"RSEC-{i:03d}": {"fixtureOnly": True} for i in range(1, 97)}
        with self.assertRaisesRegex(ValueError, "B01_REPORT_CHECK_IDENTITIES"):
            self.evaluate(changed)

    def test_missing_id_rejected(self):
        changed = copy.deepcopy(self.receipt)
        changed["checks"].pop("RSEC-301")
        with self.assertRaisesRegex(ValueError, "B01_REPORT_CHECK_IDENTITIES"):
            self.evaluate(changed)

    def test_extra_id_rejected(self):
        changed = copy.deepcopy(self.receipt)
        changed["checks"]["RSEC-999"] = {"fixtureOnly": True}
        with self.assertRaisesRegex(ValueError, "B01_REPORT_CHECK_IDENTITIES"):
            self.evaluate(changed)

    def test_registry_tamper_rejected_even_when_json_is_valid(self):
        changed = json.loads(self.registry_bytes)
        changed[0]["check_id"] = "RSEC-999"
        self.registry_path.write_text(json.dumps(changed))
        with self.assertRaisesRegex(ValueError, "B01_FROZEN_CHECK_REGISTRY_CHANGED"):
            self.evaluate()


class RecordedResult(unittest.TextTestResult):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, **kwargs)
        self.passed = []

    def addSuccess(self, test):
        self.passed.append(test.id())
        super().addSuccess(test)


def main():
    global ARGS
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, default=REV3 / "audit/source222/tools/r344/b01_report_cases.py")
    parser.add_argument("--patch", type=Path, default=REV3 / "candidates/B01_CHECK_IDENTITIES.patch")
    parser.add_argument("--registry", type=Path, default=REV2 / "coverage/CHECK_RESPONSIBILITY.json")
    parser.add_argument("--report-dir", type=Path, default=REV3 / "audit/report220")
    parser.add_argument("--result-json", type=Path)
    ARGS = parser.parse_args()
    for name in ("source", "patch", "registry", "report_dir"):
        setattr(ARGS, name, getattr(ARGS, name).resolve())
    inputs = {name: {"path": str(getattr(ARGS, name)), "sha256": hashlib.sha256(getattr(ARGS, name).read_bytes()).hexdigest()}
              for name in ("source", "patch", "registry")}
    print(SCOPE, flush=True)
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(ActualCandidateRegression)
    result = unittest.TextTestRunner(verbosity=2, resultclass=RecordedResult).run(suite)
    record = {"scope": SCOPE, "testedAtUtc": dt.datetime.now(dt.timezone.utc).isoformat(),
              "inputs": inputs, "testsRun": result.testsRun, "passed": result.passed,
              "failures": [{"test": t.id(), "traceback": v} for t, v in result.failures],
              "errors": [{"test": t.id(), "traceback": v} for t, v in result.errors],
              "successful": result.wasSuccessful(), "applicationModified": False,
              "androidTested": False, "productAcceptance": False, "networkUsed": False,
              "receiptSha256": hashlib.sha256((ARGS.report_dir / "R31_SEMANTIC_RECEIPT.json").read_bytes()).hexdigest(),
              "indexIsFixture": True}
    if ARGS.result_json:
        ARGS.result_json.parent.mkdir(parents=True, exist_ok=True)
        ARGS.result_json.write_text(json.dumps(record, ensure_ascii=False, indent=2) + "\n")
    return 0 if record["successful"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
