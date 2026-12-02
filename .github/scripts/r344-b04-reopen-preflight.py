"""Verify a downloaded B04 preflight without staging public release assets."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys

repo = Path("app-source")
sdk = Path(os.environ["ANDROID_HOME"]) / "build-tools/36.0.0"
native, signed, instrumentation = (Path(p) for p in ("native", "signed", "instrumentation"))
source, run = (os.environ[k] for k in ("R344_PREFLIGHT_SOURCE", "R344_PREFLIGHT_RUN"))
sys.path[:0] = [str(repo / "tools" / name) for name in ("r344", "r33", "r342")]
from b04_realtime_cases import verify_native_cases
from b01_report_cases import verify_native_log

EXPECTED_SIGNER = "d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7"

def selected(root, pattern):
    file, = root.rglob(pattern)
    assert file.is_file()
    return file

def sha(file):
    with file.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()

def read(file):
    return json.loads(file.read_bytes())

assert subprocess.check_output(["git", "-C", str(repo), "rev-parse", "HEAD"], text=True).strip() == source
tree = subprocess.check_output(["git", "-C", str(repo), "rev-parse", "HEAD^{tree}"], text=True).strip()
apk = selected(signed, "*.apk")
test_apk = selected(instrumentation, "*.apk")
build = read(selected(signed, "CI_BUILD_RECEIPT.json"))
receipt = read(selected(native, "b04-preflight.json"))
native_file = selected(native, "b04-native.json")
actual = sha(apk)
assert build["sourceCommit"] == source and build["sourceTree"] == tree and str(build["ciRun"]) == run
assert actual == build["apkSha256"] == receipt["apkSha256"] == receipt["installed"]["apkSha256"]
assert receipt["sourceCommit"] == source and str(receipt["run"]) == run
assert receipt["testApkSha256"] == sha(test_apk) and receipt["failureCases"] == []
assert receipt["scope"] == "SIGNED_ENGINEERING_DIAGNOSTIC"
version = read(repo / "release/release_manifest.json")["versionCode"]
assert version == build["fieldRepair211"]["versionCode"] == int(receipt["installed"]["versionCode"])
body = subprocess.check_output([sdk / "apksigner", "verify", "--verbose", "--print-certs", apk], text=True)
assert re.findall(r"(?m)^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]{64})$", body) == [EXPECTED_SIGNER]
badging = subprocess.check_output([sdk / "aapt", "dump", "badging", apk], text=True)
assert "name='com.starcore.research.r13' versionCode='" + str(version) + "'" in badging
lookup = lambda name: selected(native, name).read_bytes()
verify_native_cases(build, lookup, actual, run)
cases = read(native_file)["cases"]
result = {"originalRun": int(run), "independentReadbackRun": int(os.environ["GITHUB_RUN_ID"]),
          "batch": "B04", "sourceCommit": source, "sourceTree": tree, "apkSha256": actual,
          "versionCode": version, "apkBytes": apk.stat().st_size, "signerSha256": EXPECTED_SIGNER,
          "instrumentationApkSha256": sha(test_apk), "nativeIndexSha256": sha(native_file),
          "cases": {name: {"originalSha256": row["sha256"], "exitCode": row["exitCode"]}
                    for name, row in cases.items()},
          "scope": "SIGNED_ENGINEERING_PREFLIGHT_ONLY"}
print("R344_B04_PREFLIGHT_REOPENED=" + json.dumps(result, sort_keys=True, separators=(",", ":")))
