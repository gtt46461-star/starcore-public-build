"""Pure parser and rejection tests. Nothing here invokes a successful Android verifier."""
import io
import json
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

import apk_check as a

H = 'c'*64
CODE = 577311423
LABEL = 'R34.2-B12-2026-12-31-577311423'
CERT_TEXT = 'Verifies\nNumber of signers: 1\nSigner #1 certificate SHA-256 digest: '+a.CERT+'\n'
BADGING = (f"package: name='{a.APP}' versionCode='{CODE}' versionName='{LABEL}' compileSdkVersion='36'\n"
           "sdkVersion:'21'\ntargetSdkVersion:'28'\n")
TREE = 'N: android=http://schemas.android.com/apk/res/android\n  E: manifest\n    E: application (line=21)\n'


def encode(d):
    return json.dumps(d).encode()


def pins(**changes):
    d = dict(schema='STARCORE_S08_APK_PINS_1', sourceCommit='1'*40, sourceTree='2'*40, planCommit='3'*40,
             controllerCommit='4'*40, certificateSha256=a.CERT, manifestSha256='d'*64,
             previousSha256=H, w09LockSha256=H, trainingRuleSha256=H, planSealSha256=H, ciRun='1',
             previousVersion=577311414, versionCode=CODE, tools={k:H for k in a.FILES},
             versionCeilings=dict(source=577311422, overlay=577311414, release=577311293, reserved=0, installed=0))
    return dict(d, **changes)


def read(d):
    raw = encode(d)
    return a.validate_pins(raw, a.sha(raw))


class Offline(unittest.TestCase):
    def test_pin_bytes(self):
        self.assertEqual(read(pins())['versionCode'], CODE)
        with self.assertRaisesRegex(a.Reject, 'EXTERNAL_PIN'):
            a.validate_pins(encode(pins()), H)
        with self.assertRaisesRegex(a.Reject, 'DUPLICATE_JSON_KEY'):
            a.parse(b'{"versionCode":1,"versionCode":2}')

    def test_ceilings(self):
        for k in pins()['versionCeilings']:
            with self.subTest(k=k), self.assertRaises(a.Reject):
                read(pins(versionCeilings=dict(pins()['versionCeilings'], **{k:CODE})))
        for n in (True, 577311421, 577311422, 1000000000, float(CODE)):
            with self.subTest(n=n), self.assertRaises(a.Reject):
                read(pins(versionCode=n))
        with self.assertRaises(a.Reject):
            read(pins(previousVersion=577311422))

    def test_signer_parser(self):
        a.signer(CERT_TEXT)
        for out in (CERT_TEXT.replace(a.CERT, H), CERT_TEXT.replace('Verifies','DOES NOT VERIFY'),
                    CERT_TEXT.replace('signers: 1','signers: 2'), CERT_TEXT.replace('#1','#2'),
                    CERT_TEXT + 'Signer #2 certificate SHA-256 digest: '+a.CERT+'\n', ''):
            with self.assertRaises(a.Reject):
                a.signer(out)

    def test_metadata(self):
        self.assertEqual(a.metadata(BADGING, TREE, CODE, LABEL), LABEL)
        for text in (BADGING.replace(a.APP,a.APP+'.inspection'), BADGING.replace(str(CODE),'577311422',1),
                     BADGING.replace(LABEL,'wrong'), BADGING.replace("'21'","'23'"), BADGING.replace("'28'","'29'"),
                     BADGING.replace("'36'","'35'"), BADGING + 'application-debuggable\n', BADGING*2,
                     BADGING.replace("name=", "split='base' name=")):
            with self.assertRaises(a.Reject):
                a.metadata(text, TREE, CODE, LABEL)

    def test_xmltree(self):
        a.metadata(BADGING, TREE+'      A: android:debuggable(0x0101000f)=false\n', CODE, LABEL)
        for attr in ('android:testOnly(0x01010272)=true', 'android:debuggable(0x0101000f)=0xffffffff',
                     'android:versionCodeMajor=1', 'android:isSplitRequired=true', 'split="config"'):
            with self.assertRaises(a.Reject):
                a.metadata(BADGING, TREE+'      A: '+attr+'\n', CODE, LABEL)

    def test_stale_multidex(self):
        def check(name, second):
            with ZipFile(io.BytesIO(),'w') as z:
                z.writestr('classes.dex',b'dex\n'+LABEL.encode())
                z.writestr(name,second)
                a.dex(z,LABEL)
        check('classes2.dex',b'dex\n')
        for n, data in [('classes2.dex',b'dex\nR34.2-B12-2026-12-28-577311422'),
                        ('classes2.dex', b'bad'), ('classes3.dex',b'dex\n')]:
            with self.assertRaises(a.Reject):
                check(n,data)

    def test_missing_sdk(self):
        with tempfile.TemporaryDirectory() as folder, self.assertRaisesRegex(a.Reject, 'FILE'):
            a.check_tools(Path(folder).resolve(), pins())

    def test_label(self):
        m = dict(applicationId=a.APP, versionCode=CODE, versionName=LABEL, compileSdk=36, minSdk=21,
                 targetSdk=28, schema={'userVersion':36}, databaseName='binance_k3_nova_one_pro_v57.db',
                 releaseMode='CONTROLLED_CANDIDATE_MODEL_NOT_PROVEN', gameCode='Binance1-PK10')
        raw=encode(m)
        self.assertEqual(a.manifest(raw, pins(manifestSha256=a.sha(raw))), LABEL)
        for patch in [dict(versionName=LABEL.replace('12-31','02-31')), dict(versionCode=CODE-1),
                      dict(schema={'userVersion':37}), dict(versionName=LABEL[:-1]+'2')]:
            raw=encode(dict(m,**patch))
            with self.assertRaises(ValueError):
                a.manifest(raw,pins(manifestSha256=a.sha(raw)))


if __name__ == '__main__':
    unittest.main(verbosity=2)
