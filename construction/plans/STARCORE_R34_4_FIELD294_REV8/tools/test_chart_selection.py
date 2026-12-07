#!/usr/bin/env python3
"""Exercise the 296 research-view and workbench selectors against host SQLite."""
import argparse
import json
import re
import sqlite3
import subprocess
from pathlib import Path

COMMIT = "3d1743718be7905fd700856f6a336e26afe9f7c9"
PACKAGE = "app/src/main/java/com/ethk3/novaonepro/"


def source(repo, name):
    return subprocess.check_output(
        ["git", "-C", str(repo), "show", f"{COMMIT}:{PACKAGE}{name}.java"],
        text=True,
    )


def concatenate(expression, variables):
    """Expand only Java string literals and the specifically supplied expressions."""
    tokens = iter(re.findall(r'"(?:[^"\\]|\\.)*"|\+|[^"+\s]+', expression))
    pieces = []
    for token in tokens:
        if token.startswith('"'):
            pieces.append(json.loads(token))
        elif token in variables:
            pieces.append(variables[token])
        else:
            raise ValueError(f"Unexpected Java concatenation term {token!r}")
        if next(tokens, None) not in (None, "+"):
            raise ValueError("Unexpected Java expression")
    return "".join(pieces)


def selectors(repo):
    context = source(repo, "strategyv2/ResearchContextR30R1")
    workbench = source(repo, "ResearchWorkbenchRepositoryR30R1")
    journal = source(repo, "strategyv2/ResearchSourceJournalR31")
    pin = source(repo, "strategyv2/ResearchInputPinR30R1")

    def match(pattern, java):
        found = re.search(pattern, java, re.S)
        if found is None:
            raise ValueError(f"Required 296 source expression is missing: {pattern}")
        return found.group(1)

    fence = concatenate(match(r'captureSql\(String a\)\{return (.*?);', journal), {"a": "r"})
    affected_body = match(r'affectedSql\(String a\)\{(.*?)\n    \}', journal)
    bindings = {"a": "r", "fence": fence}
    for name, expression in re.findall(r',(range|pin|online)=(.*?)(?=,\w+=|;)', affected_body):
        bindings[name] = concatenate(expression, bindings)
    affected = concatenate(match(r'return (.*?);', affected_body), bindings)
    predicate = concatenate(
        match(r'validRunSql\(String alias\).*?return (.*?);', pin),
        {"alias": "r", "ResearchSourceJournalR31.affectedSql(alias)": affected},
    )
    expression = match(r'\bString sql=("SELECT m\.measure_key.*?);', context)
    marker = 'ResearchInputPinR30R1.validRunSql("r")'
    if expression.count(marker) != 1:
        raise ValueError("Original pin expression changed")
    research = concatenate(expression.replace(marker, "pinPredicate"), {"pinPredicate": predicate})
    ui = concatenate(
        match(r'\bString sql = ("WITH wanted\(view_id\).*?);', workbench),
        {"values": "(?)"},
    )
    return research, ui


def run(repo):
    research, ui = selectors(repo)
    db = sqlite3.connect(":memory:")
    db.executescript("""
        CREATE TABLE r30r1_analysis_run(run_id PRIMARY KEY, dataset_hash, source_revision INTEGER,
            source_commit, role, status, recorded_at INTEGER, from_ordinal INTEGER,
            through_ordinal INTEGER, summary_json, contract_hash);
        CREATE TABLE r30r1_research_measure(run_id,measure_key,kind,payload_json);
        CREATE TABLE r30r1_chart_cache(view_id,run_id,frame_id,updated_at INTEGER);
        CREATE TABLE r31_pin_source_fence(run_id,event_seq);
        CREATE TABLE r31_source_event(operation,new_ordinal,old_ordinal,event_seq,source_name,member_set);
        CREATE TABLE r31_source_member(member_set,operation,ordinal);
        CREATE TABLE tested_scope(run_id PRIMARY KEY,parent,available_at INTEGER);
        CREATE TABLE expected_head(view_id PRIMARY KEY,run_id);
    """)

    def add(run_id, parent, dataset, stamp, updated, ready=True):
        body = json.dumps({"parentHash": parent, "usableResearchProduct": ready})
        db.execute("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                   (run_id, dataset, 7, COMMIT, "SELECT", "COMMITTED", stamp, 1, 90, body, "fixture"))
        db.execute("INSERT INTO r30r1_research_measure VALUES(?,?,?,?)",
                   (run_id, "R05", "FAILURE_PRESCRIPTION", body))
        db.execute("INSERT INTO r30r1_chart_cache VALUES(?,?,?,?)",
                   ("R05", run_id, run_id, updated))
        db.execute("INSERT INTO tested_scope VALUES(?,?,?)", (run_id, parent, stamp))

    add("A-good", "A", "D-current", 100, 100)
    add("B-good", "B", "D-current", 101, 101)
    add("old-late-cache", "A", "D-old", 50, 999)
    db.execute("INSERT INTO expected_head VALUES('R05','B-good')")
    query_parameters = ("D-current", 7, COMMIT)

    def old_research():
        return [row[2] for row in db.execute(research, query_parameters)]

    # Example of a parent-specific causal selector. Keep the latest admissible *for this parent*.
    # This fixture adds a scoped index; the Android implementation must also verify original hashes,
    # ABI, role, pin, expiry, revocation and read-back within the actual release transaction.
    scoped_sql = """
        SELECT r.run_id,m.payload_json FROM r30r1_analysis_run r
        JOIN r30r1_research_measure m ON m.run_id=r.run_id
        JOIN tested_scope s ON s.run_id=r.run_id
        WHERE m.measure_key='R05' AND m.kind='FAILURE_PRESCRIPTION'
          AND r.dataset_hash=? AND r.source_revision=? AND r.source_commit=?
          AND r.status='COMMITTED' AND r.role='SELECT' AND s.parent=? AND s.available_at<=?
          AND r.through_ordinal<? ORDER BY s.available_at DESC,r.run_id DESC LIMIT 1
    """

    def proposal(parent, at, target=91):
        row = db.execute(scoped_sql, query_parameters + (parent, at, target)).fetchone()
        if row is None:
            return None
        body = json.loads(row[1])
        if body["parentHash"] != parent or not body["usableResearchProduct"]:
            return None  # Do not resurrect a superseded older product for this parent.
        return row[0]

    def proposed_page():
        row = db.execute("""
            SELECT c.frame_id FROM expected_head h
              JOIN r30r1_analysis_run r ON r.run_id=h.run_id
              JOIN r30r1_chart_cache c ON c.run_id=r.run_id AND c.view_id=h.view_id
            WHERE h.view_id='R05' AND r.dataset_hash=? AND r.source_revision=?
              AND r.source_commit=? AND r.status='COMMITTED' AND r.role='SELECT'
            ORDER BY c.updated_at DESC,c.frame_id LIMIT 1
        """, query_parameters).fetchone()
        return row[0] if row else None

    checks = {}
    def check(name, actual, expected):
        if actual != expected:
            raise AssertionError(f"{name}: {actual!r} != {expected!r}")
        checks[name] = actual

    check("296_candidates_before_Java_validation", old_research(), ["B-good"])
    check("parent_A_same_domain", proposal("A", 102), "A-good")
    check("parent_B_same_domain", proposal("B", 102), "B-good")
    check("before_B_available", proposal("B", 100), None)
    check("through_matches_action_rejected", proposal("A", 102, 90), None)
    old_page = db.execute(ui, ("R05", COMMIT)).fetchone()
    check("296_UI_pinned_frame", old_page, ("R05", "old-late-cache"))
    check("current_UI_dataset_and_expected_head", proposed_page(), "B-good")
    db.execute("DELETE FROM expected_head")
    check("absent_current_head_not_current", proposed_page(), None)
    add("A-not-usable", "A", "D-current", 103, 103, ready=False)
    check("296_newest_unusable_displaces_other_parent", old_research(), ["A-not-usable"])
    check("parent_A_current_product_rejected", proposal("A", 104), None)
    check("parent_B_other_parent_does_not_shadow", proposal("B", 104), "B-good")
    db.close()
    print(json.dumps({"scope": "HOST_SQLITE_SOURCE_SELECTION_ONLY", "source": COMMIT,
                      "sqlite": sqlite3.sqlite_version, "observations": checks},
                     ensure_ascii=False, indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, required=True,
                        help="Git checkout containing the audited 296 application commit")
    run(parser.parse_args().source)
