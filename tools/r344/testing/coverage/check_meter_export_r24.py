"""Offline, read-only A03 cross-check of a complete R24 export.

The optional exercise is specific to the isolated Android instrumentation test.
Its row and cell counts cannot authorize actions or establish future quality.
"""
import argparse
import collections
import hashlib
import json
import math
import pathlib
import re
import sqlite3
import zipfile

PREFIX = "MATRIX:R930:"
SU2 = "MATRIX:SU2:LEARNED_FACTOR_TEACHER_CHECKPOINT"
KINDS = ("NUMBER_POSITION_COMPATIBILITY", "CROSS_POSITION_FLOW")
MATRIX = """EVIDENCE_TEACHER STUDENT_ERROR FORWARD_REASONING REVERSE_REASONING COUNTERFACTUAL
FEEDBACK CONTRADICTION TEACHER_DIVERSITY TEMPORAL_PRECEDENCE INVARIANCE CAUSAL_SUPPORT
COUNTER_EVIDENCE RESIDUAL_MECHANISM NUMBER_POSITION_COMPATIBILITY CROSS_POSITION_FLOW
ACTION_UTILITY ALGORITHM_COMPLEMENTARITY EVOLUTION_CREDIT RESOURCE_EFFICIENCY""".split()
IDS = ({f"F{i:02}" for i in range(1, 25)} | {f"E{i:02}" for i in range(1, 17)}
       | {f"I{i:02}" for i in range(21)} | {PREFIX + k for k in MATRIX} | {SU2, "ATOMNET"})
OWNERS = {
    "F_FIT": "FoundryCampaignR26", "F_LIVE": "LivePoolR26",
    "E_FIT": "ExpertWorkshopR26", "E_AUDIT": "ExpertWorkshopR26", "E_PROPOSE": "StoreR27",
    "I_REPLAY": "StoreR27", "I_SHADOW": "LiveShadowsR27",
    "A_PUBLISH": "AtomNetPublicationR31", "A_FORECAST": "AtomNetRuntimeR30",
    "M_NATIVE": "ResearchEvolutionStoreR930", "M_TYPED": "MatrixTensorR30R1",
    "M_USAGE": "ResearchStoreR30R1", "S_CHECKPOINT": "MatrixStoreSU2", "S_GRADING": "MatrixStoreSU2"
}


def require(value, label):
    if not value:
        raise ValueError(label)


def sha(data):
    return hashlib.sha256(data.encode() if isinstance(data, str) else data).hexdigest()


def unique(pairs):
    obj = {}
    for k, v in pairs:
        require(k not in obj, "DUPLICATE_FIELD")
        obj[k] = v
    return obj


def decode(data):
    return json.loads(data, object_pairs_hook=unique)


def canonical(data):
    return json.dumps(data, sort_keys=True, allow_nan=False, separators=(",", ":"))


def totals(n, d, u, first, last):
    require(all(type(v) is int for v in (n, d, u, first)), "SQL_INTEGER")
    require(0 <= n <= d and u >= 0 and first > 0, "SQL_RANGE")
    require(last is None or type(last) is int and last >= 0, "SQL_LAST")
    require((u > 0) == bool(last), "CONSUMER_CLOCK")
    return dict(numerator=n, denominator=d, consumed=u, firstExecutionMs=first,
                lastConsumptionMs=last or None)


def counters(db, build):
    rows = collections.defaultdict(list)
    columns = ("capability,lane,build_id,num,den,used,first_ms,last_ms,"
               "all_num,all_den,all_used,all_first_ms,all_last_ms")
    seen = set()
    for key, lane, release, *values in db.execute(
            f"SELECT {columns} FROM r344_capability_meter ORDER BY capability,lane LIMIT 257"):
        require(key in IDS and lane in OWNERS, "UNREGISTERED")
        require(lane[:1] == ("S" if key == SU2 else key[:1]), "WRONG_FAMILY")
        require(re.fullmatch("[A-Za-z0-9_.-]{1,128}", release), "BUILD_FORMAT")
        require((key, lane) not in seen and len(seen) < 256, "UNIT_LIMIT")
        seen.add((key, lane))
        latest, all_time = totals(*values[:5]), totals(*values[5:])
        require(all(values[i] <= values[i+5] for i in range(3)), "LIFETIME")
        rows[key].append(dict(unit=lane, producer=OWNERS[lane], latestWriter=release,
                              current=latest if release == build else None, sinceInstrumentation=all_time))
    return rows


def match(report, db, build):
    objects = report["objectIndex"]["capabilities"]["objects"]
    require(len(objects) == len(IDS) == 82 and {r["id"] for r in objects} == IDS, "EXACT_82")
    chapter = report["chapters"][11]["capabilityRepairR32"]["rows"]
    roster = collections.Counter(item["id"] for item in chapter)
    require(all(roster[k] == 1 for k in IDS), "REPAIR_LINKS")
    sql = counters(db, build)
    result = []
    for obj in sorted(objects, key=lambda r: r["id"]):
        key = obj["id"]
        measured = obj["measuredR24"]
        stage = obj["capabilityStagesR344"]["evidenceR24"]
        require(canonical(stage["currentReleaseAndLifetime"]) == canonical(measured), "STAGE_LINK:" + key)
        units = sql.get(key, [])
        current = [v["current"] for v in units if v["current"] is not None]
        status = "MEASURED" if current else ("NO_EVENT_IN_CURRENT_BUILD" if units else "NO_MEASURED_EVENT")
        require(measured["build"] == build and measured["priorToInstrumentation"] == "UNKNOWN"
                and measured["source"] == "r344_capability_meter" and measured["status"] == status,
                "SCOPE:" + key)
        view = []
        for value in measured["units"]:
            require(value["fraction"] and value["consumer"], "UNIT_DESCRIPTION")
            view.append({k: v for k, v in value.items() if k not in ("fraction", "consumer")})
        require(canonical(view) == canonical(units), "COUNTERS:" + key)
        result.append(dict(id=key, status=status, units=units, reportedStage=stage["state"],
                           reportedBlocker=stage["blocker"], reportedNext=stage["next"],
                           reportedEffect=stage["effect"]))
    return result


def controls():
    rows, payload = [], "R30_REPLAY_DATASET_V2|202611220001|202611221200|1200"
    for i in range(1200):
        raw = hashlib.sha256(f"REPORT_MATRIX_CONTROL_R24|{i}".encode()).digest()
        order = sorted(range(10), key=lambda k: raw[k*2:k*2+2])
        payload += f"|20261122{i+1:04}:" + "".join(map(str, order)) + ":0"
        rows.append(order)
    return rows, sha(payload)


def verify_numbers(kind, values, rows):
    # The test supplies a single consecutive day. Training occupies the first
    # 840 positions. The producer uses the last 256 of the 360 selection rows.
    size = 10 if kind == KINDS[0] else 40
    for field in ("values", "present", "support"):
        require(len(values[field]) == 10 and all(len(row) == size for row in values[field]), field)
    require(values["presentCells"] == values["totalCells"] == size*10, "CELL_COUNT")
    require(values["qualityEffective"] is None, "NO_EFFECT_CLAIM")
    require(values["details"]["calendarIssues"] == 256 and values["details"]["formalRowsRead"] == 0,
            "SELECT_ONLY")
    greatest = 0.0
    for r in range(10):
        for c in range(size):
            if kind == KINDS[0]:
                expected = (1 + sum(row[c] == r for row in rows[-256:])) / 266
            else:
                lag = (1, 2, 5, 10)[c % 4]
                expected = sum(rows[i-lag][c//4] == rows[i][r] for i in range(944, 1200))/256 - 0.1
            value = values["values"][r][c]
            require(values["present"][r][c] is True and values["support"][r][c] == 256,
                    f"SUPPORT:{kind}:{r}:{c}")
            require(type(value) in (float, int) and math.isfinite(value) and abs(value - expected) <= 1e-12,
                    f"VALUE:{kind}:{r}:{c}")
            greatest = max(greatest, abs(value-expected))
    return dict(cells=10*size, maxAbsError=greatest)


def exercise(db, source):
    rows, dataset = controls()
    proof = {}
    for kind in KINDS:
        stored = db.execute("""
            SELECT s.payload_json,s.matrix_hash,s.analysis_run_id,s.present_cells
            FROM research_matrix_snapshot_r930 AS s
            JOIN r30r1_analysis_run AS r ON r.run_id=s.analysis_run_id AND s.matrix_hash=r.contract_hash
            JOIN r30r1_research_measure AS m ON m.run_id=r.run_id AND m.measure_key='MATRIX:'||s.kind
            WHERE s.kind=? AND s.bundle_hash=? AND r.source_commit=? AND r.status='COMMITTED'
              AND s.role='SELECT' AND s.input_stage='TYPED_RESEARCH' AND s.source_revision=24
              AND s.target_issue='202611221201' AND s.max_source_issue='202611221200'
              AND m.kind='MATRIX_'||s.kind AND m.parent_hash=s.graph_hash
              AND r.dataset_hash=s.bundle_hash AND r.source_revision=s.source_revision
              AND r.policy_hash=s.graph_hash AND r.role=s.role AND r.recorded_at=s.frozen_at
              AND s.created_at=s.frozen_at AND r.from_ordinal=r.through_ordinal
        """, (kind, dataset, source)).fetchall()
        require(len(stored) == 1, "ISOLATED_ORIGINAL:" + kind)
        payload, digest, run, count = stored[0]
        require(sha(payload) == digest and run == sha(f"MATRIX_TYPED_ORIGINAL_RUN1|{digest}|{source}"),
                "ORIGINAL_HASH")
        values = decode(payload)
        require(values["sourceCommitR24"] == source and values["datasetHash"] == dataset
                and values["sourceRevision"] == 24 and values["role"] == "SELECT"
                and values["inputThrough"] == "202611221200" and values["effectiveAfterIssue"] == "202611221201"
                and values["presentCells"] == count and values["policyHash"] == sha("SOURCE_ONLY"),
                "ORIGINAL_SCOPE")
        result = verify_numbers(kind, values, rows)
        counts = db.execute("""
            SELECT num,den,used,all_num,all_den,all_used FROM r344_capability_meter
            WHERE capability=? AND lane='M_TYPED'
        """, (PREFIX+kind,)).fetchall()
        require(counts == [(1, 1, 0, 1, 1, 0)], "RETRY_COUNTED_TWICE")
        proof[kind] = dict(result, matrix=digest, run=run, written=1, consumedByThisTest=0)
    return dict(scope="INSTRUMENTATION_CONTROL_ONLY", dataset=dataset, rows=len(rows), results=proof)


def check(path, digest, source, apk, version, control=False):
    require(re.fullmatch("[0-9a-f]{40}", source) and re.fullmatch("[0-9a-f]{64}", apk)
            and version > 0, "EXTERNAL_PINS")
    with path.open("rb") as f:
        h = hashlib.sha256()
        for chunk in iter(lambda: f.read(1024*1024), b""):
            h.update(chunk)
        require(h.hexdigest() == digest, "ARCHIVE_HASH")
        with zipfile.ZipFile(f) as z:
            require(len(set(z.namelist())) == len(z.namelist()), "DUPLICATE_FILE")
            snapshots = []
            for name in ("source-input-r24.json", "source-manifest.json"):
                pin = decode(z.read(name))
                require(pin["sourceCommit"] == source and pin["apkSha256"] == apk, "SOURCE_PIN")
                require(pin["reportProfile"] == "FULL_RAW_EVIDENCE" and pin["rawEvidenceIncluded"] is True,
                        "RAW_REQUIRED")
                snapshots.append((pin["snapshotSha256"], pin["snapshotBytes"]))
            size = z.getinfo("snapshot.db").file_size
            require(0 < size <= 512*1024*1024 and size == snapshots[0][1], "SNAPSHOT_SIZE_LIMIT")
            original = z.read("snapshot.db")
            require(snapshots[0] == snapshots[1] == (sha(original), len(original)), "SNAPSHOT_DIGEST")
            report = decode(z.read("R30_REPORT.json"))
    db = sqlite3.connect(":memory:")
    try:
        db.deserialize(original)
        db.execute("PRAGMA trusted_schema=OFF")
        db.execute("PRAGMA query_only=ON")
        require(db.execute("PRAGMA quick_check").fetchall() == [("ok",)], "SNAPSHOT_INTEGRITY")
        build = f"{version}-{source}"
        objects = match(report, db, build)
        details = exercise(db, source) if control else None
        return dict(source=source, apk=apk, version=version, archive=digest, snapshot=snapshots[0][0],
                    objects=objects, scope="CAPABILITY_COUNTERS_ONLY",
                    counts=collections.Counter(o["status"] for o in objects), exercise=details,
                    acceptance=False, independentFuture=False, formalPerformance=False)
    finally:
        db.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=pathlib.Path)
    parser.add_argument("--sha256", required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--apk", required=True)
    parser.add_argument("--version", type=int, required=True)
    parser.add_argument("--exercise", action="store_true")
    args = parser.parse_args()
    print(json.dumps(check(args.archive, args.sha256, args.source, args.apk, args.version, args.exercise),
                     ensure_ascii=False, indent=2, allow_nan=False))
