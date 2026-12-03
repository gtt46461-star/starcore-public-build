"""Reopen the exact historical TRAIN input and verify signed B06 device originals."""

import base64
import gzip
import hashlib
import importlib.util
from io import BytesIO
import json
import os
from pathlib import Path
import re
import struct
import subprocess
import sys
import uuid
from zipfile import ZipFile

RULE_TASK = "678d059b7207c6f2ec712c0cdd906dbc201357a61632236b8019af0c67ce740f"
RULE_INPUT = "129c749b58ccfe9884070607d83b7ec51e2f742481495c0d24d2050c7b012f01"
REPORT_211 = "e0e3ffdb5a58a33175d6ee305d788bfaea3bd6186495c1828a0e1edddb6112b0"
REPORT_220 = "adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf"
RULE_BYTES = 105547
TEST_CLASS = "r952.R344B06TrainingNativeTest#"
METHODS = {
    "kernels": "originalKernelsRecoverIdenticalNumericalStatesAndValidation",
    "owner": "runtimeOwnerTrainsAndFreezesIndependentFamilies",
    "expert": "expertTrainsFromExactFrozenTeacherContexts",
    "lineage-refusals": "changingInputProtocolOrFenceCannotPublishTraining",
    "kill-before": "stageAndKillInsideOriginalFeatureTransaction",
    "kill-after": "reopenRollbackCommitAndKillAfterFeaturePage",
    "restart": "resumeTheCommittedFeaturePageAndFinishOriginalModel",
    "continuous": "finishTheSameFrozenInputWithoutInterruption",
    "rule": "originalRuleRejectsMissingAndCorruptBytesThenTrainsOneExactSuccessor",
    "archived-successors": "originalPendingSuccessorsClaimAndProduceTheirOwnDevelopmentReceipts",
}
DEATH_CASES = {"kill-before", "kill-after"}
FORMAL = {
    "R344-030": ("b06-exact-rule-valid.json", "b06-exact-rule-reject.json", ("rule",)),
    "R344-031": ("field211-b06-train-lineage-valid.json", "field211-b06-train-lineage-reject.json",
                 ("kernels", "owner", "expert", "lineage-refusals", "kill-before", "kill-after", "restart", "continuous", "rule", "archived-successors")),
}


def digest(body):
    return hashlib.sha256(body).hexdigest()


def require(condition, reason):
    if not condition:
        raise ValueError("R344_B06_" + reason)


def log(case):
    return f"b06-native-{case}.log"


REFS = {card: (positive, negative, "b06-native.json", "b06-historical-input.json", *(log(case) for case in cases))
        for card, (positive, negative, cases) in FORMAL.items()}
REFS["R344-031"] += ("b06-historical-successors.json",)


def diagnostic(path, expected):
    raw = path.read_bytes()
    require(digest(raw) == expected, "ARCHIVE_SHA256")
    with ZipFile(BytesIO(raw)) as archive:
        member, = (entry for entry in archive.namelist() if entry.endswith("/STARCORE_FULL_REPORT.zip"))
        nested = archive.read(member)
    with ZipFile(BytesIO(nested)) as report:
        original = report.read("DIAGNOSTIC_SCOPE.json")
        state = report.read("FILE_STATE.jsonl") if "FILE_STATE.jsonl" in report.namelist() else b""
    scope = json.loads(original)
    return ({table["table"]: table["rows"] for table in scope["recentEvidence"]},
            {"archive": expected, "nested": digest(nested), "scope": digest(original)}, state)


def exact_row(tables, table, column, value):
    rows = [row for row in tables[table] if row[column] == value]
    require(len(rows) == 1, "ORIGINAL_ROW_" + table)
    return rows[0]


def encode_original_input(old_draws, new_draws, registry, header):
    selected = sorted([draw for draw in old_draws if draw["dirty"] == "0"
                       and registry["first_issue"] <= draw["issue"] <= registry["last_issue"]],
                      key=lambda draw: draw["issue"])
    recent = {draw["issue"]: draw for draw in new_draws if draw["dirty"] == "0"}
    compared = 0
    prior_time = 0
    body = bytearray(b"SCDEV1" + struct.pack(">HI", 1, len(header)) + header + struct.pack(">I", len(selected)))
    for draw in selected:
        issue = draw["issue"].encode("ascii")
        opened = int(draw["open_time"])
        fields = tuple(f"n{position}" for position in range(1, 11))
        numbers = [int(draw[field]) for field in fields]
        require(sorted(numbers) == list(range(1, 11)) and opened > prior_time, "ORIGINAL_DRAW_CHRONOLOGY")
        prior_time = opened
        if draw["issue"] in recent:
            require(all(recent[draw["issue"]][key] == draw[key] for key in ("open_time", *fields)),
                    "ARCHIVED_DRAW_DISAGREEMENT")
            compared += 1
        record = bytes([len(issue)]) + issue + struct.pack(">q", opened) + bytes(numbers)
        body.extend(record + hashlib.sha256(b"SCDRAW1" + record).digest())
    body.extend(hashlib.sha256(body).digest())
    require(len(selected) == int(registry["row_count"]) and len(body) == int(registry["byte_count"])
            and digest(body) == registry["input_hash"], "EXACT_ORIGINAL_SCDEV_REQUIRED")
    return body, len(selected), compared


def reopen_rule(report211, report220):
    """Reproduce the published SCDEV codec and accept only the original byte identity."""
    old, old_info, _ = diagnostic(report211, REPORT_211)
    new, new_info, states = diagnostic(report220, REPORT_220)
    task = exact_row(new, "v57_research_task_r967", "task_id", RULE_TASK)
    candidate = exact_row(new, "r952_candidate", "candidate_id", task["candidate_id"])
    protocol = exact_row(new, "research_training_protocol_v2", "protocol_hash", task["stream_seq"])
    registry = exact_row(new, "research_training_input_v2", "input_hash", RULE_INPUT)
    action = exact_row(new, "research_action_v2", "action_id", task["authority_ref"])
    cursor = exact_row(new, "research_training_feature_cursor_cp12", "task_id", RULE_TASK)
    require(digest(protocol["protocol_json"].encode()) == task["stream_seq"] and
            digest(candidate["ast"].encode()) == candidate["structural_hash"], "ORIGINAL_PROTOCOL_OR_AST")
    require(task["input_hash"] == RULE_INPUT == protocol["input_hash"] and task["status"] == "FAILED_TERMINAL"
            and task["last_error"] == action["last_error"] and action["state"] == "REJECTED"
            and candidate["state"] == "QUARANTINED" and candidate["future_n"] == candidate["may_create_real"] == "0",
            "ORIGINAL_RULE_STATE")
    header = json.loads(protocol["protocol_json"])["header"].encode()
    require(digest(header) == registry["schema_hash"], "ORIGINAL_HEADER")
    body, original_rows, compared = encode_original_input(old["draws"], new["draws"], registry, header)
    require(original_rows == 1671 and compared == 1664 and len(body) == RULE_BYTES, "EXACT_RULE_ARCHIVE_SCOPE")
    # Original current-history anchor is independently supplied by the original report
    # so the real recovery owner can refuse an old target and choose a newer one.
    anchor, = [draw for draw in new["draws"] if draw["issue"] == task["target_issue"] and draw["dirty"] == "0"]
    canonical = exact_row(new, "v57_draw_canonical_r811", "target_issue", anchor["issue"])
    require(canonical["status"] == "CONFIRMED_CANONICAL_DRAW" and
            canonical["canonical_draw_hash"] == anchor["draw_hash_v2"], "ORIGINAL_TARGET_ANCHOR")
    _, later_anchor = sorted((draw for draw in new["draws"] if draw["dirty"] == "0" and draw["issue"] >= anchor["issue"]),
                             key=lambda draw: draw["issue"])[:2]
    later_canonical = exact_row(new, "v57_draw_canonical_r811", "target_issue", later_anchor["issue"])
    require(later_canonical["status"] == "CONFIRMED_CANONICAL_DRAW"
            and later_canonical["canonical_draw_hash"] == later_anchor["draw_hash_v2"], "LATER_ORIGINAL_AUTHORITY")
    with_bytes = {"task": task, "candidate": candidate, "protocol": protocol, "registry": registry,
                  "action": action, "cursor": cursor, "anchor": anchor, "laterAnchor": later_anchor,
                  "file": base64.standard_b64encode(body).decode("ascii")}
    file_state, = (json.loads(line) for line in states.splitlines() if RULE_INPUT.encode() in line)
    provenance = {"task": RULE_TASK, "input": RULE_INPUT, "bytes": RULE_BYTES, "rows": original_rows,
                  "overlappingRows": compared, "olderOnlyRows": original_rows - compared,
                  "report211": old_info, "report220": new_info, "fileState": file_state,
                  "oldCursor": task["cursor"], "oldGeneration": int(task["generation"]),
                  "candidate": task["candidate_id"], "protocol": task["stream_seq"], "action": task["authority_ref"],
                  "findingRawRowIncluded": False, "fieldPhoneFileReadAgain": False}
    return with_bytes, provenance


def reopen_pending_successors(report211, report220):
    old, old_info, _ = diagnostic(report211, REPORT_211)
    new, new_info, _ = diagnostic(report220, REPORT_220)
    fixtures, observations = [], {}
    original_receipts = new["research_training_recovery_r343"]
    require(len(original_receipts) == 2, "ORIGINAL_PENDING_SUCCESSOR_COUNT")
    cursors = {row["task_id"]: row for row in new["research_training_feature_cursor_cp12"]}
    candidate_anchors = {row["issue"]: row for row in new["draws"] if row["dirty"] == "0"}
    for recovery in sorted(original_receipts, key=lambda row: row["created_at"]):
        task = exact_row(new, "v57_research_task_r967", "task_id", recovery["successor_task_id"])
        failed = exact_row(new, "v57_research_task_r967", "task_id", recovery["failed_task_id"])
        candidate = exact_row(new, "r952_candidate", "candidate_id", recovery["candidate_id"])
        protocol = exact_row(new, "research_training_protocol_v2", "protocol_hash", recovery["protocol_hash"])
        registry = exact_row(new, "research_training_input_v2", "input_hash", recovery["input_hash"])
        action = exact_row(new, "research_action_v2", "action_id", recovery["action_id"])
        require(digest(recovery["receipt_json"].encode()) == recovery["receipt_hash"]
                and digest(protocol["protocol_json"].encode()) == recovery["protocol_hash"]
                and digest(candidate["ast"].encode()) == recovery["ast_hash"]
                and task["status"] == "PENDING" and task["attempt_count"] == "0" and not task["cursor"]
                and failed["status"] == "FAILED_TERMINAL" and candidate["state"] == "NURSERY"
                and action["state"] == "WAIT_FUTURE", "ORIGINAL_PENDING_SUCCESSOR_METADATA")
        header = json.loads(protocol["protocol_json"])["header"].encode()
        require(digest(header) == registry["schema_hash"], "ORIGINAL_PENDING_SUCCESSOR_HEADER")
        body, rows, overlap = encode_original_input(old["draws"], new["draws"], registry, header)
        observations[task["task_id"]] = {"oldTask": failed["task_id"], "oldCursor": failed["cursor"],
            "input": task["input_hash"], "protocol": task["stream_seq"], "bytes": len(body), "rows": rows,
            "overlappingRows": overlap, "recoveryReceipt": recovery["receipt_hash"]}
        fixtures.append({"task": failed, "candidate": candidate, "protocol": protocol, "registry": registry,
            "action": action, "cursor": cursors.get(failed["task_id"]), "successor": task, "recovery": recovery,
            "file": base64.standard_b64encode(body).decode("ascii")})
    clock_anchor = max(fixture["successor"]["target_issue"] for fixture in fixtures)
    require(clock_anchor in candidate_anchors, "ORIGINAL_CURRENT_ANCHOR")
    anchor = candidate_anchors[clock_anchor]
    canonical = exact_row(new, "v57_draw_canonical_r811", "target_issue", anchor["issue"])
    require(canonical["status"] == "CONFIRMED_CANONICAL_DRAW"
            and canonical["canonical_draw_hash"] == anchor["draw_hash_v2"], "ORIGINAL_CURRENT_ANCHOR_BYTES")
    return {"originals": fixtures, "anchor": anchor}, {"cases": observations, "report211": old_info, "report220": new_info}


def context(build):
    return {"sourceCommit": build["sourceCommit"], "sourceTree": build["sourceTree"],
            "apkSha256": build["apkSha256"], "run": str(build["ciRun"]), "batch": "B06"}


def stage_rule(serial, scope, identity, payload, output, prefix):
    from b01_report_cases import instrument_command, verify_native_log
    # Limit each shell argument. The target app stages only in the routed test
    # directory. The production recovery opens the reassembled SHA-pinned file.
    compressed = gzip.compress(json.dumps(payload, sort_keys=True, separators=(",", ":")).encode(), mtime=0)
    chunks = [compressed[offset:offset + 18000] for offset in range(0, len(compressed), 18000)]
    results = []
    for index, chunk in enumerate(chunks):
        argv = instrument_command(serial, TEST_CLASS + "stageExactRuleArchiveChunk", scope)
        case = f"{prefix}-input-{index}"
        call = base64.urlsafe_b64encode(json.dumps(dict(identity, case=case)).encode()).decode()
        argv[-1:-1] = ["-e", "field173Context", call, "-e", "b06ChunkIndex", str(index),
                       "-e", "b06ChunkCount", str(len(chunks)), "-e", "b06Chunk", base64.urlsafe_b64encode(chunk).decode()]
        result = subprocess.run(argv, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=120)
        output.joinpath(log(case)).write_bytes(result.stdout)
        result.check_returncode()
        verify_native_log(result.stdout)
        results.append({"case": case, "exitCode": result.returncode, "chunkSha256": digest(chunk),
                        "logSha256": digest(result.stdout), "chunkBytes": len(chunk)})
    return results


def adjacent(name):
    spec = importlib.util.spec_from_file_location("r344_" + name, Path(__file__).with_name(name + ".py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def read_case(raw, case, identity):
    report_cases = adjacent("b01_report_cases")
    scheduler_cases = adjacent("b03_scheduler_cases")
    if case in DEATH_CASES:
        require(re.search(rb"Process crashed|process died", raw, re.IGNORECASE)
                and b"SIGKILL returned" not in raw and b"FAILURES!!!" not in raw, "EXPECTED_DEATH_" + case)
    else:
        report_cases.verify_native_log(raw)
    readback = scheduler_cases.case_readback(raw, case, identity)
    if case == "kill-before":
        readback["readback"]["transaction"] = scheduler_cases.status(raw, "r344B06FeatureTransaction")
    require(readback["dataScope"]["databaseIdentity"] and readback["dataScope"]["target"] is None,
            "SCOPED_DEVICE_EVIDENCE_" + case)
    return {"scope": readback["dataScope"], "readback": readback["readback"]}


def run_device(serial, build, output):
    from b01_report_cases import instrument_command
    from b03_scheduler_cases import disposable
    disposable(serial)
    require(build["fieldRepair211"]["repairBatch"] == "B06", "BUILD_BATCH")
    identity = context(build)
    cases, failures = {}, {}
    recover_scope = "R344-b06-restart-" + uuid.uuid4().hex
    for case, method in METHODS.items():
        scope = recover_scope if case in DEATH_CASES or case == "restart" else "R344-b06-" + uuid.uuid4().hex
        argv = instrument_command(serial, TEST_CLASS + method, scope)
        argv[-1:-1] = ["-e", "field173Context",
                       base64.urlsafe_b64encode(json.dumps(dict(identity, case=case)).encode()).decode()]
        path = output / log(case)
        print(f"R344_B06_DEVICE_START {case}", flush=True)
        try:
            if case == "rule":
                new = output / "b06-restored-original-220.zip"
                subprocess.run([sys.executable, "-B", str(Path(os.environ["R344_PLAN"]) / "tools/restore_report.py"),
                                "--output", str(new)], check=True, stdout=subprocess.PIPE)
                old = Path(os.environ["STARCORE_FIELD211_PLAN_ROOT"]) / "evidence/ORIGINAL_DIAGNOSTIC_211.zip"
                payload, historical = reopen_rule(old, new)
                new.unlink()
                historical["signedDeviceTransfer"] = stage_rule(serial, scope, identity, payload, output, "rule")
                output.joinpath("b06-historical-input.json").write_text(json.dumps(historical, indent=2) + "\n")
            if case == "archived-successors":
                new = output / "b06-restored-original-220.zip"
                subprocess.run([sys.executable, "-B", str(Path(os.environ["R344_PLAN"]) / "tools/restore_report.py"),
                                "--output", str(new)], check=True, stdout=subprocess.PIPE)
                old = Path(os.environ["STARCORE_FIELD211_PLAN_ROOT"]) / "evidence/ORIGINAL_DIAGNOSTIC_211.zip"
                payload, historical = reopen_pending_successors(old, new)
                new.unlink()
                historical["testTransfer"] = stage_rule(serial, scope, identity, payload, output, "successors")
                output.joinpath("b06-historical-successors.json").write_text(json.dumps(historical, indent=2) + "\n")
            result = subprocess.run(argv, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout={"owner": 3900, "expert": 950, "archived-successors": 950}.get(case, 530))
            path.write_bytes(result.stdout)
            if case not in DEATH_CASES:
                result.check_returncode()
            cases[case] = dict(read_case(result.stdout, case, identity), argv=argv,
                               exitCode=result.returncode, logSha256=digest(result.stdout))
        except (ValueError, KeyError, OSError, subprocess.SubprocessError) as problem:
            if isinstance(problem, subprocess.TimeoutExpired):
                path.write_bytes(problem.stdout or b"")
            failures[case] = str(problem)
        print(f"R344_B06_DEVICE_RESULT {case} {failures.get(case, 'PASSED_NATIVE_READBACK')}", flush=True)
    output.joinpath("b06-native.json").write_text(json.dumps(dict(identity, cases=cases, failures=failures), indent=2) + "\n")
    return failures


def run_predecessor_regression(serial, build, output):
    from b01_report_cases import instrument_command
    checkpoint = adjacent("b05_checkpoint_cases")
    identity = context(build)
    cases, failures = {}, {}
    pair = "R344-b06-b05-" + uuid.uuid4().hex
    for case, method in checkpoint.METHODS.items():
        scope = pair if case in ("family-killed", "family-resumed") else "R344-b06-inherited-" + uuid.uuid4().hex
        argv = instrument_command(serial, method, scope)
        argv[-1:-1] = ["-e", "field173Context",
                      base64.urlsafe_b64encode(json.dumps(dict(identity, case=case)).encode()).decode()]
        name = "b06-inherited-" + checkpoint.log(case)
        path = output / name
        try:
            result = subprocess.run(argv, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=640)
            path.write_bytes(result.stdout)
            if case != "family-killed":
                result.check_returncode()
            cases[case] = dict(checkpoint.original(result.stdout, case, identity), argv=argv, original=name,
                               logSha256=digest(result.stdout), exitCode=result.returncode)
        except (ValueError, KeyError, OSError, subprocess.SubprocessError) as problem:
            if isinstance(problem, subprocess.TimeoutExpired):
                path.write_bytes(problem.stdout or b"")
            failures[case] = str(problem)
    output.joinpath("b06-b05-signed-regression.json").write_text(
        json.dumps(dict(identity, cases=cases, failures=failures), indent=2) + "\n")
    return {"inherited:" + case: reason for case, reason in failures.items()}


def verify_predecessor(current, get, apk, run):
    checkpoint = adjacent("b05_checkpoint_cases")
    identity = context(dict(current, apkSha256=apk, ciRun=run))
    native = json.loads(get("b06-b05-signed-regression.json"))
    require(all(native[k] == v for k, v in identity.items()) and not native["failures"]
            and set(native["cases"]) == set(checkpoint.METHODS), "INHERITED_B05_ACTUAL_RUNS")
    cases = native["cases"]
    for case, sample in cases.items():
        filename = "b06-inherited-" + checkpoint.log(case)
        raw = get(filename)
        reopened = checkpoint.original(raw, case, identity)
        require(sample["original"] == filename and sample["logSha256"] == digest(raw)
                and (case == "family-killed" or sample["exitCode"] == 0)
                and "com.ethk3.novaonepro." + checkpoint.METHODS[case] in sample["argv"]
                and all(sample[k] == v for k, v in reopened.items()), "INHERITED_B05_" + case)


def project_formal_originals(current, get, apk, run):
    identity = context(dict(current, apkSha256=apk, ciRun=run))
    native = json.loads(get("b06-native.json"))
    historical = json.loads(get("b06-historical-input.json"))
    require(all(native[name] == value for name, value in identity.items())
            and not native["failures"] and set(native["cases"]) == set(METHODS), "ORIGINAL_TEST_SET")
    samples = native["cases"]
    for case, sample in samples.items():
        raw = get(log(case))
        recovered = read_case(raw, case, identity)
        require(digest(raw) == sample["logSha256"] and all(sample[k] == v for k, v in recovered.items())
                and type(sample["exitCode"]) is int and (case in DEATH_CASES or sample["exitCode"] == 0)
                and sample["argv"][3:6] == ["shell", "am", "instrument"]
                and "com.ethk3.novaonepro." + TEST_CLASS + METHODS[case] in sample["argv"],
                "NATIVE_COMMAND_PROVENANCE_" + case)

    def read(case, key):
        return samples[case]["readback"][key]

    def valid_model(model):
        require(all(re.fullmatch("[a-f0-9]{64}", model[key]) for key in
                    ("task", "input", "protocol", "artifact", "model", "receipt", "validation", "weights", "tape"))
                and model["trainingKind"] == "DEVELOPMENT_AST3"
                and model["attempts"] > 0 and 300 <= model["trainRows"] <= 1200
                and model["freezeTarget"] > model["trainedUntil"], "MODEL_RECEIPT_PIT")
        require(model["optimizerSteps"] == 0 if model["kind"] in ("FIXED_GRAPH", "HISTOGRAM_TREE")
                else model["optimizerSteps"] > 0, "KERNEL_ACTUAL_OPTIMIZER")

    kernels = read("kernels", "numericalCheckpointParity")
    expected = {"FREQUENCY": "FIXED_GRAPH", "LINEAR": "SOFTMAX_LINEAR", "LOGISTIC": "OVR_LOGISTIC",
                "TREE": "HISTOGRAM_TREE", "NEURAL": "MLP_D32_16_10", "EXPERT": "EXPERT_HEDGE"}
    require(set(kernels) == set(expected.values()), "ALL_SIX_ACTUAL_NUMERICAL_KERNELS")
    for kind, kernel in kernels.items():
        require(re.fullmatch("[a-f0-9]{64}", kernel["model"]) and re.fullmatch("[a-f0-9]{64}", kernel["tape"])
                and (kernel["optimizerSteps"] == 0 if kind in ("FIXED_GRAPH", "HISTOGRAM_TREE")
                     else kernel["optimizerSteps"] > 0)
                and (kind != "HISTOGRAM_TREE" or kernel["treeNodes"] > 1), "NUMERICAL_MODEL_AND_TAPE_" + kind)
    for case in ("owner", "archived-successors"):
        schema = read(case, "claimObserverSchema")
        require(re.fullmatch("[0-9a-f]{64}", schema["before"]) and schema["before"] == schema["after"],
                "UNCHANGED_CRITICAL_SCHEMA_" + case)
    owner = read("owner", "trainOwner")
    resource_window = read("owner", "ownerResourceWindow")
    schema_prep = read("owner", "legacySchemaPreparation")
    require(schema_prep["step"] == "LEGACY_MAIN_CHAIN_R31_V1" and schema_prep["status"] == "COMPLETED"
            and schema_prep["domain"] and schema_prep["revision"] > 0 and schema_prep["elapsedMs"] >= 0
            and re.fullmatch("[0-9a-f]{64}", schema_prep["schemaHash"]), "LEGACY_SCHEMA_ORIGINAL_READBACK")
    for field in ("faultRows", "writerReceiptRows"):
        count = schema_prep.get(field)
        require(type(count) is int and count >= 0, "RUNTIME_BASE_SCHEMA_READBACK_" + field)
    release_ms = resource_window["competingPoolReleasedAtMs"]
    pressure = resource_window["pressureAtRelease"]
    require(resource_window["entry"] == "RuntimeCoordinatorR26" and resource_window["runtimeRemainedActive"]
            and resource_window["durationMs"] > 0 and (release_ms == -1 or
            (120_000 <= pressure["elapsedMs"] <= release_ms <= resource_window["durationMs"]
             and pressure["poolBefore"] != "TERMINATED" and pressure["poolAfter"] == "TERMINATED"
             and isinstance(pressure["writer"]["researchDeferred"], bool))), "MEASURED_OWNER_RESOURCE_WINDOW")
    require({family: result["kind"] for family, result in owner["models"].items()} ==
            {family: kind for family, kind in expected.items() if family != "EXPERT"}
            and owner["real"] == owner["certificate"] == 0 and owner["rollingEvents"] >= 0
            and owner["shortSliceRetainedSubslot"], "INDEPENDENT_PRODUCTION_RECEIPTS")
    require(len(owner["admissionChain"]) == 3
            and all(row.startswith(identity["sourceCommit"] + "|") for row in owner["admissionChain"]),
            "RUNTIME_LANE_DIRECTOR_CHAIN")
    require(set(owner["claims"]) == {model["task"] for model in owner["models"].values()}, "ACTUAL_OWNER_CLAIMS")
    for model in owner["models"].values():
        valid_model(model)
        claim = owner["claims"][model["task"]]
        require(claim["task"] == model["task"] and claim["sourceCommit"] == identity["sourceCommit"]
                and claim["result"] == "CLAIMED" and claim["owner"] and claim["fence"] > 0
                and claim["budgetBeforeMs"] >= claim["budgetAfterMs"] >= 0, "CLAIM_OWNER_FENCE_BUDGET")

    expert = read("expert", "expertTraining")
    valid_model(expert["model"])
    require(expert["model"]["kind"] == "EXPERT_HEDGE" and len(expert["teacherModels"]) == 2
            and expert["contexts"] == 900 and expert["qualityScope"] == "ISOLATED_BOUND_DEVELOPMENT",
            "NATIVE_BOUND_EXPERT_RECEIPT")
    before = read("kill-before", "beforeDeath")
    transaction = read("kill-before", "transaction")
    after = read("kill-after", "afterCommit")
    restart = read("restart", "finishedAfterDeath")
    continuous = read("continuous", "finishedContinuously")
    require(len({samples[name]["scope"]["databaseIdentity"] for name in ("kill-before", "kill-after", "restart")}) == 1
            and len({before["pid"], after["pid"], restart["pid"]}) == 3
            and transaction["pid"] == before["pid"] and transaction["operation"] == "CP12_TRAIN_FEATURE_PAGE"
            and transaction["uncommittedRows"] > before["durableRows"] == 0 and before["cursor"] == ""
            and before["task"] == after["task"] == transaction["task"] == restart["result"]["task"]
            and after["rows"] == restart["rows"] > 0 and after["cursor"] == restart["cursor"]
            and after["generation"] == restart["generation"] > after["previousGeneration"], "ACTUAL_PROCESS_DEATH_BOTH_SIDES")
    valid_model(restart["result"])
    valid_model(continuous)
    require(all(continuous[key] == restart["result"][key] for key in
                ("input", "protocol", "artifact", "model", "receipt", "weights", "tape")), "ORIGINAL_CONTINUOUS_MODEL_PARITY")

    rule = read("rule", "originalRule")
    require(rule["task"] == historical["task"] == RULE_TASK and rule["input"] == historical["input"] == RULE_INPUT
            and rule["bytes"] == historical["bytes"] == RULE_BYTES and historical["rows"] == 1671
            and historical["overlappingRows"] == 1664 and historical["olderOnlyRows"] == 7
            and historical["report211"]["archive"] == REPORT_211 and historical["report220"]["archive"] == REPORT_220
            and rule["recoveries"] == 1 and rule["oldCursor"] == historical["oldCursor"]
            and rule["oldGeneration"] == historical["oldGeneration"] and rule["successor"] != rule["task"]
            and rule["successor"] == rule["outcome"]["task"] and rule["outcome"]["protocol"] == historical["protocol"]
            and rule["outcome"]["input"] == rule["input"] and not rule["historicalDatabaseReplayed"], "ORIGINAL_HISTORICAL_SUCCESSOR")
    require(rule["refused"]["missing"].endswith("TRAIN_CAS_MISSING") and
            rule["refused"]["corrupt"].endswith("TRAIN_CAS_HASH"), "MISSING_AND_CHANGED_ORIGINALS_HELD")
    valid_model(rule["outcome"])
    boundary = read("rule", "frozenBoundary")
    require(boundary["before"] == boundary["after"] and boundary["input"] == RULE_INPUT
            and boundary["later"] > boundary["target"] and boundary["refusal"] == "TRAIN_RAW_ATOM_NOT_PIT",
            "PINNED_PREFIX_AND_PIT_REFUSAL")
    for transfer in historical["signedDeviceTransfer"]:
        case = transfer["case"]
        raw = get(log(case))
        require(digest(raw) == transfer["logSha256"] and transfer["exitCode"] == 0, "EXACT_TRANSFER_LOG")

    refusals = read("lineage-refusals", "lineageRefusal")
    require(refusals["currentFence"] > refusals["staleFence"] and refusals["staleReason"] == "R967_STALE_TASK_LEASE"
            and refusals["retryRefusal"] == "TRAIN_INFRASTRUCTURE_RECEIPT_LEASE_CHANGED"
            and refusals["protocolReason"] == refusals["inputReason"] == "TRAIN_PROTOCOL_CAS"
            and refusals["artifacts"] == refusals["receipts"] == 0 and refusals["postStatus"] == "PENDING",
            "STALE_LEASE_INPUT_PROTOCOL_AND_OLD_POST_REFUSALS")
    old_successors = json.loads(get("b06-historical-successors.json"))
    continuations = read("archived-successors", "originalPendingSuccessors")
    require(set(continuations) == set(old_successors["cases"]) and len(continuations) == 2,
            "TWO_ORIGINAL_PENDING_SUCCESSORS")
    for task, completed in continuations.items():
        archived = old_successors["cases"][task]
        valid_model(completed["model"])
        require(completed["firstClaim"]["sourceCommit"] == identity["sourceCommit"]
                and completed["firstClaim"]["task"] == task and completed["firstClaim"]["fence"] > 0
                and completed["oldCursor"] == archived["oldCursor"]
                and completed["model"]["task"] == task and completed["model"]["input"] == archived["input"]
                and completed["model"]["protocol"] == archived["protocol"]
                and completed["recoveryReceipt"] == archived["recoveryReceipt"], "TRUE_ORIGINAL_SUCCESSOR_" + task)
    for transfer in old_successors["testTransfer"]:
        require(digest(get(log(transfer["case"]))) == transfer["logSha256"] and transfer["exitCode"] == 0,
                "EXACT_ORIGINAL_SUCCESSORS_TRANSFER")
    projected = {}
    def record(card, positive, negative):
        pos_name, neg_name, cases = FORMAL[card]
        for name, observed in ((pos_name, positive), (neg_name, negative)):
            projected[name] = dict(identity, card=card, result=observed,
                                   originals={log(case): samples[case]["logSha256"] for case in cases})

    record("R344-030", {"originalInput": historical, "recovered": rule}, rule["refused"])
    record("R344-031", {"owner": owner, "ownerResourceWindow": resource_window, "legacySchemaPreparation": schema_prep, "expert": expert, "kernels": kernels, "pinnedPrefix": boundary,"previousPendingSuccessors": continuations, "afterRestart": restart, "continuous": continuous},
           {"beforeCommit": transaction, "rollbackCursor": before["cursor"], "shortSlice": owner["shortSliceRetainedSubslot"],
            "originalInputRefusals": rule["refused"], "lineageRefusals": refusals, "pitRefusal": boundary["refusal"]})
    return projected


def verify(current, get, apk, run):
    verify_predecessor(current, get, apk, run)
    for filename, expected in project_formal_originals(current, get, apk, run).items():
        require(json.loads(get(filename)) == expected, "PROJECTED_ORIGINAL_" + filename)
