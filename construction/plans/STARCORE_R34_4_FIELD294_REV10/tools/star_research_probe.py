#!/usr/bin/env python3
"""Run the 296 SQL selectors on synthetic inputs; does not attest Android or model replay."""
import argparse
import hashlib
import json
import re
import sqlite3
from pathlib import Path

def literal(expression, substitutions=None):
    for key, value in (substitutions or {}).items():
        expression = expression.replace('"+' + key + '+"', value)
    return json.loads(expression)

def raw_select(source, start, constants=None):
    match = re.search(r'rawQuery\(("' + re.escape(start) + r'.*?"),(?:null|new String\[\]\{)', source)
    if not match:
        raise ValueError(start)
    return literal(match.group(1), constants)

def hashof(value):
    return hashlib.sha256(value.encode()).hexdigest()

def run(root):
    src = root / "app/src/main/java/com/ethk3/novaonepro"
    teachers = (src / "r952/EvolutionTeachersCP12.java").read_text()
    improvement = (src / "strategyv2/ImprovementStoreR31.java").read_text()
    sql = raw_select(teachers, "SELECT f.candidate_id,f.structural_hash", {"ResearchEvaluationRunR967.ALL": "r967_frozen_candidate_all"})
    db = sqlite3.connect(":memory:")
    db.executescript("""
      CREATE TABLE r967_frozen_candidate_all(candidate_id TEXT PRIMARY KEY,structural_hash TEXT UNIQUE,model_hash TEXT,
        trained_until_issue TEXT,created_issue TEXT,learner_id TEXT,ast TEXT,model_payload TEXT);
      CREATE TABLE r958_frozen_predraw(candidate_id TEXT,target_issue TEXT,record_hash TEXT,context_hash TEXT,captured_at INTEGER,
        PRIMARY KEY(target_issue,candidate_id));
      CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,state TEXT);
      CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER);
    """)
    cutoff = "202612060430"
    def add_model(frozen, learner, targets, model):
        # Minimal query projection. No rows here claim successful model or PIT replay.
        ast_suffix = 'AST3:{"fixture":true,"position":1,"version":3}'
        db.execute("INSERT OR IGNORE INTO r952_candidate VALUES(?,?)", (learner, "OBSERVING"))
        db.execute("INSERT INTO r967_frozen_candidate_all VALUES(?,?,?,?,?,?,?,?)", (
            frozen, hashof(frozen), hashof(model), "202612060400", "202612060401", learner, ast_suffix, model))
        for target in targets:
            db.execute("INSERT INTO r958_frozen_predraw VALUES(?,?,?,?,?)", (frozen, target, hashof(frozen+target),
                         hashof(frozen+"input"+target), 1000))
    def get():
        return db.execute(sql, ('%,"position":1,"version":3}',cutoff,cutoff)).fetchall()
    add_model("freezeA","alpha",["202612060423","202612060425"],"numeric-A")
    add_model("freezeB","bravo",["202612060424"],"numeric-B")
    db.executemany("INSERT INTO draws VALUES(?,?)", [("202612060423",0),("202612060424",0),("202612060425",1)])
    current = [(r[0],r[4]) for r in get()]
    clean = dict(db.execute("SELECT issue,dirty FROM draws"))
    assert current == [("freezeA","202612060425"),("freezeB","202612060424")]
    assert len([r for r in current if clean[r[1]]==0])==1 and clean["202612060423"]==0
    first = {"selected":current,"passed_draw_clean_precheck":1,"older_clean_witness_outside_query":"freezeA@202612060423"}
    db.executescript("DELETE FROM r967_frozen_candidate_all;DELETE FROM r958_frozen_predraw;DELETE FROM r952_candidate;")
    add_model("freeze1","alpha",["202612060428"],"numeric-v1")
    add_model("freeze2","alpha",["202612060429"],"numeric-v2")
    add_model("freeze3","bravo",["202612060427"],"numeric-v3")
    lookup=dict(db.execute("SELECT candidate_id,learner_id FROM r967_frozen_candidate_all"))
    picked=[r for r in get()][:2]
    assert len({r[1] for r in picked})==2 and [lookup[r[0]] for r in picked]==["alpha","alpha"]
    second={"first_two_frozen_ids":[r[0] for r in picked],"first_two_distinct_freeze_hashes":2,
            "first_two_distinct_learners":1,"next_available_different_learner":"bravo"}

    # Build the actual two table schemas and the no-replace behavior from the production source.
    for name in ("registration","claim"):
        row=re.search(r'sql\.add\(("CREATE TABLE IF NOT EXISTS r31_improvement_'+name+r'\(.*?")\);',improvement)
        db.execute(literal(row.group(1)))
    pick=raw_select(improvement,"SELECT r.segment_key,r.registration_json,r.registration_hash,r.window_to")
    write=literal(re.search(r'batch\.add\(("INSERT OR IGNORE INTO r31_improvement_claim .*?"),p.segment',improvement).group(1))
    db.execute("INSERT INTO r31_improvement_registration VALUES(?,?,?,?,?,?,?,?,?,?)",(
        "S","experiment","task","P","C",720,1439,1,"{}","reg-hash"))
    assert [row[0] for row in db.execute(pick)]==["S"]
    db.execute(write,("S",'{"status":"PROVISIONAL","reason":"ORIGINAL_NOT_SETTLED"}',"hash-a","evidence-a",5,10,2))
    # Same query checked after a later input revision. The query does not read revisions or latest freeze labels.
    after=[r[0] for r in db.execute(pick)]
    db.execute(write,("S",'{"status":"recomputed engineering fixture"}',"hash-b","evidence-b",6,11,3))
    saved=json.loads(db.execute("SELECT claim_json FROM r31_improvement_claim WHERE segment_key='S'").fetchone()[0])
    assert not after and saved["status"]=="PROVISIONAL"
    third={"before_first_claim":["S"],"after_late_source_revision":after,"after_second_insert":saved}
    return {"scope":"296 actual source SQL + synthetic selection and persistence projections, no full Android or teacher witness replay",
        "teacher_latest_witness":first,"teacher_lineage":second,"late_pair_selection":third}

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('source',type=Path)
    print(json.dumps(run(p.parse_args().source),ensure_ascii=False,indent=2))
