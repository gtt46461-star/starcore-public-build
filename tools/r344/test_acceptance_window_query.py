"""Compare both production acceptance-window queries on the same immutable fixture."""
import collections
import json
import platform
import re
import sqlite3
import subprocess
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OWNER = "app/src/main/java/com/ethk3/novaonepro/RuntimeAttemptObservabilityR926.java"
BASE = "0913044f00ad8696862f0e2a0cbe3caa1529b29e"
EVENT = "v57_runtime_event_r926"


def query(source):
    expression = re.search(r"String ACCEPTANCE_WINDOW\s*=([^;]+);", source).group(1)
    return "".join(EVENT if token == "EVENTS" else json.loads(token)
                   for token in re.split(r"\s+\+\s+", expression.strip()))


def run():
    old = query(subprocess.check_output(["git", "show", BASE + ":" + OWNER], cwd=ROOT, text=True))
    new = query((ROOT / OWNER).read_text())
    db = sqlite3.connect(":memory:")
    db.executescript(f"""
        CREATE TABLE {EVENT}(seq INTEGER PRIMARY KEY,attempt_id TEXT,event_type TEXT,
                             game_code TEXT,target_issue TEXT,created_at INTEGER);
        CREATE INDEX idx_r926_event_issue ON {EVENT}(game_code,target_issue,seq);
        CREATE INDEX idx_r926_event_attempt ON {EVENT}(attempt_id,seq);
        CREATE TABLE v57_attempt_resource_r927(attempt_id TEXT,started_at INTEGER,status TEXT);
        CREATE INDEX resource_attempt ON v57_attempt_resource_r927(attempt_id,started_at);
        CREATE TABLE v57_prediction_timing_r925(attempt_id TEXT,release_code INTEGER,sample_class TEXT);
    """)
    observations = {}

    def compare(label, args):
        samples = []
        for sql in (old, new):
            start = time.monotonic()
            rows = list(db.execute(sql, args))
            samples.append((rows, round((time.monotonic()-start)*1000, 2),
                            [r[3] for r in db.execute("EXPLAIN QUERY PLAN "+sql, args)]))
        lhs, rhs = samples
        assert collections.Counter(lhs[0]) == collections.Counter(rhs[0]), label
        assert list(dict.fromkeys(r[0] for r in lhs[0])) == list(dict.fromkeys(r[0] for r in rhs[0])), label
        observations[label] = {"rows":len(rhs[0]), "originalMs":lhs[1], "currentMs":rhs[1],
                               "originalPlan":lhs[2], "currentPlan":rhs[2]}
        return rhs[0]

    assert not compare("empty", ("g", 1, 222))
    def events():
        for seq in range(1, 923709):
            game = "rare" if seq < 8192 and seq % 37 == 0 else "g"
            typ = ("REQUESTED", "CANONICAL", "REQUESTED", "REJECTED", "STARTED")[seq % 5]
            yield (seq, "" if seq % 97 == 0 else str(seq % 1123), typ, game, str(seq % 149), seq)
    db.executemany(f"INSERT INTO {EVENT} VALUES(?,?,?,?,?,?)", events())
    db.executemany("INSERT INTO v57_attempt_resource_r927 VALUES(?,?,?)",
                   ((str(i % 1122), i, (None,"CANONICAL_COMMITTED","LOST")[i%3]) for i in range(17724)))
    db.executemany("INSERT INTO v57_prediction_timing_r925 VALUES(?,?,?)",
                   ((str(i % 1100), 221+i%2, "WARM_MONOTONIC" if i%5 else None) for i in range(2752)))
    db.execute("ANALYZE")
    for name, game, since in (("longTail", "g", 1), ("sparseGame", "rare", 1000),
                              ("recentRelease", "g", 923631), ("absent", "x", 1)):
        compare(name, (game, since, 222))
    db.set_progress_handler(lambda: 1, 50)
    try:
        list(db.execute(new, ("g", 1, 222)))
    except sqlite3.OperationalError as error:
        assert error.sqlite_errorcode == sqlite3.SQLITE_INTERRUPT
        observations["interrupted"] = str(error)
    else:
        raise AssertionError("expected SQLite cancellation")
    finally:
        db.set_progress_handler(None, 0)
    assert db.execute("SELECT 37").fetchone() == (37,)
    db.execute("DROP TABLE v57_attempt_resource_r927")
    try:
        list(db.execute(new, ("g", 1, 222)))
    except sqlite3.OperationalError as error:
        assert "no such table" in str(error)
        observations["missingResource"] = str(error)
    else:
        raise AssertionError("missing dependency accepted")
    print(json.dumps({"sqlite":sqlite3.sqlite_version, "machine":platform.machine(),
                      "fixtureRows":[923708,2752,17724], "observations":observations}))


if __name__ == "__main__":
    run()
