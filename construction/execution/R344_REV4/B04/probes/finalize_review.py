"""Seal the REV4 B04 review from reopened same-run evidence and exact source."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import zipfile

candidate, plan, scope_path = map(Path, sys.argv[1:])
app = Path.cwd()
scope = json.loads(scope_path.read_bytes())
ledger = json.loads(Path(os.environ["R344_LEDGER"]).read_bytes())

def read(path):
    return json.loads(path.read_bytes())

def sha(raw):
    return hashlib.sha256(raw).hexdigest()

def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()

source, run = os.environ["SOURCE"], os.environ["GITHUB_RUN_ID"]
assert source == scope["sourceCommit"] == git("rev-parse", "HEAD") and scope["mode"] == "RELEASE"
assert ledger["batches"]["B04"]["status"] == "ACTIVE"
prior = ledger["batches"]["B03"]
assert prior["status"] == "SIGNED_ENGINEERING_ACCEPTED"
assert set(scope["fileMap"]) == set(git("diff", "--name-only", prior["acceptance"]["sourceCommit"], source).splitlines())
assert all(row["blob"] == git("rev-parse", source + ":" + name) for name, row in scope["fileMap"].items())

index = Path(os.environ["RUNNER_TEMP"]) / "b04-verified-delivery.json"
command = [sys.executable, "-B", "tools/r342/release_delivery.py", "--candidate", str(candidate),
           "--source", source, "--stage", os.environ["STAGE"], "--index", str(index), "--sdk-tools",
           str(Path(os.environ["ANDROID_HOME"]) / "build-tools/36.0.0")]
subprocess.run(command, check=True)
delivery = read(index)
build = read(candidate / "CI_BUILD_RECEIPT.json")
binding = read(app / "release/field211_execution_policy.json")
assert delivery["sourceCommit"] == source and delivery["repairBatch"] == "B04"
assert str(delivery["buildRun"]) == run and build["sourceCommit"] == source and str(build["ciRun"]) == run
assert ledger["batches"]["B04"]["previousAcceptanceSha256"] == binding["previousAcceptanceSha256"] == prior["acceptanceSha256"]

case_refs = {
    "R344-018": (["b04-round-clock-positive.json"], ["b04-round-clock-negative.json"]),
    "R344-019": (["b04-ranked-stage-positive.json"], ["b04-ranked-stage-negative.json"]),
    "R344-020": (["b04-no-ui-progress-positive.json"], ["b04-no-ui-progress-negative.json"]),
    "R344-021": (["b04-process-recovery-originals.json"], ["b04-native-process-window.log"]),
    "R344-022": (["b04-writer-timing-originals.json"], ["b04-native-writer-window.log"]),
    "R344-023": (["b04-drain-source-positive.json"], ["b04-drain-source-negative.json"]),
    "R344-024": (["b04-native.json"], ["b04-native-rolling.log"]),
}
control_refs = {
    "CTRL-01": ["rev4-dispatch.json", "guard-regressions.json"],
    "CTRL-02": ["field211-case-catalog.json", "guard-regressions.json"],
    "CTRL-03": ["field211-cases.json", "batch-receipt.json", "b04-native.json", "b04-realtime-junit.xml"],
    "CTRL-04": ["rev4-dispatch.json", "b02-field211-predecessor-upgrade.json", "b02-upgrade-checksum-rejected.json"],
    "CTRL-05": ["batch-receipt.json", "field211-b01-pressure.json"],
    "CTRL-06": ["dispatch-recovery.json", "rev4-dispatch.json", "guard-regressions.json"],
}
report = read(plan / "BATCH_REVIEW_TEMPLATE.json")
with zipfile.ZipFile(candidate / "engineering-originals.zip") as archive:
    def obj(name):
        return json.loads(archive.read(name))

    check = obj("field211-cases.json")
    native = obj("b04-native.json")
    dispatch = obj("rev4-dispatch.json")
    sealed = obj("batch-receipt.json")
    guard = obj("guard-regressions.json")
    assert set(check["cases"]) == set(scope["issues"]) == set(case_refs)
    assert native["apkSha256"] == build["apkSha256"] == sealed["apkSha256"] == check["apkSha256"]
    assert not native["failures"] and native["sourceCommit"] == source and native["run"] == run
    assert dispatch["sourceCommit"] == source and dispatch["run"] == run
    assert guard["successful"] and guard["testsRun"] >= 50
    assert obj("lint-release-receipt.json")["exitCode"] == 0 and obj("host-controls.json")["lintRejectedExitCode"] != 0
    assert obj("dispatch-recovery.json")["partialUpload"]["publicRetryExitCode"] == 0
    assert all(row["completed"] for row in obj("b01-scenario-outcomes.json")["outcomes"].values())
    assert all(sealed[key] == "NOT_RUN" for key in ("natural", "physical24h", "physical72h"))

    reviewed = {}
    for card, (positive, negative) in case_refs.items():
        links = check["cases"][card]
        assert all(links[name] == sha(archive.read(name)) for name in positive + negative)
        native_rows = {name: row for name, row in native["cases"].items() if "b04-native-" + name + ".log" in links}
        verified = {name: obj(name) for name in set(positive + negative)
                    if name.endswith(".json") and name != "b04-native.json"}
        reviewed[card] = dict(scope["issues"][card], engineering="PASS", disposition="FIXED_AND_VERIFIED",
            positive=positive, negative=negative, originalHashes=links, run=run, apkSha256=build["apkSha256"],
            executedNativeCommands={name: {k: row[k] for k in ("argv", "exitCode", "sha256")}
                                    for name, row in native_rows.items()},
            reopenedMeasurements={name: row["readback"] for name, row in native_rows.items()},
            contractReadbacks=verified, contentVerifier={"argv": command, "exitCode": 0})
    controls = {key: {"status": "PASS", "originals":
                 {"engineering-originals.zip::" + name: sha(archive.read(name)) for name in files}}
                for key, files in control_refs.items()}
    report.update(templateOnly=False, batch="B04", sourceCommit=source, sourceTree=git("rev-parse", "HEAD^{tree}"),
                  policySha256=sha((plan / "EXECUTION_POLICY.json").read_bytes()), issues=reviewed, controls=controls,
                  previousAcceptanceSha256=binding["previousAcceptanceSha256"], fileMap=scope["fileMap"],
                  remainingEngineeringBlockers=[], formalRun=run, dispatchCommit=dispatch["dispatchCommit"],
                  userReportReview="PENDING_USER_REPORT", naturalQuality="NOT_PROVEN")
(candidate / "batch-review.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
