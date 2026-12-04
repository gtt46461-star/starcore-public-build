"""Resolve sealed R34.4 acceptance contracts to their runtime owners and executable case scope."""
import csv
import hashlib
import importlib.util
import json
from pathlib import Path


def digest(data):
    return hashlib.sha256(data).hexdigest()


def contract_inventory(plan):
    inventories = {}
    for name, key, count in (("CARDS_CURRENT_INVENTORY", "card_id", 299),
                             ("REQUIREMENTS_CURRENT_INVENTORY", "requirement_id", 1832)):
        path = plan / "inheritance" / (name+".csv")
        with path.open(encoding="utf-8-sig", newline="") as stream:
            ids = [row[key] for row in csv.DictReader(stream)]
        if len(ids) != count or len(set(ids)) != count or not all(ids):
            raise ValueError("FIELD211_HISTORICAL_INVENTORY:"+name)
        inventories[name] = {"distinct": len(set(ids)), "sha256": digest(path.read_bytes())}
    return inventories


def catalog(plan, repo):
    plan, repo = Path(plan), Path(repo)
    issues = json.loads((plan/"ISSUES.json").read_bytes())["issues"]
    matrix = json.loads((plan/"ACCEPTANCE_MATRIX.json").read_bytes())["issues"]
    batches = json.loads((plan/"BATCHES.json").read_bytes())["batches"]
    rows = {r["issue_id"]:r for r in matrix}
    groups = {r["batch"]:r["issue_ids"] for r in json.loads((plan/"EXECUTION_LEDGER_TEMPLATE.json").read_bytes())["batches"]}
    if len(batches)!=12 or set(groups)!={r["id"] for r in batches}:
        raise ValueError("FIELD211_BATCH_SET")
    ids = [r["id"] for r in issues]
    if (len(rows)!=46 or len(matrix)!=46 or set(ids)!=set(rows)
            or sorted(i for group in groups.values() for i in group)!=sorted(ids)):
        raise ValueError("FIELD211_CASE_SET")
    host = "tools/r344/verify_211.py"
    android = "tools/r342/ci_candidate_tests.py"
    runner_files = [host, android, "tools/r342/report_ui_driver.py", "tools/r344/report_interactions.py",
                    "tools/r344/upgrade_readback.py","tools/r344/share-reader/build.sh", "tools/r344/case_catalog.py", "tools/r344/build_identity.py"]
    budget = "tools/r344/run_report_check_budget_probe.py"
    interrupted = "tools/r343/run_report_resume_probe.py"
    runner_files += [budget, interrupted]
    pin = json.loads((repo/"release/field211_plan_binding.json").read_bytes())
    b01 = pin["repairBatch"] != "B00"
    b01_runner = "tools/r344/b01_report_cases.py"
    b01_coverage = "tools/r344/test_coverage_query.py"
    b02=pin["repairBatch"] in ("B02","B03","B04","B05","B06","B07","B08","B09","B10","B11")
    b03=pin["repairBatch"] in ("B03","B04","B05","B06","B07","B08","B09","B10","B11")
    b04=pin["repairBatch"]=="B04"
    b05=pin["repairBatch"]=="B05"
    b06=pin["repairBatch"]=="B06"
    b07=pin["repairBatch"]=="B07"
    evolution_runner="tools/r344/b07_evolution_cases.py"
    if b07:
        runner_files += [evolution_runner,"app/src/test/java/com/ethk3/novaonepro/R344B07EvolutionContractTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B07EvolutionNativeTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/r952/R344EvolutionNativeTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/r952/R343TrainingNativeTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/ShadowCycleAndroidTest.java"]
    training_runner="tools/r344/b06_training_cases.py"
    if b06 or b07:
        runner_files += [training_runner, "app/src/test/java/com/ethk3/novaonepro/R344B06TrainingContractTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B06TrainingNativeTest.java"]
    checkpoint_runner="tools/r344/b05_checkpoint_cases.py"
    if b05 or b06 or b07:
        runner_files += [checkpoint_runner,
                         "tools/r344/b04_realtime_cases.py",
                         "app/src/test/java/com/ethk3/novaonepro/R344B05CheckpointContractTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B05CheckpointNativeTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R343CheckpointAuditPagingInstrumentedTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344LiveCacheInstrumentedTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R343TypedRuleDonorAndroidTest.java"]
    realtime_runner="tools/r344/b04_realtime_cases.py"
    if b04:
        runner_files += [realtime_runner,
                         "app/src/androidTest/java/com/ethk3/novaonepro/R30FaultMatrixTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R343RealAuthorityInstrumentedTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R343UniqueOwnerInstrumentedTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R30DecisionChainAndroidTest.java",
                         "app/src/test/java/com/ethk3/novaonepro/R344B04RealtimeContractTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344LiveCacheInstrumentedTest.java"]
    scheduler_runner="tools/r344/b03_scheduler_cases.py"
    if b03:
        runner_files += [scheduler_runner,
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B03SchedulerNativeTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R335PreparedWriterRetryTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344PreparedDatasetTest.java",
                         "app/src/test/java/com/ethk3/novaonepro/R344B03SchedulerContractTest.java",
                         "app/src/test/java/com/ethk3/novaonepro/strategyv2/R31PreparedWriteContractTest.java"]
    storage_runner="tools/r344/b02_storage_cases.py"
    if b02:
        runner_files += [storage_runner,
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B02StorageNativeTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/ReportSnapshotRecoveryR344Test.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R343RuntimeRepairInstrumentedTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R343WriterRuntimeInstrumentedTest.java",
                         "app/src/test/java/com/ethk3/novaonepro/R344B02StorageContractTest.java"]
    if b01:
        runner_files += [b01_runner, b01_coverage, "tools/r344/test_acceptance_window_query.py",
                         "app/src/androidTest/java/com/ethk3/novaonepro/ReportCheckSliceR344Test.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344SignedReportPressureTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/ReportMetadataExportDeviceTest.java"]
    runner_files += [p.relative_to(repo).as_posix() for p in sorted((repo/"tools/r344/share-reader").rglob('*'))
                     if p.is_file() and p.suffix in (".java",".xml")]
    b09=pin["repairBatch"] == "B09"
    b10=pin["repairBatch"] == "B10"
    b11=pin["repairBatch"] == "B11"
    qualification_runner="tools/r344/b09_qualification_cases.py"
    coverage_runner="tools/r344/b10_coverage_cases.py"
    delivery_runner="tools/r344/b11_delivery_cases.py"
    if b09 or b10 or b11:
        runner_files += [qualification_runner,
                         "app/src/test/java/com/ethk3/novaonepro/R344B09QualificationContractTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B09QualificationNativeTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R342QualificationTestCases.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/r952/R343TrainingNativeTest.java"]
    if b10 or b11:
        runner_files += [coverage_runner,
                         "app/src/test/java/com/ethk3/novaonepro/R344B10CoverageContractTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B10CoverageNativeTest.java"]
    if b11:
        runner_files += [delivery_runner,
                         "app/src/test/java/com/ethk3/novaonepro/R344B11DeliveryContractTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B11DeliveryNativeTest.java"]
    b08=pin["repairBatch"] == "B08"
    matrix_runner="tools/r344/b08_matrix_cases.py"
    if b08:
        runner_files += ["tools/r344/b08_matrix_cases.py",
                         "app/src/test/java/com/ethk3/novaonepro/R344B08MatrixContractTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/R344B08MatrixNativeTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344ConfirmationProjectionTest.java",
                         "app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344SettlementProjectionTest.java"]
    checks = []
    for issue in issues:
        card, batch = issue["id"],issue["batch"]
        row=rows[card]
        if row["batch"]!=batch or card not in groups[batch] or not row["acceptance"]:
            raise ValueError("FIELD211_CASE_BATCH:"+card)
        b01_case = b01 and batch=="B01"
        b09_case = b09 and batch=="B09"
        b10_case = b10 and batch=="B10"
        b11_case = b11 and batch=="B11"
        checks.append({"caseId":card,"issueId":card,"batch":batch,"requirements":row["acceptance"],
                       "sourceFiles":issue["source_files"],"host":host if batch=="B00" else b01_coverage if b01_case and card=="R344-003" else None,
                       "signedAndroid":android if card=="R344-001" or b01_case else storage_runner if b02 and batch=="B02" else scheduler_runner if b03 and batch=="B03" else realtime_runner if b04 and batch=="B04" else checkpoint_runner if b05 and batch=="B05" else training_runner if (b06 or b07) and batch=="B06" else evolution_runner if b07 and batch=="B07" else matrix_runner if b08 and batch=="B08" else qualification_runner if b09_case else coverage_runner if b10_case else delivery_runner if b11_case else None,
                       "runnerStatus":"REGISTERED" if batch=="B00" or b01_case or (b02 and batch=="B02") or (b03 and batch=="B03") or (b04 and batch=="B04") or (b05 and batch=="B05") or ((b06 or b07) and batch=="B06") or (b07 and batch=="B07") or (b08 and batch=="B08") or b09_case or b10_case or b11_case else "PENDING_IMPLEMENTATION",
                       "field":"SEPARATE_DEVICE_EVIDENCE","natural":"SEPARATE_NATURAL_EVIDENCE"})
    result = {"schema":"R344_CASE_CATALOG_1","cases":checks,
            "runners":{
                host:{"layer":"HOST_ORIGINAL_READBACK","timeoutSeconds":600,
                      "argv":["python3","-B",host,"--plan-tree","{planTree}","--base-tree","{baseTree}",
                              "--source","{sourceTree}","--apk","{original211}","--report-manifest","{sourceManifest}",
                              "--aapt","{sdkAapt}","--apksigner","{sdkSigner}","--output","{freshReceipt}"],
                      "outputs":["field211-original-installation.json"],"inputIdentity":"verifiedInstallationR341"},
                android:{"layer":"DISPOSABLE_API34_SIGNED_RELEASE","timeoutSeconds":6000,
                         "argv":["python3","-B",android],"outputs":["cover-install.json","signed-report-readbacks.json",
                                                                   "field211-cancel.json","field211-share.json"],
                         "owners":["ReportExportServiceCP4.drain","CompleteReportFileR927.openExportMenu"]},
                budget:{"layer":"DISPOSABLE_API34_SIGNED_RELEASE_B01_SAME_SNAPSHOT",
                        "argv":["python3","-B",budget,"--apk","{sameSignedApk}",
                                "--build-receipt","{buildReceipt}","--output","{freshRunOutput}"],
                        "outputs":["budget-before.json","budget-readback.json","signed-report-resumed.zip.cms"]},
                interrupted:{"layer":"DISPOSABLE_API34_SIGNED_RELEASE_B01_PARTIAL_ZIP",
                             "argv":["python3","-B",interrupted,"--during-zip","--build-receipt","{buildReceipt}",
                                     "--originals","{sameRunOutput}"],
                             "outputs":["signed-report-resume-before.json","signed-report-resume-readback.json",
                                        "signed-report-resume-raw.zip.cms"]}},
            "runnerSourceSha256":{p:digest((repo/p).read_bytes()) for p in runner_files},
            "originalInventories":contract_inventory(plan)}
    if b09:
        result["runners"][qualification_runner]={"layer":"DISPOSABLE_API34_INSTALLED_SIGNED_APK","entry":android,
            "outputs":["b09-native-readbacks.json","b09-factory-originals.zip",
                       "field211-b09-mainline-settle-valid.json","field211-b09-mainline-settle-reject.json",
                       "field211-b09-registry-valid.json","field211-b09-registry-errors.json",
                       "field211-b09-factory-valid.json","field211-b09-factory-reject.json"]}
    if b10:
        result["runners"][coverage_runner]={"layer":"DISPOSABLE_API34_INSTALLED_SIGNED_APK", "entry":android,
            "outputs":["b10-timeline-native.log","b10-report-coverage-originals.json","b10-historical-owner-inventory.json",
                       "field211-b10-metric-layers-valid.json","field211-b10-metric-layers-reject.json",
                       "m05-opportunity-reconciliation.jsonl","m05-opportunity-reconciliation-rejections.json"]}
    if b11:
        result["runners"][delivery_runner]={"layer":"SIGNED_FINAL_DELIVERY_AND_PUBLIC_HISTORY", "entry":android,
            "outputs":["b11-accepted-history.json","b11-apk-inspection.json","b11-signed-native-cases.json",
                       "b11-saf-report-original.json","field211-b11-final-delivery-valid.json",
                       "field211-b11-final-delivery-reject.json"]}
    if b08:
        result["runners"][matrix_runner]={"layer":"DISPOSABLE_API34_INSTALLED_SIGNED_APK","entry":android,
            "outputs":["b08-projections.json","chart-ui-frames.jsonl","table-page-navigation.jsonl",
                       "chart-ui-frames-rejections.json","field211-b08-next-use-valid.json","field211-b08-next-use-reject.json",
                       *[f"b08-r344-{i:03d}-originals.json" for i in range(36,43)]]}
    if b07:
        spec = importlib.util.spec_from_file_location("r344_b07_evolution_cases", repo / evolution_runner)
        evolution = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(evolution)
        result["runners"][evolution_runner]={"layer":"DISPOSABLE_API34_INSTALLED_SIGNED_APK","entry":android,
            "outputs":["b07-native.json"]+[name for positive,negative,_ in evolution.FORMAL.values() for name in (positive,negative)]}
    if b06 or b07:
        spec = importlib.util.spec_from_file_location("r344_b06_training_cases", repo / training_runner)
        training_cases = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(training_cases)
        result["runners"][training_runner]={"layer":"DISPOSABLE_API34_INSTALLED_SIGNED_APK", "entry":android,
            "outputs":["b06-native.json","b06-historical-input.json","b06-b05-signed-regression.json"]
                      +[name for positive,negative,_ in training_cases.FORMAL.values() for name in (positive,negative)]}
    if b05:
        spec = importlib.util.spec_from_file_location("r344_b05_checkpoint_cases", repo / checkpoint_runner)
        checkpoint_cases = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(checkpoint_cases)
        result["runners"][checkpoint_runner]={"layer":"DISPOSABLE_API34_INSTALLED_SIGNED_APK","entry":android,
            "outputs":["b05-native.json","b05-b04-signed-regression.json"]
                      +[name for positive,negative,_ in checkpoint_cases.FORMAL.values() for name in (positive,negative)]}
    if b04:
        result["runners"][realtime_runner]={"layer":"DISPOSABLE_API34_INSTALLED_SIGNED_APK",
            "entry":android,"outputs":["b04-native.json","b04-process-faults.json","b04-round-clock-positive.json",
                "b04-round-clock-negative.json","b04-ranked-stage-positive.json","b04-ranked-stage-negative.json",
                "b04-no-ui-progress-positive.json","b04-no-ui-progress-negative.json",
                "b04-drain-source-positive.json","b04-drain-source-negative.json",
                "b04-process-recovery-originals.json","b04-writer-timing-originals.json"]}
    if b03:
        result["runners"][scheduler_runner]={"layer":"DISPOSABLE_API34_INSTALLED_SIGNED_APK","entry":android,
            "outputs":["b03-native.json","b03-unit-kills.jsonl","b03-upgrade-startup.json","b03-cold-ready.jsonl"]}
    if b02:
        result["runners"][storage_runner]={"layer":"DISPOSABLE_API34_INSTALLED_SIGNED_APK","entry":android,
            "outputs":["b02-storage-suite.json","b02-writer-restart.json","b02-field211-predecessor-upgrade.json"]}
    if b01:
        result["runners"][b01_coverage] = {
            "layer":"HOST_SOURCE_SQL_EQUIVALENCE", "argv":["python3","-B",b01_coverage],
            "outputs":["field211-b01-coverage.json"]}
        result["runners"][b01_runner] = {
            "layer":"DISPOSABLE_API34_INSTALLED_SIGNED_APK", "entry":android,
            "outputs":["field211-b01-native.json","field211-b01-pressure.json",
                       "field211-b01-low-space.json","field211-b01-five-exports.json"],
            "owners":["DatabaseCoordinator.runAtomicWriteOrThrowF01","ReportAttachmentClosureCP12.capture",
                      "ReportReadContextCP4.memo","ReportJobJournalCP12","ServiceHeartbeatStore.readBusinessTruth"]}
    return result


def seal(value):
    return digest(json.dumps(value,sort_keys=True,ensure_ascii=False,separators=(",",":")).encode())
