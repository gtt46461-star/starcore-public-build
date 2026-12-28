"""Run on an Android install receipt and on the independent host-reader receipt."""
from copy import deepcopy
from pathlib import Path
import os
import unittest
import zipfile

import verify_export as audit


class InstallationReceipt(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.path = Path(os.environ['REV35_REPORT_ZIP'])
        cls.apk = Path(os.environ['REV35_INSPECTION_APK'])
        cls.commit = os.environ['REV35_EXPECT_COMMIT']
        with zipfile.ZipFile(cls.path) as z:
            cls.source = audit.parse(z.read('source-manifest.json'))
            cls.complete = audit.parse(z.read(audit.MANIFEST).splitlines()[-1])['checks_complete']

    def test_actual_installation_branch(self):
        observed = audit.verify_build(self.source, self.commit, self.apk)
        installed = self.source['verifiedInstallationR341']
        self.assertEqual(observed['identity'], installed['state'])
        if installed['state'] == 'VERIFIED_INSTALLATION':
            self.assertNotIn('signingCertificateState', self.source)
            self.assertEqual(observed['certificateState'], 'VERIFIED_INSTALLATION')
            self.assertEqual(observed['certificateSha256'], installed['certificateSha256'])
        else:
            self.assertEqual(observed['certificateState'], 'MATCHED_RUNTIME_FINGERPRINT_UNAVAILABLE')
            self.assertNotIn('certificateSha256', observed)

    def test_cross_installation_and_absent_proof(self):
        for key, value in [('state', 'UNEXAMINED'), ('sourceCommit', '1' * 40),
                           ('certificateSha256', '1' * 64), ('installedVersionCode', 1234),
                           ('releaseManifestSha256', '2' * 64), ('apkSha256', '3' * 64)]:
            with self.subTest(key=key):
                changed = deepcopy(self.source)
                changed['verifiedInstallationR341'][key] = value
                with self.assertRaisesRegex(ValueError, 'installation'):
                    audit.verify_build(changed, self.commit, None)
        altered = deepcopy(self.source)
        if 'signingCertificateState' in altered:
            del altered['signingCertificateState']
        else:
            altered['signingCertificateState'] = 'MATCHED_RUNTIME_FINGERPRINT_UNAVAILABLE'
        with self.assertRaisesRegex(ValueError, 'installation'):
            audit.verify_build(altered, self.commit, None)

    def test_installation_cannot_override_missing_checks(self):
        with zipfile.ZipFile(self.path) as z:
            if self.complete:
                self.assertTrue(audit.verify_members(z))
            else:
                with self.assertRaisesRegex(ValueError, 'incomplete archive'):
                    audit.verify_members(z)


if __name__ == '__main__':
    unittest.main()
