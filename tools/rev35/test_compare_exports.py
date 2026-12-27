"""Negative controls on two real single-volume jobs. No source archives are rewritten."""
import os
from pathlib import Path
import shutil
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import compare_exports as compare
import verify_export as audit


class TestPair(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.first, cls.second, cls.apk, cls.checks = [
            Path(os.environ[n]) for n in ('REV35_REPORT_ZIP', 'REV35_REPORT_SECOND',
                                           'REV35_INSPECTION_APK', 'REV35_CHECKS')]
        cls.commit = os.environ['REV35_EXPECT_COMMIT']

    def test_reuse_and_mixed_index(self):
        with self.assertRaisesRegex(ValueError, 'same input'):
            compare.compare(self.first, self.first, self.commit, self.apk, self.checks)
        with tempfile.TemporaryDirectory() as tmp:
            copy = Path(tmp) / self.first.name
            shutil.copy(self.first, copy)
            shutil.copy(self.first.with_name('index.json'), copy.with_name('index.json'))
            with self.assertRaisesRegex(ValueError, 'reused job'):
                compare.compare(self.first, copy, self.commit, self.apk, self.checks)
        with self.assertRaisesRegex(ValueError, 'index identity'):
            audit.verify(self.first, self.commit, self.apk, self.second.with_name('index.json'))

    def test_mixed_source_and_original_check_spec(self):
        with tempfile.TemporaryDirectory() as tmp:
            wrong = Path(tmp) / 'checks.csv'
            wrong.write_bytes(self.checks.read_bytes().replace(b'RSEC-001', b'RSEC-501'))
            with self.assertRaisesRegex(ValueError, 'unrecognized Rev34'):
                compare.plan(wrong)
        with self.assertRaisesRegex(ValueError, 'wrong expected commit'):
            compare.reopen(self.first, audit.ORIGINAL, self.apk, compare.plan(self.checks))

    def test_exact_address_and_missing_digest(self):
        for source in [self.first, self.second]:
            with zipfile.ZipFile(source) as z:
                manifest = audit.parse(z.read('R30_REPORT.json'))['snapshotWatermark']['sourceManifest']
                receipt = audit.parse(z.read('R31_SEMANTIC_RECEIPT.json'))
                unsigned = receipt.copy()
                del unsigned['readableSha256R35']
                with self.assertRaisesRegex(ValueError, 'readable'):
                    audit.catalog(z, unsigned, manifest)
                read = z.read
                original = read('REPORT_DETAILS.txt')
                for marker, replacement in [(b'.jsonl#L', b'.jsonl#L99'),
                                             (b'{"kind":"check_result"', b'{"kind":"check_result" ')]:
                    with self.subTest(job=receipt['jobId'], marker=marker):
                        altered = original.replace(marker, replacement, 1)
                        self.assertNotEqual(original, altered)
                        updated = dict(receipt, readableSha256R35=audit.sha(altered))
                        with patch.object(z, 'read', side_effect=lambda n: altered if n == 'REPORT_DETAILS.txt' else read(n)):
                            with self.assertRaisesRegex(ValueError, 'readable'):
                                audit.catalog(z, updated, manifest)

    def test_each_required_body_is_indispensable(self):
        keys = [k for k, row in compare.plan(self.checks).items() if row['复测要点'].startswith('双导出')]
        self.assertEqual(13, len(keys))
        with zipfile.ZipFile(self.second) as z:
            read = z.read
            original = read('REPORT_DETAILS.txt')
            lines = original.split(b'\n')
            manifest = audit.parse(z.read('R30_REPORT.json'))['snapshotWatermark']['sourceManifest']
            receipt = audit.parse(z.read('R31_SEMANTIC_RECEIPT.json'))
            for k in keys:
                with self.subTest(key=k):
                    prefix = ('{"kind":"check_result","id":"' + k + '"').encode()
                    kept = [line for line in lines if not line.startswith(prefix)]
                    self.assertEqual(len(lines) - 1, len(kept))
                    body = b'\n'.join(kept)
                    updated = dict(receipt, readableSha256R35=audit.sha(body))
                    with patch.object(z, 'read', side_effect=lambda n: body if n == 'REPORT_DETAILS.txt' else read(n)):
                        with self.assertRaisesRegex(ValueError, 'readable body count'):
                            audit.catalog(z, updated, manifest)
                    print('OMISSION_REJECTED', k, audit.sha(body))

    def test_distinct_identity_and_failure_observations(self):
        value = compare.compare(self.first, self.second, self.commit, self.apk, self.checks)
        self.assertEqual(96, len(value['observations']))
        self.assertEqual(13, len(value['dualExportKeys']))
        for side in ('first', 'second'):
            self.assertEqual(96, value[side]['outcomes']['executed'])
            failed = {k for k, row in value['observations'].items() if row[side]['check_result']['health'] == 'FAIL'}
            refs = [r for row in value['observations'].values() for r in row[side]['check_result']['references']]
            self.assertTrue(refs)
            self.assertTrue(all(r['name'] == f"report-text-{r['sha256']}.txt" and r['bytes'] > 0 for r in refs))
            self.assertTrue(failed)
            self.assertEqual(failed, set(value[side]['outcomes']['failures']))
            self.assertEqual('INSPECTION', value[side]['build']['role'])
        self.assertNotEqual(value['first']['job'], value['second']['job'])


if __name__ == '__main__':
    unittest.main()
