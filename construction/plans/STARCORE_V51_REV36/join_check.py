"""Rev36 FULL_REPORT cross-checks. A consistency result is never a certificate."""
import argparse
import csv
from hashlib import sha256
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile
import report_check as v
import source_check as s

HERE = Path(__file__).resolve().parent
DIRECT = {"R11": "CONFIRM", "R14": "FUTURE", "R18": "FUTURE"}
OLD = set(("R30_REPORT.json R30_REPORT.md REPORT_DETAILS.txt R26_REPORT.json R27_REPORT.md "
           "R26_POLICY_IDENTITIES.jsonl R26_FROZEN_SURFACE.json STORAGE_CENSUS.txt ARCHIVE_MANIFEST.jsonl").split())


def chart_roles():
    with (HERE / "charts.tsv").open(encoding="utf-8-sig", newline="") as f:
        ids = [x["id"] for x in csv.DictReader(f, delimiter="\t")]
    research = {"R%02d" % i for i in range(1, 19)}
    v.need(len(ids) == len(set(ids)) == 47 and research | {"status"} <= set(ids), "CHART_PLAN")
    return {k: DIRECT.get(k, "TRAIN" if k == "R08" else "SELECT" if k in research
                          else "DIAGNOSTIC") for k in ids}


def stream_sha(z, name):
    with z.open(name) as f:
        h = sha256()
        for b in iter(lambda: f.read(65536), b""):
            h.update(b)
        return h.hexdigest()


def check_old(z, r, index):
    receipt = s.decode(z.read(s.RECEIPT))
    v.fields(receipt, "format chapters metrics checks reportSha256 readableSha256R35 rawEvidence")
    v.need(receipt["format"] == "R31_REPORT_SEMANTICS_V1" and type(receipt["checks"]) is dict
           and len(receipt["checks"]) == 96 and type(receipt["rawEvidence"]) is bool
           and all(v.count(receipt[k]) and receipt[k] == n for k,n in
                   (("chapters",12),("metrics",44))), "OLD_SHAPE")
    v.need(OLD <= set(z.namelist()), "OLD_REQUIRED")
    if receipt["rawEvidence"]:
        v.need("snapshot.db" in z.namelist() and stream_sha(z,"snapshot.db") == r["snapshotSha256"],
               "RAW_BINDING")
        v.need("installed-app.apk" in z.namelist() and
               stream_sha(z,"installed-app.apk") == index["artifactSha256"], "INSTALLED_BINDING")
    else:
        v.need("DIAGNOSTIC_SCOPE.json" in z.namelist() and not {"snapshot.db","installed-app.apk"} & set(z.namelist()),
               "DIAGNOSTIC_SCOPE")
    for k, name in (("reportSha256","R30_REPORT.json"),("readableSha256R35","REPORT_DETAILS.txt")):
        v.need(stream_sha(z,name) == receipt[k], "OLD_BINDING:" + k)


def chart(row, roles, seen):
    o = row["observed"]
    v.fields(o, "view role verifiedSource canDraw historical displaySha256 originalSha256R35 shown "
                "drawnMarks visibleMarks runId consumed consumerRef")
    key = o["view"]
    v.need(v.word(key) and key in roles and key not in seen and o["role"] == roles[key], "CHART_ID_OR_ROLE")
    seen.add(key)
    for k in ("verifiedSource","canDraw","historical","shown","consumed"):
        v.need(o[k] is None or type(o[k]) is bool, "CHART_BOOLEAN:" + key)
    for k in ("displaySha256","originalSha256R35","runId"):
        v.need(o[k] is None or v.digest(o[k]), "CHART_HASH:" + key)
    verified = o["verifiedSource"] is True
    if verified:
        v.need(o["historical"] is False, "STALE_CHART:" + key)
    if o["shown"] is True:
        v.need(verified and o["canDraw"] and v.digest(o["displaySha256"])
               and v.digest(o["originalSha256R35"]) and v.count(o["visibleMarks"])
               and v.count(o["drawnMarks"]) and 0 < o["visibleMarks"] <= o["drawnMarks"],
               "NO_VISIBLE_PROOF:" + key)
    elif o["shown"] is False:
        v.need(v.word(o.get("failureRef")) and o["failureRef"] in row["evidenceRefs"]
               and (o["visibleMarks"] is None or v.count(o["visibleMarks"]) and o["visibleMarks"] == 0)
               and (o["drawnMarks"] is None or v.count(o["drawnMarks"])), "NO_DRAW_FAILURE:" + key)
    else:
        v.need(o["shown"] is None and o["visibleMarks"] is None and o["drawnMarks"] is None,
               "NO_VISIT_IS_UNKNOWN:" + key)
    if o["role"] not in {"TRAIN","SELECT"}:
        v.need(o["consumed"] is None and o["consumerRef"] is None, "READ_ONLY:" + key)
    elif o["consumed"] is not None:
        v.need(verified and v.digest(o["originalSha256R35"])
               and v.digest(o["runId"]) and v.word(o["consumerRef"])
               and o["consumerRef"] in row["evidenceRefs"], "CONSUMPTION_PROOF:" + key)
    else:
        v.need(o["consumerRef"] is None, "UNSUPPORTED_CONSUMPTION:" + key)
    return int(o["shown"] is True), int(o["consumed"] is True)


def cross_check(r, rows):
    roles, seen = chart_roles(), set()
    shown = consumed = 0
    issues = {}
    for x in rows(v.FINDING):
        a,b = x["firstSeq"],x["lastSeq"]
        v.need((a is None and b is None) or (v.count(a) and v.count(b) and a <= b), "FINDING_RANGE")
        v.need(all(v.word(x[k]) for k in ("repairStep","recheckId","stage","severity"))
               and s.strings(x["evidenceRefs"]) and x["evidenceRefs"], "FINDING_ACTION")
        if x["scopeId"] != r["scopeId"]:
            continue
        if x["stage"] == "CHART":
            u,w = chart(x,roles,seen)
            shown += u
            consumed += w
        if x["blocksQuality"]:
            issues[x["findingId"]] = (a,b)
    v.need(seen == set(roles), "MISSING_CHART")
    factor, training = {}, {}
    for x in rows(v.FACTOR):
        if x["scopeId"] == r["scopeId"]:
            factor[x["factorRef"]] = (x["asOfMs"], x["inputHash"])
    for x in rows(v.TRAINING):
        v.need(x["appliedRows"] <= x["consumedRows"], "TRAINING_COUNTS")
        for k in ("trainEndSeq","validationStartSeq"):
            v.need(x[k] is None or v.count(x[k]), "TRAINING_BOUND")
        if x["scopeId"] == r["scopeId"]:
            training[x["trainingRef"]] = (x["trainEndSeq"],x["validationStartSeq"],
                                           x["appliedRows"],x["artifactHash"])
    v.fields(r,"calendarStartSeq calendarEndSeq calendarSourceRef")
    start,end = r["calendarStartSeq"],r["calendarEndSeq"]
    v.need(v.word(r["calendarSourceRef"]) and ((r["calendar"] == 0 and start is None and end is None)
           or (r["calendar"] > 0 and v.count(start) and v.count(end) and end-start+1 == r["calendar"])),
           "CALENDAR_SPAN")
    actions, settlements = set(), set()
    for i,x in enumerate(rows(v.EVENT)):
        v.fields(x,"scheduledMs openMs freezeMs inputMaxMs artifactReadyMs ackMs driftMaxAbsMs actionRef blockerRef")
        v.need(x["seq"] == start+i and v.count(x["scheduledMs"]), "CALENDAR_BOUNDARY")
        for k in ("openMs","freezeMs","inputMaxMs","artifactReadyMs","ackMs"):
            v.need(x[k] is None or (v.count(x[k]) and x[k] <= r["cutoffMs"]), "TIMESTAMP:" + k)
        v.need(x["driftMaxAbsMs"] is None or v.count(x["driftMaxAbsMs"]), "DRIFT_TYPE")
        for k,used in (("actionRef",actions),("settlementRef",settlements)):
            if x[k] is not None:
                v.need(v.word(x[k]) and x[k] not in used, "DUPLICATE:" + k)
                used.add(x[k])
        if x["blockerRef"] is not None:
            v.need(not r["evidenceComplete"] and v.word(x["blockerRef"]) and x["blockerRef"] in issues,
                   "EVIDENCE_BLOCKER")
            a,b = issues[x["blockerRef"]]
            v.need(a is not None and a <= x["seq"] <= b, "BLOCKER_RANGE")
        if x["reasonCode"] == "SOURCE_UNKNOWN":
            v.need(x["blockerRef"] is not None, "UNOBSERVED_ACTION")
        if not x["issued"]:
            v.need(x["actionRef"] is None and x["settlementRef"] is None, "NOT_ISSUED")
            continue
        v.need(x["hit"] is not None or x["settlementRef"] is None, "UNSETTLED_RECEIPT")
        if x["blockerRef"] is not None:
            continue  # Retain the original, including actual late actions, without quality credit.
        fr, dec, ack = x["freezeMs"], x["decisionAtMs"], x["ackMs"]
        p = x["scheduledMs"] - 60000
        op = x["openMs"]
        v.need(v.count(op) and abs(op-p) <= 999 and v.count(x["driftMaxAbsMs"])
               and x["driftMaxAbsMs"] <= 250, "WINDOW_CLOCK")
        deadline = min(p+5000,op+5000)
        cutoff = min(p+4000, min(deadline,x["cutMs"])-1000)
        v.need(v.word(x["policyVersion"]) and v.word(x["actionRef"]) and
               (x["hit"] is None or v.word(x["settlementRef"])), "MISSING_RECEIPT")
        v.need(all(v.count(a) for a in (fr,dec,ack,x["inputMaxMs"],x["artifactReadyMs"]))
               and max(p,op) <= x["inputMaxMs"] < fr <= cutoff and x["artifactReadyMs"] < fr
               and fr <= dec <= ack <= x["cutMs"] <= deadline
               and (x["firstSeenMs"] is None or ack < x["firstSeenMs"]), "CLOCK")
        if x["factorRef"] is not None:
            at, identity = factor[x["factorRef"]]
            v.need(v.digest(identity) and v.count(at) and at < fr, "FUTURE_FACTOR")
        if x["trainingRef"] is not None:
            last, first, applied, artifact = training[x["trainingRef"]]
            v.need(v.count(last) and last < x["seq"] and (first is None or last < first)
                   and applied > 0 and v.digest(artifact), "TRAINING_NOT_USABLE")
    return dict(charts=len(seen), matchedVisible=shown, consumedResearch=consumed)


def check_source(z, index):
    for x in s.rows(z,s.FILES,index):
        if x["kind"] == "BINARY":
            v.need(all(x[k] is None for k in ("lineCount","encoding","codePoints")), "BINARY_TEXT")
        if x["contentRef"] is None:
            v.need(not index["evidenceComplete"] and v.word(x.get("reasonCode")), "CONTENT_MISSING")
        else:
            v.need(v.word(x["contentRef"]), "CONTENT_REF")
    for x in s.rows(z,s.FINDINGS,index):
        v.need(all(v.word(x[k]) for k in ("owner","repairStep","counterexample","recheckId"))
               and x["evidenceRefs"], "SOURCE_RECOVERY")


def check(path):
    with ZipFile(path) as z:
        v.need(len(z.infolist()) <= 200000 and all(re.fullmatch(r"[A-Za-z0-9_.-]{1,120}",n)
               and ".." not in n and n != "." for n in z.namelist()), "FLAT_NAMES")
        try:
            v.inventory(z)
        except v.Legacy:
            # An orphaned source extension or a present binding is a malformed new report.
            v.need(not set(z.namelist()) & s.SOURCE, "ORPHAN_SOURCE")
            if s.RECEIPT in z.namelist():
                v.need(z.getinfo(s.RECEIPT).file_size <= 65536, "RECEIPT_LIMIT")
                rec = s.decode(z.read(s.RECEIPT))
                v.need(not {"v51SummarySha256","r36SourceIndexSha256"} & rec.keys()
                       and not rec.get("requiresR36Source"), "MISSING_BOUND_SET")
            raise
        try:
            index = s.archive(z)
        except s.Absent:
            raise v.Invalid("MISSING_SOURCE_SET") from None
        r = v.root(z)
        def rows(name):
            return v.stream(z,name,r["members"][name])
        list(rows(v.TEXT))
        first = v.recompute(r,rows,v.auxiliary(r,rows))
        second = s.verify(z,index)
        check_old(z,r,index)
        check_source(z,index)
        return dict(formal=first, source=second, **cross_check(r,rows), authorizationVerified=False)


def main(argv=None):
    p=argparse.ArgumentParser(description="Rev36 联合一致性检查，不能签发质量、执行或授权证明。")
    p.add_argument("zipfile")
    try:
        result=check(p.parse_args(argv).zipfile)
        print("CONSISTENT_ONLY",json.dumps(result,ensure_ascii=False))
        return 0
    except v.Legacy:
        print("LEGACY_OR_MISSING",file=sys.stderr)
        return 3
    except Exception as err:
        print("INVALID",str(err) if isinstance(err,(v.Invalid,s.Invalid)) else type(err).__name__,file=sys.stderr)
        return 1


if __name__=="__main__":
    sys.exit(main())
