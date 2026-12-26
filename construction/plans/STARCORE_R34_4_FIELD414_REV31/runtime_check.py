#!/usr/bin/env python3
"""Read-only evidence replay for the named 414 diagnostic snapshot. Python 3.9+."""
from collections import Counter
from contextlib import nullcontext
from hashlib import sha256
from pathlib import Path
import argparse
import json
import re
import zipfile

SNAP = "1732b9e47ee922615e8393de852d653fa877fc903bc946a900392e61567d0917"
COMMIT = "e60d20a39ad3fcd6173761779d892e885d47242a"


def require(ok, msg):
    if not ok:
        raise ValueError(msg)


def suffix(draws, base, at):
    # Same-day 414 incident only. Before reaching midnight we must hit the known gap.
    frames = []
    for k in range(int(base), int(base) - 240, -1):
        row = draws.get(str(k))
        require(str(k)[:8] == base[:8] and k % 10000, "cross-day resolver required")
        if not row or int(row["dirty"]) or not 0 < int(row["first_seen_at"]) <= at:
            break
        values = [int(row["n%d" % n]) for n in range(1, 11)]
        require(sorted(values) == list(range(1, 11)), "invalid permutation")
        frames.append(str(k) + ":" + "".join(str(x) + "," for x in values) + ";")
    return len(frames), sha256("".join(reversed(frames)).encode()).hexdigest()


def audit(read):
    manifest = json.loads(read("source-manifest.json"))
    cohort = json.loads(read("runtime-opportunity-cohort.json"))
    d = json.loads(read("DIAGNOSTIC_SCOPE.json"))
    require(manifest["sourceCommit"] == d["sourceCommit"] == cohort["scope"]["sourceCommit"] == COMMIT
            and manifest["snapshotSha256"] == d["snapshotSha256"] == cohort["scope"]["sqlWatermark"] == SNAP,
            "expected the 414 incident snapshot")
    tables = {r["table"]: r for r in d["recentEvidence"]}

    def full(name):
        obj = tables[name]
        require(obj["complete"] is True and len(obj["rows"]) == obj["totalRows"], "incomplete " + name)
        return obj["rows"]

    draws = {r["issue"]: r for r in full("draws")}
    require(len(draws) == 5000, "draw uniqueness")
    out = {"scope": "414 forensic replay only, not Android acceptance"}
    pit = out["pit"] = {}
    for row in cohort["rows"]:
        if row["request"] != "OBSERVED":
            continue
        a = row["analysisRequestR342"]
        bound_at, = [v["wallAt"] for v in row["effects"] if v["event"] == "HISTORY_BOUND"]
        require(a["request_at"] <= bound_at <= a["finished_at"] < a["deadline_at"], "request ordering")
        n0, _ = suffix(draws, a["base_issue"], a["request_at"])
        n, digest = suffix(draws, a["base_issue"], bound_at)
        require(digest == a["history_hash"], "PIT history mismatch")
        pit[row["target"]] = dict(request_seen_suffix=n0, bound_suffix=n,
            history_hash_verified=True, cycle_lt_24=n < 24, status=a["status"],
            elapsed_ms=a["finished_at"]-a["request_at"], slack_ms=a["deadline_at"]-a["finished_at"])
    require({k: (v["request_seen_suffix"], v["bound_suffix"]) for k, v in pit.items()}
            == {"202612250528": (1, 12), "202612250529": (13, 13)}, "PIT evidence changed")
    out["cohort"] = Counter(i["drawState"] for i in cohort["rows"])
    requests = full("v57_settlement_task_r36")
    obs = {i["target_issue"]: i for i in full("v57_shadow_observation_r35")}
    targets = {i["target_issue"] for i in requests}
    require(len(targets) == len(requests) and len(obs) == len(full("v57_shadow_observation_r35")),
            "expected unique target keys")
    out["all_tasks"] = Counter(i["status"] for i in requests)
    out["tasks_in_retained_draws"] = Counter(i["status"] for i in requests if i["target_issue"] in draws)
    debt = [i for i in requests if i["status"] in ("PENDING", "RETRY_WAIT")]
    out["open_tasks_waiting_for_freeze"] = sum(i["last_error"].startswith("R344_WAIT_FROZEN_ORIGINAL") for i in debt)
    out["open_tasks_without_hot_shadow"] = sum(i["target_issue"] not in obs for i in debt)
    out["unsettled_frozen_without_hot_draw_or_task"] = sum(
        v["settled"] == "0" and v["pre_draw_frozen"] == "1" and k not in draws and k not in targets
        for k, v in obs.items())
    since, = [int(i["started_at"]) for i in full("v57_runtime_epoch_r925") if i["epoch_id"] == "release-577311414"]
    events = tables["v57_runtime_event_r926"]
    require(events["scope"] == "LAST_5000_IN_STABLE_TABLE_ORDER" and events["rowOrder"] == "ROWID_ASCENDING"
            and len(events["rows"]) == 5000, "insufficient event tail")
    cut = max(int(i["seq"]) for i in events["rows"]) - 4096
    out["RSEC018_tail_request_count"] = len({i["attempt_id"] for i in events["rows"]
        if int(i["seq"]) > cut and i["game_code"] == "Binance1-PK10" and int(i["created_at"]) >= since
        and i["event_type"] == "REQUESTED" and i["attempt_id"]})
    out["checkpoint"] = Counter(i["availability"] for i in map(json.loads, read("r32-checkpoint-observations.jsonl").splitlines())
                                if i["kind"] == "checkpoint_object")
    out["writer"] = {k: manifest["mainWriterFaultsR342"][k] for k in
                     ("totalPendingOriginals", "drainAttempts", "drainFailures", "researchDeferred", "spoolLossCount")}
    census = read("STORAGE_CENSUS.txt").decode().splitlines()[0]
    sizes = list(map(int, re.findall(r"/snapshot\.db:(\d+)", census)))
    require(sum(sizes) == int(re.search(r"REPORT_OR_RETENTION_SNAPSHOT=(\d+)", census).group(1)), "snapshot sum")
    out["report_snapshots"] = dict(count=len(sizes), regular_bytes=sum(sizes))
    return out


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path, help="414 report ZIP or extracted directory")
    path = parser.parse_args().report
    with (nullcontext(None) if path.is_dir() else zipfile.ZipFile(path)) as z:
        def read(member):
            if z is None:
                return (path / member).read_bytes()
            require(z.namelist().count(member) == 1 and z.getinfo(member).file_size <= 90_000_000,
                    "missing, duplicate or oversized member " + member)
            return z.read(member)
        print(json.dumps(audit(read), indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
