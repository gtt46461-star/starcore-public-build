"""Run B05 on the exact signed installed Android candidate and verify the original readbacks."""
import base64
import hashlib
import importlib.util
import json
from pathlib import Path
import re
import subprocess
import uuid

CHECKPOINT = "R344B05CheckpointNativeTest#"
PIN = "strategyv2.R343TypedRuleDonorAndroidTest#"
METHODS = {
    "checkpoint": CHECKPOINT + "recoversOnlyTheExactCurrentCheckpointClosure",
    "audit-pages": "R343CheckpointAuditPagingInstrumentedTest#secondPinnedSnapshotVerifiesDeferredBodiesWithoutPromotingHistoricalBytes",
    "cold-lineage": PIN + "coldChildrenRequireTheExactOldStateAndTrainFromZero",
    "independent-train": CHECKPOINT + "independentTrainingUsesNewHistoryWhileTheOldCheckpointIsMissing",
    "pin": PIN + "exactPinReopensAndGenerationContinuesOnTheOriginalInput",
    "pin-refused": PIN + "fixedInputRefusalsRetainCursorAndDoNotPublish",
    "family-killed": CHECKPOINT + "stageFamilyProposalAndTerminateBeforeItRegisters",
    "family-resumed": CHECKPOINT + "resumeOriginalFamilyProposalAndRegisterOneTrainTask",
    "family-refused": CHECKPOINT + "refusesChangedProposalWithoutConsumingTheFamilyCursor",
    "epoch": CHECKPOINT + "lateCanonicalStartsANewEpochAndRefusesStalePreparation",
    "rolling": "strategyv2.R344LiveCacheInstrumentedTest#sourceRevisionAndPITIdentityControlRollingLiveReuse",
    "current": "R344B04RealtimeNativeTest#currentPreservesOriginalAndSettlesOnce",
    "fetch-writer": "R344B04RealtimeNativeTest#fetchWriterReopensOriginalBodyAndRejectsReplacement",
}
INHERITED_REALTIME = ("rolling", "current", "fetch-writer")


def log(case):
    return f"b05-native-{case}.log"


FORMAL = {
    "R344-025": ("b05-checkpoint-valid.json", "b05-checkpoint-reject.json", ("checkpoint", "audit-pages", "cold-lineage", "independent-train")),
    "R344-026": ("b05-fixed-input-valid.json", "b05-fixed-input-reject.json", ("pin", "pin-refused")),
    "R344-027": ("b05-projection-reuse-valid.json", "b05-projection-reuse-reject.json", ("pin", "pin-refused")),
    "R344-028": ("field211-b05-family-resume-valid.json", "field211-b05-family-resume-reject.json",
                 ("family-killed", "family-resumed", "family-refused", "cold-lineage")),
    "R344-029": ("b05-continuous-epoch-valid.json", "b05-continuous-epoch-reject.json", ("epoch",)),
}
REFS = {card: (positive, negative, "b05-native.json", *(log(case) for case in cases))
        for card, (positive, negative, cases) in FORMAL.items()}


def digest(raw):
    return hashlib.sha256(raw).hexdigest()


def require(condition, code):
    if not condition:
        raise ValueError("R344_B05_" + code)


def context(current, apk, run):
    return {"sourceCommit": current["sourceCommit"], "sourceTree": current["sourceTree"],
            "apkSha256": apk, "run": str(run), "batch": "B05"}


def adjacent(name):
    spec = importlib.util.spec_from_file_location("r344_" + name, Path(__file__).with_name(name + ".py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def original(raw, case, identity):
    if case in INHERITED_REALTIME:
        return adjacent("b04_realtime_cases").read_native(raw, case, identity,
                adjacent("b01_report_cases").verify_native_log, adjacent("b03_scheduler_cases").case_readback)
    if case == "family-killed":
        require(re.search(rb"Process crashed|process died", raw, re.IGNORECASE)
                and b"SIGKILL returned" not in raw and b"FAILURES!!!" not in raw, "REAL_PROCESS_DEATH")
    else:
        adjacent("b01_report_cases").verify_native_log(raw)
    readback = adjacent("b03_scheduler_cases").case_readback(raw, case, identity)
    scope = readback["dataScope"]
    require(scope["databaseIdentity"] and scope["target"] is None and scope["notApplicableReason"], "NATIVE_SCOPE_" + case)
    return {"scope": scope, "readback": readback["readback"]}


def run_device(serial, build, output):
    from b01_report_cases import instrument_command
    from b03_scheduler_cases import disposable
    disposable(serial)
    require(build["fieldRepair211"]["repairBatch"] == "B05", "APP_BATCH_BINDING")
    identity = context(build, build["apkSha256"], build["ciRun"])
    cases, failures = {}, {}
    family_scope = "R344-b05-family-" + uuid.uuid4().hex
    for case, method in METHODS.items():
        scope = family_scope if case in ("family-killed", "family-resumed") else "R344-b05-" + uuid.uuid4().hex
        argv = instrument_command(serial, method, scope)
        argv[-1:-1] = ["-e", "field173Context", base64.urlsafe_b64encode(json.dumps(dict(identity, case=case)).encode()).decode()]
        path = output / log(case)
        try:
            result = subprocess.run(argv, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=640)
            path.write_bytes(result.stdout)
            if case != "family-killed":
                result.check_returncode()
            cases[case] = dict(original(result.stdout, case, identity), argv=argv,
                               exitCode=result.returncode, sha256=digest(result.stdout))
        except subprocess.TimeoutExpired as timeout:
            path.write_bytes(timeout.output or b"")
            failures[case] = {"argv": argv, "timeoutSeconds": timeout.timeout, "sha256": digest(path.read_bytes())}
        except (KeyError, RuntimeError, ValueError, subprocess.CalledProcessError) as error:
            failures[case] = {"argv": argv, "error": str(error), "sha256": digest(path.read_bytes())}
    (output / "b05-native.json").write_text(json.dumps(dict(identity, cases=cases, failures=failures), sort_keys=True, indent=2) + "\n")
    return failures


def project_formal_originals(current, get, apk, run):
    identity = context(current, apk, run)
    receipt = json.loads(get("b05-native.json"))
    rows = receipt["cases"]
    require(all(receipt[key] == value for key, value in identity.items()) and set(rows) == set(METHODS)
            and not receipt["failures"], "ORIGINAL_CANDIDATE")
    for case, saved in rows.items():
        raw = get(log(case))
        readback = original(raw, case, identity)
        argv = saved["argv"]
        require(saved["sha256"] == digest(raw) and all(saved[key] == value for key, value in readback.items())
                and type(saved["exitCode"]) is int and (case == "family-killed" or saved["exitCode"] == 0)
                and argv[:2] == ["adb", "-s"] and argv[3:6] == ["shell", "am", "instrument"]
                and "com.ethk3.novaonepro." + METHODS[case] in argv, "ORIGINAL_COMMAND_AND_READBACK_" + case)

    def read(case, key):
        return rows[case]["readback"][key]

    result = {}

    def record(card, valid, rejected):
        positive, negative, cases = FORMAL[card]
        for name, value in ((positive, valid), (negative, rejected)):
            result[name] = dict(identity, card=card, result=value,
                                originals={log(case): rows[case]["sha256"] for case in cases})

    recovery = read("checkpoint", "checkpoint")
    require(recovery["children"] == recovery["restoredChildCount"] > recovery["firstPage"] == 16
            and recovery["originalSha256"] == recovery["restoredSha256"] and recovery["verifiedReceipts"] == 1
            and recovery["rootState"] == "BYTES_RESTORED_NOT_MODEL_ACCEPTED", "CHECKPOINT_EXACT_READBACK")
    require("NO_EXACT_BYTES" in recovery["absentReason"] and "EXACT_OLD_HASH_MISMATCH" in recovery["wrongRootReason"]
            and "CURRENT_CLOSURE_INVALID" in recovery["currentClosureReason"], "CHECKPOINT_NEGATIVES")
    audit = json.loads(read("audit-pages", "secondAuditOriginal").splitlines()[-1])["summary"]
    require(audit["verifiedObjects"] == 2 and audit["missingObjects"] == 1 and not audit["sourceClosureVerified"]
            and not audit["gcOrModelUseAuthorized"], "HISTORICAL_AUDIT_IS_NOT_CURRENT")
    cold = read("cold-lineage", "cold")
    require(cold["parent"] != cold["child"] and cold["validReceipts"] == 1 and cold["newCursor"] == cold["duplicates"] == 0
            and all(re.fullmatch("[a-f0-9]{64}", cold[key]) for key in ("oldStateSha256", "continuedStateSha256"))
            and "R34_COLD_PARENT_ORIGINAL_STATE_HASH_MISMATCH" in cold["wrong"] and "FileNotFoundException" in cold["missing"],
            "EXACT_COLD_LINEAGE_AND_CONTINUOUS_STATE")
    training = read("independent-train", "independentTrain")
    require(training["state"] == "COMPLETED" and training["trainRows"] > 0 and training["futureN"] == training["real"] == 0
            and all(re.fullmatch("[a-f0-9]{64}", training[key]) for key in ("task", "input", "artifact", "model", "receipt")),
            "INDEPENDENT_TRAIN_MODEL_AND_RECEIPT")
    record("R344-025", {"checkpoint": recovery, "continuation": cold["continuedStateSha256"], "independentTrain": training},
           {key: recovery[key] for key in ("absentReason", "wrongRootReason", "currentClosureReason")})

    pin, refused = read("pin", "pin"), read("pin-refused", "refused")
    require(pin["dataset"] == pin["recoveredDataset"] == pin["generationDataset"]
            and pin["pinRecordedAt"] == pin["projectionRecordedAt"] and pin["firstRecoveryWrites"] == 1
            and pin["exactRepeatWrites"] == 0 and pin["nonmatchingWrites"] >= 1 and all(pin[k] > 0 for k in
            ("generations", "policies", "replays", "lineage")) and re.fullmatch("[a-f0-9]{64}", pin["snapshotHash"]), "PIN_CONSUMPTION")
    require(refused["initialCursorHash"] == refused["finalCursorHash"] and refused["projectedWrites"] == 0
            and refused["missing"] == "PIN_NOT_FOUND" and refused["changedRevision"] == "SOURCE_INVALIDATED"
            and re.fullmatch("[a-f0-9]{64}", refused["withheldPinRun"])
            and int(refused["preservedSourceFence"]) >= 0
            and "R26_STALE_FENCE_OR_LEASE_OR_SESSION" in refused["staleFence"]
            and "PIN_PAYLOAD_HASH_OR_BOUNDS" in refused["corrupt"], "TYPED_INPUT_REFUSALS")
    record("R344-026", pin, refused)
    record("R344-027", {key: pin[key] for key in ("dataset", "pinRecordedAt", "projectionRecordedAt",
                                                 "firstRecoveryWrites", "exactRepeatWrites", "nonmatchingWrites")}, refused)

    staged, registered, train = read("family-killed", "proposed"), read("family-resumed", "registered"), read("family-resumed", "train")
    require(rows["family-killed"]["scope"]["databaseIdentity"] == rows["family-resumed"]["scope"]["databaseIdentity"]
            and staged["pid"] != registered["pid"] and staged["state"] == "PROPOSED" and registered["state"] == "REGISTERED"
            and all(staged[key] == registered[key] for key in ("candidateId", "astHash", "astBodyHash", "sourceHash", "selectionBoundary", "actionId"))
            and train["state"] == "PENDING" and train["parent"] == "" and train["futureN"] == train["realAuthority"] == 0
            and all(re.fullmatch("[a-f0-9]{64}", train[key]) for key in ("task", "inputHash")), "EXACT_FAMILY_RESUME")
    rejected = read("family-refused", "rejected")
    require(rejected["reason"] == "HELD:FREQUENCY:WAIT_PROPOSED_ORIGINAL_IDENTITY" and rejected["oldHash"] != rejected["wrongHash"]
            and rejected["heldTeacher"].startswith("WAIT_FROZEN_TEACHER") and rejected["trainRows"] == rejected["nextVariant"] == 0,
            "CHANGED_FAMILY_ORIGINAL")
    record("R344-028", {"before": staged, "after": registered, "train": train, "cold": cold}, rejected)

    epochs = read("epoch", "epochs")
    require(len({epochs[key] for key in ("old", "suffix", "late")}) == 3 and epochs["actualSupport"] == 6
            and epochs["storedAvailableAt"] >= epochs["lateArrival"] > 0 and epochs["sourcePeriod"] == ["202611250001", "202611250006"]
            and epochs["gap"].endswith(":EXPECTED=202611250003") and "LONG_PREDECESSOR_CAS" in epochs["sourceTokenRefusal"], "SOURCE_EPOCH_AND_FENCE")
    record("R344-029", epochs, {key: epochs[key] for key in ("gap", "sourceTokenRefusal")})
    result["b05-b04-signed-regression.json"] = dict(identity, cases={case: rows[case] for case in INHERITED_REALTIME})
    return result


def verify(current, get, apk, run):
    for filename, expected in project_formal_originals(current, get, apk, run).items():
        require(json.loads(get(filename)) == expected, "PROJECTED_ORIGINAL_DIFFERS_" + filename)
