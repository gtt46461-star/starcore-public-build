# 精确文件修改矩阵

源码锚：`0913044f00ad8696862f0e2a0cbe3caa1529b29e`。SHA以SOURCE_ANCHORS_222.json为准。原46卡具体方法和动作见逐批页；同文件跨批出现意味着分批最小差异，不允许一次整文件替换。

| 文件 | 允许所属批 | 问题卡 | 当前状态 |
|---|---|---|---|
| `.github/workflows/build-apk.yml` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | R344-046 | 已核现有文件 |
| `.github/workflows/r27.yml` | B01 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/build.gradle` | B01 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/build/generated/r967/semantic_manifest.json` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/build/generated/source/r967/com/ethk3/novaonepro/ResearchSemanticsGeneratedR967.java` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/lint.xml` | B01 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/DrawDependencyAndroidCP12Test.java` | B04 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R342QualificationTestCases.java` | B09 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R343RuntimeRepairInstrumentedTest.java` | B02 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R343WriterRuntimeInstrumentedTest.java` | B02 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344B02StorageNativeTest.java` | B02 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344B03SchedulerNativeTest.java` | B03 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java` | B04 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344B05CheckpointNativeTest.java` | B05 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344B06TrainingNativeTest.java` | B06 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344B07EvolutionNativeTest.java` | B07 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344B08MatrixNativeTest.java` | B08 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344B09QualificationNativeTest.java` | B09 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344B10CoverageNativeTest.java` | B10 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344B11DeliveryNativeTest.java` | B11 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/R344SignedReportPressureTest.java` | B01 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/androidTest/java/com/ethk3/novaonepro/ReportCheckSliceR344Test.java` | B01 | R344-006 | 已核现有文件 |
| `app/src/androidTest/java/com/ethk3/novaonepro/ReportSnapshotRecoveryR344Test.java` | B02 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/ShadowCycleAndroidTest.java` | B07 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/androidTest/java/com/ethk3/novaonepro/r952/R343TrainingNativeTest.java` | B07, B09 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/androidTest/java/com/ethk3/novaonepro/r952/R344EvolutionNativeTest.java` | B07 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R335PreparedWriterRetryTest.java` | B03 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R343TypedRuleDonorAndroidTest.java` | B05 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344ConfirmationProjectionTest.java` | B08 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344LiveCacheInstrumentedTest.java` | B04 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344PreparedDatasetTest.java` | B03 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344SettlementProjectionTest.java` | B08 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/ReportMetadataExportDeviceTest.java` | B01 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/main/cpp/report_native_cp4.c` | B01 | R344-008 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/AnalysisSingleFlightR36.java` | B04 | R344-019 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java` | B04 | R344-018, R344-019, R344-020 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/BackgroundRuntimeCapabilityR811.java` | B04 | R344-020 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/CandidateCalibrationR932.java` | B09 | R344-043, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/CertificateBundleServiceR929.java` | B09 | R344-043, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/CertifiedPredictionR974.java` | B09 | R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ChartsRepositoryR27.java` | B08 | R344-039 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/CheckpointAuditContinuationR343.java` | B05 | R344-025 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/CheckpointReportAuditR32.java` | B05 | R344-025 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/CompleteReportFileR927.java` | B01 | R344-007 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/DataRetentionGovernorR900.java` | B02 | R344-010 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java` | B02, B03, B04 | R344-011, R344-014, R344-015, R344-016, R344-018, R344-022 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/DecisionGateEngine.java` | B09 | R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/DeferredEvidenceSnapshotR36.java` | B04 | R344-023 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/DeferredEvidenceWriterR36.java` | B02, B04 | R344-010, R344-019, R344-023 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/FetchLedgerR925.java` | B04 | R344-018 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/FixedResearchWindowR932.java` | B09 | R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/FixedWindowCertificatePublisherR932.java` | B09 | R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/FrozenCandidateAdapterR958.java` | B06, B09 | R344-031, R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/GlobalResearchScheduleR932.java` | B09 | R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/MainWriterFaultProjectionR342.java` | B01 | R344-008 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/MatrixSnapshotFeedbackR930.java` | B08 | R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ModelEffectivenessAnalyzerR35.java` | B01 | R344-004 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/OosAfterDrawWriterR36.java` | B04 | R344-023 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReleaseManifestR926.java` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportAttachmentClosureCP12.java` | B01, B02 | R344-007, R344-008, R344-013 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportBudgetSU2.java` | B02 | R344-009 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportCatalogCP4.java` | B01 | R344-005 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportCheckRegistryCP12.java` | B01, B10 | R344-004, R344-005, R344-045 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportCheckSliceR344.java` | B01 | R344-004, R344-005 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportCleanupR31.java` | B02 | R344-009 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportDiagnosticEvidenceR64.java` | B01 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportExportServiceCP4.java` | B01, B02, B04 | R344-005, R344-006, R344-007, R344-008, R344-009, R344-021 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportJobJournalCP12.java` | B01, B02, B04 | R344-005, R344-008, R344-009, R344-013, R344-021 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportMetadataStreamR81.java` | B01 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportNativeCP4.java` | B01 | R344-008 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportPhaseBudgetR31.java` | B01 | R344-005 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportPublicationCP12.java` | B01, B02 | R344-005, R344-009 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportReadContextCP4.java` | B01 | R344-004, R344-005 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportSchemaSourceProviderR335.java` | B01 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportSemanticVerifierR31.java` | B01 | R344-007 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ReportTextCP12.java` | B01 | R344-007 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ResearchDashboardR924.java` | B01 | R344-004 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ResearchEvaluationRunR967.java` | B06, B09 | R344-031, R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ResearchGatePlanR967.java` | B09 | R344-043, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ResearchLearningContinuityR912.java` | B06 | R344-031 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ResearchMainlineContributionAuditR922.java` | B08 | R344-040 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ResearchPlatformStoreR929.java` | B09 | R344-043, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ResearchTablesActivityR31.java` | B08 | R344-039 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ResearchTaskQueueR967.java` | B06, B07 | R344-031, R344-034 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ResearchWorkbenchRepositoryR30R1.java` | B00, B08 | R344-002, R344-036, R344-039, R344-042 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/RetentionArchiveProtocolCP12.java` | B02 | R344-010 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/RetentionRevisionSchemaCP12.java` | B02 | R344-010 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/RetentionTableRegistryCP12.java` | B02 | R344-010 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/RuntimeAttemptObservabilityR926.java` | B01 | R344-003 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/RuntimeFaultArchiveB01.java` | B02 | R344-011 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/RuntimeFaultOriginalStoreR335.java` | B02 | R344-011, R344-012 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/RuntimeHealthLedgerR36.java` | B01 | R344-003, R344-005 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/RuntimeObservabilityR925.java` | B01 | R344-003 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/RuntimeObservationScopeR341.java` | B01, B04 | R344-003, R344-006, R344-020 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/RuntimeResourceAuditR927.java` | B04 | R344-019, R344-021 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/SchemaDomainCoordinatorR926.java` | B03 | R344-014 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/ServiceHeartbeatStore.java` | B01, B04 | R344-006, R344-020, R344-021 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/SettlementCoordinatorR815.java` | B04 | R344-023 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java` | B04 | R344-023 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/SettlementRecoverySupervisorR906.java` | B04 | R344-023 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/SettlementTaskStoreR36.java` | B04 | R344-019, R344-023 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/SoftwareAuditR925.java` | B01 | R344-003 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/StartupStageJournalR341.java` | B02 | R344-013 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/StorageMaintenanceServiceR82.java` | B02 | R344-010 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/UnifiedResearchChoiceR932.java` | B09 | R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/WriteBudgetR341.java` | B03 | R344-014, R344-016 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/WriterFaultSnapshotViewR343.java` | B01 | R344-008 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/CandidateCompilerR952.java` | B07 | R344-032 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/CreationChangeKindR343.java` | B07 | R344-032 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentProductionCP12.java` | B06, B07 | R344-031, R344-034 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentTrainerCP9.java` | B06, B07 | R344-031, R344-034 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/EvolutionControllerR952.java` | B07 | R344-032 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/HistoryContinuityR341.java` | B05 | R344-029 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/LongScaleCountsR80.java` | B05 | R344-029 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/LongScaleSummaryR80.java` | B05 | R344-029 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/ModernFamilyFactoryCP12.java` | B05, B06, B07 | R344-028, R344-031, R344-032 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/ModernSeedFactoryCP12.java` | B06 | R344-031 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/MutationGraphCP12.java` | B07 | R344-032 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java` | B05, B06, B07 | R344-028, R344-031, R344-032, R344-034 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/ResearchTrainingHookRegistryR952.java` | B06, B07 | R344-031, R344-034 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/RollingFrozenPublisherR343.java` | B07 | R344-034 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/RollingLearnerR343.java` | B07 | R344-034 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/r952/TrainingRecoveryR343.java` | B06 | R344-030 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetPublicationR31.java` | B08 | R344-036 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetRuntimeR30.java` | B08 | R344-036 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetStoreR30.java` | B08 | R344-036 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomPublicationStoreR31.java` | B07 | R344-033 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomWorldR27.java` | B07, B08 | R344-033, R344-036 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/CalibrationR30.java` | B09 | R344-043, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/CalibrationRowsR27.java` | B09 | R344-043, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/CapabilityNeedDiagnosticsR335.java` | B07 | R344-035 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/CertificateGateR27.java` | B09 | R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ChartCacheR27.java` | B08 | R344-039 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/CheckpointArtifactsR26.java` | B05 | R344-025 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/CheckpointRecoveryR335.java` | B05 | R344-025 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ColdRebirthR34.java` | B05 | R344-028 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvidenceContractStoreR31.java` | B09 | R344-043, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java` | B05, B08 | R344-026, R344-037 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/FactoryCapabilityExperimentR31.java` | B09 | R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/FactoryCapabilityStoreR31.java` | B09 | R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/FamilyRegistryR26.java` | B05, B07 | R344-028, R344-035 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/FeatureCacheR27.java` | B04 | R344-024 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/FoundryCampaignR26.java` | B07 | R344-035 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/FrozenConfirmationR30.java` | B08, B09 | R344-042, R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ImprovementStoreR31.java` | B08, B09 | R344-041, R344-042, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/IssueTimelineR30.java` | B04 | R344-018 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/LegacyGenerationR26.java` | B08 | R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java` | B04, B09 | R344-024, R344-043, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterR31.java` | B09 | R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineFreezeProofR31.java` | B09 | R344-043 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixRegistryR30.java` | B08 | R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixResearchR30R1.java` | B08 | R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixSnapshotSU2.java` | B08 | R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixStoreSU2.java` | B08 | R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixTensorR30R1.java` | B08 | R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/MetricDefinitionsR29.java` | B10 | R344-045 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/MetricEvaluatorR29.java` | B04 | R344-022 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelPublicationR31.java` | B08 | R344-036, R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelStoreSU2.java` | B08 | R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelSurfaceStoreR30.java` | B08 | R344-036 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReplayDatasetR27.java` | B05 | R344-026 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReplayKnowledgeStoreR31.java` | B05 | R344-027 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportInlineBudgetR343.java` | B00 | R344-002 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportObjectIndexR30.java` | B07, B08, B10 | R344-035, R344-039, R344-045 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportR29.java` | B10 | R344-045 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportSnapshotR30.java` | B00, B04 | R344-002, R344-022 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchConsumptionStoreR31.java` | B07, B08 | R344-033, R344-036, R344-037 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java` | B07, B08 | R344-033, R344-037 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchInputContextR33.java` | B08 | R344-036 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchInputPinR30R1.java` | B05 | R344-026, R344-027 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java` | B08 | R344-036, R344-040, R344-041, R344-042 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java` | B02, B03, B08 | R344-011, R344-017, R344-041 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchProvenanceGraphR30R1.java` | B08 | R344-040 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchResultContractR31.java` | B08, B09 | R344-037, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStoreR30R1.java` | B03, B08 | R344-017, R344-036, R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStudyTaskR30R1.java` | B08 | R344-036, R344-038 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchTableAdaptersR30R1.java` | B08 | R344-039 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchWriteQueueR27.java` | B02, B03 | R344-011, R344-015, R344-016 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/RetentionMigrationR34.java` | B03 | R344-014 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeCoordinatorR26.java` | B03, B04, B06 | R344-014, R344-017, R344-020, R344-031 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java` | B03, B04, B05, B09 | R344-016, R344-024, R344-026, R344-027, R344-043, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/SequentialQualificationR27.java` | B09 | R344-043, R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/TypedGenerationRuleR342.java` | B07 | R344-033 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/VerifiedImprovementR31.java` | B09 | R344-044 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/WarmCandidateR26.java` | B05 | R344-028 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/WriterHoldFaultsR31.java` | B02 | R344-011, R344-012 | 已核现有文件 |
| `app/src/main/java/com/ethk3/novaonepro/strategyv2/WriterHoldLedgerR30.java` | B02, B04 | R344-012, R344-022 | 已核现有文件 |
| `app/src/test/java/com/ethk3/novaonepro/Field173WriterFaultSnapshotScopeTest.java` | B01 | 本批执行/测试/交付合同 | 已核现有文件 |
| `app/src/test/java/com/ethk3/novaonepro/R344B02StorageContractTest.java` | B02 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/test/java/com/ethk3/novaonepro/R344B03SchedulerContractTest.java` | B03 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/test/java/com/ethk3/novaonepro/R344B04RealtimeContractTest.java` | B04 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/test/java/com/ethk3/novaonepro/R344B05CheckpointContractTest.java` | B05 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/test/java/com/ethk3/novaonepro/R344B06TrainingContractTest.java` | B06 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/test/java/com/ethk3/novaonepro/R344B07EvolutionContractTest.java` | B07 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/test/java/com/ethk3/novaonepro/R344B08MatrixContractTest.java` | B08 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/test/java/com/ethk3/novaonepro/R344B09QualificationContractTest.java` | B09 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/test/java/com/ethk3/novaonepro/R344B10CoverageContractTest.java` | B10 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/test/java/com/ethk3/novaonepro/R344B11DeliveryContractTest.java` | B11 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `app/src/test/java/com/ethk3/novaonepro/strategyv2/R31PreparedWriteContractTest.java` | B03 | 本批执行/测试/交付合同 | 已核现有文件 |
| `gradle/wrapper/gradle-wrapper.properties` | B01 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `release/field173_plan_binding.json` | B00 | R344-001 | 已核现有文件 |
| `release/field211_execution_policy.json` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `release/field211_plan_binding.json` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 已核现有文件 |
| `release/r82_training_invalidation.json` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 已核现有文件 |
| `release/release_identity.properties` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 已核现有文件 |
| `release/release_manifest.json` | B00, B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | R344-001 | 已核现有文件 |
| `release/research_dependencies_r967.json` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 已核现有文件 |
| `tools/r33/package_ci_candidate.py` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | R344-046 | 拟新增或需物化后复核 |
| `tools/r33/run_release_build.py` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | R344-046 | 拟新增或需物化后复核 |
| `tools/r341/publish_delivery_manifest.py` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | R344-046 | 拟新增或需物化后复核 |
| `tools/r342/ci_candidate_tests.py` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 已核现有文件 |
| `tools/r342/release_delivery.py` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | R344-046 | 已核现有文件 |
| `tools/r343/build_identity.py` | B00 | R344-001 | 拟新增或需物化后复核 |
| `tools/r343/prepare_field_batch.py` | B00, B11 | R344-001, R344-046 | 拟新增或需物化后复核 |
| `tools/r343/rebind_semantic_inputs.py` | B00 | R344-002 | 拟新增或需物化后复核 |
| `tools/r343/run_report_resume_probe.py` | B01 | R344-005 | 拟新增或需物化后复核 |
| `tools/r344/b01_report_cases.py` | B01 | R344-005 | 已核现有文件 |
| `tools/r344/b02_storage_cases.py` | B02 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `tools/r344/b03_scheduler_cases.py` | B03 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `tools/r344/b04_realtime_cases.py` | B04 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `tools/r344/b05_checkpoint_cases.py` | B05 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `tools/r344/b06_training_cases.py` | B06 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `tools/r344/b07_evolution_cases.py` | B07 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `tools/r344/b08_matrix_cases.py` | B08 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `tools/r344/b09_qualification_cases.py` | B09 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `tools/r344/b10_coverage_cases.py` | B10 | R344-045 | 拟新增或需物化后复核 |
| `tools/r344/b11_delivery_cases.py` | B11 | R344-046 | 拟新增或需物化后复核 |
| `tools/r344/build_identity.py` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 已核现有文件 |
| `tools/r344/case_catalog.py` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 已核现有文件 |
| `tools/r344/prepare_field_batch.py` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 已核现有文件 |
| `tools/r344/report_interactions.py` | B01 | 本批执行/测试/交付合同 | 已核现有文件 |
| `tools/r344/run_report_check_budget_probe.py` | B01 | R344-005 | 已核现有文件 |
| `tools/r344/test_acceptance_window_query.py` | B01 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
| `tools/r344/test_coverage_query.py` | B01 | 本批执行/测试/交付合同 | 已核现有文件 |
| `tools/r344/verify_signed_report_recovery.py` | B01 | 本批执行/测试/交付合同 | 已核现有文件 |
| `verification/r36-stubs/com/ethk3/novaonepro/BuildConfig.java` | B01, B02, B03, B04, B05, B06, B07, B08, B09, B10, B11 | 本批执行/测试/交付合同 | 拟新增或需物化后复核 |
