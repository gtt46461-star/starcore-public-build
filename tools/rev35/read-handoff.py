#!/usr/bin/env python3
"""Recompute the synthetic two-generation handoff from an independent SQLite handle."""
from __future__ import annotations

from hashlib import sha256
from pathlib import Path
import json
import math
import sqlite3
import sys

def require(ok, key):
    if not ok:
        raise ValueError(key)

def digest(data):
    return sha256(data.encode("utf-8") if isinstance(data, str) else data).hexdigest()

def field_hash(tag, *values):
    parts = list(map(str, values))
    return digest("CP9_DEV_ONE_TARGET_V1|" + tag + "".join(f"|{len(v)}#{v}" for v in parts))

def inspect(db):
    db.row_factory = sqlite3.Row
    def rows(sql, *params):
        return db.execute(sql, params).fetchall()

    def one(table, **where):
        matches = rows("SELECT * FROM " + table + " WHERE " +
                       " AND ".join(f"{k}=?" for k in where), *where.values())
        require(len(matches) == 1, "NON_UNIQUE_" + table)
        return matches[0]

    def check_version(stream, version):
        v = one("r24_dev_version", stream=stream, version=version)
        require(digest(v["model"]) == v["model_hash"], "MODEL_BYTES")
        require(digest(v["optimizer"]) == v["optimizer_hash"], "OPTIMIZER_BYTES")
        return v

    require([r[0] for r in rows("PRAGMA integrity_check")] == ["ok"], "INTEGRITY")
    require(not rows("PRAGMA foreign_key_check"), "REFERENCES")
    require(not rows("SELECT 1 FROM real_trade_ledger"), "AUTHORITY")
    scans = rows("SELECT * FROM r24_training_input_scan")
    require(len(scans) == len({r["task_id"] for r in scans}) == 2
            and len({r["input_hash"] for r in scans}) == 1
            and all(r["row_count"] == r["consumed"] == 1672 for r in scans), "PAGES")
    targets = rows("SELECT * FROM r35_analysis_binding ORDER BY target")
    require(len(targets) == 2, "BINDINGS")
    adjacent = targets[1]["planned"] == targets[0]["planned"]+60000
    if adjacent:
        require(targets[0]["target"] == targets[1]["base"],"ADJACENCY")
    decisions = []
    for b in targets:
        issue, p = b["target"], b["planned"]
        request = one("v57_analysis_request_r36", target_issue=issue)
        ack = one("r35_canonical_ack", target=issue)
        intent = one("r35_canonical_intent", target=issue)
        require(request["status"] == "CANONICAL_COMMITTED" and request["generation"] == b["generation"]
                and request["canonical_hash"] == intent["canonical"] == ack["canonical"]
                and b["history_hash"] == request["history_hash"], "CANONICAL")
        require(b["depth"] == 240 and p+4000 == b["cutoff"] and p+5000 == b["deadline"]
                and p <= b["received"] <= b["validated"] <= b["read_at"] < b["cutoff"]
                and b["frozen_at"] <= ack["end_wall"] <= ack["returned"] <= ack["read_at"] <= b["deadline"]
                and b["boot"] == ack["boot"] == intent["boot"] and ack["status"] == "DURABLE"
                and b["read_mono"] <= ack["end_mono"] <= ack["returned_mono"] <= ack["read_mono"]
                <= intent["stop_mono"], "TIMING")
        engines = rows("SELECT * FROM r35_engine_evidence WHERE target=?", issue)
        require(len(engines) == 5 and {r["group_id"] for r in engines if r["valid"] and
                r["history_hash"] == b["history_hash"]} == {"BREAK", "CYCLE", "DRIFT", "TREND", "WINDOW"}, "ENGINES")
        selected = one("v51_selected_action", target_issue=issue)
        auth = one("v51_decision_authorization", target_issue=issue)
        shadow = one("v57_shadow_observation_r35", target_issue=issue)
        draw = one("draws", issue=issue)
        k3 = [selected[k] for k in ("n1", "n2", "n3")]
        require(1 <= selected["position"] <= 10 and 1 <= k3[0] < k3[1] < k3[2] <= 10
                and all(selected[k] == shadow[k] for k in ("position", "n1", "n2", "n3", "authorization_hash"))
                and auth["authorization_hash"] == selected["authorization_hash"]
                and auth["decision_id"] == selected["decision_id"]
                and selected["decision_action"] == selected["lane"] == "SHADOW", "ACTION")
        actual = draw["n" + str(selected["position"])]
        task = one("v57_settlement_task_r36", target_issue=issue)
        terminal = one("r35_settlement_return", target=issue)
        require(task["status"] == terminal["status"] == "COMPLETED"
                and task["settlement_hash"] == terminal["revision"]
                and shadow["settled"] == 1 and shadow["actual_number"] == actual
                and shadow["hit_label"] == int(actual in k3), "SHADOW_SETTLEMENT")
        decisions.append(dict(issue=issue, acknowledgementMs=ack["read_at"]-p,
                              position=selected["position"], k3=k3, actual=actual, shadowHit=shadow["hit_label"]))
    streams = []
    anchors = rows("SELECT * FROM r24_dev_anchor ORDER BY mode")
    require(len(anchors) == 2 and {a["mode"] for a in anchors} == {"SOFTMAX_LINEAR", "MLP_D32_16_10"}, "LEARNERS")
    for a in anchors:
        stream = a["stream"]
        fit = one("r24_fit_evidence", artifact=a["artifact"])
        use = one("r24_fit_use", artifact=a["artifact"])
        current = check_version(stream,stream)
        require(fit["candidate"] == a["candidate"] and fit["train_n"] == 1051 and fit["validation_n"] == 120
                and fit["weights_changed"] and fit["optimizer_steps"] >= fit["selected_steps"] == current["steps"] > 0
                and fit["model"] == current["model_hash"] == use["model"] == a["model_hash"]
                and use["applied_issue"] == targets[0]["target"], "SELECTED_MODEL")
        sequence, updates, last = [], [], ""
        for r in rows("SELECT * FROM r24_dev_receipt WHERE stream=? ORDER BY target", stream):
            issue = r["target"]
            if last:
                require(one("draws",issue=issue)["open_time"] == one("draws",issue=last)["open_time"]+60000, "GAP")
            last = issue
            sequence.append(issue)
            require(current["version"] == r["prior"] and current["steps"] == r["before_steps"]
                    and current["model_hash"] == r["before_hash"], "PREDECESSOR")
            if not r["updates"]:
                require(r["kind"] == "HISTORY_NO_PREDRAW" and r["before_hash"] == r["after_hash"]
                        and r["version"] == r["prior"] and r["actual"] is None
                        and not rows("SELECT 1 FROM r24_dev_predraw WHERE stream=? AND target=?",stream,issue), "NO_BACKFILL")
                continue
            f = one("r24_dev_predraw", stream=stream, target=issue)
            read = one("r24_dev_readback", stream=stream, target=issue)
            draw = one("draws", issue=issue)
            pred = one("r958_frozen_predraw", candidate_id=use["frozen"], target_issue=issue)
            require(f["version"] == r["prior"] and f["captured"] < f["deadline"] <= draw["open_time"]
                    and f["record_hash"] == pred["record_hash"] and (updates or use["record_hash"] == pred["record_hash"])
                    and (not updates or updates[-1]["verifiedAt"] <= f["captured"]), "VERSION_CONSUMPTION")
            if adjacent and updates:
                early = one("r35_canonical_ack",target=issue)
                require(early["read_at"] < updates[-1]["verifiedAt"] <= f["captured"],"CLOCK_SEPARATION")
            feature = field_hash("PREDRAW", stream, issue, f["version"], current["model_hash"], f["features"],
                                 f["input_hash"], f["record_hash"], f["probabilities"], f["mask"])
            require(feature == f["frame_hash"] == r["frame"], "FRAME")
            p = list(map(float,f["probabilities"].split(",")))
            y = draw["n"+str(a["position"])]
            require(len(p)==10 and all(0<=x<=1 for x in p) and abs(sum(p)-1)<1e-9 and y==r["actual"]
                    and abs(-math.log(max(1e-15,p[y-1]))-r["predraw_loss"])<1e-10
                    and abs(r["gradient_loss"]-r["predraw_loss"])<1e-10, "LOSS")
            actual = draw["n"+str(pred["position"])]
            label = digest(f"R958_EVAL_LABEL|{pred['record_hash']}|{r['settlement']}|{actual}")
            require(pred["settled"]==1 and pred["settlement_hash"]==r["settlement"]
                    and label==pred["label_hash"] and pred["proof_error"]=="" and pred["hit"]==
                    int(actual in [pred[k] for k in ("n1","n2","n3")]), "FROZEN_LABEL")
            current = check_version(stream, r["version"])
            version = field_hash("VERSION",stream,issue,r["prior"],r["receipt"],current["model_hash"],current["optimizer_hash"])
            proof = field_hash("PUBLISHER_READBACK",a["candidate"],stream,issue,version,
                               r["receipt"],current["model_hash"],current["optimizer_hash"],current["steps"])
            require(proof==read["readback_hash"] and version==r["version"]==read["version"]
                    and read["source_receipt"] == r["receipt"] == current["receipt"]
                    and r["after_hash"] == current["model_hash"] != r["before_hash"]
                    and current["steps"]==r["after_steps"]==r["before_steps"]+1
                    and read["scope"]=="DEVELOPMENT_ONLY", "PUBLICATION")
            updates.append(dict(issue=issue, steps=current["steps"], loss=r["predraw_loss"], verifiedAt=read["verified_at"]))
        head = one("r24_dev_head",stream=stream)
        require(head["version"]==current["version"] and head["generation"]==len(sequence)
                and head["train_n"]==len(updates)==2 and head["state"]=="ACTIVE"
                and [u["issue"] for u in updates]==[b["target"] for b in targets], "HEAD")
        streams.append(dict(kind=a["mode"],training=fit["train_n"],validation=fit["validation_n"],
                            executedSteps=fit["optimizer_steps"],selectedSteps=fit["selected_steps"],
                            updates=updates,noPrediction=len(sequence)-2))
    return dict(scope="SDK34_NATIVE_SQLITE_SYNTHETIC_OFFLINE",real=0,adjacent=adjacent,decisions=decisions,learners=streams)

if __name__ == "__main__":
    path=Path(sys.argv[1]).resolve(strict=True)
    with sqlite3.connect(path.as_uri()+"?mode=ro",uri=True) as db:
        print(json.dumps(inspect(db),indent=2))
