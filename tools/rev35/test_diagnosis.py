"""Counterexamples operate on detached documents only. Never rewrite either ZIP."""
from copy import deepcopy
import os
from pathlib import Path
import unittest
import zipfile

import verify_diagnosis as reader


class TestDiagnosis(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.one, cls.two, cls.apk, cls.checks = [Path(os.environ[k]) for k in
            ('REV35_REPORT_ZIP', 'REV35_REPORT_SECOND', 'REV35_INSPECTION_APK', 'REV35_CHECKS')]
        cls.commit = os.environ['REV35_EXPECT_COMMIT']
        cls.digest, cls.rules = reader.definitions(cls.commit)
        cls.docs = []
        for path in (cls.one, cls.two):
            with zipfile.ZipFile(path) as z:
                cls.docs.append(reader.audit.parse(z.read('R30_REPORT.json')))

    def test_real_publications(self):
        pair = reader.compare(self.one, self.two, self.apk, self.checks, self.commit)
        self.assertEqual(pair['registrySha256'], self.digest)
        left, right = pair['originalAndRetest']
        self.assertNotEqual(left['zip'], right['zip'])
        self.assertNotEqual(left['job'], right['job'])
        for view in [left, right]:
            self.assertEqual([r['rule'] for r in view['findings']], reader.NAMES)
            self.assertEqual(view['coverage'], 'RECORDED_UNVALIDATED')

    def reject(self, modify, error):
        # Synchronize both displayed copies so the independent comparison against
        # the detached facts or registry must find the error by itself.
        doc = deepcopy(self.docs[0])
        chapter = doc['chapters'][11]
        modify(doc, doc['diagnosis'], chapter['completeSnapshotEvidenceR31'])
        chapter['diagnosis'] = deepcopy(doc['diagnosis'])
        with self.assertRaisesRegex(ValueError, error):
            reader.inspect(doc, self.rules)

    def test_one_empty_capture_cannot_hide_a_missing_writer_sample(self):
        def change(_, diagnosis, capture):
            capture['facts'].update(writerWindows=0, writerHardViolations=0)
            diagnosis['findings'][0].update(status='CLEAR_IN_CAPTURED_SCOPE')
        self.reject(change, 'WRITER_HARD expected UNKNOWN')

    def test_one_mutation_per_rule(self):
        for i, key in enumerate(reader.NAMES):
            with self.subTest(rule=key):
                self.reject(lambda _, d, c: d['findings'][i]['evidence'].update(source='other'), 'source ' + key)

    def test_mutations_against_registry(self):
        for field in ['card', 'code', 'file', 'method', 'instruction', 'verification', 'currentRepairCards']:
            self.reject(lambda _, d, c: d['findings'][3]['action'].update({field: 'other'}), 'wrong owner or action')
        self.reject(lambda _, d, c: d['findings'][0].update(scope='QUALIFIED'), 'authority')
        self.reject(lambda _, d, c: d['findings'][9].update(refutedBy='other'), 'condition')
        self.reject(lambda _, d, c: d['findings'][2].update(conclusion='PASS'), 'conclusion')
        self.reject(lambda _, d, c: d['findings'][2].update(strength='PASS'), 'strength')

    def test_shifted_boundary_and_reused_report(self):
        with self.assertRaises(ValueError):
            reader.compare(self.one, self.one, self.apk, self.checks, self.commit)
        self.reject(lambda _, d, c: c.update(snapshotWatermark={'factsReadAt': -1}), 'cross-snapshot')
        self.reject(lambda _, d, c: d['findings'][12]['evidence'].update(snapshotWatermark={'a': 0}), 'source')
        self.reject(lambda _, d, c: d['findings'].__setitem__(4, d['findings'][3]), 'mismatched rule')

    def test_missing_inputs_and_total_changes(self):
        self.reject(lambda _, d, c: c.update(sourceErrors=['missing']), 'source errors')
        self.reject(lambda _, d, c: c['facts'].update(confirmedPackets=123456), 'CONFIRM_EVIDENCE')
        self.reject(lambda _, d, c: d.update(actionableRules=17), 'action coverage')
        self.reject(lambda _, d, c: d.update(detectedOrReview=17), 'totals')
        for item in [True, False, -1, float('nan'), float('inf'), '0', 0.25, 2**63]:
            self.assertIsNone(reader.count(item))

    def test_coverage_cannot_become_acceptance(self):
        def change(doc, d, capture):
            m = next(row for row in doc['metricResults'] if row['id'] == 'M31')
            m.update(status='PASS')
        self.reject(change, 'coverage is not acceptance')
