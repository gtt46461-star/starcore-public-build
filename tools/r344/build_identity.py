"""Active 211 field-repair identity. The underlying APK uses the R34.2 transport."""
import hashlib
import json
import os
import re
import sys
import subprocess
from pathlib import Path

if __name__ == "__main__":
    sys.path.append(str(Path(__file__).resolve().parents[1] / "r33"))

from verify_plan_binding import git, read, require, safe, sha
import importlib.util

def case_owner(module="case_catalog"):
    spec=importlib.util.spec_from_file_location("r344_" + module, Path(__file__).with_name(module + ".py"))
    owner=importlib.util.module_from_spec(spec)
    spec.loader.exec_module(owner)
    return owner


def case_originals(batch):
    if batch == "B00":
        return {"R344-001": ("field211-original-installation.json", "cover-install.json",
                            "signed-report-readbacks.json", "field211-upgrade-rows.json",
                            "field211-cancel.json", "field211-share.json"),
                "R344-002": ("field211-original-installation.json", "baseline-check.json")}
    if batch == "B01":
        return case_owner("b01_report_cases").REFS
    if batch == "B02":
        return case_owner("b02_storage_cases").REFS
    if batch == "B03":
        return case_owner("b03_scheduler_cases").REFS
    if batch == "B04":
        return case_owner("b04_realtime_cases").REFS
    if batch == "B05":
        return case_owner("b05_checkpoint_cases").REFS
    if batch == "B06":
        return case_owner("b06_training_cases").REFS
    if batch == "B09":
        return case_owner("b09_qualification_cases").REFS
    if batch == "B10":
        return case_owner("b10_coverage_cases").REFS
    if batch == "B11":
        return case_owner("b11_delivery_cases").REFS
    if batch == "B08":
        return case_owner("b08_matrix_cases").REFS
    if batch == "B07":
        return case_owner("b07_evolution_cases").REFS
    raise ValueError("FIELD211_CURRENT_BATCH_CASE_RUNNER_REQUIRED")

PLAN = "c7fd5e8d08e3d8cc361a6b4d6c8fd978fb8fe93f"
PLAN_PATH = "construction/plans/STARCORE_R34_4_REPAIR_20261128_COMPLETE"
PLAN_SHA = "26988ad3e5539b6464f9cf771bb1d46622ecd4e6975ee1a28d51a625e5bc45f2"
BASE = "5c7f1b36eaee6036df280e85835bb0fb4ce0b40d"
APK = "47b6de4984ad9235faf8feda723804d0765eec539805e94b29f80bc5a2ad784a"
REPORT = "e0e3ffdb5a58a33175d6ee305d788bfaea3bd6186495c1828a0e1edddb6112b0"
BINDING = "release/field211_plan_binding.json"
BATCHES = tuple(f"B{i:02d}" for i in range(12))


def transport(batch):
    require(batch in BATCHES, "FIELD211_UNKNOWN_REPAIR_BATCH")
    return f"B{BATCHES.index(batch) + 1:02d}"


def mapping(batch):
    return {"planCommit": PLAN, "planSha256": PLAN_SHA, "sourceBaseline": BASE,
            "reportSha256": REPORT, "repairBatch": batch, "transportStage": transport(batch)}


def verify_plan(root):
    root = Path(root).resolve()
    manifest = safe(root, "MANIFEST.json")
    require(sha(manifest) == PLAN_SHA, "FIELD211_PLAN_SEAL")
    for row in read(manifest)["files"]:
        path = safe(root, row["path"])
        require(path.stat().st_size == row["bytes"] and sha(path) == row["sha256"],
                "FIELD211_PLAN_MEMBER:" + row["path"])
    require(sha(safe(root, "evidence/ORIGINAL_DIAGNOSTIC_211.zip")) == REPORT,
            "FIELD211_ORIGINAL_REPORT")
    return root


EXECUTION_FILE = "release/field211_execution_policy.json"
POLICY_COMMIT = "7ae8bdc059bfc80d9abe71d00a57f677cdccf7b6"
POLICY_PATH = "construction/plans/STARCORE_R34_4_REPAIR_20261201_REV4"


def execution_binding(repo, batch):
    repo = Path(repo).resolve()
    plan = Path(os.environ["R344_PLAN"]).resolve()
    ledger = Path(os.environ["R344_LEDGER"]).resolve()
    require(not ledger.is_relative_to(repo) and not ledger.is_relative_to(plan),
            "FIELD_EXECUTION_LEDGER_MUST_BE_EXTERNAL")
    for name in ("tools/batch_guard.py", "MANIFEST.json", "EXECUTION_POLICY.json"):
        require(safe(plan, name).read_bytes() == git(repo, "show", POLICY_COMMIT + ":" + POLICY_PATH + "/" + name),
                "FIELD_EXECUTION_POLICY_IDENTITY:" + name)
    spec = importlib.util.spec_from_file_location("starcore_rev4_guard", plan/"tools/batch_guard.py")
    guard = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(guard)
    policy, seal = guard.policy(plan)
    current = read(ledger)
    active = guard.validate_ledger(current, policy, seal)
    successor = repo / "release/vivo293_repair.json"
    if successor.is_file():
        baseline = read(safe(repo,"release/vivo293_repair.json"))
        receipt = current["batches"]["B11"]
        reference = "c8d179800de9de678ed52ef229d32fbc160cdc6b"
        require(active is None and batch == "B11" and receipt["status"] == "SIGNED_ENGINEERING_ACCEPTED"
                and ledger.read_bytes() == git(repo,"show",reference+":construction/execution/R344_REV4/EXECUTION_LEDGER.json"),
                "FIELD_REPAIR_REQUIRES_FINAL_SIGNED_LEDGER")
        accepted = receipt["acceptance"]
        require(baseline == {"schema":"STARCORE_FIELD_293_STARTUP_REPAIR_1","ledgerCommit":reference,
                "acceptedSha256":receipt["acceptanceSha256"],"source":accepted["sourceCommit"],
                "apkSha256":accepted["apkSha256"],"versionCode":accepted["versionCode"]}
                and accepted["versionCode"] == 577311293 and read(safe(repo,"release/release_manifest.json"))["versionCode"] > accepted["versionCode"],
                "FIELD_REPAIR_BASELINE_IDENTITY")
        git(repo,"merge-base","--is-ancestor",accepted["sourceCommit"],"HEAD")
        require(read(safe(repo,EXECUTION_FILE)) == accepted["executionBinding"], "FIELD_REPAIR_INHERITED_POLICY")
        return baseline
    require(active == batch and current["batches"][batch]["status"] == "ACTIVE", "FIELD_EXECUTION_BATCH_NOT_ACTIVE")
    state = current["batches"][batch]
    prior = current["batches"][policy["batches"][int(batch[1:])]["previous"]]
    require(prior["status"] == "SIGNED_ENGINEERING_ACCEPTED" and
            state["previousAcceptanceSha256"] == prior["acceptanceSha256"], "FIELD_EXECUTION_PREDECESSOR")
    git(repo, "merge-base", "--is-ancestor", state["sourceAtBegin"], "HEAD")
    return {"schema":"R344_STRICT_EXECUTION_BINDING_4", "policyRevision":4,
            "policyCommit":POLICY_COMMIT, "policyPath":POLICY_PATH, "policySha256":seal,
            "report220Sha256":policy["report220Sha256"], "repairBatch":batch,
            "previousAcceptanceSha256":prior["acceptanceSha256"]}


def attach_execution(repo, document):
    if (Path(repo)/EXECUTION_FILE).is_file():
        binding = execution_binding(repo, document["fieldRepair211"]["repairBatch"])
        if binding.get("schema") == "STARCORE_FIELD_293_STARTUP_REPAIR_1":
            document["postDeliveryRepair"] = binding
        else:
            require(read(safe(repo, EXECUTION_FILE)) == binding, "FIELD_EXECUTION_BINDING_MISMATCH")
            document["fieldExecutionR344"] = binding
    return document


def bind_wave(repo, document):
    if (Path(repo)/"release/repair_wave.txt").is_file():
        return case_owner("wave_identity24").checked(document, repo)
    return document


def identity(repo, head, tree, version, plan_root=None):
    repo = Path(repo).resolve()
    pin = read(safe(repo, BINDING))
    batch = pin["repairBatch"]
    require(pin == mapping(batch), "FIELD211_BATCH_PIN_MISMATCH")
    git(repo, "merge-base", "--is-ancestor", BASE, head)
    require(tree == git(repo, "rev-parse", head + "^{tree}").decode().strip(), "FIELD211_SOURCE_TREE")
    raw = git(repo, "show", PLAN + ":" + PLAN_PATH + "/MANIFEST.json")
    require(hashlib.sha256(raw).hexdigest() == PLAN_SHA, "FIELD211_GIT_PLAN_SEAL")
    root = plan_root or os.environ.get("STARCORE_FIELD211_PLAN_ROOT")
    require(root, "STARCORE_FIELD211_PLAN_ROOT_REQUIRED")
    root = verify_plan(root)
    for name in ("r33", "r34", "r341", "r342", "field173"):
        path = "release/" + name + "_plan_binding.json"
        require(safe(repo, path).read_bytes() == git(repo, "show", BASE + ":" + path),
                "FIELD211_HISTORICAL_BINDING_CHANGED:" + name)
    code = version["versionCode"]
    require(type(code) is int and 577311211 < code <= 2100000000
            and version["applicationId"] == "com.starcore.research.r13"
            and re.fullmatch(r"R34\.2-" + transport(batch) + r"-\d{4}-\d{2}-\d{2}-" + str(code),
                             version["versionName"]), "FIELD211_VERSION_OR_BATCH")
    owner=case_owner()
    case_catalog=owner.catalog(root,repo)
    return {**pin, "caseCatalogSha256":owner.seal(case_catalog),
            "runnerManifestSha256":owner.seal(case_catalog["runnerSourceSha256"]),
            "trainingRuleSha256":read(safe(repo,"app/build/generated/r967/semantic_manifest.json"))["training_rule_sha256"],
            "schema": "STARCORE_FIELD211_BUILD_IDENTITY_1", "sourceCommit": head,
            "sourceTree": tree, "versionName": version["versionName"], "versionCode": code,
            "applicationId": version["applicationId"], "apkSeries": "R34.2",
            "sourceApkEvidenceRef": {"versionCode":577311211, "sha256": APK},
            "acceptanceMatrixSha256": sha(root / "ACCEPTANCE_MATRIX.json"),
            "originalCaseRunnerSha256": sha(safe(repo, "tools/r344/verify_211.py"))}


def bound(repo, *, identity_record=None, build=None):
    repo = Path(repo)
    if not (repo / BINDING).exists():
        require(not any(r and "fieldRepair211" in r for r in (identity_record, build)),
                "FIELD211_UNBOUND_BUILD")
        return None
    source = git(repo, "rev-parse", "HEAD").decode().strip()
    tree = git(repo, "rev-parse", "HEAD^{tree}").decode().strip()
    current = identity(repo, source, tree, read(repo / "release/release_manifest.json"))
    for record in (identity_record, build):
        if record is not None:
            require(record.get("fieldRepair211") == current and "fieldRepair173" not in record,
                    "FIELD211_ACTIVE_IDENTITY_CONFLICT")
    if (repo/EXECUTION_FILE).exists():
        execution = execution_binding(repo,current["repairBatch"])
        # execution_binding independently validates the inherited policy and signed final ledger.
        inherited = read(safe(repo,EXECUTION_FILE))
        records = [item for item in (identity_record,build) if item is not None]
        if execution.get("schema") == "STARCORE_FIELD_293_STARTUP_REPAIR_1":
            require(inherited.get("schema") == "R344_STRICT_EXECUTION_BINDING_4"
                    and execution == read(safe(repo,"release/vivo293_repair.json"))
                    and all(item.get("postDeliveryRepair") == execution and
                            ("fieldExecutionR344" not in item or item["fieldExecutionR344"] == inherited)
                            for item in records), "FIELD_POST_DELIVERY_RECEIPT_BINDING")
        else:
            require(inherited == execution and
                    all(item.get("fieldExecutionR344") == execution and "postDeliveryRepair" not in item
                        for item in records), "FIELD_EXECUTION_RECEIPT_BINDING")
    if (repo/"release/repair_wave.txt").is_file():
        expected = bind_wave(repo, attach_execution(repo, dict(fieldRepair211=current,
            source_commit=source, source_tree=tree, source_dirty=False)))["repairWaveR344"]
        require(all(record is None or record.get("repairWaveR344")==expected
                    for record in (identity_record,build)), "R24_RECEIPT_MISMATCH")
    return current


def baseline():
    return {"sourceCommit":BASE, "versionCode":577311211, "sha256":APK, "file":"baseline211.apk"}


def signed_originals(current, batch, get_bytes, apk_sha, run):
    """Check the current case evidence again at packaging and publication."""
    require(batch.get("fieldRepair211") == current and batch.get("sourceCommit") == current["sourceCommit"]
            and batch.get("buildRun") == run and batch.get("apkSha256") == apk_sha, "FIELD211_BATCH_CONTEXT")
    receipt = json.loads(get_bytes("field211-cases.json"))
    require(receipt["sourceTree"] == current["sourceTree"] and receipt["buildRun"] == run and
            receipt["apkSha256"] == apk_sha and receipt["repairBatch"] == current["repairBatch"] and
            receipt["planCommit"] == PLAN, "FIELD211_EXECUTION_CONTEXT")
    refs = case_originals(current["repairBatch"])
    require(set(receipt["cases"]) == set(refs), "FIELD211_IMPLEMENTED_RUNNERS_REQUIRED")
    owner=case_owner()
    catalog=json.loads(get_bytes("field211-case-catalog.json"))
    require(owner.seal(catalog)==receipt["caseCatalogSha256"]==current["caseCatalogSha256"] and
            owner.seal(catalog["runnerSourceSha256"])==receipt["runnerManifestSha256"]==current["runnerManifestSha256"] and
            receipt["executionId"]==f'{run}/{current["sourceCommit"]}/{current["repairBatch"]}/{apk_sha}' and
            {item["caseId"] for item in catalog["cases"] if item["batch"]==current["repairBatch"]}==set(receipt["cases"]),
            "FIELD211_CASE_CATALOG_OR_EXECUTION")
    host = json.loads(get_bytes("field211-original-installation.json"))
    require(host["historicalInventories"]==catalog["originalInventories"], "FIELD211_ORIGINAL_INVENTORY_CHANGED")
    require(host["planCommit"] == PLAN and host["sourceCommit"] == current["sourceCommit"]
            and host["originalApk"]["sha256"] == APK and host["productionJavaFilesVerified"] == 1407
            and len(host["inheritedFiles"]) == 64, "FIELD211_ORIGINAL_HOST_INPUTS")
    cover = json.loads(get_bytes("cover-install.json"))
    require(cover["before"]["apkSha256"] == APK and cover["after"]["apkSha256"] == apk_sha
            and cover["after"]["uid"] == cover["before"]["uid"], "FIELD211_UPGRADE_UID")
    upgrade=json.loads(get_bytes("field211-upgrade-rows.json"))
    require(upgrade["sourceBefore"]==BASE and upgrade["sourceAfter"]==current["sourceCommit"]
            and upgrade["beforeApk"]==APK and upgrade["afterApk"]==apk_sha
            and upgrade["tables"]["r341_observation_database"]["originalRows"]==1
            and all(r.get("missingRows",r.get("missingOrRegressed"))==0 for r in upgrade["tables"].values()),
            "FIELD211_DATABASE_UPGRADE_READBACK")
    outputs = json.loads(get_bytes("signed-report-readbacks.json"))
    records = outputs["reports"]
    reports_expected = 4 if current["repairBatch"] == "B00" else 7
    require(outputs["apkSha256"] == apk_sha and outputs["sourceCommit"] == current["sourceCommit"]
            and len(records) == reports_expected and len({r["jobId"] for r in records}) == reports_expected,
            "FIELD211_REPORT_JOB_SET")
    for i, row in enumerate(records):
        digest = APK if i == 0 else apk_sha
        require(row["sourceCommit"] == (BASE if i == 0 else current["sourceCommit"])
                and row["installedApkSha256"] == digest and row["status"] == "VERIFIED_ANDROID_SAF_ZIP"
                and row["checks"] == 96 and row["metrics"] == 44 and row["chapters"] == 12
                and row["profile"] == ("FULL_RAW" if i == 2 else "COMPACT_DIAGNOSTIC")
                and row["providerReadbackSha256"] == row["sha256"] and row["bytes"] > 0
                and len(row["snapshotSha256"]) == 64 and row["encryptedOriginal"] ==
                "signed-report-" + ("baseline" if i == 0 else "candidate-" + str(i)) + ".zip.cms",
                "FIELD211_REPORT_ORIGINAL_SCOPE")
        require(hashlib.sha256(get_bytes(row["encryptedOriginal"])).hexdigest() == row["encryptedSha256"],
                "FIELD211_REPORT_CIPHERTEXT_CHANGED")
    cancel = json.loads(get_bytes("field211-cancel.json"))
    share = json.loads(get_bytes("field211-share.json"))
    require(cancel.get("terminal") == "CANCELLED" and cancel.get("published") is False and
            cancel["jobId"] not in {r["jobId"] for r in records}, "FIELD211_CANCEL_TERMINAL")
    shared_archive, shared_index = share["archive"], share["index"]
    shared_job = shared_archive["jobId"]
    require(shared_job not in {cancel["jobId"], *(r["jobId"] for r in records)}
            and share["uid"] != int(cover["after"]["uid"]) and share["bytes"] > 0
            and share["action"] == "android.intent.action.SEND"
            and share["apkSha256"] == apk_sha and share["sourceCommit"] == current["sourceCommit"]
            and share["uri"] == f"content://com.starcore.research.r13.diagnostic.reports/r981/{shared_job}/STARCORE_FULL_REPORT.zip"
            and shared_archive["status"] == "VERIFIED_ANDROID_SHARED_ZIP" and not shared_archive["rawEvidenceIncluded"]
            and (shared_archive["checks"],shared_archive["metrics"],shared_archive["chapters"]) == (96,44,12)
            and len(shared_archive["snapshotSha256"]) == 64
            and shared_index["jobId"] == shared_job and shared_index["format"] == "SCREPORT_SINGLE_ZIP_R992"
            and len(shared_index["files"]) == 1
            and shared_index["manifestSha256"] == shared_archive["archiveManifestSha256"]
            and shared_index["files"][0]["name"] == "STARCORE_FULL_REPORT.zip",
            "FIELD211_SHARED_URI")
    require((share["sha256"],share["bytes"]) == (shared_archive["sha256"],shared_archive["bytes"])
            == (shared_index["files"][0]["sha256"],shared_index["files"][0]["bytes"]),
            "FIELD211_SHARED_URI_BYTE_IDENTITY")
    require(share["encryptedOriginal"] == "signed-report-candidate-share.zip.cms"
            and hashlib.sha256(get_bytes(share["encryptedOriginal"])).hexdigest() == share["encryptedSha256"],
            "FIELD211_SHARED_ORIGINAL_CHANGED")
    for case, originals in receipt["cases"].items():
        require(set(originals) == set(refs[case]) and all(hashlib.sha256(get_bytes(name)).hexdigest() == value
                                              for name,value in originals.items()), "FIELD211_CASE_ORIGINAL_CHANGED")
    require(json.loads(get_bytes("baseline-check.json"))["source_verification"] == "PASS",
            "FIELD211_BASELINE_CHECK_REQUIRED")
    if current["repairBatch"] == "B04":
        realtime=case_owner("b04_realtime_cases")
        realtime.verify_native_cases(current,get_bytes,apk_sha,run,case_owner("b01_report_cases").verify_native_log,
                                     case_owner("b03_scheduler_cases").case_readback)
        realtime.verify_original_process_faults(current,get_bytes,apk_sha,run,case_owner("b01_report_cases").verify_native_log)
        realtime.verify_card_identity(current,get_bytes,apk_sha,run,case_owner("b01_report_cases").verify_native_log)
    if current["repairBatch"] == "B05":
        case_owner("b05_checkpoint_cases").verify(current, get_bytes, apk_sha, run)
    if current["repairBatch"] == "B09":
        case_owner("b09_qualification_cases").verify(current, get_bytes, apk_sha, run)
    if current["repairBatch"] == "B10":
        case_owner("b10_coverage_cases").verify(current, get_bytes, apk_sha, run)
    if current["repairBatch"] == "B11":
        case_owner("b11_delivery_cases").verify(current, get_bytes, apk_sha, run)
    if current["repairBatch"] == "B08":
        case_owner("b08_matrix_cases").verify(current, get_bytes, apk_sha, run)
    if current["repairBatch"] == "B07":
        case_owner("b07_evolution_cases").verify(current, get_bytes, apk_sha, run)
    if current["repairBatch"] == "B06":
        case_owner("b06_training_cases").verify(current, get_bytes, apk_sha, run)
    if current["repairBatch"] in ("B03","B04","B05","B06","B07","B08","B09","B10","B11"):
        case_owner("b03_scheduler_cases").verify(current,get_bytes,apk_sha,run,case_owner("b01_report_cases").verify_native_log)
    if current["repairBatch"] in ("B02","B03","B04","B05","B06","B07","B08","B09","B10","B11"):
        case_owner("b02_storage_cases").verify(current,get_bytes,apk_sha,run,case_owner("b01_report_cases").verify_native_log,
                                              case_owner("report_interactions").ACTIVE_REPORT)
    if current["repairBatch"] in ("B01","B02","B03","B04","B05","B06","B07","B08","B09","B10","B11"):
        case_owner("b01_report_cases").verify(current, get_bytes, apk_sha, run, records)
    return {"repairBatch":current["repairBatch"], "receiptSha256":hashlib.sha256(get_bytes("field211-cases.json")).hexdigest(),
            "scope":"SIGNED_ENGINEERING_ORIGINALS_ONLY", "reportJobs":[r["jobId"] for r in records]}


def record_cases(current, originals, apk_sha, run):
    refs = case_originals(current["repairBatch"])
    owner=case_owner()
    catalog=owner.catalog(Path(os.environ["STARCORE_FIELD211_PLAN_ROOT"]), Path(__file__).resolve().parents[2])
    require(owner.seal(catalog)==current["caseCatalogSha256"], "FIELD211_EXECUTION_CATALOG")
    with (originals/"field211-case-catalog.json").open("x") as stream:
        json.dump(catalog,stream,ensure_ascii=False,indent=2)
    if current["repairBatch"] == "B04":
        lookup=lambda name:(originals/name).read_bytes()
        for name,projected in case_owner("b04_realtime_cases").project_formal_originals(
                current,lookup,apk_sha,run,case_owner("b01_report_cases").verify_native_log).items():
            with (originals/name).open("x") as output:
                json.dump(projected,output,sort_keys=True,indent=2)
    if current["repairBatch"] in ("B05", "B06", "B07", "B08", "B09", "B10", "B11"):
        runner = {"B05": "b05_checkpoint_cases", "B06": "b06_training_cases", "B07": "b07_evolution_cases",
                  "B08": "b08_matrix_cases", "B09": "b09_qualification_cases",
                  "B10": "b10_coverage_cases", "B11": "b11_delivery_cases"}[current["repairBatch"]]
        lookup = lambda name: (originals / name).read_bytes()
        for name, projected in case_owner(runner).project_formal_originals(current, lookup, apk_sha, run).items():
            if isinstance(projected, bytes):
                with (originals / name).open("xb") as output:
                    output.write(projected)
            else:
                with (originals / name).open("x") as output:
                    json.dump(projected, output, sort_keys=True, indent=2)
    data = {"planCommit":PLAN, "repairBatch":current["repairBatch"], "sourceTree":current["sourceTree"],
            "apkSha256":apk_sha, "buildRun":run,
            "caseCatalogSha256":current["caseCatalogSha256"], "runnerManifestSha256":current["runnerManifestSha256"],
            "executionId":f'{run}/{current["sourceCommit"]}/{current["repairBatch"]}/{apk_sha}',
            "cases":{k:{name:sha(originals/name) for name in names} for k,names in refs.items()}}
    with (originals/"field211-cases.json").open("x") as stream:
        json.dump(data, stream, indent=2)

if __name__ == "__main__":
    # Gradle invokes the legacy verifier with its original flags, then seals the
    # independent execution binding into the same document used by packaging.
    import argparse
    from verify_plan_binding import write_json
    parser = argparse.ArgumentParser(add_help=False, allow_abbrev=False)
    parser.add_argument("--out", type=Path)
    variants = parser.add_mutually_exclusive_group()
    variants.add_argument("--inspection", action="store_true")
    variants.add_argument("--overlay-verification", action="store_true")
    parser.add_argument("--inspection-art", action="store_true")
    args, original_args = parser.parse_known_args()
    require(not args.inspection_art or args.inspection,"ART_REQUIRES_ISOLATED_BUILD")
    root = Path(__file__).resolve().parents[2]
    result = subprocess.check_output([sys.executable,"-B",str(root/"tools/r33/verify_plan_binding.py"),*original_args])
    doc = attach_execution(root,json.loads(result))
    if args.inspection:
        require(doc["source_dirty"] is False,"INSPECTION_REQUIRES_COMMITTED_SOURCE")
        from inspection_manifest24 import identity
        doc["inspectionOnly"] = {"wave":(root/"release/repair_wave.txt").read_text().strip(),
                                 **identity(doc["fieldRepair211"]), "publishable":False,
                                 "debuggable":not args.inspection_art}
    elif args.overlay_verification:
        from overlay_identity24 import checked
        doc = checked(doc, root, os.environ)
    else:
        doc = bind_wave(root, doc)
    if args.out:
        write_json(args.out, doc)
    else:
        print(json.dumps(doc,ensure_ascii=False))
