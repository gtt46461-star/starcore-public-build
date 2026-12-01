#!/usr/bin/env python3
"""Strict sequential R34.4 delivery ledger; never changes application code or REAL gates.

The frozen revision-2 application contracts remain authoritative for product
semantics. This tool enforces the revision-4 execution order and checks actual
source, APK and original receipt bytes before admitting the next batch.
It does not run Android tests, infer their success, or certify natural quality.
"""
import argparse
import contextlib
import datetime as dt
import fcntl
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import subprocess
import sys
import tempfile
import zipfile


class GateError(Exception):
    pass


def need(condition, message):
    if not condition:
        raise GateError(message)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def read(path):
    return json.loads(Path(path).read_text(encoding="utf-8"))


def encode(value):
    return (json.dumps(value, ensure_ascii=False, sort_keys=True, indent=2) + "\n").encode()


def now():
    return dt.datetime.now(dt.timezone.utc).isoformat()


def inside(root, relative):
    p = PurePosixPath(relative)
    need(bool(relative) and not p.is_absolute() and ".." not in p.parts, "UNSAFE_RELATIVE_PATH")
    result = Path(root).joinpath(*p.parts)
    need(not result.is_symlink(), "SYMLINK_EVIDENCE_REJECTED:" + relative)
    need(result.resolve().is_relative_to(Path(root).resolve()), "EVIDENCE_ESCAPES_ROOT")
    need(result.is_file(), "MISSING_FILE:" + relative)
    return result


def atomic(path, value):
    path = Path(path)
    need(not path.is_symlink(), "SYMLINK_LEDGER_REJECTED")
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp = tempfile.mkstemp(prefix=".r344-ledger-", dir=str(path.parent))
    try:
        with os.fdopen(fd, "wb") as stream:
            stream.write(encode(value))
            stream.flush()
            os.fsync(stream.fileno())
        os.replace(tmp, path)
        directory = os.open(path.parent, os.O_RDONLY)
        try:
            os.fsync(directory)
        finally:
            os.close(directory)
    finally:
        if os.path.exists(tmp):
            os.unlink(tmp)


@contextlib.contextmanager
def locked(ledger):
    ledger = Path(ledger)
    need(not ledger.is_symlink(), "SYMLINK_LEDGER_REJECTED")
    ledger.parent.mkdir(parents=True, exist_ok=True)
    lock = ledger.with_name(ledger.name + ".lock")
    need(not lock.is_symlink(), "SYMLINK_LOCK_REJECTED")
    with lock.open("a+b") as stream:
        fcntl.flock(stream, fcntl.LOCK_EX)
        yield


def git(repo, *args):
    result = subprocess.run(["git", "-C", str(repo), *args], stdout=subprocess.PIPE,
                            stderr=subprocess.PIPE, check=False)
    need(result.returncode == 0, "GIT_CHECK_FAILED:" + " ".join(args) + ":" +
         result.stderr.decode(errors="replace")[-700:])
    return result.stdout


def policy(plan, verify_seal=True):
    plan = Path(plan).resolve()
    if verify_seal:
        manifest = read(plan / "MANIFEST.json")
        for row in manifest["files"]:
            data = inside(plan, row["path"]).read_bytes()
            need(len(data) == row["bytes"] and digest(data) == row["sha256"],
                 "PLAN_MEMBER_CHANGED:" + row["path"])
    p = read(plan / "EXECUTION_POLICY.json")
    need(p.get("policyRevision") == 4 and p.get("schema") == "R344_STRICT_EXECUTION_POLICY_4",
         "REV4_POLICY_REQUIRED")
    need(re.fullmatch(r"[0-9a-f]{40}", p.get("sourceReviewed", "")), "REVIEWED_B01_SOURCE_REQUIRED")
    ids = [b["id"] for b in p["batches"]]
    need(ids == [f"B{i:02d}" for i in range(12)], "BATCH_ORDER_CHANGED")
    cards = [c for b in p["batches"] for c in b["issueIds"]]
    need(len(cards) == 46 and len(set(cards)) == 46 and
         set(cards) == {f"R344-{i:03d}" for i in range(1, 47)}, "ORIGINAL_46_CARDS_CHANGED")
    for i, batch in enumerate(p["batches"]):
        need(batch["previous"] == (ids[i-1] if i else None), "NON_SEQUENTIAL_DEPENDENCY")
        need(batch["requiredGate"] == "SIGNED_ENGINEERING_ACCEPTED", "ENGINEERING_GATE_CHANGED")
    need(p["physicalDeviceBeforeApk"] is False and p["naturalQualityBeforeApk"] is False,
         "USER_REVIEW_CANNOT_BLOCK_ENGINEERING_DELIVERY")
    need(p["realQualificationUnchanged"] is True and p["allowParallelBatches"] is False,
         "POLICY_SAFETY_OR_SEQUENCE_CHANGED")
    return p, digest((plan / "EXECUTION_POLICY.json").read_bytes())


def validate_ledger(ledger, p, seal):
    need(ledger.get("schema") == "R344_SERIAL_LEDGER_4", "REV4_LEDGER_REQUIRED")
    need(ledger["policySha256"] == seal, "LEDGER_POLICY_MISMATCH")
    need(ledger.get("b01SourceFloor") == p["sourceReviewed"], "B01_REVIEWED_SOURCE_FLOOR_CHANGED")
    need(list(ledger["batches"]) == [b["id"] for b in p["batches"]], "LEDGER_BATCH_SET")
    tail = False
    active = []
    previous = None
    for row in p["batches"]:
        bid = row["id"]
        state = ledger["batches"][bid]
        status = state["status"]
        need(status in {"NOT_STARTED", "ACTIVE", "BLOCKED", "SIGNED_ENGINEERING_ACCEPTED"},
             "UNKNOWN_BATCH_STATUS:" + bid)
        if status == "SIGNED_ENGINEERING_ACCEPTED":
            need(not tail, "ACCEPTED_BATCH_AFTER_UNFINISHED_BATCH:" + bid)
            need(state.get("acceptance") and state.get("acceptanceSha256") ==
                 digest(encode(state["acceptance"])), "ACCEPTANCE_SEAL_MISMATCH:" + bid)
            if previous:
                need(state["acceptance"]["previousAcceptanceSha256"] == previous,
                     "ACCEPTANCE_CHAIN_BROKEN:" + bid)
                acceptance = state["acceptance"]
                need(acceptance.get("batch") == bid and acceptance.get("policySha256") == seal and
                     acceptance.get("issueIds") == row["issueIds"] and
                     acceptance.get("scope") == "SIGNED_ENGINEERING_ORIGINALS_ONLY",
                     "ACCEPTED_BATCH_IDENTITY:" + bid)
                need(acceptance.get("prepublicationCandidateSha256") == candidate_sha(acceptance),
                     "ACCEPTED_CANDIDATE_SEAL:" + bid)
                need((acceptance["originalContentVerification"].get("publicationReadback") or {}).get("status")
                     == "DOWNLOADED_AND_REOPENED_BY_EXISTING_PUBLICATION_OWNER", "ACCEPTED_READBACK_MISSING:" + bid)
            else:
                need(bid == "B00" and state["acceptanceSha256"] == p["acceptedBaselineReceiptSha256"],
                     "B00_RECEIPT_NOT_FROZEN_BASELINE")
            previous = state["acceptanceSha256"]
        else:
            tail = True
            if status in {"ACTIVE", "BLOCKED"}:
                active.append(bid)
    need(len(active) <= 1, "MULTIPLE_ACTIVE_BATCHES")
    first = next((b["id"] for b in p["batches"] if ledger["batches"][b["id"]]["status"] !=
                  "SIGNED_ENGINEERING_ACCEPTED"), None)
    need(not active or active == [first], "ACTIVE_BATCH_SKIPS_PREDECESSOR")
    return first


def require_reviewed_b01_source(repo, p, commit):
    result = subprocess.run(["git", "-C", str(repo), "merge-base", "--is-ancestor", p["sourceReviewed"], commit],
                            stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
    need(result.returncode == 0, "B01_REVIEWED_SOURCE_OR_DESCENDANT_REQUIRED:" + p["sourceReviewed"])


def init_ledger(plan, ledger_path, repo=None):
    p, seal = policy(plan)
    need(not Path(ledger_path).exists(), "LEDGER_ALREADY_EXISTS_USE_STATUS_OR_RESUME")
    if repo is not None:
        require_reviewed_b01_source(repo, p, "HEAD")
    # This is a reviewed existing engineering receipt, not a new product acceptance.
    baseline = read(Path(plan) / "audit/B00_ACCEPTED_BASELINE.json")
    need(baseline["batch"] == "B00" and baseline["scope"] == "SIGNED_ENGINEERING_ORIGINALS_ONLY",
         "BASELINE_SCOPE")
    need(baseline["sourceCommit"] == p["acceptedBaseline"]["sourceCommit"] and
         baseline["apkSha256"] == p["acceptedBaseline"]["apkSha256"] and
         set(baseline["issueIds"]) == set(p["batches"][0]["issueIds"]), "BASELINE_IDENTITY")
    for row in baseline["checkedFiles"]:
        need(digest(inside(plan, row["path"]).read_bytes()) == row["sha256"], "BASELINE_ORIGINAL_CHANGED")
    states = {b["id"]: {"status": "NOT_STARTED"} for b in p["batches"]}
    states["B00"] = {"status": "SIGNED_ENGINEERING_ACCEPTED", "acceptance": baseline,
                     "acceptanceSha256": digest(encode(baseline))}
    result = {"schema": "R344_SERIAL_LEDGER_4", "policySha256": seal, "b01SourceFloor": p["sourceReviewed"],
              "createdAt": now(), "batches": states, "events": [],
              "userDeviceReview": "REPORT_220_RECEIVED_OPEN_FINDINGS",
              "naturalQuality": "NOT_PROVEN", "overallProductAccepted": False}
    validate_ledger(result, p, seal)
    atomic(ledger_path, result)
    return {"nextBatch": "B01", "baseline": baseline["sourceCommit"], "b01SourceFloor": p["sourceReviewed"]}


def begin(plan, ledger_path, batch, repo):
    p, seal = policy(plan)
    ledger = read(ledger_path)
    first = validate_ledger(ledger, p, seal)
    need(batch == first, "NEXT_BATCH_ONLY:" + str(first))
    state = ledger["batches"][batch]
    need(state["status"] == "NOT_STARTED", "BATCH_ALREADY_OPEN_USE_RESUME")
    prior = ledger["batches"][p["batches"][int(batch[1:])]["previous"]]
    need(not git(repo, "status", "--porcelain").strip(), "SOURCE_WORKTREE_NOT_CLEAN")
    git(repo, "merge-base", "--is-ancestor", prior["acceptance"]["sourceCommit"], "HEAD")
    if batch == "B01":
        require_reviewed_b01_source(repo, p, "HEAD")
    state.update(status="ACTIVE", sourceAtBegin=git(repo, "rev-parse", "HEAD").decode().strip(),
                 previousAcceptanceSha256=prior["acceptanceSha256"], openedAt=now())
    ledger["events"].append({"at": now(), "operation": "BEGIN", "batch": batch})
    atomic(ledger_path, ledger)
    return {"activeBatch": batch, "previousAcceptance": prior["acceptanceSha256"]}


def verify_apk_tools(apk_path, expected, apksigner, aapt):
    need(apksigner and aapt, "APKSIGNER_AND_AAPT_REQUIRED_FOR_ACCEPTANCE")
    for executable in (apksigner, aapt):
        need(Path(executable).is_file(), "ANDROID_TOOL_NOT_FOUND:" + str(executable))
    signed = subprocess.run([str(apksigner), "verify", "--verbose", "--print-certs", str(apk_path)],
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False)
    text = signed.stdout.decode(errors="replace")
    found = [s.lower() for s in re.findall(r"Signer #\d+ certificate SHA-256 digest:\s*([a-fA-F0-9]+)", text)]
    need(signed.returncode == 0 and found == [expected["certificateSha256"]], "ACTUAL_APK_SIGNATURE_FAILED")
    metadata = subprocess.run([str(aapt), "dump", "badging", str(apk_path)],
                              stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False)
    package = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']*)'",
                        metadata.stdout.decode(errors="replace"))
    need(metadata.returncode == 0 and package and package.group(1) == expected["package"] and
         int(package.group(2)) == expected["versionCode"] and package.group(3) == expected["versionName"],
         "ACTUAL_APK_METADATA_FAILED")
    return {"apksignerOutputSha256": digest(signed.stdout), "aaptOutputSha256": digest(metadata.stdout)}


def original(root, name):
    """Read the sealed engineering archive, never a disconnected loose copy."""
    path = PurePosixPath(name)
    need(not path.is_absolute() and ".." not in path.parts, "UNSAFE_ORIGINAL_PATH")
    with zipfile.ZipFile(inside(root, "engineering-originals.zip")) as archive:
        need(archive.namelist().count(name) == 1, "MISSING_OR_DUPLICATE_ORIGINAL:" + name)
        return archive.read(name)


def verify_execution_binding(plan, p, seal, repo, root, build, delivery, batch, previous):
    if not p.get("requireExecutionBinding", False):
        return None
    binding = read(inside(repo, "release/field211_execution_policy.json"))
    commit = binding.get("policyCommit", "")
    need(re.fullmatch(r"[a-f0-9]{40}", commit), "EXECUTION_POLICY_COMMIT_REQUIRED")
    expected = {"schema": "R344_STRICT_EXECUTION_BINDING_4", "policyRevision": 4,
                "policyCommit": commit, "policyPath": p["policyPath"], "policySha256": seal,
                "report220Sha256": p["report220Sha256"], "repairBatch": batch,
                "previousAcceptanceSha256": previous["acceptanceSha256"]}
    need(binding == expected, "SOURCE_EXECUTION_BINDING_MISMATCH")
    pinned = git(repo, "show", commit + ":" + p["policyPath"] + "/EXECUTION_POLICY.json")
    need(pinned == (Path(plan) / "EXECUTION_POLICY.json").read_bytes(), "EXECUTION_POLICY_GIT_BYTES_MISMATCH")
    manifest = git(repo, "show", commit + ":" + p["policyPath"] + "/MANIFEST.json")
    need(manifest == (Path(plan) / "MANIFEST.json").read_bytes(), "EXECUTION_MANIFEST_GIT_BYTES_MISMATCH")
    identity = read(inside(root, "build-identity-r334.json"))
    for record in (build, delivery, identity):
        need(record.get("fieldExecutionR344") == binding, "BUILD_EXECUTION_BINDING_MISMATCH")
    # The existing publication verifier also compares this complete identity
    # document against the bytes embedded in the actual signed APK.
    return binding


def verify_delivery(repo, root, plan, build, apksigner, aapt, published=False):
    """Run the existing content verifier in its own process to avoid import collisions.

    That verifier calls the source revision's build_identity.signed_originals,
    including native report/SAF/upgrade/cancellation assertions. A PASS label or
    a correct file hash is not sufficient. Future batches must implement their
    actual content verifiers before this invocation can pass.
    """
    repo, root, plan = Path(repo).resolve(), Path(root).resolve(), Path(plan).resolve()
    need(Path(apksigner).resolve().parent == Path(aapt).resolve().parent, "SDK_TOOLS_MUST_SHARE_BUILD_TOOLS_DIRECTORY")
    verifier = inside(repo, "tools/r342/release_delivery.py")
    base = os.environ.get("STARCORE_FIELD211_PLAN_ROOT") or plan.parent / "STARCORE_R34_4_REPAIR_20261128_COMPLETE"
    env = dict(os.environ, GITHUB_RUN_ID=str(build["ciRun"]), STARCORE_FIELD211_PLAN_ROOT=str(base),
               PYTHONDONTWRITEBYTECODE="1")
    env.pop("PYTHONPATH", None)
    with tempfile.TemporaryDirectory(prefix="r344-delivery-verify-") as temp:
        target = Path(temp) / "verified.json"
        argv = [sys.executable, "-B", str(verifier), "--candidate", str(root),
                "--sdk-tools", str(Path(aapt).resolve().parent), "--source", build["sourceCommit"],
                "--stage", build["fieldRepair211"]["transportStage"], "--index", str(target)]
        process = subprocess.run(argv, cwd=repo, env=env, stdout=subprocess.PIPE,
                                 stderr=subprocess.STDOUT, check=False, timeout=1800)
        need(process.returncode == 0 and target.is_file(), "ORIGINAL_CONTENT_VERIFIER_REJECTED:" +
             process.stdout.decode(errors="replace")[-1600:])
        verified = read(target)
        need(verified["sourceCommit"] == build["sourceCommit"] and
             verified["repairBatch"] == build["fieldRepair211"]["repairBatch"] and
             str(verified["buildRun"]) == str(build["ciRun"]), "CONTENT_VERIFIER_IDENTITY_MISMATCH")
        readback = None
        if published:
            # The existing publication owner downloads and reopens every actual
            # release asset. The user phone is not involved in this gate.
            received = Path(temp) / "received"
            downloaded = subprocess.run(argv + ["--received", str(received)], cwd=repo, env=env,
                                        stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                        check=False, timeout=1800)
            receipt = received / "DELIVERY_R342.json"
            need(downloaded.returncode == 0 and receipt.is_file(), "PUBLISHED_BYTES_READBACK_FAILED:" +
                 downloaded.stdout.decode(errors="replace")[-1600:])
            readback = {"status": "DOWNLOADED_AND_REOPENED_BY_EXISTING_PUBLICATION_OWNER",
                        "receiptSha256": digest(receipt.read_bytes()),
                        "outputSha256": digest(downloaded.stdout), "buildRun": str(build["ciRun"])}
        return {"verifierPath": verifier.relative_to(repo).as_posix(),
                "verifierSha256": digest(verifier.read_bytes()),
                "outputSha256": digest(process.stdout), "indexSha256": digest(target.read_bytes()),
                "assetSha256": {item["filename"]: item["sha256"] for item in verified.get("artifacts", [])},
                "fieldEngineeringEvidence": verified["fieldEngineeringEvidence"], "publicationReadback": readback}


def candidate_sha(receipt):
    """Hash stable release inputs only. Timestamps and post-publication outputs legitimately differ."""
    fields = ("batch", "policySha256", "previousAcceptanceSha256", "sourceCommit", "sourceTree",
              "apkSha256", "ciRun", "versionCode", "deliverySha256", "reviewSha256")
    identity = {key: receipt[key] for key in fields}
    identity["publicationIndexSha256"] = receipt["originalContentVerification"]["indexSha256"]
    return digest(encode(identity))


def verify_production_methods(repo, head, methods, allowed, case):
    need(isinstance(methods, list) and bool(methods), "MISSING_PRODUCTION_METHOD:" + case)
    for method in methods:
        need(isinstance(method, str) and method.count("::") == 1, "BAD_PRODUCTION_METHOD:" + case)
        path, symbol = method.split("::")
        need(path in allowed and re.fullmatch(r"[A-Za-z_$][\w$]*", symbol),
             "BAD_PRODUCTION_METHOD:" + case)
        source = git(repo, "show", head + ":" + path).decode("utf-8")
        need(re.search(r"(?<![\w$])" + re.escape(symbol) + r"(?![\w$])", source),
             "PRODUCTION_SYMBOL_ABSENT:" + case + ":" + method)


def require_distinct_observations(root, row, case, originals):
    positive, negative = row["positive"], row["negative"]
    for group in (positive, negative):
        need(isinstance(group, list) and all(isinstance(name, str) for name in group)
             and len(group) == len(set(group)), "BAD_CASE_REFERENCES:" + case)
        need(all(name in originals for name in group), "UNBOUND_CASE_ASSERTION:" + case)
    if {originals[name] for name in positive} != {originals[name] for name in negative}:
        return
    # A signed aggregate may contain both outcomes. Bind each reference to a distinct actual JSON value.
    shared = row.get("sharedObservations", {})
    need(set(shared) == {"positive", "negative"}, "IDENTICAL_POSITIVE_AND_NEGATIVE:" + case)
    identities = []
    for polarity in ("positive", "negative"):
        ref = shared[polarity]
        name, path = ref.get("file"), ref.get("path")
        need(name in row[polarity] and isinstance(path, list) and path and "equals" in ref,
             "BAD_SHARED_ASSERTION:" + case)
        value = json.loads(original(root, name))
        for part in path:
            if isinstance(value, list):
                need(type(part) is int and 0 <= part < len(value), "SHARED_ASSERTION_PATH:" + case)
            else:
                need(isinstance(value, dict) and isinstance(part, str) and part in value, "SHARED_ASSERTION_PATH:" + case)
            value = value[part]
        need(type(value) in (int, float, bool, str) and type(value) is type(ref["equals"]) and value == ref["equals"],
             "SHARED_ASSERTION_VALUE:" + case)
        identities.append((originals[name], tuple(path)))
    need(identities[0] != identities[1], "IDENTICAL_POSITIVE_AND_NEGATIVE:" + case)


def validate_evidence(plan, ledger, batch, repo, root, apksigner=None, aapt=None, published=False):
    p, seal = policy(plan)
    need(validate_ledger(ledger, p, seal) == batch, "WRONG_ACTIVE_BATCH")
    need(ledger["batches"][batch]["status"] == "ACTIVE", "BATCH_NOT_ACTIVE")
    contract = p["batches"][int(batch[1:])]
    previous = ledger["batches"][contract["previous"]]
    need(not git(repo, "status", "--porcelain").strip(), "SOURCE_WORKTREE_NOT_CLEAN")
    head = git(repo, "rev-parse", "HEAD").decode().strip()
    tree = git(repo, "rev-parse", "HEAD^{tree}").decode().strip()
    git(repo, "merge-base", "--is-ancestor", previous["acceptance"]["sourceCommit"], head)
    if batch == "B01":
        require_reviewed_b01_source(repo, p, head)
    git(repo, "merge-base", "--is-ancestor", ledger["batches"][batch]["sourceAtBegin"], head)
    need(ledger["batches"][batch]["previousAcceptanceSha256"] == previous["acceptanceSha256"],
         "ACTIVE_PREDECESSOR_CHANGED")
    delivery = read(inside(root, "DELIVERY.json"))
    build = read(inside(root, "CI_BUILD_RECEIPT.json"))
    cases = json.loads(original(root, "field211-cases.json"))
    catalog = json.loads(original(root, "field211-case-catalog.json"))
    review = read(inside(root, "batch-review.json"))
    pin = delivery["fieldRepair211"]
    execution = verify_execution_binding(plan, p, seal, repo, root, build, delivery, batch, previous)
    need(pin["repairBatch"] == batch and pin["transportStage"] == f"B{int(batch[1:])+1:02d}",
         "REPAIR_BATCH_TRANSPORT_MISMATCH")
    need(pin["planCommit"] == p["basePlanCommit"] and pin["planSha256"] == p["basePlanSha256"],
         "FROZEN_BASE_PLAN_IDENTITY")
    for record in (delivery, build, pin):
        need(record.get("sourceCommit") == head and record.get("sourceTree") == tree,
             "SOURCE_IDENTITY_MISMATCH")
    # The existing field211-cases receipt uses executionId in place of a standalone sourceCommit.
    need(cases.get("sourceTree") == tree and
         cases.get("executionId") == f'{cases["buildRun"]}/{head}/{batch}/{cases["apkSha256"]}',
         "CASE_EXECUTION_IDENTITY_MISMATCH")
    need(build["fieldRepair211"] == pin, "FIELD_REPAIR_BUILD_DELIVERY_MISMATCH")
    need(build["exitCode"] == 0 and build.get("wrapperExitCode") == 0 and
         build["sourceCleanBeforeBuild"] is True and build["sourceUnchangedDuringBuild"] is True,
         "REAL_CLEAN_BUILD_REQUIRED")
    apk = delivery["apk"]
    release = read(inside(repo, "release/release_manifest.json"))
    need((release["applicationId"], release["versionCode"], release["versionName"]) ==
         (apk["package"], apk["versionCode"], apk["versionName"]), "SOURCE_RELEASE_APK_IDENTITY_MISMATCH")
    need(release["databaseName"] == p["databaseName"] and
         release["runtimeContract"] == p["preservedRuntimeContract"] and
         release["schema"]["userVersion"] >= previous["acceptance"].get("schemaVersion", p["baselineSchemaVersion"]),
         "DATABASE_OR_RUNTIME_CONTRACT_CHANGED")
    need(type(apk["versionCode"]) is int and apk["versionCode"] > previous["acceptance"]["versionCode"],
         "VERSION_MUST_INCREASE")
    need(apk["package"] == p["applicationId"] and apk["certificateSha256"] == p["signerSha256"] and
         apk["signatureVerified"] is True, "PACKAGE_OR_ORIGINAL_SIGNER_MISMATCH")
    apk_path = inside(root, apk["file"])
    need(apk_path.stat().st_size == apk["bytes"] and digest(apk_path.read_bytes()) == apk["sha256"],
         "APK_BYTES_MISMATCH")
    with zipfile.ZipFile(apk_path) as z:
        need("AndroidManifest.xml" in z.namelist() and "classes.dex" in z.namelist(), "NOT_AN_APK")
    apk_tools = verify_apk_tools(apk_path, apk, apksigner, aapt)
    need(build["apkSha256"] == cases["apkSha256"] == apk["sha256"] and
         str(build["ciRun"]) == str(cases["buildRun"]) == str(delivery["ciRun"]),
         "BUILD_APK_RUN_MISMATCH")
    need(cases["repairBatch"] == batch and set(cases["cases"]) == set(contract["issueIds"]),
         "ALL_CURRENT_BATCH_CASES_REQUIRED")
    current = [row for row in catalog["cases"] if row["batch"] == batch]
    need(len(current) == len(contract["issueIds"]) and
         {row["caseId"] for row in current} == set(contract["issueIds"]) and
         all(row["runnerStatus"] == "REGISTERED" and (row.get("host") or row.get("signedAndroid"))
             for row in current), "CURRENT_BATCH_RUNNERS_NOT_IMPLEMENTED")
    for case, originals in cases["cases"].items():
        need(isinstance(originals, dict) and bool(originals), "EMPTY_CASE_ORIGINALS:" + case)
        for name, expected in originals.items():
            need(digest(original(root, name)) == expected, "CASE_ORIGINAL_CHANGED:" + case + ":" + name)
    field = delivery["fieldEngineeringEvidence"]
    need(field["repairBatch"] == batch and field["scope"] == "SIGNED_ENGINEERING_ORIGINALS_ONLY" and
         field["receiptSha256"] == digest(original(root, "field211-cases.json")) and
         field.get("reportJobs"), "PACKAGED_ENGINEERING_VERIFICATION_REQUIRED")
    verified = verify_delivery(repo, root, plan, build, apksigner, aapt, published=published)
    need(verified["fieldEngineeringEvidence"] == field, "CONTENT_VERIFIER_PACKAGED_EVIDENCE_MISMATCH")
    if published:
        readback = verified.get("publicationReadback")
        need(isinstance(readback, dict) and readback.get("status") ==
             "DOWNLOADED_AND_REOPENED_BY_EXISTING_PUBLICATION_OWNER", "PUBLISHED_READBACK_REQUIRED")
    need(not git(repo, "status", "--porcelain").strip() and
         git(repo, "rev-parse", "HEAD").decode().strip() == head, "SOURCE_CHANGED_DURING_VERIFICATION")
    need(review["batch"] == batch and review["sourceCommit"] == head and
         review["policySha256"] == seal and review["previousAcceptanceSha256"] == previous["acceptanceSha256"],
         "REVIEW_BINDING_MISMATCH")
    need(review.get("schema") == "R344_BATCH_REVIEW_4" and review.get("templateOnly") is False,
         "COMPLETED_REV4_REVIEW_REQUIRED")
    need(set(review["issues"]) == set(contract["issueIds"]), "ISSUE_REVIEW_INCOMPLETE")
    allowed = set(contract["allowedFiles"]) | set(p["commonDeliveryFiles"])
    for case, row in review["issues"].items():
        need(row["engineering"] == "PASS" and row.get("positive") and row.get("negative") and
             row["disposition"] in {"FIXED_AND_VERIFIED", "PRESERVED_AND_REVERIFIED"},
             "ISSUE_ENGINEERING_NOT_COMPLETE:" + case)
        require_distinct_observations(root, row, case, cases["cases"][case])
        verify_production_methods(repo, head, row.get("productionMethods"), allowed, case)
        required = contract.get("requiredOriginalsPerCase", {}).get(case, {})
        for polarity in ("positive", "negative"):
            need(set(required.get(polarity, [])).issubset(row[polarity]),
                 "REPORT_ADDITION_ASSERTIONS_MISSING:" + case + ":" + polarity)
    actual = git(repo, "diff", "--name-status", "--no-renames",
                 previous["acceptance"]["sourceCommit"], head).decode().splitlines()
    changed = {}
    for line in actual:
        mode, name = line.split("\t", 1)
        need(mode != "D", "FILE_DELETION_REQUIRES_PLAN_REVIEW:" + name)
        changed[name] = mode
    need(set(review["fileMap"]) == set(changed), "EVERY_CHANGED_FILE_MUST_BE_MAPPED")
    for name, row in review["fileMap"].items():
        need(name in allowed, "OUT_OF_BATCH_FILE:" + name)
        need(row.get("reason") and row.get("issueIds") and
             set(row["issueIds"]).issubset(set(contract["issueIds"])), "OUT_OF_BATCH_FILE_OWNER:" + name)
    need(review["remainingEngineeringBlockers"] == [], "ENGINEERING_BLOCKERS_REMAIN")
    controls = review.get("controls", {})
    need(set(controls) == set(contract["controlIds"]), "CONTROL_CASE_SET_INCOMPLETE")
    for key, row in controls.items():
        need(row["status"] == "PASS" and row.get("originals"), "CONTROL_NOT_PASSED:" + key)
        for name, expected in row["originals"].items():
            if name.startswith("engineering-originals.zip::"):
                actual_hash = digest(original(root, name.split("::", 1)[1]))
            else:
                actual_hash = verified["assetSha256"].get(name)
            need(actual_hash and actual_hash == expected, "CONTROL_ORIGINAL_UNSEALED_OR_CHANGED:" + key)
    # User phone and future quality are explicitly independent. No REAL unlock is performed.
    need(review["userReportReview"] in {"PENDING_USER_REPORT", "RECEIVED_REVIEWED"}, "USER_REVIEW_STATE")
    need(review["naturalQuality"] in {"NOT_PROVEN", "PENDING_NATURAL_EVIDENCE"},
         "NATURAL_QUALITY_STATE")
    return {"batch": batch, "scope": "SIGNED_ENGINEERING_ORIGINALS_ONLY", "sourceCommit": head,
            "sourceTree": tree, "apkSha256": apk["sha256"], "versionCode": apk["versionCode"],
            "schemaVersion": release["schema"]["userVersion"],
            "ciRun": str(build["ciRun"]), "issueIds": contract["issueIds"], "policySha256": seal,
            "previousAcceptanceSha256": previous["acceptanceSha256"],
            "deliverySha256": digest(inside(root, "DELIVERY.json").read_bytes()),
            "reviewSha256": digest(inside(root, "batch-review.json").read_bytes()), "acceptedAt": now(),
            "userReportReview": review["userReportReview"], "naturalQuality": review["naturalQuality"],
            "apkToolVerification": apk_tools, "originalContentVerification": verified,
            "executionBinding": execution}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=["validate-plan", "init", "status", "begin", "check", "accept", "block", "resume"])
    parser.add_argument("--plan", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--ledger", type=Path)
    parser.add_argument("--repo", type=Path)
    parser.add_argument("--batch")
    parser.add_argument("--evidence", type=Path)
    parser.add_argument("--apksigner", type=Path)
    parser.add_argument("--aapt", type=Path)
    parser.add_argument("--blocker", type=Path, help="JSON with reason, evidence and nextCommand argv")
    args = parser.parse_args()
    try:
        p, seal = policy(args.plan)
        if args.command == "validate-plan":
            result = {"policySha256": seal, "batches": 12, "originalIssues": 46,
                      "scope": "PLAN_EXECUTION_CONTRACT_ONLY"}
        else:
            need(args.ledger is not None, "LEDGER_REQUIRED")
            need(not args.ledger.resolve().is_relative_to(args.plan.resolve()), "LEDGER_MUST_BE_OUTSIDE_FROZEN_PLAN")
            if args.repo:
                need(not args.ledger.resolve().is_relative_to(args.repo.resolve()), "LEDGER_MUST_BE_OUTSIDE_SOURCE")
            with locked(args.ledger):
                if args.command == "init":
                    result = init_ledger(args.plan, args.ledger, args.repo)
                else:
                    ledger = read(args.ledger)
                    first = validate_ledger(ledger, p, seal)
                    if args.command == "status":
                        result = {"nextBatch": first, "states": {k:v["status"] for k,v in ledger["batches"].items()},
                                  "engineeringSequenceComplete": first is None,
                                  "userReportReview": ledger["userDeviceReview"],
                                  "naturalQuality": ledger["naturalQuality"]}
                    elif args.command == "begin":
                        need(args.repo is not None, "SOURCE_REPO_REQUIRED")
                        result = begin(args.plan, args.ledger, args.batch, args.repo)
                    elif args.command in {"check", "accept"}:
                        need(args.repo is not None and args.evidence is not None, "SOURCE_AND_EVIDENCE_REQUIRED")
                        need(args.batch == first and first is not None, "WRONG_ACTIVE_BATCH")
                        state = ledger["batches"][args.batch]
                        if args.command == "accept":
                            need(state.get("checkedCandidateSha256"), "PREPUBLICATION_CHECK_REQUIRED")
                        acceptance = validate_evidence(args.plan, ledger, args.batch, args.repo, args.evidence,
                                                       args.apksigner, args.aapt, published=args.command == "accept")
                        fingerprint = candidate_sha(acceptance)
                        result = {"checkedBatch": args.batch, "candidateSha256": fingerprint,
                                  "acceptance": acceptance}
                        if args.command == "check":
                            old = state.get("checkedCandidateSha256")
                            need(not old or old == fingerprint, "CHECKED_CANDIDATE_CHANGED_BLOCK_AND_RESUME")
                            if old is None:
                                state["checkedCandidateSha256"] = fingerprint
                                ledger["events"].append({"at": now(), "operation": "CHECK", "batch": args.batch,
                                                         "candidateSha256": fingerprint})
                                atomic(args.ledger, ledger)
                        if args.command == "accept":
                            need(state["checkedCandidateSha256"] == fingerprint, "PUBLISHED_CANDIDATE_DIFFERS_FROM_CHECK")
                            acceptance["prepublicationCandidateSha256"] = fingerprint
                            ledger["batches"][args.batch] = {"status": "SIGNED_ENGINEERING_ACCEPTED",
                                "acceptance": acceptance, "acceptanceSha256": digest(encode(acceptance))}
                            ledger["events"].append({"at": now(), "operation": "ACCEPT", "batch": args.batch})
                            validate_ledger(ledger, p, seal)
                            atomic(args.ledger, ledger)
                    else:
                        need(args.batch == first, "ONLY_CURRENT_BATCH_CAN_CHANGE_STATE")
                        state = ledger["batches"][first]
                        if args.command == "block":
                            need(state["status"] == "ACTIVE" and args.blocker, "ACTIVE_BATCH_AND_BLOCKER_REQUIRED")
                            blocker = read(args.blocker)
                            need(blocker.get("reason") and blocker.get("evidence") and
                                 isinstance(blocker.get("nextCommand"), list) and blocker["nextCommand"],
                                 "CONCRETE_BLOCKER_AND_NEXT_COMMAND_REQUIRED")
                            state.update(status="BLOCKED", blocker=blocker)
                            state.pop("checkedCandidateSha256", None)
                        else:
                            need(state["status"] == "BLOCKED", "ONLY_BLOCKED_BATCH_CAN_RESUME")
                            state["status"] = "ACTIVE"
                        event = {"at": now(), "operation": args.command.upper(), "batch": first}
                        if args.command == "block":
                            event["blocker"] = blocker
                        ledger["events"].append(event)
                        atomic(args.ledger, ledger)
                        result = {"batch": first, "status": state["status"]}
        print(json.dumps(result, ensure_ascii=False, indent=2))
    except (GateError, KeyError, TypeError, ValueError, OSError, zipfile.BadZipFile, subprocess.TimeoutExpired) as exc:
        print(json.dumps({"status": "REJECTED", "error": str(exc)}, ensure_ascii=False), file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
