"""Read-only verification of one completed single-volume job and negative copies in memory."""
from copy import deepcopy
import io
import os
from pathlib import Path
import unittest
import warnings
import zipfile
import verify_export as audit


class TestExport(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.path = Path(os.environ['REV35_REPORT_ZIP'])
        cls.apk = Path(os.environ['REV35_INSPECTION_APK'])
        cls.commit = os.environ['REV35_EXPECT_COMMIT']
        cls.index = cls.path.with_name('index.json')

    def test_real_job(self):
        result = audit.verify(self.path, self.commit, self.apk, self.index)
        self.assertEqual(result['catalog']['executed'], 96)
        self.assertFalse(result['catalog']['domainAllPassed'])
        self.assertGreater(len(result['catalog']['failures']), 0)
        self.assertEqual(result['build']['role'], 'INSPECTION')
        self.assertTrue(result['singleIndexChecked'])

    def test_foreign_build_and_wrong_apk(self):
        with zipfile.ZipFile(self.path) as z:
            m = audit.parse(z.read('source-manifest.json'))
        with self.assertRaisesRegex(ValueError, 'wrong expected commit'):
            audit.verify_build(m, audit.ORIGINAL, None)
        with self.assertRaisesRegex(ValueError, 'wrong installed APK'):
            audit.verify_build(m, self.commit, self.index)
        m['rev35Fingerprint'] = 'a' * 64
        with self.assertRaisesRegex(ValueError, 'build fingerprint'):
            audit.verify_build(m, self.commit, self.apk)

    def test_duplicate_and_truncated_member(self):
        raw = self.path.read_bytes()
        with self.assertRaises(zipfile.BadZipFile):
            zipfile.ZipFile(io.BytesIO(raw[:-32]))
        copy = io.BytesIO(raw)
        with warnings.catch_warnings(), zipfile.ZipFile(copy, 'a') as z:
            warnings.simplefilter('ignore', UserWarning)
            z.writestr('source-manifest.json', b'{}')
        with zipfile.ZipFile(copy) as z, self.assertRaisesRegex(ValueError, 'member set'):
            audit.verify_members(z)

    def test_inner_change_with_valid_zip_crc(self):
        copy = io.BytesIO()
        name = 'runtime-version-calendar-r35.json'
        with zipfile.ZipFile(self.path) as z, zipfile.ZipFile(copy, 'w') as bad:
            for n in z.namelist():
                data = z.read(n)
                if n == name:
                    data = b'[' + data[1:]
                bad.writestr(n, data)
        with zipfile.ZipFile(copy) as z, self.assertRaisesRegex(ValueError, 'member digest'):
            audit.verify_members(z)

    def test_changed_version_and_missing_table(self):
        with zipfile.ZipFile(self.path) as z:
            obj = audit.parse(z.read('runtime-version-calendar-r35.json'))
            m = audit.parse(z.read('source-manifest.json'))
            r = audit.parse(z.read('R30_REPORT.json'))
        obj['rev35']['commit'] = obj['original']['commit']
        with self.assertRaisesRegex(ValueError, 'version filter'):
            audit.primary(obj, m)
        r['researchTables'].pop()
        with self.assertRaisesRegex(ValueError, 'logical page list'):
            audit.objects(r)

    def test_catalog_result_cannot_change_failure_to_success(self):
        with zipfile.ZipFile(self.path) as z:
            report = audit.parse(z.read('R30_REPORT.json'))
            source = report['snapshotWatermark']['sourceManifest']
            s = audit.parse(z.read('R31_SEMANTIC_RECEIPT.json'))
            changed = deepcopy(s)
            key = next(k for k, v in changed['checks'].items() if v['health'] == 'FAIL')
            changed['checks'][key]['health'] = 'PASS'
            with self.assertRaisesRegex(ValueError, 'result changed'):
                audit.catalog(z, changed, source)
            del s['checks']['RSEC-018']
            with self.assertRaisesRegex(ValueError, 'missing legacy check'):
                audit.catalog(z, s, source)

    def test_duplicate_json(self):
        with self.assertRaisesRegex(ValueError, 'duplicate JSON key'):
            audit.parse('{"n":2,"n":3}')


if __name__ == '__main__':
    unittest.main()
