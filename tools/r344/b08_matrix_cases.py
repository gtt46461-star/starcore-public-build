"""Read original signed Android research projections and verify their source-bound measurements."""
import base64
import hashlib
import json
import re
from pathlib import Path
import subprocess
import sys
import uuid

from importlib.util import spec_from_file_location, module_from_spec

def sibling(name):
    spec=spec_from_file_location("r344_b08_"+name,Path(__file__).with_name(name+".py"))
    module=module_from_spec(spec)
    spec.loader.exec_module(module)
    return module

report=sibling("b01_report_cases")
instrument_command,verify_native_log=report.instrument_command,report.verify_native_log
scheduler=sibling("b03_scheduler_cases")
case_readback,disposable=scheduler.case_readback,scheduler.disposable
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


CARD_CASES={
    "R344-036":("atom","matrices"), "R344-037":("allocation",),
    "R344-038":("matrices","su2"), "R344-039":("gallery-current","gallery-rejected","chart-kinds","table"),
    "R344-040":("r18",), "R344-041":("cost",), "R344-042":("r11",)
}
CARD_FILES={
    "R344-037":("field211-b08-next-use-valid.json","field211-b08-next-use-reject.json"),
    "R344-039":("chart-ui-frames.jsonl","chart-ui-frames-historical.jsonl","chart-ui-frames-rejections.json","table-page-navigation.jsonl")
}
POLARITY={card:((["field211-b08-next-use-valid.json"],["field211-b08-next-use-reject.json"]) if card=="R344-037" else
                (["chart-ui-frames.jsonl","table-page-navigation.jsonl"],["chart-ui-frames-rejections.json"]) if card=="R344-039" else
                ([f"b08-{card.lower()}-valid.json"],[f"b08-{card.lower()}-reject.json"])) for card in CARD_CASES}
REFS={card:tuple(dict.fromkeys((f"b08-{card.lower()}-originals.json","b08-projections.json",
            *POLARITY[card][0],*POLARITY[card][1],
            *CARD_FILES.get(card,()),*("b08-native-"+case+".log" for case in cases))))
      for card,cases in CARD_CASES.items()}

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
        expert=values["expertNextUse"]
        weights=expert["actualAllocation"]
        require(expert["view"]=="R09" and expert["role"]=="SELECT" and len(expert["actionReceipt"])==64
                and weights["E03"]>weights["E01"]>weights["E04"]>0 and sum(expert["actualInvocations"].values())>0
                and values["expertComparisons"]["E03"]["lower"]>0>values["expertComparisons"]["E04"]["upper"],"B08_EXPERT_NEXT_USE")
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
                and set(values["rejectedArchivedModels"])=={"ARCHIVED_FEATURE_ABI","ARCHIVED_ARTIFACT_BOUNDARY_MISMATCH"}
                and all(k in v for k,v in values["rejectedArchivedModels"].items())
                and values["wrongPosition"].endswith("FEATURE_POSITION_MISMATCH"), "B08_TEN_POSITION_MODEL")
    elif case == "su2":
        require(values["action"]>values["through"] and values["consumed"]==1
                and values["evaluatedPopulation"]==8 and values["beforeSettlement"]=="SU2_MATRIX_WAITING_SETTLEMENT"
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
        require(all(row["totalRetained"]==14 and row["currentSourceRows"]==13 and row["returnedRows"]==row["shown"]
                    and row["pageScope"]=="ONE_READ_ONLY_SQL_STATEMENT_FOR_THIS_OFFSET_AND_FILTER" for row in pages)
                and pages[-1]["totalMatchingRows"]==pages[-1]["returnedRows"]==0,"B08_DISTINCT_TABLE_DENOMINATORS")
        require(pages[0]["shown"] == 7 and pages[1]["shown"] == 4 and pages[5]["status"] == "READ_ERROR"
                and pages[5]["nextOffset"] == 13 and pages[6]["shown"] == 1, "B08_TABLE_OVERSIZED")
        require(all(0 < row["maxSectionChars"] <= 2048 and re.fullmatch(r"[0-9a-f]{64}",row["pageTextSha256"])
                    for row in pages) and all(pages[i]["textSections"] > 1 for i in (0,1,2,3,4))
                and all(pages[i]["textSections"] == 1 for i in (5,6,7)), "B08_TABLE_BOUNDED_RENDER")
        # These captures have independent statement timestamps; the native test
        # verifies each returned cell against its persisted producer hash.
    else:
        raise ValueError("Unknown B08 projection " + case)
    return values


def verify_gallery_table_counts(manifest, case):
    receipts = {table["id"]: table["receipt"] for table in manifest["logicalTables"]}
    require(len(manifest["logicalTables"]) == 16 and set(receipts) == {"T%02d" % n for n in range(1, 17)},
            "B08_GALLERY_LOGICAL_TABLE_SET")
    attributable = {"T01", "T04", "T05", "T06", "T09", "T10", "T15"}
    for table, page in receipts.items():
        require(page["readOnly"] is True and page["filters"] == {} and page["pageOffset"] == 0
                and page["pageSize"] == 8 and page["pageScope"] == "ONE_READ_ONLY_SQL_STATEMENT_FOR_THIS_OFFSET_AND_FILTER",
                "B08_GALLERY_TABLE_WINDOW:" + table)
        shown = len(page["rows"])
        require(page["shown"] == page["returnedRows"] == page["pageRows"] == shown <= 8,
                "B08_GALLERY_RETURNED_ROWS:" + table)
        retained, current = page["totalRetained"], page["currentSourceRows"]
        if case == "gallery-rejected" and table == "T08":
            require(page["status"] == "READ_ERROR" and retained is None and current is None
                    and page["totalMatchingRows"] is None and shown == 0, "B08_MISSING_TABLE_TOTALS")
            continue
        require(type(retained) is int and retained >= shown and retained == page["totalMatchingRows"]
                and page["status"] == ("READ_OK" if retained else "EMPTY_NO_ROWS"),
                "B08_GALLERY_UNFILTERED_TOTAL:" + table)
        if table in attributable:
            require(type(current) is int and 0 <= current <= retained
                    and page["currentSourceRowsScope"] == "RETAINED_LOGICAL_ROWS_WITH_EXACT_SOURCE_COMMIT",
                    "B08_GALLERY_SOURCE_TOTAL:" + table)
        else:
            require(current is None and page["currentSourceRowsScope"] == "NO_ORIGINAL_BUILD_KEY",
                    "B08_GALLERY_UNKNOWN_SOURCE_TOTAL:" + table)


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
    verify_gallery_table_counts(manifest, expected["case"])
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
        result = None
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
                write_json(output/"field211-b08-next-use-valid.json",dict(binding, **{k:result_data[k] for k in ("nextUse","expertNextUse","expertComparisons")}))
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
            failures[case] = dict(error=str(error), argv=argv, exitCode=result.returncode if result else None)
            if case == "table":
                for label, args in (
                    ("exit-info", ["shell","dumpsys","activity","exit-info","com.starcore.research.r13"]),
                    ("crash", ["logcat","-b","crash","-d","-t","120"]),
                ):
                    path = output / ("b08-table-" + label + ".log")
                    try:
                        with path.open("wb") as stream:
                            subprocess.run(["adb","-s",serial,*args],stdout=stream,stderr=subprocess.STDOUT,timeout=30)
                    except (subprocess.SubprocessError, OSError) as diagnostic_error:
                        with path.open("ab") as stream:
                            stream.write(("\n" + repr(diagnostic_error) + "\n").encode())
        write_json(output/"b08-projections.json", dict(identity,cases=cases,failures=failures))
    require(not failures, "B08_PROJECTION_CASES:"+",".join(failures))


def project_formal_originals(current, get, apk, run):
    binding=dict(sourceCommit=current["sourceCommit"],sourceTree=current["sourceTree"],apkSha256=apk,run=str(run),batch="B08")
    index=json.loads(get("b08-projections.json"))
    require(all(index.get(k)==v for k,v in binding.items()) and index["failures"]=={}
            and set(index["cases"])==set(METHODS),"B08_FORMAL_DEVICE_SET")
    sessions=set()
    verified={}
    for case,method in METHODS.items():
        row=index["cases"][case]
        argv=row["argv"]
        require(argv[:2]==["adb","-s"] and re.fullmatch(r"emulator-[0-9]+",argv[2])
                and argv[3:10]==["shell","am","instrument","-w","-r","-e","class"]
                and argv[10]=="com.ethk3.novaonepro."+method and argv[-3]=="field173Context","B08_NATIVE_ARGV:"+case)
        expected=json.loads(base64.urlsafe_b64decode(argv[-2]))
        execution=expected["executionId"]
        require(re.fullmatch(r"[0-9a-f]{32}",execution) and execution not in sessions and
                expected==dict(binding,case=case,executionId=execution,caseId="B08-"+case),"B08_NATIVE_SESSION:"+case)
        sessions.add(execution)
        name="b08-native-"+case+".log"
        raw=get(name)
        values=verify_projection(raw,case,expected)
        require(row["log"]==name and row["exitCode"]==0 and hashlib.sha256(raw).hexdigest()==row["logSha256"]
                and row["readback"]==values,"B08_NATIVE_REOPEN:"+case)
        verified[case]=dict(original=name,sha256=row["logSha256"],executionId=execution,argv=argv,exitCode=0,readback=values)
        if case in GALLERIES:
            refs=row["originals"]
            require(len(refs)==49 and len({r["file"] for r in refs})==49,"B08_GALLERY_ORIGINAL_COUNT")
            for ref in refs:
                name=ref["file"]
                require(Path(name).name==name and hashlib.sha256(get(name)).hexdigest()==ref["sha256"],"B08_GALLERY_CHANGED:"+name)
            manifest=json.loads(get(refs[0]["file"]))
            verify_gallery_table_counts(manifest, case)
            geometry={r["id"]:r for r in json.loads(get(refs[-1]["file"]))}
            require(refs[0]["sha256"]==values["gallerySha256"] and refs[-1]["sha256"].encode() in raw
                    and len(geometry)==47,"B08_REOPEN_GALLERY_GEOMETRY")
            frame_file="chart-ui-frames.jsonl" if case=="gallery-current" else "chart-ui-frames-historical.jsonl"
            frames=[json.loads(line) for line in get(frame_file).splitlines()]
            require(len(frames)==len(manifest["charts"])==47,"B08_REOPEN_FRAME_COUNT")
            for frame,chart in zip(frames,manifest["charts"]):
                png=get(frame["screenshotFile"])
                require(frame["chart"]==chart and frame["geometry"]==geometry[chart["id"]]
                        and frame["sourceCommit"]==binding["sourceCommit"] and frame["apkSha256"]==apk and frame["run"]==str(run)
                        and frame["manifestSha256"]==refs[0]["sha256"] and png.startswith(b"\x89PNG\r\n\x1a\n")
                        and hashlib.sha256(png).hexdigest()==chart["screenshotSha256"],"B08_REOPEN_FRAME:"+chart["id"])
            verified[case]["originals"]=refs
    pages=[json.loads(line) for line in get("table-page-navigation.jsonl").splitlines()]
    require([row["page"] for row in pages]==verified["table"]["readback"]["pages"]
            and all(row["nativeLogSha256"]==verified["table"]["sha256"] and all(row[k]==v for k,v in binding.items()) for row in pages),
            "B08_REOPEN_TABLE_NAVIGATION")
    rejection=json.loads(get("chart-ui-frames-rejections.json"))
    geometry=verified["chart-kinds"]["readback"]["frames"]
    require(rejection["geometryLogSha256"]==verified["chart-kinds"]["sha256"]
            and [r["observation"] for r in rejection["geometryCases"]]==geometry
            and all(r["observationSha256"]==hashlib.sha256(json.dumps(r["observation"],sort_keys=True,ensure_ascii=False).encode()).hexdigest()
                    for r in rejection["geometryCases"]),"B08_REOPEN_GEOMETRY_REFUSALS")
    allocation=verified["allocation"]
    for name in CARD_FILES["R344-037"]:
        row=json.loads(get(name))
        require(all(row[k]==v for k,v in binding.items()) and row["executionId"]==allocation["executionId"]
                and row["logSha256"]==allocation["sha256"] and
                all(row[k]==allocation["readback"][k] for k in (("nextUse","expertNextUse","expertComparisons") if "valid" in name else ("confirmCredit","substitutedCredit"))),
                "B08_REOPEN_ALLOCATION:"+name)
    documents={REFS[card][0]:dict(binding,card=card,cases={case:verified[case] for case in cases},
                               files={name:hashlib.sha256(get(name)).hexdigest() for name in CARD_FILES.get(card,())})
            for card,cases in CARD_CASES.items()}
    readback={case:r["readback"] for case,r in verified.items()}
    def select(case,keys,member=None):
        values=readback[case] if member is None else readback[case][member]
        return {k:values[k] for k in keys}
    for card,(success,refusal) in {
        "R344-036":(select("atom",["frozenCalls","modelHash","epoch","trainedThrough","optimizerCheckpoint"]),
                    dict(**select("atom",["wrongPosition","rejectedArchivedModels"]),**select("matrices",["missingStudent"]))),
        "R344-038":(dict(**select("matrices",["ordinary","counterfactual"]),**select("su2",["source","publication","genome","action","consumed","evaluatedPopulation"])),
                    dict(**select("matrices",["missingStudent"]),**select("su2",["beforeSettlement","afterSettlement"]))),
        "R344-040":(select("r18",["win","loss"],"states"),select("r18",["awaiting","wrongTerminal","lateFreeze","wrongExperiment","wrongAuthorization","missing"],"states")),
        "R344-041":(select("cost",["busy","sleep"]),dict(wrongInput=readback["cost"]["wrongInput"],uncommitted=readback["cost"]["busy"]["uncommittedAttempts"])),
        "R344-042":(select("r11",["positive","negative","cross-zero"],"points"),select("r11",["wrong-child","malformed","legacy"],"points"))
    }.items():
        for polarity,filename,observed in (("positive",POLARITY[card][0][0],success),("negative",POLARITY[card][1][0],refusal)):
            documents[filename]=dict(binding,card=card,polarity=polarity,measurements=observed,
                                    nativeLogs={case:verified[case]["sha256"] for case in CARD_CASES[card]})
    return documents


def verify(current,get,apk,run):
    for name,expected in project_formal_originals(current,get,apk,run).items():
        require(json.loads(get(name))==expected,"B08_FORMAL_CARD:"+name)
