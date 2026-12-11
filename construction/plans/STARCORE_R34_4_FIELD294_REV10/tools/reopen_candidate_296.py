#!/usr/bin/env python3
"""Verify the three original 296 GitHub Actions archives. Requires only Python 3."""
import argparse
import hashlib
import json
from contextlib import ExitStack
from pathlib import Path
from zipfile import ZipFile

BASE = "3d1743718be7905fd700856f6a336e26afe9f7c9"
APK = "STARCORE-577311296-3d1743718be7-release.apk"
APK_SHA = "e2afdd0be34339754710773533933dc08bde7db537c012748b45ab7e5e138a47"
CERT = "d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7"
ARCHIVES = (
    (15974799928, 17786105, "1ae6d757e00630ee747ff00576a7294506f4cdd1c8c879b0a12c5bd3a2e85bae"),
    (15974544759, 3651092, "cc8663ff160e8ec8cf76a8a846d775f1f6e4d0241d309151c6cd5790e04a64ad"),
    (15976077851, 54442, "64ed72f3ac030452020135269a9989df08f405ddb8fda4cfa777088c0002f5d6"),
)
CASE = "normalServiceFreezesAndSettlesWhileActivityIsStopped"


def need(test, context):
    if not test:
        raise ValueError("Mismatch: " + context)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def check(paths):
    with ExitStack() as stack:
        archives = []
        for path, (ident, size, digest) in zip(paths, ARCHIVES):
            need(path.stat().st_size == size and sha(path.read_bytes()) == digest, str(ident))
            z = stack.enter_context(ZipFile(path))
            need(len(z.namelist()) == len(set(z.namelist())) and z.testzip() is None, str(ident) + " CRC")
            archives.append(z)
        signed, device, cross = archives
        need(signed.namelist() == [APK] and sha(signed.read(APK)) == APK_SHA, "signed APK")
        build = json.loads(device.read("CI_BUILD_RECEIPT.json"))
        need((build["sourceCommit"], str(build["ciRun"]), build["apkSha256"], build["exitCode"])
             == (BASE, "47619764818", APK_SHA, 0), "build receipt")
        signer = json.loads(device.read("signing-public.json"))
        need(signer["certificateSha256"] == CERT
             and ("Signer #1 certificate SHA-256 digest: " + CERT) in device.read("apksigner.txt").decode()
             and "versionCode='577311296'" in device.read("badging.txt").decode(), "original signing record")
        export = json.loads(device.read("export.json"))
        need((export["status"], export["scope"], export["checks"], export["incompleteChecks"], export["members"],
              export["bytes"], export["databaseBytes"], export["sha256"]) ==
             ("VERIFIED_ANDROID_SAF_ZIP", "ARCHIVED_LAYOUT_SYNTHETIC_FREE_PAGES", 96, [], 43, 3627564,
              6241619968, "b358ef0b797a3f4cbdfa7562bb811a9b44814ec45c1968a5884fefa02ca0d30f"),
             "system save receipt")
        need("field-report.cms" in device.namelist(), "sealed report-preservation artifact")
        log = device.read(CASE + ".log").decode()
        stages = [json.loads(line.split("r344BackgroundStages=", 1)[1]) for line in log.splitlines()
                  if "r344BackgroundStages=" in line]
        need(len(stages) == 1, "background stage identity")
        s = stages[0]
        need((s["activityStopped"], s["serviceState"], s["drawRows"], s["frozenRows"], s["taskState"])
             == (True, "RUNNING", "1", "0", "NO_PREDRAW_CANONICAL_TERMINAL"), "background result")
        need("expected COMPLETED, got NO_PREDRAW_CANONICAL_TERMINAL" in log
             and "Tests run: 1,  Failures: 1" in log, "instrumentation assertion")
        continuity = json.loads(device.read("continuity.json"))
        need(continuity["tlsRequests"] == 116 and continuity["tlsErrors"] == 0, "controlled transport")
        cases = json.loads(cross.read("cross-batch.json"))
        need(cases["apkSha256"] == APK_SHA and len(cases["cases"]) == 23, "cross-batch APK and count")
        logs = {sha(cross.read(n)): cross.read(n) for n in cross.namelist() if n.endswith(".log")}
        seen = set()
        for case in cases["cases"]:
            digest = case["logSha256"]
            need(case["accepted"] is True and digest in logs and digest not in seen
                 and b"OK (1 test)" in logs[digest] and CASE not in case["method"],
                 "cross-batch " + case["method"])
            seen.add(digest)
        return {"source": BASE, "archiveCrcAndSha256Verified": 3, "apkSha256": APK_SHA,
                "apkBytes": signed.getinfo(APK).file_size, "verifiedBuildCertificateReceipt": CERT,
                "retainedMainFailure": CASE, "expectedTask": "COMPLETED", "actualTask": s["taskState"],
                "drawRows": int(s["drawRows"]), "frozenRows": int(s["frozenRows"]),
                "tlsRequests": continuity["tlsRequests"], "tlsErrors": continuity["tlsErrors"],
                "exportReceiptState": export["status"], "exportReceiptChecks": export["checks"],
                "exportReceiptIncomplete": export["incompleteChecks"], "sourceDbScope": export["scope"],
                "crossBatchVerifiedDistinctLogs": len(seen), "publicReleaseFromMainRun": False,
                "sourceOfReleaseState": "workflow run 47619764818 publish job skipped (see CANDIDATE_296.md)"}


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    for name in ("signed", "device_evidence", "regression"):
        p.add_argument(name, type=Path)
    a = p.parse_args()
    print(json.dumps(check([a.signed, a.device_evidence, a.regression]), indent=2))
