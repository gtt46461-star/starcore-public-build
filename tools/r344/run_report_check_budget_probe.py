#!/usr/bin/env python3
"""Exercise the original report check budget and same-snapshot continuation on an isolated signed installation."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time
import uuid
import zipfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools/r342'))
from ci_candidate_tests import PACKAGE, adb, installed, read, require, sha, write_json
from report_interactions import delivery_index, provider_readback, verify_published_zip

ORIGINAL_CERTIFICATE = 'd8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7'
REPORT_ROOT = f'/data/user/0/{PACKAGE}/files/r981_reports'
BUDGET_SECONDS = 180


def document(ui, path):
    body = ui.adb('shell', 'cat', path, check=False)
    return json.loads(body) if body.strip() else None


def observe(test, message, timeout):
    end = time.monotonic() + timeout
    while time.monotonic() < end:
        result = test()
        if result is not None:
            return result
        time.sleep(0.25)
    raise RuntimeError(message)


def disposable_storage(ui):
    serial = ui.DEVICE
    require(re.fullmatch(r'emulator-[0-9]+', serial) and adb(serial,'shell','getprop','ro.kernel.qemu') == '1'
            and adb(serial,'shell','getprop','ro.build.version.sdk') == '34', 'R344_DISPOSABLE_API34_REQUIRED')
    require(adb(serial,'shell','settings','get','global','airplane_mode_on') == '1'
            and not adb(serial,'shell','ip','route','show'), 'R344_REPORT_PROBE_REQUIRES_OFFLINE_FIXTURE')
    return serial


def available_data_kib(ui):
    value = ui.adb('shell', 'stat', '-f', '-c', '%a,%S', '/data').strip()
    require(re.fullmatch(r'[0-9]+,[1-9][0-9]*', value), 'R344_DATA_PARTITION_MEASUREMENT:' + value)
    blocks, block_bytes = map(int, value.split(','))
    return blocks * block_bytes // 1024


def verify_low_disk_resume(ui, build, retained, originals):
    serial = disposable_storage(ui)
    out = originals / 'field211-b01-low-space.json'
    before = installed(serial, originals / 'field211-b01-low-space-install.txt')
    require(before['apkSha256'] == build['apkSha256'], 'R344_B01_LOW_SPACE_INSTALLED_BYTES')
    available_before = available_data_kib(ui)
    # Leave room for the durable control records above their 256 MiB floor.
    # Snapshot admission adds the existing 18 MiB metadata reserve and still refuses.
    amount_mib = (available_before - 267 * 1024) // 1024
    require(256 <= amount_mib <= 10 * 1024, 'R344_B01_LOW_SPACE_FIXTURE_CAPACITY')
    scratch = '/data/local/tmp/r344-storage-' + uuid.uuid4().hex
    previous = document(ui, REPORT_ROOT + '/current-job.json')
    ui.commit = build['sourceCommit']
    ui.out = {'reportReadbacks': [], 'activeProfile': 'COMPACT_DIAGNOSTIC'}
    before_index = delivery_index(ui, retained['jobId'])
    verify_published_zip(before_index, retained)

    try:
        ui.adb('shell', 'fallocate', '-l', str(amount_mib * 1024 * 1024), scratch, check=False)
        if available_data_kib(ui) > 272 * 1024:
            ui.adb('shell', 'dd', 'if=/dev/zero', 'of=' + scratch, 'bs=1048576',
                   'count=' + str(amount_mib), 'conv=fsync', timeout=240)
        measured = available_data_kib(ui)
        require(260 * 1024 <= measured <= 272 * 1024, 'R344_B01_LOW_SPACE_FIXTURE_NOT_ESTABLISHED')
        print(f'R344_B01_DISK_PRESSURE availableKiB={measured}', flush=True)
        ui.report_entry()

        def paused():
            pointer = document(ui, REPORT_ROOT + '/current-job.json')
            if not pointer or pointer['jobId'] == (previous or {}).get('jobId'):
                return None
            job = pointer['jobId']
            require(re.fullmatch(r'[a-f0-9]{64}', job) and job == pointer['requestId'], 'R344_LOW_SPACE_JOB_IDENTITY')
            state = document(ui, f'{REPORT_ROOT}/jobs/{job}/job.json')
            if not state or state['mode'] != 'FULL_REPORT':
                return None
            if state['stage'] == 'FAILED':
                raise RuntimeError('R344_B01_LOW_SPACE_NOT_RETRYABLE:' + state['lastReason'])
            if state['stage'] == 'PAUSED' and state['lastReason'] == 'REPORT_RESOURCE_WAIT|FREE_SPACE_RESERVE':
                return state
            require(state['stage'] != 'READY_TO_SHARE', 'R344_LOW_SPACE_ADMISSION_BYPASSED')
            return None

        state = observe(paused, 'R344_B01_LOW_SPACE_NOT_PAUSED', 180)
        job = state['jobId']
        require(document(ui, f'{REPORT_ROOT}/jobs/{job}/delivery/index.json') is None,
                'R344_B01_LOW_SPACE_PARTIAL_INDEX_PUBLISHED')
        require(delivery_index(ui, retained['jobId']) == before_index, 'R344_LOW_SPACE_PRIOR_READY_CHANGED')
        write_json(originals / 'field211-b01-low-space-before.json', {
            'sourceCommit': build['sourceCommit'], 'apkSha256': build['apkSha256'], 'originalJob': retained['jobId'],
            'prePressureKiB': available_before, 'pressureKiB': measured, 'jobId': job,
            'revision': state['revision'], 'attempt': state['attempt'], 'reason': state['lastReason'], 'stage': state['stage'],
        })
    finally:
        ui.adb('shell', 'rm', '-f', '--', scratch)

    restored = available_data_kib(ui)
    require(restored >= 512 * 1024, 'R344_B01_LOW_SPACE_UNRELEASED_FIXTURE')
    saved = ui.save_report(ui.wait_for_report('r344-low-space'), 'r344-low-space')
    require(saved['jobId'] == job and saved['status'] == 'VERIFIED_ANDROID_SAF_ZIP', 'R344_LOW_SPACE_JOB_REPLACED')
    saved.update(provider_readback(ui, saved))
    index = delivery_index(ui, job)
    verify_published_zip(index, saved)
    require(delivery_index(ui, retained['jobId']) == before_index, 'R344_LOW_SPACE_PRIOR_READY_CHANGED')
    raw_file = ui.OUT / saved['file']
    with zipfile.ZipFile(raw_file) as archive:
        require(json.loads(archive.read('source-manifest.json'))['apkSha256'] == build['apkSha256'],
                'R344_LOW_SPACE_WRONG_APK')
    with tempfile.TemporaryDirectory(dir=originals.parent, prefix='verify-preserved-ready-') as work:
        old_file = Path(work) / 'original-ready.zip'
        original_member, = before_index['files']
        require(original_member['path'] == 'delivery/STARCORE_FULL_REPORT.zip', 'R344_LOW_SPACE_SINGLE_ZIP_REQUIRED')
        ui.adb('pull', f"{REPORT_ROOT}/jobs/{retained['jobId']}/delivery/STARCORE_FULL_REPORT.zip", str(old_file))
        require(sha(old_file) == retained['sha256'] and old_file.stat().st_size == retained['bytes'],
                'R344_LOW_SPACE_ORIGINAL_READY_BYTES_CHANGED')
    encrypted = originals / 'field211-b01-low-space.zip.cms'
    subprocess.run(['openssl', 'cms', '-encrypt', '-binary', '-aes-256-gcm', '-outform', 'DER',
                    '-in', str(raw_file), '-out', str(encrypted),
                    str(ROOT / 'tools/r342/report-originals-recipient.crt.txt')], check=True)
    write_json(out, {'buildRun':build['ciRun'], 'sourceCommit':build['sourceCommit'], 'apkSha256':build['apkSha256'],
                    'previousReadySha256':retained['sha256'], 'restoredKiB':restored, 'resumedJobId':job,
                    'saf':saved, 'deliveryIndex':index, 'encryptedSha256':sha(encrypted),
                    'scope':'SIGNED_API34_SYNTHETIC_DISK_PRESSURE'})


def budget_pause(ui, previous):
    def active_check():
        pointer = document(ui, REPORT_ROOT + '/current-job.json')
        if not pointer or pointer.get('jobId') == previous:
            return None
        job = pointer['jobId']
        require(re.fullmatch(r'[a-f0-9]{64}', job) and job == pointer['requestId'], 'R344_CHECK_JOB_IDENTITY')
        folder = f'{REPORT_ROOT}/jobs/{job}'
        state = document(ui, folder + '/job.json')
        progress = document(ui, folder + '/stage-progress.json')
        if (state and progress and state['mode'] == 'FULL_REPORT' and state['stage'] == 'INDEXING'
                and state['snapshotBytes'] > 0 and re.fullmatch(r'[a-f0-9]{64}', state['snapshotSha'])
                and re.fullmatch(r'RSEC-[0-9]{3}', progress.get('activeCheck', ''))):
            return folder, state, progress
        return None

    folder, state, progress = observe(active_check, 'R344_REPORT_NEVER_ENTERED_A_REAL_CHECK', 300)
    pid = ui.adb('shell', 'pidof', PACKAGE + ':diagnostics').strip()
    require(re.fullmatch(r'[1-9][0-9]*', pid), 'R344_DIAGNOSTICS_OWNER_IDENTITY')
    # Watch inside the emulator so that ADB polling cannot skip the short section boundary.
    # Stop this job's already identified diagnostics PID only after the first section is durable.
    watch=(f"i=0; while [ ! -f '{folder}/audit-018-0.json' ]; do "
           f"[ \"$(pidof {PACKAGE}:diagnostics)\" = '{pid}' ] || exit 1; "
           "i=$((i+1)); [ $i -lt 15000 ] || exit 2; sleep 0.01; done; "
           f"kill -STOP {pid}")
    ui.adb('shell',watch,timeout=220)
    try:
        current = document(ui, folder + '/job.json')
        state=current
        progress=document(ui,folder+'/stage-progress.json')
        part=document(ui,folder+'/audit-018-0.json')
        require(progress['activeCheck']=='RSEC-018' and isinstance(part,dict)
                and hashlib.sha256((part['key']+'|'+part['body']).encode()).hexdigest()==part['sha256'],
                'R344_AUDIT_SECTION_PAUSE_MISSED')
        require(current['stage'] == 'INDEXING'
                and document(ui, folder + '/delivery/index.json') is None,
                'R344_CHECK_WORK_ALREADY_LEFT_INDEXING')
        time.sleep(BUDGET_SECONDS + 1)
    finally:
        ui.adb('shell', 'kill', '-CONT', pid)

    def persisted_prefix():
        head = document(ui, folder + '/check-slice.json')
        if not head or head.get('retryId')!='RSEC-018' or not 0 < head['completed'] < 96:
            return None
        generation = head['generation']
        require(re.fullmatch(r'[a-f0-9-]{36}', generation), 'R344_CHECK_SPOOL_IDENTITY')
        rows = ui.adb('shell', 'sha256sum', f'{folder}/check-slice-{generation}.rows', check=False).split()
        if rows and rows[0] == head['rowsSha256']:
            return head
        return None

    prefix = observe(persisted_prefix, 'R344_REPORT_BUDGET_PREFIX_NOT_SEALED', 45)
    require(document(ui, folder + '/delivery/index.json') is None, 'R344_REPORT_PARTIAL_INDEX_PUBLISHED')
    rows_path=f"{folder}/check-slice-{prefix['generation']}.rows"
    rows=[json.loads(line) for line in ui.adb('shell','cat',rows_path).splitlines()]
    stable={r['id']:r for r in rows if r.get('kind')=='check_result'}
    require(stable['RSEC-017']['execution_state']=='EXECUTED' and 'RSEC-018' not in stable and
            len(stable)==prefix['completed'],'R344_UNFINISHED_CHECK_IN_PREFIX')
    ui.adb('shell','am','force-stop',PACKAGE)
    require(not ui.adb('shell','pidof',PACKAGE+':diagnostics',check=False).strip(),'R344_DIAGNOSTICS_STILL_RUNNING')
    return {'prefix017':stable['RSEC-017'],'auditSection0Sha256':part['sha256'],'stoppedPid':pid,'jobId':state['jobId'], 'requestId':state['requestId'], 'beforeAttempt':state['attempt'],
            'beforeRevision':state['revision'], 'snapshotSha256':state['snapshotSha'],
            'snapshotBytes':state['snapshotBytes'], 'activeCheckAtStop':progress['activeCheck'],
            'budgetSeconds':BUDGET_SECONDS, 'durableCheckPrefix':prefix}


def run(args):
    import report_ui_driver as ui

    serial = disposable_storage(ui)
    build = read(args.build_receipt)
    require(build['gradleRelease'] == 'PASS' and build['apkSha256'] == sha(args.apk)
            and build['sourceCommit'] == os.environ['SOURCE'], 'R344_BUDGET_APK_CONTEXT')
    signer = Path(os.environ['ANDROID_HOME']) / 'build-tools/36.0.0/apksigner'
    proof = subprocess.check_output([str(signer),'verify','--print-certs',str(args.apk)],text=True)
    require(f'certificate SHA-256 digest: {ORIGINAL_CERTIFICATE}' in proof, 'R344_BUDGET_APK_SIGNER')
    args.output.mkdir(exist_ok=False)
    before = installed(serial, args.output / 'installed.txt')
    require(before['apkSha256'] == build['apkSha256'], 'R344_BUDGET_INSTALLED_BYTES')
    pointer = document(ui, REPORT_ROOT + '/current-job.json')
    ui.commit = build['sourceCommit']
    ui.out = {'reportReadbacks': [], 'activeProfile': 'COMPACT_DIAGNOSTIC'}
    ui.report_entry()
    interrupted = budget_pause(ui,pointer['jobId'] if pointer else None)
    write_json(args.output/'budget-before.json',interrupted)
    # The Activity still polls this request. The diagnostics owner schedules its
    # own resume after sealing the check prefix, so no second request is issued.
    ui.report_entry('取回上次报告或继续生成')
    ready = ui.wait_for_report('r344-budget-resumed')
    saved = ui.save_report(ready,'r344-budget-resumed')
    folder = REPORT_ROOT+'/jobs/'+interrupted['jobId']
    final = document(ui, folder+'/job.json')
    require(final['stage'] == 'READY_TO_SHARE' and final['attempt'] > interrupted['beforeAttempt']
            and final['requestId'] == interrupted['requestId'] and saved['status'] == 'VERIFIED_ANDROID_SAF_ZIP'
            and saved['jobId'] == interrupted['jobId'] and saved['snapshotSha256'] == interrupted['snapshotSha256']
            and final['snapshotSha'] == interrupted['snapshotSha256']
            and final['snapshotBytes'] == interrupted['snapshotBytes'], 'R344_BUDGET_SAME_SNAPSHOT_AND_JOB')
    archive = ui.OUT/saved['file']
    with zipfile.ZipFile(archive) as zipped:
        original = zipped.read('ARCHIVE_MANIFEST.jsonl')
        require(zipped.testzip() is None, 'R344_BUDGET_ZIP_CRC')
        require(json.loads(zipped.read('source-manifest.json'))['apkSha256'] == build['apkSha256'],
                'R344_BUDGET_ZIP_APK_BINDING')
        from b01_report_cases import unique_object, verify_check_rows
        parsed=json.loads(zipped.read('R31_SEMANTIC_RECEIPT.json'),object_pairs_hook=unique_object)
        verify_check_rows(parsed['checks'],parsed['checkAssessmentR342'])
        catalog={}
        for name in sorted(zipped.namelist()):
            if not re.fullmatch(r'catalog-[0-9]{4,}\.jsonl',name):
                continue
            for raw in zipped.open(name):
                row=json.loads(raw,object_pairs_hook=unique_object)
                if row.get('kind')=='check_result':
                    require(row['id'] not in catalog,'R344_RESUMED_DUPLICATE_CHECK')
                    catalog[row['id']]=(row,hashlib.sha256(raw).hexdigest())
        require(set(catalog)==set(parsed['checks']) and catalog['RSEC-017'][0]==interrupted['prefix017']
                and list(catalog).index('RSEC-019')==list(catalog).index('RSEC-018')+1
                and catalog['RSEC-018'][0]['execution_state']=='EXECUTED','R344_AUDIT_RESUME_CATALOG')
        transitions=[
            {'event':'PREFIX','check':'RSEC-017','rowSha256':catalog['RSEC-017'][1]},
            {'event':'PAUSE','check':'RSEC-018','section0Sha256':interrupted['auditSection0Sha256'],
             'rowsSha256':interrupted['durableCheckPrefix']['rowsSha256']},
            {'event':'PROCESS_RESTART','stoppedPid':interrupted['stoppedPid'],
             'attemptBefore':interrupted['beforeAttempt'],'attemptAfter':final['attempt']},
            {'event':'RESUMED','check':'RSEC-018','rowSha256':catalog['RSEC-018'][1]},
            {'event':'CONTINUED','check':'RSEC-019','rowSha256':catalog['RSEC-019'][1]}]
        with (args.output/'check-resume-transitions.jsonl').open('x') as out:
            for row in transitions:
                out.write(json.dumps(dict(row,jobId=final['jobId'],snapshot=final['snapshotSha'],
                        apkSha256=build['apkSha256'],sourceCommit=build['sourceCommit'],run=build['ciRun']))+'\n')
    saved.update(provider_readback(ui, saved))
    index = document(ui, folder+'/delivery/index.json')
    require(index['jobId'] == saved['jobId'] and index['manifestSha256'] == hashlib.sha256(original).hexdigest()
            and index['evidenceComplete'], 'R344_BUDGET_ZIP_INDEX')
    verify_published_zip(index, saved)
    encrypted = args.output/'signed-report-resumed.zip.cms'
    subprocess.run(['openssl','cms','-encrypt','-binary','-aes-256-gcm','-outform','DER',
                    '-in',str(archive),'-out',str(encrypted),
                    str(ROOT/'tools/r342/report-originals-recipient.crt.txt')],check=True)
    write_json(args.output/'budget-readback.json',{
        'sourceCommit':build['sourceCommit'], 'run':build['ciRun'], 'status':'PASS',
        'scope':'SIGNED_API34_BUDGET_INTERRUPTION_SAME_REPORT_AND_SAF', 'apkSha256':build['apkSha256'],
        'before':interrupted, 'afterAttempt':final['attempt'], 'afterRevision':final['revision'],
        'saf':saved, 'deliveryIndex':index, 'encryptedOriginalSha256':sha(encrypted),
    })


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--build-receipt', type=Path, required=True)
    parser.add_argument('--apk', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    run(parser.parse_args())
