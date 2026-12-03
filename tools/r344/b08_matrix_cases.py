"""Read original signed Android research projections and verify their source-bound measurements."""
import base64
import hashlib
import json
from pathlib import Path
import subprocess
import uuid

from b01_report_cases import instrument_command, verify_native_log
from b03_scheduler_cases import case_readback, disposable
from verify_plan_binding import require, write_json

METHODS = {
    "table": "R344B08MatrixNativeTest#tableNavigationFollowsActualBoundariesAndReopensFilter",
    "r11": "strategyv2.R344ConfirmationProjectionTest#plotsOriginalGainsAndKeepsVerificationSeparate",
    "r18": "strategyv2.R344SettlementProjectionTest#actualSqlAndReadOnlyGraphKeepDistinctSettlementStates",
}


def verify_projection(raw, case, identity):
    verify_native_log(raw)
    result = case_readback(raw, case, identity)
    require(result["dataScope"]["role"] == "ENGINEERING_SYNTHETIC", "B08_ENGINEERING_SCOPE")
    values = result["readback"]
    if case == "r11":
        points = values["points"]
        require(values["formalRole"] == "CONFIRM" and points["positive"]["value"] == .09
                and points["positive"].get("upper") is None and points["negative"]["value"] == -.06
                and points["cross-zero"]["lower"] == -.03 and points["cross-zero"]["upper"] == .07,
                "B08_R11_ORIGINAL_PAIR")
        require(all(points[k].get("value") is None for k in ("wrong-child", "malformed", "legacy"))
                and points["malformed"]["pairStatus"] == "UNKNOWN_RESULT_FORMAT", "B08_R11_REJECTION")
        require(values["pairedResultHashes"] == [points[k]["resultSha256"] for k in
                                                 ("positive", "negative", "cross-zero")], "B08_R11_SOURCE_HASH")
    elif case == "r18":
        states = values["states"]
        require(states["win"]["value"] == 1 and states["loss"]["value"] == 0
                and all(states[k]["label"] == "1 REAL结算" and "settlementHash=" in states[k]["details"]
                        for k in ("win", "loss")), "B08_R18_TERMINAL")
        reasons = {"awaiting":"REAL待结算", "wrongTerminal":"REAL结算未验证", "lateFreeze":"REAL结算未验证",
                   "wrongExperiment":"REAL缺证", "wrongAuthorization":"REAL缺证", "missing":"REAL缺证"}
        require(all(states[k]["label"] == "1 "+reason and states[k].get("value") is None
                    for k, reason in reasons.items()), "B08_R18_TERMINAL_REFUSALS")
    elif case == "table":
        pages = values["pages"]
        require([p["offset"] for p in pages] == [0,7,11,7,0,12,13,0]
                and values["preserved"] == 14, "B08_TABLE_NAVIGATION")
        require(all(p["id"] == "T01" and p["role"] == "SYNTHETIC" and p["totalMatchingRows"] == 14
                    for p in pages[:-1]) and pages[-1]["role"] == "FUTURE"
                and pages[-1]["filterHash"] != pages[0]["filterHash"], "B08_TABLE_FILTER")
        require(pages[0]["shown"] == 7 and pages[1]["shown"] == 4 and pages[5]["status"] == "READ_ERROR"
                and pages[5]["nextOffset"] == 13 and pages[6]["shown"] == 1, "B08_TABLE_OVERSIZED")
    else:
        raise ValueError("Unknown B08 projection " + case)
    return values


def observe_projections(serial, build, output):
    disposable(serial)
    require(build["fieldRepair211"]["repairBatch"] == "B08", "B08_BUILD")
    identity = dict(sourceCommit=build["sourceCommit"], sourceTree=build["sourceTree"],
                    apkSha256=build["apkSha256"], run=str(build["ciRun"]), batch="B08")
    cases, failures = {}, {}
    for case, method in METHODS.items():
        argv = instrument_command(serial, method, "R344-b08-"+uuid.uuid4().hex)
        encoded = base64.urlsafe_b64encode(json.dumps(dict(identity, case=case)).encode()).decode()
        argv[-1:-1] = ["-e","field173Context",encoded]
        name = "b08-native-"+case+".log"
        try:
            result = subprocess.run(argv, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=600)
            (output/name).write_bytes(result.stdout)
            result.check_returncode()
            cases[case] = dict(readback=verify_projection(result.stdout,case,identity), argv=argv,
                               exitCode=result.returncode, log=name, logSha256=hashlib.sha256(result.stdout).hexdigest())
            if case == "table":
                with (output/"table-page-navigation.jsonl").open("w", encoding="utf-8") as stream:
                    for page in cases[case]["readback"]["pages"]:
                        stream.write(json.dumps(dict(identity, page=page, nativeLogSha256=cases[case]["logSha256"]),
                                                ensure_ascii=False, sort_keys=True) + "\n")
        except (subprocess.SubprocessError, ValueError, KeyError, OSError) as error:
            if isinstance(error,subprocess.TimeoutExpired):
                (output/name).write_bytes(error.stdout or b"")
            failures[case] = dict(error=str(error), argv=argv, exitCode=getattr(error,"returncode",None))
        write_json(output/"b08-projections.json", dict(identity,cases=cases,failures=failures))
    require(not failures, "B08_PROJECTION_CASES:"+",".join(failures))
