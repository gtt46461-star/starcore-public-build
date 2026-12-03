"""Read original signed Android research projections and verify their source-bound measurements."""
import base64
import hashlib
import json
import re
from pathlib import Path
import subprocess
import sys
import uuid

from b01_report_cases import instrument_command, verify_native_log
from b03_scheduler_cases import case_readback, disposable
from verify_plan_binding import require, write_json

GALLERIES = {
    "gallery-current": "currentGalleryRetainsDrawnGeometry",
    "gallery-rejected": "historicalGalleryRetainsDrawnGeometry",
}
METHODS = {
    **{case: "R344B08MatrixNativeTest#" + method for case, method in GALLERIES.items()},
    "chart-kinds": "R344B08MatrixNativeTest#rendererDeclinesIncompletePrimitivesAndDrawsSupportedValues",
    "allocation": "R344B08MatrixNativeTest#appliedFamilyGuidanceIsUsedByTheNextOriginalBirthStep",
    "atom": "R344B08MatrixNativeTest#trainedTenPositionSessionReopensItsOwnModelAndSurfaces",
    "matrices": "R344B08MatrixNativeTest#exactResearchRunsAndRegisteredMatrixProducersReopenInSQLite",
    "su2": "R344B08MatrixNativeTest#electedF15ConsumesOnlyItsOwnSettledCheckpoint",
    "cost": "R344B08MatrixNativeTest#objectCostsKeepWorkerAndAttemptIdentityAcrossRetry",
    "table": "R344B08MatrixNativeTest#tableNavigationFollowsActualBoundariesAndReopensFilter",
    "r11": "strategyv2.R344ConfirmationProjectionTest#plotsOriginalGainsAndKeepsVerificationSeparate",
    "r18": "strategyv2.R344SettlementProjectionTest#actualSqlAndReadOnlyGraphKeepDistinctSettlementStates",
}


def verify_projection(raw, case, identity):
    verify_native_log(raw)
    result = case_readback(raw, case, identity)
    if case in GALLERIES:
        require(result["dataScope"]["role"] == "SYNTHETIC" and result["readback"]["chartCount"] == 47
                and result["readback"]["logicalTableCount"] == 16, "B08_GALLERY_DENOMINATORS")
        return result["readback"]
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
    elif case == "chart-kinds":
        frames = {row["id"]:row for row in values["frames"]}
        require(set(frames)=={"interval","edges","candle","timeout","triple","zero","negative","graph"}
                and all(frames[k].get("drawnDataElements") is None for k in ("interval","edges","candle","timeout"))
                and all(frames[k]["drawnDataElements"]>0 for k in ("triple","zero","negative","graph"))
                and frames["graph"]["edges"]==1 and frames["graph"]["nodes"]==2
                and all(len(row["pixelSha256"])==64 for row in frames.values())
                and values["lastGroupFirstId"]=="R13", "B08_NATIVE_GEOMETRY_SCOPE")
    elif case == "allocation":
        actual=values["nextUse"]
        require(actual["view"]=="R08" and actual["role"]=="TRAIN" and actual["beforeHash"]!=actual["afterHash"]
                and actual["actualAllocation"]==actual["actualInvocations"] and len(actual["actionReceipt"])==64
                and values["confirmCredit"]==values["substitutedCredit"]==0, "B08_NEXT_USE")
    elif case == "atom":
        require(set(values["positions"]) == {str(pos) for pos in range(1,11)}
                and all(len(v) == 64 for v in values["positions"].values())
                and set(values["positions"]) == set(values["frozenCalls"])
                and all(v["modelHash"] == values["modelHash"] and len(v["policy"]) == 64
                        and len(v["probabilityHash"]) == 64 and v["frozenAt"]<v["deadline"]
                        for v in values["frozenCalls"].values())
                and values["pretrainSamples"] > 0 and values["epoch"] > 0
                and values["optimizerCheckpoint"] != values["finalStateHash"]
                and values["wrongPosition"].endswith("FEATURE_POSITION_MISMATCH"), "B08_TEN_POSITION_MODEL")
    elif case == "su2":
        require(values["action"]>values["through"] and values["consumed"]==1
                and values["afterSettlement"]=="SU2_MATRIX_GRADED:1" and len(values["source"])==64
                and len(values["matrixSha256"])==64, "B08_ORIGINAL_F15_CONSUMPTION")
    elif case == "matrices":
        views, ordinary = values["views"], values["ordinary"]
        require(set(views) == {"R%02d" % k for k in range(1,19)} and len(ordinary) == 18,
                "B08_RESEARCH_ORIGINALS")
        require(len({v["dataset"] for v in views.values()}) == 1
                and all(len(v["run"]) == len(v["frameHash"]) == len(v["originalHash"]) == 64 for v in views.values()),
                "B08_SOURCE_JOIN")
        for kind, shape in (("NUMBER_POSITION_COMPATIBILITY",(10,10)),("CROSS_POSITION_FLOW",(10,40))):
            tensor=ordinary["R930:"+kind]
            require(tensor["role"] == "SELECT" and (tensor["rows"],tensor["columns"]) == shape
                    and tensor["status"] == "PRODUCED", "B08_SOURCE_MATRIX:"+kind)
        require(all(row["status"] == "PRODUCED" or row["reason"] for row in ordinary.values())
                and values["missingStudent"] == "MATRIX_ORIGINAL_STUDENT_UNAVAILABLE"
                and len(values["counterfactual"]["matrixHash"]) == 64, "B08_MATRIX_DEPENDENCIES")
    elif case == "cost":
        busy, sleeping = values["busy"], values["sleep"]
        require(busy["committedAttempts"] == sleeping["committedAttempts"] == 1
                and busy["uncommittedAttempts"] == 2 and busy["committedCpuUnknown"] == 0
                and busy["perObjectCpuNs"] >= 50000000 and sleeping["perObjectCpuNs"] < busy["perObjectCpuNs"]/2
                and sleeping["committedMeasuredWallNs"] >= 180000000
                and values["wrongInput"].get("perObjectCpuNs") is None, "B08_OBJECT_COST_SCOPE")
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


def preserve_gallery(serial, output, expected, observed, raw):
    # Reopen exactly the named synthetic directory and verify every native PNG against its manifest.
    sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "r343"))
    try:
        from collect_field173_gallery import collect, read_device
        refs = collect(expected, serial, output, observed)
        geometry = read_device(serial, observed["readback"]["galleryDirectory"] + "/b08-geometry.json", 1 << 20)
        recorded = re.findall(rb"^INSTRUMENTATION_STATUS: b08GeometrySha256=([a-f0-9]{64})\s*$", raw, re.M)
        digest=hashlib.sha256(geometry).hexdigest()
        require(recorded == [digest.encode()], "B08_GEOMETRY_ORIGINAL_HASH")
        name=expected["caseId"] + "-geometry.json"
        (output/name).write_bytes(geometry)
        refs.append(dict(file=name, sha256=digest, kind="READBACK"))
    finally:
        sys.path.pop(0)
    manifest = json.loads((output / refs[0]["file"]).read_bytes())
    drawn={row["id"]:row for row in json.loads(geometry)}
    require(len(drawn)==47, "B08_GEOMETRY_CHART_SET")
    lines = []
    for chart in manifest["charts"]:
        native = chart["capture"]["nativeDrawing"]
        actual=drawn[chart["id"]]
        require(actual["screenshotSha256"]==chart["screenshotSha256"]
                and actual["originalFrameHash"]==chart["sourceTrace"].get("frameHash"),"B08_DRAW_FRAME_BINDING")
        if native is not None:
            require(actual["drawnDataElements"]>0, "B08_DRAW_EMPTY:"+chart["id"])
            require(native["drawCount"] > 0 and native["lastDrawingFailure"] is None,
                    "B08_NATIVE_DRAW:" + chart["id"])
        lines.append(json.dumps(dict(sourceCommit=expected["sourceCommit"], apkSha256=expected["apkSha256"],
                                     run=expected["run"], manifestSha256=refs[0]["sha256"],
                                     screenshotFile="field173-" + expected["caseId"] + "-" + chart["id"] + ".png",
                                     chart=chart, geometry=actual), ensure_ascii=False, sort_keys=True))
    if expected["case"] == "gallery-current":
        (output / "chart-ui-frames.jsonl").write_text("\n".join(lines) + "\n", encoding="utf-8")
    else:
        by_id = {chart["id"]: (chart, line) for chart, line in zip(manifest["charts"], lines)}
        rejected = []
        for chart_id in ("p01_three_scores", "p13_runtime_health"):
            chart, line = by_id[chart_id]
            require(chart["status"] == "HISTORICAL_FRAME", "B08_STALE_GRAPH:" + chart_id)
            rejected.append(dict(id=chart_id, expected="HISTORICAL_FRAME", actual=chart["status"],
                                 input=chart["sourceTrace"], observationSha256=hashlib.sha256(line.encode()).hexdigest()))
        missing = next(t["receipt"] for t in manifest["logicalTables"] if t["id"] == "T08")
        require(missing["status"] == "READ_ERROR" and missing["totalMatchingRows"] is None
                and "r27_expert_proposal" in missing["reason"], "B08_MISSING_TABLE")
        (output / "chart-ui-frames-historical.jsonl").write_text("\n".join(lines) + "\n", encoding="utf-8")
        write_json(output / "chart-ui-frames-rejections.json",
                   dict(expected, cases=rejected, missingTable=missing, manifestSha256=refs[0]["sha256"]))
    return refs


def observe_projections(serial, build, output):
    disposable(serial)
    require(build["fieldRepair211"]["repairBatch"] == "B08", "B08_BUILD")
    identity = dict(sourceCommit=build["sourceCommit"], sourceTree=build["sourceTree"],
                    apkSha256=build["apkSha256"], run=str(build["ciRun"]), batch="B08")
    cases, failures = {}, {}
    for case, method in METHODS.items():
        execution_id = uuid.uuid4().hex
        scope = ("R343_" if case in GALLERIES else "R344-b08-") + execution_id
        expected = dict(identity, case=case, executionId=execution_id, caseId="B08-" + case)
        argv = instrument_command(serial, method, scope)
        encoded = base64.urlsafe_b64encode(json.dumps(expected).encode()).decode()
        argv[-1:-1] = ["-e","field173Context",encoded]
        name = "b08-native-"+case+".log"
        try:
            result = subprocess.run(argv, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=600)
            (output/name).write_bytes(result.stdout)
            result.check_returncode()
            cases[case] = dict(readback=verify_projection(result.stdout,case,expected), argv=argv,
                               exitCode=result.returncode, log=name, logSha256=hashlib.sha256(result.stdout).hexdigest())
            if case in GALLERIES:
                observed = case_readback(result.stdout, case, expected)
                cases[case]["originals"] = preserve_gallery(serial, output, expected, observed, result.stdout)
            if case == "chart-kinds":
                path=output/"chart-ui-frames-rejections.json"
                base=json.loads(path.read_bytes()) if path.is_file() else dict(identity)
                rows=cases[case]["readback"]["frames"]
                base["geometryCases"]=[dict(observation=row, observationSha256=hashlib.sha256(
                    json.dumps(row,sort_keys=True,ensure_ascii=False).encode()).hexdigest()) for row in rows]
                base["geometryLogSha256"]=cases[case]["logSha256"]
                write_json(path,base)
            if case == "allocation":
                result_data=cases[case]["readback"]
                binding=dict(expected, logSha256=cases[case]["logSha256"])
                write_json(output/"field211-b08-next-use-valid.json",dict(binding, nextUse=result_data["nextUse"]))
                write_json(output/"field211-b08-next-use-reject.json",dict(binding, confirmCredit=result_data["confirmCredit"],
                                                                          substitutedCredit=result_data["substitutedCredit"]))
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
