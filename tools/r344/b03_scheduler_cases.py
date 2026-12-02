"""Signed Android scheduler cases and independent offline readback for R344-014..017."""
import base64
import concurrent.futures
import hashlib
import json
import math
import re
import subprocess
import uuid

METHODS = {
    "startup": "R344B03SchedulerNativeTest#rejectsChangedStartupProof",
    "retry": "R344B03SchedulerNativeTest#retriesSamePreparedCursor",
    "fair": "strategyv2.R344PreparedDatasetTest#agedPreparedPageGetsOneRealWriterTurn",
    "funnel": "R344B03SchedulerNativeTest#joinsOwnedOriginalAndReceipt",
    "consumer": "R344B03SchedulerNativeTest#joinsGroupedConsumption",
    "placeholder": "R344B03SchedulerNativeTest#excludesEmptyResearchAndForeignFault",
}
REFS = {
    "R344-014": ("b03-native.json", "b03-startup.log", "b03-legacy-size.json", "b03-legacy-size.log",
                 "b03-unit-kills.jsonl", "b03-cold-ready.jsonl", "b03-upgrade-startup.json",
                 "b02-field211-predecessor-upgrade.json", "b02-upgrade-checksum-rejected.json"),
    "R344-015": ("b03-native.json", "b03-retry.log", "b03-fair.log"),
    "R344-016": ("b03-native.json", "b03-fair.log", "b03-funnel.log", "b03-scheduler-junit.xml"),
    "R344-017": ("b03-native.json", "b03-funnel.log", "b03-consumer.log", "b03-placeholder.log", "b03-scheduler-junit.xml"),
}


def require(condition, reason):
    if not condition:
        raise ValueError("B03_" + reason)


def digest(raw):
    return hashlib.sha256(raw).hexdigest()


def dump(path, value):
    path.write_text(json.dumps(value, sort_keys=True, ensure_ascii=False) + "\n")


def status(raw, name):
    prefix = b"INSTRUMENTATION_STATUS: " + name.encode() + b"="
    values = [json.loads(line[len(prefix):]) for line in raw.splitlines() if line.startswith(prefix)]
    require(len(values) == 1, "MISSING_OR_DUPLICATE_" + name)
    return values[0]


def case_readback(raw, case, identity):
    prefix=b"INSTRUMENTATION_STATUS: field173Event="
    events=[json.loads(line[len(prefix):]) for line in raw.splitlines() if line.startswith(prefix)]
    observed=status(raw,"field173Readback")
    require([row.get("event") for row in events]==["CASE_ENTER","CASE_ASSERTIONS_COMPLETE"],"NATIVE_EVENTS_"+case)
    require(all(row.get("case")==case and all(row.get(k)==v for k,v in identity.items())
                for row in [*events,observed]),"NATIVE_EVENT_IDENTITY_"+case)
    completed=events[-1]
    assertions=completed.get("assertionCount")
    require(completed.get("status")=="PASS" and type(assertions) is int
            and assertions>=(6 if case=="consumer" else 1),"NATIVE_ASSERTIONS_"+case)
    return observed


def context(build):
    return {"sourceCommit":build["sourceCommit"], "sourceTree":build["sourceTree"],
            "apkSha256":build["apkSha256"], "run":str(build["ciRun"]), "batch":"B03"}


def disposable(serial):
    require(re.fullmatch(r"emulator-\d+",serial) and subprocess.check_output(
        ["adb","-s",serial,"shell","getprop","ro.kernel.qemu"]).strip()==b"1", "DISPOSABLE_DEVICE_REQUIRED")


def run_device(serial, build, output):
    from b01_report_cases import instrument_command, verify_native_log
    disposable(serial)
    identity=context(build)
    cases={}
    failures={}
    for case, method in METHODS.items():
        scope="R344-b03-"+uuid.uuid4().hex
        argv=instrument_command(serial,method,scope)
        token=base64.urlsafe_b64encode(json.dumps(dict(identity,case=case)).encode()).decode()
        argv[-1:-1]=["-e","field173Context",token]
        try:
            result=subprocess.run(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=480)
            (output/("b03-"+case+".log")).write_bytes(result.stdout)
            result.check_returncode()
            verify_native_log(result.stdout)
            readback=case_readback(result.stdout,case,identity)
            cases[case]={"argv":argv,"exitCode":result.returncode,"sha256":digest(result.stdout),
                         "readback":readback["readback"],"scope":readback["dataScope"]}
        except (ValueError, KeyError, RuntimeError, subprocess.SubprocessError) as error:
            failures[case]={"argv":argv,"error":str(error)}
    dump(output/"b03-native.json",dict(identity,cases=cases,failures=failures))
    return failures


def seed_legacy(serial, originals, before):
    from b01_report_cases import instrument_command, verify_native_log
    disposable(serial)
    scope="R344-b03-cover-"+uuid.uuid4().hex
    argv=instrument_command(serial,"R344B03SchedulerNativeTest#seedLegacySize",scope)
    result=subprocess.run(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=900)
    (originals/"b03-legacy-size.log").write_bytes(result.stdout)
    result.check_returncode()
    verify_native_log(result.stdout)
    value=status(result.stdout,"r344Legacy")
    require(value["source"]==before["sourceCommit"] and value["installedVersion"]==before["versionCode"], "WRONG_PREDECESSOR")
    prior={k:before[k] for k in ("sourceCommit","sourceTree","versionCode","apkSha256","ciRun")}
    record=dict(argv=argv,exitCode=result.returncode,scope=scope,value=value,sha256=digest(result.stdout),prior=prior)
    dump(originals/"b03-legacy-size.json",record)
    return record


def terminate_after_unit(serial, scope, expected):
    from b01_report_cases import instrument_command
    from ci_candidate_tests import PACKAGE
    argv=instrument_command(serial,"R344B03SchedulerNativeTest#stopAfterCommittedUnit",scope)
    argv[-1:-1]=["-e","r344BeforeCount",str(expected)]
    stop=["adb","-s",serial,"shell","am","force-stop",PACKAGE]
    pid_command=["adb","-s",serial,"shell","pidof",PACKAGE]
    raw=bytearray()
    process=subprocess.Popen(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
    def wait_for_marker():
        for line in iter(process.stdout.readline,b""):
            raw.extend(line)
            if line.startswith(b"INSTRUMENTATION_STATUS: r344Unit="):
                return status(raw,"r344Unit")
        raise RuntimeError("No committed migration unit: "+bytes(raw[-2500:]).decode(errors="replace"))
    with concurrent.futures.ThreadPoolExecutor(max_workers=1) as pool:
        try:
            receipt=pool.submit(wait_for_marker).result(timeout=150)
            pid=str(receipt["pid"])
            before=subprocess.check_output(pid_command,timeout=15,text=True).split()
            require(pid in before and process.poll() is None, "PROCESS_GONE_BEFORE_FORCE_STOP")
            stopped=subprocess.run(stop,capture_output=True,timeout=30,check=True)
            tail,_=process.communicate(timeout=30)
            raw.extend(tail)
            after=subprocess.run(pid_command,capture_output=True,timeout=15,text=True)
            require(after.returncode in (0,1) and pid not in after.stdout.split(),"PROCESS_SURVIVED_FORCE_STOP")
            return dict(argv=argv,exitCode=process.returncode,stopCommand=stop,stopExitCode=stopped.returncode,
                        pidCommand=pid_command,beforePids=before,afterPids=after.stdout.split(),receipt=receipt,
                        stdout=raw.decode(),sha256=digest(raw))
        finally:
            if process.poll() is None:
                process.kill()
            process.wait(timeout=15)


def cold_samples(serial, scope, destination):
    from b01_report_cases import instrument_command, verify_native_log
    from ci_candidate_tests import PACKAGE
    samples=[]
    with destination.open("x") as stream:
        for _ in range(5):
            stop=["adb","-s",serial,"shell","am","force-stop",PACKAGE]
            subprocess.run(stop,timeout=30,check=True)
            argv=instrument_command(serial,"R344B03SchedulerNativeTest#observeColdReady",scope)
            result=subprocess.run(argv,capture_output=True,timeout=320)
            require(result.returncode==0,"COLD_INSTRUMENTATION")
            verify_native_log(result.stdout)
            value=status(result.stdout,"r344Ready")
            stream.write(json.dumps(dict(argv=argv,exitCode=result.returncode,stopCommand=stop,stopExitCode=0,
                      stdout=result.stdout.decode(),sha256=digest(result.stdout),receipt=value))+"\n")
            stream.flush()
            samples.append(value)
    return samples


def after_cover(serial, build, originals, seed):
    disposable(serial)
    expected=0
    with (originals/"b03-unit-kills.jsonl").open("x") as stream:
        while True:
            row=terminate_after_unit(serial,seed["scope"],expected)
            stream.write(json.dumps(row)+"\n")
            stream.flush()
            receipt=row["receipt"]
            expected+=1
            require(receipt["before"]==expected-1 and receipt["after"]==expected and expected<=180,"UNIT_COUNT")
            if receipt["done"]:
                break
    samples=cold_samples(serial,seed["scope"],originals/"b03-cold-ready.jsonl")
    dump(originals/"b03-upgrade-startup.json",dict(context(build),scope=seed["scope"],units=expected,
         predecessor=seed["prior"],samples=len(samples),
         mainReadyP95Ns=percentile(samples,"mainReadyNs"),researchReadyP95Ns=percentile(samples,"researchReadyNs")))


def percentile(samples,key):
    return sorted(s[key] for s in samples)[math.ceil(len(samples)*0.95)-1]


def verify(current,get_bytes,apk,run,verify_native_log):
    from xml.etree import ElementTree
    def doc(name):return json.loads(get_bytes(name))
    def signed(row):
        require(row["sourceCommit"]==current["sourceCommit"] and row["sourceTree"]==current["sourceTree"]
                and row["apkSha256"]==apk and row["run"]==str(run) and row["batch"]=="B03","SOURCE_OR_APK")
    native=doc("b03-native.json")
    signed(native)
    require(not native["failures"] and set(native["cases"])==set(METHODS),"NATIVE_CASE_SET")
    facts={}
    for key,item in native["cases"].items():
        raw=get_bytes("b03-"+key+".log")
        verify_native_log(raw)
        obs=case_readback(raw,key,{k:native[k] for k in ("sourceCommit","sourceTree","apkSha256","run","batch")})
        require(item["exitCode"]==0 and item["sha256"]==digest(raw) and METHODS[key] in " ".join(item["argv"])
                and obs["case"]==key and obs["dataScope"]==item["scope"] and obs["readback"]==item["readback"],"NATIVE_REOPEN_"+key)
        facts[key]=obs["readback"]
    is_hash=lambda v:isinstance(v,str) and re.fullmatch(r"[0-9a-f]{64}",v) and v!="0"*64
    start=facts["startup"]
    require(is_hash(start["beforeRevision"]) and is_hash(start["afterRevision"]) and start["beforeRevision"]!=start["afterRevision"]
            and start["receiptsAfterReject"]==2,"STARTUP_REJECTION")
    retry=facts["retry"]
    require(retry["cursor"]==1 and retry["resolved"]=="COMMITTED" and retry["pendingBefore"]>=24
            and all(is_hash(retry[k]) for k in ("commitKey","payloadHash","input"))
            and retry["rejection"]=="RESOURCE_QUEUE/ADMISSION/ROLLED_BACK/R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN"
            and is_hash(retry["competingCommit"]) and retry["competingCommit"]!=retry["commitKey"]
            and len(set(retry["refusals"]))==8,"PREPARED_RETRY_READBACK")
    fair=facts["fair"]
    require(fair["continuousPressureMs"]>=30000 and is_hash(fair["pageCommit"]) and is_hash(fair["pagePayload"])
            and is_hash(fair["inputSnapshot"]) and fair["fence"]==1,"FAIR_PAGE")
    funnel=facts["funnel"]
    old,after=funnel["before"],funnel["after"]
    require(old["attempt"]==100 and old["wait"]==99 and old["noNewEvent"]==1 and old["claim"]==0 and old["artifactCommitted"]==0
            and after["attempt"]==102 and after["claim"]==after["prepared"]==after["admitted"]==after["artifactCommitted"]==after["control"]==1
            and after["consumed"]==0 and after["unverified"]==0 and all(is_hash(after[k]) for k in ("lastArtifactHash","commitKey","inputSnapshot","runId"))
            and funnel["source"]==current["sourceCommit"] and funnel["dataRows"]==2 and funnel["broadPressureMs"]>=30000
            and funnel["wrongPhase"]=="DATASET_SERVICE_PREPARED_PHASE_MISMATCH"
            and funnel["mixed"]["artifactCommitted"]==funnel["mixed"]["unverified"]==1
            and funnel["mixed"]["commitKey"]==after["commitKey"]
            and funnel["corrupt"]["unverified"]==2 and funnel["corrupt"]["artifactCommitted"]==0
            and funnel["crossSource"]["artifactCommitted"]==0,"OWNED_FUNNEL")
    consumer=facts["consumer"]
    report=consumer["report"]
    fields=("attempt","claim","prepared","admitted","artifactCommitted","consumed")
    require(consumer["source"]==current["sourceCommit"] and report["sourceCommit"]==consumer["source"]
            and all(report[k]==1 for k in fields) and report["unverified"]==0
            and all(is_hash(consumer[k]) for k in ("consumerCommitKey","consumerPayloadHash","proposal","receipt","childHash","runId"))
            and is_hash(report["commitKey"]) and report["commitKey"]!=consumer["consumerCommitKey"]
            and consumer["receipt"]==report["consumerReceiptHash"] and report["runId"]==consumer["runId"]
            and consumer["rowsAfterAbort"]==consumer["consumedAfterStale"]==0
            and consumer["archivedPriorRejection"]==consumer["receiptsAfterReplay"]==1,"GROUPED_PRODUCTION_CONSUMER")
    placeholder=facts["placeholder"]
    require(placeholder["placeholder"]["artifactCommitted"]==0 and placeholder["placeholder"]["unverified"]==1
            and placeholder["truncated"]["artifactCommitted"]==0 and placeholder["truncated"]["unverified"]==2
            and placeholder["hasArtifactUnknown"] is True and placeholder["foreignOwnerFaults"]==1
            and is_hash(placeholder["runId"]) and is_hash(placeholder["commitKey"]),"PLACEHOLDER_OR_FOREIGN_FAULT")
    require(funnel["settlementStatus"]=="SATURATED_ACTIVE_SETTLEMENT","SATURATION_OBSERVATION")
    suite=ElementTree.fromstring(get_bytes("b03-scheduler-junit.xml"))
    require(int(suite.get("tests"))>=2 and suite.get("failures")==suite.get("errors")=="0","HOST_JUNIT")
    seed=doc("b03-legacy-size.json")
    raw=get_bytes("b03-legacy-size.log")
    verify_native_log(raw)
    legacy=status(raw,"r344Legacy")
    require(seed["exitCode"]==0 and digest(raw)==seed["sha256"] and seed["value"]==legacy and legacy["logicalPayloadBytes"]>=5000000000
            and legacy["databaseFileBytes"]>=5000000000 and legacy["rows"]==597 and legacy["verifiedSentinels"]==3,"FIVE_GB_PREIMAGE")
    upgrade=doc("b03-upgrade-startup.json")
    signed(upgrade)
    cover=doc("b02-field211-predecessor-upgrade.json")
    require(legacy["source"]==cover["sourceBefore"]==seed["prior"]["sourceCommit"] and seed["prior"]==upgrade["predecessor"]
            and seed["scope"]==upgrade["scope"] and cover["afterApk"]==apk and cover["beforeApk"]==seed["prior"]["apkSha256"]
            and cover["beforeInstall"]["versionCode"]==legacy["installedVersion"],"COVER_SOURCE")
    units,keys,owners,fences=[],set(),set(),[]
    for i,line in enumerate(get_bytes("b03-unit-kills.jsonl").splitlines()):
        record=json.loads(line);raw=record["stdout"].encode();row=status(raw,"r344Unit")
        require(row==record["receipt"] and record["sha256"]==digest(raw) and row["source"]==current["sourceCommit"]
                and record["stopExitCode"]==0 and str(row["pid"]) in record["beforePids"] and str(row["pid"]) not in record["afterPids"]
                and row["before"]==i and row["after"]==i+1 and is_hash(row["commitKey"]) and is_hash(row["payloadHash"])
                and min(row[k] for k in ("prepareNs","queueNs","sqlNs"))>=0 and row["sqlNs"]>0,"INTERRUPTED_UNIT_"+str(i))
        units.append(row);keys.add(row["commitKey"]);owners.add(row["owner"]);fences.append(row["fence"])
    require(len(units)==len(keys)==len(owners)==len(set(fences))==upgrade["units"] and units[-1]["done"]
            and not any(u["done"] for u in units[:-1]) and fences==sorted(fences),"UNIQUE_RESTARTS")
    n=units[0]["unitCount"]
    require(n>0 and len(units)==2*n and [(u["phase"],u["index"]) for u in units]==[(p,i) for p in ("INSTALL","VERIFY") for i in range(n)],"EVERY_UNIT")
    samples=[]
    for line in get_bytes("b03-cold-ready.jsonl").splitlines():
        record=json.loads(line);raw=record["stdout"].encode();row=status(raw,"r344Ready")
        verify_native_log(raw)
        require(row==record["receipt"] and record["exitCode"]==record["stopExitCode"]==0 and digest(raw)==record["sha256"]
                and row["source"]==current["sourceCommit"] and row["ownerReady"]=="VERIFIED" and row["researchReadyNs"]>=row["mainReadyNs"]>0
                and all(row[k]==legacy[k] for k in ("rows","logicalPayloadBytes","verifiedSentinels","schemaVersion")),"COLD_READY")
        samples.append(row)
    require(len(samples)==upgrade["samples"]==5 and len({s["owner"] for s in samples})==5 and len({s["epoch"] for s in samples})==5
            and percentile(samples,"mainReadyNs")==upgrade["mainReadyP95Ns"] and percentile(samples,"researchReadyNs")==upgrade["researchReadyP95Ns"],"COLD_P95")
    return facts

def main():
    import argparse
    from pathlib import Path
    import sys
    root=Path(__file__).resolve().parents[2]
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial",help="Run signed cases on a disposable emulator.")
    parser.add_argument("--build-receipt",type=Path)
    parser.add_argument("--output",type=Path)
    args=parser.parse_args()
    if args.serial:
        if args.build_receipt is None or args.output is None:
            parser.error("--serial requires --build-receipt and --output")
        sys.path.insert(0,str(root/"tools/r342"))
        args.output.mkdir(parents=True,exist_ok=True)
        return int(bool(run_device(args.serial,json.loads(args.build_receipt.read_bytes()),args.output)))
    return subprocess.run(["bash","gradlew","--offline","--no-daemon",":app:testDebugUnitTest",
           "--tests","*R344B03SchedulerContractTest","--tests","*R31PreparedWriteContractTest"],cwd=root).returncode


if __name__=="__main__":
    raise SystemExit(main())
