#!/usr/bin/env python3
"""Execute the original source SQL against SQLite. Distinct targets isolate the two cases."""
import argparse
import json
import re
import sqlite3
from pathlib import Path

def cases(source):
    root=source/"app/src/main/java/com/ethk3/novaonepro/strategyv2"
    def literals(filename, prefix):
        code=(root/filename).read_text()
        return [s for s in re.findall(r'"([^"\n]*)"',code) if s.startswith(prefix)]
    db=sqlite3.connect(":memory:")
    for table in ("r27_live_frozen","r27_opportunity"):
        ddl,=literals("SchemaR27.java","CREATE TABLE IF NOT EXISTS "+table+"(")
        db.execute(ddl)
    normal,late=literals("LiveShadowsR27.java","INSERT OR REPLACE INTO r27_opportunity(")
    roll,=literals("LiveShadowsR27.java","UPDATE r27_opportunity SET settled=")
    def settled(ordinal,policy,status):
        db.execute("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",(policy,ordinal,str(ordinal),1,bytes(80),1,2,3,1,status,1,2,1,3))
    def state(ordinal):
        return list(db.execute("SELECT scheduled,frozen,acted,settled,deadline_missed FROM r27_opportunity WHERE target_ordinal=?",(ordinal,)).fetchone())
    db.execute(normal,(100,"100",2,2,2,1))
    for name in ("p1","p2"): settled(100,name,"LIVE_SHADOW")
    db.execute(roll,(100,100)); before=state(100)
    db.execute(late,(100,"100",1,1,4)); after=state(100)
    db.execute(normal,(101,"101",1,1,1,1)); settled(101,"p1","LIVE_SHADOW")
    for name in ("o1","o2"): settled(101,name,"OBSERVE")
    db.execute(roll,(101,101))
    return {"columns":["scheduled","frozen","acted","settled","deadline_missed"],"beforeLateAdditionalPolicy":before,"afterLateAdditionalPolicy":after,
        "previousFrozenRowsStillPresent":db.execute("SELECT count(*) FROM r27_live_frozen WHERE target_ordinal=100").fetchone()[0],
        "oneScheduledPlusTwoObservationRows":state(101),"sqliteVersion":sqlite3.sqlite_version}

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("source",type=Path);p.add_argument("--out",type=Path,required=True);a=p.parse_args()
    a.out.write_text(json.dumps(cases(a.source),sort_keys=True,indent=2)+"\n")
