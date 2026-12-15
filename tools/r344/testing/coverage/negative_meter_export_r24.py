"""Destructive counterexamples in memory only, after full original readback."""
import argparse
import copy
import json
import pathlib
import sqlite3
import zipfile

from check_meter_export_r24 import check, controls, decode, exercise, KINDS, match, require, verify_numbers


def verify(path, digest, source, apk, version, control=False):
    original = check(path, digest, source, apk, version, control)
    with zipfile.ZipFile(path) as z:
        report = decode(z.read("R30_REPORT.json"))
        raw = z.read("snapshot.db")
    build = f"{version}-{source}"
    rejected = []

    def reject(name, run, expected):
        try:
            run()
        except ValueError as fail:
            require(str(fail).startswith(expected), name + "_UNEXPECTED_REJECTION:" + str(fail))
            rejected.append(name)
            return
        raise AssertionError("UNDETECTED:" + name)

    db = sqlite3.connect(":memory:")
    try:
        db.deserialize(raw)
        db.execute("PRAGMA trusted_schema=OFF")
        changed = copy.deepcopy(report)
        rows = changed["objectIndex"]["capabilities"]["objects"]
        rows[-1] = rows[0]
        reject("duplicate capability", lambda: match(changed, db, build), "EXACT_82")
        changed = copy.deepcopy(report)
        item = changed["objectIndex"]["capabilities"]["objects"][0]
        scope = item["capabilityStagesR344"]["evidenceR24"]["currentReleaseAndLifetime"]
        scope["build"] = "1-replaced"
        reject("one role changed", lambda: match(changed, db, build), "STAGE_LINK")
        item["measuredR24"]["build"] = "1-replaced"
        reject("both roles changed", lambda: match(changed, db, build), "SCOPE")
        reject("previous build", lambda: match(report, db, "1-"+source), "SCOPE")
        changed = copy.deepcopy(report)
        rows = changed["chapters"][11]["capabilityRepairR32"]["rows"]
        rows[:] = [row for row in rows if row["id"] != "I00"]
        reject("lost repair row", lambda: match(changed, db, build), "REPAIR_LINKS")
        if control:
            rows, _ = controls()
            for kind in KINDS:
                data, = db.execute("SELECT payload_json FROM research_matrix_snapshot_r930 WHERE kind=?"
                                   " AND source_revision=24 AND target_issue='202611221201'", (kind,)).fetchone()
                for key, value, reason in (("values", 0.7654321, "VALUE:"),
                                           ("present", False, "SUPPORT:"), ("support", 255, "SUPPORT:")):
                    frame = decode(data)
                    frame[key][-1][-1] = value
                    reject(kind + "/" + key, lambda: verify_numbers(kind, frame, rows), reason)
            db.execute("UPDATE r344_capability_meter SET den=den+1,all_den=all_den+1 WHERE lane='M_TYPED'")
            reject("retry counted again", lambda: exercise(db, source), "RETRY_COUNTED_TWICE")
            reject("snapshot ahead of report", lambda: match(report, db, build), "COUNTERS")
            db.rollback()
        require(match(report, db, build) == original["objects"], "ORIGINAL_CHANGED")
    finally:
        db.close()
    return dict(archive=digest, isolated=True, rejected=rejected, source=source)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=pathlib.Path)
    parser.add_argument("--sha256", required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--apk", required=True)
    parser.add_argument("--version", type=int, required=True)
    parser.add_argument("--exercise", action="store_true")
    args = parser.parse_args()
    print(json.dumps(verify(args.archive, args.sha256, args.source, args.apk, args.version, args.exercise),
                     indent=2))
