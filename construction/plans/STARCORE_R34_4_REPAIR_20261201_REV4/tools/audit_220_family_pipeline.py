#!/usr/bin/env python3
"""Recompute the historical 220 cohort and both metric status columns from the verified export."""
import argparse
import hashlib
import json
import io
import shutil
import tempfile
import zipfile
from collections import Counter
from pathlib import Path

MEMBERS = {
    "DIAGNOSTIC_SCOPE.json": "87aec7f49b29270690241d184c0df7e65bc95361da45df0d501a4efff17b93cc",
    "R30_REPORT.json": "88863d8acdf31cf79a33156aa4a77960d9baea09db70c5943e0ac977e23598cb",
}

def load_member(directory, name):
    path = directory / name
    with path.open("rb") as source:
        sha = hashlib.sha256()
        for block in iter(lambda: source.read(1 << 20), b""):
            sha.update(block)
        if sha.hexdigest() != MEMBERS[name]:
            raise ValueError("unexpected 220 member digest: " + name)
        source.seek(0)
        return json.load(source)

def unique(rows, key):
    result = {row[key]: row for row in rows}
    if len(result) != len(rows):
        raise ValueError("duplicate key: " + key)
    return result

def audit(directory):
    scope = load_member(directory, "DIAGNOSTIC_SCOPE.json")
    report = load_member(directory, "R30_REPORT.json")
    tables = unique(scope["recentEvidence"], "table")
    def complete(name):
        item = tables[name]
        if item["complete"] is not True or len(item["rows"]) != item["exportedRows"] or item["exportedRows"] != item["totalRows"]:
            raise ValueError("incomplete original: " + name)
        return item["rows"]
    actions = unique(complete("research_action_v2"), "action_id")
    candidates = unique(complete("r952_candidate"), "candidate_id")
    protocols = unique(complete("research_training_protocol_v2"), "candidate_id")
    tasks = unique(complete("v57_research_task_r967"), "task_id")
    recoveries = unique(complete("research_training_recovery_r343"), "candidate_id")
    families = []
    for family in complete("research_family_creation_cp12"):
        cid = family["candidate_id"]
        action = actions[family["action_id"]]
        candidate = candidates.get(cid)
        protocol = protocols.get(cid)
        recovery = recoveries.get(cid)
        item = {
            "family": family["family"], "sourceIssue": family["source_issue"], "variant": family["variant"],
            "creationState": family["state"], "candidateId": cid, "actionId": action["action_id"],
            "operator": action["operator"], "actionType": action["action_type"], "actionState": action["state"],
            "actionLastError": action["last_error"], "astHash": family["ast_hash"],
            "candidateState": candidate["state"] if candidate else None,
            "trainingProtocol": None, "historicalTasks": [], "recovery": None,
        }
        if candidate and (candidate["structural_hash"] != family["ast_hash"] or action["child_id"] != cid):
            raise ValueError("candidate/action/original mismatch: " + cid)
        if protocol:
            if not candidate or protocol["ast_hash"] != candidate["structural_hash"]:
                raise ValueError("protocol mismatch: " + cid)
            item["trainingProtocol"] = {key: protocol[key] for key in (
                "protocol_hash", "input_hash", "train_first", "train_last", "train_n", "embargo_issue",
                "validation_first", "validation_last", "validation_n", "registered_issue")}
        for task in tasks.values():
            if task["kind"] == "TRAIN_CANDIDATE" and task["candidate_id"] == cid:
                if (not protocol or task["authority_ref"] != action["action_id"] or
                    (task["stream_seq"], task["input_hash"]) != (protocol["protocol_hash"], protocol["input_hash"])):
                    raise ValueError("TRAIN binding mismatch: " + task["task_id"])
                item["historicalTasks"].append({key: task[key] for key in ("task_id","status","attempt_count","last_error")})
        if recovery:
            failed = tasks[recovery["failed_task_id"]]
            successor = tasks[recovery["successor_task_id"]]
            if (failed["candidate_id"] != cid or successor["candidate_id"] != cid
                or recovery["action_id"] != action["action_id"] or not protocol
                or recovery["protocol_hash"] != protocol["protocol_hash"]
                or recovery["ast_hash"] != family["ast_hash"] or recovery["input_hash"] != protocol["input_hash"]):
                raise ValueError("recovery binding mismatch: " + cid)
            item["recovery"] = {k: recovery[k] for k in ("receipt_hash","failed_task_id","successor_task_id")}
        families.append(item)
    metrics = {m["id"]: {"status":m["status"],"r31EvaluationStatus":m["r31Evaluation"]["status"]}
               for m in unique(report["metricResults"],"id").values()}
    return {
        "scope":"HISTORICAL_220_SNAPSHOT_ONLY", "snapshotSha256":scope["snapshotSha256"],
        "sourceCommit":scope["sourceCommit"], "memberSha256":MEMBERS, "families":families,
        "allActionOperators":dict(Counter(a["operator"] for a in actions.values())),
        "taskKinds":dict(Counter(t["kind"] for t in tasks.values())),
        "developmentReceipts":len(complete("research_development_receipt_v2")),
        "actionResultBindings":len(complete("research_action_result_binding_cp12")),
        "rollingEvents":len(complete("research_rolling_event_r343")),
        "rollingVersions":len(complete("research_rolling_version_r343")),
        "metrics":metrics, "metricStatusCounts":dict(Counter(v["status"] for v in metrics.values())),
        "r31EvaluationStatusCounts":dict(Counter(v["r31EvaluationStatus"] for v in metrics.values())),
    }

def audit_input(source):
    if source.is_dir():
        return audit(source)
    if source.stat().st_size != 19_650_830:
        raise ValueError("unexpected 220 outer size")
    original = source.read_bytes()
    if hashlib.sha256(original).hexdigest() != "adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf":
        raise ValueError("unexpected 220 outer digest")
    with zipfile.ZipFile(io.BytesIO(original)) as outer:
        names = [n for n in outer.namelist() if n.split("/")[-1] == "STARCORE_FULL_REPORT.zip"]
        if len(names) != 1:
            raise ValueError("expected exactly one inner 220 report")
        inner_bytes = outer.read(names[0])
    with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(io.BytesIO(inner_bytes)) as inner:
        directory = Path(tmp)
        for name in MEMBERS:
            with inner.open(name) as member, (directory / name).open("wb") as dest:
                shutil.copyfileobj(member, dest)
        return audit(directory)

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path, help="original 220 delivery ZIP or directory containing both original JSON members")
    args = parser.parse_args()
    print(json.dumps(audit_input(args.report), ensure_ascii=False, indent=2))
