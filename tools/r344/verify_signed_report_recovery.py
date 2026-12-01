#!/usr/bin/env python3
"""Check an existing, exactly identified signed APK in a fresh offline emulator."""
import argparse
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools/r342'))
from ci_candidate_tests import PACKAGE, adb, installed, read, require, sha, signed_report_campaign, write_json
from report_interactions import verified_ready_cleanup
from run_report_check_budget_probe import ORIGINAL_CERTIFICATE, run as verify_budget, verify_low_disk_resume


def main(args):
    import report_ui_driver as ui

    receipt = read(args.build_receipt)
    require(receipt['sourceCommit'] == os.environ['SOURCE'] and str(receipt['ciRun']) == os.environ['BUILD_RUN']
            and receipt['gradleRelease'] == 'PASS' and receipt['apkSha256'] == sha(args.apk),
            'R344_SAME_APK_ORIGINAL_BUILD')
    build_tools = Path(os.environ['ANDROID_HOME']) / 'build-tools/36.0.0'
    signer = subprocess.check_output([str(build_tools / 'apksigner'), 'verify', '--verbose', '--print-certs',
                                      str(args.apk)], text=True)
    require(f'certificate SHA-256 digest: {ORIGINAL_CERTIFICATE}' in signer, 'R344_SAME_APK_ORIGINAL_SIGNER')
    apk_package = subprocess.check_output([str(build_tools / 'aapt'), 'dump', 'badging', str(args.apk)], text=True)
    require(f"package: name='{PACKAGE}' versionCode='{os.environ['VERSION_CODE']}'" in apk_package,
            'R344_SAME_APK_ORIGINAL_PACKAGE_VERSION')
    args.output.mkdir(exist_ok=False)
    (args.output / 'signer.txt').write_text(signer)
    (args.output / 'badging.txt').write_text(apk_package)
    serial = ui.DEVICE
    campaign = signed_report_campaign(serial, args.output, receipt['apkSha256'])
    require('Success' in adb(serial, 'install', args.apk), 'R344_SAME_APK_INSTALL')
    identity = installed(serial, args.output / 'installed.txt')
    require(identity['apkSha256'] == receipt['apkSha256'] and identity['versionCode'] == int(os.environ['VERSION_CODE']),
            'R344_SAME_APK_INSTALLED_IDENTITY')
    adb(serial, 'shell', 'pm', 'grant', PACKAGE, 'android.permission.POST_NOTIFICATIONS')
    write_json(args.output / 'same-apk.json', {'originalRun':receipt['ciRun'], 'sourceCommit':receipt['sourceCommit'],
               'installed':identity, 'scenario':args.scenario, 'signer':ORIGINAL_CERTIFICATE})
    if args.scenario == 'budget':
        args.output /= 'budget'
        verify_budget(args)
    elif args.scenario == 'interrupted-zip':
        sys.path.insert(0, str(ROOT / 'tools/r343'))
        from run_report_resume_probe import run as verify_interruption
        verify_interruption(args.output, receipt, during_zip=True)
    else:
        campaign('prior-ready', 'COMPACT_DIAGNOSTIC', receipt['sourceCommit'])
        prior = read(args.output / 'signed-report-readbacks.json')['reports'][0]
        cleanup = verified_ready_cleanup(ui, prior['jobId'])
        write_json(args.output / 'field211-b01-prior-ready-cleanup.json', cleanup)
        adb(serial, 'shell', 'am', 'force-stop', PACKAGE)
        verify_low_disk_resume(ui, receipt, prior, args.output)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--apk', type=Path, required=True)
    parser.add_argument('--build-receipt', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--scenario', choices=('budget', 'interrupted-zip', 'low-space'), required=True)
    main(parser.parse_args())
