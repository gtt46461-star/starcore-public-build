"""Synthetic cross-extension tests. Recompute both roots and receipt after edits."""
import contextlib
import copy
import io
from pathlib import Path
import tempfile
import unittest
from zipfile import ZipFile, ZIP_DEFLATED
import report_test as rt
import source_test as st
import join_check as joint
from join_check import s, v


def fixture(labels="1"*250):
    data, source = rt.data(labels), st.fixture()
    r = data[v.ROOT]
    first = 400 if labels else None
    r.update(calendarSourceRef="S01.calendar",calendarStartSeq=first,
             calendarEndSeq=399+len(labels) if labels else None)
    for i,x in enumerate(data[v.EVENT]):
        extra = dict(scheduledMs=x["cutMs"]+55000,blockerRef=None,actionRef=None,freezeMs=None,
                     inputMaxMs=None,artifactReadyMs=None,ackMs=None)
        for key in ("scheduledMs","cutMs","decisionAtMs","firstSeenMs"):
            if key in x and x[key] is not None:
                x[key] += 10000
        extra["scheduledMs"] += 10000
        extra.update(openMs=extra["scheduledMs"]-60000,driftMaxAbsMs=250)
        if x["issued"]:
            extra.update(actionRef="act"+str(i),freezeMs=x["cutMs"]-1000,inputMaxMs=x["cutMs"]-1001,
                         artifactReadyMs=x["cutMs"]-1001,ackMs=x["cutMs"])
        x.update(extra)
        x["issue"]="20261201%04d"%(i+400)
        if x["firstSeenMs"] is not None:x["firstSeenMs"]+=55000
    r["cutoffMs"]+=10000
    for stage in sorted(joint.PIPE):
        o=dict(scopeKey="test",eligible=1,excluded=0,pending=0,failed=0,ok=1,unknown=0,
               firstBreak=None,oldestMs=None,producer="A",consumer="B",sourceUnitRef="U1",
               intervention="verify",retest="fixture",rollback="parent")
        data[v.FINDING].append(dict(scopeId=r["scopeId"],findingId="stage."+stage,stage=stage,
              severity="INFO",status="OBSERVED",reasonCode="TEST",observed=o,expected="fixture",
              firstSeq=None,lastSeq=None,evidenceRefs=["trace"],repairStep="回读",recheckId="S06.2",
              blocksQuality=False,blocksRelease=False))
    for view,role in joint.chart_roles().items():
        frame = st.digest(("frame:"+view).encode())
        o=dict(frameHash=frame,displayFrameHash=frame,consumerFrameHash=None,drawRef="draw."+view,view=view,role=role,verifiedSource=True,canDraw=True,historical=False,
               displaySha256="1"*64,originalSha256R35="2"*64,shown=True,drawnMarks=4,visibleMarks=2,
               runId=None,consumed=None,consumerRef=None)
        if role in ("TRAIN","SELECT"):
            o.update(consumerFrameHash=frame,runId="8"*64,consumed=True,consumerRef="proof."+view)
        data[v.FINDING].append(dict(scopeId=r["scopeId"],findingId="chart."+view,stage="CHART",
                    severity="INFO",status="OBSERVED",reasonCode="TEST",observed=o,expected=role,
                    firstSeq=None,lastSeq=None,evidenceRefs=["proof."+view,"draw."+view],repairStep="回读",recheckId="S07.1",
                    blocksQuality=False,blocksRelease=False))
    for k in ("cutoffMs","jobId","snapshotSha256","sourceCommit","scopeId"):
        source[s.INDEX][k]=r[k]
        source[s.RECEIPT][k]=r[k]
    return data, source


def document(source, raw):
    ids=joint.registered()
    r=source[s.INDEX]
    mark=dict(reportJobId=r["jobId"],sourceCommit=r["sourceCommit"],
              sourceManifest=dict(snapshotSha256=r["snapshotSha256"],rawEvidenceIncluded=raw,
                                  apkSha256=r["artifactSha256"]))
    chapters=[dict(sectionId="R30_%02d"%i,snapshotWatermark=mark) for i in range(1,13)]
    chapters[-1]["completeSnapshotEvidenceR31"]=dict(format="R31_COMPLETE_CAPTURED_EVIDENCE_V1",
                            facts={},sources={},sourceErrors=[],snapshotWatermark=mark)
    obj={}
    for key in sorted(ids.keys()-{"metrics","checks"}):
        attr="id" if key=="logicalTables" else "objectId"
        obj[key]=dict(objects=[{attr:item} for item in sorted(ids[key])])
    return dict(snapshotWatermark=mark,chapters=chapters,objectIndex=obj,
                researchTables=obj["logicalTables"]["objects"],metricRegistryVersion="R31_METRICS_20261108",
                metricResults=[dict(metricId=item,r31Definition={},r31Evaluation={}) for item in sorted(ids["metrics"])])


def pack(data, source, raw=False):
    # Express test times as offsets in the cases, write real UTC issue stamps to disk.
    data,source=copy.deepcopy((data,source))
    base=joint.clock('202612010400')-65500
    for e in data[v.EVENT]:
        for k in ('openMs','freezeMs','inputMaxMs','artifactReadyMs','ackMs','scheduledMs','cutMs','decisionAtMs','firstSeenMs'):
            if e[k] is not None:e[k]+=base
    for f in data[v.FACTOR]:
        if f["asOfMs"] is not None:f["asOfMs"]+=base
    for r in (data[v.ROOT],source[s.INDEX],source[s.RECEIPT]):r['cutoffMs']+=base
    old={name:b"synthetic\n" for name in joint.OLD}
    if not raw:
        old["DIAGNOSTIC_SCOPE.json"]=b"{}"
    old["R30_REPORT.json"]=st.encode(document(source,raw))
    checks={k:dict(execution_state="EXECUTED",domain_outcome="OBSERVED",health="OBSERVED",
             completes_contract=True) for k in sorted(joint.registered()["checks"])}
    name="catalog-0001.jsonl"
    old[name]=b"".join(st.encode(dict(item,id=k,kind="check_result")) for k,item in checks.items())
    combined=st.digest((name+"\0"+st.digest(old[name])).encode())
    source[s.RECEIPT].update(format="R31_REPORT_SEMANTICS_V1",chapters=12,metrics=44,
                            checks=checks,rawEvidence=raw,catalogPages=1,catalogHashXor=combined,
                            reportSha256=st.digest(old["R30_REPORT.json"]),
                            readableSha256R35=st.digest(old["REPORT_DETAILS.txt"]))
    enc=rt.pack(data)
    source[s.SUMMARY]=data[v.ROOT]
    both={**old,**enc,**st.pack(source)}
    assert both[s.SUMMARY]==enc[v.ROOT]
    return both


def finding(data, view):
    return next(x for x in data[v.FINDING] if x["findingId"]=="chart."+view)


class Joined(unittest.TestCase):
    def setUp(self):
        tmp=tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.zip=Path(tmp.name)/"test.zip"

    def run_check(self,members,status=0,why=None):
        with ZipFile(self.zip,"w",ZIP_DEFLATED) as z:
            for n,b in members.items():
                z.writestr(n,b)
        out,err=io.StringIO(),io.StringIO()
        with contextlib.redirect_stdout(out),contextlib.redirect_stderr(err):
            code = joint.main([str(self.zip)])
        self.assertEqual(code,status,err.getvalue())
        if why:
            self.assertIn(why,err.getvalue())
        if not status:
            obj=joint.json.loads(out.getvalue().split(" ",1)[1])
            self.assertFalse(obj["authorizationVerified"])
            return obj

    def test_baseline(self):
        for labels in ("1"*250,"0"*260,"1"*249+"?","...",""):
            obj=self.run_check(pack(*fixture(labels)))
            self.assertEqual((obj["charts"],obj["matchedVisible"],obj["consumedResearch"]),(47,47,15))
            self.assertEqual(obj["formal"]["qualityPassed"],labels=="1"*250)

    def test_old_members_and_scope(self):
        d=pack(*fixture())
        self.run_check({"R30_REPORT.json":b"{}"},3)
        self.run_check({s.RECEIPT:d[s.RECEIPT]},1,"MISSING_BOUND_SET")
        self.run_check({**d,"snapshot.db":b"absent"},1,"DIAGNOSTIC_SCOPE")
        self.run_check({**d,"x/y":b"abc"},1,"FLAT_NAMES")
        self.run_check({**d,"R30_REPORT.json":b"changed"},1,"OLD_BINDING")
        self.run_check({k:b for k,b in d.items() if k not in s.SOURCE},1)
        self.run_check({k:b for k,b in d.items() if k not in v.FULL},1)
        raw=b"demo"; a,b=fixture()
        for x in (a[v.ROOT],b[s.INDEX],b[s.RECEIPT]):
            x["snapshotSha256"]=st.digest(raw)
        b[s.INDEX]["artifactSha256"]=st.digest(b"synthetic-apk")
        d=pack(a,b,raw=True)
        d["installed-app.apk"]=b"synthetic-apk"
        self.run_check({**d,"snapshot.db":raw})
        self.run_check({**d,"snapshot.db":b"bad"},1,"RAW_BINDING")
        self.run_check({**d,"snapshot.db":raw,"installed-app.apk":b"other"},1,"INSTALLED_BINDING")

    def test_chart_set_and_roles(self):
        a,b=fixture();a[v.FINDING].pop()
        self.run_check(pack(a,b),1,"MISSING_CHART")
        for key,patch,reason in [
            ("R08",{"role":"SELECT"},"CHART_ID_OR_ROLE"),("R01",{"view":"R03"},"CHART_ID_OR_ROLE"),
            ("R11",{"consumed":True},"READ_ONLY"),("R14",{"consumed":False},"READ_ONLY"),
            ("R18",{"consumerRef":"one"},"READ_ONLY"),("R02",{"consumerRef":"other"},"CONSUMPTION_PROOF"),
            ("status",{"visibleMarks":0},"NO_VISIBLE_PROOF"),("R07",{"drawnMarks":1},"NO_VISIBLE_PROOF"),
            ("R08",{"consumerFrameHash":"0"*64},"CONSUMER_FRAME"),
            ("R03",{"displayFrameHash":"0"*64},"DRAW_FRAME"),
            ("R09",{"drawRef":"proof.R09"},"DRAW_FRAME"),
            ("R15",{"historical":True},"STALE_CHART"),("R01",{"originalSha256R35":None},"FRAME_ID")]:
            a,b=fixture()
            finding(a,key)["observed"].update(patch)
            self.run_check(pack(a,b),1,reason)
        a,b=fixture()
        finding(a,"R08")["observed"].update(shown=None,visibleMarks=None,drawnMarks=None,consumed=None,consumerRef=None,
                                          drawRef=None,displayFrameHash=None,consumerFrameHash=None)
        result=self.run_check(pack(a,b))
        self.assertEqual((result["matchedVisible"],result["consumedResearch"]),(46,14))
        obs=finding(a,"R08")["observed"]
        obs.update(shown=False,drawnMarks=0,visibleMarks=0)
        self.run_check(pack(a,b),1,"NO_DRAW_FAILURE")
        obs.update(failureRef="proof.R08")
        self.assertEqual(self.run_check(pack(a,b))["matchedVisible"],46)

    def test_clock_and_identity(self):
        for k,patch,reason in [
            (v.ROOT,{"calendarEndSeq":650},"CALENDAR_SPAN"),
            (v.ROOT,{"calendarEndSeq":650,"calendarStartSeq":401},"CALENDAR_BOUNDARY"),
            (v.EVENT,{"actionRef":"act1"},"DUPLICATE:actionRef"),(v.EVENT,{"settlementRef":"1"},"DUPLICATE:settlementRef"),
            (v.EVENT,{"openMs":4500},"WINDOW_CLOCK"),(v.EVENT,{"openMs":6500},"WINDOW_CLOCK"),
            (v.EVENT,{"openMs":5499},"CLOCK"),(v.EVENT,{"driftMaxAbsMs":251},"WINDOW_CLOCK"),
            (v.EVENT,{"cutMs":10499,"ackMs":10499},"CLOCK"),
            (v.EVENT,{"reasonCode":"SOURCE_UNKNOWN"},"UNOBSERVED_ACTION"),
            (v.EVENT,{"inputMaxMs":9500},"CLOCK"),(v.EVENT,{"artifactReadyMs":9501},"CLOCK"),
            (v.EVENT,{"ackMs":10501},"CLOCK"),(v.EVENT,{"policyVersion":None},"MISSING_RECEIPT")]:
            a,b=fixture()
            (a[k] if k==v.ROOT else a[k][0]).update(patch)
            self.run_check(pack(a,b),1,reason)
        a,b=fixture()
        a[v.EVENT][0].update(openMs=4501,freezeMs=8501,inputMaxMs=8500,artifactReadyMs=8500,
                             cutMs=9501,decisionAtMs=9501,ackMs=9501)
        self.assertTrue(self.run_check(pack(a,b))["formal"]["qualityPassed"])
        a[v.EVENT][0].update(freezeMs=8502)
        self.run_check(pack(a,b),1,"CLOCK")
        a,b=fixture()
        a[v.ROOT].update(evidenceComplete=False,qualityPassed=False)
        a[v.EVENT][0].update(ackMs=10501,blockerRef="late")
        self.run_check(pack(a,b),1,"EVIDENCE_BLOCKER")
        a[v.FINDING].append(dict(finding(a,"R01"),findingId="late",reasonCode="DECISION_LATE",stage="ACK",
                                   blocksQuality=True,observed=10501,expected=10500,firstSeq=400,lastSeq=400))
        self.assertFalse(self.run_check(pack(a,b))["formal"]["qualityPassed"])
        a[v.FINDING][-1].update(firstSeq=401,lastSeq=401)
        self.run_check(pack(a,b),1,"BLOCKER_RANGE")

    def test_factor_and_training(self):
        a,b=fixture()
        x=a[v.EVENT][0]
        x.update(factorRef="f",trainingRef="t")
        a[v.FACTOR]=[dict(scopeId="demo",factorRef="f",factorId="factor",version="v1",inputHash="1"*64,
                      asOfMs=9499,validRows=1,missingRows=0,status="OK",reasonCode="TEST")]
        a[v.TRAINING]=[dict(scopeId="demo",trainingRef="t",creationRef=None,datasetHash="a"*64,
                         splitHash="b"*64,trainEndSeq=390,validationStartSeq=391,seed=0,artifactHash="c"*64,
                         consumedRows=2,appliedRows=1,status="OK",reasonCode="TEST")]
        self.run_check(pack(a,b))
        for k,field,n,reason in [(v.FACTOR,"asOfMs",9500,"FUTURE_FACTOR"),
                 (v.TRAINING,"appliedRows",3,"TRAINING_COUNTS"),(v.TRAINING,"trainEndSeq",400,"TRAINING_NOT_USABLE"),
                 (v.TRAINING,"validationStartSeq",390,"TRAINING_NOT_USABLE"),(v.TRAINING,"appliedRows",0,"TRAINING_NOT_USABLE")]:
            old=a[k][0][field]
            a[k][0][field]=n
            self.run_check(pack(a,b),1,reason)
            a[k][0][field]=old

    def test_inherited_factor_and_calendar(self):
        a,b=fixture()       
        a[v.FACTOR]=[dict(scopeId="demo",factorRef="f",factorId="factor",version="v1",inputHash="1"*64,
                             asOfMs=9500,validRows=1,missingRows=0,status="OK",reasonCode="TEST")]
        a[v.CREATION]=[dict(scopeId="demo",creationRef="c",factorRefs=["f"],runId="c"*64,proposalId="p",parentHash="a"*64,childHash="b"*64,generation=1,seed=0,budget=2,consumerVersion="x",receiptHash="d"*64,status="OK",reasonCode="TEST")]
        a[v.TRAINING]=[dict(scopeId="demo",trainingRef="t",creationRef="c",datasetHash="a"*64,
                                splitHash="b"*64,trainEndSeq=390,validationStartSeq=391,seed=0,artifactHash="c"*64,
                                consumedRows=2,appliedRows=1,status="OK",reasonCode="TEST")]
        a[v.EVENT][0].update(trainingRef="t")
        self.run_check(pack(a,b),1,"FUTURE_FACTOR")
        a[v.FACTOR][0]["asOfMs"]=9499
        self.run_check(pack(a,b))
        a[v.TRAINING][0]["splitHash"]=None
        self.run_check(pack(a,b),1,"TRAINING_IDENTITY")
        a,b=fixture("..")
        a[v.EVENT][1].update(scheduledMs=a[v.EVENT][0]["scheduledMs"])
        self.run_check(pack(a,b),1,"CALENDAR_TIME_ORDER")
        a[v.EVENT][1].update(scheduledMs=125500,cutMs=70501)
        self.run_check(pack(a,b),1,"CALENDAR_CUT")

    def test_stage_counts(self):
        a,b=fixture()
        first=a[v.FINDING][0]["observed"]
        first.update(failed=1)
        self.run_check(pack(a,b),1,"STAGE_COUNTS")
        first.update(eligible=2)
        self.run_check(pack(a,b),1,"STAGE_LOCATION")
        first.update(firstBreak="unknown")
        self.run_check(pack(a,b),1,"STAGE_REFERENCE")
        first.update(firstBreak="trace")
        self.run_check(pack(a,b))
        first.update(eligible=None)
        self.run_check(pack(a,b),1,"STAGE_PARTIAL")
        first.update(failed=None,ok=None,unknown=None,excluded=None,pending=None)
        self.run_check(pack(a,b))
        a[v.FINDING].pop(0)
        self.run_check(pack(a,b),1,"MISSING_STAGE")

    def test_game_calendar(self):
        for patch,reason in [({"issue":"202612010402"},"ISSUE_CLOCK"),
                   ({"scheduledMs":185500,"issue":"202612010402"},"CALENDAR_GAP"),
                   ({"firstSeenMs":124500},"RESULT_BEFORE_OPEN")]:
            a,b=fixture("..")
            a[v.EVENT][1].update(patch)
            self.run_check(pack(a,b),1,reason)

    def test_registered_old_body(self):
        d=pack(*fixture())
        for part,why in [("identity","DOCUMENT_IDENTITY"),("chapter","CHAPTER_WATERMARK"),
                         ("metric","REGISTRY:metrics"),("object","REGISTRY:capabilities"),
                         ("checks","CHECK_REGISTRY"),("health","CATALOG_CHECK_MISMATCH"),
                         ("catalog","CATALOG_BINDING")]:
            doc=s.decode(d["R30_REPORT.json"])
            receipt=s.decode(d[s.RECEIPT])
            checks=receipt["checks"]
            if part=="identity": doc["snapshotWatermark"]["reportJobId"]="other"
            if part=="chapter": doc["chapters"][0]["snapshotWatermark"]["reportJobId"]="other"
            if part=="metric": doc["metricResults"][0]["metricId"]="M99"
            if part=="object": doc["objectIndex"]["capabilities"]["objects"][0]["objectId"]="F99"
            if part=="checks": checks["RSEC-008"]=checks.pop("RSEC-001")
            if part=="health": checks["RSEC-001"]["health"]="OTHER"
            if part=="catalog": receipt["catalogHashXor"]="0"*64
            new=st.encode(doc)
            receipt["reportSha256"]=st.digest(new)
            self.run_check({**d,"R30_REPORT.json":new,s.RECEIPT:st.encode(receipt)},1,why)
        receipt=s.decode(d[s.RECEIPT])
        receipt["reportSha256"]=st.digest(b"synthetic")
        self.run_check({**d,"R30_REPORT.json":b"synthetic",s.RECEIPT:st.encode(receipt)},1)

    def test_source_and_finding(self):
        for member,field,val,reason in [(s.FILES,"kind","BINARY","BINARY_TEXT"),
             (s.FILES,"contentRef",None,"CONTENT_MISSING"),(s.FINDINGS,"repairStep","","SOURCE_RECOVERY"),
             (v.FINDING,"firstSeq",100,"FINDING_RANGE"),(v.FINDING,"evidenceRefs",[],"FINDING_ACTION")]:
            a,b=fixture()
            (b if member in b else a)[member][0][field]=val
            self.run_check(pack(a,b),1,reason)


if __name__=="__main__":
    unittest.main(verbosity=2)
