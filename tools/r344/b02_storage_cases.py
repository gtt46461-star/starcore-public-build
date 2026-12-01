"""B02 storage originals from the frozen field report and the installed candidate."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import uuid
import zipfile


def digest(data):
    return hashlib.sha256(data).hexdigest()


def write(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def field_inventory(original, expected):
    raw = original.read_bytes()
    if digest(raw) != expected:
        raise ValueError("B02_FIELD_REPORT_OUTER_SHA256")
    with zipfile.ZipFile(io.BytesIO(raw)) as outer:
        member, = [n for n in outer.namelist() if n.endswith("/STARCORE_FULL_REPORT.zip")]
        archive = outer.read(member)
    with zipfile.ZipFile(io.BytesIO(archive)) as report:
        data = report.read("DIAGNOSTIC_SCOPE.json")
        source = json.loads(data)
        rows = {}
        for row in source["tables"]:
            table = row["table"]
            if table in rows or not re.fullmatch(r"[a-zA-Z0-9_]+", table):
                raise ValueError("B02_FIELD_DUPLICATE_OR_INVALID_TABLE")
            rows[table] = row.get("rows")
        if rows.get("draws") != 5000 or rows.get("r30_writer_hold") != 100626:
            raise ValueError("B02_FIELD_TABLE_ORIGINAL_MISMATCH")
        return {"originalSha256": expected, "archiveSha256": digest(archive),
                "member": "DIAGNOSTIC_SCOPE.json", "memberSha256": digest(data),
                "snapshotSha256": source["snapshotSha256"], "source": source["sourceCommit"],
                "measurement": "RETAINED_SNAPSHOT_ROWS", "rows": rows}


def instrument_phase(serial, method, scope, output):
    from b01_report_cases import instrument_command, verify_native_log
    argv = instrument_command(serial, "R344B02StorageNativeTest#" + method, scope)
    run = subprocess.run(argv, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=360)
    (output / (method+".log")).write_bytes(run.stdout)
    run.check_returncode()
    verify_native_log(run.stdout)
    line, = re.findall(rb"^INSTRUMENTATION_STATUS: r344Storage=(.+)$", run.stdout, re.MULTILINE)
    return {"argv": argv, "exitCode": run.returncode, "rawSha256": digest(run.stdout),
            "value": json.loads(line)}


def writer_restart(serial, source, output):
    from ci_candidate_tests import PACKAGE
    getprop = ["adb", "-s", serial, "shell", "getprop", "ro.kernel.qemu"]
    if not re.fullmatch(r"emulator-\d+", serial) or subprocess.check_output(getprop).strip() != b"1":
        raise ValueError("B02_DISPOSABLE_DEVICE_REQUIRED")
    scope = "R344-b02-"+uuid.uuid4().hex
    first = instrument_phase(serial, "persistBeforeProcessDeathAndRecordIndependentLoss",scope,output)
    stop = ["adb", "-s",serial,"shell","am","force-stop",PACKAGE]
    subprocess.run(stop, check=True, timeout=30)
    second = instrument_phase(serial,"recoverAfterProcessDeathAndDrainOriginal",scope,output)
    a, b = first["value"], second["value"]
    if (a["phase"] != "BEFORE_FORCE_STOP" or b["phase"] != "AFTER_FORCE_STOP"
            or a["session"] == b["session"] or a["source"] != source or b["source"] != source
            or a["businessCount"] != 2 or b["businessCount"] != 2
            or not re.fullmatch(r"[a-f0-9]{64}",a["eventSha256"]) or a["eventSha256"] != b["eventSha256"]
            or a["lossCount"] < 1 or a["lossCount"] != b["lossCount"] or not a["lossRanges"]
            or a["lossRanges"] != b["lossRanges"] or b["persisted"]["commit_outcome"] != "COMMITTED"
            or b["persisted"]["operation"] != "R344_B02_FIRST_WRITE"):
        raise ValueError("B02_PROCESS_DEATH_ORIGINAL_READBACK")
    write(output/"b02-writer-restart.json", {"before":first,"stop":stop,"after":second})


# The package opens these exact originals again before CHECK and after download.
REFS={
    "R344-009":("b02-storage-suite.json","b02-custody.log","b02-snapshot.log","b02-full-raw-replacement.json",
                "signed-report-readbacks.json","field211-b01-five-exports.json","b02-field211-predecessor-upgrade.json"),
    "R344-010":("b02-storage-suite.json","b02-retention.log","b02-table-growth.json","b02-deferred-replay.json"),
    "R344-011":("b02-storage-suite.json","b02-overflow.log","b02-mutable-revision.json","b02-research-after-drain.json"),
    "R344-012":("b02-storage-suite.json","persistBeforeProcessDeathAndRecordIndependentLoss.log",
                "recoverAfterProcessDeathAndDrainOriginal.log","b02-writer-restart.json"),
    "R344-013":("b02-storage-suite.json","b02-startup.log","b02-startup-upgrade.json"),
}


def verify(current,get_bytes,apk,run):
    report=json.loads(get_bytes("b02-storage-suite.json"))
    if (report["sourceCommit"]!=current["sourceCommit"] or report["sourceTree"]!=current["sourceTree"]
            or report["run"]!=str(run) or report["apkSha256"]!=apk or report["failures"]
            or set(report["cases"])!=set(DEVICE_METHODS)):
        raise ValueError("B02_SIGNED_NATIVE_SUITE")
    for case,entry in report["cases"].items():
        raw=get_bytes("b02-"+case+".log")
        if entry["exitCode"]!=0 or digest(raw)!=entry["sha256"] or DEVICE_METHODS[case] not in " ".join(entry["argv"]):
            raise ValueError("B02_NATIVE_ORIGINAL:"+case)
    before=json.loads(get_bytes("b02-writer-restart.json"))
    if before["before"]["value"]["session"]==before["after"]["value"]["session"]:
        raise ValueError("B02_PROCESS_RESTART_REQUIRED")
    for name in ("b02-table-growth.json","b02-deferred-replay.json","b02-mutable-revision.json",
                 "b02-research-after-drain.json","b02-full-raw-replacement.json","b02-startup-upgrade.json"):
        original=json.loads(get_bytes(name))
        if (original["sourceCommit"]!=current["sourceCommit"] or original["apkSha256"]!=apk
                or str(original["run"])!=str(run)):
            raise ValueError("B02_STORAGE_READBACK_IDENTITY:"+name)

def startup_upgrade_phase(serial, scope, owner, output, method):
    from b01_report_cases import instrument_command, verify_native_log
    argv=instrument_command(serial,"R344B02StorageNativeTest#"+method,scope,real=True)
    argv[-1:-1]=["-e","b02Owner",owner]
    proc=subprocess.run(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=420)
    (output/(method+".log")).write_bytes(proc.stdout)
    proc.check_returncode()
    verify_native_log(proc.stdout)
    line,=re.findall(rb"^INSTRUMENTATION_STATUS: r344StartupUpgrade=(.+)$",proc.stdout,re.MULTILINE)
    return dict(argv=argv,exitCode=proc.returncode,rawSha256=digest(proc.stdout),readback=json.loads(line))


def verify_failed_publication(serial,source,apk,job,output):
    import os
    from b01_report_cases import instrument_command, verify_native_log
    scope="R344-custody-"+uuid.uuid4().hex
    argv=instrument_command(serial,"R344B02StorageNativeTest#recoverOnlyTheCoveredFailureFromFiveDistinctSnapshots",scope,real=True)
    argv[-1:-1]=["-e","b02PublishedJob",job]
    proc=subprocess.run(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=420)
    (output/"b02-full-raw-replacement.log").write_bytes(proc.stdout)
    proc.check_returncode()
    verify_native_log(proc.stdout)
    line,=re.findall(rb"^INSTRUMENTATION_STATUS: r344Storage=(.+)$",proc.stdout,re.MULTILINE)
    result=json.loads(line)
    if (result["source"]!=source or result["phase"]!="COVERED_FAILURE_READY" or result["jobId"]!=job
            or result["distinctSnapshots"]!=5 or result["protectedOriginals"]!=4
            or result["profileRejection"]!="REPORT_CLEANUP_PROFILE_OR_SNAPSHOT_MISMATCH"
            or result["leaseRejection"]!="REPORT_CLEANUP_ACTIVE_SHARE"):
        raise ValueError("B02_FAILED_JOB_COVERAGE")
    write(output/"b02-full-raw-replacement.json",dict(sourceCommit=source,apkSha256=apk,run=os.environ["GITHUB_RUN_ID"],
          argv=argv,exitCode=proc.returncode,rawSha256=digest(proc.stdout),readback=result))


DEVICE_METHODS = {
    "deferred": "R344B02StorageNativeTest#reopenDeferredActionsAndRejectAlteredProofs",
    "mutable": "R344B02StorageNativeTest#sealedTaskFaultOpensNewRevisionAndProtectsOpenMinute",
    "retention": "R344B02StorageNativeTest#preservesPinnedInputWhileAdvancingPastFiveThousand",
    "custody": "ReportSnapshotRecoveryR344Test#listsDistinctFailedSnapshotsWithoutRetiringAnyOriginal",
    "snapshot": "ReportSnapshotRecoveryR344Test#durableSnapshotStaysUsableBeforeAttachmentClosure",
    "overflow": "R343WriterRuntimeInstrumentedTest#fullMutableFaultTableAllowsVerifiedWriterOverflow",
    "startup": "R343RuntimeRepairInstrumentedTest#repeatedStagesInOneAttemptKeepClosedAndOpenOriginals",
}


def run_device(serial, build, output):
    from b01_report_cases import instrument_command, verify_native_log
    import base64
    source=build["sourceCommit"]
    context={"sourceCommit":source,"sourceTree":build["sourceTree"],"apkSha256":build["apkSha256"],
             "run":str(build["ciRun"]),"batch":"B02"}
    outcomes={}
    failures={}
    for case, method in DEVICE_METHODS.items():
        scope="R344-b02-"+uuid.uuid4().hex
        argv=instrument_command(serial,method,scope)
        identity=base64.urlsafe_b64encode(json.dumps(dict(context,case=case)).encode()).decode()
        argv[-1:-1]=["-e","field173Context",identity]
        proc=subprocess.run(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=480)
        (output/("b02-"+case+".log")).write_bytes(proc.stdout)
        try:
            proc.check_returncode()
            verify_native_log(proc.stdout)
            if case=="deferred":
                line,=re.findall(rb"^INSTRUMENTATION_STATUS: r344Storage=(.+)$",proc.stdout,re.MULTILINE)
                value=json.loads(line)
                if (value["source"]!=source or value["phase"]!="DEFERRED_REPLAY" or value["actions"]!=1200
                        or value["numbers"]!=100 or value["slices"]<2 or len(value["rejections"])!=4):
                    raise ValueError("B02_DEFERRED_REPLAY_READBACK")
                write(output/"b02-deferred-replay.json",dict(context,argv=argv,exitCode=proc.returncode,
                      rawSha256=digest(proc.stdout),readback=value))
            if case=="retention":
                line,=re.findall(rb"^INSTRUMENTATION_STATUS: r344Storage=(.+)$",proc.stdout,re.MULTILINE)
                value=json.loads(line)
                if (value["source"]!=source or value["phase"]!="HOT_TAIL_READBACK" or value["insertEvents"]!=5016
                        or value["retained"]!=5000 or value["deleteEvents"]!=16 or value["afterRollback"]!=5000
                        or value["pinnedCopies"]!=1 or value["dbBytes"]<=0):
                    raise ValueError("B02_RETENTION_METER_READBACK")
                write(output/"b02-table-growth.json",dict(context,argv=argv,exitCode=proc.returncode,
                      rawSha256=digest(proc.stdout),readback=value))
            if case=="mutable":
                line,=re.findall(rb"^INSTRUMENTATION_STATUS: r344Storage=(.+)$",proc.stdout,re.MULTILINE)
                value=json.loads(line)
                if (value["source"]!=source or value["sealedOccurrences"]!=2 or value["nextOccurrences"]!=1
                        or value["sealedEvent"]==value["nextEvent"] or value["openMinuteRows"]!=1
                        or not value["corruptOriginalRejected"]):
                    raise ValueError("B02_MUTABLE_REVISION_READBACK")
                write(output/"b02-mutable-revision.json",dict(context,argv=argv,exitCode=proc.returncode,
                    rawSha256=digest(proc.stdout),readback=value))
            if case=="overflow":
                import base64
                line,=re.findall(rb"^INSTRUMENTATION_STATUS: field173Readback=(.+)$",proc.stdout,re.MULTILINE)
                value=json.loads(line)
                facts=value["readback"]
                if (facts["rows"]!=2 or not re.fullmatch(r"[0-9a-f]{64}",facts["researchDatasetSha256"])
                        or facts["depthBeforeResearch"]>=24 or facts["verifiedOverflowEvents"]!=26):
                    raise ValueError("B02_RESEARCH_AFTER_DRAIN_READBACK")
                write(output/"b02-research-after-drain.json",dict(context,argv=argv,exitCode=proc.returncode,
                    rawSha256=digest(proc.stdout),readback=facts))
            outcomes[case]={"argv":argv,"exitCode":proc.returncode,"sha256":digest(proc.stdout)}
        except (RuntimeError,ValueError,subprocess.CalledProcessError) as exc:
            failures[case]=str(exc)
    try:
        writer_restart(serial,source,output)
    except (RuntimeError,ValueError,subprocess.SubprocessError) as exc:
        failures["writer-restart"]=str(exc)
    write(output/"b02-storage-suite.json",dict(context,cases=outcomes,failures=failures))
    return failures


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command",required=True)
    host = sub.add_parser("inventory")
    host.add_argument("--report", type=Path, required=True)
    host.add_argument("--sha256",required=True)
    host.add_argument("--output",type=Path,required=True)
    native = sub.add_parser("writer-restart")
    native.add_argument("--serial",required=True)
    native.add_argument("--source",required=True)
    native.add_argument("--output",type=Path,required=True)
    args = parser.parse_args()
    if args.command == "inventory":
        write(args.output, field_inventory(args.report,args.sha256))
    else:
        import sys
        sys.path.insert(0,str(Path(__file__).resolve().parents[1] / "r342"))
        args.output.mkdir(parents=True,exist_ok=True)
        writer_restart(args.serial,args.source,args.output)
