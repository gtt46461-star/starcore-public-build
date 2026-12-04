#!/usr/bin/env python3
"""Capture candidate-bound evidence from a disposable Android CI device."""
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools/r33'))
from verify_plan_binding import read, require, sha, write_json
from build_identity import BASELINE_CODE, BASELINE_APK, PLAN_COMMIT, SEAL
sys.path.append(str(ROOT / 'tools/r343'))
import field_delivery_contract as field_contract

PACKAGE = 'com.starcore.research.r13'
REPORT_REGRESSION_BATCHES = ('B01','B02','B03','B04','B05','B06','B07','B08','B09','B10','B11')
STORAGE_REGRESSION_BATCHES = REPORT_REGRESSION_BATCHES[1:]
SCHEDULER_REGRESSION_BATCHES = REPORT_REGRESSION_BATCHES[2:]
PRESSURE_JOB_SIGNAL = re.compile(
    r"printf '%s' '([a-f0-9]{64})' > '(/data/user/0/" + re.escape(PACKAGE)
    + r"/cache/R344-pressure-[a-f0-9]{20}/observed-job)'"
)


def adb(serial, *argv):
    if len(argv) == 2 and argv[0] == 'shell':
        signal = PRESSURE_JOB_SIGNAL.fullmatch(str(argv[1]))
        if signal:
            # Instrumentation treats the filename's appearance as completion.
            # Publish the whole ID at once in this disposable test directory.
            job, destination = signal.groups()
            temporary = destination + '.pending'
            argv = ('shell', f"printf '%s' '{job}' > '{temporary}' && mv '{temporary}' '{destination}'")
    return subprocess.run(['adb', '-s', serial, *map(str, argv)], check=True,
                          capture_output=True, text=True, timeout=240).stdout.strip()


def installed(serial, destination):
    out = adb(serial, 'shell', 'dumpsys', 'package', PACKAGE)
    destination.write_text(out + '\n')
    package = re.search(r'\bversionCode=(\d+)\b', out)
    uid = re.search(r'\b(?:userId|appId)=(\d+)\b', out)
    require(package and uid, 'CANDIDATE_INSTALLED_IDENTITY_MISSING')
    path = adb(serial, 'shell', 'pm', 'path', PACKAGE)
    require(re.fullmatch(r'package:/[^\n]+', path), 'EXACT_APK_PATH_REQUIRED')
    digest = adb(serial, 'shell', 'sha256sum', path.removeprefix('package:')).split()[0]
    return {'versionCode': int(package[1]), 'uid': int(uid[1]), 'apkSha256': digest}


def capture_report_failure(serial, destination, source):
    root=f'/data/user/0/{PACKAGE}/files/r981_reports'
    def document(path):
        result=subprocess.run(['adb','-s',serial,'shell','cat',path],capture_output=True,text=True)
        return json.loads(result.stdout) if result.returncode==0 and result.stdout.strip() else {}
    pointer=document(root+'/current-job.json')
    job=pointer.get('jobId','')
    state=document(f'{root}/jobs/{job}/job.json') if re.fullmatch(r'[0-9a-f]{64}',job) else {}
    observed = dict(sourceCommit=source,pointer=pointer,job={k:state.get(k) for k in
                    ('jobId','requestId','stage','resumeStage','lastReason','attempt','revision','snapshotBytes')})
    write_json(destination, observed)
    return observed


def populate_legacy211_alpha(serial, originals):
    import uuid
    from b01_report_cases import instrument_command, verify_native_log
    require(re.fullmatch(r'emulator-[0-9]+',serial) and adb(serial,'shell','getprop','ro.kernel.qemu')=='1',
            'B01_LEGACY211_DISPOSABLE_REQUIRED')
    tests, = (ROOT/'app/build/outputs/apk/androidTest/debug').glob('*.apk')
    require('Success' in adb(serial,'install','-r','-t',tests),'B01_LEGACY211_INSTRUMENTATION')
    family='R344-legacy211-'+uuid.uuid4().hex[:20]
    argv=instrument_command(serial,'R344SignedReportPressureTest#initializeLegacy211AlphaPreservationFixture',family,real=True)
    result=subprocess.run(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=240)
    (originals/'legacy211-alpha-fixture.log').write_bytes(result.stdout)
    require(result.returncode==0,'B01_LEGACY211_ALPHA_FIXTURE_EXIT')
    verify_native_log(result.stdout)


def cover_install(serial, baseline, apk, release, originals, signed_reports=None, baseline_identity=None,
                  extra_report_cases=None):
    baseline_code = baseline_identity['versionCode'] if baseline_identity else BASELINE_CODE
    baseline_sha = baseline_identity['sha256'] if baseline_identity else BASELINE_APK
    baseline_source = baseline_identity['sourceCommit'] if baseline_identity else 'eb8f82a8bda8db22f1f122095217132f07053bcb'
    require(sha(baseline) == baseline_sha, 'COVER_EXACT_BASELINE_MISSING')
    require('Success' in adb(serial, 'install', baseline), 'COVER_BASELINE_INSTALL_FAILED')
    before = installed(serial, originals / 'baseline-installed.txt')
    require(before['versionCode'] == baseline_code and before['apkSha256'] == baseline_sha,
            'COVER_BASELINE_IDENTITY_MISMATCH')
    baseline_failure = None
    if signed_reports:
        # Keep every failed baseline attempt. An immutable predecessor uses the
        # ordinary report entry again on the same installation after a terminal
        # UI failure; the canonical receipt still needs an actual delivered ZIP.
        attempts = 3 if extra_report_cases else 1
        for ordinal in range(1,attempts+1):
            try:
                signed_reports('baseline','COMPACT_DIAGNOSTIC',baseline_source)
                baseline_failure = None
                break
            except RuntimeError as error:
                if not extra_report_cases or str(error) != 'REPORT_NOT_READY_ON_EMULATOR':
                    raise
                baseline_failure = str(error)
                for failure in originals.glob('baseline-*-failure.cms'):
                    shutil.copyfile(failure,originals / (f'previous211-attempt-{ordinal}-' + failure.name))
                capture_report_failure(serial, originals/f'previous211-attempt-{ordinal}.json', baseline_source)
                # 211 can emit a real FAILED snapshot before its initial schema
                # commits. Leave the process running so initialization can finish.
                import time
                time.sleep(5)
        adb(serial, 'shell', 'am', 'force-stop', PACKAGE)
    original_db=None
    if (ROOT/'release/field211_plan_binding.json').exists():
        import tempfile
        sys.path.insert(0,str(ROOT/'tools/r344'))
        import upgrade_readback
        # Keep both stopped database images outside the public engineering artifact.
        scratch=Path(tempfile.mkdtemp(prefix="private-cover-db-",dir=os.environ['RUNNER_TEMP']))
        if extra_report_cases and baseline_code==577311211:
            populate_legacy211_alpha(serial,originals)
        original_db=upgrade_readback.capture(adb,serial,scratch/"before",PACKAGE,release["databaseName"])
    require('Success' in adb(serial, 'install', '-r', apk), 'COVER_UPGRADE_INSTALL_FAILED')
    after = installed(serial, originals / 'candidate-installed.txt')
    require(after == {'uid': before['uid'], 'versionCode': release['versionCode'], 'apkSha256': sha(apk)},
            'COVER_UPGRADE_IDENTITY_MISMATCH')
    cover = {'serial': serial, 'before': before, 'after': after,
             'scope': 'DISPOSABLE_ANDROID_API34_ORIGINAL_SIGNATURE', 'status': 'PASS'}
    if baseline_identity:
        cover['baselineSourceCommit'] = baseline_source
    write_json(originals / 'cover-install.json', cover)
    candidate_failures = {}
    def capture_case(name, profile, source, **options):
        try:
            signed_reports(name,profile,source,**options)
        except Exception as error:
            if not extra_report_cases:
                raise
            import traceback
            traceback.print_exc()
            candidate_failures[name]=str(error)
            capture_report_failure(serial, originals/(name+'-terminal-job.json'), source)
            write_json(originals/'b01-export-failures.json',candidate_failures)
    if signed_reports:
        capture_case('candidate-1', 'COMPACT_DIAGNOSTIC', os.environ['SOURCE'])
    if original_db is not None:
        try:
            after_db=upgrade_readback.capture(adb,serial,scratch/"after",PACKAGE,release["databaseName"])
            preservation=upgrade_readback.verify(original_db,after_db)
            preservation.update(sourceBefore=baseline_source, sourceAfter=os.environ["SOURCE"],
                                beforeApk=baseline_sha, afterApk=sha(apk))
            if extra_report_cases:
                require(preservation['tables']['v57_batch34_alpha_ledger_r930']['originalRows']>0,
                        'B01_LEGACY211_NONEMPTY_ALPHA_REQUIRED')
            write_json(originals/"field211-upgrade-rows.json",preservation)
        except Exception as error:
            if not extra_report_cases:
                raise
            baseline_failure = (baseline_failure+' | ' if baseline_failure else '')+str(error)
            write_json(originals/'legacy211-preservation-failure.json',{'error':str(error),'beforeApk':baseline_sha,
                       'afterApk':sha(apk),'sourceCommit':os.environ['SOURCE']})
        finally:
            shutil.rmtree(scratch)
        if signed_reports:
            capture_case('candidate-share', 'COMPACT_DIAGNOSTIC', os.environ['SOURCE'])
            capture_case('candidate-cancel', 'COMPACT_DIAGNOSTIC', os.environ['SOURCE'])
    if signed_reports:
        capture_case('candidate-2', 'FULL_RAW', os.environ['SOURCE'])
        capture_case('candidate-3', 'COMPACT_DIAGNOSTIC', os.environ['SOURCE'])
    if extra_report_cases:
        extra_report_cases(capture_case)
    require('Success' in adb(serial, 'uninstall', PACKAGE), 'DISPOSABLE_BASELINE_UNINSTALL_FAILED')
    require(not candidate_failures,'B01_SIGNED_EXPORT_FAILURES:'+','.join(candidate_failures))
    if baseline_failure is not None:
        raise RuntimeError('B01_PREVIOUS_211_REPORT_UNDELIVERED:' + baseline_failure)


def signed_report_campaign(serial, originals, build, baseline_apk_sha=BASELINE_APK):
    import time
    import zipfile
    import report_ui_driver as driver
    apk_sha = build['apkSha256']
    require(driver.DEVICE == serial and adb(serial, 'shell', 'getprop', 'ro.kernel.qemu') == '1',
            'SIGNED_REPORT_TEST_REQUIRES_DISPOSABLE_EMULATOR')
    adb(serial, 'root')
    adb(serial, 'wait-for-device')
    adb(serial, 'shell', 'cmd', 'connectivity', 'airplane-mode', 'enable')
    adb(serial, 'shell', 'svc', 'wifi', 'disable')
    deadline = time.monotonic()+30
    while adb(serial, 'shell', 'ip', 'route', 'show'):
        require(time.monotonic() < deadline, 'SIGNED_REPORT_TEST_NETWORK_MUST_BE_DISABLED')
        time.sleep(1)
    require(adb(serial, 'shell', 'settings', 'get', 'global', 'airplane_mode_on') == '1',
            'SIGNED_REPORT_TEST_AIRPLANE_MODE_MISSING')
    adb(serial, 'shell', 'wm', 'size', '480x850')
    adb(serial, 'shell', 'wm', 'density', '195')
    adb(serial, 'shell', 'settings', 'put', 'system', 'screen_off_timeout', '7200000')
    adb(serial, 'shell', 'svc', 'power', 'stayon', 'true')
    records = []
    certificate = Path(__file__).with_name('report-originals-recipient.crt.txt')
    field_pin = ROOT/'release/field211_plan_binding.json'
    repair_batch = read(field_pin)['repairBatch'] if field_pin.is_file() else None
    b01 = repair_batch in REPORT_REGRESSION_BATCHES

    def capture(name, profile, source, *, fresh_activity=True):
        active211 = (ROOT/'release/field211_plan_binding.json').is_file()
        if active211:
            sys.path.insert(0,str(ROOT/'tools/r344'))
            import report_interactions
        if active211 and name != 'baseline' and fresh_activity:
            # Previous test has reached its terminal job and read back the destination.
            # Each new request enters through a fresh Activity on this disposable emulator.
            adb(serial, 'shell', 'am', 'force-stop', PACKAGE)
        print('Signed report campaign',name,profile,flush=True)
        adb(serial, 'shell', 'pm', 'grant', PACKAGE, 'android.permission.POST_NOTIFICATIONS')
        driver.commit = source
        driver.out = {'reportReadbacks': records, 'activeProfile': profile}
        try:
            if active211 and name == 'candidate-share':
                reader = subprocess.check_output(['bash', str(ROOT/'tools/r344/share-reader/build.sh')],text=True).splitlines()[-1]
                require('Success' in adb(serial, 'install', reader), 'FIELD211_SHARE_TEST_RECEIVER_INSTALL')
            if active211 and name == 'candidate-cancel':
                from functools import partial
                entry = partial(report_interactions.open_report,driver) if b01 else driver.report_entry
                if repair_batch in STORAGE_REGRESSION_BATCHES:
                    from b02_storage_cases import cancel_with_release_readback
                    cancelled = cancel_with_release_readback(driver,entry,build,originals)
                else:
                    cancelled = report_interactions.cancel_fresh(driver,entry)
                write_json(originals/'field211-cancel.json', cancelled)
                return
            startup_seed=None
            if name == 'candidate-2' and repair_batch in STORAGE_REGRESSION_BATCHES:
                from b02_storage_cases import seed_startup_for_export
                tests,=(ROOT/"app/build/outputs/apk/androidTest/debug").glob("*.apk")
                require("Success" in adb(serial,"install","-r","-t",tests),"B02_STARTUP_TEST_PACKAGE")
                startup_seed=seed_startup_for_export(serial,originals)
            started = time.monotonic()
            action = '另存完整原始备份（体积大）' if profile == 'FULL_RAW' else driver.CREATE
            if b01:
                report_interactions.open_report(driver,action,launch=fresh_activity)
            else:
                driver.report_entry(action,launch=fresh_activity)
            ready = driver.wait_for_report(name)
            ready_ms = int((time.monotonic() - started) * 1000)
            shared = report_interactions.receive(driver, ready) if name == 'candidate-share' else None
            record = shared['archive'] if shared else driver.save_report(ready, name)
            require(record['rawEvidenceIncluded'] == (profile == 'FULL_RAW'), 'UNEXPECTED_REPORT_EVIDENCE_PROFILE')
            zip_file = driver.OUT / record['file']
            expected_apk = baseline_apk_sha if name == 'baseline' else apk_sha
            with zipfile.ZipFile(zip_file) as archive:
                manifest = json.loads(archive.read('source-manifest.json'))
                require(manifest['apkSha256'] == expected_apk, 'REPORT_INSTALLED_APK_DIGEST_MISMATCH')
                if startup_seed is not None:
                    from b02_storage_cases import signed_startup_member
                    signed_startup_member(archive,startup_seed,dict(sourceCommit=source,apkSha256=expected_apk,
                        run=os.environ["GITHUB_RUN_ID"],reportSha256=record["sha256"]),originals)
                if profile == 'FULL_RAW':
                    import hashlib
                    with archive.open('installed-app.apk') as body:
                        require(hashlib.file_digest(body,'sha256').hexdigest() == expected_apk,
                                'REPORT_ARCHIVED_APK_DIGEST_MISMATCH')
            if shared:
                encrypted = originals/'signed-report-candidate-share.zip.cms'
                subprocess.run(['openssl','cms','-encrypt','-binary','-aes-256-gcm','-outform','DER',
                                '-in',str(zip_file),'-out',str(encrypted),str(certificate)],check=True)
                write_json(originals/'field211-share.json',dict(shared,sourceCommit=source,apkSha256=expected_apk,
                           encryptedOriginal=encrypted.name,encryptedSha256=sha(encrypted)))
                return
            if active211:
                index = report_interactions.delivery_index(driver, record['jobId'])
                report_interactions.verify_published_zip(index, record)
                record['deliveryIndex'] = index
                record.update(report_interactions.provider_readback(driver, record))
                if b01 and name != 'baseline':
                    from b01_report_cases import read_semantics
                    with zipfile.ZipFile(zip_file) as archive:
                        record['b01Semantics'] = read_semantics(archive, manifest, index)
                        if repair_batch == 'B10' and name == 'candidate-2':
                            from b10_coverage_cases import capture_report, REPORT_RECEIPT
                            identity = dict(batch='B10', sourceCommit=source, sourceTree=build['sourceTree'],
                                            apkSha256=expected_apk, run=str(build['ciRun']))
                            write_json(originals / REPORT_RECEIPT, capture_report(archive,identity,record))
                        if repair_batch == 'B11' and name == 'candidate-2':
                            from b11_delivery_cases import capture_report, REPORT
                            write_json(originals / REPORT, capture_report(archive, record, build))
            record['installedApkSha256'] = expected_apk
            record['uiReadyMs'] = ready_ms
            record['uiAndSafReadbackMs'] = int((time.monotonic() - started) * 1000)
            encrypted = originals / f'signed-report-{name}.zip.cms'
            subprocess.run(['openssl','cms','-encrypt','-binary','-aes-256-gcm','-outform','DER',
                            '-in',str(zip_file),'-out',str(encrypted),str(certificate)],check=True)
            if name != 'baseline' and profile == 'FULL_RAW' and repair_batch in STORAGE_REGRESSION_BATCHES:
                from b02_storage_cases import verify_failed_publication
                verify_failed_publication(serial,source,expected_apk,record["jobId"],originals)
            records.append(dict(record,sourceCommit=source,profile=profile,
                                encryptedOriginal=encrypted.name,encryptedSha256=sha(encrypted)))
            write_json(originals/'signed-report-readbacks.json',{
                'sourceCommit':os.environ['SOURCE'],'apkSha256':apk_sha,
                'scope':'SIGNED_RELEASE_API34_OFFLINE_UI_AND_SAF','reports':records,
                'natural':False,'physicalDevice':False,
            })
        except Exception:
            progress = driver.OUT / (name+'-progress.json')
            if progress.is_file():
                # Original UI details remain encrypted with the existing report recipient.
                subprocess.run(['openssl','cms','-encrypt','-binary','-aes-256-gcm','-outform','DER',
                                '-in',str(progress),'-out',str(originals/(name+'-ui-failure.cms')),
                                str(certificate)],check=True)
            tree = driver.OUT / ('entry-' + str(len(records)+1) + '-last.xml')
            chooser = driver.OUT / 'cross-uid-share-chooser.xml'
            for label, sample in [('entry',tree),('chooser',chooser)]:
                if sample.is_file():
                    subprocess.run(['openssl','cms','-encrypt','-binary','-aes-256-gcm','-outform','DER',
                                    '-in',str(sample),'-out',str(originals/(name+'-'+label+'-failure.cms')),
                                    str(certificate)],check=True)
            raise
    return capture


def run_b01_export_cases(campaign, apk, build, originals):
    import report_ui_driver as driver
    import report_interactions

    uid_before = installed(driver.DEVICE, originals / 'field211-b01-report-start-installation.txt')
    source = build['sourceCommit']
    for name in ('candidate-4', 'candidate-5', 'candidate-6'):
        campaign(name, 'COMPACT_DIAGNOSTIC', source, fresh_activity=False)
    reports = originals / 'signed-report-readbacks.json'
    output = read(reports) if reports.is_file() else {'reports':[]}
    compact = [item for item in output['reports']
               if item['installedApkSha256'] == build['apkSha256'] and item['profile'] == 'COMPACT_DIAGNOSTIC']
    def verify_five_exports():
        require(len(compact) == 5 and len({item['jobId'] for item in compact}) == 5, 'FIELD211_B01_FIVE_DIAGNOSTIC_REPORTS')
        retained = []
        for choice in compact:
            index = report_interactions.delivery_index(driver, choice['jobId'])
            report_interactions.verify_published_zip(index, choice)
            require(choice['providerReadbackSha256'] == choice['sha256'] and choice['sourceCommit'] == source,
                    'FIELD211_B01_HISTORICAL_READY_READBACK')
            retained.append({'jobId': choice['jobId'], 'sha256': choice['sha256'],
                             'providerReadbackSha256': choice['providerReadbackSha256'],
                             'cleanup': report_interactions.verified_ready_cleanup(driver, choice['jobId'])})
        uid_after = installed(driver.DEVICE, originals / 'field211-b01-report-end-installation.txt')
        require(uid_before == uid_after and uid_after['apkSha256'] == build['apkSha256'],
                'FIELD211_B01_REPEAT_INSTALLATION_CHANGED')
        write_json(originals / 'field211-b01-five-exports.json',
                   {'sourceCommit': source, 'apkSha256': build['apkSha256'], 'install': uid_after, 'retained': retained})

    budget = originals / 'field211-b01-budget'
    from b01_report_cases import run_native
    from run_report_check_budget_probe import verify_low_disk_resume

    def probe_budget():
        subprocess.run([sys.executable, '-B', str(ROOT / 'tools/r344/run_report_check_budget_probe.py'),
                        '--apk', str(apk), '--build-receipt', str(Path(os.environ['RUNNER_TEMP']) / 'build/CI_BUILD_RECEIPT.json'),
                        '--output', str(budget)], cwd=ROOT, check=True)
        for item in budget.iterdir():
            name = item.name if item.name == 'check-resume-transitions.jsonl' else 'field211-b01-' + item.name
            item.rename(originals / name)

    def probe_zip():
        subprocess.run([sys.executable, '-B', str(ROOT / 'tools/r343/run_report_resume_probe.py'),
                        '--build-receipt', str(Path(os.environ['RUNNER_TEMP']) / 'build/CI_BUILD_RECEIPT.json'),
                        '--originals', str(originals), '--during-zip'], cwd=ROOT, check=True)

    # Capture every independent outcome on this disposable installation. All
    # probes remain mandatory, including after a previous probe reports a failure.
    outcomes = {}
    for name, probe in [('fiveExports', verify_five_exports), ('budget', probe_budget), ('zip', probe_zip),
                        ('lowSpace', lambda: verify_low_disk_resume(driver, build, compact[0], originals)),
                        ('nativePressure', lambda: run_native(driver.DEVICE, driver, build, originals, compact[0]))]:
        adb(driver.DEVICE, 'shell', 'am', 'force-stop', PACKAGE)
        try:
            probe()
            outcomes[name] = {'completed': True}
        except Exception as error:
            import traceback
            traceback.print_exc()
            outcomes[name] = {'completed': False, 'error': str(error)}
        write_json(originals / 'b01-scenario-outcomes.json',
                   {'sourceCommit': source, 'apkSha256': build['apkSha256'], 'run': build['ciRun'], 'outcomes': outcomes})
    require(all(row['completed'] for row in outcomes.values()), 'B01_SCENARIO_FAILURES:' +
            ','.join(name for name,row in outcomes.items() if not row['completed']))


def observe_b09_preview(serial, apk, build, output, *, modern_only=False):
    from b09_qualification_cases import observe_native
    output.mkdir(parents=True,exist_ok=True)
    require("Success" in adb(serial,"install",apk),"B09_PREFLIGHT_APK_INSTALL")
    before=installed(serial,output/"b09-preflight-installed.txt")
    require(before["apkSha256"]==build["apkSha256"],"B09_PREFLIGHT_WRONG_APK")
    tests,=(ROOT/"app/build/outputs/apk/androidTest/debug").glob("*.apk")
    require("Success" in adb(serial,"install","-r","-t",tests),"B09_PREFLIGHT_TEST_INSTALL")
    try:
        if modern_only:
            run_inherited_android_case(serial, Path(os.environ['STARCORE_R341_PLAN_ROOT']),
                                       build['sourceCommit'], output, 'A-B10-01b')
        observe_native(serial,build,output,modern_only=modern_only)
    finally:
        require(installed(serial,output/"b09-preflight-after.txt")==before,"B09_PREFLIGHT_INSTALL_CHANGED")


def observe_isolated_b01_cases(serial, apk, build, originals):
    # A broken report UI must not discard independent API 34 observations.
    from b01_report_cases import run_isolated_cases
    output = originals / 'independent-native'
    output.mkdir()
    require('Success' in adb(serial, 'install', apk), 'B01_NATIVE_PREFLIGHT_INSTALL')
    try:
        identity = installed(serial, output / 'installed.txt')
        require(identity['apkSha256'] == build['apkSha256'], 'B01_NATIVE_TARGET_CHANGED')
        tests, = (ROOT / 'app/build/outputs/apk/androidTest/debug').glob('*.apk')
        require('Success' in adb(serial, 'install', '-r', '-t', tests), 'B01_NATIVE_PREFLIGHT_TEST_INSTALL')
        checkpoint_failures = {}
        if build['fieldRepair211']['repairBatch'] == 'B05':
            from b05_checkpoint_cases import run_device as run_checkpoints
            checkpoint_failures = run_checkpoints(serial, build, originals)
            require(installed(serial, output / 'after-checkpoint-install.txt') == identity,
                    'B05_CHECKPOINT_INSTALL_CHANGED')
        if build['fieldRepair211']['repairBatch'] == 'B08':
            from b08_matrix_cases import observe_projections
            try:
                observe_projections(serial,build,originals)
            except (ValueError,OSError,subprocess.SubprocessError) as error:
                checkpoint_failures['b08-device'] = str(error)
            require(installed(serial, output / 'after-matrix-install.txt') == identity,'B08_MATRIX_INSTALL_CHANGED')
        if build['fieldRepair211']['repairBatch'] == 'B09':
            from b09_qualification_cases import observe_native
            factory=Path(os.environ['RUNNER_TEMP'])/'b09-factory'
            try:
                observe_native(serial,build,originals,factory)
            except (ValueError,OSError,subprocess.SubprocessError) as error:
                checkpoint_failures['b09-device'] = str(error)
            require(installed(serial, output / 'after-qualification-install.txt') == identity,
                    'B09_QUALIFICATION_INSTALL_CHANGED')
        if build['fieldRepair211']['repairBatch'] == 'B10':
            from b10_coverage_cases import run_device as run_coverage, verify_mainline
            try:
                run_coverage(serial,build,originals,case='opportunities')
                verify_mainline(build['fieldRepair211'], lambda name: (originals / name).read_bytes(),
                                build['apkSha256'], build['ciRun'])
            except (ValueError, OSError, subprocess.SubprocessError) as error:
                import traceback
                traceback.print_exc()
                checkpoint_failures['b10-coverage'] = str(error)
            require(installed(serial,output / 'after-coverage-install.txt') == identity, 'B10_COVERAGE_INSTALL_CHANGED')
        if build['fieldRepair211']['repairBatch'] == 'B11':
            from b11_delivery_cases import run_device as run_delivery
            for case in ('installed-identity', 'coverage-timeline'):
                run_delivery(serial, build, originals, case, identity)
            require(installed(serial, output / 'after-final-delivery-install.txt') == identity,
                    'B11_FINAL_DELIVERY_INSTALL_CHANGED')
        if build['fieldRepair211']['repairBatch'] == 'B07':
            from b07_evolution_cases import run_device as run_evolution
            checkpoint_failures = run_evolution(serial, build, originals)
            require(installed(serial, output / 'after-evolution-install.txt') == identity,
                    'B07_EVOLUTION_INSTALL_CHANGED')
        if build['fieldRepair211']['repairBatch'] == 'B06':
            from b06_training_cases import run_device as run_training, run_predecessor_regression
            checkpoint_failures = run_training(serial, build, originals)
            checkpoint_failures.update(run_predecessor_regression(serial, build, originals))
            require(installed(serial, output / 'after-training-install.txt') == identity,
                    'B06_TRAINING_INSTALL_CHANGED')
        if build['fieldRepair211']['repairBatch'] in SCHEDULER_REGRESSION_BATCHES:
            from b03_scheduler_cases import run_device as run_scheduler
            run_scheduler(serial, build, originals)
        if build['fieldRepair211']['repairBatch'] in STORAGE_REGRESSION_BATCHES:
            from b02_storage_cases import run_device
            run_device(serial, build, originals)
            # Transport stage B03 selects its own legacy cases later on the debug install.
            # The retained B01 writer admission contract also runs on these release bytes.
            case = 'R341-B02-01-T02'
            run_inherited_android_case(serial, Path(os.environ['STARCORE_R341_PLAN_ROOT']),
                                       build['sourceCommit'], originals, case)
            after = installed(serial, output / 'after-writer-install.txt')
            require(after == identity, 'B02_INHERITED_WRITER_INSTALL_CHANGED')
            write_json(originals / 'b02-inherited-writer.json', {
                'case': case, 'run': str(build['ciRun']), 'sourceCommit': build['sourceCommit'],
                'apkSha256': build['apkSha256'], 'before': identity, 'after': after, 'exitCode': 0,
                'argv': read(originals / (case + '-argv.json')),
                'eventsSha256': sha(originals / (case + '-events.json')),
                'traceSha256': sha(originals / (case + '-native.log')),
            })
        cases, failures = run_isolated_cases(serial, output)
        write_json(output / 'native-cases.json', dict(sourceCommit=build['sourceCommit'],
                   run=build['ciRun'], installed=identity, testApkSha256=sha(tests), cases=cases, failures=failures))
        return checkpoint_failures
    finally:
        require('Success' in adb(serial, 'uninstall', PACKAGE), 'B01_NATIVE_PREFLIGHT_UNINSTALL')


def predecessor_report(driver, serial, originals, tag, *, recover=False):
    adb(serial, 'shell', 'pm', 'grant', PACKAGE, 'android.permission.POST_NOTIFICATIONS')
    try:
        from report_interactions import open_report
        open_report(driver)
        try:
            driver.wait_for_report(tag)
        except RuntimeError as error:
            if not recover or str(error) != 'REPORT_NOT_READY_ON_EMULATOR':
                raise
            before = capture_report_failure(serial, originals / (tag + '-before-recovery.json'), driver.commit)
            job = before['job']['jobId']
            if not job or job != before['pointer'].get('jobId') or before['job']['stage'] == 'CANCELLED':
                raise
            try:
                open_report(driver, '取回上次报告或继续生成')
                driver.wait_for_report(tag + '-recovery')
            finally:
                after = capture_report_failure(serial, originals / (tag + '-after-recovery.json'), driver.commit)
            require(after['job']['jobId'] == job and after['pointer'].get('jobId') == job,
                    'B10_PREDECESSOR_REPORT_RECOVERY_CHANGED_JOB')
    except Exception:
        # Record navigation state without exporting potentially sensitive screen text.
        import xml.etree.ElementTree as ET
        last = driver.OUT / 'entry-1-last.xml'
        if last.is_file():
            nodes = list(ET.parse(last).getroot().iter('node'))
            write_json(originals / (tag + '-navigation.json'), {
                'uiSha256': sha(last), 'packages': sorted({n.get('package', '') for n in nodes}),
                'reportButtonVisible': any(n.get('text', '').startswith(driver.REPORT) for n in nodes),
                'menuVisible': any(n.get('text') == '完整检测报告' for n in nodes),
                'createActionVisible': any(n.get('text') == driver.CREATE for n in nodes),
            })
        raise


def verify_previous_field211_upgrade(serial, apk, release, build, originals, previous_acceptance=None, *, recover_report=False):
    import tempfile
    import report_ui_driver as driver
    sys.path.insert(0, str(ROOT / 'tools/r344'))
    import upgrade_readback

    old_source = 'fca1560f941925e306a2a621e71edab0c353e1ea'
    old_sha = 'eae8de644abf813991ae46bd84a30ac963a98cdb8dc44207e344c295c7206fc9'
    previous_url = ('https://github.com/gtt46461-star/starcore-public-build/releases/download/'
                    'r34.2-B01-fca1560f9419/STARCORE-R342-577311220-fca1560f9419-release.apk')
    old_code = 577311220
    expected_size = 29940896
    if previous_acceptance is not None:
        old_source = previous_acceptance["sourceCommit"]
        old_sha = previous_acceptance["apkSha256"]
        old_code = previous_acceptance["versionCode"]
        require(re.fullmatch(r"[a-f0-9]{40}",old_source) and re.fullmatch(r"[a-f0-9]{64}",old_sha)
                and type(old_code) is int and old_code < release["versionCode"],"B02_ACCEPTED_PREDECESSOR")
        prior_stage = f"B{int(previous_acceptance['batch'][1:])+1:02d}"
        previous_url = ("https://github.com/gtt46461-star/starcore-public-build/releases/download/"
                        f"r34.2-{prior_stage}-{old_source[:12]}/STARCORE-R342-{old_code}-{old_source[:12]}-release.apk")
        expected_size = None
    with tempfile.TemporaryDirectory(prefix='field211-previous-', dir=os.environ['RUNNER_TEMP']) as temp:
        work = Path(temp)
        previous = work / 'previous.apk'
        subprocess.run(['curl', '--fail', '--location', '--silent', '--show-error', '--retry', '3',
                        '--output', str(previous), previous_url], check=True, timeout=150)
        require((expected_size is None or previous.stat().st_size == expected_size) and sha(previous) == old_sha,
                'FIELD211_PREVIOUS_RELEASE_BYTES')
        require('Success' in adb(serial, 'install', previous), 'FIELD211_PREVIOUS_RELEASE_INSTALL')
        old = installed(serial, originals / 'field211-predecessor-installed.txt')
        require(old['versionCode'] == old_code and old['apkSha256'] == old_sha,
                'FIELD211_PREVIOUS_RELEASE_INSTALLATION')
        driver.commit = old_source
        driver.out = {'reportReadbacks': [], 'activeProfile': 'COMPACT_DIAGNOSTIC'}
        predecessor_report(driver, serial, originals, 'field211-predecessor-original', recover=recover_report)
        from b01_report_cases import instrument_command, verify_native_log
        import uuid
        require(re.fullmatch(r"emulator-[0-9]+",serial) and adb(serial,"shell","getprop","ro.kernel.qemu")=="1",
                "B01_PREDECESSOR_DISPOSABLE_REQUIRED")
        tests, = (ROOT/"app/build/outputs/apk/androidTest/debug").glob("*.apk")
        require("Success" in adb(serial,"install","-r","-t",tests),"B01_PREDECESSOR_INSTRUMENTATION")
        fixture="R344-b01-upgrade-"+uuid.uuid4().hex[:20]
        method=("R344B02StorageNativeTest#seedAcceptedPredecessorRows" if previous_acceptance is not None
                else "R344SignedReportPressureTest#seedPredecessorPreservationRows")
        argv=instrument_command(serial,method,fixture,real=True)
        if previous_acceptance is not None:
            argv[-1:-1]=["-e","acceptedVersion",str(old_code),"-e","acceptedApkSha256",old_sha]
        seed=subprocess.run(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=240)
        (originals/"upgrade-fixture.log").write_bytes(seed.stdout)
        require(seed.returncode==0,"B01_UPGRADE_FIXTURE_FAILED")
        verify_native_log(seed.stdout)
        if previous_acceptance is not None:
            from b02_storage_cases import startup_upgrade_phase
            journal_owner = "upgrade-"+uuid.uuid4().hex[:16]
            startup_before = startup_upgrade_phase(serial,fixture,journal_owner,originals,"seedPreviousStartupOriginals")
            require(startup_before["readback"]["installedVersion"]==old_code,"B02_STARTUP_SEED_VERSION")
        scheduler_seed=None
        if previous_acceptance is not None and build['fieldRepair211']['repairBatch'] in SCHEDULER_REGRESSION_BATCHES:
            from b03_scheduler_cases import seed_legacy
            scheduler_seed=seed_legacy(serial,originals,previous_acceptance)
        original_db = upgrade_readback.capture(adb, serial, work/'before', PACKAGE, release['databaseName'])

        require('Success' in adb(serial, 'install', '-r', apk), 'FIELD211_PREVIOUS_COVER_INSTALL')
        new = installed(serial, originals / 'field211-predecessor-cover-installed.txt')
        require(new == {'versionCode': release['versionCode'], 'uid': old['uid'], 'apkSha256': build['apkSha256']},
                'FIELD211_PREVIOUS_COVER_IDENTITY')
        if previous_acceptance is not None:
            startup_after=startup_upgrade_phase(serial,fixture,journal_owner,originals,"reopenPreviousStartupAfterCover")
            before,after=startup_before["readback"],startup_after["readback"]
            require(before["owner"]==after["owner"]==journal_owner and before["open"]==after["open"]
                    and before["originalFrames"]==after["originalFrames"] and len(set(after["originalFrames"]))==17
                    and after["installedVersion"]==new["versionCode"] and after["interrupted"]==1
                    and after["allFrames"]==898 and after["sealed"],"B02_STARTUP_UPGRADE_READBACK")
            write_json(originals/"startup-upgrade.json",dict(sourceCommit=build["sourceCommit"],apkSha256=new["apkSha256"],
                       run=str(build["ciRun"]),beforeInstall=old,afterInstall=new,before=startup_before,after=startup_after))
        if scheduler_seed is not None:
            from b03_scheduler_cases import after_cover
            after_cover(serial,build,originals,scheduler_seed)
        driver.commit = build['sourceCommit']
        driver.out = {'reportReadbacks': [], 'activeProfile': 'COMPACT_DIAGNOSTIC'}
        predecessor_report(driver, serial, originals, 'field211-predecessor-cover', recover=recover_report)
        upgraded_db = upgrade_readback.capture(adb, serial, work/'after', PACKAGE, release['databaseName'])
        proof = upgrade_readback.verify(original_db, upgraded_db)
        import sqlite3
        require(all(row['originalRows']>0 for row in proof['tables'].values()),'B01_NONEMPTY_UPGRADE_PREIMAGE')
        with sqlite3.connect(original_db.resolve().as_uri()+"?mode=ro",uri=True) as db:
            for table,keys in upgrade_readback.KEYS.items():
                sample=db.execute("SELECT "+",".join(keys)+" FROM "+table+" ORDER BY "+",".join(keys)+" LIMIT 1").fetchone()
                proof['tables'][table]['sampleSha256']=hashlib.sha256(json.dumps(sample).encode()).hexdigest()
        broken=work/"changed-model.sqlite"
        with sqlite3.connect(upgraded_db) as src,sqlite3.connect(broken) as damaged:
            src.backup(damaged)
            damaged.execute("UPDATE v48_model_artifact SET checksum=? WHERE model_id=?",("damaged",fixture))
        try:
            upgrade_readback.verify(original_db,broken)
        except ValueError as error:
            require(str(error)=="FIELD211_UPGRADE_ORIGINAL_LOST:v48_model_artifact","B01_WRONG_UPGRADE_REJECTION")
            write_json(originals/"upgrade-checksum-rejected.json",{"input":fixture,"reason":str(error),
                       "originalSha256":sha(original_db),"alteredSha256":sha(broken)})
        else:
            raise ValueError("B01_ALTERED_MODEL_ACCEPTED")
        if previous_acceptance is not None and build['fieldRepair211']['repairBatch'] == 'B11':
            cleared = work / 'cleared-upgrade.sqlite'
            with sqlite3.connect(upgraded_db) as src, sqlite3.connect(cleared) as missing:
                src.backup(missing)
                missing.execute('DELETE FROM draws')
            try:
                upgrade_readback.verify(original_db,cleared)
            except ValueError as error:
                require(str(error)=='FIELD211_UPGRADE_ORIGINAL_LOST:draws','B11_WRONG_CLEARED_DATABASE_REFUSAL')
                write_json(originals/'upgrade-cleared-database-rejected.json',
                           dict(reason=str(error),table='draws',originalSha256=sha(upgraded_db),changedSha256=sha(cleared)))
            else:
                raise ValueError('B11_CLEARED_DATABASE_ACCEPTED')
        proof['fixture']={"scope":"DISPOSABLE_INJECTED_HISTORICAL_ROWS","name":fixture,"argv":argv,"exitCode":seed.returncode}
        write_json(originals / 'field211-predecessor-upgrade.json',
                   dict(proof, sourceBefore=old_source, sourceAfter=build['sourceCommit'],
                        beforeApk=old_sha, afterApk=build['apkSha256'], beforeInstall=old, afterInstall=new,
                        previousDownload=previous_url))
        require('Success' in adb(serial, 'uninstall', PACKAGE), 'DISPOSABLE_PREDECESSOR_TEST_UNINSTALL_FAILED')


def observe_signed_predecessor_upgrades(serial, apk, release, build, originals, active):
    targets = [('legacy-220', originals, None)]
    if active in STORAGE_REGRESSION_BATCHES:
        ledger = read(Path(os.environ['R344_LEDGER']))
        prior_batch = f'B{int(active[1:])-1:02d}'
        prior = ledger['batches'][prior_batch]
        require(prior['status'] == 'SIGNED_ENGINEERING_ACCEPTED'
                and prior['acceptanceSha256'] == ledger['batches'][active]['previousAcceptanceSha256'],
                'SIGNED_PREDECESSOR_REQUIRED')
        directory = originals / 'b02-predecessor'
        directory.mkdir()
        targets.append((prior_batch, directory, prior['acceptance']))
    failures = {}
    for scope, directory, accepted in targets:
        try:
            verify_previous_field211_upgrade(serial, apk, release, build, directory, accepted,
                                             recover_report=active in ('B10','B11'))
        except Exception as error:
            import traceback
            traceback.print_exc()
            failures[scope] = str(error)
            require(re.fullmatch(r'emulator-[0-9]+',serial) and adb(serial,'shell','getprop','ro.kernel.qemu') == '1',
                    'B01_RECOVERY_REQUIRES_DISPOSABLE_EMULATOR')
            if adb(serial, 'shell', 'pm', 'path', PACKAGE):
                require('Success' in adb(serial, 'uninstall', PACKAGE), 'B01_DISPOSABLE_PREDECESSOR_CLEANUP')
            if active not in ('B10','B11'):
                break
        finally:
            if accepted is not None:
                for original in directory.iterdir():
                    if original.is_file():
                        original.rename(originals / (original.name if original.name.startswith('b03-') else 'b02-' + original.name))
    if not failures:
        return None
    reason = ','.join(scope + ':' + message for scope,message in failures.items())
    write_json(originals / 'b01-predecessor-failure.json', dict(
        sourceCommit=build['sourceCommit'], apkSha256=build['apkSha256'], run=build['ciRun'], error=reason, failures=failures))
    return reason


def run_inherited_b01(serial, plan, source, originals):
    import xml.etree.ElementTree as ET
    selector = 'com.ethk3.novaonepro.r341.R341B01ContractTest'
    scope = 'R342_B01_INHERITED_' + source[:12]
    cases = {x['id'] for x in read(plan / 'ACCEPTANCE_MATRIX.json')['cases']
             if x['id'].startswith('R341-B01-') and x['id'] not in ('R341-B01-01-T01', 'R341-B01-01-T02')}
    require(len(cases) == 8, 'B01_INHERITED_CASE_SELECTION')
    argv = ['./gradlew', '--no-daemon', '--max-workers=4', ':app:connectedDebugAndroidTest',
            '-Pr30Instrumentation=true', '-Pandroid.testInstrumentationRunnerArguments.class=' + selector,
            '-Pandroid.testInstrumentationRunnerArguments.r30Sandbox=' + scope]
    write_json(originals / 'android-argv.json', argv)
    results = ROOT / 'app/build/outputs/androidTest-results/connected'
    if results.is_dir():
        shutil.rmtree(results)
    with (originals / 'android-gradle.log').open('x') as log:
        returncode = subprocess.run(argv, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT, timeout=1200).returncode
    recorded = {}
    for line in adb(serial, 'logcat', '-d', '-v', 'brief', 'STARCORE_R341:I', '*:S').splitlines():
        _, marker, raw = line.partition('R341_INSTRUMENTATION ')
        if not marker:
            continue
        row = json.loads(raw)
        if row.get('r30Sandbox') == scope:
            require(row['source_commit'] == source, 'ANDROID_RESULT_HAS_WRONG_SOURCE')
            recorded.setdefault(row['case_id'], []).append(row['event'])
    write_json(originals / 'android-markers.json', recorded)
    checked = []
    for index, xml in enumerate(sorted(results.rglob('*.xml'))):
        dest = originals / f'android-native-{index}.xml'
        shutil.copyfile(xml, dest)
        for case in ET.parse(dest).iter('testcase'):
            require(case.get('classname') == selector and not any(child.tag in ('failure', 'skipped', 'error') for child in case),
                    'ANDROID_CASE_FAILED_OR_SKIPPED')
            checked.append(case.get('name'))
    methods = {f"test_r341_b01_{case.split('-')[-2]}_t{case[-2:]}" for case in cases}
    require(returncode == 0 and len(checked) == 8 and set(checked) == methods and set(recorded) == cases
            and all(events == ['CASE_ENTER', 'CASE_ASSERTIONS_COMPLETE'] for events in recorded.values()),
            'ANDROID_INHERITED_B01_CONTRACT_FAILED')
    return sorted(cases)


def run_android_case(serial, source, result_dir, *, case_id, selector, scope, phase=None):
    test_package = PACKAGE + '.test'
    runner = test_package + '/com.ethk3.novaonepro.R30FaultAndroidRunner'
    arguments = ['shell', 'am', 'instrument', '-w', '-r', '-e', 'class', selector, '-e', 'r30Sandbox', scope]
    if phase:
        arguments.extend(['-e', 'r342Phase', phase])
    arguments.append(runner)
    stem = case_id if phase is None else case_id + '-' + phase
    write_json(result_dir / (stem + '-argv.json'), ['adb', '-s', serial, *arguments])
    output = subprocess.run(['adb', '-s', serial, *arguments], capture_output=True, text=True, timeout=600)
    (result_dir / (stem + '-native.log')).write_text(output.stdout + '\n' + output.stderr)
    require(output.returncode == 0 and re.search(r'OK \(1 test\)', output.stdout),
            'ANDROID_CASE_FAILED:' + stem)
    require(not re.search(r'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed', output.stdout),
            'ANDROID_CASE_RUNNER_FAILURE:' + stem)
    tag = 'STARCORE_R342' if phase else 'STARCORE_R341'
    prefix = 'R342_INSTRUMENTATION ' if phase else 'R341_INSTRUMENTATION '
    selected = []
    for line in adb(serial, 'logcat', '-d', '-v', 'brief', tag + ':I', '*:S').splitlines():
        _, marker, data = line.partition(prefix)
        if not marker:
            continue
        event = json.loads(data)
        if phase and (event.get('scope'), event.get('phase'), event.get('caseId')) == (scope, phase, case_id):
            require(event['sourceCommit'] == source, 'ANDROID_RESULT_HAS_WRONG_SOURCE')
            selected.append(event)
        elif not phase and (event.get('r30Sandbox'), event.get('case_id')) == (scope, case_id):
            require(event.get('source_commit', event.get('sourceCommit')) == source, 'ANDROID_RESULT_HAS_WRONG_SOURCE')
            selected.append(event)
    require([event['event'] for event in selected] == ['CASE_ENTER', 'CASE_ASSERTIONS_COMPLETE'],
            'ANDROID_CASE_ASSERTIONS_NOT_OBSERVED:' + stem)
    write_json(result_dir / (stem + '-events.json'), selected)
    return selected[-1]


def run_inherited_android_case(serial, plan, source, originals, case):
    argv = json.loads(subprocess.run([sys.executable, '-B', str(plan / 'tools/dispatch5.py'),
                      '--plan', str(plan), '--case', case], cwd=ROOT, capture_output=True, text=True,
                      check=True).stdout)
    selector = next(x.split('=', 1)[1] for x in argv if x.startswith('-Pandroid.testInstrumentationRunnerArguments.class='))
    scope = next(x.split('=', 1)[1] for x in argv if x.startswith('-Pandroid.testInstrumentationRunnerArguments.r30Sandbox='))
    if case == 'A-B10-01b':
        require(selector == 'com.ethk3.novaonepro.r341.R341B10ContractTest#test_a_b10_01b',
                'INHERITED_STORAGE_SELECTOR_CHANGED')
        compatible = ('com.ethk3.novaonepro.R344B09QualificationNativeTest'
                      '#parallelPhysicalReservationUsesCurrentReportHeadroom')
        row = run_android_case(serial, source, originals, case_id=case, selector=compatible, scope=scope)
        require(row['selected_class'] + '#' + row['selected_method'] == compatible
                and row['oldFixtureRefusal'] == row['parallelRefusal'] == 'FREE_SPACE_RESERVE'
                and row['productionMetadataBytes'] > row['previousFixtureMetadataBytes']
                and row['requestedBytes'] == 1_000_000_000 and row['preservedBytes'] == 8192,
                'INHERITED_STORAGE_RESERVATION_READBACK')
        write_json(originals / (case + '-selector-compatibility.json'),
                   {'case': case, 'sourceCommit': source, 'planSelector': selector,
                    'executedSelector': compatible, 'reason': 'PRODUCTION_REPORT_METADATA_HEADROOM',
                    'readbackSha256': sha(originals / (case + '-events.json'))})
        return
    run_android_case(serial, source, originals, case_id=case, selector=selector, scope=scope)


def run_native_batch(stage, serial, plan, source, originals):
    debug, = (ROOT / 'app/build/outputs/apk/debug').glob('*.apk')
    tests, = (ROOT / 'app/build/outputs/apk/androidTest/debug').glob('*.apk')
    require('Success' in adb(serial, 'install', debug), 'INSTRUMENTATION_APP_INSTALL_FAILED')
    require('Success' in adb(serial, 'install', '-t', tests), 'INSTRUMENTATION_RUNNER_INSTALL_FAILED')
    current = Path(os.environ['STARCORE_R342_PLAN_ROOT'])
    selected = [case for case in read(current / 'ACCEPTANCE_MATRIX.json')['cases'] if case['batch'] == stage]
    require(len(selected) == {'B02': 4, 'B03': 5, 'B04': 3, 'B05': 5, 'B06': 4, 'B07': 7,
                              'B08': 12, 'B09': 2, 'B10': 4, 'B11': 7, 'B12': 2}[stage], 'R342_STAGE_CASE_SELECTION')
    for case in selected:
        method = 'test_' + case['issue_id'].lower().replace('-', '_')
        selector = 'com.ethk3.novaonepro.r342.R342' + stage + 'ContractTest#' + method
        scope = 'R342_' + case['issue_id'].replace('-', '_') + '_' + source[:12]
        phase = 'normal' if case['level'] == 'ENGINEERING' else 'engineering-probe'
        run_android_case(serial, source, originals, case_id=case['id'], selector=selector, scope=scope, phase=phase)
        if case['issue_id'] == 'R342-004':
            restart_scope = scope + '_RESTART'
            first = run_android_case(serial, source, originals, case_id=case['id'], selector=selector,
                                     scope=restart_scope, phase='stage-restart')
            adb(serial, 'shell', 'am', 'force-stop', PACKAGE)
            second = run_android_case(serial, source, originals, case_id=case['id'], selector=selector,
                                      scope=restart_scope, phase='restart')
            require(first['pid'] != second['pid'], 'ANDROID_WRITER_RESTART_NOT_OBSERVED')
    inherited_cases = [case for case in read(plan / 'ACCEPTANCE_MATRIX.json')['cases']
                       if case['id'].startswith(('R341-' + stage + '-', 'A-' + stage + '-'))
                       or stage == 'B07' and case['id'] == 'R341-B08-04-A01']
    inherited = [case['id'] for case in inherited_cases if case['level'] == 'ENGINEERING'
                 and case['test_contract'].get('android_scope_contract')]
    require(len(inherited) == {'B02': 8, 'B03': 8, 'B04': 14, 'B05': 7, 'B06': 15, 'B07': 16,
                               'B08': 21, 'B09': 14, 'B10': 12, 'B11': 12, 'B12': 0}[stage], 'R342_STAGE_INHERITED_CASE_SELECTION')
    for case in inherited:
        run_inherited_android_case(serial, plan, source, originals, case)
    current_engineering = [case['id'] for case in selected if case['level'] == 'ENGINEERING']
    engineering_probes = [case['id'] for case in selected if case['level'] != 'ENGINEERING']
    awaiting_field = {case['id']: case['level'] for case in selected + inherited_cases if case['level'] != 'ENGINEERING'}
    return inherited, current_engineering, engineering_probes, awaiting_field


def observe_inherited_b12(plan, originals):
    cases = [case for case in read(plan / 'ACCEPTANCE_MATRIX.json')['cases']
             if case['batch'] == 'B12' and case['level'] == 'ENGINEERING']
    require(len(cases) == 10, 'R342_STAGE_INHERITED_HOST_SELECTION')
    receipts = {}
    for case in cases:
        case_id = case['id']
        receipt = originals / (case_id+'-host.json')
        command = [sys.executable, '-B', 'tools/r341/test_b12_contracts.py',
                   '--plan', str(plan), '--repo', str(ROOT), '--out', str(receipt), '--case', case_id]
        result = subprocess.run(command,cwd=ROOT,capture_output=True,text=True,timeout=420)
        (originals/(case_id+'-host.log')).write_text(result.stdout+'\n'+result.stderr)
        receipts[case_id] = {'exitCode':result.returncode,
                             'outcome':read(receipt)['outcome'] if receipt.is_file() else None}
        # Some B12 cases consume independently produced delivery or field originals.
        # These exit codes describe the available evidence. The full ledger retains each one.
    return receipts



def observe_b04_engineering_preflight(serial, apk, build, originals):
    sys.path.insert(0, str(ROOT / "tools/r344"))
    from b04_realtime_cases import run_device, run_original_process_faults, run_service_process_recovery
    require("Success" in adb(serial, "install", apk), "B04_PREFLIGHT_APK_INSTALL")
    try:
        before = installed(serial, originals / "b04-preflight-installed.txt")
        require(before["apkSha256"] == build["apkSha256"], "B04_PREFLIGHT_WRONG_APK")
        tests, = (ROOT / "app/build/outputs/apk/androidTest/debug").glob("*.apk")
        require("Success" in adb(serial, "install", "-r", "-t", tests), "B04_PREFLIGHT_TEST_INSTALL")
        failures = run_device(serial, build, originals)
        process_error = None
        try:
            run_original_process_faults(serial, build, originals)
        except (ValueError, KeyError, RuntimeError, OSError, subprocess.SubprocessError) as error:
            process_error = type(error).__name__
        service_error = None
        try:
            run_service_process_recovery(serial, build, originals)
        except (ValueError, KeyError, RuntimeError, OSError, subprocess.SubprocessError) as error:
            service_error = type(error).__name__
        after = installed(serial, originals / "b04-preflight-after.txt")
        require(after == before, "B04_PREFLIGHT_APK_REPLACED")
        receipt = {
            "sourceCommit": build["sourceCommit"], "apkSha256": build["apkSha256"],
            "run": str(build["ciRun"]), "installed": after, "testApkSha256": sha(tests),
            "scope": "SIGNED_ENGINEERING_DIAGNOSTIC", "failureCases": sorted(failures),
            "processFaultsError": process_error, "serviceRecoveryError": service_error}
        write_json(originals / "b04-preflight.json", receipt)
        print("R344_B04_PREFLIGHT_STATE=" + json.dumps({
            "sourceCommit": build["sourceCommit"], "apkSha256": build["apkSha256"],
            "run": str(build["ciRun"]), "failedCases": sorted(failures),
            "processFaultsError": process_error, "serviceRecoveryError": service_error, "receiptSha256": sha(originals / "b04-preflight.json"),
            "nativeIndexSha256": sha(originals / "b04-native.json")}), flush=True)
        require(not failures, "B04_PREFLIGHT_FAILED:" + ",".join(failures))
        require(process_error is None, "B04_PREFLIGHT_PROCESS_FAULTS_FAILED")
        require(service_error is None, "B04_PREFLIGHT_SERVICE_RECOVERY_FAILED")
    finally:
        require("Success" in adb(serial, "uninstall", PACKAGE), "B04_PREFLIGHT_DEVICE_CLEANUP")


def main():
    stage = os.environ['STAGE']
    source = os.environ['SOURCE']
    temp = Path(os.environ['RUNNER_TEMP'])
    originals = temp / 'engineering'
    release = read(ROOT / 'release/release_manifest.json')
    apk, = (ROOT / 'app/build/outputs/apk/release').glob('*.apk')
    build = read(temp / 'build/CI_BUILD_RECEIPT.json')
    require(build['sourceCommit'] == source and build['r342PlanCommit'] == PLAN_COMMIT
            and build['r342PlanManifestSha256'] == SEAL and build['r342Batch'] == stage
            and build['apkSha256'] == sha(apk), 'ANDROID_CANDIDATE_BUILD_IDENTITY_MISMATCH')
    serial = subprocess.run(['adb', 'get-serialno'], capture_output=True, text=True, check=True).stdout.strip()
    require(re.fullmatch(r'emulator-[0-9]+', serial), 'DISPOSABLE_ANDROID_CI_REQUIRED')
    require(adb(serial, 'shell', 'getprop', 'ro.build.version.sdk') == '34', 'ANDROID_API_LEVEL_MISMATCH')
    field = field_contract.bound_field(ROOT, build=build)
    baseline_identity = field_contract.baseline(field) if field else None
    current211 = None
    if (ROOT/'release/field211_plan_binding.json').exists():
        owner211 = field_contract.binding.release_owner(ROOT, 'r344')
        current211 = owner211.bound(ROOT, build=build)
        baseline_identity = owner211.baseline()
    if sys.argv[1:] == ["--b09-modern-first"]:
        require(current211 is not None and current211["repairBatch"] == "B09" and stage == "B10",
                "B09_MODERN_FIRST_BINDING")
        sys.path.insert(0,str(ROOT / "tools/r344"))
        observe_b09_preview(serial,apk,build,originals/"b09-modern-first",modern_only=True)
        return
    if sys.argv[1:] == ['--b11-mainline-first']:
        require(current211 is not None and current211['repairBatch']=='B11' and stage=='B12', 'B11_MAINLINE_FIRST_BINDING')
        sys.path.insert(0,str(ROOT/'tools/r344'))
        from b11_delivery_cases import run_device
        require('Success' in adb(serial,'install',apk),'B11_MAINLINE_APK_INSTALL')
        before = installed(serial, originals/'b11-mainline-before.txt')
        require(before['apkSha256']==build['apkSha256'],'B11_MAINLINE_WRONG_APK')
        tests, = (ROOT/'app/build/outputs/apk/androidTest/debug').glob('*.apk')
        require('Success' in adb(serial,'install','-r','-t',tests),'B11_MAINLINE_TEST_INSTALL')
        run_device(serial,build,originals,'modern-mainline',before)
        after = installed(serial,originals/'b11-mainline-after.txt')
        require(after==before,'B11_MAINLINE_INSTALL_CHANGED')
        write_json(originals/'b11-mainline-installation.json',dict(before=before,after=after))
        return
    if sys.argv[1:] in (['--b10-coverage-first'], ['--b10-mainline-first']):
        require(current211 is not None and current211['repairBatch'] == 'B10' and stage == 'B11', 'B10_COVERAGE_FIRST_BINDING')
        sys.path.insert(0,str(ROOT / 'tools/r344'))
        from b10_coverage_cases import run_device
        modern = sys.argv[1:] == ['--b10-mainline-first']
        output = originals if modern else originals / 'b10-coverage-first'
        output.mkdir(exist_ok=True)
        prefix = 'b10-mainline-preflight' if modern else 'b10-preflight'
        require('Success' in adb(serial,'install',apk), 'B10_PREFLIGHT_APK_INSTALL')
        before = installed(serial,output / (prefix + '-installed.txt'))
        require(before['apkSha256'] == build['apkSha256'], 'B10_PREFLIGHT_WRONG_APK')
        tests, = (ROOT / 'app/build/outputs/apk/androidTest/debug').glob('*.apk')
        require('Success' in adb(serial,'install','-r','-t',tests), 'B10_PREFLIGHT_TEST_INSTALL')
        try:
            run_device(serial, build, output, case='modern-mainline' if modern else 'opportunities')
        finally:
            after = installed(serial, output / (prefix + '-after.txt'))
            require(after == before, 'B10_PREFLIGHT_INSTALL_CHANGED')
        if modern:
            write_json(output / 'b10-b09-mainline-installation.json',
                       dict(before=before, after=after, sourceCommit=build['sourceCommit'], run=str(build['ciRun'])))
        return
    if os.environ.get("R344_ENGINEERING_PREFLIGHT") == "1":
        if current211 is not None and current211["repairBatch"] == "B09" and stage == "B10":
            sys.path.insert(0,str(ROOT / "tools/r344"))
            observe_b09_preview(serial,apk,build,originals)
            return
        if current211 is not None and current211["repairBatch"] == "B08" and stage == "B09":
            sys.path.insert(0,str(ROOT / "tools/r344"))
            from b08_matrix_cases import observe_projections
            require("Success" in adb(serial, "install", apk), "B08_PREFLIGHT_APK_INSTALL")
            before = installed(serial, originals / "b08-preflight-installed.txt")
            require(before["apkSha256"] == build["apkSha256"], "B08_PREFLIGHT_WRONG_APK")
            tests, = (ROOT / "app/build/outputs/apk/androidTest/debug").glob("*.apk")
            require("Success" in adb(serial, "install", "-r", "-t", tests), "B08_PREFLIGHT_TEST_INSTALL")
            observe_projections(serial, build, originals)
            require(installed(serial, originals / "b08-preflight-after.txt") == before, "B08_PREFLIGHT_INSTALL_CHANGED")
            return
        require(current211 is not None and current211["repairBatch"] == "B04" and stage == "B05",
                "B04_PREFLIGHT_FORMAL_BINDING")
        observe_b04_engineering_preflight(serial, apk, build, originals)
        return
    b04_native_failure = None
    if current211 and current211['repairBatch'] == 'B04':
        # Run the controlled live-source campaign on the exact signed bytes before the separate
        # inherited report campaign disables all emulator radios for offline export verification.
        try:
            observe_b04_engineering_preflight(serial, apk, build, originals)
        except Exception as error:
            b04_native_failure = str(error)
            print('B04_SIGNED_NATIVE_FAILURE=' + b04_native_failure, flush=True)
    baseline_name = baseline_identity['file'] if baseline_identity else 'baseline152.apk'
    baseline_sha = baseline_identity['sha256'] if baseline_identity else BASELINE_APK
    campaign = signed_report_campaign(serial,originals,build,baseline_sha) if current211 or stage == 'B12' else None
    extra_report_cases = None
    predecessor_failure = None
    checkpoint_failures = {}
    if current211 and current211['repairBatch'] in REPORT_REGRESSION_BATCHES:
        sys.path.insert(0,str(ROOT/'tools/r344'))
        import report_interactions
        import report_ui_driver as menu_driver
        report_interactions.install_menu_navigator(menu_driver)
        active = current211['repairBatch']
        if active in ('B10','B11'):
            predecessor_failure = observe_signed_predecessor_upgrades(serial, apk, release, build, originals, active)
            checkpoint_failures = observe_isolated_b01_cases(serial, apk, build, originals)
        else:
            checkpoint_failures = observe_isolated_b01_cases(serial, apk, build, originals)
            predecessor_failure = observe_signed_predecessor_upgrades(serial, apk, release, build, originals, active)
        extra_report_cases = lambda capture: run_b01_export_cases(capture, apk, build, originals)
    cover_install(serial, temp / baseline_name, apk, release, originals, campaign, baseline_identity, extra_report_cases)

    old_plan = Path(os.environ['STARCORE_R341_PLAN_ROOT'])
    host_cases = []
    field_probes = []
    awaiting_field = {}
    inherited_b12 = {}
    if stage == 'B01':
        inherited = run_inherited_b01(serial, old_plan, source, originals)
        host = read(originals / 'b01-host-contracts.json')
        require(host['status'] == 'PASS' and host['sourceCommit'] == source
                and set(host['cases']) == {'R342-001', 'R342-002'}, 'ANDROID_BATCH_HOST_RECEIPT_MISMATCH')
        host_cases = sorted(host['cases'])
        current = []
    elif stage in ('B02', 'B03', 'B04', 'B05', 'B06', 'B07', 'B08', 'B09', 'B10', 'B11', 'B12'):
        inherited, current, field_probes, awaiting_field = run_native_batch(stage, serial, old_plan, source, originals)
        if stage == 'B12':
            inherited_b12 = observe_inherited_b12(old_plan,originals)
    else:
        raise ValueError('R342_STAGE_ANDROID_TESTS_NOT_IMPLEMENTED')
    field_evidence = None
    if field:
        subprocess.run([sys.executable, '-B', str(ROOT/'tools/r343/run_field_engineering.py'),
                        '--repo', str(ROOT), '--out', str(originals),
                        '--build-receipt', str(temp/'build/CI_BUILD_RECEIPT.json'), '--apk', str(apk)],
                       check=True, cwd=ROOT)
        field_receipt = read(originals/field_contract.RECEIPT)
        field_evidence = field_contract.verify_receipt(
            ROOT, field, field_receipt, field_contract.directory_reader(originals),
            apk_sha=sha(apk), run_id=os.environ['GITHUB_RUN_ID'])
        field_evidence['sha256'] = sha(originals/field_contract.RECEIPT)
    if predecessor_failure is not None:
        raise RuntimeError('B01_REQUIRED_PREDECESSOR_UPGRADE_FAILED:' + predecessor_failure)
    if b04_native_failure is not None:
        raise RuntimeError('B04_REQUIRED_SIGNED_NATIVE_FAILED:' + b04_native_failure)
    if checkpoint_failures:
        raise RuntimeError(current211['repairBatch'] + '_REQUIRED_SIGNED_NATIVE_FAILED:' + ','.join(sorted(checkpoint_failures)))
    if current211:
        owner211.record_cases(current211, originals, sha(apk), os.environ['GITHUB_RUN_ID'])
    receipt = {
        'schema': 'STARCORE_R342_BATCH_ENGINEERING_1', 'status': 'ENGINEERING_CHECKS_PASSED',
        'buildRun': os.environ['GITHUB_RUN_ID'], 'sourceCommit': source, 'batch': stage,
        'versionCode': release['versionCode'], 'apkSha256': sha(apk), 'planSha256': SEAL,
        'androidInheritedCases': inherited, 'hostIdentityCases': host_cases, 'androidCurrentCases': current,
        'androidProbesForFieldCases': field_probes, 'fieldCasesAwaitingOriginals': awaiting_field,
        'inheritedB12HostChecks': {case:row['exitCode'] for case,row in inherited_b12.items()},
        'vivoV2353A': 'NOT_RUN_DISPOSABLE_EMULATOR', 'physical24h': 'NOT_RUN',
        'physical72h': 'NOT_RUN', 'natural': 'NOT_RUN',
        'originals': {leaf.name: sha(leaf) for leaf in sorted(originals.iterdir()) if leaf.is_file()},
    }
    if field:
        receipt.update(fieldRepair173=field, fieldEngineeringEvidence=field_evidence,
                       sourceTree=field['sourceTree'])
    if current211:
        receipt['fieldRepair211'] = current211
        owner211.signed_originals(current211, receipt, lambda name:(originals/name).read_bytes(),
                                  sha(apk), os.environ['GITHUB_RUN_ID'])
    write_json(originals / 'batch-receipt.json', receipt)


if __name__ == '__main__':
    main()
