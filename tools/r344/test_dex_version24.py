from io import BytesIO
import unittest
from zipfile import ZipFile
from verify_dex_version24 import verify


class DexClosure(unittest.TestCase):
    release = dict(versionCode=577311307, versionName='R34.2-B12-2026-12-16-577311307')
    old = b'R34.2-B12-2026-12-15-577311300'
    current = release['versionName'].encode()

    def build(self, *items):
        output = BytesIO()
        with ZipFile(output, 'w') as apk:
            for name, payload in items:
                apk.writestr(name, b'dex\n039\0' + payload)
        return output

    def testVersionInSecondaryDex(self):
        apk = self.build(('classes.dex', b'other'), ('classes2.dex', self.current + b'-inspection'))
        self.assertEqual(dict(verified=self.release['versionName'], files=2), verify(apk, self.release))

    def testOldLiteralInAnotherDexIsNotHiddenByNewBuildConfig(self):
        apk = self.build(('classes.dex', self.current), ('classes11.dex', b'text-' + self.old))
        with self.assertRaisesRegex(ValueError, 'STALE_DEX_LABEL classes11'):
            verify(apk, self.release)

    def testMissingWrongInputAndUnexpectedPath(self):
        for item, reason in [(('classes.dex', b''), 'LABEL_MISSING'),
                             (('classes2.dex', self.current), 'LABEL_MISSING'),
                             (('nested/classes.dex', self.current), 'AMBIGUOUS_DEX')]:
            with self.assertRaisesRegex(ValueError, reason):
                verify(self.build(item), self.release)
        with self.assertRaisesRegex(ValueError, 'INVALID_RELEASE_LABEL'):
            verify(self.build(('classes.dex', self.current)), dict(self.release, versionCode=577311308))


if __name__ == '__main__':
    unittest.main()
