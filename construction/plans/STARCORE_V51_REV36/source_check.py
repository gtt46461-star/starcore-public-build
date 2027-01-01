"""Check the R36_SOURCE_1 projection and its two links. No extraction or certification."""
from collections import Counter
from hashlib import sha256
import argparse
import json
import math
import re
import sys
import zipfile

INDEX = "R36_SOURCE_INDEX.json"
FILES = "R36_SOURCE_FILES.jsonl"
SPANS = "R36_SOURCE_SPANS.jsonl"
FINDINGS = "R36_SOURCE_FINDINGS.jsonl"
RECEIPT = "R31_SEMANTIC_RECEIPT.json"
SUMMARY = "V51_SUMMARY.json"
LEAVES = {FILES, SPANS, FINDINGS}
SOURCE = LEAVES | {INDEX}
OBS = {"EXECUTED", "NOT_HIT", "SKIPPED", "NOT_RUN", "NOT_PACKAGED", "NON_EXECUTABLE", "UNKNOWN"}
LIMIT = 4 << 20


class Invalid(ValueError):
    pass


class Absent(Exception):
    pass


def must(condition, label):
    if not condition:
        raise Invalid(label)


def require(obj, fields):
    must(type(obj) is dict and set(fields.split()) <= obj.keys(), "MISSING_FIELDS:" + fields)


def number(v):
    return type(v) is int and 0 <= v < 2**63


def word(v):
    return type(v) is str and bool(v.strip()) and all(ord(c) >= 32 for c in v)


def strings(v):
    return type(v) is list and all(word(i) for i in v) and len(v) == len(set(v))


def hash_ok(v):
    return word(v) and bool(re.fullmatch("[a-f0-9]{64}", v))


def unique(pairs):
    out = {}
    for k, v in pairs:
        must(k not in out, "DUPLICATE_KEY")
        out[k] = v
    return out


def finite(v):
    x = float(v)
    must(math.isfinite(x), "NONFINITE")
    return x


def decode(b):
    obj = json.loads(b.decode("utf-8"), object_pairs_hook=unique, parse_float=finite, parse_constant=finite)
    must(type(obj) is dict, "JSON_OBJECT")
    return obj


def archive(z):
    names = set()
    for e in z.infolist():
        n = e.filename
        must(n not in names and e.orig_filename == n, "DUPLICATE_OR_NUL")
        must(word(n) and not n.startswith("/") and ":" not in n and "\\" not in n
             and ".." not in n.split("/"), "UNSAFE_NAME")
        if n.upper().startswith("R36_SOURCE_"):
            must(n in SOURCE, "UNKNOWN_SOURCE_MEMBER")
        if n in SOURCE | {SUMMARY, RECEIPT}:
            must(not (e.flag_bits & 1) and e.compress_type in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED)
                 and (e.external_attr >> 16) & 0o170000 in (0, 0o100000), "MEMBER_FORMAT")
        names.add(n)
    receipt = {}
    if RECEIPT in names:
        must(z.getinfo(RECEIPT).file_size <= 65536, "RECEIPT_LIMIT")
        receipt = decode(z.read(RECEIPT))
    if not names & SOURCE and "r36SourceIndexSha256" not in receipt and not receipt.get("requiresR36Source"):
        raise Absent()
    must(SOURCE | {RECEIPT, SUMMARY} <= names, "MISSING_SOURCE_OR_BINDING")
    must(sum(z.getinfo(n).file_size for n in SOURCE) <= 2 << 30, "SOURCE_LIMIT")
    for n in (INDEX, SUMMARY):
        must(z.getinfo(n).file_size <= 1 << 20, "INDEX_OR_SUMMARY_LIMIT")
    index, summary = z.read(INDEX), z.read(SUMMARY)
    must(receipt.get("r36SourceIndexSha256") == sha256(index).hexdigest(), "INDEX_BINDING")
    must(receipt.get("v51SummarySha256") == sha256(summary).hexdigest(), "SUMMARY_BINDING")
    r, s = decode(index), decode(summary)
    require(r, "schema jobId snapshotSha256 scopeId sourceCommit sourceTree cutoffMs buildId variant applicationId "
               "versionCode versionName artifactSha256 inventoryHash mapHash evidenceComplete limitations totals members")
    must(r["schema"] == "R36_SOURCE_1" and s.get("schema") == "V51_REPORT_1", "SCHEMA")
    for k in ("jobId", "snapshotSha256", "scopeId", "sourceCommit", "cutoffMs"):
        must(type(r[k]) is type(s.get(k)) and r[k] == s[k], "SUMMARY_ID:" + k)
        if k in ("jobId", "snapshotSha256", "sourceCommit") or k in receipt:
            must(type(r[k]) is type(receipt.get(k)) and r[k] == receipt[k], "RECEIPT_ID:" + k)
    must(all(word(r[k]) for k in ("jobId", "scopeId", "sourceCommit", "buildId", "variant",
                                 "applicationId", "versionName")), "IDENTITY")
    must(number(r["cutoffMs"]) and number(r["versionCode"]) and hash_ok(r["snapshotSha256"]), "METADATA")
    must(type(r["members"]) is dict and set(r["members"]) == LEAVES, "MEMBER_SET")
    must(type(r["evidenceComplete"]) is bool and type(r["limitations"]) is list, "EVIDENCE_STATE")
    for k in ("sourceTree", "artifactSha256", "inventoryHash", "mapHash"):
        if r[k] is None:
            must(not r["evidenceComplete"] and r["limitations"], "MISSING_WITHOUT_LIMITATION:" + k)
        else:
            must(word(r[k]) if k == "sourceTree" else hash_ok(r[k]), "HASH:" + k)
    return r


def rows(z, name, r):
    meta = r["members"][name]
    require(meta, "sha256 bytes rows")
    must(hash_ok(meta["sha256"]) and number(meta["bytes"]) and number(meta["rows"])
         and meta["bytes"] == z.getinfo(name).file_size, name + ":META")
    h, size, count = sha256(), 0, 0
    with z.open(name) as f:
        while True:
            line = f.readline(LIMIT + 1)
            if not line:
                break
            count += 1
            h.update(line)
            size += len(line)
            try:
                must(len(line) <= LIMIT and line.endswith(b"\n") and b"\r" not in line, "LINE_FORMAT")
                yield decode(line)
            except Invalid as err:
                raise Invalid(name + ":" + str(count) + ":" + str(err)) from None
    must(h.hexdigest() == meta["sha256"] and (size, count) == (meta["bytes"], meta["rows"]), name + ":DIGEST")


def observe(x, r, builds, seen, counters):
    require(x, "environment buildId windowId unit status reasonCode hits expectedCount evidenceRefs")
    key = tuple(x[k] for k in ("environment", "buildId", "windowId", "unit"))
    env, build, window, unit = key
    state, hits, expected, refs = (x[k] for k in ("status", "hits", "expectedCount", "evidenceRefs"))
    must(all(word(i) for i in key) and env in {"JVM", "ANDROID", "FORMAL"} and word(state)
         and state in OBS and word(x["reasonCode"]) and strings(refs), "OBSERVATION")
    must(build in builds and (env != "FORMAL" or build == r["buildId"]), "OBSERVATION_BUILD")
    must(expected is None or number(expected), "EXPECTED_COUNT")
    must(state == "UNKNOWN" or refs, "OBSERVATION_WITHOUT_EVIDENCE")
    if state == "EXECUTED":
        must(number(hits) and hits > 0, "EXECUTED_REQUIRES_HIT")
    elif state == "NOT_HIT":
        must(env != "FORMAL" and number(hits) and hits == 0 and x.get("testRan") is True
             and x.get("coverageComplete") is True, "ZERO_WITHOUT_COMPLETE_TEST")
    else:
        must(hits is None, "UNOBSERVED_IS_NOT_ZERO")
    signature = (state, hits, expected, x["reasonCode"], tuple(sorted(refs)))
    must(key not in seen or seen[key] == signature, "UNIT_CONFLICT")
    if key not in seen:
        counters[(env, build, window, state)] += 1
        seen[key] = signature
    return key


def verify(z, r):
    totals = r["totals"]
    require(totals, "files bytes spans findings")
    files, labels = {}, set()
    last = None
    for x in rows(z, FILES, r):
        require(x, "fileId origin pathLabel kind byteLength encoding codePoints lineCount contentRef "
                   "sourceRefs variantStates spanCount findingCount")
        k, label = x["fileId"], x["pathLabel"]
        must(word(k) and (last is None or last < k), "FILE_ORDER")
        last = k
        must(word(label) and not label.startswith("/") and "\\" not in label and ":" not in label
             and not {"", ".", ".."} & set(label.split("/")), "PATH_LABEL")
        must(x["origin"] in ("TREE", "GENERATED", "DEPENDENCY") and word(x["kind"])
             and strings(x["sourceRefs"]), "FILE_METADATA")
        identity = (x["origin"], label)
        must(identity not in labels, "DUPLICATE_PATH_LABEL")
        labels.add(identity)
        if x["kind"] == "BINARY":
            must(all(x[i] is None for i in ("encoding", "lineCount", "codePoints")), "BINARY_TEXT")
        if x["kind"] == "TEXT" and (not word(x["encoding"]) or x["lineCount"] is None or x["codePoints"] is None):
            must(not r["evidenceComplete"] and word(x.get("reasonCode")), "TEXT_METADATA_MISSING")
        must(number(x["spanCount"]) and number(x["findingCount"]), "FILE_COUNTER")
        for col in ("byteLength", "codePoints", "lineCount"):
            must(x[col] is None or number(x[col]), "LENGTH")
        if x["byteLength"] is None:
            must(not r["evidenceComplete"] and word(x.get("reasonCode")) and x["spanCount"] == 0,
                 "MISSING_FILE_MATERIAL")
        if x["byteLength"] == 0:
            must(x["lineCount"] in (None, 0) and x["codePoints"] in (None, 0), "EMPTY_FILE")
        must(type(x["variantStates"]) is list, "VARIANTS")
        builds = {}
        for b in x["variantStates"]:
            require(b, "buildId status evidenceRefs")
            must(word(b["buildId"]) and b["buildId"] not in builds and word(b["status"])
                 and strings(b["evidenceRefs"]) and (b["status"] == "UNKNOWN" or b["evidenceRefs"]), "VARIANT")
            builds[b["buildId"]] = b["status"]
        must(r["buildId"] in builds, "CURRENT_VARIANT_MISSING")
        files[k] = (x["byteLength"], x["lineCount"], x["spanCount"], x["findingCount"], builds)

    line_ends = {}
    spans, links, seen, counters, ends, counts = {}, set(), {}, Counter(), Counter(), Counter()
    last = None
    for x in rows(z, SPANS, r):
        require(x, "fileId spanId startByte endByte firstLine lastLine kind symbolRefs buildRefs observations findingRefs")
        k, sid, begin, end = (x[i] for i in ("fileId", "spanId", "startByte", "endByte"))
        must(word(k) and k in files and word(sid) and sid not in spans and (last is None or last <= k), "SPAN_ID")
        length, lines, _, _, builds = files[k]
        must(number(begin) and number(end) and length is not None and ends[k] == begin < end <= length,
             "SPAN_GAP_OVERLAP_OR_BOUNDS:" + k + ":" + sid)
        first, final = x["firstLine"], x["lastLine"]
        must((first is None and final is None and lines is None) or (number(first) and number(final)
             and lines is not None and 1 <= first <= final <= lines), "SPAN_LINE_BOUNDS")
        if lines is not None:
            previous = line_ends.get(k)
            must(first == 1 if previous is None else previous <= first <= previous + 1, "SPAN_LINE_GAP")
            line_ends[k] = final
        must(word(x["kind"]) and all(strings(x[i]) for i in ("symbolRefs", "buildRefs", "findingRefs")), "SPAN_REFS")
        must(type(x["observations"]) is list and x["observations"], "NO_OBSERVATION_STATE")
        local = set()
        for ob in x["observations"]:
            key = observe(ob, r, builds, seen, counters)
            if ob["status"] in {"EXECUTED", "NOT_HIT"}:
                must(builds[ob["buildId"]] not in {"NOT_PACKAGED", "EXCLUDED", "REMOVED"}, "VARIANT_CONFLICT")
            must(key not in local, "DUPLICATE_OBSERVATION")
            local.add(key)
        spans[sid] = k
        links.update((sid, ref) for ref in x["findingRefs"])
        ends[k] = end
        counts[k] += 1
        last = k
    for k, (length, lines, expected, _, _) in files.items():
        if lines is not None and length is not None:
            must(line_ends.get(k, 0) == lines, "SPAN_LINE_TAIL")
        must((length is None or ends[k] == length) and counts[k] == expected, "SPAN_TAIL_OR_COUNT:" + k)

    findings, perfile, reverse, global_count, blockers = set(), Counter(), set(), 0, 0
    for x in rows(z, FINDINGS, r):
        require(x, "findingId fileId spanRefs requirementRefs stage severity reasonCode observed expected evidenceRefs "
                   "impact owner repairStep counterexample recheckId status blocksRelease")
        fid, k = x["findingId"], x["fileId"]
        must(word(fid) and fid not in findings and type(x["blocksRelease"]) is bool, "FINDING_ID")
        must(all(strings(x[i]) for i in ("spanRefs", "requirementRefs", "evidenceRefs"))
             and all(word(x[i]) for i in ("stage", "severity", "reasonCode", "status")), "FINDING_METADATA")
        if k is None:
            must(not x["spanRefs"] and x["impact"], "GLOBAL_SCOPE")
            global_count += 1
        else:
            must(word(k) and k in files and all(spans.get(s) == k for s in x["spanRefs"]), "FINDING_REF")
            perfile[k] += 1
            reverse.update((s, fid) for s in x["spanRefs"])
        findings.add(fid)
        blockers += x["blocksRelease"]
    must(links == reverse and all(perfile[k] == row[3] for k, row in files.items()), "FINDING_LINK_OR_COUNT")
    must(number(totals["findings"]) and totals["findings"] == len(findings), "TOTAL_FINDINGS")
    if not files:
        must(not r["evidenceComplete"] and r["inventoryHash"] is None and global_count and r["limitations"]
             and all(totals[i] is None for i in ("files", "bytes", "spans")), "UNKNOWN_INVENTORY")
    else:
        must(r["inventoryHash"] is not None, "INVENTORY_WITHOUT_DIGEST")
        total_bytes = None if any(v[0] is None for v in files.values()) else sum(v[0] for v in files.values())
        for key, value in (("files", len(files)), ("spans", len(spans)), ("bytes", total_bytes)):
            must(type(totals[key]) is type(value) and totals[key] == value, "TOTAL_" + key)
    return dict(files=len(files), spans=len(spans), findings=len(findings), units=len(seen),
                blockingFindings=blockers, evidenceCompleteClaim=r["evidenceComplete"],
                inventoryAvailable=bool(files), sourceCertified=False, authorizationVerified=False)


def check(path):
    with zipfile.ZipFile(path) as z:
        return verify(z, archive(z))


def main(argv=None):
    p = argparse.ArgumentParser(description="仅复验 R36 源码附录与关联摘要，不签发源码或发布证明。")
    p.add_argument("zipfile")
    args = p.parse_args(argv)
    try:
        print("CONSISTENT_ONLY", json.dumps(check(args.zipfile), ensure_ascii=False))
        return 0
    except Absent:
        print("LEGACY_OR_MISSING 未提供源码扩展或已移除。", file=sys.stderr)
        return 3
    except Exception as error:
        print("INVALID", str(error) if isinstance(error, Invalid) else type(error).__name__, file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
