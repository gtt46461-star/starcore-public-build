"""Independent read-only check of TrialBudget35 work, scores and truncations."""
import csv
import hashlib
import json
import math
import re
import sqlite3
import sys
from pathlib import Path

ARMS = ("front", "slowbg", "expertbg", "pulsebg", "all", "inline", "evolve", "frozen")


def need(value, problem):
    if not value:
        raise ValueError(problem)


def timing(path):
    lines = Path(str(path) + ".log").read_text().splitlines()
    need(lines[-1] == "TrialBudget35 hostCases=1 hostFailed=0 skipped=0 assumptions=0", "unfinished run")
    [clock] = [s for s in lines if s.startswith("SYNTHETIC_TIMED ")]
    result = {k: int(v) for k, v in re.findall(r"(\w+)=(\d+)", clock)}
    need(all(result[k] > 0 for k in ("turns", "first_fit_us", "wall_us", "rss_peak_kib", "process_us")), "clock")
    return result


def quality(pred):
    if not pred:
        return dict(issued=0, hits=0, win=None, brier=None, ece=None, longest=0)
    bins = [[0, 0, 0] for _ in range(10)]
    streak = longest = 0
    for p, hit in pred:
        b = bins[min(9, int(p * 10))]
        b[0] += 1
        b[1] += p
        b[2] += hit
        streak = 0 if hit else streak + 1
        longest = max(longest, streak)
    n = len(pred)
    ok = sum(y for p, y in pred)
    return dict(issued=n, hits=ok, win=ok/n, brier=sum((p-y)**2 for p, y in pred)/n,
                ece=sum(abs(p-h) for _, p, h in bins)/n, longest=longest, bins=bins)


def read(path, reference=None):
    clock = timing(path)
    total = clock["turns"]
    database = sqlite3.connect((path / "stage.db").resolve().as_uri() + "?mode=ro", uri=True)
    database.row_factory = sqlite3.Row
    c = database.execute
    need(c("PRAGMA integrity_check").fetchall()[0][0] == "ok" and not list(c("PRAGMA foreign_key_check")), "integrity")
    for name, count in (("s35_trial_arm_settled", total*8), ("s35_trial_arm", total*8),
                        ("s35_trial_selected", total+1), ("s35_trial_learn", total)):
        need(c("SELECT COUNT(*) FROM " + name).fetchone()[0] == count, name + " cardinality")
    versions = {}
    receipts = {}
    for row in c("SELECT issue,committed FROM s35_ack WHERE event='RECEIPT' AND status='DURABLE'"):
        receipts[row[0]] = row[1]
    need(len(receipts) == total, "incomplete feed")
    history = list(c("""SELECT i.issue,i.prior,i.published,i.observed,i.cut,i.deadline,
                  f.latest,f.prior_first,s.committed,s.early,s.real_allowed,b.version,b.through,
                  l.committed AS learned FROM s35_trial_input i JOIN s35_trial_selected s USING(game,issue,lane)
                  JOIN s35_frame f USING(game,issue,lane) JOIN s35_trial_learn b USING(game,issue)
                  JOIN s35_ack l USING(game,issue) WHERE l.event='TRIAL_LEARN' AND l.status='DURABLE'
                  ORDER BY i.issue"""))
    need(len(history) == total, "incomplete clocks")
    watermarks, previous = {}, 0
    for t in history:
        key = t["issue"]
        due = t["through"]
        need(not previous or due == previous+60000, "dropped interval " + key)
        previous = due
        need(not t["real_allowed"] and t["prior_first"] <= t["latest"] <= t["observed"] < t["cut"]
             and t["published"] < t["observed"] <= t["committed"] <= t["deadline"] < receipts[key] <= t["learned"],
             "causality " + key)
        if t["early"]:
            need(t["cut"] == due-56000 and t["deadline"] == due-55000, "early clock")
        else:
            need(t["cut"] == t["deadline"] == due-5000, "background clock")
        prior = t["prior"]
        prefix = 0
        if prior != "seed":
            origin, prefix, learned = versions[prior]
            need(learned == t["published"] and receipts[origin] < t["observed"], "future parent")
        versions[t["version"]] = key, due, t["learned"]
        watermarks[key] = (t["cut"], t["early"], prefix, t["observed"], t["committed"], due)
    result = {a: {} for a in ARMS}
    quality_by_arm = {a: [] for a in ARMS}
    prior_step = {a: [0, 0, 0] for a in ARMS}
    arm_version = {}
    trace = hashlib.sha256()
    with (path/"scores.tsv").open() as file:
        feed = csv.DictReader(file, delimiter="\t")
        order = "CASE arm " + " ".join("WHEN '%s' THEN %d" % (a, i) for i, a in enumerate(ARMS)) + " END"
        for number, db in enumerate(c("SELECT * FROM s35_trial_arm_settled ORDER BY issue," + order)):
            row = next(feed)
            key, arm = db["issue"], db["arm"]
            need(key == row["issue"] and arm == row["arm"] == ARMS[number % 8], "key")
            cutoff, early, through, seen, committed, due = watermarks[key]
            need(not db["real_allowed"] and db["mode"] == "SHADOW_ONLY" and int(row["first"]) < int(row["cut"]) == cutoff,
                 "invalid clock or authority")
            need(db["seen"] == number//8+1 and db["early"] == early, "exposure")
            if arm in arm_version:
                need(db["prior"] == arm_version[arm], "checkpoint discontinuity")
            arm_version[arm] = db["version"]
            active = arm != "frozen"
            inc = [active and (early or arm not in ("front", "slowbg")), active and (early or arm != "front"), active and early]
            steps = [db[k] for k in ("expert_steps", "slow_steps", "early_steps")]
            need(steps == [a+int(b) for a, b in zip(prior_step[arm], inc)], "miscount " + arm)
            prior_step[arm] = steps
            ticket = db["selected"]
            need(db["applied_model"] == row["model"] and ticket == int(row["selected"]) and row["reason"] == db["reason"]
                 and int(row["natural"]) == db["natural_ticket"] and int(row["slow"]) == db["slow_ticket"], "prediction " + key)
            scores = [float.fromhex(v) for v in row["scores"].rstrip(",").split(",")]
            need(len(scores) == 58 and all(math.isfinite(v) for v in scores), "score domain")
            if ticket >= 0:
                need(early and ticket in (db["natural_ticket"], db["slow_ticket"]) and db["hit"] in (0, 1), "invalid issue")
                q = scores[0 if ticket == db["natural_ticket"] else 1]
                need(0 <= q <= 1, "invalid probability")
                quality_by_arm[arm].append((q, db["hit"]))
            else:
                need(ticket == db["hit"] == -1, "invented hit")
            result[arm][key] = ticket
            trace.update(("\t".join(row.values())+"\n").encode())
        need(next(feed, None) is None, "extra prediction")
    early = sum(t["early"] for t in history)
    need(clock["early"] == early and clock["projections"] == c("SELECT count(*) FROM s35_trial_inline WHERE reason='TEMPORARY_ONLY'").fetchone()[0], "exposure ledger")
    control = {}
    for arm, scores in quality_by_arm.items():
        control[arm] = dict(quality(scores), all_rate=len(scores)/total, early_rate=len(scores)/early,
                            expert_slow_early=prior_step[arm])
    pairs = {}
    for a, b in zip(ARMS, ARMS[1:]):
        left, right = result[a], result[b]
        aa, bb = [{k for k, v in tickets.items() if v >= 0} for tickets in (left, right)]
        pairs[a+"/"+b] = dict(common=len(aa & bb), left_only=len(aa-bb), right_only=len(bb-aa),
                            changed=sum(left[k] != right[k] for k in aa & bb))
    if reference:
        need(total <= timing(reference)["turns"], "invalid truncation")
        with (reference/"scores.tsv").open("rb") as original, (path/"scores.tsv").open("rb") as actual:
            for idx, line in enumerate(actual):
                need(line == original.readline(), "prefix changed at row %d" % idx)
    database.close()
    return dict(source=path.name, simulated=True, authorization=False, measurement=clock,
                updates_per_second=total*1000000/clock["wall_us"], score_sha256=trace.hexdigest(),
                identical_prefix_rows=total*8 if reference else None, arms=control, pairs=pairs,
                input_columns=["cut", "early", "parent_through", "observed", "committed", "due"], clocks=watermarks)


if __name__ == "__main__":
    paths = list(map(Path, sys.argv[1:]))
    need(paths, "provide a baseline directory followed by any matched runs")
    print(json.dumps([read(path, paths[0] if i else None) for i, path in enumerate(paths)], indent=2,
                     allow_nan=False))
