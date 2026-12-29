"""Read-only verification of one completed single-volume job and negative copies in memory."""
from copy import deepcopy
import io
import json
from unittest.mock import patch
import os
import subprocess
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

    def test_r26_reopens_the_same_installed_build_and_all_chapters(self):
        with zipfile.ZipFile(self.path) as z:
            data = z.read('R26_REPORT.json')
            source = audit.parse(z.read('source-manifest.json'))
            receipt = audit.parse(z.read('R31_SEMANTIC_RECEIPT.json'))
        original = audit.verify_legacy(data, source, receipt)
        self.assertIn(original['sections'], (44, 45))
        unbound = dict(receipt)
        unbound.pop('legacyReportSha256R35', None)
        self.assertFalse(audit.verify_legacy(data, source, unbound)['receiptBound'])
        bound = dict(unbound, legacyReportSha256R35=audit.sha(data))
        self.assertTrue(audit.verify_legacy(data, source, bound)['receiptBound'])
        with self.assertRaisesRegex(ValueError, 'R26 receipt digest'):
            audit.verify_legacy(data + b' ', source, bound)
        document = audit.parse(data)
        for mode in ('snapshot', 'one-section', 'apk', 'repeat', 'drop', 'signature', 'status',
                     'clock', 'commit', 'count', 'metric-drop', 'version', 'app', 'registry'):
            with self.subTest(mode=mode):
                copy = deepcopy(document)
                sections = copy['sections']
                ids = {row['sectionId']: row for row in sections}
                app = ids['BUILD_IDENTITY']['metricResults']
                if mode == 'snapshot':
                    copy['snapshotHash'] = 'x' * 64
                elif mode == 'one-section':
                    sections[-1]['sourceSnapshotId'] = 'x' * 64
                elif mode == 'apk':
                    sections[3]['apkHash'] = 'x' * 64
                elif mode == 'repeat':
                    sections[-1] = deepcopy(sections[0])
                elif mode == 'drop':
                    sections.pop()
                    copy.update(expectedSections=len(sections), exportedSections=len(sections))
                elif mode == 'signature':
                    app['signature'].update(value='x' * 64, status='OBSERVED')
                elif mode == 'status':
                    app['checkout']['status'] = 'INSUFFICIENT'
                elif mode == 'clock':
                    ids['IDENTITY']['metricResults']['exportedAt']['value'] = True
                elif mode == 'commit':
                    ids['IDENTITY']['metricResults']['repoCommit']['value'] = 'x' * 40
                elif mode == 'count':
                    copy['exportedSections'] += 1
                elif mode == 'metric-drop':
                    del ids['SOURCE']['metricResults']['filesIndexed']
                elif mode == 'version':
                    app['versionCode']['value'] = float(app['versionCode']['value'])
                elif mode == 'app':
                    app['applicationId']['value'] += '.other'
                elif mode == 'registry':
                    copy['metricRegistrySha256'] = 'x' * 64
                with self.assertRaisesRegex(ValueError, 'R26'):
                    audit.verify_legacy(json.dumps(copy).encode(), source, unbound)

    def test_missing_registry_must_withhold_all_five_measures(self):
        metrics = {k: dict(status='INSUFFICIENT', value=None)
                   for k in ('1832Legacy', '299Cards', 'statusCounts', 'P001_P124', 'newCards')}
        empty = dict(status='INSUFFICIENT', metrics=[], metricResults=metrics)
        audit.verify_requirements(empty, {})
        for k, value in zip(metrics, (1832, 299, {}, 124, 128)):
            with self.subTest(k=k), self.assertRaises(ValueError):
                forged = deepcopy(empty)
                forged['metricResults'][k] = dict(status='OBSERVED', value=value)
                audit.verify_requirements(forged, {})

    def registry_fixture(self):
        # An isolated identity fixture is never written to a delivery archive.
        with zipfile.ZipFile(self.path) as z:
            m = audit.parse(z.read('source-manifest.json'))
        with zipfile.ZipFile(self.apk) as apk:
            original = apk.read('assets/r29/legacy_preservation.json')
        stored = audit.parse(original)
        q, cards = stored['requirements'], stored['fileCards']
        statuses = dict(audit.Counter(row['originalStatus'] for row in q))
        payload = dict(schema=stored['schema'], status='RECORDED_NOT_REVERIFIED',
                       assetSha256=audit.sha(original), ledgerComplete=True,
                       requirementsRegistrySha256=stored['requirementsRegistrySha256'],
                       cardsRegistrySha256=stored['cardsRegistrySha256'],
                       requirements=len(q), expectedRequirements=1832,
                       uniqueRequirementIds=len({row['id'] for row in q}), fileCards=len(cards),
                       expectedFileCards=299, cardRequirementLinks=sum(len(c['requirements']) for c in cards),
                       duplicateIds=0, missingStatusOwnerOrEvidencePath=0, unresolvedCardLinks=0,
                       completionClaimsWithoutReceipt=0, regressionReceipts=0, notYetReverified=len(q),
                       byClosure=dict(audit.Counter(row['closure'] for row in q)), byOriginalStatus=statuses)
        metrics = {k: dict(status='OBSERVED' if v is not None else 'INSUFFICIENT', value=v)
                   for k, v in [('1832Legacy', len(q)), ('299Cards', len(cards)), ('statusCounts', statuses),
                                ('newCards', None), ('P001_P124', None)]}
        chapter = dict(status='PARTIAL', expectedRows=1, exportedRows=1, availableRows=1, truncated=False,
                       metrics=[dict(panel_id='r29', key='legacy-preservation', updated_at=12,
                                     payload_json=json.dumps(payload, sort_keys=True, separators=(',', ':')))],
                       metricResults=metrics)
        b = audit.parse(m['rev35Build'])
        cert = audit.sha(b'controlled registry test signer')
        m.pop('signingCertificateState', None)
        m['signingCertificateSha256'] = cert
        m['verifiedInstallationR341'] = dict(state='VERIFIED_INSTALLATION', apkSha256=m['apkSha256'],
                                            sourceCommit=m['sourceCommit'], installedVersionCode=b['versionCode'],
                                            releaseManifestSha256=b['releaseSha256'], certificateSha256=cert)
        fields = ['STARCORE_REPORT_R35_1', audit.PLAN, audit.WAVE, b['wave'], b['app'], str(b['versionCode']),
                  b['sourceCommit'], b['sourceTree'], b['releaseSha256'], m['generatedRuleSha256'],
                  b['clock'], m['apkSha256'], cert, audit.sha(m['rev35Build'].encode())]
        m['rev35Fingerprint'] = audit.sha('|'.join(fields).encode())
        # Exercise the pre-registration contract even with a newer APK.
        m.pop(audit.R26_REGISTRY, None)
        for name in audit.R26_ORIGINALS:
            m['assets'].pop(name, None)
        return chapter, m

    def test_original_trace_and_unified_cards_are_independently_reopened(self):
        chapter, m = self.registry_fixture()
        originals = {}
        with zipfile.ZipFile(self.apk) as apk:
            for name, (size, digest) in audit.R26_ORIGINALS.items():
                if 'assets/' + name in apk.namelist():
                    raw = apk.read('assets/' + name)
                else:
                    # The old inspection APK predates these assets. Use the two pinned originals.
                    raw = subprocess.check_output(['git', 'show', 'HEAD:construction/plans/'
                                                  'STARCORE_R26_MERGED_20261026/registries/' + Path(name).name])
                self.assertEqual((len(raw), audit.sha(raw)), (size, digest))
                originals[name] = raw
                m['assets'][name] = dict(bytes=size, sha256=digest, member='construction-r26-' + digest + '.json')
        registration = audit.r26_registration(*(audit.parse(originals[n]) for n in (audit.R26_TRACE, audit.R26_CARDS)))
        m[audit.R26_REGISTRY] = audit.r26_canonical(registration).decode()
        self.assertEqual(registration['newCards'], dict(unified=128, afterR24=80, A=32, B=32, R24=48, R26=16))
        self.assertEqual(registration['P001_P124'], 124)
        for field in ('newCards', 'P001_P124'):
            chapter['metricResults'][field] = dict(status='OBSERVED', value=registration[field])

        def reopen(c, src, change=None):
            memory = io.BytesIO()
            with zipfile.ZipFile(memory, 'w') as z, warnings.catch_warnings():
                warnings.simplefilter('ignore', UserWarning)
                for name, content in originals.items():
                    member = m['assets'][name]['member']
                    if name == audit.R26_TRACE:
                        if change == 'omitted':
                            continue
                        if change == 'duplicate':
                            z.writestr(member, content)
                        if change == 'substitution':
                            content = bytes([content[0] ^ 1]) + content[1:]
                        if change == 'swapped':
                            content = originals[audit.R26_CARDS]
                    z.writestr(member, content)
            with zipfile.ZipFile(memory) as z:
                audit.reopen_r26_registry(z, src)
            audit.verify_requirements(c, src)

        reopen(chapter, m)
        for change in ('omitted', 'duplicate', 'substitution', 'swapped', 'digest', 'member', 'decimal',
                       'unbound', 'no-ledger', 'no-owner', 'reassigned', 'summary', 'promoted', 'number'):
            with self.subTest(change=change):
                c, src = deepcopy(chapter), deepcopy(m)
                ref = src['assets'][audit.R26_CARDS]
                if change == 'digest':
                    ref['sha256'] = '0' * 64
                elif change == 'member':
                    ref['member'] = 'other.json'
                elif change == 'decimal':
                    ref['bytes'] = float(ref['bytes'])
                elif change == 'unbound':
                    del src[audit.R26_REGISTRY]
                elif change == 'no-ledger':
                    c['metrics'].clear()
                elif change == 'no-owner':
                    del src['verifiedInstallationR341']
                elif change in ('reassigned', 'summary'):
                    counts = c['metricResults']['newCards']['value']
                    counts.update(A=33, B=31)
                    if change == 'summary':
                        src[audit.R26_REGISTRY] = audit.r26_canonical(dict(registration, newCards=counts)).decode()
                elif change == 'promoted':
                    c['status'] = 'PASS'
                elif change == 'number':
                    c['metricResults']['P001_P124']['value'] = 124.0
                with self.assertRaises(ValueError):
                    reopen(c, src, change)

    def test_requirement_registry_must_reopen_the_exact_asset(self):
        chapter, m = self.registry_fixture()
        statuses = chapter['metricResults']['statusCounts']['value']
        audit.verify_requirements(chapter, m)
        for fault in ('missing', 'repeated', 'foreign', 'clock', 'ledger', 'fixed', 'status', 'reassigned',
                      'inflated', 'receipt', 'unavailable', 'invented', 'bool', 'wrong-owner', 'wrong-cert'):
            with self.subTest(fault=fault):
                c, src = deepcopy(chapter), deepcopy(m)
                row, results = c['metrics'][0], c['metricResults']
                record = audit.parse(row['payload_json'])
                if fault == 'missing':
                    c['metrics'].clear()
                elif fault == 'repeated':
                    c['metrics'].append(deepcopy(row))
                elif fault == 'foreign':
                    row['panel_id'] = 'unrelated'
                elif fault == 'clock':
                    row['updated_at'] = True
                elif fault == 'ledger':
                    record['assetSha256'] = '0' * 64
                elif fault == 'fixed':
                    record['byClosure'] = {'VERIFIED': record['requirements']}
                elif fault == 'status':
                    c['status'] = 'PASS'
                elif fault == 'reassigned':
                    a, b = list(statuses)[:2]
                    record['byOriginalStatus'][a] += 1
                    record['byOriginalStatus'][b] -= 1
                    results['statusCounts']['value'] = record['byOriginalStatus']
                elif fault == 'inflated':
                    results['299Cards']['value'] += 1
                elif fault == 'receipt':
                    record['regressionReceipts'] = record['requirements']
                elif fault == 'unavailable':
                    src['verifiedInstallationR341']['state'] = 'UNVERIFIED_IDENTITY'
                elif fault == 'invented':
                    results['P001_P124']['value'] = 124
                elif fault == 'bool':
                    record['ledgerComplete'] = 1
                elif fault == 'wrong-owner':
                    src['verifiedInstallationR341']['sourceCommit'] = '0' * 40
                elif fault == 'wrong-cert':
                    src['verifiedInstallationR341']['certificateSha256'] = '0' * 64
                row['payload_json'] = json.dumps(record, sort_keys=True, separators=(',', ':'))
                with self.assertRaises(ValueError):
                    audit.verify_requirements(c, src)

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

    def test_self_consistent_report_cannot_override_the_supplied_apk(self):
        with zipfile.ZipFile(self.path) as z:
            m = audit.parse(z.read('source-manifest.json'))
        b = audit.parse(m['rev35Build'])
        b['sourceTree'] = 'b' * 40
        raw = json.dumps(b, ensure_ascii=False).encode()
        m['rev35Build'] = raw.decode()
        m['assets']['diagnostics/construction-rev35.json'].update(sha256=audit.sha(raw), bytes=len(raw))
        parts = ['STARCORE_REPORT_R35_1', audit.PLAN, audit.WAVE, b['wave'], b['app'], str(b['versionCode']),
                 b['sourceCommit'], b['sourceTree'], b['releaseSha256'], m['generatedRuleSha256'],
                 b['clock'], m['apkSha256'], m.get('signingCertificateSha256', ''), audit.sha(raw)]
        m['rev35Fingerprint'] = audit.sha('|'.join(parts).encode())
        with self.assertRaisesRegex(ValueError, 'APK original'):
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

    def test_check_bodies_and_contracts_cannot_be_replaced_despite_matching_summary(self):
        with zipfile.ZipFile(self.path) as z:
            source = audit.parse(z.read('R30_REPORT.json'))['snapshotWatermark']['sourceManifest']
            s = audit.parse(z.read('R31_SEMANTIC_RECEIPT.json'))
            read = z.read
            page = next(p for p in z.namelist() if p.startswith('catalog-') and b'"id":"RSEC-001"' in read(p))
            original = read(page)
            for kind, field, replacement in [('check_contract', 'source_method', 'another'),
                    ('check_contract', 'evidence_member', 'missing.db'), ('check_result', 'evidence', '   '),
                    ('check_result', 'evidence', 'replacement with unchanged health')]:
                with self.subTest(kind=kind, field=field, replacement=replacement):
                    line = next(r for r in original.splitlines() if b'"id":"RSEC-001"' in r
                                and r.startswith(('{"kind":"'+kind+'"').encode()))
                    body = json.loads(line)
                    body[field] = replacement
                    changed = original.replace(line, json.dumps(body, ensure_ascii=False, separators=(',', ':')).encode())
                    with patch.object(z, 'read', side_effect=lambda n: changed if n == page else read(n)):
                        with self.assertRaisesRegex(ValueError, 'RSEC-001'):
                            audit.catalog(z, s, source)

    def test_human_copy_cannot_omit_the_catalog_result(self):
        with zipfile.ZipFile(self.path) as z:
            source = audit.parse(z.read('R30_REPORT.json'))['snapshotWatermark']['sourceManifest']
            s = audit.parse(z.read('R31_SEMANTIC_RECEIPT.json'))
            read = z.read
            name = 'REPORT_DETAILS.txt'
            lines = read(name).split(b'\n')
            keep = [l for l in lines if not (l.startswith(b'{"kind":"check_result"') and b'RSEC-001' in l)]
            self.assertLess(len(keep), len(lines))
            with patch.object(z, 'read', side_effect=lambda n: b'\n'.join(keep) if n == name else read(n)):
                with self.assertRaisesRegex(ValueError, 'readable'):
                    audit.catalog(z, s, source)

    def test_both_copies_of_a_page_cannot_hide_a_changed_original(self):
        with zipfile.ZipFile(self.path) as z:
            report = audit.parse(z.read('R30_REPORT.json'))
        page = report['researchTables'][0]
        obj = next(x for x in report['objectIndex']['logicalTables']['objects'] if x['id'] == page['id'])
        page['readFinishedAt'] += 123
        obj['readFinishedAt'] = page['readFinishedAt']
        with self.assertRaisesRegex(ValueError, 'table receipt'):
            audit.objects(report)

    def test_visit_must_belong_to_the_selected_object(self):
        with zipfile.ZipFile(self.path) as z:
            report = audit.parse(z.read('R30_REPORT.json'))
        item = report['objectIndex']['legacyCharts']['objects'][1]
        obs = item['chartObservationR24']
        obs['shown'] = item['shown'] = True
        obs['lastMatchingVisit'] = dict(view='other', displaySha256=obs['displaySha256'],
                                        visibleMarks=1, drawnMarks=1, failure='', sourceCommit=obs['observedBy'])
        with self.assertRaisesRegex(ValueError, 'unverified visit'):
            audit.objects(report)

    def test_probability_wire_checks_original_bytes_and_mass(self):
        import struct
        vector = [0.1] * 10
        digest = audit.sha(struct.pack('>10d', *vector))
        row = dict(probabilityVectorR35=vector, probabilityStateR35='READ_ORIGINAL', probability_hash=digest,
                   probabilityDigestR35=digest, position=1)
        audit.probability('T11', row)
        vector[0] = 0.2
        with self.assertRaisesRegex(ValueError, 'mass'):
            audit.probability('T11', row)
        vector[1] = 0.0
        with self.assertRaisesRegex(ValueError, 'digest'):
            audit.probability('T11', row)
        with self.assertRaisesRegex(ValueError, 'abstention'):
            audit.probability('T03', dict(probabilityStateR35='SKIPPED_GAP', freeze_status='SKIPPED_GAP',
                              n1=0, n2=0, n3=0, act=1, probabilityDigestR35=audit.sha(bytes(80))))

    def test_same_hit_curve_with_revised_underlying_rows(self):
        key = 'r83_act_hit'
        obs = dict(verifiedSource=True, settledWindowR35='7' * 64, windowRowsR35=28, rejectedIssuesR35=0)
        obj = dict(consumed=None)
        obs['originalSha256R35'] = audit.chart_original(key, obs)
        audit.check_source(key, obs, obj)
        obs['settledWindowR35'] = '8' * 64
        with self.assertRaisesRegex(ValueError, 'original window'):
            audit.check_source(key, obs, obj)

    def test_duplicate_json(self):
        with self.assertRaisesRegex(ValueError, 'duplicate JSON key'):
            audit.parse('{"n":2,"n":3}')

    def test_catalog_reopens_the_referenced_original(self):
        with zipfile.ZipFile(self.path) as z:
            receipt = audit.parse(z.read('R31_SEMANTIC_RECEIPT.json'))
            source = audit.parse(z.read('R30_REPORT.json'))['snapshotWatermark']['sourceManifest']
            original = z.open
            refs = [audit.parse(line)['evidence'] for n in z.namelist() if n.startswith('catalog-')
                    for line in z.read(n).split(b'\n') if b'STARCORE_REPORT_REF_CP12' in line]
            self.assertGreater(len(refs), 0)
            name = refs[0].split('|')[1]
            payload = z.read(name)
            def altered(member, *args, **kwargs):
                if member == name:
                    return io.BytesIO(bytes([payload[0] ^ 1]) + payload[1:])
                return original(member, *args, **kwargs)
            with patch.object(z, 'open', side_effect=altered):
                with self.assertRaisesRegex(ValueError, 'body reference'):
                    audit.catalog(z, receipt, source)

    def test_inline_references_require_a_valid_utf8_primary(self):
        with zipfile.ZipFile(io.BytesIO(), 'w') as z:
            for data in ['数字'.encode() * 20000, b' \r\n\t', b'\xff', b'']:
                digest = audit.sha(data)
                name = 'report-text-' + digest + '.txt'
                token = f'\x1eSTARCORE_REPORT_REF_CP12|{name}|{digest}|{len(data)}\x1e'
                with self.assertRaisesRegex(ValueError, 'body reference'):
                    audit.body_refs(z, token, 'RSEC-010')
                z.writestr(name, data)
                if len(data) > 4:
                    self.assertEqual([dict(name=name, sha256=digest, bytes=len(data))] * 2,
                                     audit.body_refs(z, 'prefix'+token+'context'+token, 'RSEC-010'))
                else:
                    with self.assertRaisesRegex(ValueError, 'body reference'):
                        audit.body_refs(z, token, 'RSEC-010')
                for wrong in [token.replace('|report-text-', '|../report-text-'), token[:-1], token[1:],
                              token.replace('|'+digest, '|'+'a'*64), token.replace(f'|{len(data)}', '|01'),
                              token.replace(f'|{len(data)}', '|9999999999999999999')]:
                    with self.assertRaisesRegex(ValueError, 'body reference'):
                        audit.body_refs(z, wrong, 'RSEC-010')

    def test_renamed_body_even_when_its_zip_crc_matches(self):
        with zipfile.ZipFile(io.BytesIO(), 'w') as z:
            name = 'report-text-' + audit.sha(b'initial') + '.txt'
            z.writestr(name, b'changed')
            with self.assertRaisesRegex(ValueError, 'rendered text digest'):
                audit.rendered_set(z)


if __name__ == '__main__':
    unittest.main()
