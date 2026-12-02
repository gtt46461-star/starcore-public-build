"""Seal the REV4 B05 review from reopened same-run evidence and exact source."""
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
assert ledger["batches"]["B05"]["status"] == "ACTIVE"
prior = ledger["batches"]["B04"]
assert prior["status"] == "SIGNED_ENGINEERING_ACCEPTED"
assert set(scope["fileMap"]) == set(git("diff", "--name-only", prior["acceptance"]["sourceCommit"], source).splitlines())
assert all(row["blob"] == git("rev-parse", source + ":" + name) for name, row in scope["fileMap"].items())

index = Path(os.environ["RUNNER_TEMP"]) / "b05-verified-delivery.json"
command = [sys.executable, "-B", "tools/r342/release_delivery.py", "--candidate", str(candidate),
           "--source", source, "--stage", os.environ["STAGE"], "--index", str(index), "--sdk-tools",
           str(Path(os.environ["ANDROID_HOME"]) / "build-tools/36.0.0")]
subprocess.run(command, check=True)
delivery = read(index)
build = read(candidate / "CI_BUILD_RECEIPT.json")
binding = read(app / "release/field211_execution_policy.json")
assert delivery["sourceCommit"] == source and delivery["repairBatch"] == "B05"
assert str(delivery["buildRun"]) == run and build["sourceCommit"] == source and str(build["ciRun"]) == run
assert ledger["batches"]["B05"]["previousAcceptanceSha256"] == binding["previousAcceptanceSha256"] == prior["acceptanceSha256"]

case_refs = {
    "R344-025": (["b05-checkpoint-valid.json"], ["b05-checkpoint-reject.json"]),
    "R344-026": (["b05-fixed-input-valid.json"], ["b05-fixed-input-reject.json"]),
    "R344-027": (["b05-projection-reuse-valid.json"], ["b05-projection-reuse-reject.json"]),
    "R344-028": (["field211-b05-family-resume-valid.json"], ["field211-b05-family-resume-reject.json"]),
    "R344-029": (["b05-continuous-epoch-valid.json"], ["b05-continuous-epoch-reject.json"]),
}
control_refs = {
    "CTRL-01": ["rev4-dispatch.json", "guard-regressions.json"],
    "CTRL-02": ["field211-case-catalog.json", "guard-regressions.json"],
    "CTRL-03": ["field211-cases.json", "batch-receipt.json", "b05-native.json", "b05-checkpoint-junit.xml", "b05-b04-signed-regression.json"],
    "CTRL-04": ["rev4-dispatch.json", "b02-field211-predecessor-upgrade.json", "b02-upgrade-checksum-rejected.json"],
    "CTRL-05": ["batch-receipt.json", "field211-b01-pressure.json"],
    "CTRL-06": ["dispatch-recovery.json", "rev4-dispatch.json", "guard-regressions.json"],
}
report = read(plan / "BATCH_REVIEW_TEMPLATE.json")
with zipfile.ZipFile(candidate / "engineering-originals.zip") as archive:
    def obj(name):
        return json.loads(archive.read(name))

    check = obj("field211-cases.json")
    native = obj("b05-native.json")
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

    manifest = read(plan / "audit/report220/source-manifest.json")["r26CheckpointAuditR32"]
    historical = {key: manifest[key] for key in ("referenceRoots", "observedObjects", "verifiedObjects",
                  "missingObjects", "byteVerificationNotRun", "unknownChildSets", "rawBodiesIncluded")}
    assert list(historical.values()) == [658, 678, 103, 556, 19, 575, False]
    reviewed = {}
    for card, (positive, negative) in case_refs.items():
        links = check["cases"][card]
        assert all(links[name] == sha(archive.read(name)) for name in positive + negative)
        native_rows = {name: row for name, row in native["cases"].items() if "b05-native-" + name + ".log" in links}
        verified = {name: obj(name) for name in set(positive + negative)
                    if name.endswith(".json") and name != "b05-native.json"}
        reviewed[card] = dict(scope["issues"][card], engineering="PASS", disposition="FIXED_AND_VERIFIED",
            positive=positive, negative=negative, originalHashes=links, run=run, apkSha256=build["apkSha256"],
            executedNativeCommands={name: {k: row[k] for k in ("argv", "exitCode", "sha256")}
                                    for name, row in native_rows.items()},
            reopenedMeasurements={name: row["readback"] for name, row in native_rows.items()},
            contractReadbacks=verified, contentVerifier={"argv": command, "exitCode": 0})
    reviewed["R344-025"]["historicalObservation220"] = historical
    reviewed["R344-025"]["historicalMissingSourceDisposition"] = "PRESERVED_PER_ROOT; FIELD_EXACT_BYTES_NOT_PRESENT_IN_REPORT_220"
    controls = {key: {"status": "PASS", "originals":
                 {"engineering-originals.zip::" + name: sha(archive.read(name)) for name in files}}
                for key, files in control_refs.items()}
    report.update(templateOnly=False, batch="B05", sourceCommit=source, sourceTree=git("rev-parse", "HEAD^{tree}"),
                  policySha256=sha((plan / "EXECUTION_POLICY.json").read_bytes()), issues=reviewed, controls=controls,
                  previousAcceptanceSha256=binding["previousAcceptanceSha256"], fileMap=scope["fileMap"],
                  remainingEngineeringBlockers=[], formalRun=run, dispatchCommit=dispatch["dispatchCommit"],
                  userReportReview="PENDING_USER_REPORT", naturalQuality="NOT_PROVEN")
(candidate / "batch-review.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
