"""Exercise the upgrade readback using SQLite and an intentionally lost ledger row."""
import json
import shutil
import sqlite3
import tempfile
from pathlib import Path
from upgrade_readback import KEYS, verify

with tempfile.TemporaryDirectory() as work:
    before, after = [Path(work)/name for name in ("before.sqlite","after.sqlite")]
    with sqlite3.connect(before) as db:
        for name,cols in KEYS.items():
            db.execute("CREATE TABLE "+name+"("+",".join(cols)+")")
            db.execute("INSERT INTO "+name+" VALUES("+",".join("?" for _ in cols)+")",tuple(range(1,len(cols)+1)))
        db.execute("CREATE TABLE v57_batch34_alpha_ledger_r930(family,initial_alpha,global_index)")
        db.execute("INSERT INTO v57_batch34_alpha_ledger_r930 VALUES('test',0.05,17)")
    shutil.copyfile(before,after)
    success=verify(before,after)
    failures=[]
    for table in KEYS.keys() | {"v57_batch34_alpha_ledger_r930"}:
        shutil.copyfile(before,after)
        with sqlite3.connect(after) as db:
            if table=="v57_batch34_alpha_ledger_r930":
                db.execute("UPDATE "+table+" SET global_index=0")
            else:
                db.execute("DELETE FROM "+table)
        try:
            verify(before,after)
        except ValueError as exc:
            failures.append(str(exc))
        else:
            raise AssertionError(table)
    print(json.dumps({"scope":"HOST_SQLITE_FIXTURE","preserved":len(success["tables"]),"rejected":sorted(failures)}))
