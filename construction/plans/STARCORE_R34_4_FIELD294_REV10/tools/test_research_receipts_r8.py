#!/usr/bin/env python3
"""Independent offline receipt cases, optionally also run the immutable revision-7 checker."""
import argparse
import hashlib
import importlib.util
import json
from pathlib import Path
import sys
import tempfile
import zipfile

sys.dont_write_bytecode = True
READ_ONLY = {"R11", "R14", "R18"}
SRC = "e" * 40


def fixture(root, scenario):
    raw = {}
    def put(value, captured=False):
        blob = json.dumps(value, ensure_ascii=False, sort_keys=True).encode()
        digest = hashlib.sha256(blob).hexdigest()
        filename = digest + ".json"
        (root / filename).write_bytes(blob)
        if captured:
            raw[filename] = blob
        return {"path": filename, "sha256": digest}
    engineering = scenario not in {"field_no_action_unlabelled", "readonly_reopened_same_product",
                                   "readonly_proven_empty", "readonly_missing_empty_source", "android_no_label_sentinel",
                                   "no_action_late_product", "field_cannot_claim_quality", "field_wrong_source_role",
                                   "missing_field_source"}
    scope = "ENGINEERING" if engineering else "FIELD"
    charts = {}
    pending = []
    for n in range(1, 19):
        chart = f"R{n:02}"
        normal = "READ_ONLY" if chart in READ_ONLY else "APPLIED" if engineering else "NO_ACTION"
        domain = {"sourceRun": f"run-{n}", "role": ("CONFIRM" if chart=="R11" else "FUTURE")
                  if chart in READ_ONLY else "TRAIN" if chart=="R08" else "SELECT", "throughOrdinal": 1030,
                  "datasetHash": "2"*64, "inputHash": "3"*64, "abi":"STARCORE_FIXTURE",
                  "target":"t1031", "parent":"seed", "revision":9, "availableAt":2000}
        if scenario=="field_wrong_source_role" and chart=="R06":
            domain["role"]="TRAIN"
        product = put({"chart":chart, "domain":domain, "temperature":1.0}, True)
        actual_entry = "ObservedGraph#produce"
        ps = dict(chart=chart, entry=actual_entry, domain=domain, product=product,
                  latestLabelOrdinal=None if chart=="R08" else 1029, labelsUsed=chart!="R08", scope=scope,sourceCommit=SRC)
        p_event = dict(chart=chart, entry=actual_entry, domain=domain, productHash=product["sha256"],
                       latestLabelOrdinal=ps["latestLabelOrdinal"],labelsUsed=ps["labelsUsed"], eventKey="p-"+chart,
                       phase="PRODUCED", scope=scope, sourceCommit=SRC)
        if scenario=="android_no_label_sentinel" and chart=="R08":
            ps["latestLabelOrdinal"]=p_event["latestLabelOrdinal"]=-1
        pf = put(p_event, True)
        for status in ([normal, "REJECTED"] if engineering else [normal]):
            key=f"c-{chart}-{status}"
            entry="AuditReader#read" if status=="READ_ONLY" else "ResearchWorker#applyOrReject"
            state = "window-"+chart
            base = dict(scope=scope,sourceCommit=SRC,chart=chart)
            c = dict(base, sourceDomain=domain,entry=entry,consumerVersion="v7-native-fixture", name=status,
                     status=status,changedObjects=int(status=="APPLIED"),decisionOrdinal=1031,preparedAt=2000)
            ce = dict(base, sourceDomain=domain,entry=entry,consumerVersion=c["consumerVersion"],phase="CONSUMED",
                      eventKey=key, productHash=product["sha256"],status=status,changedObjects=c["changedObjects"],
                      decisionOrdinal=1031,preparedAt=2000)
            if scenario=="no_action_late_product" and chart=="R04":
                c["preparedAt"]=ce["preparedAt"]=1999
            if status in {"APPLIED","REJECTED"}:
                c.update(kind="WINDOW",objectId=state)
                ce.update(kind="WINDOW",objectId=state)
                for phase in ["before", "after"]:
                    v=16 if phase=="after" and status=="APPLIED" else 8
                    moment = phase if scenario=="reject_after_metadata_change" and chart=="R17" and status=="REJECTED" else "fixed"
                    original=put(dict(objectId=state,kind="WINDOW",selectedWindow=v,observedAt=moment),True)
                    ce[phase+"RawSha256"] = original["sha256"]
                    fake = scenario=="unbacked_semantic_field" and chart=="R02" and phase=="after" and status=="APPLIED"
                    c[phase]=put(dict(objectId=state,kind="WINDOW",businessFields=dict(selectedWindow=99 if fake else v),
                                      rawState=original))
            if status=="APPLIED":
                c["consumeKey"]=ce["consumeKey"]="consumed:"+key
                if chart in {"R15","R16"}:
                    c["budget"]=ce["budget"]=200
            if status in {"NO_ACTION","REJECTED"}:
                reason = "OUT_OF_DOMAIN" if status=="REJECTED" else "NO_IMBALANCE"
                c["reason"]=ce["reason"]=reason
                gate = dict(chart=chart,eventKey=key,status=status,reason=reason,changedObjects=0,
                            sourceRun=domain["sourceRun"])
                if scenario=="gate_denies_rejection" and chart=="R18" and status=="REJECTED":
                    gate.update(status="APPLIED", changedObjects=1)
                c["gate"]=put(gate,True)
                ce["gateHash"]=c["gate"]["sha256"]
            if status=="READ_ONLY":
                c["sourceKeys"]=ce["sourceKeys"]=[key]
                c["readback"]=put(dict(result="row", event=key),True)
                if scenario=="duplicate_read_keys" and chart=="R11":
                    c["sourceKeys"]=ce["sourceKeys"]=[key,key]
                if scenario=="readonly_reopened_same_product" and chart=="R14":
                    c["readback"]=product
                if scenario.startswith("readonly_") and "empty" in scenario and chart=="R18":
                    c["sourceKeys"]=ce["sourceKeys"]=[]
                    ce.update(complete=scenario=="readonly_proven_empty",rowCount=0,queryKey="exactReal",
                              snapshotKey="pinned-report-job")
                    c["readback"]=put({"schemaPresent":True, "rows":[]},True)
                ce["readbackHash"]=c["readback"]["sha256"]
            if scenario=="captured_no_op_claimed_applied" and chart=="R01" and status=="APPLIED":
                ce.update(status="NO_ACTION",changedObjects=0)
            if scenario=="capture_does_not_contain_consumer" and chart=="R02" and status=="APPLIED":
                cf=put(ce, False)
            else:
                cf=put(ce,True)
            if scenario=="unrelated_object_claimed" and chart=="R05" and status=="APPLIED":
                c["objectId"]="different-object"
                for phase in ("before","after"):
                    copied=json.loads((root/c[phase]["path"]).read_text())
                    copied["objectId"]=c["objectId"]
                    c[phase]=put(copied)
            pending.append((chart,status,p_event,ps,pf,ce,c,cf))
    archive=root/"capture.zip"
    with zipfile.ZipFile(archive,"w") as z:
        for name,data in raw.items():
            z.writestr(name,data)
    capture=put(dict(scope=scope,sourceCommit=SRC,runId="case-run",sourceArtifact={
        "path":archive.name, "sha256":hashlib.sha256(archive.read_bytes()).hexdigest()}))
    for chart,status,p_event,ps,pf,ce,c,cf in pending:
        def witness(ev, fragment):
            return put({**{k:ev[k] for k in ("scope","sourceCommit","chart","phase","entry","eventKey")},
                        "captureSha256":capture["sha256"],"fragment":fragment})
        prod=put(dict(ps,original=witness(p_event,pf)))
        cons=put(dict(c,producerSha256=prod["sha256"],original=witness(ce,cf)))
        row=dict(name=status,status=status,producer=prod,consumer=cons)
        charts.setdefault(chart,[]).append(row)
        if scenario=="repeat_reject_under_another_name" and chart=="R18" and status=="REJECTED":
            charts[chart].append(dict(row,name="again",consumer=put(dict(c,name="again",producerSha256=prod["sha256"],
                                                                         original=witness(ce,cf)))))
    if scenario=="missing_field_source":
        trace=dict(scope=scope,sourceCommit=SRC,chart="R18",status="UNKNOWN",name="miss",entry="ObservedGraph#read",
                   reason="SOURCE_UNAVAILABLE",original=put(dict(error="source missing")))
        charts["R18"]=[dict(status="UNKNOWN",name="miss",trace=put(trace))]
    if scenario=="missing_engineering_negative":
        charts["R01"]=charts["R01"][:1]
    index=root/"manifest.json"
    index.write_text(json.dumps(dict(format="STARCORE_RESEARCH_RECEIPTS_1",scope=scope,sourceCommit=SRC,
        quality="PASS" if scenario=="field_cannot_claim_quality" else "NOT_EVALUATED_BY_THIS_TOOL",charts=charts,capture=capture)))
    return index


SCENARIOS = {
    # Expected outcomes from public inspect(manifest), run separate code for each version.
    "complete_engineering": ("OK","OK"),
    "field_no_action_unlabelled": ("OK","OK"),
    "captured_no_op_claimed_applied": ("OK","INVALID"),
    "capture_does_not_contain_consumer": ("OK","INVALID"),
    "unbacked_semantic_field": ("OK","INVALID"),
    "gate_denies_rejection": ("OK","INVALID"),
    "unrelated_object_claimed": ("OK","INVALID"),
    "repeat_reject_under_another_name": ("OK","INVALID"),
    "reject_after_metadata_change": ("INVALID","OK"),
    "readonly_reopened_same_product": ("INVALID","OK"),
    "readonly_proven_empty": ("INVALID","OK"),
    "readonly_missing_empty_source": ("INVALID","INVALID"),
    "android_no_label_sentinel": ("INVALID","OK"),
    "field_wrong_source_role": ("INVALID","INVALID"),
    "no_action_late_product": ("INVALID","INVALID"),
    "field_cannot_claim_quality": ("INVALID","INVALID"),
    "duplicate_read_keys": ("INVALID","INVALID"),
    "missing_field_source": ("INCOMPLETE","INCOMPLETE"),
    "missing_engineering_negative": ("INCOMPLETE","INCOMPLETE"),
}


def module(path):
    spec=importlib.util.spec_from_file_location("research_receipts_"+str(id(path)),path)
    target=importlib.util.module_from_spec(spec)
    spec.loader.exec_module(target)
    return target


def run_tests(current, previous=None):
    tools=[("R7",module(previous),0)] if previous else []
    tools.append(("R8",module(current),1))
    for name, expected in SCENARIOS.items():
        with tempfile.TemporaryDirectory() as tmp:
            index=fixture(Path(tmp),name)
            results=[]
            for title, checker, version in tools:
                try:
                    result=checker.inspect(index)
                    got="INCOMPLETE" if result["pending"] else "OK"
                except checker.BadEvidence:
                    got="INVALID"
                if got != expected[version]:
                    raise AssertionError(f"{name} {title} expected {expected[version]}, observed {got}")
                results.append(title+"="+got)
            print(name," ".join(results))
    print("SELF_TEST_OK",len(SCENARIOS),"independent manifest scenarios; synthetic only")


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--previous",type=Path,help="optional original Rev7 check_research_receipts.py")
    args=parser.parse_args()
    run_tests(Path(__file__).with_name("check_research_receipts.py"),args.previous)
