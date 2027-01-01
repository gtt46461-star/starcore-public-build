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
from trace_snapshot import clock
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


def registered():
    counts = dict(checks=96, metrics=44, capabilities=82, matrices=20, logicalTables=16,
                  researchCharts=18, legacyCharts=29)
    ids = {k:set() for k in counts}
    with (HERE / "inherit.tsv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f, delimiter="\t"):
            key = row["key"].split("/")
            if row["group"] != "KEY" or key[0] not in {"checks","metrics","objects"}:
                continue
            group, identifier = key[-2:]
            v.need(group in ids and identifier not in ids[group], "DUPLICATE_REGISTRY")
            ids[group].add(identifier)
    v.need(counts == {k:len(vs) for k,vs in ids.items()}, "REGISTRY_COUNTS")
    v.need(ids["legacyCharts"] | ids["researchCharts"] == chart_roles().keys(), "CHART_REGISTRY")
    return ids


def exact(rows, column, wanted, label):
    v.need(type(rows) is list and len(rows) == len(wanted)
           and all(type(x) is dict and v.word(x.get(column)) for x in rows)
           and {x[column] for x in rows} == wanted, "REGISTRY:" + label)


def check_document(z, r, index, receipt, ids):
    # Offline only. The app uses its existing bounded reader and independent original validator.
    name = "R30_REPORT.json"
    v.need(z.getinfo(name).file_size <= 128 << 20, "DOCUMENT_OFFLINE_LIMIT")
    doc = s.decode(z.read(name))
    v.fields(doc,"snapshotWatermark chapters metricResults metricRegistryVersion objectIndex researchTables")
    mark = doc["snapshotWatermark"]
    v.fields(mark,"reportJobId sourceCommit sourceManifest")
    manifest = mark["sourceManifest"]
    v.fields(manifest,"snapshotSha256")
    v.need(mark["reportJobId"] == r["jobId"] and mark["sourceCommit"] == r["sourceCommit"]
           and manifest["snapshotSha256"] == r["snapshotSha256"], "DOCUMENT_IDENTITY")
    if "rawEvidenceIncluded" in manifest:
        v.need(manifest["rawEvidenceIncluded"] is receipt["rawEvidence"], "DOCUMENT_SCOPE")
    if v.digest(manifest.get("apkSha256")) and index["artifactSha256"] is not None:
        v.need(manifest["apkSha256"] == index["artifactSha256"], "DOCUMENT_APK")
    exact(doc["chapters"],"sectionId",{"R30_%02d"%i for i in range(1,13)},"chapters")
    for item in doc["chapters"]:
        v.need(item.get("snapshotWatermark") == mark, "CHAPTER_WATERMARK")
        if item["sectionId"] == "R30_12":
            payload = item.get("completeSnapshotEvidenceR31")
            v.fields(payload,"snapshotWatermark format facts sources sourceErrors")
            v.need(payload["format"] == "R31_COMPLETE_CAPTURED_EVIDENCE_V1"
                   and payload["snapshotWatermark"] == mark and type(payload["facts"]) is dict
                   and type(payload["sources"]) is dict and type(payload["sourceErrors"]) is list,
                   "COMPLETE_EVIDENCE")
    exact(doc["metricResults"],"metricId",ids["metrics"],"metrics")
    v.need(doc["metricRegistryVersion"] == "R31_METRICS_20261108" and
           all(type(x.get(k)) is dict for x in doc["metricResults"]
               for k in ("r31Definition","r31Evaluation")), "METRIC_BINDING")
    for group in ids.keys() - {"checks","metrics"}:
        exact(doc["objectIndex"][group]["objects"], "id" if group=="logicalTables" else "objectId",
              ids[group],group)
    exact(doc["researchTables"],"id",ids["logicalTables"],"tableReaders")


def check_catalog(z, receipt, ids):
    v.fields(receipt,"catalogPages catalogHashXor")
    names = [n for n in z.namelist() if re.fullmatch(r"catalog-[0-9]{4,}\.jsonl",n)]
    v.need(v.count(receipt["catalogPages"]) and 0 < len(names) == receipt["catalogPages"], "CATALOG_PAGES")
    v.need(set(receipt["checks"]) == ids["checks"], "CHECK_REGISTRY")
    seen, combined = set(), 0
    for name in names:
        h = sha256()
        with z.open(name) as f:
            while True:
                line = f.readline(131074)
                if not line:
                    break
                h.update(line)
                v.need(len(line.rstrip(b"\r\n")) <= 131072 and len(line) < 131074, "CATALOG_LIMIT")
                item = s.decode(line)
                if item.get("kind") != "check_result":
                    continue
                key = item["id"]
                v.need(key in ids["checks"] and key not in seen, "CATALOG_CHECK_ID")
                seen.add(key)
                check = receipt["checks"][key]
                v.fields(check, "execution_state domain_outcome health completes_contract")
                v.need(all(v.word(check[k]) and check[k] == item.get(k)
                           for k in ("execution_state","domain_outcome","health"))
                       and type(check["completes_contract"]) is bool
                       and check["completes_contract"] is item.get("completes_contract"),
                       "CATALOG_CHECK_MISMATCH:" + key)
        combined ^= int(sha256((name+"\0"+h.hexdigest()).encode()).hexdigest(),16)
    v.need(seen == ids["checks"] and receipt["catalogHashXor"] == "%064x" % combined, "CATALOG_BINDING")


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

    ids = registered()
    check_catalog(z,receipt,ids)
    check_document(z,r,index,receipt,ids)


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
    v.fields(o, "frameHash displayFrameHash consumerFrameHash drawRef")
    v.need(v.digest(o["frameHash"]) and v.digest(o["originalSha256R35"]) if verified
           else o["frameHash"] is None, "FRAME_ID:" + key)
    if o["shown"] is True:
        v.need(verified and o["frameHash"] == o["displayFrameHash"]
               and v.word(o["drawRef"]) and o["drawRef"] in row["evidenceRefs"]
               and o["drawRef"] != o["consumerRef"], "DRAW_FRAME:" + key)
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
    if o["shown"] is not True:
        v.need(o["displayFrameHash"] is None and o["drawRef"] is None, "UNPROVEN_DISPLAY:" + key)
    if o["role"] not in {"TRAIN","SELECT"}:
        v.need(o["consumed"] is None and o["consumerRef"] is None, "READ_ONLY:" + key)
    elif o["consumed"] is not None:
        v.need(verified and v.digest(o["originalSha256R35"])
               and v.digest(o["runId"]) and v.word(o["consumerRef"])
               and o["consumerRef"] in row["evidenceRefs"], "CONSUMPTION_PROOF:" + key)
    else:
        v.need(o["consumerRef"] is None, "UNSUPPORTED_CONSUMPTION:" + key)
    v.need(o["consumerFrameHash"] == (o["frameHash"] if o["consumed"] is not None else None),
           "CONSUMER_FRAME:" + key)
    return int(o["shown"] is True), int(o["consumed"] is True)


PIPE = {"INPUT_CLOCK","ENGINE_GROUP","POST_DELIVERY","TRAIN_PROGRESS","FIRST_USE","QUALITY_GAP"}
def stage_record(x,seen):
    o=x["observed"]
    stage=x["stage"]
    v.need(type(o) is dict and stage not in seen,"STAGE_DUPLICATE")
    seen.add(stage)
    v.fields(o,"scopeKey eligible excluded pending failed ok unknown firstBreak oldestMs producer consumer sourceUnitRef intervention retest rollback")
    v.need(all(v.word(o[k]) for k in ("scopeKey","producer","consumer","intervention","retest","rollback")),
           "STAGE_REVIEW")
    v.need(o["sourceUnitRef"] is None or v.word(o["sourceUnitRef"]), "STAGE_SOURCE")
    v.need(o["oldestMs"] is None or v.count(o["oldestMs"]), "STAGE_AGE")
    keys=("eligible","excluded","pending","failed","ok","unknown")
    if any(o[k] is None for k in keys):
        v.need(all(o[k] is None for k in keys) and v.word(o["firstBreak"]),"STAGE_PARTIAL")
    else:
        v.need(all(v.count(o[k]) for k in keys) and o["eligible"]==sum(o[k] for k in keys[2:]),"STAGE_COUNTS")
        v.need(o["firstBreak"] is None or v.word(o["firstBreak"]),"STAGE_BREAK")
        if o["failed"] or o["unknown"] or o["pending"] or o["sourceUnitRef"] is None:
            v.need(v.word(o["firstBreak"]),"STAGE_LOCATION")
    if o["firstBreak"] is not None:
        v.need(o["firstBreak"] in x["evidenceRefs"],"STAGE_REFERENCE")

def cross_check(r, rows):
    stages=set()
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
        if x["stage"] in PIPE:stage_record(x,stages)
        if x["stage"] == "CHART":
            u,w = chart(x,roles,seen)
            shown += u
            consumed += w
        if x["blocksQuality"]:
            issues[x["findingId"]] = (a,b)
    v.need(seen == set(roles), "MISSING_CHART")
    v.need(stages==PIPE, "MISSING_STAGE")
    factor, creation, training = {}, {}, {}
    for x in rows(v.FACTOR):
        if x["scopeId"] == r["scopeId"]:
            factor[x["factorRef"]] = (x["asOfMs"], x["inputHash"])
    for x in rows(v.CREATION):
        if x["scopeId"] == r["scopeId"]:
            creation[x["creationRef"]] = x["factorRefs"]
    for x in rows(v.TRAINING):
        v.need(x["appliedRows"] <= x["consumedRows"], "TRAINING_COUNTS")
        for k in ("trainEndSeq","validationStartSeq"):
            v.need(x[k] is None or v.count(x[k]), "TRAINING_BOUND")
        if x["scopeId"] == r["scopeId"]:
            training[x["trainingRef"]] = (x["trainEndSeq"],x["validationStartSeq"],
                                           x["appliedRows"],x["artifactHash"],x["creationRef"],x["datasetHash"],x["splitHash"])
    v.fields(r,"calendarStartSeq calendarEndSeq calendarSourceRef")
    start,end = r["calendarStartSeq"],r["calendarEndSeq"]
    v.need(v.word(r["calendarSourceRef"]) and ((r["calendar"] == 0 and start is None and end is None)
           or (r["calendar"] > 0 and v.count(start) and v.count(end) and end-start+1 == r["calendar"])),
           "CALENDAR_SPAN")
    actions, settlements = set(), set()
    prev_scheduled = None
    for i,x in enumerate(rows(v.EVENT)):
        v.fields(x,"scheduledMs openMs freezeMs inputMaxMs artifactReadyMs ackMs driftMaxAbsMs actionRef blockerRef")
        v.need(x["seq"] == start+i and v.count(x["scheduledMs"]), "CALENDAR_BOUNDARY")
        v.need(prev_scheduled is None or x["scheduledMs"] > prev_scheduled, "CALENDAR_TIME_ORDER")
        v.need(prev_scheduled is None or x["scheduledMs"]-prev_scheduled==60000, "CALENDAR_GAP")
        v.need(clock(x["issue"])==x["scheduledMs"], "ISSUE_CLOCK")
        prev_scheduled = x["scheduledMs"]
        if x["blockerRef"] is None:
            v.need(x["firstSeenMs"] is None or x["firstSeenMs"]>=x["scheduledMs"]-999, "RESULT_BEFORE_OPEN")
            v.need(x["cutMs"] <= x["scheduledMs"]-55000, "CALENDAR_CUT")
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
        used_origins = {x["creationRef"]} - {None}
        if x["trainingRef"] is not None:
            last, first, applied, artifact, origin, data, split = training[x["trainingRef"]]
            if origin is not None:
                used_origins.add(origin)
            v.need(v.digest(data) and v.digest(split), "TRAINING_IDENTITY")
            v.need(v.count(last) and last < x["seq"] and (first is None or last < first)
                   and applied > 0 and v.digest(artifact), "TRAINING_NOT_USABLE")
        used_factors = {x["factorRef"]} - {None}
        for origin in used_origins:
            used_factors.update(creation[origin])
        for ref in used_factors:
            at, identity = factor[ref]
            v.need(v.digest(identity) and v.count(at) and at < fr, "FUTURE_FACTOR")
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
