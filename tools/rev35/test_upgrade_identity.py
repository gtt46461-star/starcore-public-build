"""Isolated version, build role and predecessor rejection cases. No signing."""
import hashlib
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT/'tools/r344'))
import overlay_identity24 as overlay
import wave_identity24 as wave

PLAN = '932a83f347b49353f8639c205fcf583885ea9213'
SUM = '16f8ee759565eccebbb9d38876e68d09abad339330c7b379dd7cce5a6e39e4d6'
CONTRACT = '0cbc3c40486fe62eaee7b86bbc0de3b50fb0b4f005d70f705471080c69444df6'
sha = lambda data: hashlib.sha256(data).hexdigest()


class Upgrade(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        (self.root/'release').mkdir()
        (self.root/'release/repair_wave.txt').write_text('W10\n')
        self.manifest = self.root/'release/release_manifest.json'
        self.base = json.loads((ROOT/'release/release_manifest.json').read_bytes())
        self.set_version(577311422)
        self.binding = self.root/'W10/binding.json'
        self.binding.parent.mkdir()
        self.pin = dict(planCommit=PLAN, planSha256=SUM, contractSha256=CONTRACT,
                        repairWave='W10', transportStage='B12', parentReceipt='f'*64)
        self.env = dict(STARCORE_W_BINDING=str(self.binding), PLAN_COMMIT=PLAN, PLAN_SUM=SUM,
                        CONTRACT_SUM=CONTRACT, APP_COMMIT='a'*40, APP_TREE='b'*40,
                        W='W10', PARENT_LOCK_SUM='f'*64)

    def set_version(self, code):
        name = f'R34.2-B12-2026-12-28-{code}'
        m = dict(self.base, versionCode=code, versionName=name)
        self.manifest.write_text(json.dumps(m))
        field = dict(sourceCommit='a'*40, sourceTree='b'*40, repairBatch='B11', transportStage='B12',
                     applicationId=m['applicationId'], versionCode=code, versionName=name)
        self.doc = dict(source_commit='a'*40, source_tree='b'*40, source_dirty=False,
                        postDeliveryRepair=dict(versionCode=577311293), fieldRepair211=field)

    def read_overlay(self):
        env = dict(R24_OVERLAY_SOURCE='a'*40, R24_OVERLAY_TREE='b'*40, R24_OVERLAY_PLAN=PLAN,
                   R13_EXPECTED_CERT_SHA256=overlay.CERT, R24_OVERLAY_MANIFEST=sha(self.manifest.read_bytes()))
        with patch('subprocess.check_output', side_effect=[b'a'*40,b'b'*40,b'']):
            return overlay.checked(self.doc, self.root, env)

    def test_installation_is_newer_than_the_delivered_421(self):
        self.assertGreater(self.base['versionCode'], 577311421)
        self.assertTrue(self.base['versionName'].endswith('-'+str(self.base['versionCode'])))
        self.assertEqual('com.starcore.research.r13', self.base['applicationId'])
        self.assertEqual(36, self.base['schema']['userVersion'])

    def test_same_version_and_intermediate_rebuilds_cannot_cover_421(self):
        for code in (577311298,577311413,577311414,577311415,577311416,577311417,577311418,577311419,577311420,577311421):
            self.set_version(code)
            with self.subTest(code=code),self.assertRaises(ValueError):
                self.read_overlay()
        self.set_version(577311422)
        private=self.read_overlay()['overlayVerification']
        self.assertFalse(private['publishable'])
        self.assertIsNone(private['publishedWave'])
        self.assertIsNone(private['predecessorLock'])
        self.assertFalse(private['independentFuture'])
        self.assertFalse(private['formalSettlement'])
        self.assertEqual(577311422, private['versionCode'])

    def test_delivered_overlay_cannot_be_reissued_as_a_new_wave(self):
        self.set_version(577311421)
        with self.assertRaisesRegex(ValueError, 'VERSION'):
            wave.attach(self.doc,self.pin,self.env)

    def test_w_candidate_cannot_ingest_either_private_role(self):
        for role in ('inspectionOnly','overlayVerification'):
            with self.subTest(role=role), self.assertRaises(ValueError):
                wave.attach(dict(self.doc, **{role:{}}), self.pin, self.env)

    def test_replacing_both_environment_and_binding_cannot_select_another_plan(self):
        for field, name in [('planCommit','PLAN_COMMIT'), ('planSha256','PLAN_SUM'), ('contractSha256','CONTRACT_SUM')]:
            replacement = '3' * len(self.pin[field])
            with self.subTest(field=field),self.assertRaises(ValueError):
                wave.attach(self.doc,dict(self.pin,**{field:replacement}),dict(self.env,**{name:replacement}))

    def test_w10_requires_prior_originals_not_just_a_matching_digest_string(self):
        self.binding.write_text(json.dumps(self.pin))
        with patch.dict(os.environ,self.env,clear=True),self.assertRaises(ValueError):
            wave.checked(self.doc,self.root)


    def test_old_names_or_non_integer_codes_cannot_rebind_an_overlay(self):
        for code in (577311422.0,2100000001):
            self.set_version(code)
            with self.subTest(code=code), self.assertRaises(ValueError):
                self.read_overlay()
        self.set_version(577311422)
        m = json.loads(self.manifest.read_bytes())
        self.doc['fieldRepair211']['versionName'] = m['versionName'] = 'R34.2-B12-2026-12-27-577311414'
        self.manifest.write_text(json.dumps(m))
        with self.assertRaises(ValueError):
            self.read_overlay()

    def test_first_wave_has_no_predecessor_and_consumes_only_the_first_binding(self):
        (self.root/'release/repair_wave.txt').write_text('W01\n')
        first = self.root/'W01/binding.json'
        first.parent.mkdir()
        one = dict(self.pin, repairWave='W01', parentReceipt=None)
        first.write_text(json.dumps(one))
        env = dict(self.env, W='W01', PARENT_LOCK_SUM='', STARCORE_W_BINDING=str(first))
        with patch.dict(os.environ,env,clear=True),patch.object(wave,'verify_published') as verifier:
            self.assertEqual(one, wave.checked(self.doc, self.root)['repairWaveR344'])
            verifier.assert_not_called()
            first.write_text('{"repairWave":"W01",'+json.dumps(one)[1:])
            with self.assertRaisesRegex(ValueError,'DUPLICATE_FIELD'):
                wave.checked(self.doc, self.root)

    def local_fixture(self):
        # These are deliberately invalid publication bytes. Only unit tests
        # for the adapter stub the independent verifier's response.
        result=[]
        for i in range(1,10):
            key = 'W%02d' % i
            directory = self.root/key
            directory.mkdir()
            for name in wave.ORIGINALS:
                (directory/name).write_text(json.dumps(dict(fixture=key,identity=dict(version=577311300+i))))
            digest = sha((directory/'published.lock.json').read_bytes())
            result.append(dict(wave=key, deliveryState='PUBLISHED_READBACK', publishedLock=digest,
                               result='RECEIPT_INTEGRITY_AND_JOINS_OK', androidApkVerification='VERIFIED'))
        self.pin['parentReceipt'] = self.env['PARENT_LOCK_SUM'] = digest
        self.binding.write_text(json.dumps(self.pin))
        return result

    def test_every_predecessor_and_verified_android_readback_is_required(self):
        rows = self.local_fixture()
        with patch.dict(os.environ,self.env,clear=True),patch.object(wave,'verify_published') as verifier:
            verifier.return_value = rows
            self.assertEqual(self.pin, wave.checked(self.doc,self.root)['repairWaveR344'])
            verifier.assert_called_once_with(self.root,self.root,'W09')
            for bad in [rows[1:],list(reversed(rows))] + [
                    [dict(rows[0], **{key:val})]+rows[1:] for key,val in [
                        ('publishedLock','0'*64), ('deliveryState','CANDIDATE_ONLY'),
                        ('result','PARTIAL'), ('androidApkVerification','NOT_RUN')]]:
                verifier.return_value = bad
                with self.assertRaises(ValueError):
                    wave.checked(self.doc,self.root)
            verifier.return_value = rows
            (self.root/'W09/receipt.json').write_text(json.dumps({'identity':{'version':self.doc['fieldRepair211']['versionCode']}}))
            with self.assertRaisesRegex(ValueError,'PREDECESSOR_VERSION'):
                wave.checked(self.doc,self.root)

    def test_prior_lock_replacement_or_missing_receipt_stops_before_review(self):
        self.local_fixture()
        with patch.dict(os.environ,self.env,clear=True),patch.object(wave,'verify_published') as verifier:
            dest = self.root/'W02/receipt.json'
            dest.unlink()
            with self.assertRaisesRegex(ValueError,'MISSING_OR_ALIASED'):
                wave.checked(self.doc,self.root)
            dest.symlink_to(self.root/'W01/receipt.json')
            with self.assertRaisesRegex(ValueError,'ALIASED'):
                wave.checked(self.doc,self.root)
            dest.unlink()
            dest.write_text('{}')
            (self.root/'W09/published.lock.json').write_text('replaced')
            with self.assertRaisesRegex(ValueError,'LOCK'):
                wave.checked(self.doc,self.root)
            verifier.assert_not_called()

    def test_concurrent_change_is_rejected_even_after_external_success(self):
        rows = self.local_fixture()
        def change_original(*args):
            (self.root/'W03/candidate.lock.json').write_text('replaced')
            return rows
        with patch.dict(os.environ,self.env,clear=True),patch.object(wave,'verify_published',change_original):
            with self.assertRaisesRegex(ValueError,'CHAIN_CHANGED'):
                wave.checked(self.doc,self.root)


if __name__ == '__main__':
    unittest.main()
