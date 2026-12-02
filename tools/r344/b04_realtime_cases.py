"""Execute signed B04 Android cases and independently reopen their raw instrumentation evidence."""
import base64
import hashlib
import json
import re
import subprocess
import uuid

from b03_scheduler_cases import case_readback, disposable

NATIVE = {
    "process-window": "R344B04RealtimeNativeTest#reopensScopedFailureOriginalAndKeepsOtherProcessHistorical",
    "fetch-writer": "R344B04RealtimeNativeTest#fetchWriterReopensOriginalBodyAndRejectsReplacement",
    "current": "R344B04RealtimeNativeTest#currentPreservesOriginalAndSettlesOnce",
    "backlog": "R344B04RealtimeNativeTest#backlogPreservesOriginalAndSettlesOnce",
    "ready": "R344B04RealtimeNativeTest#readyPreservesOriginalAndSettlesOnce",
    "rolling": "strategyv2.R344LiveCacheInstrumentedTest#sourceRevisionAndPITIdentityControlRollingLiveReuse",
}


def digest(raw):
    return hashlib.sha256(raw).hexdigest()


def require(condition, message):
    if not condition:
        raise ValueError("B04_" + message)


def read_native(raw, case, identity):
    from b01_report_cases import verify_native_log
    verify_native_log(raw)
    observed = case_readback(raw, case, identity)
    scope = observed["dataScope"]
    result = observed["readback"]
    if case == "process-window":
        require(scope["role"] == "ENGINEERING_PROCESS_OBSERVATION" and scope["databaseIdentity"] is None
                and scope["target"] is None and scope["notApplicableReason"]
                and result["matchingAppEvents"] == 1 and result["foreignScopeEntries"] == 1
                and type(result["pssKiB"]) is int and result["pssKiB"] > 0
                and all(re.fullmatch("[0-9a-f]{64}", result[key]) for key in ("indexSha256", "observationSha256")),
                "SCOPED_PROCESS_INDEX")
        return {"scope": scope, "readback": result}
    require(scope["role"] == "ENGINEERING_SYNTHETIC" and scope["target"] and
            type(scope["cutoff"]) is int and scope["cutoff"] > 0 and scope["databaseIdentity"],
            "NATIVE_SCOPE_" + case)
    if case == "fetch-writer":
        require(re.fullmatch("[0-9a-f]{64}", result["bodySha256"])
                and re.fullmatch("[0-9a-f]{64}", result["eventSha256"])
                and result["receivedAt"] == scope["cutoff"]
                and result["receipt"] == f'{result["bodySha256"]}|HTTP_PAYLOAD_ACCEPTED|{scope["cutoff"]}',
                "COLD_FETCH_RECEIPT")
    elif case == "rolling":
        require(result["rollingCopiedLeafRows"] == 4997 and type(result["liveComparisonNanos"]) is int
                and result["liveComparisonNanos"] >= 0 and result["datasetHash"] == scope["databaseIdentity"]
                and re.fullmatch("[0-9a-f]{64}", result["datasetHash"]), "ROLLING_OVERLAP")
    else:
        require(result["lane"] == case.upper() and result["missedInputPasses"] == 14
                and re.fullmatch("[0-9a-f]{64}", result["terminal"])
                and re.fullmatch("[0-9a-f]{64}", result["frozen"]), "DRAIN_" + case)
    return {"scope": scope, "readback": result}


def run_device(serial, build, output):
    from b01_report_cases import instrument_command
    disposable(serial)
    require(build["fieldRepair211"]["repairBatch"] == "B04", "CANDIDATE_BATCH")
    identity = {"sourceCommit": build["sourceCommit"], "sourceTree": build["sourceTree"],
                "apkSha256": build["apkSha256"], "run": str(build["ciRun"]), "batch": "B04"}
    cases, failures = {}, {}
    for case, method in NATIVE.items():
        argv = instrument_command(serial, method, "R344-b04-" + uuid.uuid4().hex)
        token = base64.urlsafe_b64encode(json.dumps(dict(identity, case=case)).encode()).decode()
        argv[-1:-1] = ["-e", "field173Context", token]
        log = output / ("b04-native-" + case + ".log")
        try:
            result = subprocess.run(argv, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=540)
            log.write_bytes(result.stdout)
            result.check_returncode()
            result_fields = read_native(result.stdout, case, identity)
            cases[case] = dict(result_fields, argv=argv, exitCode=result.returncode, sha256=digest(result.stdout))
        except subprocess.TimeoutExpired as error:
            log.write_bytes(error.output or b"")
            failures[case] = {"argv": argv, "timeoutSeconds": error.timeout, "sha256": digest(log.read_bytes())}
        except (OSError, subprocess.CalledProcessError, ValueError, KeyError, RuntimeError) as error:
            failures[case] = {"argv": argv, "error": str(error)}
    (output / "b04-native.json").write_text(json.dumps(dict(identity, cases=cases, failures=failures),
                                                      sort_keys=True, indent=2) + "\n")
    return failures


def verify_native_cases(current, get_bytes, apk, run):
    receipt = json.loads(get_bytes("b04-native.json"))
    expected = {"sourceCommit": current["sourceCommit"], "sourceTree": current["sourceTree"],
                "apkSha256": apk, "run": str(run), "batch": "B04"}
    require(all(receipt[k] == v for k, v in expected.items()) and not receipt["failures"]
            and set(receipt["cases"]) == set(NATIVE), "NATIVE_COMPLETENESS")
    for case, method in NATIVE.items():
        row = receipt["cases"][case]
        raw = get_bytes("b04-native-" + case + ".log")
        actual = read_native(raw, case, expected)
        require(row["exitCode"] == 0 and row["sha256"] == digest(raw)
                and "com.ethk3.novaonepro." + method in row["argv"]
                and all(row[k] == v for k, v in actual.items()), "NATIVE_ORIGINAL_" + case)
