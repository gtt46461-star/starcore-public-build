"""Counterexamples for the independent reader, never natural quality evidence."""
import json
import sys
import unittest
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import check_factory_r24 as audit


def wire(row):
    return json.dumps(row, separators=(",", ":"), allow_nan=False).encode()


class TrialAudit(unittest.TestCase):
    def setUp(self):
        self.registration = dict(sourceCommit="c"*40, protocolHash="d"*64)
        self.ledger = dict(events=["controlled"], policies={})
        self.row = dict(**self.registration, randomization=audit.VERSION,
                        tier=0, arm="NULL_UNIFORM", seed=710000, candidates=0,
                        searchEvents=1, computeWallNanos=123, realPermission=False,
                        naturalQualityEligible=False, namespace="SYNTHETIC_FULL_FACTORY_R31",
                        status="NOT_DETECTED", candidateLedgerSha256=audit.sha(wire(self.ledger)),
                        reason="NO_ELIGIBLE_FACTORY_CHAMPION_OR_FROZEN_CONFIRMATION",
                        # Independent fixed vector from the original generator.
                        dataSeed=2043093879432249, searchSeed=1580984620304644,
                        inputSha256="e12655bbdb9fbc5e877bc7b88cf0ba3adfb46b03ffa60035dd7d340789764137",
                        generatorCheck=dict(actions=6000, hits=1756, lower=.2665440565296541,
                                            recognizable=False, factoryInput=False))

    def validate(self, *, seen=None, randomizers=None, **edits):
        trial = {**self.row, **edits}
        return audit.verify_row(wire(dict(trial, candidateLedger=self.ledger)), trial, self.registration, 0,
                                set() if seen is None else seen, set() if randomizers is None else randomizers)

    def test_positive_first_slot_and_disjoint_domains(self):
        seen, keys = set(), set()
        self.assertEqual(self.row, self.validate(seen=seen, randomizers=keys))
        self.assertEqual(2, len(keys))
        self.assertEqual({self.row["inputSha256"]}, seen)
        with self.assertRaisesRegex(ValueError, "RANDOMIZATION_UNIT_REUSED"):
            self.validate(randomizers=keys)
        with self.assertRaisesRegex(ValueError, "INPUT_REUSED"):
            self.validate(seen=seen)
        for tier, arm in [(0, "SIGNAL_DISABLED"), (34, "SIGNAL"), (37, "SIGNAL"), (40, "SIGNAL")]:
            self.assertNotIn(audit.stream(tier, arm, 710000)[0], seen)

    def test_input_probe_and_gate_tampering(self):
        edits = [
            dict(arm="SIGNAL_DISABLED"), dict(inputSha256="f"*64), dict(tier=37),
            dict(realPermission=True), dict(naturalQualityEligible=True),
            dict(randomization="legacy"), dict(searchSeed=self.row["dataSeed"]),
            dict(status="DETECTED"), dict(status="FAILED"), dict(sourceCommit="b"*40),
            dict(generatorCheck={**self.row["generatorCheck"], "factoryInput": True}),
            dict(generatorCheck={**self.row["generatorCheck"], "hits": 1757}),
            dict(candidateLedgerSha256="e"*64), dict(futureScore={}),
        ]
        for bad in edits:
            with self.subTest(changed=bad), self.assertRaises(ValueError):
                self.validate(**bad)
        self.ledger["events"].append("post-selection")
        with self.assertRaisesRegex(ValueError, "TRIAL_LEDGER"):
            self.validate()

    def test_strict_json_and_registered_exact_bounds(self):
        for raw in (b'{"state":1,"state":1}', b'{"count":Infinity}', b'[1e999]', b'[NaN]'):
            with self.assertRaises(ValueError):
                audit.parse(raw)
        self.assertLess(audit.lower(17, 20), .70)
        self.assertGreaterEqual(audit.lower(18, 20), .70)
        self.assertAlmostEqual(1 - .05**(1/60), audit.upper(0, 60), places=12)


if __name__ == "__main__":
    unittest.main()
