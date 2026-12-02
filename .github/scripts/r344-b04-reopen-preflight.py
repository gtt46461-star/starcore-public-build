"""Verify a downloaded B04 preflight without staging public release assets."""
import hashlib
import inspect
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
conclusion = os.environ["R344_PREFLIGHT_CONCLUSION"]
sys.path[:0] = [str(repo / "tools" / name) for name in ("r344", "r33", "r342")]
from b04_realtime_cases import verify_native_cases
from b01_report_cases import verify_native_log
from b03_scheduler_cases import case_readback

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

def original_steps(raw):
    frames = re.findall(r"at com\.ethk3\.novaonepro\.([A-Za-z0-9_.$]+)\(([A-Za-z0-9_]+\.java:[0-9]+)\)", raw)
    return list(dict.fromkeys(frames))[:12]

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
assert receipt["testApkSha256"] == sha(test_apk)
assert receipt["scope"] == "SIGNED_ENGINEERING_DIAGNOSTIC"
version = read(repo / "release/release_manifest.json")["versionCode"]
assert version == build["fieldRepair211"]["versionCode"] == int(receipt["installed"]["versionCode"])
body = subprocess.check_output([sdk / "apksigner", "verify", "--verbose", "--print-certs", apk], text=True)
assert re.findall(r"(?m)^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]{64})$", body) == [EXPECTED_SIGNER]
badging = subprocess.check_output([sdk / "aapt", "dump", "badging", apk], text=True)
assert "name='com.starcore.research.r13' versionCode='" + str(version) + "'" in badging
lookup = lambda name: selected(native, name).read_bytes()
native_receipt = read(native_file)
cases = native_receipt["cases"]
assert sorted(native_receipt["failures"]) == receipt["failureCases"]
if conclusion == "failure":
    from b04_realtime_cases import NATIVE, read_native
    expected = {"sourceCommit": source, "sourceTree": tree, "apkSha256": actual, "run": run, "batch": "B04"}
    assert all(native_receipt[k] == v for k, v in expected.items())
    assert receipt["failureCases"] or receipt.get("processFaultsError") or receipt.get("serviceRecoveryError")
    assert set(cases) | set(native_receipt["failures"]) == set(NATIVE)
    for name, row in cases.items():
        original = selected(native, "b04-native-" + name + ".log")
        assert row["exitCode"] == 0 and row["sha256"] == sha(original)
        assert "com.ethk3.novaonepro." + NATIVE[name] in row["argv"]
        assert all(row[k] == v for k, v in read_native(original.read_bytes(), name, expected,
                                                        verify_native_log, case_readback).items())
    failures = {}
    for name, row in native_receipt["failures"].items():
        originals = list(native.rglob("b04-native-" + name + ".log"))
        assert len(originals) <= 1
        original = originals[0] if originals else None
        raw = original.read_text(encoding="utf-8", errors="replace") if original else ""
        assertions = re.findall(r"(?:expected (?:COMPLETED|RETRY_WAIT\|5\|8), got )([A-Z0-9_|]*)", raw)
        sqlite_failure = re.search(r"(?i)(no such table|no such column|ambiguous column name): ([a-z0-9_]+)", raw)
        background = re.findall(r"(?m)^INSTRUMENTATION_STATUS: r344BackgroundStages=(\{[^\n]*\})$", raw)
        if background:
            observation = json.loads(background[-1])
            assert type(observation["activityStopped"]) is bool
            for key in ("serviceState", "drawRows", "frozenRows", "taskState"):
                assert re.fullmatch(r"[A-Z0-9_]*", observation[key])
        else:
            observation = None
        failures[name] = {"originalSha256": sha(original) if original else None,
                          "timeoutSeconds": row.get("timeoutSeconds"), "appStack": original_steps(raw),
                          "actualAssertions": sorted(set(assertions)),
                          "sqliteSchemaError": list(sqlite_failure.groups()) if sqlite_failure else None,
                          "backgroundObservation": observation,
                          "androidFailureTypes": sorted(set(re.findall(r"(?:java|android)\.[a-z.]+\.([A-Z][A-Za-z]+(?:Exception|Error))", raw))),
                          "nativeReason": re.findall(r"(?:B04|CI|NATIVE|ANDROID|FIELD173)_[A-Z0-9_-]+", row.get("error", ""))}
    fault_logs = {}
    for original in sorted(native.rglob("b04-fault-*.log")):
        raw = original.read_text(encoding="utf-8", errors="replace")
        fault_logs[original.name] = {"originalSha256": sha(original), "junitSuccess": "OK (1 test)" in raw,
                                    "killPoint": "ACTUAL_OWNER_BEFORE_COMMIT|pid=" in raw,
                                    "passMarker": "SYNTHETIC_NOT_NATURAL_OR_PHYSICAL|PASS" in raw,
                                    "drawConflictTypedMarker": "R30_FAULT_RECOVERY|draw_conflict|BLOCKED_AWAITING_VERIFIED_CANONICAL" in raw,
                                    "appStack": original_steps(raw)}
    service_logs = {}
    for original in sorted(native.rglob("b04-service-recovery-*.log")):
        raw = original.read_text(encoding="utf-8", errors="replace")
        service_logs[original.name] = {"originalSha256": sha(original), "junitSuccess": "OK (1 test)" in raw,
                                       "warmSignal": "WARM_COMMITTED_BEFORE_SIGKILL" in raw,
                                       "coldReadback": "COLD_OWNER_COMMITTED_ORIGINAL" in raw,
                                       "appStack": original_steps(raw)}
    provider = list(native.rglob("b04-continuity-provider.json"))
    assert len(provider) <= 1
    provider_result = read(provider[0]) if provider else None
    if provider_result is not None:
        assert set(provider_result) == {"configured", "connects", "tlsRequests", "tlsErrors", "responseIssues"}
        assert type(provider_result["configured"]) is bool
        assert all(type(provider_result[k]) is int and provider_result[k]>=0 for k in ("connects", "tlsRequests", "tlsErrors"))
        assert all(re.fullmatch(r"[0-9]{12}", k) and type(v) is int and v>0 for k,v in provider_result["responseIssues"].items())
    print("R344_B04_PREFLIGHT_FAILURE_REOPENED=" + json.dumps({
        "originalRun": int(run), "sourceCommit": source, "apkSha256": actual, "apkBytes": apk.stat().st_size,
        "versionCode": version, "signerSha256": EXPECTED_SIGNER, "nativeIndexSha256": sha(native_file),
        "completed": sorted(cases), "failures": failures, "processFaultsError": receipt.get("processFaultsError"),
        "processFaultLogs": fault_logs,
        "serviceRecoveryError": receipt.get("serviceRecoveryError"), "serviceRecoveryLogs": service_logs,
        "controlledProvider": provider_result,
        "scope": "FAILED_SIGNED_ENGINEERING_PREFLIGHT"}, sort_keys=True, separators=(",", ":")))
    sys.exit(0)
assert conclusion == "success" and not receipt["failureCases"]
parameters = tuple(inspect.signature(verify_native_cases).parameters)
if parameters == ("current", "get_bytes", "apk", "run"):
    verify_native_cases(build, lookup, actual, run)
else:
    assert parameters == ("current", "get_bytes", "apk", "run", "verify_native_log", "case_readback")
    verify_native_cases(build, lookup, actual, run, verify_native_log, case_readback)
process_cases = {}
service_recovery = None
writer_distribution = None
if "processFaultsError" in receipt:
    from b04_realtime_cases import verify_original_process_faults
    assert receipt["processFaultsError"] is None
    verify_original_process_faults(build, lookup, actual, run, verify_native_log)
    process_cases = {name: {tag: row["sha256"] for tag, row in case["files"].items()}
                     for name, case in json.loads(lookup("b04-process-faults.json"))["cases"].items()}
if "serviceRecoveryError" in receipt:
    from b04_realtime_cases import verify_service_recovery, writer_window_distribution
    assert receipt["serviceRecoveryError"] is None
    service_recovery = verify_service_recovery(build, lookup, actual, run, verify_native_log)
    writer_distribution = writer_window_distribution(cases["writer-window"]["readback"])
result = {"originalRun": int(run), "independentReadbackRun": int(os.environ["GITHUB_RUN_ID"]),
          "batch": "B04", "sourceCommit": source, "sourceTree": tree, "apkSha256": actual,
          "versionCode": version, "apkBytes": apk.stat().st_size, "signerSha256": EXPECTED_SIGNER,
          "instrumentationApkSha256": sha(test_apk), "nativeIndexSha256": sha(native_file),
          "cases": {name: {"originalSha256": row["sha256"], "exitCode": row["exitCode"]}
                    for name, row in cases.items()},
          "processCases": process_cases, "serviceRecovery": service_recovery,
          "writerDistribution": writer_distribution,
          "scope": "SIGNED_ENGINEERING_PREFLIGHT_ONLY"}
print("R344_B04_PREFLIGHT_REOPENED=" + json.dumps(result, sort_keys=True, separators=(",", ":")))
