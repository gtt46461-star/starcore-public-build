"""Synthetic source extension tests. No Git, app files, or external packages required."""
import contextlib
import copy
from hashlib import sha256
import io
import json
from pathlib import Path
import tempfile
import unittest
import warnings
from zipfile import ZipFile, ZIP_DEFLATED
import source_check as s


def encode(x):
    return (json.dumps(x, ensure_ascii=False) + "\n").encode()


def digest(b):
    return sha256(b).hexdigest()


def fixture():
    identity = dict(jobId="1"*64, snapshotSha256="2"*64, sourceCommit="3"*40, scopeId="scope", cutoffMs=999)
    r = dict(identity, schema="R36_SOURCE_1", sourceTree="4"*40, buildId="prod", variant="release",
             applicationId="test.synthetic", versionCode=1, versionName="1.0", artifactSha256="5"*64,
             inventoryHash="6"*64, mapHash="7"*64, evidenceComplete=True, limitations=[],
             totals=dict(files=2, bytes=7, spans=2, findings=1))
    old = {k:identity[k] for k in ("jobId", "snapshotSha256", "sourceCommit")}
    # Only the summary fields used by this independent checker are synthesized.
    summary = dict(identity, schema="V51_REPORT_1")
    variants = [dict(buildId=i, status="INCLUDED", evidenceRefs=["pack:"+i]) for i in ("prod", "test")]
    file1 = dict(fileId="f1", origin="TREE", pathLabel="example/demo", kind="TEXT", byteLength=7,
                 encoding="UTF-8", codePoints=7, lineCount=1, contentRef="ref1", sourceRefs=[],
                 variantStates=variants, spanCount=2, findingCount=1)
    file2 = dict(file1, fileId="f2", origin="GENERATED", pathLabel="empty", byteLength=0, codePoints=0,
                 lineCount=0, contentRef="ref2", sourceRefs=["f1"], spanCount=0, findingCount=0)
    seen = dict(environment="JVM", buildId="test", windowId="w", unit="method:A()", status="EXECUTED",
                reasonCode="COVERED", hits=2, expectedCount=1, evidenceRefs=["test:1"])
    zero = dict(seen, environment="ANDROID", unit="branch:B", status="NOT_HIT", reasonCode="ZERO",
                hits=0, coverageComplete=True, testRan=True)
    run = dict(seen, environment="FORMAL", buildId="prod", unit="event:commit", evidenceRefs=["app:1"])
    a = dict(fileId="f1", spanId="s1", startByte=0, endByte=4, firstLine=1, lastLine=1, kind="CODE",
             symbolRefs=["A"], buildRefs=["bind1"], observations=[seen, zero, run], findingRefs=["d"])
    b = dict(a, spanId="s2", startByte=4, endByte=7, observations=[copy.deepcopy(seen)], findingRefs=[])
    finding = dict(findingId="d", fileId="f1", spanRefs=["s1"], requirementRefs=["R"], stage="test",
                   severity="INFO", reasonCode="ZERO", observed=0, expected=1, evidenceRefs=["test:1"],
                   impact="demo", owner="QA", repairStep="add case", counterexample="input1", recheckId="T1",
                   status="OPEN", blocksRelease=False)
    return {s.INDEX:r, s.SUMMARY:summary, s.RECEIPT:old, s.FILES:[file1,file2],
            s.SPANS:[a,b], s.FINDINGS:[finding]}


def pack(x):
    # Rebind all hashes even for malformed projections, to exercise semantic checks.
    r = x[s.INDEX]
    r["members"] = {}
    data = {}
    for name in sorted(s.LEAVES):
        b = b"".join(encode(obj) for obj in x[name])
        data[name] = b
        r["members"][name] = dict(rows=len(x[name]), bytes=len(b), sha256=digest(b))
    data[s.INDEX] = encode(r)
    data[s.SUMMARY] = encode(x[s.SUMMARY])
    data[s.RECEIPT] = encode(dict(x[s.RECEIPT], r36SourceIndexSha256=digest(data[s.INDEX]),
                                  v51SummarySha256=digest(data[s.SUMMARY])))
    return data


class TestSource(unittest.TestCase):
    def setUp(self):
        d = tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parent)
        self.addCleanup(d.cleanup)
        self.file = Path(d.name)/"example.zip"

    def verify(self, data, status=0, duplicate=False):
        with ZipFile(self.file,"w",ZIP_DEFLATED) as z:
            for name, b in data.items():
                z.writestr(name,b)
            if duplicate:
                with warnings.catch_warnings():
                    warnings.simplefilter("ignore",UserWarning)
                    z.writestr(s.SPANS,data[s.SPANS])
        out,err = io.StringIO(),io.StringIO()
        with contextlib.redirect_stdout(out),contextlib.redirect_stderr(err):
            code = s.main([str(self.file)])
        self.assertEqual(code,status,err.getvalue())
        if code == 0:
            result = json.loads(out.getvalue().split(" ",1)[1])
            self.assertFalse(result["sourceCertified"] or result["authorizationVerified"])
            return result

    def test_complete_and_duplicate_unit(self):
        a = fixture()
        result = self.verify(pack(a))
        self.assertEqual(result["units"],3)
        a[s.SPANS][1]["observations"][0]["hits"] = 9
        self.verify(pack(a),1)

    def test_binary_and_unknown(self):
        x = fixture()
        x[s.FILES][0].update(kind="BINARY",encoding=None,codePoints=None,lineCount=None)
        for row in x[s.SPANS]:
            row.update(firstLine=None,lastLine=None)
            row["observations"]=[dict(row["observations"][0],status="UNKNOWN",hits=None,
                                      reasonCode="NO_MAP",evidenceRefs=[])]
        x[s.INDEX].update(evidenceComplete=False,limitations=["NO_MAP"])
        self.verify(pack(x))
        x[s.SPANS][0]["observations"][0]["hits"]=0
        self.verify(pack(x),1)

    def test_missing_inventory(self):
        x = fixture()
        x[s.INDEX].update(evidenceComplete=False,inventoryHash=None,mapHash=None,limitations=["NO_MANIFEST"],
                          totals=dict(files=None,bytes=None,spans=None,findings=1))
        x[s.FILES]=[];x[s.SPANS]=[]
        x[s.FINDINGS][0].update(fileId=None,spanRefs=[],impact="whole build",blocksRelease=True)
        self.assertFalse(self.verify(pack(x))["inventoryAvailable"])
        x[s.INDEX]["evidenceComplete"]=True
        self.verify(pack(x),1)
        x[s.INDEX]["evidenceComplete"]=False
        x[s.FINDINGS]=[];x[s.INDEX]["totals"]["findings"]=0
        self.verify(pack(x),1)

    def test_receipt_and_summary(self):
        b = pack(fixture())
        for n in (s.INDEX,s.SUMMARY):
            self.verify({**b,n:b[n]+b" "},1)
        for n,k in [(s.RECEIPT,"jobId"),(s.SUMMARY,"scopeId"),(s.SUMMARY,"cutoffMs"),
                    (s.INDEX,"snapshotSha256"),(s.RECEIPT,"sourceCommit")]:
            a=fixture()
            a[n][k]=500 if k=="cutoffMs" else "9"*64
            self.verify(pack(a),1)

    def test_legacy_and_missing(self):
        b=pack(fixture())
        self.verify({"R30_REPORT.json":b"{}"},3)
        self.verify({s.SUMMARY:b[s.SUMMARY],s.RECEIPT:encode({"v51SummarySha256":digest(b[s.SUMMARY])})},3)
        self.verify({s.RECEIPT:b[s.RECEIPT]},1)
        self.verify({s.RECEIPT:encode({"requiresR36Source":True})},1)
        for n in b:
            self.verify({k:v for k,v in b.items() if k!=n},1)

    def test_member_names_and_integrity(self):
        b=pack(fixture())
        self.verify(b,1,duplicate=True)
        for name in ("R36_SOURCE_MORE.json","../unwanted","/absolute","unsafe\\entry"):
            self.verify({**b,name:b""},1)
        self.verify({**b,s.FILES:b[s.FILES].replace(b"demo",b"fake")},1)
        self.verify({**b,s.RECEIPT:b'{"jobId":"twice",'+b[s.RECEIPT][1:]},1)
        self.verify({**b,s.RECEIPT:b" "*65537},1)

    def test_span_invariants(self):
        for i,key,value in [(0,"startByte",1),(1,"startByte",5),(1,"startByte",3),(1,"endByte",8),
                            (1,"endByte",6),(0,"endByte",0),(1,"spanId","s1"),(0,"fileId","f3"),
                            (1,"lastLine",2),(0,"findingRefs",[])]:
            a=fixture()
            a[s.SPANS][i][key]=value
            self.verify(pack(a),1)
        a=fixture();a[s.SPANS].pop();a[s.FILES][0]["spanCount"]=1;a[s.INDEX]["totals"]["spans"]=1
        self.verify(pack(a),1)

    def test_status_constraints(self):
        for i,key,value in [(0,"hits",0),(0,"hits",True),(0,"evidenceRefs",[]),(1,"hits",1),
                            (1,"testRan",False),(1,"coverageComplete",False),(2,"buildId","test"),
                            (2,"status","NOT_HIT"),(2,"status","MADE_UP")]:
            a=fixture()
            a[s.SPANS][0]["observations"][i][key]=value
            self.verify(pack(a),1)
        for state in ("SKIPPED","NOT_RUN","NOT_PACKAGED","NON_EXECUTABLE","UNKNOWN"):
            a=fixture()
            ob=a[s.SPANS][0]["observations"][2]
            ob.update(status=state,hits=None,reasonCode=state)
            self.verify(pack(a))
            ob["hits"]=0
            self.verify(pack(a),1)

    def test_file_and_build_consistency(self):
        for field in ("line_tail","line_gap","duplicate_path","excluded_build","encoding"):
            a=fixture()
            if field=="line_tail":
                a[s.FILES][0]["lineCount"]=2
            if field=="line_gap":
                a[s.FILES][0]["lineCount"]=3
                a[s.SPANS][1].update(firstLine=3,lastLine=3)
            if field=="duplicate_path":
                a[s.FILES][1].update(origin="TREE",pathLabel="example/demo")
            if field=="excluded_build":
                a[s.FILES][0]["variantStates"][0]["status"]="NOT_PACKAGED"
            if field=="encoding":
                a[s.FILES][0]["encoding"]=None
            self.verify(pack(a),1)
        a=fixture()
        a[s.FILES][0]["lineCount"]=2
        a[s.SPANS][1].update(firstLine=2,lastLine=2)
        self.verify(pack(a))

    def test_cross_refs_and_totals(self):
        for key in ("files","spans","bytes","findings"):
            a=fixture();a[s.INDEX]["totals"][key]+=1
            self.verify(pack(a),1)
        for key,val in [("spanRefs",["s2"]),("fileId","f2"),("spanRefs",["missing"])]:
            a=fixture();a[s.FINDINGS][0][key]=val
            self.verify(pack(a),1)
        a=fixture();a[s.FILES].reverse()
        self.verify(pack(a),1)


if __name__=="__main__":
    unittest.main(verbosity=2)
