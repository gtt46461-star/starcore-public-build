"""Offline consistency check for V51_REPORT_1. No extraction, authorisation, or production access."""
from collections import deque
from hashlib import sha256
from pathlib import Path
import argparse
import json
import math
import re
import sys
import zipfile

ROOT = "V51_SUMMARY.json"
TEXT = "V51_REPORT.md"
EVENT, FACTOR, CREATION, TRAINING, WINDOW, FINDING = (
    "V51_" + s + ".jsonl" for s in ("EVENTS", "FACTORS", "CREATION", "TRAINING", "WINDOWS", "FINDINGS")
)
EXTRA = {TEXT, EVENT, FACTOR, CREATION, TRAINING, WINDOW, FINDING}
FULL = EXTRA | {ROOT}
MAX_LINE, MAX_ROOT, MAX_TOTAL = 4 << 20, 1 << 20, 2 << 30
COUNT = "calendar issued settled hits unknown windowCount completeWindows failedWindows maxMissRun"
FLAGS = "evidenceComplete certificatePassed qualityPassed releaseEligible"


class Invalid(ValueError):
    pass


class Legacy(Exception):
    pass


def need(test, code):
    if not test:
        raise Invalid(code)


def fields(obj, names):
    need(type(obj) is dict and set(names.split()) <= obj.keys(), "MISSING_FIELD:" + names)


def count(n):
    return type(n) is int and 0 <= n < (1 << 63)


def word(s):
    return type(s) is str and bool(s.strip())


def digest(s):
    return word(s) and re.fullmatch("[0-9a-f]{64}", s) is not None


def unique(pairs):
    d = {}
    for k, v in pairs:
        need(k not in d, "DUPLICATE_JSON_KEY")
        d[k] = v
    return d


def finite(s):
    x = float(s)
    need(math.isfinite(x), "NON_FINITE")
    return x


def parse(buf):
    return json.loads(buf.decode("utf-8"), object_pairs_hook=unique,
                      parse_constant=finite, parse_float=finite)


def stream(z, name, meta):
    fields(meta, "sha256 bytes rows")
    need(digest(meta["sha256"]) and count(meta["bytes"])
         and meta["bytes"] == z.getinfo(name).file_size, name + ":META")
    is_text = name == TEXT
    need(meta["rows"] is None if is_text else count(meta["rows"]), name + ":ROWS")
    h, n, size, visible = sha256(), 0, 0, False
    with z.open(name) as fh:
        while True:
            line = fh.readline(MAX_LINE + 1)
            if not line:
                break
            need(len(line) <= MAX_LINE, name + ":LINE_LIMIT")
            h.update(line)
            n += 1
            size += len(line)
            if is_text:
                need(n != 1 or not line.startswith(b"\xef\xbb\xbf"), "MARKDOWN_BOM")
                visible |= bool(line.decode("utf-8").strip())
            else:
                need(line.endswith(b"\n") and b"\r" not in line, name + ":LF")
                row = parse(line)
                need(type(row) is dict, name + ":OBJECT")
                yield row
    need(visible if is_text else n == meta["rows"], name + ":CONTENT_ROWS")
    need(h.hexdigest() == meta["sha256"] and size == meta["bytes"], name + ":DIGEST")


def inventory(z):
    seen = set()
    for entry in z.infolist():
        name = entry.filename
        # Inspect directory metadata only. Unrelated payloads are never opened.
        need(entry.orig_filename == name and name not in seen, "DUPLICATE_OR_NUL_NAME")
        need(name and not name.startswith(("/", "\\")) and "\\" not in name
             and ":" not in name and ".." not in name.split("/"), "UNSAFE_NAME")
        seen.add(name)
        if name.upper().startswith("V51_"):
            need(name in FULL, "UNEXPECTED_V51_NAME")
    if not seen & FULL:
        raise Legacy()
    need(FULL <= seen, "INCOMPLETE_V51_SET")
    need(sum(z.getinfo(f).file_size for f in FULL) <= MAX_TOTAL, "TOO_LARGE")
    need(z.getinfo(ROOT).file_size <= MAX_ROOT, "ROOT_LIMIT")
    for f in FULL:
        entry = z.getinfo(f)
        need(entry.compress_type in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED)
             and not entry.flag_bits & 1 and ((entry.external_attr >> 16) & 0o170000)
             in (0, 0o100000), "UNSUPPORTED_MEMBER")


def root(z):
    r = parse(z.read(ROOT))
    fields(r, "schema jobId snapshotSha256 sourceCommit cutoffMs scopeId policyHash datasetHash mode worst250 members")
    fields(r, COUNT + " " + FLAGS)
    need(r["schema"] == "V51_REPORT_1" and r["mode"] == "FORMAL", "SCHEMA_SCOPE")
    need(all(digest(r[k]) for k in ("snapshotSha256", "policyHash", "datasetHash")), "IDENTITY_HASH")
    need(all(word(r[k]) for k in ("jobId", "sourceCommit", "scopeId")), "IDENTITY")
    need(count(r["cutoffMs"]) and all(count(r[k]) for k in COUNT.split()), "COUNTERS")
    need(r["worst250"] is None or count(r["worst250"]), "WORST_TYPE")
    need(all(type(r[k]) is bool for k in FLAGS.split()), "FLAGS")
    need(type(r["members"]) is dict and set(r["members"]) == EXTRA, "MEMBERS")
    return r


def auxiliary(r, rows):
    known = {}
    specs = [
        (FACTOR, "factorRef", "factorId version inputHash asOfMs validRows missingRows"),
        (CREATION, "creationRef", "runId proposalId parentHash childHash factorRefs generation seed budget consumerVersion receiptHash"),
        (TRAINING, "trainingRef", "creationRef datasetHash splitHash trainEndSeq validationStartSeq seed artifactHash consumedRows appliedRows"),
        (FINDING, "findingId", "stage severity observed expected firstSeq lastSeq evidenceRefs repairStep recheckId blocksQuality blocksRelease")]
    for name, idkey, required in specs:
        known[idkey] = ids = set()
        for x in rows(name):
            fields(x, "scopeId status reasonCode " + idkey + " " + required)
            scope = x["scopeId"]
            uid = (scope, x[idkey])
            need(all(word(v) for v in (*uid, x["status"], x["reasonCode"])) and uid not in ids,
                 name + ":ID_OR_STATUS")
            ids.add(uid)
            if name == FACTOR:
                need(count(x["validRows"]) and count(x["missingRows"]), "FACTOR_COUNT")
                need(x["asOfMs"] is None or count(x["asOfMs"]) and x["asOfMs"] <= r["cutoffMs"], "FACTOR_TIME")
            elif name == CREATION:
                refs = x["factorRefs"]
                need(type(refs) is list and all(word(s) and (scope, s) in known["factorRef"] for s in refs),
                     "CREATION_REFERENCE")
            elif name == TRAINING:
                ref = x["creationRef"]
                need(ref is None or word(ref) and (scope, ref) in known["creationRef"], "TRAINING_REFERENCE")
                need(count(x["consumedRows"]) and count(x["appliedRows"]), "TRAINING_COUNT")
            else:
                need(type(x["evidenceRefs"]) is list and type(x["blocksQuality"]) is bool
                     and type(x["blocksRelease"]) is bool, "FINDING_FLAGS")
                if scope == r["scopeId"]:
                    need(not x["blocksQuality"] or not r["qualityPassed"], "BLOCKED_QUALITY")
                    need(not x["blocksRelease"] or not r["releaseEligible"], "BLOCKED_RELEASE")
    return known


def event(x, r, refs):
    fields(x, "scopeId seq issue cutMs firstSeenMs issued ticket outcome hit reasonCode")
    fields(x, "eventId decisionAtMs policyVersion factorRef creationRef trainingRef settlementRef")
    need(x["scopeId"] == r["scopeId"] and count(x["seq"]) and word(x["issue"])
         and word(x["eventId"]) and word(x["reasonCode"]), "EVENT_ID")
    for k in ("factorRef", "creationRef", "trainingRef"):
        if x[k] is not None:
            need(word(x[k]) and (r["scopeId"], x[k]) in refs[k], "DANGLING_" + k)
    cut, seen, at = x["cutMs"], x["firstSeenMs"], x["decisionAtMs"]
    need(count(cut) and cut <= r["cutoffMs"], "CUT_TIME")
    need(seen is None or count(seen) and seen <= r["cutoffMs"], "FIRST_SEEN_TIME")
    need(at is None or count(at) and at <= r["cutoffMs"], "DECISION_TIME")
    y, t, out = x["hit"], x["ticket"], x["outcome"]
    need(type(x["issued"]) is bool, "ISSUED_TYPE")
    if out is not None:
        need(seen is not None and type(out) is list and all(count(i) for i in out)
             and sorted(out) == list(range(1, 11)), "OUTCOME")
    if not x["issued"]:
        need(t is None and y is None, "NON_TICKET")
        return
    fields(t, "position numbers")
    p, nums = t["position"], t["numbers"]
    need(count(p) and 1 <= p <= 10 and type(nums) is list and len(nums) == 3
         and all(count(i) and 1 <= i <= 10 for i in nums) and nums == sorted(set(nums)), "TICKET")
    if r["evidenceComplete"]:
        need(at is not None and at <= cut and (seen is None or at < seen), "LATE_DECISION")
    if y is not None:
        need(out is not None and count(y) and y == int(out[p - 1] in nums), "HIT")
        if r["evidenceComplete"]:
            need(word(x["settlementRef"]), "SETTLEMENT_REF")


def recompute(r, rows, refs):
    a = dict.fromkeys(COUNT.split(), 0)
    worst = prev = prev_cut = None
    ids, issues = set(), set()
    queue = deque()
    streak = win_h = win_u = 0
    windows = rows(WINDOW)
    for x in rows(EVENT):
        event(x, r, refs)
        seq, y = x["seq"], x["hit"]
        need(prev is None or seq == prev + 1 and x["cutMs"] > prev_cut, "CALENDAR_ORDER")
        need(x["eventId"] not in ids and x["issue"] not in issues, "DUPLICATE_EVENT")
        ids.add(x["eventId"])
        issues.add(x["issue"])
        prev, prev_cut = seq, x["cutMs"]
        a["calendar"] += 1
        if not x["issued"]:
            continue
        a["issued"] += 1
        if y is None:
            a["unknown"] += 1
        else:
            a["settled"] += 1
            a["hits"] += y
            streak = 0 if y else streak + 1
            a["maxMissRun"] = max(a["maxMissRun"], streak)
        queue.append((seq, y))
        win_h += y == 1
        win_u += y is None
        if len(queue) > 250:
            old = queue.popleft()[1]
            win_h -= old == 1
            win_u -= old is None
        if len(queue) < 250:
            continue
        a["windowCount"] += 1
        status = "UNKNOWN" if win_u else ("PASS" if win_h >= 88 else "FAIL")
        expected = dict(scopeId=r["scopeId"], startSeq=queue[0][0], endSeq=seq, hits=win_h,
                        unknown=win_u, status=status, optimisticPass=win_h + win_u >= 88)
        w = next(windows, None)
        need(w is not None and all(type(w.get(k)) is type(v) and w[k] == v for k, v in expected.items()),
             "WINDOW_MISSING_OR_MISMATCH")
        if not win_u:
            a["completeWindows"] += 1
            a["failedWindows"] += win_h < 88
            worst = win_h if worst is None else min(worst, win_h)
    need(next(windows, None) is None, "EXTRA_WINDOW")
    a["worst250"] = worst
    for k, v in a.items():
        need(r[k] == v, "SUMMARY_" + k)
    n = a["issued"]
    passed = (r["evidenceComplete"] and a["calendar"] > 0 and n >= 250 and a["unknown"] == 0
              and a["settled"] == n and 100*a["hits"] >= 36*n and 10*n >= 3*a["calendar"]
              and a["completeWindows"] == n-249 and not a["failedWindows"] and worst >= 88)
    need(passed == r["qualityPassed"], "QUALITY_MISMATCH")
    need(not r["releaseEligible"] or passed and r["certificatePassed"], "RELEASE_CONTRADICTION")
    return {**a, "qualityPassed": passed, "certificateClaim": r["certificatePassed"],
            "releaseClaim": r["releaseEligible"], "authorizationVerified": False}


def check(path):
    with zipfile.ZipFile(path) as z:
        inventory(z)
        r = root(z)
        def rows(name):
            return stream(z, name, r["members"][name])
        list(rows(TEXT))
        return recompute(r, rows, auxiliary(r, rows))


def main(argv=None):
    p = argparse.ArgumentParser(description="仅核对 V51 新增八件，不能核实真实授权。")
    p.add_argument("zipfile", type=Path)
    args = p.parse_args(argv)
    try:
        print("CONSISTENT_ONLY", json.dumps(check(args.zipfile), ensure_ascii=False))
        return 0
    except Legacy:
        print("LEGACY_OR_MISSING 无新增八件，无法核验。", file=sys.stderr)
        return 3
    except Exception as e:
        print("INVALID", str(e) if isinstance(e, Invalid) else type(e).__name__, file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
