"""Run the inherited report recovery and startup assertions against the Rev4 B11 owner."""

from hashlib import file_digest
import importlib.util
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys


def digest(path):
    with path.open('rb') as stream:
        return file_digest(stream, 'sha256').hexdigest()


def read(path):
    return json.loads(path.read_bytes())


def current_identity(root, build):
    sys.path[:0] = [str(root/'tools/r33'), str(root/'tools/r344')]
    import build_identity

    field = build_identity.bound(root, build=build)
    if (field['repairBatch'], field['transportStage'], field['sourceCommit']) != (
        'B11', os.environ['STAGE'], os.environ['SOURCE']
    ) or str(build['ciRun']) != os.environ['GITHUB_RUN_ID'] or os.environ['STAGE'] != 'B12':
        raise ValueError('B11_INHERITED_REGRESSION_BUILD_IDENTITY')
    if not (build['gradleRelease'] == 'PASS' and build['sourceClean'] and build['sourceUnchangedDuringBuild']):
        raise ValueError('B11_INHERITED_REGRESSION_BUILD_FAILED')
    return field


def report_resume(workspace, temporary, engineering, apk, build, build_path):
    originals = temporary/'engineering-report-resume'
    command = [sys.executable, '-B', str(workspace/'dispatch/.github/scripts/report-resume-diagnostic.py')]
    subprocess.run(command, cwd=workspace, check=True, timeout=1200, env=dict(
        os.environ, APK=str(apk), ORIGINAL_BUILD=str(build_path), REPORT_RESUME_OUTPUT=str(originals)))
    names = ('report-resume-installed.txt', 'signed-report-resume-before.json',
             'signed-report-resume-readback.json', 'signed-report-resume-raw.zip.cms',
             'runner.log', 'stage-trace.jsonl', 'final-observed.json', 'report-logcat.log',
             'original-build-receipt.json')
    if {path.name for path in originals.iterdir()} != set(names):
        raise ValueError('B11_INHERITED_REPORT_ORIGINAL_SET')
    readback = read(originals/'signed-report-resume-readback.json')
    before = read(originals/'signed-report-resume-before.json')
    after = readback['reopened']
    if (readback['status'], readback['sourceCommit'], readback['apkSha256'], str(readback['run'])) != (
        'PASS', build['sourceCommit'], build['apkSha256'], str(build['ciRun'])
    ) or readback['before'] != before or any(before[key] != after[key] for key in (
        'jobId', 'snapshotSha256', 'snapshotBytes'
    )) or not (readback['attemptAfter'] > before['attemptAtStop'] and after['rawEvidenceIncluded'] is True
               and after['snapshotQuickCheck'] == 'ok'):
        raise ValueError('B11_INHERITED_REPORT_RESUME_READBACK')
    if (readback['encryptedOriginal'] != 'signed-report-resume-raw.zip.cms'
            or readback['encryptedSha256'] != digest(originals/readback['encryptedOriginal'])
            or (originals/'original-build-receipt.json').read_bytes() != build_path.read_bytes()):
        raise ValueError('B11_INHERITED_REPORT_RESUME_BYTES')
    hashes = {}
    for name in names:
        archive_name = 'b11-early-' + name
        path = engineering/archive_name
        with (originals/name).open('rb') as source, path.open('xb') as target:
            shutil.copyfileobj(source, target)
        hashes[archive_name] = digest(path)
    return dict(originals=hashes, command=command, exitCode=0)


def startup_first(workspace, engineering, apk, field, build):
    inherited = workspace/'dispatch/.github/scripts/r343-integration-probes.py'
    spec = importlib.util.spec_from_file_location('inherited_startup', inherited)
    probes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(probes)
    serial = subprocess.check_output(['adb', 'get-serialno'], text=True, timeout=20).strip()
    probes.CONTRACT.require(re.fullmatch(r'emulator-[0-9]+', serial), 'B11_DISPOSABLE_ANDROID_REQUIRED')
    probes.native.ensure_candidate_installed(serial, apk, build['apkSha256'])
    before = set(engineering.iterdir())
    indexed = [(index, probe) for index, probe in enumerate(probes.PROBES, 1)
               if probe[2] in probes.BOOTSTRAP_REGRESSIONS]
    indexed.sort(key=lambda pair: pair[1][2] != 'activeRuntimeOwnsModernContinuityAndCommitsItsLane')
    scope = dict(field, batch=field['repairBatch'])
    rows = [probes.run_probe(engineering, serial, apk, scope, str(build['ciRun']), index, probe)
            for index, probe in indexed]
    installed = probes.native.installed_apk_sha(serial)
    hashes = {path.name: digest(path) for path in sorted(set(engineering.iterdir()) - before)}
    return dict(cases=rows, installedApkSha256=installed, originals=hashes)


def main():
    mode, = sys.argv[1:]
    workspace = Path(os.environ['GITHUB_WORKSPACE']).resolve()
    temporary = Path(os.environ['RUNNER_TEMP']).resolve()
    engineering = temporary/'engineering'
    build_path = temporary/'build/CI_BUILD_RECEIPT.json'
    build = read(build_path)
    root = workspace/'app-source'
    field = current_identity(root, build)
    apk, = sorted((root/'app/build/outputs/apk/release').glob('*.apk'))
    if digest(apk) != build['apkSha256']:
        raise ValueError('B11_INHERITED_REGRESSION_APK_CHANGED')
    if mode == 'report-resume':
        result = report_resume(workspace, temporary, engineering, apk, build, build_path)
    elif mode == 'startup-first':
        result = startup_first(workspace, engineering, apk, field, build)
    else:
        raise ValueError('Unknown B11 inherited device check')
    receipt = dict(field=field, apkSha256=build['apkSha256'], run=str(build['ciRun']), **result)
    with (engineering/f'b11-{mode}.json').open('x') as output:
        json.dump(receipt, output, ensure_ascii=False, sort_keys=True, indent=2)
    if mode == 'startup-first' and (result['installedApkSha256'] != build['apkSha256'] or
                                  len(result['cases']) != 3 or any(row['status'] != 'PASS' for row in result['cases'])):
        raise ValueError('B11_INHERITED_STARTUP_REGRESSIONS_FAILED')


if __name__ == '__main__':
    main()
