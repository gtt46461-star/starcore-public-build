"""B02 storage originals from the frozen field report and the installed candidate."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import struct
import zlib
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
        census=report.read("STORAGE_CENSUS.txt")
        storage=json.loads(census.splitlines()[1])
        owners=storage["measuredBytesByOwnerTable"]
        summed={}
        for obj in storage["dbstatObjects"]:
            owner,amount=obj["ownerTable"],obj["btreePageBytes"]
            if type(amount) is not int or amount<0:raise ValueError("B02_FIELD_OWNER_PAGE_BYTES")
            summed[owner]=summed.get(owner,0)+amount
        if summed!=owners or not storage["dbstatObjectCoverageComplete"]:
            raise ValueError("B02_FIELD_PHYSICAL_BYTES_INCOMPLETE")
        return {"storageMember":"STORAGE_CENSUS.txt","storageMemberSha256":digest(census),
                "physicalBytesByTable":owners,"freePageBytes":storage["freePageBytes"],
                "logicalPageBytes":storage["logicalPageBytes"],"storageScope":storage["scope"],
                "originalSha256": expected, "archiveSha256": digest(archive),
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
    "R344-009":("b02-storage-suite.json","b02-cancel-readback.json","field211-cancel.json","b02-custody.log","b02-snapshot.log","b02-full-raw-replacement.json","b02-full-raw-replacement.log",
                "signed-report-readbacks.json","field211-b01-five-exports.json","b02-field211-predecessor-upgrade.json"),
    "R344-010":("b02-storage-suite.json","b02-retention.log","b02-table-growth.json","b02-deferred-replay.json","b02-deferred.log","b02-compaction.log","b02-compaction-logcat.txt","b02-compaction-readback.json"),
    "R344-011":("b02-storage-suite.json","b02-inherited-writer.json","R341-B02-01-T02-native.log","R341-B02-01-T02-events.json","R341-B02-01-T02-argv.json","b02-overflow.log","b02-mutable-revision.json","b02-mutable.log","b02-research-after-drain.json"),
    "R344-012":("b02-storage-suite.json","persistBeforeProcessDeathAndRecordIndependentLoss.log",
                "recoverAfterProcessDeathAndDrainOriginal.log","b02-writer-restart.json"),
    "R344-013":("b02-storage-suite.json","b02-startup.log","b02-startup-missing.log","b02-startup-attachment.json","b02-startup-member.bin","b02-startup-closed.frames","b02-startup-seed.log","b02-startup-upgrade.json","b02-seedPreviousStartupOriginals.log","b02-reopenPreviousStartupAfterCover.log"),
}


def verify(current,get_bytes,apk,run,verify_native_log,active_report_stages):
    report=json.loads(get_bytes("b02-storage-suite.json"))
    if (report["sourceCommit"]!=current["sourceCommit"] or report["sourceTree"]!=current["sourceTree"]
            or report["run"]!=str(run) or report["apkSha256"]!=apk or report["failures"]
            or set(report["cases"])!=set(DEVICE_METHODS)):
        raise ValueError("B02_SIGNED_NATIVE_SUITE")
    cancel = json.loads(get_bytes("b02-cancel-readback.json"))
    common = json.loads(get_bytes("field211-cancel.json"))
    before, ack, terminal, released = (cancel[k] for k in ("observed","ack","terminal","release"))
    job = before["jobId"]
    if (cancel["sourceCommit"]!=current["sourceCommit"] or cancel["apkSha256"]!=apk or cancel["run"]!=str(run)
            or not re.fullmatch("[a-f0-9]{64}",job) or before["stage"] not in active_report_stages or common["stageBeforeCancellation"]!=before["stage"]
            or any(row["jobId"]!=job for row in (ack,terminal,released,common))
            or any(row["requestId"]!=job or row["stage"]!="CANCELLED" for row in (ack,terminal))
            or ack["revision"]<=before["revision"] or terminal["revision"]<ack["revision"]
            or released["resourcesReleased"] is not True or released["privateTemporaryFilesCleaned"] is not True
            or common["releaseReceipt"]!=released or cancel["published"] is not False or common["published"] is not False
            or common["terminal"]!="CANCELLED" or terminal["mode"]!="FULL_REPORT"):
        raise ValueError("B02_CANCEL_DURABLE_USER_CONTROL")
    writer_case = "R341-B02-01-T02"
    admission = json.loads(get_bytes("b02-inherited-writer.json"))
    if (admission["case"] != writer_case or admission["sourceCommit"] != current["sourceCommit"]
            or admission["run"] != str(run) or admission["apkSha256"] != apk or admission["exitCode"] != 0
            or admission["before"] != admission["after"] or admission["after"]["apkSha256"] != apk
            or admission["after"]["versionCode"] != current["versionCode"]
            or admission["argv"] != json.loads(get_bytes(writer_case+"-argv.json"))
            or admission["traceSha256"] != digest(get_bytes(writer_case+"-native.log"))
            or admission["eventsSha256"] != digest(get_bytes(writer_case+"-events.json"))):
        raise ValueError("B02_INHERITED_WRITER_RELEASE_IDENTITY")
    for case,entry in report["cases"].items():
        raw=get_bytes("b02-"+case+".log")
        if entry["exitCode"]!=0 or digest(raw)!=entry["sha256"] or DEVICE_METHODS[case] not in " ".join(entry["argv"]):
            raise ValueError("B02_NATIVE_ORIGINAL:"+case)
    def reopen(document, filename, field, key="readback", nested=None):
        original=get_bytes(filename)
        if digest(original)!=document["rawSha256"] or document["exitCode"]!=0:
            raise ValueError("B02_STORAGE_ORIGINAL_BYTES:"+filename)
        verify_native_log(original)
        line,=re.findall(rb"^INSTRUMENTATION_STATUS: "+field.encode()+rb"=(.+)$",original,re.MULTILINE)
        value=json.loads(line)
        if nested:value=value[nested]
        if value!=document[key]:
            raise ValueError("B02_STORAGE_ORIGINAL_CONTENT:"+filename)
        return value

    for case,entry in report["cases"].items():
        verify_native_log(get_bytes("b02-"+case+".log"))
    compact=json.loads(get_bytes("b02-compaction-readback.json"))
    raw=get_bytes("b02-compaction-logcat.txt")
    if (compact["argv"]!=report["cases"]["compaction"]["argv"] or compact["apkSha256"]!=apk
            or compact["sourceCommit"]!=current["sourceCommit"] or str(compact["run"])!=str(run)
            or compact["rawSha256"]!=digest(raw) or compact["rows"]!=compaction_rows(raw,compact["scope"])
            or compact["recovered"]!=recovered_compaction_files(get_bytes("b02-compaction.log"),compact["rows"])
            or compact["recovered"]["source"]!=current["sourceCommit"]):
        raise ValueError("B02_OFFLINE_COMPACTION_ORIGINAL")
    startup=json.loads(get_bytes("b02-startup-attachment.json"))
    seed=reopen(startup["source"],"b02-startup-seed.log","r344Storage")
    member=get_bytes("b02-startup-member.bin")
    stats=startup["stats"]
    frames=get_bytes("b02-startup-closed.frames")
    closed_startup_frames(frames,seed)
    if (startup["closedSegment"]["sha256"]!=digest(frames) or stats["closedSegmentsAttached"]<1
            or startup["rejectedSegmentSha256"]!=digest(frames[:-1]+bytes([frames[-1]^1]))):
        raise ValueError("B02_STARTUP_EXPORTED_SEGMENT")
    line,=re.findall(rb"^INSTRUMENTATION_STATUS: r344Storage=(.+)$",get_bytes("b02-startup-missing.log"),re.MULTILINE)
    loss=json.loads(line)
    raw_report,=[r for r in json.loads(get_bytes("signed-report-readbacks.json"))["reports"] if
                    r["profile"]=="FULL_RAW" and r["sourceCommit"]==current["sourceCommit"]]
    if (startup["sourceCommit"]!=current["sourceCommit"] or startup["apkSha256"]!=apk or str(startup["run"])!=str(run)
            or seed["source"]!=current["sourceCommit"] or digest(member)!=seed["sha256"] or len(member)!=seed["bytes"]
            or startup["member"]["sha256"]!=seed["sha256"] or stats["attached"]<1 or stats["attached"]!=stats["hashVerified"]
            or raw_report["sha256"]!=startup["reportSha256"] or loss["phase"]!="STARTUP_MISSING"
            or loss["absent"]["hashVerified"]+1!=loss["present"]["hashVerified"]
            or loss["absent"]["referenced"]!=loss["present"]["referenced"] or loss["absent"]["attached"]!=0):
        raise ValueError("B02_STARTUP_ATTACHMENT_ORIGINALS")
    writer=json.loads(get_bytes("b02-writer-restart.json"))
    before=reopen(writer["before"],"persistBeforeProcessDeathAndRecordIndependentLoss.log","r344Storage","value")
    after=reopen(writer["after"],"recoverAfterProcessDeathAndDrainOriginal.log","r344Storage","value")
    if (before["session"]==after["session"] or before["source"]!=current["sourceCommit"]
            or after["source"]!=current["sourceCommit"] or before["eventSha256"]!=after["eventSha256"]
            or before["businessCount"]!=2 or after["businessCount"]!=2 or before["lossCount"]<1
            or before["lossCount"]!=after["lossCount"] or not before["lossRanges"]
            or before["lossRanges"]!=after["lossRanges"] or after["persisted"]["commit_outcome"]!="COMMITTED"):
        raise ValueError("B02_DEATH_LOSS_OR_BUSINESS_CHANGED")
    cases={"b02-table-growth":"retention","b02-deferred-replay":"deferred","b02-mutable-revision":"mutable",
           "b02-research-after-drain":"overflow","b02-full-raw-replacement":"full-raw-replacement",
           "b02-startup-upgrade":"startup-upgrade"}
    facts={}
    for name,case in cases.items():
        document=json.loads(get_bytes(name+".json"))
        if (document["sourceCommit"]!=current["sourceCommit"] or document["apkSha256"]!=apk
                or str(document["run"])!=str(run)):
            raise ValueError("B02_STORAGE_READBACK_IDENTITY:"+name)
        if case=="startup-upgrade":
            a=reopen(document["before"],"b02-seedPreviousStartupOriginals.log","r344StartupUpgrade")
            b=reopen(document["after"],"b02-reopenPreviousStartupAfterCover.log","r344StartupUpgrade")
            if (a["originalFrames"]!=b["originalFrames"] or len(set(a["originalFrames"]))!=17
                    or a["open"]!=b["open"] or a["owner"]!=b["owner"] or b["allFrames"]!=898 or b["interrupted"]!=1
                    or a["installedVersion"]>=b["installedVersion"] or document["afterInstall"]["apkSha256"]!=apk
                    or document["beforeInstall"]["uid"]!=document["afterInstall"]["uid"] or not b["sealed"]
                    or any(not re.fullmatch("[a-f0-9]{64}",r["sha256"]) or r["bytes"]<=0 for r in b["sealed"])):
                raise ValueError("B02_STARTUP_IN_PLACE_REOPEN")
        else:
            facts[case]=reopen(document,"b02-"+case+".log","field173Readback" if case=="overflow" else "r344Storage",
                               nested="readback" if case=="overflow" else None)
    d=facts["deferred"]
    g=facts["retention"]
    m=facts["mutable"]
    o=facts["overflow"]
    f=facts["full-raw-replacement"]
    if (d["actions"]!=1200 or d["numbers"]!=100 or d["slices"]<2 or not re.fullmatch("[a-f0-9]{64}",d["actionSpaceSha256"])
            or d["verifiedConsumerCursor"]!=d["issue"] or d["readableCombinations"]!=1200 or d["retiredActionRows"]<1 or d["afterPruneActionRows"]+d["retiredActionRows"]!=1200
            or not d["corruptColdRejected"] or d["actionArchiveBytes"]<=0 or d["deferredArchiveBytes"]<=0
            or set(d["rejections"])!={"changed-score","partial-cursor","missing-ack","changed-blob"}
            or g["insertEvents"]!=5016 or g["deleteEvents"]!=16 or g["pinnedCopies"]!=1 or g["retained"]!=5000
            or g["afterRollback"]!=5000 or g["dbBytes"]<=0 or m["sealedEvent"]==m["nextEvent"] or not m["corruptOriginalRejected"]
            or m["sealedOccurrences"]!=2 or m["nextOccurrences"]!=1 or m["openMinuteRows"]!=1 or o["verifiedOverflowEvents"]!=26
            or o["rows"]!=2 or o["depthBeforeResearch"]>=24 or not re.fullmatch("[a-f0-9]{64}",o["researchDatasetSha256"])
            or f["distinctSnapshots"]!=5 or f["protectedOriginals"]!=4 or f["phase"]!="COVERED_FAILURE_READY"
            or f["profileRejection"]!="REPORT_CLEANUP_PROFILE_OR_SNAPSHOT_MISMATCH" or f["leaseRejection"]!="REPORT_CLEANUP_ACTIVE_SHARE"):
        raise ValueError("B02_STORAGE_CASE_SEMANTICS")


def seed_startup_for_export(serial, output):
    from b01_report_cases import instrument_command, verify_native_log
    argv=instrument_command(serial,"R344B02StorageNativeTest#seedStartupAttachmentForSignedExport","R344-startup-"+uuid.uuid4().hex,real=True)
    proc=subprocess.run(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=420)
    (output/"b02-startup-seed.log").write_bytes(proc.stdout)
    proc.check_returncode()
    verify_native_log(proc.stdout)
    line,=re.findall(rb"^INSTRUMENTATION_STATUS: r344Storage=(.+)$",proc.stdout,re.MULTILINE)
    return dict(argv=argv,rawSha256=digest(proc.stdout),exitCode=proc.returncode,readback=json.loads(line))


def closed_startup_frames(raw,seed):
    offset=0
    open_tokens=set()
    frames=0
    target_closed=False
    while offset<len(raw):
        if offset+8>len(raw):
            raise ValueError("B02_STARTUP_TRUNCATED_FRAME")
        size,crc=struct.unpack_from(">II",raw,offset)
        offset+=8
        body=raw[offset:offset+size]
        if not 0<size<=2048 or len(body)!=size or zlib.crc32(body)!=crc:
            raise ValueError("B02_STARTUP_FRAME_CRC")
        row=json.loads(body)
        token=row["token"]
        if row["record"]=="BEGIN" and token not in open_tokens:
            open_tokens.add(token)
        elif row["record"]=="END" and token in open_tokens:
            open_tokens.remove(token)
            target_closed |= token==seed["token"] and row["attempt"]==seed["scope"]
        else:
            raise ValueError("B02_STARTUP_FRAME_PAIR")
        frames+=1
        offset+=size
    if open_tokens or not target_closed or frames!=seed["segmentFrames"] or len(raw)!=seed["segmentBytes"] or digest(raw)!=seed["segmentSha256"]:
        raise ValueError("B02_STARTUP_CLOSED_MEMBER_IDENTITY")
    return frames


def signed_startup_member(archive,seed,context,output):
    row=seed["readback"]
    manifest=json.loads(archive.read("source-manifest.json"))
    stats=manifest["startupFailureOriginalsR342"]
    entries=[json.loads(line) for line in archive.read("attachments.jsonl").splitlines() if line]
    failures=[r for r in entries if r["sourceKind"]=="R342_STARTUP_FAILURE"]
    segments=[r for r in entries if r["sourceKind"]=="R344_STARTUP_CLOSED_FRAMES"]
    witness,=[r for r in failures if r["sha256"]==row["sha256"]]
    body=archive.read(witness["logicalName"])
    closed,=[r for r in segments if r["sha256"]==row["segmentSha256"]]
    raw=archive.read(closed["logicalName"])
    closed_startup_frames(raw,row)
    changed=raw[:-1]+bytes([raw[-1]^1])
    try:
        closed_startup_frames(changed,row)
    except ValueError as error:
        if str(error)!="B02_STARTUP_FRAME_CRC":
            raise
    else:
        raise ValueError("B02_CHANGED_CLOSED_FRAME_ACCEPTED")
    (output/"b02-startup-closed.frames").write_bytes(raw)
    if (len(body)!=row["bytes"] or digest(body)!=row["sha256"] or stats["attached"]!=len(failures)
            or stats["hashVerified"]!=len(failures) or stats["closedSegmentsAttached"]!=len(segments)
            or stats["referenced"]!=stats["unavailable"]+stats["hashVerified"]):
        raise ValueError("B02_SIGNED_STARTUP_ATTACHMENT_MEMBERS")
    (output/"b02-startup-member.bin").write_bytes(body)
    write(output/"b02-startup-attachment.json",dict(context,source=seed,stats=stats,member=witness,closedSegment=closed,closedMembers=len(segments),
          rejectedSegmentSha256=digest(changed),
          sourceManifestSha256=digest(archive.read("source-manifest.json")),attachmentIndexSha256=digest(archive.read("attachments.jsonl"))))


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
    "compaction": "R344B02StorageNativeTest#recoverOfflineCompactionWithProtectedOriginal",
    "deferred": "R344B02StorageNativeTest#reopenDeferredActionsAndRejectAlteredProofs",
    "mutable": "R344B02StorageNativeTest#sealedTaskFaultOpensNewRevisionAndProtectsOpenMinute",
    "retention": "R344B02StorageNativeTest#preservesPinnedInputWhileAdvancingPastFiveThousand",
    "custody": "ReportSnapshotRecoveryR344Test#listsDistinctFailedSnapshotsWithoutRetiringAnyOriginal",
    "snapshot": "ReportSnapshotRecoveryR344Test#durableSnapshotStaysUsableBeforeAttachmentClosure",
    "overflow": "R343WriterRuntimeInstrumentedTest#fullMutableFaultTableAllowsVerifiedWriterOverflow",
    "startup-missing": "R344B02StorageNativeTest#keepMissingStartupBodyDistinctFromAttachedEvidence",
    "startup": "R343RuntimeRepairInstrumentedTest#repeatedStagesInOneAttemptKeepClosedAndOpenOriginals",
}


def recovered_compaction_files(raw, rows):
    line,=re.findall(rb"^INSTRUMENTATION_STATUS: r344Storage=(.+)$",raw,re.MULTILINE)
    observed=json.loads(line)
    files=observed["files"]
    if observed["phase"]!="OFFLINE_RECOVERY_FILES" or len(files)!=2 or {f["installed"] for f in files}!={True,False}:
        raise ValueError("B02_OFFLINE_RECOVERY_FILES")
    for f in files:
        row,=[r for r in rows if r["installed"]==f["installed"]]
        expected=row["rebuilt"] if f["installed"] else row["original"]
        size=row["activeBytes"] if f["installed"] else row["originalBytes"]
        if (f["sha256"],f["bytes"],f["rows"],f["protected"])!=(expected,size,row["rows"],row["protected"]):
            raise ValueError("B02_OFFLINE_RECOVERY_READBACK")
    return observed


def compaction_rows(raw,scope):
    pattern=(rb"R341_STORAGE_RECOVERY scope="+re.escape(scope.encode())+
             rb" candidateInstalled=(true|false) rows=(\d+) protectedOriginals=(\d+) activeBytes=(\d+) originalBytes=(\d+)"
             rb" original=([a-f0-9]{64}) rebuilt=([a-f0-9]{64})")
    rows=[dict(installed=m[0]==b"true",rows=int(m[1]),protected=int(m[2]),activeBytes=int(m[3]),
               originalBytes=int(m[4]),original=m[5].decode(),rebuilt=m[6].decode()) for m in re.findall(pattern,raw)]
    if (len(rows)!=2 or {r["installed"] for r in rows}!={True,False} or
            any(r["rows"]!=5000 or r["protected"]!=1 or not 0<r["activeBytes"]<r["originalBytes"] or
                r["originalBytes"]!=593920 or r["original"]!="af8fd88c5ecd3fccfa539e002547ae8316e7017c39d344b4bb73cf54e41e6055"
                or r["original"]==r["rebuilt"] for r in rows)):
        raise ValueError("B02_OFFLINE_COMPACTION_READBACK")
    return rows


def cancel_with_release_readback(driver, entry, build, originals):
    """Read the same UI cancellation after its owner consumes the transient command marker."""
    from report_interactions import ACTIVE_REPORT, ROOT, await_json, cancel_fresh
    observed = {}
    action = "取消未完成的完整报告"

    def document(path):
        return json.loads(driver.adb("shell", "cat", path))

    def observe_entry(label=None, *, launch):
        if label != action:
            return entry(launch=launch) if label is None else entry(label,launch=launch)
        pointer = document(ROOT+"/current-job.json")
        job = pointer["jobId"]
        if not re.fullmatch("[a-f0-9]{64}",job) or pointer["requestId"] != job:
            raise ValueError("B02_CANCEL_POINTER")
        state = document(ROOT+"/jobs/"+job+"/job.json")
        if state["jobId"] != job or state["requestId"] != job or state["mode"] != "FULL_REPORT" or state["stage"] not in ACTIVE_REPORT:
            raise ValueError("B02_CANCEL_ACTIVE_IDENTITY")
        pid = driver.adb("shell","pidof","com.starcore.research.r13:diagnostics").strip()
        if not re.fullmatch("[1-9][0-9]*",pid):
            raise ValueError("B02_CANCEL_WORKER")
        observed.update(jobId=job,stage=state["stage"],revision=state["revision"])
        try:
            return entry(label,launch=launch)
        finally:
            # The Activity may need the diagnostics owner's queue lock to persist its command.
            # Resume immediately after the actual UI action, before observing the acknowledgement.
            driver.adb("shell","kill","-CONT",pid,check=False)

    marker = None
    try:
        cancelled = cancel_fresh(driver,observe_entry)
        marker = cancelled["cancelMarker"]
    except RuntimeError as error:
        if not observed or str(error) != "Timed out waiting for "+ROOT+"/control-r69/cancel-"+observed["jobId"]+".json":
            raise
    job = observed["jobId"]
    directory = ROOT+"/jobs/"+job
    def cancelled_ack(row):
        return row.get("requestId")==job and row.get("jobId")==job and row.get("stage")=="CANCELLED"
    ack_path = ROOT+"/requests/"+job+".ack.json"
    try:
        ack = await_json(driver,ack_path,cancelled_ack,12)
    except RuntimeError:
        # A lost UI action may be retried only against the same still-active report.
        state = document(directory+"/job.json")
        if document(ROOT+"/current-job.json").get("jobId")!=job or state["jobId"]!=job or state["stage"] not in ACTIVE_REPORT:
            raise
        entry(action,launch=False)
        ack = await_json(driver,ack_path,cancelled_ack,120)
    release = await_json(driver,directory+"/cancel-receipt-r30.json",
                         lambda r:r.get("jobId")==job and r.get("resourcesReleased") is True,60)
    final = document(directory+"/job.json")
    if final["stage"]!="CANCELLED" or final["jobId"]!=job or final["requestId"]!=job or not release["privateTemporaryFilesCleaned"]:
        raise ValueError("B02_CANCEL_TERMINAL_READBACK")
    published=driver.adb("shell","if [ -e "+directory+"/delivery/index.json ] || [ -e "+directory+"/published.json ]; then echo YES; else echo NO; fi").strip()
    if published!="NO":
        raise ValueError("B02_CANCEL_UNEXPECTED_PUBLICATION")
    proof={"sourceCommit":build["sourceCommit"],"apkSha256":build["apkSha256"],"run":str(build["ciRun"]),
           "observed":observed,"ack":{k:ack[k] for k in ("jobId","requestId","stage","revision","reason")},
           "terminal":{k:final[k] for k in ("jobId","requestId","mode","stage","revision","lastReason")},
           "release":release,"uiAction":action,"published":False}
    if marker is not None:
        proof["observedMarker"]=marker
    write(originals/"b02-cancel-readback.json",proof)
    result={"jobId":job,"terminal":ack["stage"],"published":False,"stageBeforeCancellation":observed["stage"],
            "releaseReceipt":release}
    if marker is not None:
        result["cancelMarker"]=marker
    return result


def run_device(serial, build, output):
    from b01_report_cases import instrument_command, verify_native_log
    import base64
    if not re.fullmatch(r"emulator-\d+",serial) or subprocess.check_output(
            ["adb","-s",serial,"shell","getprop","ro.kernel.qemu"]).strip()!=b"1":
        raise ValueError("B02_DISPOSABLE_DEVICE_REQUIRED")
    source=build["sourceCommit"]
    context={"sourceCommit":source,"sourceTree":build["sourceTree"],"apkSha256":build["apkSha256"],
             "run":str(build["ciRun"]),"batch":"B02"}
    outcomes={}
    failures={}
    for case, method in DEVICE_METHODS.items():
        scope="R344-b02-"+uuid.uuid4().hex
        argv=instrument_command(serial,method,scope,real=case=="deferred")
        identity=base64.urlsafe_b64encode(json.dumps(dict(context,case=case)).encode()).decode()
        argv[-1:-1]=["-e","field173Context",identity]
        original=output/("b02-"+case+".log")
        try:
            proc=subprocess.run(argv,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=480)
            original.write_bytes(proc.stdout)
            proc.check_returncode()
            verify_native_log(proc.stdout)
            if case=="compaction":
                command=["adb","-s",serial,"logcat","-d","-v","brief","STARCORE_R341:I","*:S"]
                log=subprocess.check_output(command,timeout=30)
                selected=b"".join(line for line in log.splitlines(keepends=True) if scope.encode() in line and b"R341_STORAGE_RECOVERY" in line)
                (output/"b02-compaction-logcat.txt").write_bytes(selected)
                write(output/"b02-compaction-readback.json",dict(context,scope=scope,argv=argv,exitCode=proc.returncode,
                      logCommand=command,rawSha256=digest(selected),rows=compaction_rows(selected,scope),
                      recovered=recovered_compaction_files(proc.stdout,compaction_rows(selected,scope))))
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
        except subprocess.TimeoutExpired as exc:
            original.write_bytes(exc.stdout or b"")
            failures[case]={"error":"TIMEOUT","timeoutSeconds":exc.timeout,"argv":argv,
                            "outputSha256":digest(original.read_bytes())}
        except (OSError,RuntimeError,ValueError,KeyError,TypeError,subprocess.SubprocessError) as exc:
            failures[case]={"error":type(exc).__name__,"reason":str(exc),"argv":argv}
    try:
        writer_restart(serial,source,output)
    except (OSError,RuntimeError,ValueError,KeyError,TypeError,subprocess.SubprocessError) as exc:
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
