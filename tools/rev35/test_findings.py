"""Negative controls mutate detached records only. Both original report archives stay closed."""
from copy import deepcopy
import json
import os
from pathlib import Path
import unittest

import compare_exports
import verify_findings as reader


class TestFindings(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.one, cls.two, cls.apk, cls.checks = [Path(os.environ[n]) for n in
              ('REV35_REPORT_ZIP', 'REV35_REPORT_SECOND', 'REV35_INSPECTION_APK', 'REV35_CHECKS')]
        cls.commit = os.environ['REV35_EXPECT_COMMIT']
        cls.specs = compare_exports.plan(cls.checks)
        cls.left = reader.read(cls.one)
        cls.right = reader.read(cls.two)

    def test_both_publications_and_their_real_failures(self):
        joined = reader.compare(self.one, self.two, self.apk, self.checks, self.commit)
        a, b = joined['originalAndRetest']
        self.assertNotEqual(a['zip'], b['zip'])
        self.assertNotEqual(a['job'], b['job'])
        for view in (a, b):
            self.assertEqual(len(view['originals']), 14)
            self.assertGreaterEqual(view['receipts'], 14)
            self.assertEqual(view['redline'], 'FAIL')
            self.assertTrue(view['domainFailures'])
            self.assertIn('B14-F020-RUNTIME', view['originals'])
            self.assertTrue(view['first'])

    def reject(self, prefix, alter, reason):
        rows = deepcopy(self.left)
        lines = rows['RSEC-074']['body'].split('\n')
        i = next(n for n, line in enumerate(lines) if line.startswith(prefix + ' '))
        value = reader.audit.parse(lines[i][len(prefix) + 1:])
        alter(value)
        lines[i] = prefix + ' ' + json.dumps(value, ensure_ascii=False)
        rows['RSEC-074']['body'] = '\n'.join(lines)
        with self.assertRaisesRegex(ValueError, reason):
            reader.inspect(rows, self.specs)

    def test_changed_observation_or_counterexample(self):
        for key in ('observation', 'counterEvidence', 'source', 'lower'):
            self.reject('R35_FINDING', lambda m: m['proof'][0].update({key: 'forged'}),
                        'receipt digest|interval')

    def test_foreign_stage_original(self):
        rows = deepcopy(self.left)
        rows['RSEC-052']['body'] = rows['RSEC-053']['body']
        with self.assertRaisesRegex(ValueError, 'stage detail'):
            reader.inspect(rows, self.specs)

    def test_empty_or_rebound_receipts(self):
        self.reject('R35_FINDING', lambda m: m['proof'].clear(), 'absent')
        self.reject('R35_FINDING', lambda m: m['proof'].append(m['proof'][0]), 'reused')
        self.reject('R35_FINDING', lambda m: m.update(owner='other'), 'owner')
        self.reject('R35_FINDING', lambda m: m.update(route='RSEC-052 F03 W04 A12'), 'address')

    def test_wrong_first_or_actions(self):
        self.reject('R35_FINDING', lambda m: m.update(first=['foreign']), 'wrong first')
        self.reject('R35_FIRST', lambda m: m.update(review=[]), 'first review')
        self.reject('R35_FIRST', lambda m: m.update(rollback='proceed'), 'first review')
        self.reject('R35_SCOPE', lambda m: m.update(gaps=['unknown']), 'scope')

    def test_changed_human_text(self):
        rows = deepcopy(self.left)
        rows['RSEC-074']['body'] = rows['RSEC-074']['body'].replace('原因=', '原因=other', 1)
        with self.assertRaisesRegex(ValueError, 'original digest'):
            reader.inspect(rows, self.specs)

    def test_missing_or_repurposed_edge(self):
        for before, after in [('|EXPLAINS|', '|BLOCKS|'), ('|REQUIRES|', '|EXPLAINS|')]:
            rows = deepcopy(self.left)
            rows['RSEC-075']['body'] = rows['RSEC-075']['body'].replace(before, after, 1)
            with self.assertRaisesRegex(ValueError, 'edge digest'):
                reader.inspect(rows, self.specs)

    def test_changed_boundary_cannot_pass(self):
        rows = deepcopy(self.left)
        rows['RSEC-076']['body'] = rows['RSEC-076']['body'].replace('RELEASE_BOUNDARY=false', 'RELEASE_BOUNDARY=true')
        with self.assertRaisesRegex(ValueError, 'release boundary'):
            reader.inspect(rows, self.specs)

    def test_negative_zero_and_line_breaks(self):
        self.assertEqual('8000000000000000', reader.endpoint('-0x0.0p0'))
        self.assertEqual('0', reader.endpoint('0x0.0p0'))
        self.assertEqual('NaN', reader.endpoint('NaN'))
        self.assertNotEqual(reader.checksum('a|b', 'c'), reader.checksum('a', 'b|c'))
        self.assertNotEqual(reader.checksum('a\nb'), reader.checksum('a\\nb'))
