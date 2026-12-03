"""Reopen the signed B07 graph, transfer, settlement and original teacher observations."""
import base64
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import uuid

METHODS = {
    "graph": "r952.R344EvolutionNativeTest#durableGraphMutationReachesDirectorWithAnOversizedUnrelatedRoster",
    "graph-refusal": "r952.R344EvolutionNativeTest#refusesLearnerIdUsedAsAnUnregisteredFrozenLifetime",
    "transfer": "strategyv2.R344B07EvolutionNativeTest#transfersObservedRuleAndReopensTheBornChildAndScore",
    "foundry": "strategyv2.R344B07EvolutionNativeTest#foundryReopensModelBoundToTheOriginalTeacherCheckpoint",
    "teacher": "strategyv2.R344B07EvolutionNativeTest#originalTeacherTrainsAndRejectsWrongDependenciesAndLateInputs",
    "rolling": "r952.R343TrainingNativeTest#learnedFamilyRollsAfterAnOwnedPredictAndSettleCycle",
}
PHASES = [lane + "-" + point for lane in ("feature","training") for point in ("prepared","precommit","committed")]
ROLLING = "r952.R343TrainingNativeTest#"
METHODS.update({"roll-input":ROLLING+"prepareIdenticalRollingRecoveryInputs",
                "roll-control-copy":ROLLING+"cloneClosedRollingControlInput",
                **{phase:ROLLING+"interruptOriginalRollingTransaction" for phase in PHASES},
                "roll-reopen":ROLLING+"finishRollingAfterRestartOrOnContinuousControl",
                "roll-control":ROLLING+"finishRollingAfterRestartOrOnContinuousControl"})
FORMAL = {
    "R344-032": ("field211-b07-creation-routes-valid.json", "field211-b07-creation-routes-reject.json", ("graph","graph-refusal","transfer")),
    "R344-033": ("b07-typed-transfer-valid.json", "b07-typed-transfer-reject.json", ("transfer",)),
    "R344-034": ("b07-rolling-valid.json", "b07-rolling-reject.json", ("rolling","roll-input","roll-control-copy",*PHASES,"roll-reopen","roll-control")),
    "R344-035": ("b07-original-teacher-valid.json", "b07-original-teacher-reject.json", ("teacher","foundry")),
}


def log(case):
    return f"b07-native-{case}.log"


REFS = {card: (p,n,"b07-native.json",*(log(k) for k in cases)) for card,(p,n,cases) in FORMAL.items()}


def require(condition, reason):
    if not condition:
        raise ValueError("R344_B07_" + reason)


def identity(build, apk, run):
    return {"sourceCommit":build["sourceCommit"],"sourceTree":build["sourceTree"],
            "apkSha256":apk,"run":str(run),"batch":"B07"}


def adjacent(name):
    spec = importlib.util.spec_from_file_location("r344_" + name, Path(__file__).with_name(name + ".py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def digest(value):
    return hashlib.sha256(value).hexdigest()


def stored(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n")


def original(raw, case, binding):
    if case in PHASES:
        require(re.search(rb"Process crashed|process died",raw,re.I) and b"SIGKILL returned" not in raw and b"FAILURES!!!" not in raw,"INTERRUPTION_"+case)
    else:
        adjacent("b01_report_cases").verify_native_log(raw)
    sample = adjacent("b03_scheduler_cases").case_readback(raw, case, binding)
    require(sample["dataScope"]["role"] == "ENGINEERING_SYNTHETIC", "SCOPE_" + case)
    if case in PHASES and not case.endswith("-committed"):
        sample["readback"]["transaction"] = adjacent("b03_scheduler_cases").status(raw,"b07RollingFault")
    return {"scope":sample["dataScope"],"readback":sample["readback"]}


def checked(row):
    return isinstance(row,str) and re.fullmatch("[0-9a-f]{64}", row)


def stages(case, values):
    if case == "graph":
        require(values["eligibleRoster"] > 4096, "GRAPH_REFERENCED_ATOMS_ONLY")
        require(values["parentManifestRefusal"] == values["secondaryManifestRefusal"] == "ATOM_SPEC_HASH_MISMATCH",
                "ORIGINAL_PARENT_MANIFEST_REQUIRED")
        checkpoint=values["parentCheckpoint"]
        require(checkpoint["role"]=="ENGINEERING_HANDOFF_NO_FORMAL_AUTHORITY"
                and checkpoint["freeze"].startswith("R958-F-") and checkpoint["updates"]>0
                and all(checked(checkpoint[k]) for k in ("model","receipt","task","artifact"))
                and digest(("R344 isolated parent lifetime|"+checkpoint["freeze"]).encode())==values["parentLifetime"],
                "REOPEN_ENGINEERING_PARENT_CHECKPOINT")
        c = values["classification"]
        parameter=values["parameterControl"]
        require(parameter["variation_class"]=="PARAMETER_OR_SOURCE_ITERATION"
                and parameter["parent_shape_hash"]==parameter["child_shape_hash"] and parameter["parent_ast_hash"]!=parameter["child_ast_hash"]
                and values["identicalGraph"]=="NO_OP" and values["originalAtoms"],"GRAPH_PARAMETER_CONTROL")
        require(all(checked(values[key]) for key in ("action","parentAst","childAst","parentLifetime","trainingInput","developmentReceipt","duplicateActionTask"))
                and values["parentAst"] != values["childAst"] and values["numericUpdates"] > 0
                and c["action_id"] == values["action"] and c["child_ast_hash"] == values["childAst"]
                and c["parent_ast_hash"] == values["parentAst"] and c["parent_shape_hash"] != c["child_shape_hash"]
                and c["variation_class"] == "STRUCTURE_CHANGE_UNVALIDATED" and c["quality_status"] == "NOT_EVALUATED"
                and "UNKNOWN_ATOM" in values["missingAtom"], "GRAPH_ORIGINAL")
    elif case == "graph-refusal":
        require(checked(values["action"]) and values["reason"] == "EVOLUTION_PARENT_LIFETIME_UNBOUND", "ORIGINAL_PARENT_LIFETIME_REFUSAL")
    elif case == "transfer":
        children = values["children"]
        require(checked(values["donorDataset"]) and checked(values["targetDataset"])
                and values["donorDataset"] != values["targetDataset"] and len(children) == 2
                and len({x["rule"] for x in children}) == 1 and len({x["sourceRun"] for x in children}) == 1
                and all(len({x[k] for x in children}) == 2 for k in ("child","useReceipt","proposal","structure"))
                and all(checked(x[k]) for x in children for k in ("child","rule","sourceRun","useReceipt","proposal","structure"))
                and all(x["developmentScore"]["split"] == "H_SELECT" and x["developmentScore"]["nSched"] > 0 for x in children),
                "TYPED_TRANSFER_SCORE")
        for name, expected in {"eligibleDonorPairs":3,"incompatibleTypedSlotPairs":2,"rawChildProposals":2,
                               "exactConsumedChildren":2,"childrenWithRetainedDevScores":2,"independentFutureResults":None}.items():
            require(values["stages"][name]["count"] == expected, "TYPED_STAGE_" + name)
    elif case == "rolling":
        require(all(checked(values[k]) for k in ("artifactHash","modelHash","developmentReceipt","validationHash","rollingVersion",
                    "rollingProtocol","rollingInput","rollingModel","rollingReceipt","settledEvent","publicationHash"))
                and values["optimizerSteps"] > 0 and values["rollingOptimizerSteps"] > 0
                and values["learner"] != values["frozenEvaluation"], "ROLLING_PUBLICATION")
    elif case == "foundry":
        require(values["trainingSteps"]>0 and values["cursor"]>=40 and all(checked(values[k]) for k in ("checkpoint","state","source","student"))
                and values["binding"]["teacher"]=="036321b4cc3a9848bbf2fbcdc4604177d61887353c2aa52531264b941f73fae0","DURABLE_ORIGINAL_STUDENT")
    elif case == "teacher":
        audit = values["teacherAudit"]
        require(values["binding"]["asset"] == "3697570b8db5ad0b14285685e7c2c12712dd02433d7efa6019e123838100ef80"
                and values["binding"]["state"] == audit["originalStateDigest"] and audit["trainedUntil"] == "202609041421"
                and audit["availability"] == "ORIGINAL_VM_EXECUTED" and audit["naturalQualification"] is False
                and all(checked(audit[k]) for k in ("originalVMActionDigest","originalVMInputDigest","preferenceProjectionDigest"))
                and all(checked(values[k]) for k in ("independentKernelState","studentCheckpoint"))
                and values["capabilities"] == 82 and values["staticTraining"] == 0 and len(set(values["inputRejections"].values())) == 5,
                "ORIGINAL_TEACHER_AND_CAPABILITY_SCOPE")


def archive_input(serial, output, case, scope, binding, training):
    if case not in ("rule","archived-successors"):
        return
    new = output / "b07-inherited-restored-220.zip"
    subprocess.run([sys.executable,"-B",str(Path(os.environ["R344_PLAN"]) / "tools/restore_report.py"),
                    "--output",str(new)], check=True, stdout=subprocess.PIPE)
    old = Path(os.environ["STARCORE_FIELD211_PLAN_ROOT"]) / "evidence/ORIGINAL_DIAGNOSTIC_211.zip"
    reader = training.reopen_rule if case == "rule" else training.reopen_pending_successors
    try:
        payload, evidence = reader(old,new)
    finally:
        new.unlink(missing_ok=True)
    evidence["transfer"] = training.stage_rule(serial,scope,binding,payload,output,case)
    stored(output / ("b07-inherited-" + case + ".json"), evidence)


def run_device(serial, build, output):
    from b01_report_cases import instrument_command
    from b03_scheduler_cases import disposable
    disposable(serial)
    require(build["fieldRepair211"]["repairBatch"] == "B07", "CURRENT_BUILD")
    binding = identity(build, build["apkSha256"], build["ciRun"])
    training = adjacent("b06_training_cases")
    inherited = {"b06-" + key:training.TEST_CLASS + method for key,method in training.METHODS.items()}
    shared = "R344-b07-restart-" + uuid.uuid4().hex
    rolling_scope = "R344-b07-roll-" + uuid.uuid4().hex
    cases, failures = {}, {}
    for case, method in {**METHODS, **inherited}.items():
        prior = case.removeprefix("b06-")
        previous = case in inherited
        scope = shared if previous and prior in (*training.DEATH_CASES, "restart") else "R344-b07-" + uuid.uuid4().hex
        if case in PHASES or case in ("roll-input","roll-reopen"):
            scope = rolling_scope
        elif case in ("roll-control","roll-control-copy"):
            scope = rolling_scope + "-control"
        event_name = prior if previous else case
        argv = instrument_command(serial,method,scope)
        argv[-1:-1] = ["-e","field173Context",base64.urlsafe_b64encode(json.dumps(dict(binding,case=event_name)).encode()).decode()]
        if case == "roll-control-copy":
            argv[-1:-1] = ["-e","b07ControlSource",rolling_scope]
        elif case in PHASES:
            argv[-1:-1] = ["-e","b07Phase",case]
        try:
            if previous:
                archive_input(serial,output,prior,scope,binding,training)
            print("R344_B07_DEVICE_START",case,flush=True)
            result = subprocess.run(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,
                                    timeout=3900 if prior=="owner" else 1500)
            (output / log(case)).write_bytes(result.stdout)
            if case not in PHASES and (not previous or prior not in training.DEATH_CASES):
                result.check_returncode()
            observed = training.read_case(result.stdout,prior,binding) if previous else original(result.stdout,case,binding)
            cases[case] = dict(observed,argv=argv,exitCode=result.returncode,logSha256=digest(result.stdout))
            if not previous:
                stages(case, observed["readback"])
        except (ValueError, KeyError, OSError, subprocess.SubprocessError) as problem:
            if isinstance(problem,subprocess.TimeoutExpired):
                (output / log(case)).write_bytes(problem.stdout or b"")
            failures[case] = str(problem)
        stored(output / "b07-native.json",dict(binding,cases=cases,failures=failures))
        print("R344_B07_DEVICE_RESULT",case, failures.get(case,"PASSED_NATIVE_READBACK"),flush=True)
    return failures


def project_formal_originals(current,get,apk,run):
    binding = identity(current,apk,run)
    native = json.loads(get("b07-native.json"))
    training = adjacent("b06_training_cases")
    require(all(native[k]==v for k,v in binding.items()) and not native["failures"]
            and set(native["cases"]) == set(METHODS) | {"b06-"+c for c in training.METHODS}, "NATIVE_CASE_SET")
    for case,sample in native["cases"].items():
        raw = get(log(case))
        inherited = case.startswith("b06-")
        prior = case.removeprefix("b06-")
        parsed = training.read_case(raw,prior,binding) if inherited else original(raw,case,binding)
        method = training.TEST_CLASS + training.METHODS[prior] if inherited else METHODS[case]
        require(all(sample[k] == v for k,v in parsed.items()) and sample["logSha256"] == digest(raw)
                and sample["argv"][3:6] == ["shell","am","instrument"] and "com.ethk3.novaonepro."+method in sample["argv"]
                and (sample["exitCode"] == 0 or case in PHASES or inherited and prior in training.DEATH_CASES), "COMMAND_" + case)
        if not inherited:
            stages(case,parsed["readback"])
    def witness(case, key):
        return native["cases"][case]["readback"][key]
    initial = witness("roll-input","initial")
    clone = witness("roll-control-copy","initial")
    require(witness("roll-input","staleLease")=="R967_STALE_TASK_LEASE" and
            "ROLLING_EVENT_REPLAY_DRIFT" in witness("roll-input","changedDraw"),"ORIGINAL_REFUSALS")
    identifiers = ("version_id","candidate_id","protocol_hash","input_hash","task_id")
    content = ("state","next_index","featureRows","prefix_hash","checkpoint_generation","checkpoint_hash","cursor")
    require(all(initial[k]==clone[k] for k in identifiers+content), "IDENTICAL_COLD_INPUTS")
    pids = set()
    prior = initial
    for phase in PHASES:
        before = witness(phase,"before")
        require(before["pid"] not in pids and all(before[k]==initial[k] for k in identifiers),"NEW_PROCESS_SAME_BINDINGS_"+phase)
        pids.add(before["pid"])
        if phase != "training-prepared":
            require(all(before[k]==prior[k] for k in content), "DURABLE_BOUNDARY_"+phase)
        if phase.endswith("-committed"):
            after=witness(phase,"after")
            field="next_index" if phase.startswith("feature-") else "checkpoint_generation"
            require(after[field]>before[field] and after["generation"]>before["generation"],"COMMIT_WITH_NEW_LEASE_"+phase)
            prior=after
        else:
            tx=witness(phase,"transaction")
            require(tx["task"]==before["task_id"] and tx["generation"]>before["generation"]
                    and tx["phase"]==phase and tx["pid"]==before["pid"] and tx["owner"],"ACTUAL_WRITER_DEATH_"+phase)
            prior=before
    reopened=witness("roll-reopen","before")
    require(reopened["pid"] not in pids and all(reopened[k]==prior[k] for k in identifiers+content),"FINAL_REOPEN")
    completed=witness("roll-reopen","end")
    control=witness("roll-control","end")
    require(all(completed[k]==control[k] for k in identifiers+("receipt_hash","receipt_json","model_hash","optimizer_steps","prefix_hash")) and
            completed["state"]==control["state"]=="COMPLETE" and completed["optimizer_steps"]>0 and
            checked(json.loads(completed["receipt_json"])["predictionHash"]), "CONTINUOUS_AND_RECOVERED_IDENTICAL")
    results = {}
    for card,(positive,negative,cases) in FORMAL.items():
        for polarity,filename in (("positive",positive),("negative",negative)):
            results[filename] = dict(binding,card=card,polarity=polarity,originals={
                c:dict(log=log(c),**native["cases"][c]) for c in cases})
    return results


def verify(current,get,apk,run):
    for filename, expected in project_formal_originals(current,get,apk,run).items():
        require(json.loads(get(filename)) == expected,"FORMAL_ORIGINAL_" + filename)
