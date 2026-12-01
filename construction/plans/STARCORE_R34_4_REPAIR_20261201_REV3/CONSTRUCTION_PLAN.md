# 全部逐批施工合订本 · 修订3

本文件由当前12批完整正文合订，原46主卡与新增子问题不省略；操作门、政策绑定和交付方式见CODEX_EXECUTE、PIPELINE_ADAPTATION。应用尚未因本次方案更新而全部返修完成。

# B00 · 锁定211底座、保全已有效功能与构建身份

原卡：R344-001, R344-002。前批：已核历史基线。当前状态：**原工程范围已核保留**。

执行器：`tools/r344/verify_211.py`；状态：`EXISTING_REVERIFY_AND_REPAIR`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B00：保留已经形成的工程基线，不把全部业务宣布完成

### R344-001：源码、安装、签名与计划身份

**确认结果。** 220 的 source 为 `fca1560f941925e306a2a621e71edab0c353e1ea`，APK SHA 为 `eae8de644abf813991ae46bd84a30ac963a98cdb8dc44207e344c295c7206fc9`；用户新报告的 verifiedInstallation 与之精确一致。已核原工程包中同 source/APK 的覆盖安装、UID 保留、升级行读回、4 次报告、取消与跨 UID 分享记录。B00 按这些原有工程范围继承，不能据此宣称 B01—B11 完成。

**涉及文件。** `release/field211_plan_binding.json`、`release/release_manifest.json`、`tools/r344/build_identity.py`、`tools/r344/prepare_field_batch.py`、`tools/r342/release_delivery.py`。

**施工方法。** 不重装211、不降级、不以 main 旧应用树替换当前代码。在220合法后代的唯一应用集成线上继续；原 c7fd 基础计划与旧211报告 hash 保留，新执行政策和220报告另列绑定，不能把旧构建回执改签成修订3。严格区分当前 `repairBatch=B01` 和兼容运输字段 `transportStage=B02`。

**验证。** 原件 SHA、来源、签名、包名及 APK 安装证明已交叉核实，详见 `audit/B00_ACCEPTED_BASELINE.json`。此记录不冒充本次重新执行 Android 构建，也不把旧1832项需求逐条改为完成。

### R344-002：继承有效修复、数学内核和原有数据能力

**原因与边界。** 原 plan/验收矩阵是冻结的合同，不是实时台账。以其 NOT_RUN 模板判断“所有代码没做过”，或以版本号判断“所有功能都做好了”，都会错。220真实改善为95项检查执行、1项读取错误；读取成功与业务PASS分开。

**涉及文件。** `tools/r344/verify_211.py`、`tools/r344/case_catalog.py`、`tools/r343/rebind_semantic_inputs.py`、`strategyv2/ReportSnapshotR30.java`、`ResearchWorkbenchRepositoryR30R1.java`、`strategyv2/ReportInlineBudgetR343.java`。Java简称均在 `app/src/main/java/com/ethk3/novaonepro/` 下。

**施工方法。** 保留原64文件继承核查、1407生产Java基线、1832需求和299历史卡的集合与旧证据；后代合法差异按实际方法记录。保留已经存在的数学计算、训练/演化入口、历史快照及旧有效图表，零“当前合格产物”不能被解释成“没有算法”。本批只继承已验证的底座与原件；后续每批重新验证其实际受影响范围。

**正反验收。** 原件集合/历史 ID 不丢失；旧有效输入输出回归。故意移除一个历史 ID、把候选分支的改动写成已交付、或拿旧173整文件覆盖后代，必须被拒绝。没有现场原库的部分保留真实待复核，不能恢复出不存在的原字节。

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `app/src/main/java/com/ethk3/novaonepro/ResearchWorkbenchRepositoryR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportInlineBudgetR343.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportSnapshotR30.java`
- `release/field173_plan_binding.json`
- `release/release_manifest.json`
- `tools/r343/build_identity.py`
- `tools/r343/prepare_field_batch.py`
- `tools/r343/rebind_semantic_inputs.py`


# B01 · 恢复完整诊断读取并保护重复导出

原卡：R344-003, R344-004, R344-005, R344-006, R344-007, R344-008。前批：B00。当前状态：**当前施工未完整签收**。

执行器：`tools/r344/b01_report_cases.py`；状态：`EXISTING_REVERIFY_AND_REPAIR`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。

本批还必须完成 B01-CTRL-01 检查ID误报及 B01-CTRL-02 lint工具链策略。新增修订3binding和严格ledger消费者也在本批接通，详见[执行链改造](PIPELINE_ADAPTATION.md)。
## B01：当前唯一施工批，六张原卡与本批执行缺陷同时收尾

### R344-003：慢查询，新增 RSEC-018 真实失败链

**新证据。** 220 的 RSEC-009/010 已读取，保留已有等价 SQL 改善；唯一 READ_ERROR 是 RSEC-018，20秒中断。栈为 `RuntimeAttemptObservabilityR926.acceptanceWindowSnapshotCP4` → `RuntimeObservabilityR925.performanceSnapshotCP4` → `SoftwareAuditR925.reportSnapshotCP4` → `ReportCheckRegistryCP12`，原异常为 SQLite `OperationCanceledException / SQLITE_INTERRUPT`。

**原因分层。** 当前 `ACCEPTANCE_WINDOW` 内层已经按 REQUESTED attempt 聚合并 `LIMIT 120`；“再加LIMIT”不能解决这个问题。本次 since 实际来自 `release-577311220.started_at=1796109996768`；GROUP BY/MAX(seq) 在 LIMIT 之前仍可能扫描大量事件。本报告事件表923,708行、timing表2,752行、resource表17,724行。必须检查内层事件扫描及外层相关 EXISTS、resource 的两次 max 子查询、timing join、实际索引与原释放条件；不能只提高20秒超时。诊断包未包含5.4GB原SQLite，当前只能确认超时发生位置，不能未经 EXPLAIN 和同数据对照就把某个索引认定为唯一根因。

**涉及文件/方法。** `RuntimeAttemptObservabilityR926.java::ACCEPTANCE_WINDOW/acceptanceWindowSnapshotCP4`、`RuntimeObservabilityR925.java::performanceSnapshotCP4`、`SoftwareAuditR925.java::reportSnapshotCP4`、`ReportReadContextCP4.java`；索引若需修改必须回到现有事件/resource/timing表的schema owner，不能在报告只读连接现场DDL。原 `RuntimeHealthLedgerR36` 覆盖查询保持原min语义、游戏/版本/source/database过滤。

**可施工步骤。** 先记录三个表在新报告中的行数和scope，在可控SQLite生成等比例长尾/重复attempt/多release数据；对原查询采集 EXPLAIN QUERY PLAN、执行次数、取消点及耗时。以原seq次序取得最近120个不同REQUESTED attempt（失败和未完成也必须保留在分母），可采用有界键集分页加去重，并按等价语义聚合其资源状态，避免内层先全量分组和外层重复全表扫；需要复合索引时通过现有schema owner维护窗口建立并做重入测试；不能把近百万行索引建设直接塞入critical startup，必须测取消/恢复、写竞争与空间成本。现有event索引为(game_code,target_issue,seq)和(attempt_id,seq)，resource已有(attempt_id,started_at)，timing未见(attempt_id,release_code)专用索引；详见运行专项第4.2节。保留原事件类别、last_seq排序、空attempt排除、release过滤和无匹配时的NULL/0语义。下游检查共享同快照typed结果，不重跑相同失败依赖。

**验收。** 同一数据集逐字段比较优化前后结果；覆盖0行、跨release、重复请求、多资源状态、只拒绝/只canonical、缺timing、取消与查询失败。Android native SQLite 在公开记录硬件/样本量的固定预算内完成，关闭Cursor后下个无关检查仍可运行；记录结果和查询计划。不能把该工程夹具声称为用户5GB原库实测。下一签名APK用户报告再核018，不要求先拿到用户手机才交付。

### R344-004：共享依赖缓存必须保存真实类型和失败原因

**新证据与已有实现。** 95/96说明旧40项连锁读取失败显著减少；222源码新增/修改 `ReportCheckSliceR344`、`ReportReadContextCP4` 等，但整批尚无已发布成功回执。保留这些候选，不因220仍有一项错误全部推倒。

**涉及文件/方法。** `ReportReadContextCP4.java::memo`、`ReportCheckSliceR344.java`、`ReportCheckRegistryCP12.java`、`ReportCatalogCP4.java`，实际调用方 `ResearchDashboardR924`、`ModelEffectivenessAnalyzerR35` 和018依赖。

**修复。** 缓存键包括snapshot/source/database/release与明确依赖类型；缓存完整成功值或带原异常指纹的失败结果，空数据独立分类。确定性依赖失败在同一快照/同一依赖版本只执行一次，依赖者保留各自检查 ID 与原因；本检查片段预算耗尽记录可续跑状态与游标，按R344-005恢复，不缓存为永久依赖失败；无依赖检查继续运行。新作业必须重新尝试。不要将40个旧错误统一伪归因到单一源，也不要在共享连接上并发读SQL。

**验收。** 一个依赖失败、两个依赖者、一个无关检查，核实际调用次数与每个状态；类型错配和跨快照不得命中；取消要求runner实际退出且Cursor释放，不能用Future已cancel冒充已退出。正反原件由本批签名报告与native测试同时绑定。

### R344-005：分段预算、重复导出与失败状态真实可恢复

**涉及文件。** `ReportCatalogCP4.java`、`ReportCheckSliceR344.java`、`ReportReadContextCP4.java`、`ReportPhaseBudgetR31.java`、`ReportExportServiceCP4.java`、`ReportJobJournalCP12.java`、`ReportPublicationCP12.java`、`tools/r344/run_report_check_budget_probe.py`、`tools/r343/run_report_resume_probe.py`、`tools/r344/b01_report_cases.py`。

**修复。** 逐项独立有界预算；需续跑时仅复用同快照已封存前缀，不用耗尽的共享signal驱动后项。完整记录96项的执行状态、业务结论与依赖错误。继续使用原作业状态机：用户取消未发布作业后真实CANCELLED、无半成品READY；低盘真实PAUSED/明确失败；已READY不因清理或回调异常倒退。B02的新快照配额/退役不得被反设为本批前置，但原重复导出、可取消、恢复与保全必须本批实际通过。

**验收。** 同一签名release连续正常导出，读取超时/源表缺失后仍能导出真实诊断，生成中取消后合法新作业可重做，diagnostics进程死亡后恢复，低盘恢复，以及同快照预算续跑。依原runner收集当前7次签名报告和各专项原件；数量是本批合同，不能拿“凑够7个ZIP”代替场景验证。B02以后由各自场景合同声明数量，不继续用 `B00 else 7` 笼统覆盖全部批次。

### R344-006：业务scope不能经过展示截断器

**新证据。** 220 `runtime-observation.json.r341BusinessScope` 仍正好300字符且不能作为JSON解析。222已有针对该字段的改动和scope测试候选，尚不能拿源代码存在当本次用户报告已修好。

**涉及文件/方法。** `ServiceHeartbeatStore.java::readBusinessTruth` 及业务scope写入/投影点、`RuntimeObservationScopeR341.java`、`ReportExportServiceCP4.java`、`ReportCheckSliceR344Test.java::businessScopeKeepsTheCompleteIdentityEnvelope`。

**修复。** 将业务身份对象作为完整结构/原字符串传递，绕过仅供人类短文展示的 `safe()` 300字符处理；其他显示字符串保留原限长保护。完整source/database/release/boot/time字段穿过写入、跨进程读取、报告JSON序列化后仍可解析。

**验收。** 原300字符截断反例、433字符及更长合法scope、Unicode/转义字符、缺字段与非法JSON分别测试；合法身份字段不能缺损，非法源必须明确UNKNOWN/错误，不能自动补造身份。应用原96检查无需修改编号。

### R344-007：诊断完整、原件完整与业务通过分别标明

**新证据。** 用户包56个manifest载荷逐字节校验成功，但请求模式为DIAGNOSTIC，明确排除数据库、安装APK、模型与训练原件。`snapshotBytes=5414551552` 是源快照尺寸，不表示包中有这份5GB原库。

**涉及文件/方法。** `ReportAttachmentClosureCP12.java::capture`、`ReportSemanticVerifierR31.java`、`ReportTextCP12.java`、`CompleteReportFileR927.java`、`ReportExportServiceCP4.java`、`tools/r344/report_interactions.py`、`tools/r344/b01_report_cases.py::read_semantics/verify_semantics`。

**修复。** 保留轻量诊断默认入口；把作业成功、96检查执行完整、请求原件覆盖、业务结论四层分别展示。明确请求FULL_RAW时，按每类原件清单与SHA核实实际成员；缺件标INCOMPLETE和原原因。单检查失败不阻止交付诊断，用户取消与空间不足仍不强制发布。

**验收。** DIAGNOSTIC排除原件不被误判导出失败；FULL_RAW故意缺一个训练文件不得冒充完整；索引/manifest/原成员必须互证；用户取出的ZIP可重读。不会把旧缺失checkpoint凭路径、元数据或一个小样本文件补成真实历史原件。

### R344-008：快照时钟锚与writer状态不能串用

**新证据。** 220 writer当前投影为 `UNKNOWN/SNAPSHOT_CLOCK_ANCHOR_UNAVAILABLE`，pending为null。历史原件中的pending9、capacityLoss0、6次drain失败明确标 `NOT_CURRENT_MAIN_STATE`；不能把它们当现在队列已清空或当前已堵9条。

**涉及文件/方法。** `ReportNativeCP4.java`、`app/src/main/cpp/report_native_cp4.c` 的真实SQL snapshot pin；`ReportAttachmentClosureCP12.capture`、`MainWriterFaultProjectionR342.java`、`WriterFaultSnapshotViewR343.java`、`ReportExportServiceCP4.java`、`ReportJobJournalCP12.java`。

**修复。** 当前0913044已有 `ReportAttachmentClosureCP12.snapshotAnchor()` 的独立 owner/native pin 候选实现及sidecar回读链，先审调用链和反例，保留有效差异，不另建平行锚。在原native snapshot建立/确认的实际窄时间区间记录同boot单调时钟及writer owner epoch，绑定source/database/release/snapshot，原子封存锚；不要把5GB复制全程误当pin区间。投影只在身份、TTL、pin区间与采样窗口全部匹配时输出 `OBSERVED_AS_OF_SNAPSHOT_INTERVAL`；延后导出不能升级为LIVE。旧报告无锚继续可导出，保留原历史字节及UNKNOWN。

**验收。** 空锚、错snapshot/source/database/boot、过期、反向时间、进程重启与owner切换均保持UNKNOWN；同boot合法TTL窄区间正例才有as-of值。复制超过12秒、取消、进程被杀与重复导出的原件一致性分别回归。没有原手机不阻断此代码/native工程验收；之后用户报告检验实际锚投影。

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `.github/workflows/r27.yml`
- `app/build.gradle`
- `app/build/generated/r967/semantic_manifest.json`
- `app/build/generated/source/r967/com/ethk3/novaonepro/ResearchSemanticsGeneratedR967.java`
- `app/lint.xml`
- `app/src/androidTest/java/com/ethk3/novaonepro/R344SignedReportPressureTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/ReportCheckSliceR344Test.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/ReportMetadataExportDeviceTest.java`
- `app/src/main/cpp/report_native_cp4.c`
- `app/src/main/java/com/ethk3/novaonepro/CompleteReportFileR927.java`
- `app/src/main/java/com/ethk3/novaonepro/MainWriterFaultProjectionR342.java`
- `app/src/main/java/com/ethk3/novaonepro/ModelEffectivenessAnalyzerR35.java`
- `app/src/main/java/com/ethk3/novaonepro/ReleaseManifestR926.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportAttachmentClosureCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportCatalogCP4.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportCheckRegistryCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportCheckSliceR344.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportDiagnosticEvidenceR64.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportExportServiceCP4.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportJobJournalCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportMetadataStreamR81.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportNativeCP4.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportPhaseBudgetR31.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportPublicationCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportReadContextCP4.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportSchemaSourceProviderR335.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportSemanticVerifierR31.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportTextCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchDashboardR924.java`
- `app/src/main/java/com/ethk3/novaonepro/RuntimeAttemptObservabilityR926.java`
- `app/src/main/java/com/ethk3/novaonepro/RuntimeHealthLedgerR36.java`
- `app/src/main/java/com/ethk3/novaonepro/RuntimeObservabilityR925.java`
- `app/src/main/java/com/ethk3/novaonepro/RuntimeObservationScopeR341.java`
- `app/src/main/java/com/ethk3/novaonepro/ServiceHeartbeatStore.java`
- `app/src/main/java/com/ethk3/novaonepro/SoftwareAuditR925.java`
- `app/src/main/java/com/ethk3/novaonepro/WriterFaultSnapshotViewR343.java`
- `app/src/test/java/com/ethk3/novaonepro/Field173WriterFaultSnapshotScopeTest.java`
- `gradle/wrapper/gradle-wrapper.properties`
- `release/field211_plan_binding.json`
- `release/r82_training_invalidation.json`
- `release/release_identity.properties`
- `release/release_manifest.json`
- `release/research_dependencies_r967.json`
- `tools/r342/ci_candidate_tests.py`
- `tools/r343/run_report_resume_probe.py`
- `tools/r344/b01_report_cases.py`
- `tools/r344/build_identity.py`
- `tools/r344/case_catalog.py`
- `tools/r344/report_interactions.py`
- `tools/r344/run_report_check_budget_probe.py`
- `tools/r344/test_acceptance_window_query.py`
- `tools/r344/test_coverage_query.py`
- `tools/r344/verify_signed_report_recovery.py`
- `verification/r36-stubs/com/ethk3/novaonepro/BuildConfig.java`


# B02 · 报告快照、全盘预算与故障原件排空

原卡：R344-009, R344-010, R344-011, R344-012, R344-013。前批：B01。当前状态：**未签收；到批后真实实现/验证**。

执行器：`tools/r344/b02_storage_cases.py`；状态：`TO_IMPLEMENT_IN_OWN_BATCH`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B02：前后批交接

**前批：B01。输入：** 已封存B00身份/报告scope基线；B01既有单writer控制/故障archive修复与编译基线。

**本批输出：** 报告job/快照精确恢复与custody回归；独立故障spool/drain、startup封存回执；逐高增长表预算/retention合同及未解原件原因。

**交接约束：** 交B03可读原件、明确pressure分类和不丢故障的控制通道；不能把存储清理完成当训练完成。

### R344-009 · 报告/保留快照占24.1GB，失败快照没有退役闭环

**状态：PARTIAL_CANDIDATE。** 旧标题 24.1GB 只作为211定位线索；220为成功输出的新诊断快照。本卡最新物理字节与job阶段以220 storage census和job清单独立复核，不能从成功导出推断所有失败workspace已退役。

**当前源码缺口：** 现有状态机、ZIP校验和保护逻辑成熟；候选分支补失败attachment preparation恢复、同一snapshot重用与workspace精确custody。仍需逐job证明替代产物覆盖请求原件，不能只按文件年龄清理。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/ReportPublicationCP12.java`：`cleanRawOwned`（当前匹配行 256,260）；`sealedDeliveryIdentity`（当前匹配行 175,199,217）；`retireOneDuplicate`（当前匹配行 143,189）。
- `app/src/main/java/com/ethk3/novaonepro/ReportJobJournalCP12.java`：`recoverOrCreateR31`（当前匹配行 247）；`checkpoint`（当前匹配行 207,614,631）。
- `app/src/main/java/com/ethk3/novaonepro/ReportExportServiceCP4.java`：`prepareAndPinReportInputs`（当前匹配行 307,630）；`validSnapshot`（当前匹配行 348,672）；`publish`（当前匹配行 282,355,357）。

**必须补齐的代码：**

1. 沿原job owner新增有界只读job census，逐项保存jobId/profile/stage/snapshotHash/activeReader/替代证明/cleanupReason。
2. 将候选恢复逻辑移入原prepareAndPinReportInputs/validSnapshot路径；只重用同hash、同profile、已验证的快照与已完成分段。
3. 在cleanRawOwned里以已读回publication/manifest及共享lease建立退役许可；FAILED_FULL_RAW没有逐原件替代证明就保留并输出恢复原因。

**候选来源与范围：** `9d0132dd9e5ec5f2f957a554dd3814b075c5b453` (B02_REPORT); `5493846105bed4ecc718f7298fc2ae0c1bb4fc94` (B02_REUSE); `f07fa6c3114a63e2df2b5f52b69fba53236e8baa` (B02_SIDECAR); `c7a2a23a979be4ae55aff2c25a1ebf316fa25d53` (B02_CUSTODY) 仅报告恢复/快照复用/原件custody切片；不代表热表治理与故障spool全部完成。

**正向验收：**

- 不同hash的5个失败job中，只有覆盖证明完整者恢复READY并清临时workspace；分享产物仍可逐成员验证。
- 取消、重启、分享占用、复用快照及空sidecar场景均不新建无必要全库副本。

**反向验收：**

- 相同版本但不同snapshot/profile不能重用；未封存或唯一原件不得退休；清理失败不能撤销已READY的发布状态。

**保留项：** 只读冻结快照、唯一原件保护、活动share锁、已发布ZIP、校验和、原失败回执；禁止按目录年龄、大小或新报告成功就删除不同hash旧快照

### R344-010 · draws已限5000，但热库大表仍持续膨胀

**状态：NO_REVIEWED_CANDIDATE。** 220 draws=5000，仍有338996条timeline事件、100626个writer窗口和大量延后/研究元数据的保留记录；这些是快照retained数量，不等于当前版本新增。

**当前源码缺口：** 5000 draw硬尾只治理一张表；需要逐owner不可变/可变版本、pin、归档ACK及重建等价证明。未发现已审查候选可替代整卡。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/DataRetentionGovernorR900.java`：`prepareArchivePageCP12`（当前匹配行 130,143）；`publishAndPruneCP12`（当前匹配行 97,190）；`reserveTailSlotWithinWriteCP12`（当前匹配行 448）。
- `app/src/main/java/com/ethk3/novaonepro/RetentionTableRegistryCP12.java`：`require`（当前匹配行 204,462,463）。
- `app/src/main/java/com/ethk3/novaonepro/DeferredEvidenceWriterR36.java`：`drain`（当前匹配行 70,121,158）。

**必须补齐的代码：**

1. 补RetentionTableRegistry每个高增长表的owner/immutable/issue/revision/pin/替代证明和预算；缺合同表不自动删除。
2. 将static 1200组合结构与每期候选引用分离前，写逐组合分数/回放等价验证；仍有活跃引用的历史行保留。
3. 延后任务仅在产物hash、基数、游标与消费ACK读回后退役payload；离线压缩复用原预检/恢复/原子替换流程。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 5000以后持续新数据，逐表new/archived/deleted/bytes及最老未清原因可复算；当前结算/训练/导出保持。

**反向验收：**

- hash不匹配、pin活跃、未完成deferred cursor、消费无ACK、可变producer未seal均禁止清理；不在实时writer执行VACUUM。

**保留项：** 待结算/训练引用、checkpoint/CAS闭包、未确认迁移备份、真实出手账本、原始失败证据

### R344-011 · 写耗时故障队列被共享故障热配额卡住，反向抑制研究

**状态：PARTIAL_CANDIDATE。** 220 source manifest含历史原件 drainAttempts=6、drainFailures=6、BLOCKED_STORAGE；主当前投影为UNKNOWN/SNAPSHOT_CLOCK_ANCHOR_UNAVAILABLE。这些历史值不能冒充220当前时窗失败率。

**当前源码缺口：** WriterHoldFaults与共享热故障配额/可变producer保护有耦合；B02_DRAIN候选提供独立原件drain。B01主线已有archive控制修复，移植时须适配而非覆盖B01。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WriterHoldFaultsR31.java`：`drainOne`（当前匹配行 221）；`drainBatchR33`（当前匹配行 218,221,223）；`deferResearch`（当前匹配行 509,519）。
- `app/src/main/java/com/ethk3/novaonepro/RuntimeFaultOriginalStoreR335.java`：`retain`（当前匹配行 94,98,100）；`publish`（当前匹配行 133,165）；`readWithColdLocator`（当前匹配行 208,210,347）。
- `app/src/main/java/com/ethk3/novaonepro/RuntimeFaultArchiveB01.java`：`step`（当前匹配行 71）。

**必须补齐的代码：**

1. 核候选独立CAS/spool原件写入与locator读回，接原RESEARCH_CONTROL单writer；原件已持久化和业务已提交分账。
2. 使可变producer按revision seal旧版，读回归档原件后生成retire permit，新occurrence写新版。
3. 从durable inflight和commit receipt恢复旧drain，pending减量仅在精确原件确认之后；B03公平槽另外签收。

**候选来源与范围：** `e19ae125a8f277119a33565a142043c1e6bfe68b` (B02_DRAIN) 此候选解决独立故障drain，不自动证明B01 archive/B03公平槽已经整合。

**正向验收：**

- 混合可变/不可变故障、已有inflight和重启后，drain推进且研究能提交新artifact。

**反向验收：**

- 原件校验失败、磁盘满、未封存mutable不能被标归档；已commit业务不重放，不以清空pending伪恢复。

**保留项：** 单writer、commit identity、原故障字节/hash、pending outbox、P0 freeze优先、未证明不可删

### R344-012 · 故障观测队列已经丢弃41次超限证据

**状态：PARTIAL_CANDIDATE。** 211的 dropped=41 不作为220现状；220原件索引11588项、已hash验证3214、待验证8374，compact包未带所有body。需要保留未知/丢失区间，不能靠索引数声称原件完整。

**当前源码缺口：** 独立drain补丁只缓解配额阻塞；durable first-write、丢失范围及业务结果隔离仍须针对真实边界验证。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WriterHoldFaultsR31.java`：`observe`（当前匹配行 32,148,153）；`recordDrop`（当前匹配行 154,171,176）；`writeInFlight`（当前匹配行 261,442）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WriterHoldLedgerR30.java`：`record`（当前匹配行 16,75,76）；`snapshot`（当前匹配行 157,171,199）。
- `app/src/main/java/com/ethk3/novaonepro/RuntimeFaultOriginalStoreR335.java`：`retain`（当前匹配行 94,98,100）。

**必须补齐的代码：**

1. 在observe进入有界内存队列前建立可恢复spool/sequence；无法持久化时记录不可恢复区间与准确loss计数。
2. 按producer/revision/hash去重原件，receipt确认后才释放队列；业务COMMITTED与诊断失败为不同字段。

**候选来源与范围：** `e19ae125a8f277119a33565a142043c1e6bfe68b` (B02_DRAIN) 候选覆盖drain，不声称已消除所有drop边界。

**正向验收：**

- 低磁盘恢复后新事件可持续封存；历史丢失区间继续显示INCOMPLETE。

**反向验收：**

- 禁止用新生成异常替代丢失原件；UNKNOWN/COMMITTED业务不能因诊断写失败重试。

**保留项：** 显式capacityLoss和不完整状态；有界内存，不为保全观测无限扩容

### R344-013 · 启动观测日志自身容量被保护规则阻塞

**状态：PARTIAL_CANDIDATE。** 220报告读取覆盖已改善为96项中95执行、RSEC-018超时；这不能证明启动journal封存及附件闭包已完全实现。旧pending引用数仅历史线索。

**当前源码缺口：** 候选B02_SEAL补closed startup token seal/rotate；尚需与report attachment pin、取消和未闭合token共同验证。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/StartupStageJournalR341.java`：`rotate`（当前匹配行 458,473）；`recoverOpenAttempts`（当前匹配行 248）；`append`（当前匹配行 135,144,164）。
- `app/src/main/java/com/ethk3/novaonepro/ReportAttachmentClosureCP12.java`：`captureStartupFailureOriginalsR342`（当前匹配行 178,340）；`appendComplete`（当前匹配行 598）。

**必须补齐的代码：**

1. 为closed token段写SHA/bytes/locator receipt，再允许原日志rotate；open token留在活跃段。
2. 保留emergency槽与loss区间；附件capture把referenced、attached、hashVerified分列。

**候选来源与范围：** `0521e11195ed3a6b4b9a2aaa58379b72b405dbb2` (B02_SEAL); `9d0132dd9e5ec5f2f957a554dd3814b075c5b453` (B02_REPORT) 仅封存/恢复相关文件切片；禁止覆盖其它批次writer逻辑。

**正向验收：**

- 反复故障与升级后能继续append，封存段有可读回附件与同hash原件。

**反向验收：**

- open token、未读回archive、hash不符、附件缺失不能当已附；日志失败不能倒退已完成业务。

**保留项：** startup token BEGIN/END配对、原异常hash、未闭合token、用户取消语义

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `app/src/androidTest/java/com/ethk3/novaonepro/R343RuntimeRepairInstrumentedTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/R343WriterRuntimeInstrumentedTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/R344B02StorageNativeTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/ReportSnapshotRecoveryR344Test.java`
- `app/src/main/java/com/ethk3/novaonepro/DataRetentionGovernorR900.java`
- `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java`
- `app/src/main/java/com/ethk3/novaonepro/DeferredEvidenceWriterR36.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportAttachmentClosureCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportBudgetSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportCleanupR31.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportExportServiceCP4.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportJobJournalCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportPublicationCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/RetentionArchiveProtocolCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/RetentionRevisionSchemaCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/RetentionTableRegistryCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/RuntimeFaultArchiveB01.java`
- `app/src/main/java/com/ethk3/novaonepro/RuntimeFaultOriginalStoreR335.java`
- `app/src/main/java/com/ethk3/novaonepro/StartupStageJournalR341.java`
- `app/src/main/java/com/ethk3/novaonepro/StorageMaintenanceServiceR82.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchWriteQueueR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WriterHoldFaultsR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WriterHoldLedgerR30.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B02StorageContractTest.java`
- `tools/r344/b02_storage_cases.py`


# B03 · 修prepared重试和研究公平调度

原卡：R344-014, R344-015, R344-016, R344-017。前批：B02。当前状态：**未签收；到批后真实实现/验证**。

执行器：`tools/r344/b03_scheduler_cases.py`；状态：`TO_IMPLEMENT_IN_OWN_BATCH`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B03：前后批交接

**前批：B02。输入：** B02安全可恢复spool与pressure事实；原ImmutableBatch/commit receipt/fence合同。

**本批输出：** 类型化prepared fair ticket API；窄backlog重试分类；同owner task→artifact漏斗及准入测试。

**交接约束：** 交B04真正可达的有界writer服务；B05–B09只消费此API，不另造writer。

### R344-014 · 研究启动经历约53.7秒和5次尝试才就绪

**状态：PARTIAL_CANDIDATE。** 旧53.7秒/5次不沿用为本次220读数；本次researchScheduler保留研究owner状态与writer等待痕迹，但启动当前时窗需B00/B01新锚点复核。

**当前源码缺口：** 已有分阶段schema/retention检查点应保留。B03_FAIR可修prepared迁移/数据服务可达性，不等价于所有启动重做原因均解决。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeCoordinatorR26.java`：`prepareStartupSchemaR34`（当前匹配行 577,669）；`publishStartupR342`（当前匹配行 534,789,806）；`prepareStartupCheckpointR31`（当前匹配行 422,582）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RetentionMigrationR34.java`：`step`（当前匹配行 162,163,304）；`advance`（当前匹配行 113,191,236）。
- `app/src/main/java/com/ethk3/novaonepro/WriteBudgetR341.java`：`due`（当前匹配行 134,148）；`hasPreparedTurn`（当前匹配行 147,152）。

**必须补齐的代码：**

1. 逐阶段读取已提交schema/retention receipt，依赖revision未变时从checkpoint继续并有界退避。
2. DDL计划/大数据编码在事务外，原短事务只提交一个已准备单元；startup ready与research ready分别记录。

**候选来源与范围：** `05fa7558c9b9d8c44845c19b37770dafc1aaada5` (B03_FAIR) 公平服务是部分依赖，不是完整冷启性能补丁。

**正向验收：**

- 冷启、覆盖安装、任意单元提交后死亡只提交一次，记录准备/排队/SQL各阶段耗时。

**反向验收：**

- 依赖变更、旧fence、取消不可借cache跳过核验；不能为快启绕过原schema合同。

**保留项：** 域迁移事务、DDL逐单元收据、重入fence、已完成阶段复用、关键主链先就绪

### R344-015 · writer backlog生产/消费category错配破坏prepared重试

**状态：CANDIDATE_NOT_INTEGRATED。** 220 scheduler保留R343_ROLLING_CLEANUP以RESOURCE_QUEUE/ADMISSION/ROLLED_BACK返回的例子；历史状态updatedAt须保留，不把它当当前唯一根因。

**当前源码缺口：** writerBusy对backlog错误category兼容不足，prepared等待可能错走失败；必须限定精确cause+phase+outcome，不能将所有RESOURCE_QUEUE判为可重试。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchWriteQueueR27.java`：`writerBusy`（当前匹配行 203,241）；`submitAttemptR31`（当前匹配行 149,159,180）。
- `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java`：`WriteRejectedR31`（当前匹配行 146,150,945）。

**必须补齐的代码：**

1. 移植B03候选writerBusy窄分类：兼容旧DEPENDENCY与新RESOURCE_QUEUE，且仅确切backlog、ADMISSION、ROLLED_BACK。
2. 保留原ImmutableBatch及input/payload/commitKey/cursor，UNKNOWN走receipt resolution，COMMITTED不重试。

**候选来源与范围：** `05fa7558c9b9d8c44845c19b37770dafc1aaada5` (B03_FAIR); `cc0ef1ec4cca300cf70507670b95cea08f881dd7` (B03_TEST) 分类与prepared retry测试须从该提交逐方法取出，不整体merge。

**正向验收：**

- 原生SQLite先拒绝一次后同prepared提交一次；payloadHash/commitKey/输入与游标唯一推进可核。

**反向验收：**

- 错cause、错phase、UNKNOWN/COMMITTED、普通RESOURCE_QUEUE不进入无条件重试；旧fence仍拒绝。

**保留项：** UNKNOWN/COMMITTED不得自动重试；同batch/identity/cursor保持；完整JDBC/设备仍待验

### R344-016 · 队列前置broad pressure可挡住已有公平dataset服务

**状态：CANDIDATE_NOT_INTEGRATED。** 220 replayKnowledge.datasetHash=null、status=UNAVAILABLE_REPLAY_KNOWLEDGE；current-source研究消费=0。报告表明下游没有闭合，不能仅凭这个结果唯一归因公平槽。

**当前源码缺口：** 当前prepared dataset票据在submitAttempt内回调才登记，外层broad-pressure gate可先挡住；只标最终REPLAY_DATASET遗漏PAGE/RESET/RECOVERY等准备阶段。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchWriteQueueR27.java`：`submit`（当前匹配行 9,19,26）；`submitAttemptR31`（当前匹配行 149,159,180）。
- `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java`：`prepareReplayDatasetR341`（当前匹配行 200）；`WriteContext`（当前匹配行 31,40,43）。
- `app/src/main/java/com/ethk3/novaonepro/WriteBudgetR341.java`：`prepared`（当前匹配行 94,95,96）；`due`（当前匹配行 134,148）；`release`（当前匹配行 20,67,93）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java`：`recover`（当前匹配行 30,71,73）。

**必须补齐的代码：**

1. 新增typed ReplayDatasetPhaseR344：PAGE/SOURCE_RESET/RECOVERY/REUSED_PIN_RETIREMENT/SHORT_INPUT_RETIREMENT/PUBLICATION，绑定owner/fence/input/payload/commitKey。
2. 真实ImmutableBatch准备完成后、外层等待前申请ReplayDatasetTurnR344；队列和coordinator使用同票据due裁决。
3. 保留freeze waiter与active settlement真实优先级、deadline与fence；取消/实际worker退出关闭票据，new head不重置已ready年龄。

**候选来源与范围：** `05fa7558c9b9d8c44845c19b37770dafc1aaada5` (B03_FAIR) 至少DatabaseCoordinator/WriteBudget/ResearchWriteQueue/Runtime四处API联动；不要孤立贴一个bypass。

**正向验收：**

- 持续broad pressure而无真实freeze/settlement时，ready小事务得到服务并实际提交artifact；freeze插入时先让其通过。

**反向验收：**

- 旧owner/fence、错input/payload/阶段、未prepare的op字符串、源修正和取消不能绕过准入；真实持续饱和报告SATURATED。

**保留项：** 保留active settlement/freeze优先、单writer、deadline、fence；不按op字符串随意放行

### R344-017 · 大量task receipt没有绑定artifact，RUNNING不能视为算法推进

**状态：NO_REVIEWED_CANDIDATE。** 220 runtimeTasks=64、taskProgressRows=4097，而development receipt/checkpoint均0、current-source consume=0；这些计数同样不能相互替代，RUNNING/attempt不等于模型产物。 本次完整v57任务表14398行，其中MAINTENANCE14347、POST_TRAIN44、TRAIN_CANDIDATE7；14369个COMPLETED主要是维护/旧POST，绝不能统称14369次算法训练完成。

**当前源码缺口：** 现有任务和artifact入口存在，但没有逐owner/source/输入闭合漏斗的充分报告证据；不能靠任务名称或hasArtifact布尔汇总宣布算法完成。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java`：`record`（当前匹配行 22,237,246）；`observeAttemptR31`（当前匹配行 320,523）；`recordResourceUse`（当前匹配行 316,492）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeCoordinatorR26.java`：`recordOwnedArtifactR30`（当前匹配行 70）；`currentClaimR30`（当前匹配行 69）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStoreR30R1.java`：`paired`（当前匹配行 62,80,83）。

**必须补齐的代码：**

1. 在真实afterOwnedArtifact/recordOwnedArtifactR30处存taskId/ownerEpoch/fence/inputSnapshot/commitKey/artifactHash/consumer receipt关联，幂等键绑定真实提交。
2. 报告分别输出attempt/claim/prepared/admitted/artifactCommitted/consumed，WAIT/NO_NEW_EVENT/control心跳独立类别；同源、同owner窗口过滤后再计算。
3. hasArtifact必须join真实产物hash/receipt而不是cursor、status或非空元数据；缺原件为UNKNOWN。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 100次等待仍artifactWork=0；一次真实artifact提交只增1；另owner历史故障不归为本owner原因。

**反向验收：**

- 孤立task receipt、占位hash、控制写、重复readback和跨source artifact不能充数。

**保留项：** 保留原计数口径；不得回填历史artifact；历史异fence故障不当本次唯一原因

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `app/src/androidTest/java/com/ethk3/novaonepro/R344B03SchedulerNativeTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R335PreparedWriterRetryTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344PreparedDatasetTest.java`
- `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java`
- `app/src/main/java/com/ethk3/novaonepro/SchemaDomainCoordinatorR926.java`
- `app/src/main/java/com/ethk3/novaonepro/WriteBudgetR341.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStoreR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchWriteQueueR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RetentionMigrationR34.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeCoordinatorR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B03SchedulerContractTest.java`
- `app/src/test/java/com/ethk3/novaonepro/strategyv2/R31PreparedWriteContractTest.java`
- `tools/r344/b03_scheduler_cases.py`


# B04 · 修抓取、赛前计算、精确结算与后台连续性

原卡：R344-018, R344-019, R344-020, R344-021, R344-022, R344-023, R344-024。前批：B03。当前状态：**未签收；到批后真实实现/验证**。

执行器：`tools/r344/b04_realtime_cases.py`；状态：`TO_IMPLEMENT_IN_OWN_BATCH`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B04：前后批交接

**前批：B03。输入：** B03公平票据与freeze/settlement优先级；B00/B01同source/boot/window时钟。

**本批输出：** 实时fetch/freeze/结算与deferred债务分类/恢复；有源身份的5000滚动缓存；后台owner与稳定性scope工程证据。

**交接约束：** 交B05合法canonical/PIT输入，交后续真实COMPLETED来源；自然长期时窗由用户APK报告后续核验。

### R344-018 · 1秒抓取目标未实现，调度和入库阶段均有长尾

**状态：NO_REVIEWED_CANDIDATE。** 本次快照保留draws5000与cp12_draw_tail_eviction推进；旧1秒长尾分布须以新报告同scope时钟原件复算，不能据旧211指标断言220具体P95。

**当前源码缺口：** 当前有成熟抓取/入库owner，未发现B04分支完整实现本卡的独立候选。真实fetch→validate→short ingest的隔离与每阶段时钟需在现路径补齐。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java`：`onStartCommand`（当前匹配行 1855,1859,1966）。
- `app/src/main/java/com/ethk3/novaonepro/FetchLedgerR925.java`：`begin`（当前匹配行 100,198）；`observeStageR31`（当前匹配行 51,188,468）；`observeDrawCommitReturnR341`（当前匹配行 472,475）；`canonicalDrawWithinR82`（当前匹配行 542）。
- `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java`：`write`（当前匹配行 26,32,47）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/IssueTimelineR30.java`：`record`（当前匹配行 188,190,192）。

**必须补齐的代码：**

1. 为每个计划槽绑定boot/process/source与scheduled/wake/network/validated/committed单调时钟；把历史补录与实时目标队列分开。
2. 网络解码、校验、hash和重计算放writer外，P0只做必要原子ingest并发布原事件；真实429/断网记录外部限制。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 正常网络完整机会窗口中分别给调度延迟与端到端落库分布，缺期都有原因；历史补课不挤占下一合法冻结。

**反向验收：**

- 断网恢复不可补造已开奖期赛前预测；不能抬deadline或删慢样本获得1秒达标。

**保留项：** 防重入、网络退避、开奖验证、同issue幂等、服务器约束

### R344-019 · 赛前冻结大量缺失且推理长尾

**状态：NO_REVIEWED_CANDIDATE。** 220 r952_candidate_predraw保留50行，modern CAL=0；这既不证明未来所有机会都有predraw，也不代表整个推理链不存在。

**当前源码缺口：** 已有single-flight/freeze/延后证据架构应保留；实时调用中的搜索、稳定性回放与模型训练边界仍需按stage测定和移出。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/AnalysisSingleFlightR36.java`：`request`（当前匹配行 6,41,42）。
- `app/src/main/java/com/ethk3/novaonepro/RuntimeResourceAuditR927.java`：`begin`（当前匹配行 37,101,112）；`finish`（当前匹配行 31,61,75）；`stageBegin`（当前匹配行 109,156）；`stageEnd`（当前匹配行 115,156）。
- `app/src/main/java/com/ethk3/novaonepro/DeferredEvidenceWriterR36.java`：`drain`（当前匹配行 70,121,158）。
- `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java`：`onStartCommand`（当前匹配行 1855,1859,1966）。

**必须补齐的代码：**

1. 在ACTION_BUILD_FUNNEL_META_RANK/ACTION_STABILITY实际调用点记录stage开闭与deadline；明确冻结模型read-only和有界feature加载。
2. 重搜索与训练由原后台owner准备已验证bundle，实时路径只选当前合法bundle；无合法model输出NO_VALID_MODEL，fallback须原先注册验证。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 可预测机会/请求/成功冻结分别计分母；冻结hash与目标issue/时钟及后来结算一致。

**反向验收：**

- 开奖后生成的预测不能补入predraw；过期模型、错目标、未验fallback不进入正式链。

**保留项：** PIT、deadline、single flight、冻结与结算hash域、唯一正式意向；已有3次canonical成功及其不可变原件；正确的无赛前终态排除语义

### R344-020 · 后台权限具备，业务连续性和长期运行仍未验收

**状态：EVIDENCE_AND_OWNER_WIRING_REQUIRED。** 220有保留research tick状态与continuity PERIOD_PENDING/REVIEW_ONLY，心跳或权限记录不证明结算/训练/研究连续闭环。

**当前源码缺口：** 成熟Service owner保留。仍须把健康恢复判据关联实际artifact watermark；Activity不能成为必需生产触发器，也不能另启owner。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java`：`onStartCommand`（当前匹配行 1855,1859,1966）。
- `app/src/main/java/com/ethk3/novaonepro/ServiceHeartbeatStore.java`：`record`（当前匹配行 53,724,727）。
- `app/src/main/java/com/ethk3/novaonepro/RuntimeObservationScopeR341.java`：`capture`（当前匹配行 55,57,60）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeCoordinatorR26.java`：`reconcileResearchHealthR31`（当前匹配行 320,834）；`wake`（当前匹配行 74,190,368）。

**必须补齐的代码：**

1. 同boot/release/source/database/owner记录heartbeat与业务水位，恢复控制请求必须读回真实claim/cursor/artifact进展。
2. Activity只订阅原owner投影；Service轮转与有界重试保持后台可达；具体缺输入/资源状态不能无条件重启。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 施工方用模拟器/CI完成owner断开重连、进程死亡与续跑工程测试；签名APK交用户，24h/72h后台真实报告单列现场层。

**反向验收：**

- 权限已给、心跳增加、界面打开后才推进均不能签业务连续性；无真机不阻止施工方完成工程批次。

**保留项：** 单owner租约、前台服务用户开关、重启fence、任务持久化、系统不可保证force-stop自动恢复的真实边界

### R344-021 · 崩溃与退出历史跨版本混合，当前稳定性缺长期证据

**状态：EVIDENCE_AND_SCOPE_CODE_REQUIRED。** 新220报告实际成功导出且96检查95执行，不沿用211大范围READ_ERROR。跨source/process历史crash不能归入当前版本稳定性分子。

**当前源码缺口：** 报告恢复候选可复用，但本卡主要缺当前source/process/window的稳定性原件分型与长期观察；未取得原件不能宣称零崩溃。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/ReportExportServiceCP4.java`：`publish`（当前匹配行 282,355,357）；`prepareAndPinReportInputs`（当前匹配行 307,630）。
- `app/src/main/java/com/ethk3/novaonepro/ReportJobJournalCP12.java`：`recoverOrCreateR31`（当前匹配行 247）。
- `app/src/main/java/com/ethk3/novaonepro/RuntimeResourceAuditR927.java`：`begin`（当前匹配行 37,101,112）；`finish`（当前匹配行 31,61,75）；`stageBegin`（当前匹配行 109,156）；`stageEnd`（当前匹配行 115,156）。
- `app/src/main/java/com/ethk3/novaonepro/ServiceHeartbeatStore.java`：`record`（当前匹配行 53,724,727）。

**必须补齐的代码：**

1. 在原crash/exit与native重阶段记录release/source/process/window/boot及原failure locator；报告历史累计与当前窗口分列。
2. heavy native阶段顺序关闭上一个连接，恢复复用已验snapshot和段；同job失败继续原状态机。

**候选来源与范围：** `9d0132dd9e5ec5f2f957a554dd3814b075c5b453` (B02_REPORT); `5493846105bed4ecc718f7298fc2ae0c1bb4fc94` (B02_REUSE) B02报告补丁仅为前批输入，本批不重新修改报告owner的他批方法。

**正向验收：**

- CI/模拟器大库导出并行研究、杀diagnostics恢复可完成工程证据；用户后续报告记录同版本长期RSS/PSS/native/heap及crash scope。

**反向验收：**

- 不能拿历史异常当当前故障率，也不能把缺观测当零；旧失败原件不可覆盖。

**保留项：** 按boot/release/process分类原异常；流式报告与有界observer线程池；已有低内存退出记录

### R344-022 · 写锁指标与历史硬超限范围混用，需分别治理

**状态：NO_REVIEWED_CANDIDATE。** 220 retained writerHardViolations=38882、writerWindows=100626；不等于220当前窗口38882次。source manifest当前投影缺snapshot clock anchor时必须UNKNOWN。

**当前源码缺口：** 保留历史账本。当前scope投影和长事务治理是两项不同改动，需复用B00/B01已经统一的锚点，不新建互相矛盾的时钟。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MetricEvaluatorR29.java`：`evaluate`（当前匹配行 23,39,48）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportSnapshotR30.java`：`capture`（当前匹配行 53,54,55）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WriterHoldLedgerR30.java`：`snapshot`（当前匹配行 157,171,199）；`holdP`（当前匹配行 61,211,212）；`waitP`（当前匹配行 62,215,222）。
- `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java`：`write`（当前匹配行 26,32,47）。

**必须补齐的代码：**

1. 在MetricEvaluator/ReportSnapshot按source/process/boot/window锚点读取hold与wait分别输出分母/未知原因。
2. 针对两个fetch写operation拆出编码、排序、hash和统计到事务外；原业务原子性及writer receipt不改。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 同scope原件可复算hold/wait P95；已commit诊断失败不重执行业务。

**反向验收：**

- 不删历史、不改阈值、不混wait与hold、不在缺锚点时生成当前通过率。

**保留项：** 原始直方图、failure与commitOutcome区分、真实超限不能抹零

### R344-023 · 精确结算待办与延后证据债未闭环

**状态：PARTIAL_CANDIDATE。** 220精确结算任务全表12013条：COMPLETED3573、NO_PREDRAW_CANONICAL_TERMINAL8223、PENDING216、RETRY_WAIT1，非终态217。此为本次快照retained全表，不是当前source新增。既有R952冻结50/反馈48保留，不能替代217项精确义务分类。

**当前源码缺口：** 现source的drainReadyPredraw把draw读取null与真正无效draw混合会终止可恢复义务；supervisor原七相位缺独立LIVE_RETRY来源分类。候选B04_SETTLE补分类与保留。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/SettlementCoordinatorR815.java`：`drainReadyPredraw`（当前匹配行 215）。
- `app/src/main/java/com/ethk3/novaonepro/SettlementTaskStoreR36.java`：`classifyUnresolvedLiveRetries`（需施工时核实/拟增入口，不将不存在的方法当已有）。
- `app/src/main/java/com/ethk3/novaonepro/SettlementRecoverySupervisorR906.java`：`pulse`（当前匹配行 22）。
- `app/src/main/java/com/ethk3/novaonepro/DeferredEvidenceWriterR36.java`：`drain`（当前匹配行 70,121,158）。

**必须补齐的代码：**

1. 将draw缺原件分支保留为待恢复，不伪终态；真正invalid draw另走原终态合同。
2. 在原supervisor低实时压力槽增加有界LIVE_RETRY分类：join canonical confirmed及drawHash/原shadow，缺来源标R344_DRAW_SOURCE_MISSING，缺冻结原件标R344_WAIT_FROZEN_ORIGINAL。
3. 持有真实原predraw/归档hash者交原SettlementEngine；deferred继续原租约、游标、100/1200基数与hash完成校验，ACK读回后才能归档payload。

**候选来源与范围：** `d048f1d7a042edb44cdd1b005a85fe687523e9c7` (B04_SETTLE) 三文件最小结算分类候选，未覆盖所有deferred容量/公平/性能问题。

**正向验收：**

- 缺原件→恢复精确draw与predraw→同owner结算；进程死亡/lease过期续原cursor，目标不双结算。

**反向验收：**

- 无原赛前证据不得生成预测冒充恢复；真实REAL义务不能因缺draw归NO_PREDRAW；活跃owner不能被抢占或重置。

**保留项：** SettlementEngine核心结算与研究/延后证据侧车隔离；MODEL_INVOCATIONS=0；正式结算唯一owner及draw_hash/lease_generation/process_boot_id栅栏；真实NO_PREDRAW终态不计预测胜负；原COMPLETED与历史7457无赛前终态不可批量重置；DeferredEvidenceWriter原snapshot/hash、100 number/1200 action基数、cursor、唯一leaseOwner、幂等事务和结果读回

### R344-024 · 5000行滚动live cache前缀条件导致重复rebuild风险

**状态：CANDIDATE_NOT_INTEGRATED。** 220 draws保持5000且tail eviction有推进；故可触发5000→5000重叠复用场景，但其具体性能收益仍需同输入对照。

**当前源码缺口：** 当前缓存前缀语义在固定5000滚动头淘汰时可能重复重建；候选B04_CACHE增加sourceRevision/sourceSchema绑定，不可仅按head复用。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java`：`liveCacheWithPlaceholder`（当前匹配行 686）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FeatureCacheR27.java`：`require`（当前匹配行 55,106）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java`：`freeze`（当前匹配行 12,34,50）。

**必须补齐的代码：**

1. 按candidate diff把liveCacheWithPlaceholder调用补sourceRevision/sourceSchema，重叠部分按issue/hash映射，状态依赖已淘汰前缀时继续全量重建。
2. 加入rebuild count/cost与缓存身份诊断，输入同head纠正必须invalidate。

**候选来源与范围：** `54b14c12e7c54604fd55d7f638cb3aee8118f19f` (B04_CACHE) 只缓存身份与重叠复用，不宣称解决全部1秒长尾。

**正向验收：**

- 4999→5000、5000→5000与完整重建逐feature/probability相等，峰值内存受预算约束。

**反向验收：**

- 源修订、ABI、晚补录、旧行纠正、状态依赖前缀不允许命中错误缓存。

**保留项：** 需逐特征/概率回归一致，源纠正必invalidate；当前未证实其造成某次延迟

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `app/src/androidTest/java/com/ethk3/novaonepro/DrawDependencyAndroidCP12Test.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344LiveCacheInstrumentedTest.java`
- `app/src/main/java/com/ethk3/novaonepro/AnalysisSingleFlightR36.java`
- `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java`
- `app/src/main/java/com/ethk3/novaonepro/BackgroundRuntimeCapabilityR811.java`
- `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java`
- `app/src/main/java/com/ethk3/novaonepro/DeferredEvidenceSnapshotR36.java`
- `app/src/main/java/com/ethk3/novaonepro/DeferredEvidenceWriterR36.java`
- `app/src/main/java/com/ethk3/novaonepro/FetchLedgerR925.java`
- `app/src/main/java/com/ethk3/novaonepro/OosAfterDrawWriterR36.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportExportServiceCP4.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportJobJournalCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/RuntimeObservationScopeR341.java`
- `app/src/main/java/com/ethk3/novaonepro/RuntimeResourceAuditR927.java`
- `app/src/main/java/com/ethk3/novaonepro/ServiceHeartbeatStore.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementCoordinatorR815.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementRecoverySupervisorR906.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementTaskStoreR36.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FeatureCacheR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/IssueTimelineR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MetricEvaluatorR29.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportSnapshotR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeCoordinatorR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WriterHoldLedgerR30.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B04RealtimeContractTest.java`
- `tools/r344/b04_realtime_cases.py`


# B05 · 恢复固定回放输入、旧模型原件与长期摘要

原卡：R344-025, R344-026, R344-027, R344-028, R344-029。前批：B04。当前状态：**未签收；到批后真实实现/验证**。

执行器：`tools/r344/b05_checkpoint_cases.py`；状态：`TO_IMPLEMENT_IN_OWN_BATCH`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B05：前后批交接

**前批：B04。输入：** 合法canonical/history来源及源修订；B03可达metadata事务；旧root/pin/ABI原件清单。

**本批输出：** typed pin加载/精确投影复用/evoCache恢复；逐root不可恢复与可用范围；独立新基础训练合法输入及真实连续epoch。

**交接约束：** 交B06可独立训练的新identity/输入，不以全部旧556缺件恢复为全局门。

### R344-025 · checkpoint引用缺556个对象，不能验证恢复闭包

**状态：NO_COMPLETE_RECOVERY_CANDIDATE。** 220 source manifest重新实测root658、observed678、verified103、missing556、byteVerificationNotRun19、unknownChildSets575；rawBodiesIncluded=false。556本次确实再次观察到，并非复制211。

**当前源码缺口：** 缺原件不能由代码凭空还原；既有分页audit与恢复入口需按root闭包推进。旧root恢复条件不能全局阻断不依赖它的新基础训练。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/CheckpointReportAuditR32.java`：`audit`（当前匹配行 141）。
- `app/src/main/java/com/ethk3/novaonepro/CheckpointAuditContinuationR343.java`：`open`（当前匹配行 26,41,50）；`finish`（当前匹配行 79,164）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CheckpointRecoveryR335.java`：`step`（当前匹配行 98）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CheckpointArtifactsR26.java`：`resolve`（当前匹配行 85,87,89）。

**必须补齐的代码：**

1. 逐hash/root/owner登记精确来源与LOCATOR，只有原字节hash正确才RECOVERED_VERIFIED；缺失/损坏/未验分型保留。
2. 继续rootSetHash+snapshotHash分页审计，当前字节再次核验；同模型续训/使用/退休必须自身closure完整。
3. 独立新基础图以新输入/协议/身份从零训练，不复用旧权重/样本/质量/证书，且不要求556全部恢复。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 可恢复旧root重启与连续训练一致；所有旧root缺失时，独立合法新history基础TRAIN仍可完成。

**反向验收：**

- 用新训练产物冒充旧hash、删失根、借历史验证替当前bytes、绕过旧root恢复证明均拒绝。

**保留项：** 原checkpoint元数据、原state/model/optimizer/seed/source身份、未验证对象保护、GC禁止

### R344-026 · R27固定输入未进入进化cache，导致多消费者等待

**状态：PARTIAL_CANDIDATE。** 220 replayKnowledge.datasetHash=null/UNAVAILABLE_REPLAY_KNOWLEDGE，generations=0、policyObjects=0；旧evolutionAttempts50不代表已跑完新一代。

**当前源码缺口：** 固定pin恢复、metadata投影和evoCache发布的真实断点必须分型；候选B05_PIN能显式结果与验证复用，但还要证明原generation流程能取得输入。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java`：`recover`（当前匹配行 30,71,73）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchInputPinR30R1.java`：`loadCurrent`（当前匹配行 41）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java`：`bind`（当前匹配行 71,131,134）；`stepDataset`（当前匹配行 182,195）。

**必须补齐的代码：**

1. 按expectedPin读原analysis_run/pin/revision/metadata，记录typed结果并恢复evoCache同identity。
2. 只在原generation边界换新输入，旧cursor/RNG/exposure保持；原pin缺失只阻原run，不全局锁现代基础图。

**候选来源与范围：** `181027e6e8ca1a5f5ccb764fae45949201c02425` (B05_PIN) 类型化pin与投影复用可取，generation实际闭合仍要验。

**正向验收：**

- 原pin完好且热尾删除仍能恢复同dataset；metadata已提交死亡后复用；首个真实generation有policy/replay/lineage/snapshot。

**反向验收：**

- 坏pin、源修正、旧fence、缺metadata不能假READY；不能清RNG/cursor换输入续旧身份。

**保留项：** 不得清cursor/原pin/RNG/exposure ledger；冷启动逐字段比对并绑定真实artifact

### R344-027 · pin load原因被null合并，已存在投影仍重复写入

**状态：CANDIDATE_NOT_INTEGRATED。** 220 replayKnowledge无可用dataset；报告不能区分缺pin与投影缺失的全部原因，正是需要typed outcome原件的场景。

**当前源码缺口：** null把可识别pin状态合并；已存在projection仍可能重复写。候选在兼容loadCurrent下提供typed result并仅精确重复时跳过写。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchInputPinR30R1.java`：`loadCurrent`（当前匹配行 41）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java`：`recover`（当前匹配行 30,71,73）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReplayKnowledgeStoreR31.java`：`isPublished`（当前匹配行 31）。

**必须补齐的代码：**

1. 保留原loadCurrent API，新增只覆盖可识别缺因的typed outcome；取消/fatal/schema/integrity沿原传播。
2. Runtime恢复快路必须payload/mode/sourceCommit/worktree/recordedAt全部相等，并在requireFence、pin.require、isPublished复验后才复用。

**候选来源与范围：** `181027e6e8ca1a5f5ccb764fae45949201c02425` (B05_PIN) 只接精确结果类型和复用条件，不改旧角色/分割/hash合同。

**正向验收：**

- 同identity重复恢复不再写纯重复metadata；缺projection走原短事务并读回。

**反向验收：**

- 不同mode/source/worktree/recordedAt、旧fence、源修订、坏原件不得快路；错误不可转成静默null。

**保留项：** 旧sourceCommit或mode不得命中；缺投影仍原有小事务；无原件绝不补造

### R344-028 · 50个旧ABI候选停训且冷重生未产出

**状态：NO_COMPLETE_RECOVERY_CANDIDATE。** 220 retained r26_candidate=50，generations0，modern candidate6、development receipt0；不能说没有候选对象，也不能说候选已经训练成可用策略。

**当前源码缺口：** 旧ABI候选需原state验证后才可谱系冷重生；缺旧state时应保留parent hold。现代独立基础工厂已有，需独立可达而非新增空壳工厂。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ColdRebirthR34.java`：`prepare`（当前匹配行 102,122,232）；`step`（当前匹配行 208）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WarmCandidateR26.java`：`step`（当前匹配行 169）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FamilyRegistryR26.java`：`bindLegacyTeacher`（当前匹配行 10）。
- `app/src/main/java/com/ethk3/novaonepro/r952/ModernFamilyFactoryCP12.java`：`maintain`（当前匹配行 165）；`prepare`（当前匹配行 34,183,241）；`register`（当前匹配行 43,49,58）。

**必须补齐的代码：**

1. 保留ColdRebirth的旧state/hash/cursor证明与唯一映射；只为可验证parent建立一个目标ABI冷孩子。
2. 无旧parent依赖的ModernFamilyFactory→Director新身份注册/TRAIN接B06；旧缺件只锁该parent，F23/bound教师分支保留等待。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 完整parent只产生一个新ABI孩子，原权重/资格不继承；全部旧parent缺件时独立基础数据家族仍推进。

**反向验收：**

- 错hash、缺state、无教师不能伪冷重生；新独立图不能挂旧parent成功receipt。

**保留项：** 保留旧权重/ABI/状态/hash；新孩子计数0；F23原教师不在则保持hold

### R344-029 · 长期摘要因真实期号gap变INVALID_SOURCE

**状态：NO_REVIEWED_CANDIDATE。** 220 scheduler bound position保持WAIT_BOUND_FROZEN_PARENTS且r80 owner未到；不能把这全归同一个历史gap。真实连续历史缺口和bound教师缺失应分别列原因。

**当前源码缺口：** 已有epoch/source token/64行分页合同。需从精确canonical历史确认gap后修真实来源或建立新连续epoch，不得改期号凑长窗。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/r952/LongScaleSummaryR80.java`：`contiguousSuffixStart`（当前匹配行 129）；`prepare`（当前匹配行 22,34,118）。
- `app/src/main/java/com/ethk3/novaonepro/r952/HistoryContinuityR341.java`：`contiguous`（当前匹配行 26,31）。
- `app/src/main/java/com/ethk3/novaonepro/r952/LongScaleCountsR80.java`：`append`（当前匹配行 13,43）；`checkpoint`（当前匹配行 30,32,41）；`restore`（当前匹配行 48,50,53）。

**必须补齐的代码：**

1. 按实际sourceRevision/historyGeneration与canonical token定位gap；能取回原件则追加真实到达记录。
2. 由contiguousSuffixStart建立新epoch并保留旧epoch时钟、journal与snapshot；不足1440/10080/43200保持不足，短窗基础家族继续。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 晚到补录只改变新epoch可知时间，prepare/commit一致token才提交。

**反向验收：**

- 填0、改issue、跨gap跳样本、回写known_at或重写旧snapshot均拒绝。

**保留项：** 不得填零/回写可知时间/跳样本冒充连续长窗；旧epoch原件保留

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `app/src/androidTest/java/com/ethk3/novaonepro/R344B05CheckpointNativeTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R343TypedRuleDonorAndroidTest.java`
- `app/src/main/java/com/ethk3/novaonepro/CheckpointAuditContinuationR343.java`
- `app/src/main/java/com/ethk3/novaonepro/CheckpointReportAuditR32.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/HistoryContinuityR341.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/LongScaleCountsR80.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/LongScaleSummaryR80.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ModernFamilyFactoryCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CheckpointArtifactsR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CheckpointRecoveryR335.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ColdRebirthR34.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FamilyRegistryR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReplayDatasetR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReplayKnowledgeStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchInputPinR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WarmCandidateR26.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B05CheckpointContractTest.java`
- `tools/r344/b05_checkpoint_cases.py`


# B06 · 恢复现代TRAIN与真实历史快训

原卡：R344-030, R344-031。前批：B05。当前状态：**未签收；到批后真实实现/验证**。

执行器：`tools/r344/b06_training_cases.py`；状态：`TO_IMPLEMENT_IN_OWN_BATCH`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B06：前后批交接

**前批：B05。输入：** 独立合法development输入/协议/AST；B03 writer/fence服务；恢复原件与精确RULE元组。

**本批输出：** 六kernel实算checkpoint及development receipt/model；第五精确误终止TRAIN唯一successor；数值计算预留提交预算API及重启回归。

**交接约束：** 交B07可恢复dev model/checkpoint与统一compute deadline helper；原件不足只锁对应对象。

### R344-030 · 第五条现代TRAIN误终止不在现有恢复白名单

**状态：ALREADY_IMPLEMENTED_ALLOWLIST_REQUIRES_RUNTIME_EVIDENCE。** 220 research_training_recovery_r343=2、protocol5、development receipt0；不能用恢复receipt计数当五个TRAIN全恢复且完成。 完整TRAIN_CANDIDATE仅7条：5条原FAILED_TERMINAL保留，2条恢复successor均PENDING、attempt_count=0、cursor空；后两条并未开始新的数值训练。

**当前源码缺口：** 当前0913044的KNOWN已含第五个RULE精确五元组（task678d059…/candidate CP12-FAMILY-ebfcc…），此修复应保留，禁止重复套ST06。剩余是原输入文件可读、唯一successor/receipt与真实训练接续证据，而不是仍缺白名单代码。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/r952/TrainingRecoveryR343.java`：`KNOWN`（当前匹配行 21,43,58）；`known`（当前匹配行 40,65,82）；`drainOne`（当前匹配行 55）；`verifyAndResume`（当前匹配行 73,116）；`commit`（当前匹配行 20,149,157）。

**必须补齐的代码：**

1. 保留已存在第五RULE确切task/candidate/protocol/input/action五元组及原state/reason验证，核其原件与调度可达；不再重复增加条目，FAILED_TERMINAL旧任务永不改写。
2. 由原owner按原文件bytes/hash/AST/manifest/split证据创建唯一successor并记录恢复receipt，重复调用幂等。

**候选来源与范围：** `5df06bdad80a79fa8bed58e6b9bdf01fac701522` (B06_KERNEL_TEST) 当前目标精确白名单代码已存在；此提交只取相关正反测试。仍不能用测试存在代替运行恢复与真实TRAIN完成。

**正向验收：**

- 精确RULE元组成功恢复到唯一successor，原失败任务cursor不变，恢复不增加任何质量计数。

**反向验收：**

- 任一元组/state/reason变化、缺文件/坏hash、已有artifact或learning/Future/REAL进展均不能泛化重开。

**保留项：** 不泛化解隔离；原scdev不在报告中仍须现场验；旧失败task/cursor不变

### R344-031 · 已恢复现代TRAIN新任务attempt0，现有轮转未形成完整训练

**状态：PARTIAL_CANDIDATE_NOT_INTEGRATED。** 220 feature cursor4/feature row1100/input4/protocol5，但training attachment0、task checkpoint0、development receipt0。说明有材料准备，尚无可核完整数值训练/模型发布；不能说完全没有工作，也不能把1100行当训练完成。 两个恢复successor都attempt_count=0；报告尚不能证明它们已进入optimizer，因此提交预算修复不是此处未claim的唯一解释。

**当前源码缺口：** 当前prepareBatch把全部end交数值循环；循环耗尽预算后才编码checkpoint与短事务提交，导致计算已做但来不及提交。B06_RUNWAY有明确提交预留候选，220与0913044此文件相同。 必须另查现有RuntimeCoordinator.runModernContinuity→ResearchLearningContinuity第13槽→ResearchDirector.pulse/advanceDirectorSlot→drainTrainingSlot/advanceTrainingSlot→CP12_CLAIM_TRAIN_CANDIDATE各层真实准入；数值预留解决被claim之后的提交风险，不能拿它代替上游停摆修复。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentProductionCP12.java`：`prepareBatch`（当前匹配行 198）。
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchTrainingHookRegistryR952.java`：`drainTrainingSlotCP11`（当前匹配行 137）；`advanceTrainingSlotCP11`（当前匹配行 144,199）；`drainTrainingKindR65`（当前匹配行 145,150）；`prepareNumericsCP9`（当前匹配行 53,55,57）。
- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentTrainerCP9.java`：`step`（当前匹配行 11,62,84）；`checkpoint`（当前匹配行 202,226）；`restore`（当前匹配行 213）。
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`：`pulse`（当前匹配行 51,307）；`advanceDirectorSlotCP12`（当前匹配行 319,576）；`commitPreparedCandidateCP5`（当前匹配行 491）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeCoordinatorR26.java`：`runModernContinuity`（当前匹配行 984,1028）。
- `app/src/main/java/com/ethk3/novaonepro/ResearchLearningContinuityR912.java`：`case 13`（当前匹配行 366）；`pulse`（当前匹配行 19,23,35）。

**必须补齐的代码：**

1. 在原owner链逐层保存本次source/owner/fence的预算before/after、选择槽、ready task、claim结果及确切拒绝原件，核2个PENDING successor为何attempt0；若writer准入/外层slice未达，先依B03合同修本层可达性，再测数值checkpoint，不重造第二个调度器。
2. 将NUMERICAL_COMMIT_RUNWAY_NS=150000000纳入prepareBatch数值deadline，先预留checkpoint编码/写准入时间；预算不足明确yield而非伪完成。
3. 保留已读取feature prefix避免第二次大读，身份/shape/modelBudget与原checkpoint不变；长计算在writer外。
4. 沿原六数值kernel真实TRAIN→checkpoint→development receipt→freeze逐项闭合，记录optimizerSteps/modelHash/validationTape及owner。

**候选来源与范围：** `0271d6f93f9add25a4bacd31a293dba64cbc338c` (B06_RUNWAY); `5df06bdad80a79fa8bed58e6b9bdf01fac701522` (B06_KERNEL_TEST); `805de31118d99dfac37a5ba9d90bb83dd8f6ad05` (B06_LINEAR_TEST) 仅生产deadline/prefix保留是候选修复；测试使用隔离工程合成canonical history，不证明自然预测效果。

**正向验收：**

- 六kernel在隔离合法chronological history下实际native SQLite训练并形成模型；LINEAR独立合法输入正例；中断恢复与连续终态hash一致。

**反向验收：**

- 只seed receipt、复制旧model、仅feature rows、旧lease/错误fence、错input/protocol、数值未提交不计完成。

**保留项：** 保留现有六槽/五子槽/训练预留；FIXED_GRAPH按真实前向与tape验，不伪造梯度；保留已存在的首次 FREEZE_CANDIDATE owner、R967 冻结评价注册与同 artifact 幂等身份；首次开发冻结和 R343_ROLLING_FREEZE 是两条已有路径，不另建发布者。

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `app/src/androidTest/java/com/ethk3/novaonepro/R344B06TrainingNativeTest.java`
- `app/src/main/java/com/ethk3/novaonepro/FrozenCandidateAdapterR958.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchEvaluationRunR967.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchLearningContinuityR912.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchTaskQueueR967.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentProductionCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentTrainerCP9.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ModernFamilyFactoryCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ModernSeedFactoryCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchTrainingHookRegistryR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/TrainingRecoveryR343.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeCoordinatorR26.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B06TrainingContractTest.java`
- `tools/r344/b06_training_cases.py`


# B07 · 接通持续学习、多机制创造与规则迁移

原卡：R344-032, R344-033, R344-034, R344-035。前批：B06。当前状态：**未签收；到批后真实实现/验证**。

执行器：`tools/r344/b07_evolution_cases.py`；状态：`TO_IMPLEMENT_IN_OWN_BATCH`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B07：前后批交接

**前批：B06。输入：** 真实dev receipt/model/checkpoint；B04真实COMPLETED结算（rolling使用）；B05可用dataset/pin及typed donor原件。

**本批输出：** 结构/参数/数值变化分型及真实child来源；typed rule供体/拒绝/消费原件；rolling版本训练/冻结发布及F23明确依赖。

**交接约束：** 交B08有明确source/role/hash的研究输入、child和模型。只有NO_PREDRAW时rolling可等待，独立研发不得全局停。

### R344-032 · 多机制实现存在但不能把参数变体或family标签算新算法

**状态：CANDIDATE_NOT_INTEGRATED。** 220 creation attempts24、family creation7、actions7、action proposal0、result binding0；有创建尝试而无完整结构提案/训练产物闭合，不应说所有机制已产出。

**当前源码缺口：** 现EvolutionController在读durable proposal前全量读≤4097 atoms，即使图级操作仅用少数原子，也可被ATOM_REGISTRY_CAPACITY/deadline卡住；候选精确registry解决此过宽依赖。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/r952/EvolutionControllerR952.java`：`drainActionCP12`（当前匹配行 12,13,15）；`registry`（当前匹配行 36,44,52）；`readProposal`（当前匹配行 39,93）。
- `app/src/main/java/com/ethk3/novaonepro/r952/MutationGraphCP12.java`：`propose`（当前匹配行 15,17,18）。
- `app/src/main/java/com/ethk3/novaonepro/r952/CreationChangeKindR343.java`：`receipt`（当前匹配行 13）；`shapeObject`（当前匹配行 61,64）。
- `app/src/main/java/com/ethk3/novaonepro/r952/CandidateCompilerR952.java`：`compile`（当前匹配行 16,22,24）。

**必须补齐的代码：**

1. 先readProposal；GRAPH_ONLY_OPERATORS仅收集parent/secondary/proposal AST真实引用atomId，逐一读eligible spec并验证原hash/role/position；需要全库搜索的operator保留全registry。
2. 将结构/机制/hash改变与参数变体、相同结构重排、单纯数值更新分型；Child commit必须关联原action/proposal/parent/model与后续TRAIN。
3. 基础15家族×40参数配置只是覆盖面，不作600种独立机制；可复用已有构图与compiler而不增加假family。

**候选来源与范围：** `ecac624d9cfe3843eb0c7f28753be7c778d55fdf` (B07_REGISTRY); `7e3675f829a9b06cb6adb330066631c40de7804e` (B07_GRAPH_TEST) 只移植EvolutionController精确读取；测试中的真实工程checkpoint仍是隔离工程证据。

**正向验收：**

- 大量无关atom不阻合法graph-only proposal；合法结构变更产child、编译、TRAIN与来源链，重复action幂等。

**反向验收：**

- 缺引用atom、错spec/hash、错position、无实际变化、只标签/参数不同不能算新机制；不能绕过teacher/model原件。

**保留项：** 规范身份不同不等于新机制；不执行任意生成Java；attempt/structure/quality分开

### R344-033 · typed rule代码存在但无供体迁移验证闭环且供体次数未知

**状态：PARTIAL_UPSTREAM_CANDIDATE。** 220 typed规则retainedRules/currentAbi/proposal/exactConsumedChildren/devScore均0；eligibleDonorPairs、incompatiblePairs、rawChildProposals与independentFutureResults明确UNKNOWN而非0。

**当前源码缺口：** typed实现已存在但供体尝试/拒绝原件不足；B05 typed pin测试只修上游身份，不是完整typed供体迁移实现。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/TypedGenerationRuleR342.java`：`induct`（当前匹配行 50,123）；`instantiate`（当前匹配行 95）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomPublicationStoreR31.java`：`prepare`（当前匹配行 54,240,265）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java`：`proposeRuleR342`（当前匹配行 76）；`stageRuleTransferR342`（当前匹配行 29,85）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchConsumptionStoreR31.java`：`completeRuleUseWithinR342`（当前匹配行 62,95）；`typedRuleReportR343`（当前匹配行 172,226）。

**必须补齐的代码：**

1. 在真实TypedGenerationRule归纳与typed slot匹配边界保存donor pair身份、尝试结果/拒绝原因与proposal hash，按source/ABI/input分账。
2. 合法规则进入AtomPublication后由ResearchContext stageRuleTransfer→原child消费同事务completeRuleUse；link同目标dataset H_SELECT评分及独立Future引用（无Future则UNKNOWN）。

**候选来源与范围：** `181027e6e8ca1a5f5ccb764fae45949201c02425` (B05_PIN) 前批pin候选只是可用输入，不可将其fixture算本卡生产修复。

**正向验收：**

- 同规则迁移至合法新dataset产生实际结构变化child并有原consume receipt；负结果照实保留。

**反向验收：**

- 不兼容slot、旧ABI、错角色、CONFIRM/FUTURE回流、不实变化/孤立proposal不得计用规则；UNKNOWN donor不写0。

**保留项：** DONOR_PAIR_ATTEMPT_NOT_PERSISTED不能写0；仅更晚不同dataset开发迁移

### R344-034 · 旧在线更新44真实存在，现代rolling停在dev receipt前置

**状态：CANDIDATE_NOT_INTEGRATED。** 220已有27条research_rolling_event_r343真实结算事件，但rolling version/head/feature/offer/frozen publication全部0；development receipt0。另44条r952_artifact全部来自同一个旧R952-C-c41f…且training_kind=LEGACY_ONLINE、development receipt空；旧在线数值更新真实存在，必须保留，但不能计成AST3开发/rolling完成。

**当前源码缺口：** rolling自身需development receipt和真实COMPLETED结算；当前trainSlice同样把全end交数值计算，存在提交预算饥饿。没有REAL/证书不应成为其额外全局门。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/r952/RollingLearnerR343.java`：`planCandidate`（当前匹配行 132,142）；`trainSlice`（当前匹配行 99,209）；`verifySourceR343`（当前匹配行 276,423）。
- `app/src/main/java/com/ethk3/novaonepro/r952/RollingFrozenPublisherR343.java`：`planOne`（当前匹配行 103,134）；`prepare`（当前匹配行 110,111,256）；`commit`（当前匹配行 111,309）。
- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentProductionCP12.java`：`prepareBatch`（当前匹配行 198）。

**必须补齐的代码：**

1. B06先交统一numerical compute deadline helper；本批RollingLearner仅调用同helper预留checkpoint/commit时间，勿重复覆盖B06方法。
2. 按自身protocol/input/checkpoint hash/rolling version/source epoch/cutoff恢复；消费真实COMPLETED结算幂等，NO_PREDRAW不得变训练标签。
3. 模型学习头与已冻结评价头分离；RollingFrozenPublisher只发布读回完整新model与source binding的不可变版本。

**候选来源与范围：** `6faf5928fa15f8eaf9442f1f8a6874a7a4f981b4` (B07_ROLLING); `179edecd9f8cda5ebbcb1dd534ab493fb4bfdf4d` (B07_HISTORY_TEST); `ae2c72987a97a65d5f90226a3237f509e3075a03` (B07_OWNER_TEST) 滚动候选依赖B06 deadline API，必须作顺序适配；Android fixture原件仅工程证据。

**正向验收：**

- FEATURES和TRAINING提交前/后进程死亡，按原lease回收新claim，终态optimizer/model与连续运行一致；有dev+COMPLETED无REAL仍推进。

**反向验收：**

- 旧owner/generation/lease迟到不得commit；重复结算不二次学、同issue异hash拒绝；仅NO_PREDRAW不虚构事件且不锁独立开发训练。

**保留项：** 旧AST1产物保留；学习与冻结评价不同版本；不将评价标签反改其预测；保留 ResearchTaskQueueR967 的进程身份、租约到期/回收与 generation/cursor CAS；正常重启恢复用新 lease 续同一任务，FAILED_TERMINAL 原任务的审计继任仍走原专门恢复合同。

### R344-035 · 静态82能力已实现不等于实训；F23原教师绑定真实缺失

**状态：NO_REVIEWED_CANDIDATE。** 220 M23保留82静态注册/81可调用与F23教师原件缺失；静态callable不能替代训练、消费、改善或自然资格。

**当前源码缺口：** F23教师必须来自原legacy模型及合法绑定，不能虚拟teacher或用任意新模型替换身份。其局部等待不应阻独立data-only家族。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FamilyRegistryR26.java`：`bindLegacyTeacher`（当前匹配行 10）；`capabilitiesR31`（当前匹配行 88）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FoundryCampaignR26.java`：`step`（当前匹配行 103）；`publishBirthPreparedR31`（当前匹配行 213）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportObjectIndexR30.java`：`objectEntriesR31`（当前匹配行 140）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CapabilityNeedDiagnosticsR335.java`：`assess`（当前匹配行 38,81）。

**必须补齐的代码：**

1. 在bindLegacyTeacher读取原teacher hash/role/ABI/trainedThrough与artifact证据并按现接口登记；缺失输出准确依赖。
2. 82项逐层列defined/callable/inputReady/trained/artifact/consumed/effectiveness，不加空壳能力凑计数。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 合法原教师解锁F23训练并关联原绑定；其它基础家族在无F23教师时正常运行。

**反向验收：**

- 缺teacher、错source/ABI、假artifact、将82定义数计训练数均拒绝。

**保留项：** 24族/21思路/16专家/20矩阵/AtomNet既有实现；旧数值权重和原ABI封存；真实拒绝码

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `app/src/androidTest/java/com/ethk3/novaonepro/R344B07EvolutionNativeTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/ShadowCycleAndroidTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/r952/R343TrainingNativeTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/r952/R344EvolutionNativeTest.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchTaskQueueR967.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/CandidateCompilerR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/CreationChangeKindR343.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentProductionCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentTrainerCP9.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/EvolutionControllerR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ModernFamilyFactoryCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/MutationGraphCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchTrainingHookRegistryR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/RollingFrozenPublisherR343.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/RollingLearnerR343.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomPublicationStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomWorldR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CapabilityNeedDiagnosticsR335.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FamilyRegistryR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FoundryCampaignR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportObjectIndexR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchConsumptionStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/TypedGenerationRuleR342.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B07EvolutionContractTest.java`
- `tools/r344/b07_evolution_cases.py`


# B08 · 接通矩阵与18研究图的真实生产消费

原卡：R344-036, R344-037, R344-038, R344-039, R344-040, R344-041, R344-042。前批：B07。当前状态：**未签收；到批后真实实现/验证**。

执行器：`tools/r344/b08_matrix_cases.py`；状态：`TO_IMPLEMENT_IN_OWN_BATCH`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B08：前后批交接

**前批：B07。输入：** 研究dataset/模型/结构child来源；18研究/20矩阵既有contracts与旧图基线；只读formal receipt原件或隔离工程夹具。

**本批输出：** 18能力逐项producer/consumer结果与N/A/等待范围；20矩阵18+1+1生产消费与保全证据；R11/R18投影、每对象CPU、16表/29图准确分母与渲染回归。

**交接约束：** 交B09 exact-source模型/矩阵/校准所需原件及可验证只读投影；不得要求自然REAL先出现才结束B08工程。

### R344-036 · 18研究能力无当前产消闭环，publication不等于model publication

**状态：NO_COMPLETE_CANDIDATE。** 220当前source研究消费0；19个publication均PUBLISHED但publishedModelRows=0，active reservations12、sample720/预算reserved1100，容量状态WITHIN_ACTIVE_RESERVATION_LIMITS_ARTIFACT_CAPACITY_SEPARATE；不能武断说容量满是唯一原因。

**当前源码缺口：** dataset/sample publication与trained model publication不同。已有训练owner/模型surface链，应核各位置session/optimizer/checkpoint产物，不能以现代rolling模型替AtomNet成功。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetRuntimeR30.java`：`step`（当前匹配行 11,125,148）；`forecastModelR32`（当前匹配行 18,137,197）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetPublicationR31.java`：`prepare`（当前匹配行 66,114,150）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetStoreR30.java`：`publicationModelR31`（当前匹配行 118）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelSurfaceStoreR30.java`：`bind`（当前匹配行 24,47,79）；`prepareLive`（当前匹配行 48）；`calls`（当前匹配行 82）。

**必须补齐的代码：**

1. 按18研究契约逐项恢复合法dataset/pin/source revision/role→producer→原analysis_run/frame→合法consumer；R11/R14/R18 FORMAL_READ_ONLY消费标N/A。
2. AtomNet逐十位置读取实际training session/checkpoint/optimizer/model artifact，publicationModelR31精确原件→ModelSurfaceStore surface/call→I08 frozen model ref。
3. 对缺artifact但材料已发布的状态输出原因和最近stage，不把publication数量加到model计数；各独立能力缺输入只阻自身。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 真实十位置model/session/trainedThrough与surface/call/frozen ref逐键相同；18项current source frame均能追到原件或明确等待。

**反向验收：**

- 只有sample publication无模型、错epoch/位置维度/ABI、过期source frame不能算完成；formal只读不能进入优化。

**保留项：** 81 callable不是81项有效产出；capacity范围内不武断归因容量满；原17历史帧及其HISTORICAL_ABI标识；原算法/固定块/角色隔离；每视图有界查询/错误隔离

### R344-037 · 研究建议到真实动作回执断链，不能靠显示或计数补完成

**状态：NO_REVIEWED_CANDIDATE。** 220 r30r1_proposal=0、r30r1_consume=0；current-source born及nonBorn逐R01–R18 exactValidatedReceipts全部0，扫描完整但qualityEffective=null。不是读取失败，也不能说算法效果为0。

**当前源码缺口：** 建议的frame/run与真正动作之间需原件exact join。已有消费contract需要实际producer/action接通，不以显示READY或补计数替代。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java`：`stage`（当前匹配行 28,29,32）；`appendAppliedR335`（当前匹配行 164,165,166）；`allocationReadbackR335`（当前匹配行 174,176）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java`：`stageResearchHypotheses`（当前匹配行 99）；`commitResearchAdmissions`（当前匹配行 100）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchConsumptionStoreR31.java`：`completeWithin`（当前匹配行 91）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchResultContractR31.java`：`validateForConsumption`（当前匹配行 67）。

**必须补齐的代码：**

1. 从真实frame/run/contractHash/source/revision/role提取建议，在现EvolutionLoop原child transaction写consume及childPolicy hash。
2. 非出生预算/校准等动作记录before/after、受影响下一轮与readback，NO_OP/拒绝/负效果独立状态；FORMAL源保持只读。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 建议确实改变合法child或有界budget且下一轮使用，可追同源原件；重复动作不增计数。

**反向验收：**

- 孤立frame、无变化、错parent/source/hash/role和CONFIRM/FUTURE反灌训练拒绝；不得补历史假receipt。

**保留项：** 原主链唯一owner；真实事务消费与反泄漏门禁；BORN/non-BORN分账

### R344-038 · 20注册矩阵未产出；既有R952与长档案不得被删或混计

**状态：NO_COMPLETE_CANDIDATE。** 22020注册矩阵verifiedBindings20/traceableRatio1.0但objectsWithRetainedSnapshots0；19 R930 typed各OBSERVED_EMPTY，SU2 snapshot0。另R952 snapshot50/feedback48和matrix checkpoint49真实存在，必须保全且不能混计。

**当前源码缺口：** 不是只缺注册；18普通R930、1COUNTERFACTUAL、1SU2不同producer。现MatrixTensor已将analysis_run/measure/native snapshot同batch桥接，不能误诊为typed只写measure。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixResearchR30R1.java`：`step`（当前匹配行 141）；`produceR31`（当前匹配行 42,172）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixTensorR30R1.java`：`append`（当前匹配行 48）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStoreR30R1.java`：`paired`（当前匹配行 62,80,83）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixStoreSU2.java`：`prepareR31`（当前匹配行 21）；`projectPreparedR31`（当前匹配行 25）；`maintain`（当前匹配行 32,33）。

**必须补齐的代码：**

1. 18普通R930由MatrixResearch逐dependency满足后生产，SOURCE_ONLY不等待student，STUDENT/EVIDENCE缺输入只局部等待。
2. COUNTERFACTUAL保留ResearchStudyTask→PairedReplayRunner(RETRAIN_REMOVED已完成)→ResearchStore.paired→MatrixTensor.append；MASK_FROZEN不顶替。
3. SU2保留LegacyGeneration固定snapshot/campaign F15 committee→MatrixSnapshotSU2.capture→MatrixStoreSU2.prepareR31→ModelPublication/ModelStore.project→MatrixStore.project；提交后markAvailable，消费同genome/checkpoint已冻结act。
4. 20原ID逐项输出producer/input/source/role/revision/dimensions/artifactHash/consumer watermark；不重建清空历史矩阵。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- 三路分别工程正例，typed三处hash与source一致；同genome SU2 frozen action消费有界推进，重复幂等。

**反向验收：**

- 未完成runner、MASK_FROZEN、错parent/source、无F15 committee、维度错误与缺原件不能作生产或消费；不能事后造历史矩阵。

**保留项：** R952旧在线原逻辑与反馈；20矩阵完整注册；历史矩阵checkpoint及过期原因；19个R930原ID加1个SU2原ID及既有native R930、SU2、R952各自来源；禁止新增第20个R930 kind替换SU2。；MatrixTensorR30R1.append的既有同事务三处原件桥接、ResearchStore.paired的真实counterfactual条件、SU2原campaign/committee/checkpoint与提交后可见规则。

### R344-039 · 历史图“有缓存行”不等于有真实可用图；既有8图应保全

**状态：PARTIAL_DISPLAY_CANDIDATE。** 220 r30r1_chart_cache retained28行，不能等同28张有效图；当前source研究消费0与矩阵empty说明缓存/静态入口/实际效果不同。旧8图保全是回归要求，不能无本次render证据宣称全部可用。

**当前源码缺口：** 图表读取有校验与分页，需增量区分存在/校验/有限点/currentSource/rendered。B08候选仅R11/R18投影和测试，不覆盖全部29图/16逻辑表。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportObjectIndexR30.java`：`chartIdsR31`（当前匹配行 115,116）；`buildProductionR31`（当前匹配行 43）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ChartCacheR27.java`：`validateForDisplayR31`（当前匹配行 43）。
- `app/src/main/java/com/ethk3/novaonepro/ChartsRepositoryR27.java`：`load`（当前匹配行 25,61,77）；`cached`（当前匹配行 55,88）。
- `app/src/main/java/com/ethk3/novaonepro/ResearchWorkbenchRepositoryR30R1.java`：`readFrame`（当前匹配行 59,68）；`matchesOriginalFrame`（当前匹配行 93,128）。

**必须补齐的代码：**

1. 保留既有29图入口与8已知有效图样式/交互，给每帧附cachePresent/payloadValid/finitePointCount/source/revision/renderStatus而非统一READY。
2. 16表表头totalRetained/currentSource/returnedRows/pageScope分开；T15 proposal-consume exact join，T16解释与REAL闭环分开。
3. 原source/hash错误局部显示，不能一图坏拖垮整报告；render验收可用CI/模拟器截图，最终用户APK报告补现场层。

**候选来源与范围：** `d80bac2982ea8dcbae4a90cbb57b480f5463d4b5` (B08_R18); `36bb65a000c5e916f2cab042747b9c29985eedb6` (B08_R11); `83c7be3951ae562aa34e6cbc4b9c215588a1a601` (B08_TEST) 两个图投影候选只是子集，其余表头/CPU/源推进仍需具体代码。

**正向验收：**

- 旧图回归截图/翻页/交互不变；同source分页total与query实际一致，合法原件正确渲染。

**反向验收：**

- 坏hash/超限/空点/历史source/取消分别状态；缓存行数不能当有效点或算法成功数。

**保留项：** 旧图id和布局；已有8图真实交互与数据；HISTORICAL_FRAME/HISTORICAL_ABI与原hash验证；原16逻辑查询与同SQL分母；有界分页/取消/来源版本提示；历史原件

### R344-040 · R18成功结算仍无条件显示REAL缺证的投影缺陷

**状态：CANDIDATE_NOT_INTEGRATED。** 220证书/原R27 REAL链为0，本次不能拿自然成功结算作正例；源码仍无条件画REAL缺证，工程精确成功/亏损原件正例能证明显示bug。

**当前源码缺口：** Observatory已查exact attribution，ProvenanceGraph仍无条件REAL缺证；该文件220与0913044相同。候选只读投影可复用。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchProvenanceGraphR30R1.java`：`REAL缺证`（当前匹配行 76）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java`：`attributedRealSettlement`（当前匹配行 121）。
- `app/src/main/java/com/ethk3/novaonepro/ResearchMainlineContributionAuditR922.java`：`exactRealAttributionR34`（当前匹配行 95）。

**必须补齐的代码：**

1. 移植appendRealAttributionR343：核experiment/policyPrefix/child/confirmation/authHash/tradeId；终态+predrawVerified+settleHash+hit∈{0,1}才显示REAL结算。
2. 缺授权/等待结算/未知终态/错键各保留准确节点，成功和亏损都按原件显示。

**候选来源与范围：** `d80bac2982ea8dcbae4a90cbb57b480f5463d4b5` (B08_R18); `83c7be3951ae562aa34e6cbc4b9c215588a1a601` (B08_TEST) read-only graph helper和相应测试，不能据此宣称自然REAL已产生。

**正向验收：**

- 原生SQLite与图形投影分别覆盖精确成功/亏损、等待、缺证；图表值可回指原receipt hash。

**反向验收：**

- 错实验/授权/child/trade、晚冻结、无终态hash不显示已结算；不新增授权或结算写入。

**保留项：** 原exactRealAttributionR34安全校验；唯一DecisionGate/SettlementEngine授权；formalReadOnly

### R344-041 · R10/R17每对象CPU原件缺失；不能以全池成本代替

**状态：NO_REVIEWED_CANDIDATE。** 220质量指标大量UNKNOWN_SOURCE_MISSING；全池资源成本不能替每对象CPU原件。缺CPU不应写0或直接宣称性价比改善。

**当前源码缺口：** 未发现B08分支真实完成每对象CPU producer的候选。必须在算子/worker真实执行边界增加原件，不能在报表平均分摊。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java`：`recordResourceUse`（当前匹配行 316,492）；`recordResearchCost`（当前匹配行 237,499）；`flushCpu`（当前匹配行 260,422）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java`：`product`（当前匹配行 23,133,139）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ImprovementStoreR31.java`：`appendFreezeCost`（当前匹配行 129）。

**必须补齐的代码：**

1. 在实际算子每slice开始/结束读当前worker线程CPU，绑定operation/parent/child/source/input/owner/slice，wall wait另列；并行helper逐worker测后按同workId合并。
2. 将已提交slice成本与失败/未提交尝试成本分账，按commitKey/slice幂等；写入现resource/improvement原件owner，R10/R17只读聚合。

**候选来源与范围：** 没有已审查的完整本卡源码候选，按上列现owner方法增量实现。

**正向验收：**

- CPU忙循环与sleep等待明显区分；并行两个对象独立计时，重试不重复算已提交工作。

**反向验收：**

- 用整池CPU均摊、把wall当CPU、缺数据补0、只计算成功忽略失败成本均拒绝。

**保留项：** 原AST复杂度与配对增益；25%探索下限；原自然观察器成本独立口径

### R344-042 · R11只画verified布尔值，原父子配对收益和区间未投影

**状态：CANDIDATE_NOT_INTEGRATED。** 220 frozen confirm0，没有自然配对改善正例；源码R11仍把verified布尔当值。修好投影不会使历史CONFIRM变独立自然FUTURE。

**当前源码缺口：** 原result_json含历史配对描述时可投影真实mean/区间；候选B08_R11补精确读取与角色验证，缺区间保持未知。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java`：`r30_frozen_confirm`（当前匹配行 85,121,225）；`verified`（当前匹配行 85,121）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FrozenConfirmationR30.java`：`evaluate`（当前匹配行 104）；`currentSemantics`（当前匹配行 76,105,157）。
- `app/src/main/java/com/ethk3/novaonepro/ResearchWorkbenchRepositoryR30R1.java`：`readFrame`（当前匹配行 59,68）。

**必须补齐的代码：**

1. 读取pairedImprovementR31.pairedSelectCompatibleDescription，核task/dataset/parent-child及evidenceRole=INDEPENDENT_HISTORICAL_CONFIRM_NOT_PROSPECTIVE和metric/status。
2. 只有finite且n>0投影原mean/已有lower/upper；verified独立显示，详情链接原result hash和日历范围。

**候选来源与范围：** `36bb65a000c5e916f2cab042747b9c29985eedb6` (B08_R11); `83c7be3951ae562aa34e6cbc4b9c215588a1a601` (B08_TEST) 只读取已保存结果不重算统计，仍需Android/SQLite接入回归。

**正向验收：**

- 正值/负值/跨零/无父代/无区间均准确显示；工程fixture可独立验证只读代码。

**反向验收：**

- verified=1不能画收益1；缺界不造CI，旧CONFIRM不写自然Future通过、不重跑已消费holdout。

**保留项：** 原FrozenConfirmation算法与所有负结果；只读CONFIRM合同；原自然父子观察器分账

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `app/src/androidTest/java/com/ethk3/novaonepro/R344B08MatrixNativeTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344ConfirmationProjectionTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344SettlementProjectionTest.java`
- `app/src/main/java/com/ethk3/novaonepro/ChartsRepositoryR27.java`
- `app/src/main/java/com/ethk3/novaonepro/MatrixSnapshotFeedbackR930.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchMainlineContributionAuditR922.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchTablesActivityR31.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchWorkbenchRepositoryR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetPublicationR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetRuntimeR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetStoreR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomWorldR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ChartCacheR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FrozenConfirmationR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ImprovementStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/LegacyGenerationR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixRegistryR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixResearchR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixSnapshotSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixStoreSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixTensorR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelPublicationR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelStoreSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelSurfaceStoreR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportObjectIndexR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchConsumptionStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchInputContextR33.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchProvenanceGraphR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchResultContractR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStoreR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStudyTaskR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchTableAdaptersR30R1.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B08MatrixContractTest.java`
- `tools/r344/b08_matrix_cases.py`


# B09 · 独立未来、质量证书与唯一主链自然消费

原卡：R344-043, R344-044。前批：B08。当前状态：**未签收；到批后真实实现/验证**。

执行器：`tools/r344/b09_qualification_cases.py`；状态：`TO_IMPLEMENT_IN_OWN_BATCH`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。

新增 **R344-043-S01** registry诊断分型挂本批R344-043，正反原件由政策强制；详见[新增问题](REPORT_220_ADDITIONS.md)。
## B09：前后批交接

**前批：B08。输入：** B06/B07冻结开发模型与原合法预约；B04赛前时钟/结算路径；B08按资格contract所需矩阵/源原件。

**本批输出：** raw CAL不被正式窗口反向门控的生产修复；R27与现代链工程正反例、原证书/主链入口验证；当前source120轮factory或逐试验阻断原件、自然质量独立状态。

**交接约束：** 交B10全批工程回归与签名发布候选；自然待证不伪PASS，不要求施工方拿真机。

### R344-043 · 证书/主链0是上游证据未产出，不能降低门禁换通过

**状态：CANDIDATE_NOT_INTEGRATED。** 220 research_candidate_identity20但cal observation/study/model0、r27_certificate0、frozen_confirm0。原始CAL尚无产出，不能靠调低资格门让REAL变非零。

**当前源码缺口：** captureOneCP12 raw CAL返回null（尚未拟合合格）后仍无条件freezePair，正式窗口依赖可回滚本应合法的首个raw CAL采集。候选B09只隔离这层先后条件；220与0913044文件相同。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/FrozenCandidateAdapterR958.java`：`captureOneCP12`（当前匹配行 279,645,692）；`FixedResearchWindowR932.freezePair`（当前匹配行 761）。
- `app/src/main/java/com/ethk3/novaonepro/CandidateCalibrationR932.java`：`captureOrPredict`（当前匹配行 138,223）。
- `app/src/main/java/com/ethk3/novaonepro/FixedResearchWindowR932.java`：`freezePair`（当前匹配行 60,61,63）。
- `app/src/main/java/com/ethk3/novaonepro/CertifiedPredictionR974.java`：`prepare`（当前匹配行 30,31,34）；`beforeInsert`（当前匹配行 390）。

**必须补齐的代码：**

1. 在captureOneCP12保留reservation==null原正式路径；有reservation时仅captureOrPredict返回qualified probability后调用freezePair；raw CAL自身预约/PIT/champion/selector/资源门保持。
2. 沿R958 freeze→R932 reservation→raw CAL 120+1+120（前120内部FIT80/SELECT40/REFIT120）→immutable CALIBRATION_QUALIFIED→formal window/matrix/alpha→R929原publisher→UnifiedChoice→R974逐段exact-key读回。
3. 旧R27 minActs250/ECE≤.04及现代CP4 n<360 AUDITED_NO_CERTIFICATE保持；FITTED不等于qualified，不用CAL241替正式机会数。

**候选来源与范围：** `83c91d90dc30fec2b8c0864fe4ca321386cf63c8` (B09_RAWCAL) 只抽FrozenCandidateAdapter及本批测试；B09分支继承B06等代码，严禁整branch merge。

**正向验收：**

- 新合法frozen无REAL/rolling/formal cert时首条raw CAL真实commit且reservation推进，formal window仍0；另隔离工程夹具贯通原publisher至R974并标ENGINEERING_PATH_VERIFIED。

**反向验收：**

- 晚冻结/错bundle/selector/重复或冲突target不能计raw；FITTED无quality、矩阵/alpha缺证、错scope/model、过期撤销不能签ACTIVE或进REAL。

**保留项：** 保留永久alpha/曝光/冻结/版本校准；host/历史/早停验证不当Future，不承诺高胜率；并列保留 R27/V1 与 AST3/R958→R932→R929 的已有校准/资格链；不把 R27 minActs250 套给现代 CAL241，也不把现代 241 行当作 R27 资格证据。首次冻结、原始校准采集、校准质量通过、正式 Future 和主链授权是不同状态。；保留 R932 有界预约/容量、唯一 champion bundle 与 selector、事前截止、完整机会序列、不可变 quality/plan/lifetime、alpha/曝光、矩阵原件与 F05 exact scope；证书发布仍由原 R929 authority 提交，原唯一决策门决定是否 REAL。

### R344-044 · 自然质量无通过依据，旧源小合成不代表当前完整工厂检出力

**状态：EXISTING_FACTORY_NEEDS_CURRENT_SOURCE_EXECUTION。** 220 overallAcceptance=FAIL_RECORDED_METRICS、naturalQuality=NOT_PROVEN；44指标中38 UNKNOWN_SOURCE_MISSING、3 INSUFFICIENT_ZERO_SAMPLES、2 MEASURED_REQUIRES_VALIDATION、1 NOT_PROVEN_NOT_NATURAL_ROLE。risk registry读取REGISTRY_READ_FAILED，validationPassed=null，不得当验证失败或通过的确定值。

**当前源码缺口：** 完整factory代码与六臂/20seed contract存在，但旧源/局部合成或训练fixture不覆盖当前整factory；risk registry catch合并异常，需新诊断子卡区分具体原件原因。

**精确生产入口：**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FactoryCapabilityExperimentR31.java`：`step`（当前匹配行 8,13,43）；`finish`（当前匹配行 50,58）；`summary`（当前匹配行 107）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FactoryCapabilityStoreR31.java`：`advanceIsolated`（当前匹配行 13）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvidenceContractStoreR31.java`：`afterFactory`（当前匹配行 81）；`report`（当前匹配行 112,114）。
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ImprovementStoreR31.java`：`appendRegistration`（当前匹配行 74）；`advance`（当前匹配行 142）；`prepareAt`（当前匹配行 153,155）。

**必须补齐的代码：**

1. 锁定本次最终生产source/protocol，在独立ENGINEERING namespace执行六臂×20种子120轮，保留全candidate ledger hash、trial/summary一致、错误预算与功效95%界；不导入自然ledger。
2. Q01–Q08按R27与现代AST3分别核同源原件，真实自然Q06由ImprovementStore事前注册/成对冻结/结算/CPU→VerifiedImprovement原claim，不拿R11 CONFIRM代替。
3. 为EvidenceContractStore.report补typed diagnostic原因和原exception locator（不泄露无关数据），区分schema pending/row missing/hash corrupt/budget/cancel/fatal；未知保持关闭REAL，其他就绪工程训练不被全局锁。

**候选来源与范围：** `83c91d90dc30fec2b8c0864fe4ca321386cf63c8` (B09_RAWCAL) raw CAL补丁仅解一个上游生产死结，不代表完整factory已运行/有效或自然质量通过。

**正向验收：**

- 120轮全分母可重算，当前source真实工厂产物与注册/validation一致；自然未达标仍交付已完成工程且继续合法训练观察。

**反向验收：**

- 错source、少trial、挑好窗口、seed占位、仅单次高命中、合成伪自然、用report支持数代资格、registry未知当通过均拒绝。

**保留项：** 全部自然质量门槛；合成与自然来源隔离；失败轮与负结果；校准和资格指标保留路径/contract/consumer/scope 身份；R27 V1、现代 CAL241/CP4 及最终动作校准不得混算支持数、分母、校准器或质量结论。

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `app/src/androidTest/java/com/ethk3/novaonepro/R342QualificationTestCases.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/R344B09QualificationNativeTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/r952/R343TrainingNativeTest.java`
- `app/src/main/java/com/ethk3/novaonepro/CandidateCalibrationR932.java`
- `app/src/main/java/com/ethk3/novaonepro/CertificateBundleServiceR929.java`
- `app/src/main/java/com/ethk3/novaonepro/CertifiedPredictionR974.java`
- `app/src/main/java/com/ethk3/novaonepro/DecisionGateEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/FixedResearchWindowR932.java`
- `app/src/main/java/com/ethk3/novaonepro/FixedWindowCertificatePublisherR932.java`
- `app/src/main/java/com/ethk3/novaonepro/FrozenCandidateAdapterR958.java`
- `app/src/main/java/com/ethk3/novaonepro/GlobalResearchScheduleR932.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchEvaluationRunR967.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchGatePlanR967.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchPlatformStoreR929.java`
- `app/src/main/java/com/ethk3/novaonepro/UnifiedResearchChoiceR932.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CalibrationR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CalibrationRowsR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CertificateGateR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvidenceContractStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FactoryCapabilityExperimentR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FactoryCapabilityStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FrozenConfirmationR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ImprovementStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineFreezeProofR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchResultContractR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/SequentialQualificationR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/VerifiedImprovementR31.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B09QualificationContractTest.java`
- `tools/r344/b09_qualification_cases.py`


# B10 · 逐项核对96检查、44指标与全部旧要求

原卡：R344-045。前批：B09。当前状态：**未签收；到批后真实实现/验证**。

执行器：`tools/r344/b10_coverage_cases.py`；状态：`TO_IMPLEMENT_IN_OWN_BATCH`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B10：R344-045 全量覆盖与有效数据判定

**新证据。** 44指标为35 INSUFFICIENT、5 RECORDED_UNVALIDATED、1 BLOCKED、1 UNKNOWN_SOURCE_MISSING、1 NOT_DEPLOYED、1 UNKNOWN_STALE_SYNTHETIC_SOURCE。96检查已执行95，并不是44指标已经通过。20矩阵静态注册完整也不等于20矩阵有运行快照或动作消费。

**涉及文件/方法。** `strategyv2/MetricDefinitionsR29.java`、`strategyv2/ReportR29.java`、`strategyv2/ReportObjectIndexR30.java`，实际projection owner、`ReportCheckRegistryCP12.java`、`tools/r344/case_catalog.py`、新建 `tools/r344/b10_coverage_cases.py` 与其调用的host/native验证文件。

**施工。** 全量精确集合覆盖96检查、44指标、18新增研究对象合同、20矩阵和原历史需求/卡。每条列数据owner、SQL或原件路径、计数口径、current/retained/future分层、上游ID和真实状态；指标先验证来源与语义，再判断样本是否够和自然质量，不由REGISTERED/EXECUTED直接推出PASS。B01—B09每个最终patch按hash核在累计source，使用对应生产入口回归，解决缺边/旧别名/对象投影与动作回执不一致。

**验收。** 0样本、陈旧合成源、未部署、原件缺失、失败、真实充足样本分别输出正确状态；模拟未来泄漏样本必须拒绝。无依据历史PASS必须拦截。缺自然未来样本保留INSUFFICIENT/NOT_PROVEN并可交付工程APK；它不允许REAL资格提升。工程验收要求所有覆盖关系和计算/分型规则已实际跑通，不要求靠伪数据把44个自然指标刷成PASS。

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `app/src/androidTest/java/com/ethk3/novaonepro/R344B10CoverageNativeTest.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportCheckRegistryCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MetricDefinitionsR29.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportObjectIndexR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportR29.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B10CoverageContractTest.java`
- `tools/r344/b10_coverage_cases.py`


# B11 · 完整构建、覆盖安装与可下载交付

原卡：R344-046。前批：B10。当前状态：**未签收；到批后真实实现/验证**。

执行器：`tools/r344/b11_delivery_cases.py`；状态：`TO_IMPLEMENT_IN_OWN_BATCH`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B11：R344-046 最终累计源码和可取得APK

**涉及文件。** `tools/r344/prepare_field_batch.py`、`tools/r344/build_identity.py`、`tools/r344/case_catalog.py`、新建 `tools/r344/b11_delivery_cases.py`、`tools/r33/run_release_build.py`、`tools/r33/package_ci_candidate.py`、`tools/r342/release_delivery.py`、`tools/r341/publish_delivery_manifest.py`、`.github/workflows/build-apk.yml`。

**施工。** 只在B10工程已签收后进入；核全部12批链、最终累计diff和每卡最终owner，不把“有候选branch”当已合入。原签名release通过实际构建、覆盖安装保全、report UI与SAF外部读取、原件内容验证、签名/APK嵌入身份和发布后二次下载字节验证，形成最终安装包及源码/测试原件。版本由原事务工具按实际已安装/最高发布/当前源码最大值推进，不能重复占号或复用旧APK改名。

**交付。** 发布链接之外，按用户能取得的渠道提供同SHA APK或仅含该APK的ZIP。逐一说明最终工程通过范围、待用户新报告项目、自然质量状态与确实缺失的外部历史原件。用户负责安装导出检测报告；收到后验证exact APK/source再复核每项。用户尚未导出或执行环境无真机，不否决工程APK交付；发布/下载本身失败则必须明确是交付未闭合。

**最终反例。** 缺任一批签收、错源码/版本/证书、ZIP改字节、旧APK冒名、报告属于别版、最后一批一次勾完前面未做卡、清库绕过保全，全部拒绝。自然质量不能由工程签收工具标PROVEN；不承诺未来胜率或每轮模型必然进步。

## 本批精确文件白名单

共同release/生成/封包文件另列EXECUTION_POLICY.commonDeliveryFiles，仍须解释本批原因。以下路径是实际改动审查范围，不表示每个文件都必须为改而改。每个hunk还须对应当前卡。

- `.github/workflows/build-apk.yml`
- `app/src/androidTest/java/com/ethk3/novaonepro/R344B11DeliveryNativeTest.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B11DeliveryContractTest.java`
- `tools/r33/package_ci_candidate.py`
- `tools/r33/run_release_build.py`
- `tools/r341/publish_delivery_manifest.py`
- `tools/r342/release_delivery.py`
- `tools/r343/prepare_field_batch.py`
- `tools/r344/b11_delivery_cases.py`


# 新报告追加问题登记

本次保留原46卡ID，在原责任卡下增加一个必须独立验收的诊断子问题。临时审计编号 `R344-220-N01` 正式归为 **R344-043-S01 / B09 / 父卡R344-043**。它不是第13批，也不因为原计划卡数固定而被省略。

## R344-043-S01：风险合同registry读取失败缺精确原因

**证据。** 新220 `R30_REPORT.json#/lifecycleEvidenceR31/evidenceContractR31/value` 显示 `UNKNOWN_REGISTRY_UNAVAILABLE_OR_CORRUPT`、`REGISTRY_READ_FAILED`、`validationPassed=null`。这是不可验证状态，不能断言具体schema损坏，也不能把null猜成false/true。

**文件/方法。** `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvidenceContractStoreR31.java::report` 以及其实际查询/校验步骤；报告消费者沿原 `ReportR30/ReportSnapshot` 生命周期证据入口读取，不新增平行资格owner。

**原因。** 当前catch将多种读取与验证失败压成一个笼统状态，使上游缺件、未就绪、错身份和真正读取失败无法准确归因，后续返修容易只盯证书数量或误改门槛。

**处理。** 保留fail-closed资格规则；逐读取步骤输出有类型的失败处置，记录发生阶段、缺失键/contract hash、source/database/role，以及有界异常原件定位。至少区分schema尚未就绪、原记录缺失、身份或hash不符、读取预算到期、用户取消、不可恢复异常。取消和fatal不得当成普通无样本；未知仍保留UNKNOWN与原因，不直接清零或标PASS。

**正验收。** 正确registry和完整工程contract可重新验证，120轮完整检出力夹具按原合同保留；不把工程合成结果当当前自然质量。生成 `field211-b09-registry-valid.json`，绑定本批source/APK/run及真实输入原件。

**反验收。** 分别注入上述错误，验证原因分型与原异常指纹准确，其他无依赖lane仍按原规则工作，REAL资格没有因诊断改动放宽。生成 `field211-b09-registry-errors.json` 与所引用原始日志。

**强制收尾。** 两份原件须进入本批engineering ZIP，登记在R344-043的case_originals中，并由本批真实内容验证器检查。review中分别列入positive/negative；`EXECUTION_POLICY.json.requiredOriginalsPerCase` 已要求它们，漏掉任何一方，guard拒绝本批签收。

## 控制来源别名

运行审计中的4个NRT编号只作为来源别名，不额外增加控制分母：NRT-CTRL-01→CTRL-01，02→CTRL-03，03/04→CTRL-05，并分别关联CTRL-02/04/06。最终计数为**46张主问题卡、1项新增子问题、8项执行控制、12个批次**。


# 8项执行控制详细卡

原46业务卡与R344-043-S01分开登记；这8项控制约束每批实际执行，不冒充8项产品已修功能。

## CTRL-01 · 上批真实签收后才能开始下一批

适用：B01-B11。

原因：原方案允许受阻时继续独立后续工程，版本推进只验证binding顺序，未强制前批签名原件和发布读回已验收。用户已要求严格串行。

涉及文件：`tools/r344/prepare_field_batch.py`, `tools/r342/ci_candidate_tests.py`, `.github/workflows/build-apk.yml`, `tools/batch_guard.py`。

处理：
- 在版本准备前核唯一外部ledger、活动批次、前批签收hash和source祖先。
- 当前源码构建的签名原件完整核验后才能check；发布后真实下载重开通过才能accept。
- 失败只block当前批，并记录具体原因、证据、下一命令；不得切换后批改业务。

正验收：B00继承后只能begin B01，B01接受后才能B02；同批失败可block/resume且证据历史不丢。

反验收：跳批、两个ACTIVE、手改前批签收、缺发布读回必须拒绝。

## CTRL-02 · 候选只按本批最小差异合入累计源码

适用：B01-B11。

原因：候选分支与交付源分叉；后分支继承前批或别批改动。分支绿色不证明代码进入APK。

涉及文件：`tools/batch_guard.py`, `FILE_MODIFICATION_MATRIX.md`, `SOURCE_ANCHORS_222.json`, `CANDIDATE_INTEGRATION.md`。

处理：
- 以本批之前的最后签收source为diff基线；每个变更文件映射本批卡和原因。
- 共享文件逐方法三方对比，保留当前有效改动；候选patch先核before hash及git apply --check。
- 新增必要文件先在本批白名单/方法矩阵登记并审查；不使用force/reject/整文件覆盖。

正验收：最终source包含本批必要方法改动及可达调用；受影响旧能力回归保持。

反验收：把B06预算修复随B09候选整branch带入、旧文件覆盖、新增无卡文件或删除成熟文件应被拦截。

人工审查边界：文件白名单不能理解代码意图；必须审查每个diff hunk和生产入口，不能把人工review字段当自动语义证明。

## CTRL-03 · 本批runner和原件内容验收同时实现

适用：B01-B11。

原因：case_originals只支持B00/B01，后38卡runner未接入；单纯登记REGISTERED或hash不能证明内容通过。

涉及文件：`tools/r344/case_catalog.py`, `tools/r344/build_identity.py`, `tools/r342/ci_candidate_tests.py`, `tools/r342/release_delivery.py`。

处理：
- 本批每卡绑定真实host/native/签名Android执行器、输入、正反场景和原件集合。
- case_originals、signed_originals和case_catalog按本批合同显式分派；未知/未实现批次仍拒绝。
- 报告数量按各批真实场景声明，不能用B00 else 7泛化，也不能删旧升级/取消/分享断言。
- 发布前与accept时执行原release_delivery内容验证；其读取原归档并核signed_originals、catalog/runner seal与APK/source/run。

正验收：同一source/APK的本批全部cases由内容验证器实际复核通过，原始日志与native输出可读。

反验收：未注册runner、只写PASS、内容断言失败但hash正确、错源码或别批回执全部拒绝。

## CTRL-04 · 版本、源码、数据库、原签名和APK嵌入身份一致

适用：B01-B11。

原因：运输批次与修复批次同名、构建成功与整批接受混用，易将旧APK或不同branch证据当本批结果。

涉及文件：`release/release_manifest.json`, `release/field211_plan_binding.json`, `tools/r344/prepare_field_batch.py`, `tools/r344/build_identity.py`, `tools/r33/package_ci_candidate.py`, `tools/r342/release_delivery.py`。

处理：
- 保留旧封印和211基础报告身份；新增rev3执行政策hash与220报告hash独立绑定。
- 由原版本事务按最高已知版号推进；original signer、包名和数据库名保留。
- 用真实aapt/apksigner读候选APK，核source release元数据与嵌入身份，禁止构建中改源。
- schema不得低于上一签收版本；迁移在所属批有重入/保全证据。
- release/field211_execution_policy.json与CI_BUILD_RECEIPT、DELIVERY、build-identity的fieldExecutionR344一致；嵌入实际APK且由原封包owner读回。

正验收：最终source/tree、APK/版本/证书、runner、报告、发布读回互相一致。

反验收：旧APK改名、错证书、同版号、schema37回退36、错source/transport映射必须拒绝。

## CTRL-05 · 工程交付、用户报告和自然质量分层

适用：B01-B11。

原因：把施工方没有手机/未来样本当出包前置，会造成永远无法交付；反过来把工程成功当自然成功也会产生假完成。

涉及文件：`EXECUTION_POLICY.json`, `DELIVERY_AND_USER_REPORT_REVIEW.md`, `tools/r344/case_catalog.py`, `tools/r344/build_identity.py`。

处理：
- 签名工程验收完成即可交付APK并按序继续；USER_REPORT_PENDING与NOT_PROVEN分别保留。
- 收到用户报告后先核exact APK/source/snapshot再复核，不用220报告替222证明。
- 原PIT、冻结、证书、唯一DecisionGateEngine和SettlementEngine规则不放宽；独立DEV不依赖未获自然资格。
- 已签收批若被新报告推翻，固定旧ledger/acceptance及新报告原件，在最新合法累计源码建立有证据的新修订/revalidation周期；当前guard没有reopen命令，禁止手改旧状态冒充重验。

正验收：缺手机和自然未来样本时仍能完成适用工程门，交付诚实候选。

反验收：把fixture写成真机PASS、把自然待证写PROVEN、降低REAL门槛或捏造历史原件必须拒绝。

人工审查边界：运行资格代码必须由原正反测试和实际源码审查验证；合同字段不等于全程序形式化证明。

## CTRL-06 · 交付字节真实可读并保留未验项

适用：B01-B11。

原因：此前用户多次无法下载；上传/Actions有artifact不能等同已交付。

涉及文件：`tools/r342/release_delivery.py`, `tools/r341/publish_delivery_manifest.py`, `.github/workflows/build-apk.yml`, `DELIVERY_AND_USER_REPORT_REVIEW.md`。

处理：
- 先通过check，再由原发布owner发布；accept必须调用--received真实下载全部资产并重新核验。
- 给用户同SHA APK或仅包入该APK的ZIP，记录实际能用的交付入口；聊天转交与GitHub资产保持字节一致。
- 最终说明工程已验范围、用户报告待验与自然未证；下载失败保持明确未交付，不拿旧包代替。

正验收：已发布字节与本批source、APK、原件一致，用户可取得同字节文件。

反验收：404/空包/网页HTML冒APK/哈希不匹配/旧版本链接不能签收交付。

## B01-CTRL-01 · 按真实冻结96ID验证报告

适用：B01。

原因：222正式run46597616233在b01_report_cases.py:40错误要求连续RSEC001..096；真实96 ID非连续且含301..324。

涉及文件：`tools/r344/b01_report_cases.py`, `candidates/B01_CHECK_IDENTITIES.patch`, `coverage/CHECK_RESPONSIBILITY.json`。

处理：
- 从已验封的原coverage/CHECK_RESPONSIBILITY.json读取check_id精确集合，验证原文件SHA、数量、唯一性。
- 保留原应用目录与每项检查；不能跳过身份检查或改应用ID迎合脚本。
- 候选仅为本批工具修复，须在准确source应用后以新runner身份完整重跑。

正验收：新220原件的实际96ID以及222保持不变的注册表一致，通过身份集合检查。

反验收：缺项、额外项、等数量换号、连续fake001..096、注册表篡改均失败；读取通过不把018业务失败改PASS。

## B01-CTRL-02 · 受控处理固定工具链新版本提醒

适用：B01。

原因：222 R27 run46597616247的host/JUnit通过；lint在固定Gradle8.14.6的新8.14.8提醒处判error，emulator因此跳过。

涉及文件：`app/build.gradle`, `gradle/wrapper/gradle-wrapper.properties`, `.github/workflows/r27.yml`, `app/lint.xml`。

处理：
- 先核原lint XML中确切issue ID/路径/严重度。仅工具版本提醒可作受控warning，并继续固定版本及下载SHA。
- 若选择升级只改本次确切工具链并跑兼容验证；不能关闭所有lint、abortOnError=false或以baseline掩盖新错误。
- 修工具后重跑本批真正被跳过的Android验证，不能沿用host绿色签收整批。

正验收：相同固定工具链可重复构建；产品lint/native检查继续执行并保留结果。

反验收：注入真实资源/权限/代码lint错误仍失败；只把整门关闭的修改被拒绝。
