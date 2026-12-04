"""Build the REV4 B09 review from the reopened signed qualification originals."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile

candidate, plan, scope_path = map(Path, sys.argv[1:])
app = Path.cwd()
scope = json.loads(scope_path.read_bytes())
ledger = json.loads(Path(os.environ["R344_LEDGER"]).read_bytes())
source, run = os.environ["SOURCE"], os.environ["GITHUB_RUN_ID"]


def sha(raw):
    return hashlib.sha256(raw).hexdigest()


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


assert source == scope["sourceCommit"] == git("rev-parse","HEAD") and scope["mode"] == "RELEASE"
prior = ledger["batches"]["B08"]
assert prior["status"] == "SIGNED_ENGINEERING_ACCEPTED" and ledger["batches"]["B09"]["status"] == "ACTIVE"
assert set(scope["fileMap"]) == set(git("diff","--name-only",prior["acceptance"]["sourceCommit"],source).splitlines())
assert all(row["blob"] == git("rev-parse",source+":"+name) for name,row in scope["fileMap"].items())

index = Path(os.environ["RUNNER_TEMP"]) / "b09-verified-delivery.json"
command = [sys.executable,"-B","tools/r342/release_delivery.py","--candidate",str(candidate),
           "--source",source,"--stage",os.environ["STAGE"],"--index",str(index),"--sdk-tools",
           str(Path(os.environ["ANDROID_HOME"])/"build-tools/36.0.0")]
subprocess.run(command, check=True)
delivery = json.loads(index.read_bytes())
build = json.loads((candidate/"CI_BUILD_RECEIPT.json").read_bytes())
binding = json.loads((app/"release/field211_execution_policy.json").read_bytes())
assert delivery["sourceCommit"] == build["sourceCommit"] == source and delivery["repairBatch"] == "B09"
assert str(delivery["buildRun"]) == str(build["ciRun"]) == run
assert ledger["batches"]["B09"]["previousAcceptanceSha256"] == binding["previousAcceptanceSha256"] == prior["acceptanceSha256"]

sys.path[:0] = [str(app/"tools/r344"),str(app/"tools/r33"),str(app/"tools/r342"),str(app/"tools/r343")]
from b09_qualification_cases import POLARITY, verify

control_refs = {
    "CTRL-01": ["rev4-dispatch.json","guard-regressions.json"],
    "CTRL-02": ["field211-case-catalog.json","guard-regressions.json"],
    "CTRL-03": ["field211-cases.json","batch-receipt.json","b09-native-readbacks.json",
                "b09-R344B09QualificationContractTest.xml","factory-readback.json","b08-matrix-junit.xml"],
    "CTRL-04": ["rev4-dispatch.json","b02-field211-predecessor-upgrade.json","b02-upgrade-checksum-rejected.json"],
    "CTRL-05": ["batch-receipt.json","field211-b01-pressure.json","b01-scenario-outcomes.json"],
    "CTRL-06": ["dispatch-recovery.json","rev4-dispatch.json","guard-regressions.json"],
}
report = json.loads((plan/"BATCH_REVIEW_TEMPLATE.json").read_bytes())
with zipfile.ZipFile(candidate/"engineering-originals.zip") as archive:
    def obj(name):
        return json.loads(archive.read(name))

    verify(build["fieldRepair211"],archive.read,build["apkSha256"],run)
    check,native,dispatch,sealed,guard = map(obj,("field211-cases.json","b09-native-readbacks.json",
        "rev4-dispatch.json","batch-receipt.json","guard-regressions.json"))
    assert set(check["cases"]) == set(scope["issues"]) == set(POLARITY)
    assert native["apkSha256"] == build["apkSha256"] == sealed["apkSha256"] == check["apkSha256"]
    assert not native["failures"] and native["sourceCommit"] == dispatch["sourceCommit"] == source
    assert native["run"] == dispatch["run"] == run
    assert guard["successful"] and guard["testsRun"] >= 50
    assert obj("lint-release-receipt.json")["exitCode"] == 0 and obj("host-controls.json")["lintRejectedExitCode"] != 0
    assert obj("dispatch-recovery.json")["partialUpload"]["publicRetryExitCode"] == 0
    assert all(row["completed"] for row in obj("b01-scenario-outcomes.json")["outcomes"].values())
    assert all(sealed[k]=="NOT_RUN" for k in ("natural","physical24h","physical72h"))
    for suite in ("R344B09QualificationContractTest","QualificationCalendarBoundaryR34Test",
                  "R27QualityTest","R31FullFactoryProductionTest"):
        row=ET.fromstring(archive.read("b09-"+suite+".xml"))
        assert int(row.get("tests",0))>0 and all(row.get(k)=="0" for k in ("errors","failures","skipped"))

    reviewed={}
    for card,(positive,negative) in POLARITY.items():
        links=check["cases"][card]
        assert all(links[name]==sha(archive.read(name)) for name in positive+negative)
        selected={case:row for case,row in native["cases"].items()
                  if (case=="factory-registered")== (card=="R344-044")}
        reviewed[card]=dict(scope["issues"][card],engineering="PASS",disposition="FIXED_AND_VERIFIED",
            positive=positive,negative=negative,originalHashes=links,run=run,apkSha256=build["apkSha256"],
            executedNativeCommands={name:{k:row[k] for k in ("argv","exitCode","logSha256")}
                                    for name,row in selected.items()},
            reopenedMeasurements={name:row["readback"] for name,row in selected.items()},
            contractReadbacks={name:obj(name) for name in positive+negative},
            contentVerifier={"argv":command,"exitCode":0})
    controls={key:{"status":"PASS","originals":
                   {"engineering-originals.zip::"+name:sha(archive.read(name)) for name in files}}
              for key,files in control_refs.items()}
    report.update(templateOnly=False,batch="B09",sourceCommit=source,sourceTree=git("rev-parse","HEAD^{tree}"),
                  policySha256=sha((plan/"EXECUTION_POLICY.json").read_bytes()),issues=reviewed,controls=controls,
                  previousAcceptanceSha256=binding["previousAcceptanceSha256"],fileMap=scope["fileMap"],
                  remainingEngineeringBlockers=[],formalRun=run,dispatchCommit=dispatch["dispatchCommit"],
                  userReportReview="PENDING_USER_REPORT",naturalQuality="NOT_PROVEN")
(candidate/"batch-review.json").write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n")
