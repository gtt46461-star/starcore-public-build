"""Offline provenance tests. No signer, network or credential material."""
import json
from pathlib import Path
import subprocess
import unittest
from unittest.mock import patch

import overlay_identity24 as check


class OverlayBinding(unittest.TestCase):
    def setUp(self):
        self.root = Path(__file__).resolve().parents[2]
        raw = (self.root / "release/release_manifest.json").read_bytes()
        m = json.loads(raw)
        self.env = dict(R24_OVERLAY_SOURCE="a"*40, R24_OVERLAY_TREE="b"*40, R24_OVERLAY_PLAN=check.PLAN,
                        R13_EXPECTED_CERT_SHA256=check.CERT, R24_OVERLAY_MANIFEST=check.sha256(raw).hexdigest())
        owner = dict(sourceCommit="a"*40, sourceTree="b"*40, repairBatch="B11", transportStage="B12",
                     applicationId=m["applicationId"], versionCode=m["versionCode"], versionName=m["versionName"])
        self.doc = dict(source_commit="a"*40, source_tree="b"*40, source_dirty=False,
                        postDeliveryRepair={"versionCode": 577311293}, fieldRepair211=owner)

    def pin(self, env, doc):
        with patch.object(subprocess, "check_output", side_effect=[b"a"*40, b"b"*40, b""]):
            return check.checked(doc, self.root, env)

    def test_keeps_old_ledger_and_cannot_annex_a_wave_or_an_inspection(self):
        result = self.pin(self.env, self.doc)
        self.assertNotIn("repairWaveR344", result)
        self.assertNotIn("inspectionOnly", result)
        self.assertFalse(result["overlayVerification"]["publishable"])
        self.assertIsNone(result["overlayVerification"]["publishedWave"])
        self.assertEqual(self.doc["fieldRepair211"], result["fieldRepair211"])
        for k in ["repairWaveR344", "inspectionOnly", "overlayVerification"]:
            with self.assertRaises(ValueError):
                self.pin(self.env, dict(self.doc, **{k: {}}))

    def test_any_missing_or_changed_pin_and_mixed_release_context_fail_closed(self):
        for k in [*self.env, "W", "STARCORE_W_BINDING", "PARENT_LOCK_SUM"]:
            with self.subTest(key=k), self.assertRaises(ValueError):
                self.pin(dict(self.env, **{k: "wrong"}), self.doc)
        with self.assertRaises(ValueError):
            self.pin(self.env, dict(self.doc, source_dirty=True))
        with self.assertRaises(ValueError):
            self.pin(self.env, dict(self.doc, postDeliveryRepair={"versionCode": 577311294}))


if __name__ == "__main__":
    unittest.main()
