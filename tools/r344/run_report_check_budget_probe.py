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
import time
import zipfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools/r342'))
from ci_candidate_tests import PACKAGE, adb, installed, read, require, sha, write_json
from report_interactions import provider_readback, verify_published_zip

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
    ui.adb('shell', 'kill', '-STOP', pid)
    try:
        current = document(ui, folder + '/job.json')
        require(current['revision'] == state['revision'] and current['stage'] == 'INDEXING'
                and document(ui, folder + '/delivery/index.json') is None,
                'R344_CHECK_WORK_ALREADY_LEFT_INDEXING')
        time.sleep(BUDGET_SECONDS + 1)
    finally:
        ui.adb('shell', 'kill', '-CONT', pid)

    def persisted_prefix():
        head = document(ui, folder + '/check-slice.json')
        if not head or not 0 < head['completed'] < 96:
            return None
        generation = head['generation']
        require(re.fullmatch(r'[a-f0-9-]{36}', generation), 'R344_CHECK_SPOOL_IDENTITY')
        rows = ui.adb('shell', 'sha256sum', f'{folder}/check-slice-{generation}.rows', check=False).split()
        if rows and rows[0] == head['rowsSha256']:
            return head
        return None

    prefix = observe(persisted_prefix, 'R344_REPORT_BUDGET_PREFIX_NOT_SEALED', 45)
    require(document(ui, folder + '/delivery/index.json') is None, 'R344_REPORT_PARTIAL_INDEX_PUBLISHED')
    return {'jobId':state['jobId'], 'requestId':state['requestId'], 'beforeAttempt':state['attempt'],
            'beforeRevision':state['revision'], 'snapshotSha256':state['snapshotSha'],
            'snapshotBytes':state['snapshotBytes'], 'activeCheckAtStop':progress['activeCheck'],
            'budgetSeconds':BUDGET_SECONDS, 'durableCheckPrefix':prefix}


def run(args):
    import report_ui_driver as ui

    serial = ui.DEVICE
    require(re.fullmatch(r'emulator-[0-9]+', serial) and adb(serial,'shell','getprop','ro.kernel.qemu') == '1'
            and adb(serial,'shell','getprop','ro.build.version.sdk') == '34', 'R344_DISPOSABLE_API34_REQUIRED')
    require(adb(serial,'shell','settings','get','global','airplane_mode_on') == '1'
            and not adb(serial,'shell','ip','route','show'), 'R344_REPORT_PROBE_REQUIRES_OFFLINE_FIXTURE')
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
