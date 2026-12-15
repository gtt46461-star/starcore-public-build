"""Reopen qualification originals captured through the signed Android owners."""
import base64
import hashlib
from importlib.util import module_from_spec, spec_from_file_location
import io
import json
import math
from pathlib import Path
import re
import subprocess
import sys
import uuid
import zipfile

if __name__ == "__main__":
    sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "r33"))
from verify_plan_binding import require, write_json


def sibling(name):
    spec=spec_from_file_location("r344_b09_"+name,Path(__file__).with_name(name+".py"))
    module=module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


audit24 = sibling("check_factory_r24")
report = sibling("b01_report_cases")
scheduler = sibling("b03_scheduler_cases")
instrument_command,verify_native_log=report.instrument_command,report.verify_native_log
case_readback,disposable=scheduler.case_readback,scheduler.disposable


NATIVE = "R344B09QualificationNativeTest#"
METHODS = {
    "registry": NATIVE + "registryReadbackKeepsFailureReasonsAndNeverGrantsReal",
    "clock": NATIVE + "originalCalibrationAndSettlementFencesRejectCrossedIdentity",
    "publisher-reject": NATIVE + "originalR27CalendarAndModernPublisherRejectMissingEvidence",
    "raw-calibration": "r952.R343TrainingNativeTest#freshlyFrozenFamilyStartsRawCalibrationWithoutAFormalWindow",
    "qualified-calibration": "r952.R343TrainingNativeTest#frozenFamilyQualifiesExactCalibrationOnPredeclaredEngineeringOutcomes",
    "modern-mainline": "r952.R343TrainingNativeTest#originalModernPublisherReachesTheExactRuntimeAndSettlement",
    "incumbent-settlement": NATIVE + "incumbentCertifiedLaneCommitsAndSettlesItsTradeOnce",
    "incumbent-restart": NATIVE + "incumbentSettlementSurvivesRealProcessRestart",
    "factory-registered": NATIVE + "registersAllCurrentSourceFactoryOriginalsAndRefusesSubstitutions",
}
ARMS = ("NULL_UNIFORM", "NULL_TIME_SHUFFLED", "SIGNAL", "SIGNAL_DISABLED", "DRIFT", "GAPS")
NULL_ARMS = {"NULL_UNIFORM", "NULL_TIME_SHUFFLED", "SIGNAL_DISABLED"}
HASH = re.compile(r"[a-f0-9]{64}")
REGISTRY_REASONS = {
    "schema": "REGISTRY_SCHEMA_PENDING",
    "fatalRead": "REGISTRY_READ_FATAL",
    "budget": "REGISTRY_READ_BUDGET_EXHAUSTED",
    "cancelled": "REGISTRY_CANCELLED",
    "identity": "REGISTRY_IDENTITY_MISMATCH",
    "record": "REGISTRY_RECORD_CORRUPT",
    "missing": "REGISTRY_RECORD_MISSING",
    "pointerHash": "REGISTRY_RECORD_HASH_MISMATCH",
}
POLARITY = {
    "R344-043": (("field211-b09-mainline-settle-valid.json","field211-b09-registry-valid.json"),
                 ("field211-b09-mainline-settle-reject.json","field211-b09-registry-errors.json")),
    "R344-044": (("field211-b09-factory-valid.json",),("field211-b09-factory-reject.json",)),
}
REFS = {card: positive + negative for card,(positive,negative) in POLARITY.items()}


def sha(raw):
    return hashlib.sha256(raw).hexdigest()


def digest(value):
    return isinstance(value, str) and HASH.fullmatch(value) is not None


def identity(build):
    require(build["fieldRepair211"]["repairBatch"] == "B09", "B09_WRONG_CANDIDATE")
    return dict(batch="B09", run=str(build["ciRun"]), sourceCommit=build["sourceCommit"],
                sourceTree=build["sourceTree"], apkSha256=build["apkSha256"])


def native_readback(raw, case, expected):
    verify_native_log(raw)
    observed = case_readback(raw, case, expected)
    values = observed["readback"]
    role = observed["dataScope"]["role"]
    if case == "registry":
        current, errors = values["registered"], values["rejected"]
        require(role == "ENGINEERING_SYNTHETIC" and current["state"] == "OBSERVE_ONLY"
                and current["sourceCommit"] == expected["sourceCommit"]
                and current["realPermission"] is False and current.get("validationPassed") is None
                and digest(current["registrationSha256"]), "B09_REGISTRY_ORIGINAL")
        require(set(errors) == set(REGISTRY_REASONS), "B09_REGISTRY_FAILURE_SET")
        for name, reason in REGISTRY_REASONS.items():
            value = errors[name]
            require(value["reasonCode"] == reason and value["readerSourceCommit"] == expected["sourceCommit"]
                    and value["role"] == "FORMAL_READ_ONLY" and digest(value["contractHash"])
                    and digest(value["exceptionFingerprint"]) and digest(value["exceptionStackSha256"])
                    and bool(value["recordLocator"]) and bool(value["stage"]), "B09_REGISTRY_DIAGNOSTIC:" + name)
        require(len({v["exceptionFingerprint"] for v in errors.values()}) == len(errors),
                "B09_REGISTRY_IDENTICAL_FAILURES")
    elif case in ("raw-calibration","qualified-calibration","modern-mainline"):
        require(all(digest(values[k]) for k in ("rawStudy", "rawPredraw", "frozenArtifact", "calibrationModel"))
                and re.fullmatch(r"[0-9]{12}",values["rawTarget"])
                and len(values["formalCounts"]) == 4 and set(values["formalCounts"].values()) == {0},
                "B09_RAW_OBSERVATION_BEFORE_FORMAL")
        quality=values["calibrationQualityState"]
        require(values["settledCalibrationLabels"] == 241
                and values["calibrationRevision"] == "R82_CANDIDATE_CAL_COMPARE_V1"
                and values["fitLast"] < values["embargo"] < values["validationFirst"] < values["validationLast"]
                and quality in ("CALIBRATION_QUALIFIED","FITTED_BUT_NOT_QUALIFIED")
                and bool(values["calibrationQualityReason"])==(quality=="FITTED_BUT_NOT_QUALIFIED"),
                "B09_FULL_CALIBRATION_SPLIT")
        if case in ("qualified-calibration","modern-mainline"):
            protocol=("ENGINEERING_ONLY_JOINT_FROZEN_K3_BIN_BALANCE_V1" if case=="modern-mainline"
                      else "ENGINEERING_ONLY_AFTER_FREEZE_FOUR_OF_FIVE")
            require(quality=="CALIBRATION_QUALIFIED" and digest(values["exactCalibrationScope"])
                    and values["controlledOutcomeProtocol"]==protocol
                    and values["selectorDenied"]=="F05_CAL_OBSERVATION_SELECTOR_IDENTITY"
                    and values["modelDenied"]=="F05_CAL_SCOPE_MODEL_IDENTITY",
                    "B09_EXACT_QUALIFIED_CALIBRATION")
        if case=="modern-mainline":
            outcomes=values["modernEngineeringPairedOutcomes"]
            admissions=values["modernAtomAdmissionOriginals"]
            require(values["modernFutureDenominator"]==values["modernPeerFutureDenominator"]==360
                    and values["peerHistoryWait"].startswith("HELD:FREQUENCY:WAIT_HISTORY|required=541|actual=520|")
                    and values["peerHistoryAppended"]==21
                    and values["modernPeerFamily"]=="MARKOV"
                    and set(outcomes)=={"neither","peerOnly","primaryOnly","both","differentMasks"}
                    and all(type(n) is int and 0<=n<=360 for n in outcomes.values())
                    and sum(outcomes[k] for k in ("neither","peerOnly","primaryOnly","both"))==360
                    and 0<outcomes["peerOnly"]+outcomes["primaryOnly"]<=outcomes["differentMasks"]
                    and len(admissions)==2
                    and all(a["settled"]==360 and a["eligible"] is True and digest(a["proof"])
                            and a["reason"]=="ATOM_BINDINGS_VALIDATED" and len(a["nodes"])==1
                            and re.fullmatch(r"[0-9]{12}",a["endpoint"])
                            and all(n["node"]=="CP4:n0" and 240<=n["paired"]<=300
                                    and n["coverage"]>=.95 and n["lcb"]>0 and n["early"]>0
                                    and n["recent"]>=.5*n["early"]
                                    and digest(n["matrix"]) and digest(n["proof"]) for n in a["nodes"])
                            for a in admissions.values())
                    and len({a["nodes"][0]["matrix"] for a in admissions.values()})==2
                    and values["modernComparedModelBindings"]==2
                    and values["modernShadowTerminals"]==360
                    and len(values["modernMatrixViews"])==32
                    and all(digest(h) for h in values["modernMatrixViews"].values())
                    and values["modernPublishedCertificates"]==values["modernEligibleSameTarget"]==2
                    and values["modernTradeId"]>0
                    and values["modernChoiceCount"]==1 and values["openedReplay"]!="BET"
                    and values["outsideIssueRange"]=="CERTIFICATE_OUTSIDE_ISSUE_RANGE"
                    and values["revokedAuthority"]=="NO_UNIFIED_CERTIFICATE"
                    and re.fullmatch(r"[0-9]{12}",values["modernTarget"])
                    and all(digest(values[x]) for x in ("modernCertificate","modernPredrawProof","modernSettlement")),
                    "B09_EXACT_MODERN_AUTHORIZATION_SETTLEMENT")
    elif case == "incumbent-settlement":
        authorization = values["authorization"].split("|")
        authorized = (len(authorization)==8 and authorization[0]=="V51AUTH"
                      and all(digest(authorization[i]) for i in (1,2,3,7))
                      and authorization[4:6]==["BET","NONE"]
                      and authorization[6].isdigit()
                      and 0<int(authorization[6])<observed["dataScope"]["cutoff"]<values["terminalAt"])
        require(role == "ENGINEERING_INCUMBENT_SU2" and values["tradeId"] > 0 and values["terminalAt"] > 0
                and authorized and all(digest(values[k]) for k in ("predictionProof","settlement"))
                and values["settledResult"] in ("WIN","MISS") and values["duplicateDecision"] != "BET",
                "B09_INCUMBENT_PATH_READBACK")
    elif case == "incumbent-restart":
        require(role == "ENGINEERING_INCUMBENT_SU2" and values["tradeId"]>0 and values["terminalAt"]>0
                and values["processId"]>0 and digest(values["settlement"]), "B09_REOPENED_SETTLEMENT")
    elif case == "publisher-reject":
        require(role == "ENGINEERING_SYNTHETIC" and values["activeCertificates"]==0
                and values["publisherReason"]=="CP4_LIFETIME_IDENTITY_MISSING"
                and values["shortFormalPrefix"]=="CP4_GATE_NOT_MET|FUTURE_N"
                and values["r27Calendar"]=="MISSING_LATE_AND_CONFLICTING_OPPORTUNITIES_DO_NOT_COUNT"
                and values["r27Issuance"]=="MATHEMATICAL_PASS_WITHOUT_ORIGINALS_IS_INELIGIBLE",
                "B09_ORIGINAL_CERTIFICATE_REFUSALS")
    elif case == "factory-registered":
        registry = values["registry"]
        require(role == "ENGINEERING_SYNTHETIC" and registry["completedOriginalTrials"]==120
                and registry["sourceCommit"]==expected["sourceCommit"] and registry["realPermission"] is False
                and digest(registry["validationOriginalsSha256"]) and digest(values["factorySummarySha256"])
                and set(values["rejected"])=={"R31_CONTRACT_TRIAL_IDENTITY","R31_CONTRACT_TRIAL_LEDGER_HASH"},
                "B09_FACTORY_DEVICE_REGISTRATION")
    elif case == "clock":
        require(role == "ENGINEERING_SYNTHETIC"
                and values["scheduledPredrawFence"] == "EARLY_VISIBLE_BASE_ACCEPTED_AND_LATE_OR_DIRTY_BASE_REJECTED"
                and values["terminalFence"] == "WRONG_TRADE_WRONG_LABEL_AND_DUPLICATE_K3_REJECTED",
                "B09_ORIGINAL_PIT_AND_LABEL_FENCES")
    else:
        raise ValueError("B09_UNKNOWN_NATIVE_CASE:" + case)
    return values


def observe_native(serial, build, output, factory=None, *, modern_only=False):
    disposable(serial)
    candidate = identity(build)
    results, failures = {}, {}
    restart_scope = "R344-b09-restart-" + uuid.uuid4().hex
    factory_name = None
    if factory is not None:
        measurement = verify_factory(lambda name:(factory/name).read_bytes(),candidate["sourceCommit"])
        factory_name = "r344-b09-factory-" + uuid.uuid4().hex + ".zip"
        with zipfile.ZipFile(output/"b09-factory-originals.zip","w",zipfile.ZIP_DEFLATED) as archive:
            for name in ("registration.json","summary.json",*measurement["originalTrials"]):
                archive.write(factory/name,name)
        require(verify_factory_archive(output/"b09-factory-originals.zip",candidate["sourceCommit"])==measurement,
                "B09_FACTORY_ARCHIVE_READBACK")
        remote = "/sdcard/Android/data/com.starcore.research.r13/files/"
        mkdir=["adb","-s",serial,"shell","mkdir","-p",remote]
        push=["adb","-s",serial,"push",str(output/"b09-factory-originals.zip"),remote+factory_name]
        for command in (mkdir,push):
            subprocess.run(command,check=True,timeout=120)
        write_json(output/"b09-factory-device-transport.json",dict(candidate, mkdirArgv=mkdir,pushArgv=push,
                   exitCode=0,archiveSha256=sha((output/"b09-factory-originals.zip").read_bytes())))
    methods = {"modern-mainline":METHODS["modern-mainline"]} if modern_only else METHODS
    for case, method in methods.items():
        if case=="factory-registered" and factory_name is None:
            continue
        execution = uuid.uuid4().hex
        expected = dict(candidate, case=case, executionId=execution, caseId="B09-" + case)
        scope = restart_scope if case in ("incumbent-settlement", "incumbent-restart") else "R344-b09-" + execution
        command = instrument_command(serial, method, scope)
        command[-1:-1] = ["-e","field173Context",base64.urlsafe_b64encode(json.dumps(expected).encode()).decode()]
        if case=="factory-registered":
            command[-1:-1] = ["-e","r344FactoryOriginal",factory_name]
        name = "b09-native-" + case + ".log"
        code = None
        try:
            if case == "incumbent-restart":
                require("incumbent-settlement" in results, "B09_RESTART_FIXTURE_MISSING")
                stop = ["adb","-s",serial,"shell","am","force-stop","com.starcore.research.r13"]
                result = subprocess.run(stop,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=35)
                (output/"b09-incumbent-process-stop.log").write_bytes(result.stdout)
                result.check_returncode()
                write_json(output/"b09-incumbent-process-stop.json",
                           dict(candidate, argv=stop, exitCode=result.returncode, sha256=sha(result.stdout)))
            timeout=3300 if case=="modern-mainline" else 900
            process = subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=timeout)
            code = process.returncode
            (output/name).write_bytes(process.stdout)
            process.check_returncode()
            values = native_readback(process.stdout, case, expected)
            if case == "incumbent-restart":
                original = results["incumbent-settlement"]["readback"]
                require(all(original[k]==values[k] for k in ("target","tradeId","terminalAt","settlement"))
                        and original["processId"]!=values["processId"],"B09_RESTART_EXACT_IDENTITY")
            if case=="factory-registered":
                registry=values["registry"]
                require(values["factorySummarySha256"]==sha((factory/"summary.json").read_bytes())
                        and registry["protocolHash"]==measurement["protocolHash"]
                        and registry["validationPassed"] is measurement["registeredPowerPassed"]
                        and all(registry[k]==measurement[k] for k in
                                ("nullTrials","falseAlarms","signalTrials","signalDetections","failedTrials")),
                        "B09_ANDROID_AND_FACTORY_SUMMARY_DISAGREE")
            results[case] = dict(argv=command, exitCode=code, log=name, logSha256=sha(process.stdout),
                                 readback=values, identity=expected)
        except (subprocess.SubprocessError, OSError, ValueError, KeyError) as error:
            if isinstance(error, subprocess.TimeoutExpired):
                (output/name).write_bytes(error.stdout or b"")
            failures[case] = dict(argv=command, exitCode=code, error=str(error))
        write_json(output/"b09-native-readbacks.json", dict(candidate, cases=results, failures=failures))
    require(not failures, "B09_NATIVE_FAILURE:" + ",".join(failures))
    return results


def factory_interval_upper(x, n):
    if x == n:
        return 1.0
    lo, hi = x/n, 1.0
    for _ in range(80):
        p = (lo + hi)/2
        cdf = sum(math.comb(n,k)*p**k*(1-p)**(n-k) for k in range(x+1))
        if cdf > 0.05:
            lo = p
        else:
            hi = p
    return hi


def verify_factory(get, source):
    """Recompute the full denominator and read the exact canonical Java ledger bytes of each trial."""
    # The installed B09 reader accepts the current protocol only. Older
    # captures are reopenable separately and cannot satisfy a current run.
    seen, seeds = set(), set()
    measurement = audit24.audit_reader(get, source, 0, seen, seeds)
    require(len(seen)==120 and len(seeds)==240, "B09_RANDOMIZATION_UNITS")
    require(not measurement["failed"], "B09_FACTORY_CANNOT_CERTIFY_FAULTED_RUN")
    result = reopen_legacy_or_current(get, source)
    require(result["protocolHash"]==measurement["experiment"]
            and result["originalTrials"]=={"trials/"+k:v for k,v in measurement["originals"].items()}
            and result["registeredPowerPassed"] is measurement["meetsPrimary"],
            "B09_FACTORY_ORIGINALS_MOVED")
    return result


def reopen_legacy_or_current(get, source):
    """Original archive arithmetic. Not independently sufficient for submission."""
    registration_raw = get("registration.json")
    registration = audit24.parse(registration_raw)
    summary = audit24.parse(get("summary.json"))
    protocol = registration["protocol"]
    protocol_hash = registration["protocolHash"]
    protocol_marker = b'"protocol":'
    require(registration_raw.count(protocol_marker)==1,"B09_FACTORY_PROTOCOL_LOCATOR")
    encoded = registration_raw.split(protocol_marker,1)[1].decode("utf-8")
    decoded, protocol_end = json.JSONDecoder().raw_decode(encoded)
    require(registration["sourceCommit"] == summary["sourceCommit"] == source
            and registration["scope"] == summary["scope"] == "ENGINEERING_ONLY_SYNTHETIC_FULL_FACTORY"
            and registration["productionWritable"] is False and registration["naturalQualityEligible"] is False
            and summary["realPermission"] is False and summary["naturalQuality"] == "NOT_PROVEN_SYNTHETIC_ONLY"
            and digest(protocol_hash) and sha(encoded[:protocol_end].encode())==protocol_hash and decoded==protocol
            and summary["protocolHash"] == protocol_hash and summary["protocol"] == protocol
            and tuple(protocol["arms"]) == ARMS and protocol["warmRows"] == 3000 and protocol["futureRows"] == 6000
            and protocol["generations"] == 3 and protocol["replicatesPerArm"] == 20,
            "B09_FACTORY_PROTOCOL")
    roster = [(arm, seed) for arm in ARMS for seed in range(710000, 710020)]
    trials = summary["trialResults"]
    require(summary["plannedTrials"] == summary["completedTrials"] == len(trials) == len(roster)
            and [(x["arm"],x["seed"]) for x in trials] == roster, "B09_FACTORY_COMPLETE_DENOMINATOR")
    references = {}
    for trial in trials:
        name = f'trials/{trial["arm"]}-{trial["seed"]}.json'
        raw = get(name)
        original = audit24.parse(raw)
        ledger = original.pop("candidateLedger")
        pattern = b'"candidateLedger":'
        require(raw.count(pattern) == 1, "B09_FACTORY_LEDGER_LOCATOR:" + name)
        text = raw.split(pattern,1)[1].decode("utf-8")
        value, end = json.JSONDecoder().raw_decode(text)
        require(value == ledger and sha(text[:end].encode()) == original["candidateLedgerSha256"]
                and original == trial and trial["sourceCommit"] == source and trial["protocolHash"] == protocol_hash
                and trial["namespace"] == "SYNTHETIC_FULL_FACTORY_R31"
                and trial["status"] in ("DETECTED","NOT_DETECTED","FAILED")
                and trial["realPermission"] is False and trial["naturalQualityEligible"] is False
                and trial["computeWallNanos"] > 0 and trial["candidates"] == len(ledger["policies"])
                and trial["searchEvents"] == len(ledger["events"]), "B09_FACTORY_TRIAL_CONTENT:" + name)
        require(ledger["events"] or trial["status"] == "FAILED", "B09_FACTORY_EMPTY_TRIAL:" + name)
        references[name] = sha(raw)
    null_trials = [t for t in trials if t["arm"] in NULL_ARMS]
    signal_trials = [t for t in trials if t["arm"] == "SIGNAL"]
    false_alarms = sum(t["status"] == "DETECTED" for t in null_trials)
    detections = sum(t["status"] == "DETECTED" for t in signal_trials)
    faults = sum(t["status"] == "FAILED" for t in trials)
    far = factory_interval_upper(false_alarms, len(null_trials))
    power = 1 - factory_interval_upper(len(signal_trials) - detections, len(signal_trials))
    qualifies = faults == 0 and far <= .15 and power >= .70
    require(summary["failedTrials"] == faults
            and math.isclose(summary["falseAlarmUpper95"],far,abs_tol=1e-12)
            and math.isclose(summary["signalPowerLower95"],power,abs_tol=1e-12)
            and summary["meetsRegisteredExperiment"] is qualifies, "B09_FACTORY_RECOMPUTED_CONFIDENCE")
    return dict(sourceCommit=source, protocolHash=protocol_hash, completedTrials=len(trials),
                nullTrials=len(null_trials), falseAlarms=false_alarms, signalTrials=len(signal_trials),
                signalDetections=detections, failedTrials=faults, falseAlarmUpper95=far,
                signalPowerLower95=power, registeredPowerPassed=qualifies,
                naturalQuality="NOT_PROVEN", originalTrials=references)


def verify_factory_archive(archive, source):
    with zipfile.ZipFile(archive) as z:
        names={"registration.json","summary.json"}
        names.update(f"trials/{arm}-{seed}.json" for arm in ARMS for seed in range(710000,710020))
        require(len(z.infolist())==len(names) and set(z.namelist())==names
                and all(0<item.file_size<=8*1024*1024 for item in z.infolist()),
                "B09_FACTORY_ARCHIVE_MEMBERSHIP")
        return verify_factory(z.read,source)


def run_factory(repo, output, max_steps):
    command = [str(repo/"tools/quality_experiment_r341"),str(output),str(max_steps)]
    with (output/"factory-execution.log").open("wb") as log:
        process = subprocess.run(command, cwd=repo, stdout=log, stderr=subprocess.STDOUT)
    write_json(output/"factory-execution.json",dict(argv=command,exitCode=process.returncode))
    require(process.returncode in (0,2),"B09_FACTORY_TRANSPORT_FAILED")
    source = subprocess.check_output(["git","-C",str(repo),"rev-parse","HEAD"],text=True).strip()
    result = verify_factory(lambda filename:(output/filename).read_bytes(),source)
    require((process.returncode == 0) == result["registeredPowerPassed"], "B09_FACTORY_TRANSPORT_CONCLUSION")
    write_json(output/"factory-readback.json",result)
    return result


def project_formal_originals(current, get, apk, run):
    candidate = dict(batch="B09", run=str(run), sourceCommit=current["sourceCommit"],
                     sourceTree=current["sourceTree"], apkSha256=apk)
    receipt = json.loads(get("b09-native-readbacks.json"))
    require(all(receipt[k]==v for k,v in candidate.items()) and not receipt["failures"]
            and set(receipt["cases"])==set(METHODS), "B09_NATIVE_ORIGINAL_SET")
    values, logs, executions = {}, {}, set()
    for case, method in METHODS.items():
        row = receipt["cases"][case]
        name = "b09-native-" + case + ".log"
        raw = get(name)
        expected = row["identity"]
        execution = expected["executionId"]
        command = row["argv"]
        context = json.loads(base64.urlsafe_b64decode(command[command.index("field173Context")+1]))
        selectors=[part for part in command if part.endswith(method)]
        require(row["log"]==name and row["logSha256"]==sha(raw) and row["exitCode"]==0
                and expected==context==dict(candidate,case=case,caseId="B09-"+case,executionId=execution)
                and re.fullmatch(r"[a-f0-9]{32}",execution) and execution not in executions
                and command[:2]==["adb","-s"] and re.fullmatch(r"emulator-\d+",command[2])
                and command[3:6]==["shell","am","instrument"] and len(selectors)==1
                and command[command.index("class")+1]==selectors[0],
                "B09_NATIVE_COMMAND_ORIGINAL:"+case)
        executions.add(execution)
        value = native_readback(raw,case,expected)
        require(value==row["readback"],"B09_NATIVE_REOPEN:"+case)
        values[case],logs[case]=value,row["logSha256"]

    incumbent,restart=values["incumbent-settlement"],values["incumbent-restart"]
    stop=json.loads(get("b09-incumbent-process-stop.json"))
    require(all(stop[k]==v for k,v in candidate.items()) and stop["exitCode"]==0
            and stop["argv"]==receipt["cases"]["incumbent-settlement"]["argv"][:3]+
            ["shell","am","force-stop","com.starcore.research.r13"]
            and stop["sha256"]==sha(get("b09-incumbent-process-stop.log"))
            and all(incumbent[k]==restart[k] for k in ("target","tradeId","terminalAt","settlement"))
            and incumbent["processId"]!=restart["processId"],"B09_PROCESS_RESTART_ORIGINAL")

    archive=get("b09-factory-originals.zip")
    transport=json.loads(get("b09-factory-device-transport.json"))
    summary=verify_factory_archive(io.BytesIO(archive),candidate["sourceCommit"])
    engine=json.loads(get("factory-execution.json"))
    with zipfile.ZipFile(io.BytesIO(archive)) as original:
        summary_hash=sha(original.read("summary.json"))
    factory=values["factory-registered"]
    registry=factory["registry"]
    require(summary==json.loads(get("factory-readback.json"))
            and len(engine["argv"])==3 and engine["argv"][0].endswith("/tools/quality_experiment_r341")
            and engine["argv"][2]=="10000" and engine["exitCode"]==(0 if summary["registeredPowerPassed"] else 2)
            and all(transport[k]==v for k,v in candidate.items()) and transport["exitCode"]==0
            and transport["archiveSha256"]==sha(archive) and factory["factorySummarySha256"]==summary_hash
            and registry["protocolHash"]==summary["protocolHash"]
            and registry["validationPassed"] is summary["registeredPowerPassed"]
            and all(registry[k]==summary[k] for k in
                    ("nullTrials","falseAlarms","signalTrials","signalDetections","failedTrials")),
            "B09_FACTORY_REOPEN_CURRENT_SIGNED_SOURCE")
    return {
        "field211-b09-mainline-settle-valid.json":dict(candidate, scope="ENGINEERING_PATH_VERIFIED",
            raw=values["raw-calibration"], qualified=values["qualified-calibration"],
            modern=values["modern-mainline"], incumbent=incumbent, nativeLogs=logs, naturalQuality="NOT_PROVEN"),
        "field211-b09-mainline-settle-reject.json":dict(candidate, clock=values["clock"],
            publisher=values["publisher-reject"], restart=restart, stoppedProcess=stop,
            exactRefusals={key:values["modern-mainline"][key] for key in
                           ("selectorDenied","modelDenied","outsideIssueRange","revokedAuthority","openedReplay")},
            nativeLogs=logs),
        "field211-b09-registry-valid.json":dict(candidate, original="b09-native-registry.log",
            sha256=logs["registry"], registration=values["registry"]["registered"]),
        "field211-b09-registry-errors.json":dict(candidate, original="b09-native-registry.log",
            sha256=logs["registry"], rejected=values["registry"]["rejected"]),
        "field211-b09-factory-valid.json":dict(candidate, archiveSha256=sha(archive), command=engine,
            measurements=summary, signedRegistry=registry, nativeLog=logs["factory-registered"]),
        "field211-b09-factory-reject.json":dict(candidate, rejected=factory["rejected"],
            archiveSha256=sha(archive), registeredPowerPassed=summary["registeredPowerPassed"],
            realPermission=False, naturalQuality="NOT_PROVEN", nativeLog=logs["factory-registered"]),
    }


def verify(current,get,apk,run):
    for name,expected in project_formal_originals(current,get,apk,run).items():
        require(json.loads(get(name))==expected,"B09_FORMAL_CARD:"+name)


if __name__ == "__main__":
    repo, out, steps = Path(sys.argv[1]).resolve(),Path(sys.argv[2]).resolve(),int(sys.argv[3])
    out.mkdir(parents=True,exist_ok=True)
    run_factory(repo,out,steps)
