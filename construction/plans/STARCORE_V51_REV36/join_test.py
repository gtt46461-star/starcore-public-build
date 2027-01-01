"""Synthetic cross-extension tests. Recompute both roots and receipt after edits."""
import contextlib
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
    r["cutoffMs"]+=10000
    for view,role in joint.chart_roles().items():
        o=dict(view=view,role=role,verifiedSource=True,canDraw=True,historical=False,
               displaySha256="1"*64,originalSha256R35="2"*64,shown=True,drawnMarks=4,visibleMarks=2,
               runId=None,consumed=None,consumerRef=None)
        if role in ("TRAIN","SELECT"):
            o.update(runId="8"*64,consumed=True,consumerRef="proof."+view)
        data[v.FINDING].append(dict(scopeId=r["scopeId"],findingId="chart."+view,stage="CHART",
                    severity="INFO",status="OBSERVED",reasonCode="TEST",observed=o,expected=role,
                    firstSeq=None,lastSeq=None,evidenceRefs=["proof."+view],repairStep="回读",recheckId="S07.1",
                    blocksQuality=False,blocksRelease=False))
    for k in ("cutoffMs","jobId","snapshotSha256","sourceCommit","scopeId"):
        source[s.INDEX][k]=r[k]
        source[s.RECEIPT][k]=r[k]
    return data, source


def pack(data, source):
    old={name:b"synthetic\n" for name in joint.OLD}
    old["DIAGNOSTIC_SCOPE.json"]=b"{}"
    source[s.RECEIPT].update(format="R31_REPORT_SEMANTICS_V1",chapters=12,metrics=44,
                            checks={str(i):{} for i in range(96)},rawEvidence=False,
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
        d=pack(a,b)
        d["installed-app.apk"]=b"synthetic-apk"
        receipt=s.decode(d[s.RECEIPT]);receipt["rawEvidence"]=True
        d[s.RECEIPT]=st.encode(receipt); del d["DIAGNOSTIC_SCOPE.json"]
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
            ("R15",{"historical":True},"STALE_CHART"),("R01",{"originalSha256R35":None},"NO_VISIBLE_PROOF")]:
            a,b=fixture()
            finding(a,key)["observed"].update(patch)
            self.run_check(pack(a,b),1,reason)
        a,b=fixture()
        finding(a,"R08")["observed"].update(shown=None,visibleMarks=None,drawnMarks=None,consumed=None,consumerRef=None)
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

    def test_source_and_finding(self):
        for member,field,val,reason in [(s.FILES,"kind","BINARY","BINARY_TEXT"),
             (s.FILES,"contentRef",None,"CONTENT_MISSING"),(s.FINDINGS,"repairStep","","SOURCE_RECOVERY"),
             (v.FINDING,"firstSeq",100,"FINDING_RANGE"),(v.FINDING,"evidenceRefs",[],"FINDING_ACTION")]:
            a,b=fixture()
            (b if member in b else a)[member][0][field]=val
            self.run_check(pack(a,b),1,reason)


if __name__=="__main__":
    unittest.main(verbosity=2)
