"""Compare the actual coverage lower-bound queries from the installed 211 and working tree."""
import json
import random
import re
import sqlite3
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PATH = "app/src/main/java/com/ethk3/novaonepro/RuntimeHealthLedgerR36.java"
BASE = "5c7f1b36eaee6036df280e85835bb0fb4ce0b40d"


def scope_sql(java):
    expr = java.split("static void readCoverageR342(", 1)[1].split("String scope = ", 1)[1].split(";", 1)[0]
    replacements = {"RuntimeEventLedgerR926.TABLE_EVENT": "event", "RuntimeObservationScopeR341.EVENT_SCOPE": "scope"}
    parts = re.split(r'\s*\+\s*(?=(?:[^"]*"[^"]*")*[^"]*$)', expr)
    return "".join(json.loads(p) if p.startswith('"') else replacements[p] for p in parts)


def main():
    original = scope_sql(subprocess.check_output(["git", "show", BASE + ":" + PATH], cwd=ROOT, text=True))
    current = scope_sql((ROOT / PATH).read_text())
    with sqlite3.connect(":memory:") as db:
        db.executescript("""
            CREATE TABLE event(event_id TEXT PRIMARY KEY, target_issue TEXT, game_code TEXT);
            CREATE TABLE scope(event_id TEXT PRIMARY KEY, release_id TEXT, source_commit TEXT, database_identity TEXT);
            CREATE INDEX event_target ON event(game_code, target_issue);
            CREATE INDEX r341_observation_release ON scope(release_id, source_commit, database_identity);
        """)
        rng=random.Random(344)
        for i in range(50000):
            target=(None if i%107==0 else '20260100000X' if i%103==0 else str(202601000000+rng.randrange(500)))
            db.execute('INSERT INTO event VALUES(?,?,?)',(str(i),target,str(i%3)))
            if i%97:
                db.execute('INSERT INTO scope VALUES(?,?,?,?)',(str(i),str(i%11),str(i%7),str(i%5)))
        db.execute("INSERT INTO scope VALUES('orphan','0','0','0')")
        db.execute('ANALYZE')
        empty=0
        for _ in range(100):
            scope=tuple(str(rng.randrange(n)) for n in (12,8,6,4))
            old=db.execute(original,scope).fetchone()
            new=db.execute(current,scope).fetchone()
            if old != new:
                raise AssertionError((scope,old,new))
            empty+=int(new[0] is None)
        plan=[r[3] for r in db.execute('EXPLAIN QUERY PLAN '+current,('0','0','0','0'))]
        assert 0<empty<100 and any('r341_observation_release' in row for row in plan)
        print(json.dumps(dict(sqlite=sqlite3.sqlite_version, rows=50000, parameterSets=100,
                              matchingEmpty=empty, matchingNonempty=100-empty, actualCurrentPlan=plan)))

if __name__ == "__main__":
    main()
