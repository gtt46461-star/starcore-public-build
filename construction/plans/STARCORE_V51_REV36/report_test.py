"""Standard-library synthetic fixtures. Nothing persists, no production files used."""
import contextlib
from hashlib import sha256
import io
import json
from pathlib import Path
import tempfile
import unittest
import warnings
from zipfile import ZipFile, ZIP_DEFLATED
import report_check as c


def encode(x):
    return (json.dumps(x, ensure_ascii=False, allow_nan=False) + "\n").encode()


def data(labels, certificate=False, release=False, complete=True):
    # 0/1 settled, ? missing receipt, . skipped. Each expected window is sliced independently.
    e, w, used = [], [], []
    for i, s in enumerate(labels):
        issued = s != "."
        known = s in "01"
        row = dict(scopeId="demo", seq=i+400, issue=str(400+i), cutMs=i*60000+500,
                   firstSeenMs=i*60000+501 if known else None, issued=issued,
                   ticket=dict(position=2, numbers=[1, 4, 10]) if issued else None,
                   outcome=([2, 1]+list(range(3,11)) if s=="1" else list(range(1,11))) if known else None,
                   hit=int(s) if known else None, reasonCode="TEST", eventId=str(i),
                   decisionAtMs=i*60000+499 if issued else None, policyVersion="demo",
                   factorRef=None, creationRef=None, trainingRef=None, settlementRef=str(i) if known else None)
        e.append(row)
        if issued:
            used.append((i+400, s))
    for j in range(len(used)-249):
        part = used[j:j+250]
        x = [v for _, v in part]
        h, u = x.count("1"), x.count("?")
        w.append(dict(scopeId="demo", startSeq=part[0][0], endSeq=part[-1][0], hits=h, unknown=u,
                      status="UNKNOWN" if u else ("FAIL" if h<88 else "PASS"), optimisticPass=h+u>=88))
    settled = labels.replace("?", "").replace(".", "")
    full = [v["hits"] for v in w if not v["unknown"]]
    quality = bool(complete and full and "?" not in labels and min(full)>=88 and
                   settled.count("1")/len(settled)>=.36 and len(used)/len(e)>=.30)
    r = dict(schema="V51_REPORT_1", jobId="a"*64, snapshotSha256="b"*64, sourceCommit="c"*40,
             cutoffMs=60000*len(e), scopeId="demo", policyHash="d"*64, datasetHash="e"*64, mode="FORMAL",
             evidenceComplete=complete, certificatePassed=certificate, qualityPassed=quality, releaseEligible=release,
             calendar=len(e), issued=len(used), settled=len(settled), hits=settled.count("1"), unknown=labels.count("?"),
             windowCount=len(w), completeWindows=len(full), failedWindows=sum(h<88 for h in full),
             worst250=min(full, default=None), maxMissRun=max(map(len, settled.split("1"))))
    return {c.ROOT:r, c.TEXT:"独立合成演示，无实际授权。\n".encode(), c.EVENT:e, c.WINDOW:w,
            c.FACTOR:[], c.TRAINING:[], c.CREATION:[], c.FINDING:[]}


def pack(a):
    r = a[c.ROOT]
    r["members"] = {}
    b = {}
    for name in sorted(c.EXTRA):
        raw = a[name] if name==c.TEXT else b"".join(map(encode,a[name]))
        b[name] = raw
        r["members"][name] = dict(sha256=sha256(raw).hexdigest(), bytes=len(raw),
                                  rows=None if name==c.TEXT else len(a[name]))
    b[c.ROOT] = encode(r)
    return b


class Report(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parent)
        self.addCleanup(tmp.cleanup)
        self.path = Path(tmp.name)/"test.zip"

    def runzip(self, members, code=0, duplicate=False):
        with ZipFile(self.path, "w", ZIP_DEFLATED) as z:
            for k, v in members.items():
                z.writestr(k,v)
            if duplicate:
                with warnings.catch_warnings():
                    warnings.simplefilter("ignore", UserWarning)
                    z.writestr(c.ROOT,members[c.ROOT])
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            self.assertEqual(code,c.main([str(self.path)]),err.getvalue())
        if code==0:
            result=json.loads(out.getvalue().split(" ",1)[1])
            self.assertFalse(result["authorizationVerified"])
            return result

    def test_quality_edges(self):
        for s, ok in [("",False),("."*300,False),("1"*249,False),("1"*90+"0"*160,True),
                      ("1"*89+"0"*161,False),("1"*88+"0"*162+"1"*50,True),
                      ("1"*87+"0"*163+"1"*50,False),("1"*300+"."*700,True),
                      ("1"*300+"."*701,False),("10."*260,True)]:
            with self.subTest(label=len(s), ok=ok):
                self.assertEqual(self.runzip(pack(data(s)))["qualityPassed"],ok)

    def test_unknown(self):
        for s in ["1"*249+"?","0"*100+"?"+"0"*150,"1"*249+"?"+"1"*251]:
            a=data(s)
            self.assertFalse(self.runzip(pack(a))["qualityPassed"])
            a[c.WINDOW][0]["status"]="PASS"
            self.runzip(pack(a),1)
        a=data("0"*249+"?")
        a[c.WINDOW][0]["optimisticPass"]=True
        self.runzip(pack(a),1)

    def test_release(self):
        self.assertTrue(self.runzip(pack(data("1"*250,True,True)))["releaseClaim"])
        self.assertFalse(self.runzip(pack(data("1"*250,True,False)))["releaseClaim"])
        for s, cert in [("1"*250,False),("0"*250,True),("1"*250+"?",True),("",True)]:
            self.runzip(pack(data(s,cert,True)),1)
        a=data("1"*250,complete=False)
        self.assertFalse(self.runzip(pack(a))["qualityPassed"])
        a[c.ROOT]["qualityPassed"]=True
        self.runzip(pack(a),1)

    def test_corrupted_calendar_or_summary(self):
        for k,v in [("hit",0),("hit",True),("seq",400),("issue","400"),("firstSeenMs",1),
                    ("outcome",[1]*10),("eventId","0"),("ticket",dict(position=2,numbers=[1,1,3])),
                    ("factorRef","absent"),("scopeId","other"),("decisionAtMs",70000)]:
            a=data("1"*251);a[c.EVENT][1][k]=v
            self.runzip(pack(a),1)
        for k,v in [("mode","SHADOW"),("unknown",1),("maxMissRun",2),("hits",240),("calendar",True),
                    ("qualityPassed",False),("evidenceComplete","true")]:
            a=data("1"*251);a[c.ROOT][k]=v
            self.runzip(pack(a),1)

    def test_missing_or_extra_windows(self):
        for op in ["drop","dup","reverse","wrong"]:
            a=data("1"*252)
            w=a[c.WINDOW]
            if op=="drop":w.pop(1)
            if op=="dup":w.append(w[-1])
            if op=="reverse":w.reverse()
            if op=="wrong":w[0]["startSeq"]=0
            self.runzip(pack(a),1)

    def test_names_and_legacy(self):
        b=pack(data("1"*250))
        self.runzip({"R30_REPORT.json":b"{}"},3)
        self.runzip({**b, "R30_REPORT.json":b"{}"})
        self.runzip(b,1,duplicate=True)
        for name in ["../bad", "/bad", "a\\bad", "V51_OTHER.json"]:
            self.runzip({**b,name:b""},1)
        for name in b:self.runzip({k:v for k,v in b.items() if k!=name},1)

    def test_changed_bytes_and_duplicate_json(self):
        b=pack(data("1"*250))
        self.runzip({**b,c.TEXT:b"x"*len(b[c.TEXT])},1)
        self.runzip({**b,c.ROOT:b'{"hits":250,'+b[c.ROOT][1:]},1)

    def test_provenance(self):
        a=data("1"*250)
        f=dict(scopeId="demo",factorRef="f",factorId="factor",version="v1",inputHash="1"*64,
               asOfMs=0,validRows=1,missingRows=0,status="OK",reasonCode="TEST")
        a[c.FACTOR]=[f]
        a[c.EVENT][1]["factorRef"]="f"
        self.runzip(pack(a))
        a[c.FACTOR].append(f)
        self.runzip(pack(a),1)


if __name__=="__main__":
    unittest.main(verbosity=2)
