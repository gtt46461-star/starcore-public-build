"""Read-only regression fixture for the reported 414 research snapshot.

Run python3 check_creation.py path/to/STARCORE_FULL_REPORT.zip.
This replays two bounded SQL contracts using synthetic rows. It neither starts
Android nor authenticates models. No SQL from the ZIP is executed.
"""
import argparse
import collections
import hashlib
import json
from pathlib import Path
import sqlite3
import zipfile

REVISION = "e60d20a39ad3fcd6173761779d892e885d47242a"
ARCHIVE = "a6800c0bb8ec40815801bc364f5182e8aacac5c66918952a488eb50ace44fe59"


def check(value, expected, name):
    if value != expected:
        raise ValueError(f"{name}: expected {expected!r}, observed {value!r}")


def sql_checks(z):
    """Match known DDL as text, then use trusted local constants only."""
    ddl = {}
    for n in z.namelist():
        if n.startswith("catalog-") and n.endswith(".jsonl"):
            with z.open(n) as f:
                for line in f:
                    row = json.loads(line)
                    if row.get("kind") == "schema_sql_chunk":
                        ddl[row["name"]] = ddl.get(row["name"], "") + row["text"]
    epoch = "CREATE TABLE r24_retention_read_epoch(source TEXT PRIMARY KEY NOT NULL,token TEXT)"
    check(ddl["r24_retention_read_epoch"], epoch, "epoch")
    db = sqlite3.connect(":memory:", isolation_level=None)
    try:
        db.execute("PRAGMA recursive_triggers=OFF")
        db.execute(epoch)
        db.execute("CREATE TABLE r26_evolution(id TEXT PRIMARY KEY, accepted INTEGER)")
        for i, event in enumerate(("INSERT", "UPDATE", "DELETE"), 1):
            name = f"r24_source_r26_evolution_{i}"
            expected = (f"CREATE TRIGGER {name} AFTER {event} ON r26_evolution BEGIN UPDATE "
                        "r24_retention_read_epoch SET token=NULL WHERE source='r26_evolution' "
                        "AND token IS NOT NULL; END")
            check(ddl[name], expected, name)
            db.execute(expected)
        db.executemany("INSERT INTO r24_retention_read_epoch VALUES(?,?)",
                       [("r26_evolution", "old"), ("other", "old")])

        def tokens():
            return list(db.execute("SELECT token FROM r24_retention_read_epoch ORDER BY source"))

        db.execute("BEGIN")
        db.execute("INSERT INTO r26_evolution VALUES('test',0)")
        check(tokens(), [("old",), (None,)], "insert invalidation")
        db.execute("ROLLBACK")
        check(tokens(), [("old",), ("old",)], "rollback")
        db.execute("INSERT INTO r26_evolution VALUES('test',0)")
        db.execute("UPDATE r24_retention_read_epoch SET token='new' WHERE source='r26_evolution'")
        db.execute("INSERT OR IGNORE INTO r26_evolution VALUES('test',0)")
        check(tokens(), [("old",), ("new",)], "ignored duplicate")
        db.execute("UPDATE r26_evolution SET accepted=1 WHERE id='test'")
        check(tokens(), [("old",), (None,)], "update invalidation")
        db.execute("CREATE TABLE research_action_v2(action_id TEXT PRIMARY KEY,state TEXT,child_id TEXT)")
        db.execute("INSERT INTO research_action_v2 VALUES('a','WAIT_FUTURE','b')")
        query = ("SELECT a.action_id FROM research_action_v2 a WHERE a.state='WAIT_FUTURE' "
                 "AND a.child_id IS NOT NULL AND a.action_id>? AND NOT EXISTS(SELECT 1 "
                 "FROM r24_result_origin_rejection x WHERE x.action_id=a.action_id AND x.retry_at>?) "
                 "ORDER BY a.action_id LIMIT 1")
        try:
            db.execute(query, ("", 1))
        except sqlite3.OperationalError as exc:
            check("no such table: r24_result_origin_rejection" in str(exc), True, "missing schema")
        else:
            raise ValueError("missing schema was not rejected")
        db.execute("CREATE TABLE r24_result_origin_rejection(action_id TEXT NOT NULL,original TEXT NOT NULL,"
                   "reason TEXT NOT NULL,first_at INTEGER NOT NULL,retry_at INTEGER NOT NULL,attempts INTEGER NOT NULL,"
                   "PRIMARY KEY(action_id,original))")
        check(db.execute(query, ("", 1)).fetchone(), ("a",), "result lookup")
        db.execute("INSERT INTO r24_result_origin_rejection VALUES('a','v','reason',1,10,1)")
        check(db.execute(query, ("", 2)).fetchone(), None, "cooldown")
        check(db.execute(query, ("", 10)).fetchone(), ("a",), "cooldown ended")
    finally:
        db.close()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("zip", type=Path)
    path = p.parse_args().zip
    digest = hashlib.sha256()
    with path.open("rb") as f:
        for buf in iter(lambda: f.read(1024 * 1024), b""):
            digest.update(buf)
    check(digest.hexdigest(), ARCHIVE, "414 fixture archive SHA-256")
    with zipfile.ZipFile(path) as z:
        def read(file):
            with z.open(file) as f:
                return json.load(f)

        check(read("source-manifest.json")["sourceCommit"], REVISION, "source commit")
        sections = {s["sectionId"]: s for s in read("R26_REPORT.json")["sections"]}
        train = sections["TRAINING"]["metrics"]
        check(collections.Counter(t["status"] for t in train),
              {"BLOCKED_WARM_NUMERICAL_ABI_PRESERVED": 50, "READY": 1}, "R26 candidates")
        check([(t["cursor"], t["dev_n"], t["val_n"]) for t in train if t["status"] == "READY"],
              [(0, 0, 0)], "ready progress")
        ev = sections["EVOLUTION"]["metrics"][0]
        check([ev[k] for k in ("attempts", "structuralCandidates", "behaviorNovel",
                               "researchAccepted", "verifiedImprovements")], [51, 10, 0, 0, 0], "evolution")
        check(any("CANONICAL_TRIGGER_REQUIRES_EXPLICIT_OWNER_PLAN:r26_evolution" in s
                  for s in sections["R27_03_CONTINUOUS_RUNTIME"]["stuckTasks"]), True, "owner")
        d = read("DIAGNOSTIC_SCOPE.json")
        tables = {x["table"]: x["rows"] for x in d["tables"]}
        evidence = {x["table"]: x for x in d["recentEvidence"]}
        missing = {k for k, v in evidence.items() if v.get("status") == "MISSING_SCHEMA"}
        check(missing, {"r24_typed_" + k for k in ("scan", "status", "retry", "edge", "repeat")}
              | {"r24_result_origin_rejection"}, "schema")
        for k in missing:
            check(k in tables, False, k)
        for k in ("r24_seed_index", "r24_rule_candidate", "r24_rule_compile", "r24_factor_arm",
                  "r24_fit_evidence", "r24_dev_head", "r24_dev_receipt", "r24_study_development",
                  "r30r1_proposal", "r30r1_consume", "r27_generation", "r27_lineage"):
            check(tables[k], 0, k)
        check([tables[k] for k in ("research_atom_spec_v2", "research_molecule_seed_v2",
                                   "r24_rule_design", "r30r1_analysis_run", "r30r1_research_measure")],
              [25350, 1303, 20, 187, 967], "research count")
        wheel = evidence["r24_rule_turn"]["rows"][0]
        check([int(wheel[k]) for k in ("pulse", "revision", "dispatch")], [0, 0, 0], "rule wheel")
        check([(int(x["consumed"]), int(x["row_count"])) for x in evidence["r24_training_input_scan"]["rows"]],
              [(128, 1672)] * 2, "scanned rows")
        rows = read("UPGRADE_DIAGNOSIS.json")["capabilityRepairR32"]["rows"]
        charts = {x["id"]: x for x in rows if x["group"] == "researchCharts"}
        check((len(charts), sum(int(x["currentSourceProducedFrames"]) for x in charts.values()),
               sum(int(x["actualSourceConsumptionReceipts"]) for x in charts.values())),
              (18, 53, 0), "current charts")
        m = read("STRATEGY_MATRICES.json")["matrixInventoryR34"]["rows"]
        check((len(m), sum(x["retainedSnapshotPresent"] for x in m),
               sum(x["retainedSnapshotCount"] for x in m), sum(x["consumed"] for x in m)),
              (20, 4, 25, 0), "matrices")
        sql_checks(z)
    print("414_SNAPSHOT_MATCH | RETENTION_TRIGGER_SQL_REPLAY_OK | RESULT_LOOKUP_SQL_REPLAY_OK")
    print("Scope: historical fixture and isolated SQLite contracts only. No Android acceptance or quality claim.")


if __name__ == "__main__":
    main()
