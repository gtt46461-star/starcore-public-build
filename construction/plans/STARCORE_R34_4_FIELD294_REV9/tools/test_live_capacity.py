#!/usr/bin/env python3
"""Exercise two SQLite boundaries using SQL from the immutable 296 Git object."""
import argparse
import hashlib
import json
import re
import sqlite3
import subprocess
import tempfile
from pathlib import Path

PIN = "3d1743718be7905fd700856f6a336e26afe9f7c9"
BASE = "app/src/main/java/com/ethk3/novaonepro/"
ROLLING = BASE + "r952/RollingLearnerR343.java"
NAMES = {
    "VERSION": "research_rolling_version_r343",
    "EVENT": "research_rolling_event_r343",
    "DrawDependencyInputCP12.SOURCE": "draw_dependency_source_cp12",
    "DbHelper.TABLE_R36_SETTLEMENT_TASK": "v57_settlement_task_r36",
}
TOKEN = re.compile(r'"(?:[^"\\]|\\.)*"|[A-Za-z_][A-Za-z0-9_.]*')


def require(condition, message):
    if not condition:
        raise ValueError(message)


def sql(source, anchor, method):
    lines = [line for line in source.splitlines() if anchor in line]
    require(len(lines) == 1, "ambiguous SQL anchor: " + anchor)
    tail = lines[0].split(method + "(", 1)[1]
    values = []
    while True:
        match = TOKEN.match(tail)
        require(match is not None, "unsupported Java SQL expression: " + tail[:50])
        part = match.group()
        values.append(json.loads(part) if part.startswith('"') else NAMES[part])
        tail = tail[match.end():].lstrip()
        if not tail.startswith("+"):
            require(tail.startswith((",", ")")), "incomplete SQL expression")
            return "".join(values)
        tail = tail[1:].lstrip()


def append_event(db, target, settlement, completed):
    draw = hashlib.sha256(("fixture-draw:" + target).encode()).hexdigest()
    receipt = hashlib.sha256(f"{target}|{draw}|{settlement}|{completed}".encode()).hexdigest()
    db.execute("INSERT INTO " + NAMES["EVENT"] + " VALUES(?,?,?,?,?)",
               (target, draw, settlement, completed, receipt))


def recovery_case(source):
    # The projection supplies only real query columns. The fixture contains no Android outputs.
    db = sqlite3.connect(":memory:")
    terminal = NAMES["DbHelper.TABLE_R36_SETTLEMENT_TASK"]
    draw = NAMES["DrawDependencyInputCP12.SOURCE"]
    db.execute(f"CREATE TABLE {terminal}(target_issue TEXT PRIMARY KEY, settlement_hash TEXT, completed_at INTEGER, status TEXT)")
    db.execute(f"CREATE TABLE {draw}(issue TEXT PRIMARY KEY, dirty INTEGER)")
    db.execute(sql(source, '"+EVENT+"(target_issue TEXT PRIMARY KEY,draw_hash', "execSQL"))
    select = sql(source, "t.target_issue>COALESCE((SELECT MAX(target_issue)", "rawQuery")
    issues = [f"2026120603{i:02}" for i in range(20, 24)]
    for t in issues:
        db.execute(f"INSERT INTO {terminal} VALUES(?,?,1,'COMPLETED')", (t, "settled-" + t))
        db.execute(f"INSERT INTO {draw} VALUES(?,0)", (t,))
    append_event(db, issues[0], "settled-" + issues[0], 1)
    first = db.execute(select).fetchone()
    require(first and first[0] == issues[-1], "296 did not take latest")
    append_event(db, *first)
    require(db.execute(select).fetchone() is None, "296 did not skip older uncovered issues")

    # Bounded repair model; application must also validate source/hash and calendar continuity.
    owed = (f"SELECT t.target_issue,t.settlement_hash,t.completed_at FROM {terminal} t JOIN {draw} d "
            "ON d.issue=t.target_issue AND d.dirty=0 WHERE t.status='COMPLETED' AND t.completed_at>0 "
            f"AND NOT EXISTS (SELECT 1 FROM {NAMES['EVENT']} e WHERE e.target_issue=t.target_issue) "
            "ORDER BY t.target_issue LIMIT 1")
    missing = []
    while (row := db.execute(owed).fetchone()):
        missing.append(row[0])
        append_event(db, *row)
    require(missing == issues[1:3] and db.execute(owed).fetchone() is None, "repair model")
    db.close()
    return {"source_selected": first[0], "source_next": None, "unrecorded_recovered_by_model": missing}


def append_version(db, statement, candidate, bound):
    db.execute("INSERT INTO r952_candidate VALUES(?)", (candidate,))
    version = "v-" + candidate
    cutoff = "202612060323"
    db.execute(statement, (version, candidate, "", cutoff, "202612060001", "ast-" + candidate,
                           "p-" + candidate, json.dumps({"requiresOriginal": bound}), "i-" + candidate,
                           1, b"x", 300, "202612060001", "202612060300", "202612060301",
                           cutoff, 1, "prefix-" + candidate, 1, 1))


def admission_case(source, directory, guarded):
    name = "guarded" if guarded else "296"
    dbs = [sqlite3.connect(directory / (name + ".db"), isolation_level=None) for _ in range(2)]
    db = dbs[0]
    try:
        for connection in dbs:
            connection.execute("PRAGMA foreign_keys=ON")
        db.execute("CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY)")
        db.execute(sql(source, '"+VERSION+"(version_id TEXT PRIMARY KEY,candidate_id', "execSQL"))
        db.execute(sql(source, "CREATE UNIQUE INDEX IF NOT EXISTS r343_rolling_one_active", "execSQL"))
        count = sql(source, '"+VERSION+" WHERE state IN(\'FEATURES\',\'TRAINING\')",null)){c.moveToFirst();if(c.getInt(0)>=MAX_ACTIVE)', "rawQuery")
        select_protocol = sql(source, 'SELECT protocol_json FROM "+VERSION+" WHERE state', "rawQuery")
        statement = sql(source, 'INSERT INTO "+VERSION+"(version_id,candidate_id,predecessor', "execSQL")
        cap = int(re.search(r'INPUT_LIMIT=512<<10,MAX_ACTIVE=(\d+);', source).group(1))
        require(cap == 4, "unexpected 296 limit")

        for idx in range(cap - 1):
            append_version(db, statement, str(idx), False)

        def counts(connection):
            active = connection.execute(count).fetchone()[0]
            bound = sum(json.loads(row[0])["requiresOriginal"] for row in connection.execute(select_protocol))
            return active, bound

        before = [counts(c) for c in dbs]
        require(before == [(3, 0), (3, 0)], "both readers should see free capacity")
        for index, c in enumerate(dbs):
            c.execute("BEGIN IMMEDIATE")
            active, bound = counts(c)
            if not guarded or (active < cap and bound == 0):
                append_version(c, statement, "bound-" + str(index), True)
            c.execute("COMMIT")
        after = counts(db)
        require(after == ((4, 1) if guarded else (5, 2)), "unexpected final capacity")
        return {"both_preflights": before, "committed_active_and_bound": after}
    finally:
        for connection in dbs:
            connection.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", default=".", help="Git repository containing application 296")
    args = parser.parse_args()
    source = subprocess.check_output(["git", "-C", args.repo, "show", PIN + ":" + ROLLING], text=True)
    # Verify that the production write checks queue capacity and BYTES rather than rolling slot count.
    commit = source.split('runAtomicWrite("R343_ROLLING_PLAN",tx->{', 1)[1].split("},false);", 1)[0]
    for fragment in ["writeWaitReasonR343(", "queueHasCapacityR343(", "INSERT INTO "]:
        require(fragment in commit, "source write anchor " + fragment)
    require("MAX_ACTIVE" not in commit and "requiresOriginal" not in commit, "unexpected slot guard")
    require("return c.getLong(0)<ResearchTaskQueueR967.MAX_ACTIVE;" in source, "queue guard changed")
    with tempfile.TemporaryDirectory() as temporary:
        root = Path(temporary)
        print(json.dumps({"commit": PIN, "scope": "HOST_SQL_BOUNDARY_WITH_SYNTHETIC_ROWS",
                          "296_admission": admission_case(source, root, False),
                          "transaction_guard_model": admission_case(source, root, True),
                          "296_recovery": recovery_case(source)}, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
