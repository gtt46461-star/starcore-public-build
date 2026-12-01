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
