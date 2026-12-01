"""Run and verify B01 report cases for the installed original-signature candidate."""
from collections import Counter
import hashlib
import json
import os
import re
import subprocess
import sys
import uuid
import zipfile
from pathlib import Path

from verify_plan_binding import require, sha, write_json

ROOT = Path(__file__).resolve().parents[2]
NATIVE = {
    'typed-dependency': 'ReportCheckSliceR344Test#sealedPrefixKeepsErrorsAndTextAfterClosingReader',
    'native-window':'ReportCheckSliceR344Test#longTailAcceptanceReadsNativeSqliteInBudget',
    'missing-raw':'ReportCheckSliceR344Test#fullRawInventoryKeepsTheMissingRequestedMember',
    'cursor-rejections':'ReportCheckSliceR344Test#damagedForeignAndExhaustedCursorsCannotComplete',
    'memo-budget': 'ReportCheckSliceR344Test#localBudgetRetriesStableSqlErrorIsSharedAndGlobalCancelStops',
    'scope-history': 'ReportCheckSliceR344Test#businessScopeRoundTripsEscapesAndRejectsDamagedHistory',
    'scope': 'ReportCheckSliceR344Test#businessScopeKeepsTheCompleteIdentityEnvelope',
    'group-cancel': 'ReportMetadataExportDeviceTest#cancellationReleasesAnAlreadyExecutingNativeGroupingQuery',
    'closure': 'ReportCheckSliceR344Test#deliveryShowsExecutedCountAndOriginalScopeIndependently',
}
REFS = {
    'R344-003': ('field211-b01-group-cancel.log','field211-b01-native-window.log','acceptance-window.json', 'field211-b01-coverage.json', 'signed-report-readbacks.json'),
    'R344-004': ('check-memo-retry.jsonl','check-memo-retry-rejections.json','field211-b01-memo-budget.log','field211-b01-typed-dependency.log', 'field211-b01-native.json', 'signed-report-readbacks.json'),
    'R344-005': ('check-resume-transitions.jsonl','check-resume-transitions-rejections.json','field211-b01-cursor-rejections.log','field211-b01-group-cancel.log', 'field211-b01-native.json', 'field211-cancel.json',
                 'field211-share.json', 'field211-b01-five-exports.json', 'field211-predecessor-upgrade.json', 'upgrade-fixture.log','upgrade-checksum-rejected.json',
                 'field211-b01-budget-before.json', 'field211-b01-budget-readback.json',
                 'field211-b01-low-space-before.json', 'field211-b01-low-space.json',
                 'signed-report-resume-before.json', 'signed-report-resume-readback.json',
                 'field211-b01-pressure.json', 'field211-b01-pressure.log'),
    'R344-006': ('field211-b01-scope-history.log','field211-b01-scope.log', 'field211-b01-native.json', 'signed-report-readbacks.json'),
    'R344-007': ('field211-b01-missing-raw.log','field211-b01-closure.log', 'field211-b01-native.json',
                 'signed-report-readbacks.json', 'field211-share.json'),
    'R344-008': ('R341-B02-01-T02-native.log', 'R341-B02-01-T02-events.json', 'R341-B02-01-T02-argv.json',
                 'field211-b01-pressure.json', 'field211-b01-pressure.log', 'signed-report-readbacks.json'),
}


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, 'B01_DUPLICATE_SEMANTIC_KEY:' + key)
        result[key] = value
    return result


def verify_check_rows(checks, assessment):
    # Frozen registry IDs are intentionally non-contiguous; never renumber the app.
    plan_root = Path(os.environ['STARCORE_FIELD211_PLAN_ROOT']).resolve()
    registry_raw = (plan_root / 'coverage/CHECK_RESPONSIBILITY.json').read_bytes()
    require(hashlib.sha256(registry_raw).hexdigest() == 'e2e3cdafdf3adc9194f156912234628402f796c8c49bc52ced21c86682d4331e',
            'B01_FROZEN_CHECK_REGISTRY_CHANGED')
    registry = json.loads(registry_raw)
    expected = [row['check_id'] for row in registry]
    require(len(expected) == 96 and len(set(expected)) == 96,
            'B01_FROZEN_CHECK_REGISTRY_INVALID')
    require(set(checks) == set(expected), 'B01_REPORT_CHECK_IDENTITIES')
    for row in checks.values():
        require(row['execution_state'] in {'EXECUTED', 'READ_ERROR', 'CANCELLED'}
                and isinstance(row['domain_outcome'], str) and bool(row['domain_outcome'])
                and type(row['completes_contract']) is bool
                and (row['execution_state'] == 'EXECUTED' or not row['completes_contract']),
                'B01_INVALID_CHECK_ROW')
    for field, summary in (('execution_state', 'execution'), ('domain_outcome', 'evidenceConclusion')):
        counts = dict(Counter(row[field] for row in checks.values()))
        actual = assessment[summary]
        require(isinstance(actual, dict) and all(type(n) is int and n > 0 for n in actual.values())
                and actual == counts, 'B01_REPORT_ROW_SUMMARY_MISMATCH:' + summary)


def read_semantics(archive, manifest, index):
    raw_receipt = archive.read('R31_SEMANTIC_RECEIPT.json')
    receipt = json.loads(raw_receipt, object_pairs_hook=unique_object)
    checks = receipt['checks']
    verify_check_rows(checks, receipt['checkAssessmentR342'])
    payload = receipt['rawPayloadCoverageR341']
    return {'receiptSha256': hashlib.sha256(raw_receipt).hexdigest(), 'checkRows': checks,
            'assessment': receipt['checkAssessmentR342'], 'auditSections':receipt.get('auditSectionsR344',[]),
            'observedChecks': {key: checks[key] for key in ('RSEC-009', 'RSEC-010', 'RSEC-018')},
            'payload': payload, 'sourceScope': manifest['r341SqlObservationScope'],
            'pinState': manifest.get('snapshotPinStateR344'),
            'pin': manifest.get('snapshotPinR344'),
            'indexEvidenceComplete': index['evidenceComplete']}


def instrument_command(serial, method, scope, *, real=False):
    from ci_candidate_tests import PACKAGE
    argv = ['adb', '-s', serial, 'shell', 'am', 'instrument', '-w', '-r',
            '-e', 'class', 'com.ethk3.novaonepro.' + method, '-e', 'r30Sandbox', scope]
    if real:
        argv.extend(['-e', 'r31qRealService', 'true'])
    return argv + [PACKAGE + '.test/com.ethk3.novaonepro.R30FaultAndroidRunner']


def verify_native_log(raw):
    require(re.search(rb'OK \(1 test\)', raw) and b'INSTRUMENTATION_CODE: -1' in raw
            and not re.search(rb'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed', raw),
            'FIELD211_B01_INSTRUMENTATION_FAILED')


def cursor_rejections(raw):
    lines=re.findall(rb'^INSTRUMENTATION_STATUS: r344Cursor=(.+)$',raw,re.MULTILINE)
    records=[json.loads(line) for line in lines]
    expected={'changed-output':'REPORT_AUDIT_CURSOR_INVALID','changed-snapshot':'REPORT_AUDIT_CURSOR_INVALID',
              'second-timeout':'RETRY_EXHAUSTED'}
    require(len(records)==len(expected) and {r['input']:r['actual'] for r in records}==expected,'B01_CURSOR_REJECTIONS')
    return [dict(row,expected=expected[row['input']],rowSha256=hashlib.sha256(line).hexdigest())
            for row,line in zip(records,lines)]


def memo_observations(log):
    rows=[json.loads(item) for item in re.findall(rb'^INSTRUMENTATION_STATUS: r344Memo=(.+)$',log,re.MULTILINE)]
    require([(r['check'],r['terminal'],r['factoryCalls']) for r in rows]==[
        ('A','LOCAL_TIMEOUT',1),('B','EXECUTED',2),('A','SOURCE_UNAVAILABLE',1),
        ('B','SOURCE_UNAVAILABLE',1),('C','EXECUTED',0),
        ('A','CANCELLED',2),('B','CANCELLED',2),('C','CANCELLED',2)],'B01_MEMO_OBSERVATIONS')
    require(rows[0]['budgetMs']==25 and rows[0]['reason'].startswith('REPORT_CHECK_TIMEOUT|A|')
            and rows[1]['reason']==rows[4]['reason']=='37'
            and rows[2]['reason']==rows[3]['reason'] and 'errorRef=' in rows[2]['reason']
            and all(r['reason']=='REPORT_CONTEXT_CANCELLED' for r in rows[-3:]),'B01_MEMO_CAUSE')
    lines=[json.dumps(row,sort_keys=True,separators=(',',':')).encode()+b'\n' for row in rows]
    rejected=[{'input':r['check'],'expected':terminal,'observed':r['terminal'],
               'rowSha256':hashlib.sha256(line).hexdigest()} for r,line,terminal in zip(rows,lines,
              ('LOCAL_TIMEOUT',None,'SOURCE_UNAVAILABLE','SOURCE_UNAVAILABLE',None,'CANCELLED','CANCELLED','CANCELLED')) if terminal]
    return b''.join(lines),rejected


def run_isolated_cases(serial, originals):
    cases, failures = {}, {}
    for name, method in NATIVE.items():
        argv = instrument_command(serial, method, 'R344-b01-' + name + '-' + uuid.uuid4().hex[:20])
        path = originals / f'field211-b01-{name}.log'
        with path.open('xb') as log:
            try:
                result = subprocess.run(argv, stdout=log, stderr=subprocess.STDOUT, timeout=360)
                code = result.returncode
            except subprocess.TimeoutExpired:
                code = 124
                from ci_candidate_tests import PACKAGE, adb
                adb(serial, 'shell', 'am', 'force-stop', PACKAGE)
        cases[name] = {'argv': argv, 'exitCode': code, 'sha256': sha(path)}
        try:
            require(code == 0, 'B01_NATIVE_COMMAND_FAILED:' + name)
            verify_native_log(path.read_bytes())
        except (ValueError, RuntimeError, AssertionError) as error:
            failures[name] = str(error)
    return cases, failures


def run_native(serial, ui, build, originals, retained):
    from ci_candidate_tests import PACKAGE, adb, installed
    from report_interactions import open_report, await_json, delivery_index, provider_readback, verify_published_zip

    tests, = (ROOT / 'app/build/outputs/apk/androidTest/debug').glob('*.apk')
    require('Success' in adb(serial, 'install', '-r', '-t', tests), 'B01_SAME_SIGNATURE_TEST_INSTALL')
    before = installed(serial, originals / 'field211-b01-native-installed.txt')
    require(before['apkSha256'] == build['apkSha256'], 'B01_NATIVE_TARGET_CHANGED')
    cases, failures = run_isolated_cases(serial, originals)
    require(not failures, 'B01_NATIVE_CASES_FAILED:' + ','.join(failures))
    cursor=(originals/'field211-b01-cursor-rejections.log').read_bytes()
    write_json(originals/'check-resume-transitions-rejections.json',cursor_rejections(cursor))
    lines,rejected=memo_observations((originals/'field211-b01-memo-budget.log').read_bytes())
    (originals/'check-memo-retry.jsonl').write_bytes(lines)
    write_json(originals/'check-memo-retry-rejections.json',rejected)
    window_cmd=[sys.executable,'-B',str(ROOT/'tools/r344/test_acceptance_window_query.py')]
    window=subprocess.run(window_cmd,check=True,capture_output=True)
    write_json(originals/'acceptance-window.json',{'command':window_cmd,'exitCode':window.returncode,
               'sourceCommit':build['sourceCommit'],'run':build['ciRun'],'observations':json.loads(window.stdout)})
    coverage = subprocess.run([sys.executable, '-B', str(ROOT / 'tools/r344/test_coverage_query.py')],
                              capture_output=True, check=True)
    write_json(originals / 'field211-b01-coverage.json', {
        'sourceCommit': build['sourceCommit'], 'run': build['ciRun'], 'exitCode': coverage.returncode,
        'observations': json.loads(coverage.stdout)})

    adb(serial, 'shell', 'am', 'force-stop', PACKAGE)
    scope = 'R344-pressure-' + uuid.uuid4().hex[:20]
    folder = f'/data/user/0/{PACKAGE}/cache/{scope}'
    argv = instrument_command(serial, 'R344SignedReportPressureTest#originalUiCanExportWithAFullWriterFaultQueue',
                              scope, real=True)
    prior_index = delivery_index(ui, retained['jobId'])
    path = originals / 'field211-b01-pressure.log'
    with path.open('xb') as log:
        probe = subprocess.Popen(argv, stdout=log, stderr=subprocess.STDOUT)
        try:
            ready = await_json(ui, folder + '/ready.json',
                               lambda row: row.get('sourceCommit') == build['sourceCommit'], 90)
            require(probe.poll() is None and ready['versionCode'] == before['versionCode']
                    and ready['deferredCategory'] == 'RESOURCE_QUEUE', 'B01_FULL_QUEUE_ABSENT')
            ui.commit = build['sourceCommit']
            ui.out = {'reportReadbacks': [], 'activeProfile': 'COMPACT_DIAGNOSTIC'}
            open_report(ui)
            saved = ui.save_report(ui.wait_for_report('r344-fault-pressure'), 'r344-fault-pressure')
            index = delivery_index(ui, saved['jobId'])
            verify_published_zip(index, saved)
            saved.update(provider_readback(ui, saved))
            ready_pid = adb(serial, 'shell', 'pidof', PACKAGE)
            require(ready_pid == str(ready['pid']), 'B01_FULL_QUEUE_PRODUCER_DIED')
            original = ui.OUT / saved['file']
            with zipfile.ZipFile(original) as archive:
                manifest = json.loads(archive.read('source-manifest.json'))
                require(manifest['apkSha256'] == build['apkSha256'], 'B01_PRESSURE_REPORT_WRONG_APK')
                projection = manifest['mainWriterFaultsR342']
                semantics = read_semantics(archive, manifest, index)
            require(delivery_index(ui, retained['jobId']) == prior_index, 'B01_PRESSURE_PRIOR_READY_CHANGED')
            item, = prior_index['files']
            prior_path = f"/data/user/0/{PACKAGE}/files/r981_reports/jobs/{retained['jobId']}/{item['path']}"
            prior_digest = adb(serial, 'shell', 'sha256sum', prior_path).split()[0]
            require(prior_digest == retained['sha256'], 'B01_PRESSURE_PRIOR_READY_BYTES_CHANGED')
            adb(serial, 'shell', f"printf '%s' '{saved['jobId']}' > '{folder}/observed-job'")
            readback = await_json(ui, folder + '/readback.json', lambda row: row.get('jobId') == saved['jobId'], 30)
            require(probe.wait(timeout=30) == 0, 'B01_PRESSURE_INSTRUMENTATION_EXIT')
        finally:
            if probe.poll() is None:
                adb(serial, 'shell', 'am', 'force-stop', PACKAGE)
                probe.terminate()
                probe.wait(timeout=30)
    verify_native_log(path.read_bytes())
    encrypted = originals / 'field211-b01-pressure.zip.cms'
    subprocess.run(['openssl', 'cms', '-encrypt', '-binary', '-aes-256-gcm', '-outform', 'DER',
                    '-in', str(original), '-out', str(encrypted),
                    str(ROOT / 'tools/r342/report-originals-recipient.crt.txt')], check=True)
    write_json(originals / 'field211-b01-pressure.json', {
        'scope': 'OFFLINE_FIXTURE_SAME_SIGNED_APK_FULL_WRITER_QUEUE',
        'sourceCommit': build['sourceCommit'], 'apkSha256': build['apkSha256'], 'run': build['ciRun'],
        'argv': argv, 'exitCode': probe.returncode, 'nativeLogSha256': sha(path),
        'input': ready, 'reportProjection': projection, 'semantics': semantics, 'output': readback,
        'priorReady': {'jobId': retained['jobId'], 'sha256': prior_digest},
        'saf': saved, 'index': index, 'encryptedSha256': sha(encrypted)})
    after = installed(serial, originals / 'field211-b01-native-readback-installed.txt')
    require(before == after, 'B01_NATIVE_TARGET_CHANGED')
    write_json(originals / 'field211-b01-native.json', {
        'sourceCommit': build['sourceCommit'], 'apkSha256': build['apkSha256'], 'run': build['ciRun'],
        'installed': after, 'testApkSha256': sha(tests), 'cases': cases})


def verify_semantics(facts, source, snapshot, *, raw, normal_export=False):
    assessment = facts['assessment']
    checks = facts['checkRows']
    verify_check_rows(checks, assessment)
    require(assessment['registeredCheckDenominator'] == 96
            and assessment['businessAcceptance'] == 'INDEPENDENT_METRIC_AND_FIELD_RECEIPTS_REQUIRED'
            and facts['indexEvidenceComplete'] is True, 'B01_SEMANTIC_ASSESSMENT')
    require(re.fullmatch(r'[a-f0-9]{64}', facts['receiptSha256'])
            and facts['observedChecks'] == {key: checks[key] for key in ('RSEC-009', 'RSEC-010', 'RSEC-018')},
            'B01_SEMANTIC_CHECK_REFERENCES')
    if normal_export:
        # Match ReportCheckRegistryCP12.sourceReadFailedR341 without turning business results into a PASS gate.
        failed_sources = {'READ_ERROR', 'SOURCE_UNAVAILABLE', 'SCHEMA_PENDING'}
        for key in ('RSEC-009', 'RSEC-010', 'RSEC-018'):
            row = checks[key]
            require(row['execution_state'] == 'EXECUTED' and row['completes_contract']
                    and row['domain_outcome'] not in failed_sources, 'B01_NORMAL_EXPORT_CHECK_READ_FAILED:' + key)
    require(facts['payload']['mode'] == ('FULL_RAW' if raw else 'DIAGNOSTIC'), 'B01_PAYLOAD_CONCLUSION')
    scope = facts['sourceScope']
    require(scope['schema'] == 'R341_RUNTIME_SCOPE_1' and scope['scopeKind'] == 'SQL_SNAPSHOT'
            and scope['sourceCommit'] == source and scope['sqlWatermark'] == snapshot
            and scope['sampleWallAt'] > 0 and scope['sampleMonoAt'] >= 0, 'B01_SEMANTIC_SQL_SCOPE')
    if facts['pin'] is None:
        require((facts['pinState'] or '').startswith('UNKNOWN_'), 'B01_SNAPSHOT_CLOCK_UNKNOWN_REQUIRED')
    else:
        require(facts['pin']['member'] == 'snapshot-pin-r344.json'
                and re.fullmatch(r'[a-f0-9]{64}', facts['pin']['originalSha256']), 'B01_SNAPSHOT_PIN_RECEIPT')


def verify_expired_writer(projection, original, snapshot):
    require(projection['observationState'] == 'UNKNOWN'
            and projection['reason'] == 'WRITER_SAMPLE_EXPIRED_BEFORE_SNAPSHOT'
            and all(key in projection and projection[key] is None for key in ('pending', 'admitting', 'producerPid'))
            and projection['snapshotSha256'] == snapshot
            and projection['historicalEvidenceScope'] == 'HASH_VERIFIED_ROW_FROM_IMMUTABLE_SQL_SNAPSHOT; NOT_CURRENT_MAIN_STATE'
            and projection['historicalOriginalJson'] == original['original']
            and projection['historicalOriginalSha256'] == original['sha256']
            == hashlib.sha256(original['original'].encode('utf-8')).hexdigest(),
            'B01_EXPIRED_WRITER_SAMPLE_HANDLING')


def verify(current, get_bytes, apk_sha, run, records):
    source = current['sourceCommit']

    def receipt(label, *, bound=True, run_key='run'):
        value = json.loads(get_bytes(label))
        if bound:
            require(value['sourceCommit'] == source and value['apkSha256'] == apk_sha
                    and str(value[run_key]) == str(run), 'B01_WRONG_SIGNED_CASE_SOURCE:' + label)
        return value

    def ciphertext(path, expected):
        require(hashlib.sha256(get_bytes(path)).hexdigest() == expected, 'B01_CASE_ORIGINAL_CHANGED:' + path)

    def verify_saf(report, job, *, raw=False):
        require(report['jobId'] == job and report['status'] == 'VERIFIED_ANDROID_SAF_ZIP'
                and report['rawEvidenceIncluded'] is raw and report['bytes'] > 0
                and (report['checks'], report['metrics'], report['chapters']) == (96, 44, 12)
                and report['providerReadbackSha256'] == report['sha256']
                and report['providerUri'].startswith('content://'), 'B01_CASE_SAF_READBACK')

    native = receipt('field211-b01-native.json')
    require(native['installed']['apkSha256'] == apk_sha and native['installed']['versionCode'] == current['versionCode']
            and set(native['cases']) == set(NATIVE), 'B01_NATIVE_INSTALLED_IDENTITY')
    for name, method in NATIVE.items():
        case = native['cases'][name]
        raw = get_bytes(f'field211-b01-{name}.log')
        require(case['exitCode'] == 0 and 'com.ethk3.novaonepro.' + method in case['argv']
                and hashlib.sha256(raw).hexdigest() == case['sha256'], 'B01_NATIVE_CASE_IDENTITY:' + name)
        verify_native_log(raw)
    [missing_row] = re.findall(rb'^INSTRUMENTATION_STATUS: r344MissingTraining=(.+)$',
                               get_bytes('field211-b01-missing-raw.log'), re.MULTILINE)
    missing = json.loads(missing_row)
    require(missing['verifiedTrainingMembers'] == 0 and missing['missingTrainingEntries'] == 1
            and missing['requested']['state'] == 'MISSING_ORIGINAL' and missing['requested']['bytes'] == 42
            and re.fullmatch(r'[0-9a-f]{64}', missing['trainingInventorySha256']), 'B01_RAW_MISSING_READBACK')
    require(json.loads(get_bytes('check-resume-transitions-rejections.json'))==
            cursor_rejections(get_bytes('field211-b01-cursor-rejections.log')),'B01_CURSOR_REJECTIONS_READBACK')
    traces=[json.loads(line) for line in get_bytes('check-resume-transitions.jsonl').splitlines()]
    require([r['event'] for r in traces]==['PREFIX','PAUSE','PROCESS_RESTART','RESUMED','CONTINUED'] and
            all(r['sourceCommit']==source and r['apkSha256']==apk_sha and str(r['run'])==str(run)
                and r['jobId']==traces[0]['jobId'] and r['snapshot']==traces[0]['snapshot'] for r in traces)
            and traces[2]['attemptAfter']>traces[2]['attemptBefore'],'B01_CURSOR_TRANSITIONS')
    [window_stats]=re.findall(rb'^INSTRUMENTATION_STATUS: r344Window=(.+)$',get_bytes('field211-b01-native-window.log'),re.MULTILINE)
    stats=json.loads(window_stats)
    require(stats['rows']==923708 and stats['resources']==17724 and stats['timing']==2752 and
            0<=stats['elapsedMs']<stats['budgetMs']==20000 and stats['hardware'],'B01_NATIVE_WINDOW_BUDGET')
    lines,rejected=memo_observations(get_bytes('field211-b01-memo-budget.log'))
    require(get_bytes('check-memo-retry.jsonl')==lines and
            json.loads(get_bytes('check-memo-retry-rejections.json'))==rejected,'B01_MEMO_READBACK')
    window=receipt('acceptance-window.json',bound=False)
    require(window['sourceCommit']==source and str(window['run'])==str(run) and window['exitCode']==0
            and window['observations']['fixtureRows']==[923708,2752,17724]
            and window['observations']['observations']['longTail']['rows']>=120
            and 'no such table' in window['observations']['observations']['missingResource'],
            'B01_ACCEPTANCE_WINDOW_EQUIVALENCE')
    coverage = receipt('field211-b01-coverage.json', bound=False)
    observed = coverage['observations']
    require(coverage['sourceCommit'] == source and str(coverage['run']) == str(run) and coverage['exitCode'] == 0
            and observed['rows'] == 50000 and observed['matchingEmpty'] + observed['matchingNonempty'] == 100
            and observed['matchingEmpty'] > 0 and observed['matchingNonempty'] > 0
            and any('r341_observation_release' in row for row in observed['actualCurrentPlan']),
            'B01_EXACT_211_COVERAGE_EQUIVALENCE')
    # The outer signed_originals verifier binds the first candidate's profile, order and original filename.
    require(records[1]['encryptedOriginal'] == 'signed-report-candidate-1.zip.cms', 'B01_NORMAL_EXPORT_REQUIRED')
    for i, report in enumerate(records[1:], start=1):
        verify_saf(report, report['jobId'], raw=report['rawEvidenceIncluded'])
        verify_semantics(report['b01Semantics'], source, report['snapshotSha256'],
                         raw=report['rawEvidenceIncluded'], normal_export=(i == 1))
    normal=records[1]['b01Semantics']['auditSections']
    require([r['section'] for r in normal]==list(range(14)) and all(0<=r['elapsedMs']<20000 for r in normal)
            and normal[2]['acceptanceWindow']['since']>0 and normal[2]['acceptanceWindow']['release']==current['versionCode']
            and 0<=normal[2]['acceptanceWindow']['queryMs']<=normal[2]['elapsedMs'],'B01_NORMAL_SOFTWARE_AUDIT_INPUT')
    repeated = receipt('field211-b01-five-exports.json', bound=False)
    by_job = {report['jobId']: report for report in records[1:] if not report['rawEvidenceIncluded']}
    require(repeated['sourceCommit'] == source and repeated['apkSha256'] == repeated['install']['apkSha256'] == apk_sha
            and len(repeated['retained']) == 5 and {item['jobId'] for item in repeated['retained']} == set(by_job),
            'B01_REPEATED_EXPORTS')
    for item in repeated['retained']:
        cleanup = item['cleanup']
        require(item['sha256'] == item['providerReadbackSha256'] == by_job[item['jobId']]['sha256']
                and cleanup['jobId'] == item['jobId'] and cleanup['state'] == 'CLEANUP_COMPLETE'
                and cleanup['resourcesClosed'] is True and cleanup['reclaimedRegularFileBytes'] > 0,
                'B01_READY_RECLAMATION')
    upgrade = receipt('field211-predecessor-upgrade.json', bound=False)
    require(all(row['originalRows']>0 for row in upgrade['tables'].values())
            and json.loads(get_bytes('upgrade-checksum-rejected.json'))['reason']=='FIELD211_UPGRADE_ORIGINAL_LOST:v48_model_artifact',
            'B01_NONEMPTY_PREDECESSOR_PROOF')
    verify_native_log(get_bytes('upgrade-fixture.log'))
    old = upgrade['beforeInstall']
    new = upgrade['afterInstall']
    require(old['versionCode'] == 577311220
            and old['apkSha256'] == upgrade['beforeApk'] == 'eae8de644abf813991ae46bd84a30ac963a98cdb8dc44207e344c295c7206fc9'
            and new == {'uid': old['uid'], 'versionCode': current['versionCode'], 'apkSha256': apk_sha}
            and upgrade['sourceAfter'] == source
            and all(row.get('missingRows', row.get('missingOrRegressed')) == 0 for row in upgrade['tables'].values()),
            'B01_PREDECESSOR_DATA_READBACK')

    budget = receipt('field211-b01-budget-readback.json')
    first = receipt('field211-b01-budget-before.json', bound=False)
    require(budget['before'] == first and budget['afterAttempt'] > first['beforeAttempt']
            and budget['afterRevision'] > first['beforeRevision'] and first['requestId'] == first['jobId']
            and first['budgetSeconds'] == 180 and 0 < first['durableCheckPrefix']['completed'] < 96
            and budget['saf']['snapshotSha256'] == first['snapshotSha256'], 'B01_DURABLE_BUDGET_RESUME')
    verify_saf(budget['saf'], first['jobId'])
    ciphertext('field211-b01-signed-report-resumed.zip.cms', budget['encryptedOriginalSha256'])

    interrupted = receipt('signed-report-resume-readback.json')
    stopped = receipt('signed-report-resume-before.json', bound=False)
    require(interrupted['before'] == stopped and stopped['stageAtStop'] == 'VERIFYING'
            and stopped['partialPublicationAbsent'] is True and stopped['interruptedZipBytes'] > 0
            and interrupted['attemptAfter'] > stopped['attemptAtStop']
            and interrupted['reopened']['snapshotSha256'] == stopped['snapshotSha256']
            and interrupted['reopened']['snapshotBytes'] == stopped['snapshotBytes'],
            'B01_INTERRUPTED_ZIP_RESUME')
    verify_saf(interrupted['reopened'], stopped['jobId'], raw=True)
    ciphertext('signed-report-resume-raw.zip.cms', interrupted['encryptedSha256'])

    low = receipt('field211-b01-low-space.json', run_key='buildRun')
    paused = receipt('field211-b01-low-space-before.json', bound=False)
    require(paused['sourceCommit'] == source and paused['apkSha256'] == apk_sha
            and paused['stage'] == 'PAUSED' and paused['reason'] == 'REPORT_RESOURCE_WAIT|FREE_SPACE_RESERVE'
            and 260*1024 <= paused['pressureKiB'] <= 272*1024 and low['restoredKiB'] >= 512*1024
            and low['resumedJobId'] == paused['jobId']
            and low['previousReadySha256'] == by_job[paused['originalJob']]['sha256'], 'B01_LOW_SPACE_PRESERVATION')
    verify_saf(low['saf'], paused['jobId'])
    ciphertext('field211-b01-low-space.zip.cms', low['encryptedSha256'])

    inherited = 'R341-B02-01-T02'
    trace = get_bytes(inherited + '-native.log')
    verify_native_log(trace)
    [measurement] = re.findall(rb'^INSTRUMENTATION_STATUS: r344InheritedAdmission=(.+)$', trace, re.MULTILINE)
    require(json.loads(measurement) == dict(operation='R341_DDL_PLAN', category='RESOURCE_QUEUE',
            phase='ADMISSION', outcome='ROLLED_BACK', reason='SLICE_TOO_LARGE', storedRows=10000, commitReceipts=157),
            'B01_INHERITED_WRITER_ADMISSION_OR_SQLITE_READBACK')
    events = json.loads(get_bytes(inherited + '-events.json'))
    command = json.loads(get_bytes(inherited + '-argv.json'))
    require([row['event'] for row in events] == ['CASE_ENTER', 'CASE_ASSERTIONS_COMPLETE'] and
            all(row['source_commit'] == source and row['case_id'] == inherited and
                row['selected_class']+'#'+row['selected_method'] in command and row['r30Sandbox'] in command
                for row in events), 'B01_INHERITED_WRITER_SOURCE_OR_SELECTION')

    pressure = receipt('field211-b01-pressure.json')
    full = pressure['input']['full']
    after = pressure['output']['after']
    report_projection = pressure['reportProjection']
    original = pressure['input']['projection']
    sample = json.loads(original['original'])
    require(pressure['input']['sourceCommit'] == source and pressure['input']['versionCode'] == current['versionCode']
            and pressure['input']['deferredCategory'] == 'RESOURCE_QUEUE'
            and full['pending'] == full['maxPending'] == 32 and full['capacityLoss'] > 0
            and full['state'] == sample['state'] == 'INCOMPLETE_CAPACITY_LOSS' and sample['pending'] == 32
            and all(full[field] == after[field] for field in ('pending', 'observedOver200ms', 'capacityLoss', 'drainFailures'))
            and pressure['output']['stage'] == 'READY_TO_SHARE', 'B01_FULL_FAULT_QUEUE_ORIGINALS')
    verify_expired_writer(report_projection, original, pressure['saf']['snapshotSha256'])
    require(pressure['priorReady']['sha256'] == by_job[pressure['priorReady']['jobId']]['sha256'],
            'B01_FULL_QUEUE_PRIOR_READY')
    verify_saf(pressure['saf'], pressure['output']['jobId'])
    verify_semantics(pressure['semantics'], source, pressure['saf']['snapshotSha256'], raw=False)
    verify_native_log(get_bytes('field211-b01-pressure.log'))
    ciphertext('field211-b01-pressure.log', pressure['nativeLogSha256'])
    ciphertext('field211-b01-pressure.zip.cms', pressure['encryptedSha256'])
