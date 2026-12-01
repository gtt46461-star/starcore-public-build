# 全部逐批施工合订本 · 修订4

按 B00 至 B11 查阅每卡原因、施工方法、验收与精确文件范围。当前施工是 B01。执行入口见 [CODEX_EXECUTE.md](CODEX_EXECUTE.md)。

# B00 · 锁定211底座、保全已有效功能与构建身份

原卡：R344-001, R344-002。前批：已核历史基线。当前状态：**原工程范围已核保留**。

执行器：`tools/r344/verify_211.py`；状态：`EXISTING_REVERIFY_AND_REPAIR`。后续runner路径是本批必须创建/接入的明确目标，不表示文件已经存在。

共用签收顺序见 [CODEX_EXECUTE](CODEX_EXECUTE.md)。本批全部原卡及适用控制通过、同签名APK真实发布读回后才可accept。用户手机报告和自然证据另列待验，不替代本批工程证据。
## B00：保留已经形成的工程基线，不把全部业务宣布完成

### R344-001：源码、安装、签名与计划身份

**确认结果。** 220 的 source 为 `fca1560f941925e306a2a621e71edab0c353e1ea`，APK SHA 为 `eae8de644abf813991ae46bd84a30ac963a98cdb8dc44207e344c295c7206fc9`；用户新报告的 verifiedInstallation 与之精确一致。已核原工程包中同 source/APK 的覆盖安装、UID 保留、升级行读回、4 次报告、取消与跨 UID 分享记录。B00 按这些原有工程范围继承，不能据此宣称 B01—B11 完成。

**涉及文件。** `release/field211_plan_binding.json`、`release/release_manifest.json`、`tools/r344/build_identity.py`、`tools/r344/prepare_field_batch.py`、`tools/r342/release_delivery.py`。

**施工方法。** 不重装211、不降级、不以 main 旧应用树替换当前代码。在220合法后代的唯一应用集成线上继续；原 c7fd 基础计划与旧211报告 hash 保留，新执行政策和220报告另列绑定，不能把旧构建回执改签成本修订。严格区分当前 `repairBatch=B01` 和兼容运输字段 `transportStage=B02`。

**验证。** 原件 SHA、来源、签名、包名及 APK 安装证明已交叉核实，详见 `audit/B00_ACCEPTED_BASELINE.json`。此记录不冒充本次重新执行 Android 构建，也不把旧1832项需求逐条改为完成。

### R344-002：继承有效修复、数学内核和原有数据能力

**原因与边界。** 原 plan/验收矩阵是冻结的合同，不是实时台账。以其 NOT_RUN 模板判断“所有代码没做过”，或以版本号判断“所有功能都做好了”，都会错。220真实改善为95项检查执行、1项读取错误；读取成功与业务PASS分开。

**涉及文件。** `tools/r344/verify_211.py`、`tools/r344/case_catalog.py`、`tools/r343/rebind_semantic_inputs.py`、`strategyv2/ReportSnapshotR30.java`、`ResearchWorkbenchRepositoryR30R1.java`、`strategyv2/ReportInlineBudgetR343.java`。Java简称均在 `app/src/main/java/com/ethk3/novaonepro/` 下。

**施工方法。** 保留原64文件继承核查、1407生产Java基线、1832需求和299历史卡的集合与旧证据；后代合法差异按实际方法记录。保留已经存在的数学计算、训练/演化入口、历史快照及旧有效图表，零“当前合格产物”不能被解释成“没有算法”。本批只继承已验证的底座与原件；后续每批重新验证其实际受影响范围。

**正反验收。** 原件集合/历史 ID 不丢失；旧有效输入输出回归。故意移除一个历史 ID、把候选分支的改动写成已交付、或拿旧173整文件覆盖后代，必须被拒绝。没有现场原库的部分保留真实待复核，不能恢复出不存在的原字节。

220 升级原件中数据库标识有 1 行，六类业务对象前像为 0 行。原有底座继续继承；非空对象升级保全由后续受影响批用本批相关的隔离数据读回。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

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

本批还必须完成 B01-CTRL-01 检查ID误报及 B01-CTRL-02 lint工具链策略。新增修订4 binding和严格ledger消费者也在本批接通，详见[执行链改造](PIPELINE_ADAPTATION.md)。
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

## 调度、诊断和升级验收

首先顺序验证并审查 [B01 报告语义候选](candidates/B01_REPORT_SEMANTICS.md)，局部正常样本必须读到 018，压力或取消按其场景合同判断。按 [跨分支正式发布核查](audit/DISPATCH_UPGRADE_REVIEW.md) 的 B01 行落实两端 SHA、非空升级前像、可恢复导出与 RSEC-018 正常及异常工况。按 [预检和恢复](GUARD_AND_CI_REV4.md) 将原签名工作流接上同一持久账本；在 B01 内验证并发、半途重试及已发布未落账。

### B01 / R344-004 — 区分单项超时、整作业取消和确定性依赖失败

在审计候选 0913044 的 `ReportReadContextCP4.runCheck` 中，单项定时器取消 `local/checkSignal`；用户取消整作业由另一 `cancellation` 传入。现有 `memo` 捕获 RuntimeException 后只检查整作业取消、关闭和线程中断。若依赖查询因单项定时器中断，它仍可写入失败 memo，同一片内下一检查会直接复用失败。220 的 RSEC-018 确有 20 秒超时；本代码路径属于 222 源码反例，不能据此把 220 其余 95 项归因于同一缺陷。

在 `memo` 的失败分支先识别本地/全局取消来源，再只向 memo 登记可重复的稳定错误。预算耗尽归属当前检查、依赖、切片和耗时，保留 SQL 原始原因。不得据异常类型一律重试，亦不得无限重试同一稳定错误。扩展 `ReportCheckSliceR344Test` 和 `tools/r344/b01_report_cases.py`：在同一个只读快照上让检查 A 的共享依赖首次使用局部时钟真实超时，给检查 B 独立预算后重入取得合法值，独立检查 C 正常；再用实际缺表让 A、B 共用一个确定错误指纹，工厂只调用一次。全局取消同时终止三者。收取同作业 `check-memo-retry.jsonl`，逐项记录实际调用次数、时限来源、检查 ID、原始异常指纹及终态。

正例和拒绝场景分开引用。正例引用该卡的 JSONL 观测，并对照真实输入和行数。拒绝场景保留独立的 `check-memo-retry-rejections.json`，收录输入、预期拒因、实际终态和对应观测行的哈希。

本卡签收原件。正例 `check-memo-retry.jsonl`。反例 `check-memo-retry-rejections.json`。由本批 runner 读回并校验内容。

### B01 / R344-005 — 不能把可恢复的检查当成已完成前缀永久跳过

候选 `ReportCatalogCP4.export` 在异常分支生成 READ_ERROR 后仍调用 `slice.append(resultLine)`；`ReportCheckSliceR344.next` 按 ID 复用已封存行，`restoreFailures` 恢复诊断元信息，未重算该行。整批切片可恢复，并不能证明正在计算的 RSEC-018 子段可恢复。将已完成前缀与当前同快照子段的续跑游标分开。游标至少绑定检查 ID、原查询版本、参数、源快照、输出原件校验和；成功或明确不可重试的结果才能进入稳定前缀。记录同快照有限重试预算，穷尽后发布带原始失败的诊断；未完成游标、截短或换源均不得升为成功。保留原已 READY 的报告和用户再次发起的干净作业。

在原 7 场景内选取同快照预算与进程恢复场景，记录 RSEC-017 成功、018 中段暂停、重启、018 复核、019 继续的顺序。恢复后应有 96 个唯一 ID，前缀不重算，018 只有一个最终结果；另测损坏游标、持续超时、取消和新作业。收取 `check-resume-transitions.jsonl`，并用实际导出的 catalog 对每个最终 ID 和原件 hash 回验。这里的两个 JSONL 是施工时应产生的观测原件，目前尚无对 222 的这项验收。

正例和拒绝场景分开引用。正例引用该卡的 JSONL 观测，并对照真实输入和行数。拒绝场景保留独立的 `check-resume-transitions-rejections.json`，收录输入、预期拒因、实际终态和对应观测行的哈希。

本卡签收原件。正例 `check-resume-transitions.jsonl`。反例 `check-resume-transitions-rejections.json`。由本批 runner 读回并校验内容。

本批修订4补充授权 REV4-B01-LINT-1 仅适用于 B01-CTRL-02 的八个 lint 源码位置，具体方法和继承流程见 [B01 lint 政策补充](B01_LINT_AMENDMENT.md)。

继承回归适配见 [B01 写入准入测试补充](B01_INHERITED_REGRESSION_AMENDMENT.md)。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

- `.github/workflows/r27.yml`
- `app/build.gradle`
- `app/build/generated/r967/semantic_manifest.json`
- `app/build/generated/source/r967/com/ethk3/novaonepro/ResearchSemanticsGeneratedR967.java`
- `app/lint.xml`
- `app/src/androidTest/java/com/ethk3/novaonepro/R341DatabaseTestCases.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/R344SignedReportPressureTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/ReportCheckSliceR344Test.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/ReportMetadataExportDeviceTest.java`
- `app/src/main/cpp/report_native_cp4.c`
- `app/src/main/java/com/ethk3/novaonepro/CheckpointAuditContinuationR343.java`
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
- `app/src/main/java/com/ethk3/novaonepro/SchemaDomainCoordinatorR926.java`
- `app/src/main/java/com/ethk3/novaonepro/ServiceHeartbeatStore.java`
- `app/src/main/java/com/ethk3/novaonepro/SoftwareAuditR925.java`
- `app/src/main/java/com/ethk3/novaonepro/StorageBudgetR31.java`
- `app/src/main/java/com/ethk3/novaonepro/StorageMaintenanceFileR82.java`
- `app/src/main/java/com/ethk3/novaonepro/WriterFaultSnapshotViewR343.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/QualityExperimentR341.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchRetentionR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchRetentionStoreR30.java`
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

本批发布沿用 B01 验证的签名调度、上一已签 APK 覆盖安装及持久 CHECK/accept，证据包含本批 run 与已签前批回执。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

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

本批发布沿用 B01 验证的签名调度、上一已签 APK 覆盖安装及持久 CHECK/accept，证据包含本批 run 与已签前批回执。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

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

本批发布沿用 B01 验证的签名调度、上一已签 APK 覆盖安装及持久 CHECK/accept，证据包含本批 run 与已签前批回执。

### B04 / R344-018 · 把采集、持久化回执和提交后工作拆开计时

220 报告 `runtime-observation.json` 的当前服务窗口记录 16 个计划槽、4 次唤醒、12 个漏槽。网络最大 762ms，ingest 最大 4149ms（3 个有值、1 个缺失），slotDelay 最大 5413ms。222 的 `AutoFetchService.runFetchChannelOnce` 在 `saveApiResultDraws(...)` 整体返回后才记 ingestMs。被包围的工作包括开奖回读、同步调用 `handleLatestDrawAfterSave`、`store.setStates` 和状态广播。这个数不能直接当 SQLite 持锁时间，也不能当开奖至结算耗时。220 与 222 的该类 Git blob 同为 `d66ed9b650201ecee81742f87343d1590b24bcc8`。

在现有 `fetchLoop → runFetchChannelOnce → saveApiResultDraws` 中为同一 round/issue 单独记录计划槽、唤醒、HTTP 完成、解码、写入排队、draw 提交返回、回读匹配、派发与后处理结束。继续使用 `FetchLedgerR925.observeDrawCommitReturnR341` 和已有开奖事务。服务处理接收端已经落盘且同 hash 的重放要复用回执。若事务返回未知，先查该 issue 和 hash。若提交成功后遥测/广播失败，只补该副作用。将非关键的诊断、300期倒计时历史读取及状态投影移到已有适当 worker，按 service generation 与 issue 合并；当前期可靠结算和下一期有期限的冻结请求在 durable readback 后立即交原 owner，进程恰在派发前退出须由既有持久待办/恢复扫描补上。单飞 HTTP、429/离线退避、实时优先仍生效。

本批 runner 应读回签名 APK 对应的回执。正例在模拟器可控数据源连续返回新期、同一期、跳期，另将后处理延迟 2500ms，逐期核对提交时刻与后处理时刻可分、重复响应只产生一份业务结果、历史补录不会伪造赛前冻结。反例分别注入写入前拒绝、提交后遥测失败、HTTP 429、停服及旧 generation 晚到。输出 targetSlots、wakes、earlyExplicitWakes、missed、未测、已提交、失败分母，核对 `targetSlots = wakes - earlyExplicitWakes + missed_tick`。无经证实的外部发布时间时只评估本地阶段；完整受控时钟夹具分别核对 1000ms 轮询、开奖到落库/结算 1000ms、合法请求至冻结 5000ms 的边界（阈值与阈值+1），自然手机成绩另计。原件名见本卡机器清单。

本卡签收原件。正例 `b04-round-clock-positive.json`。反例 `b04-round-clock-negative.json`。由本批 runner 读回并校验内容。

### B04 / R344-019 · 补入真正执行动作排名和稳定度计算的入口

`runtime-opportunity-cohort.json` 为有边界的诊断样本，30 个已开奖可评估目标中，赛前 canonical 为 0；另有 1 个未观测到开奖的目标 202612010447，它有 3 次尝试，最终 EXPIRED。其请求和这 30 个目标须分开计数，不能写成“30 次请求全部超时”。报告没有给出该次超时落在哪个排名子段。

精确修改 `app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java` 的五参 `runR36` 和 `buildRankedActionStage`。220 与 222 的该类 Git blob 均为 `b4109e8a7ef2fa43740f868765a0ae452771a22d`。外层已有 `ACTION_BUILD_FUNNEL_META_RANK` 汇总 trace。内层有两个 `V51RankStabilityEngine.evaluate` 调用，其中有效证书分支直接 return、常规分支只在 evaluate 后 checkpoint。将现有 trace 传给该方法，分别记录 meta、rank、证书准备、两个互斥分支实际执行的稳定度开闭及取消原因；用同一请求/租约标识和单调时钟，在异常路径也关闭本次已打开的 span。父子 span 是包含关系，勿相加充作请求总耗时。该源码必须列入此卡及 B04 可改文件。稳定度依赖本期 rankOne 和 1200 动作，不能直接复用上一期稳定度。仅将经剖析且与当前输入可分离的重工作外移，缓存依赖须校验原模型/历史/action hash。保留 1200 枚举、唯一 DecisionGate 和当前证书语义。

正例分别以已有资格夹具和未取得该资格的基础路径，从正式预测入口请求同一冻结输入，逐项比对修前修后 rankOne、动作空间、稳定度结果及冻结 hash 的非时间业务字段；各分支恰有一个有效稳定度 span。反例注入超时、旧租约、输入换 hash、开奖先于提交，各自保留最早失败 stage，不产生新的合法赛前 canonical；已提交后重试读回相同原件。数据库夹具/调试 APK 只证明相应代码行为，签名客户端再验真实入口和回执，证书与自然成绩仍按 B09 原合同。

本卡签收原件。正例 `b04-ranked-stage-positive.json`。反例 `b04-ranked-stage-negative.json`。由本批 runner 读回并校验内容。

### B04 / R344-020 · 用退到桌面后的业务原件验证后台

`runtime-observation-backgroundRuntimeCapabilityR31.txt` 显示后台能力就绪，24h/72h 都是 NOT_RUN；恢复状态为 CONTROL_REQUESTED_AWAITING_PROGRESS。222 已有 `AutoFetchService.startWorkR3610OffMain` 安排循环，`RecoveryCoordinatorR815.observeBusinessCommit` 已按数据库、release、source、process、boot 和恢复申请后的单调时钟读 CANONICAL/SETTLED。后者的单条事件可证明首次恢复，不能用来证明每期两个业务阶段或 24h 连续运行。复用此读回，不另加后台服务、闹钟、永久唤醒锁或 UI 启动训练入口。

从同签名 APK 正常设置启用服务后退至桌面；记录 Activity 不可见时间和每次切换，整个取样区间不得再进 Activity 打开图表或点击刷新。通过受控数据源提供连续期且存在合法赛前输入，按 issue 列出源提交、冻结、开奖、唯一结算及属于同 scope 的回执；另列缺输入、超期及下一步 owner。比较服务未退出和服务进程受系统终止后可恢复两条路径；隔离模拟器中终止 PID 并核对 PID/epoch 变化，不将显式 force-stop 当普通系统回收。真正重启跨启动时保留旧窗口原件、以新 boot 建新窗口。反例让心跳继续而阻断冻结/结算、让控制请求返回却无后续提交、手动停用服务再发旧回调，三者均不能签业务连续。晚于重新打开 Activity 才产生的事件单列，不补记到后台区间。无需用户手机才能完成这些工程用例。

本卡签收原件。正例 `b04-no-ui-progress-positive.json`。反例 `b04-no-ui-progress-negative.json`。由本批 runner 读回并校验内容。

### B04 / R344-023 · 三条 drain 入口统一缺原件语义，并验证候选能继续服务后续期

`SettlementCoordinatorR815` 在 220、222 的 Git blob 都是 `893c456764896444edb98e5b078241add46b8c4e`。`drainReadyPredraw`、`drainPredrawBacklog`、供 `drainCurrent/drainBacklog` 共享的 `drain` 都把 draw==null 与 !draw.isValid() 送入 `markInvalidDrawTerminal`。原候选 d048f1d 只覆盖第一处。第一处的 SELECT 本身 INNER JOIN 干净开奖行，因此“从建立任务起一直缺源”通常不会进入该分支，需复现选中与随后回读之间的原件撤回/原件变化。另两种筛选不具备同样的 source JOIN。`SettlementEngine.drainSettlementTasksR36` 也保留经 drainBacklog 的兼容入口。现有候选测试直接调用 classify，无法证明各 drain 入口能正确结算。

在上述三个入口一致区分 `SOURCE_MISSING`、读取异常、真实无效原件及可验证的同 hash 原件；依原 lease/owner/hash/version 决定处置。缺原件保留业务义务、原 attempts 与原冻结引用；按有界下一检查时间或本轮游标让过该项，让已就绪的别期有机会运行。现有 `markRetry` 可按尝试次数走 FAILED_TERMINAL，不能借普通执行失败累加来处理“等原件”。旧候选的 `classifyUnresolvedLiveRetries` 只写 last_error，不能充当原件恢复、过期租约接管或本轮公平调度。原件重新可读后严格验证 issue、draw_hash 和早于开奖的原冻结，进入原唯一结算事务。若 source 已变或存在冲突，留存原始证据和冲突，不能用新 hash 覆盖旧义务。已签终态的历史修复仅走原审计恢复合同。

在本批 Android 原生库分别从 supervisor、BACKLOG 兼容入口和当前期入口跑测试。构造 A（先建任务，后缺 draw 或选中后撤回）、B（两份合法原件齐全）及 C（活跃 lease）。一次有界 drain 后 B 正常完成，A 保持可恢复，C 的 owner/generation 不变；超过普通失败次数继续观察，A 不被终结。恢复 A 的同 hash 原件和原冻结后恰好一次 COMPLETED，再次 drain 不增标签、反馈或 REAL 次数。反例用冲突 draw、晚于开奖的伪冻结、损坏 payload、提交后进程死亡，检查同一事务原件、既有终态及重启后幂等回读。分列“正等来源”“已校验无赛前冻结”“历史完成”“有冲突”，不能把 220 retained 全表的 217 个未终态直接当作本版本漏结算数。

本卡签收原件。正例 `b04-drain-source-positive.json`。反例 `b04-drain-source-negative.json`。由本批 runner 读回并校验内容。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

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
- `app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java`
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

本批发布沿用 B01 验证的签名调度、上一已签 APK 覆盖安装及持久 CHECK/accept，证据包含本批 run 与已签前批回执。

### B05 · R344-028 家族创建与原件依赖

`r952/ModernFamilyFactoryCP12.java::maintain/prepare/register` 负责 CREATE。原子目录已核验的 data-only 家族可从自己的游标前进。需要教师、绑定或历史覆盖的家族保留原条件和下一可重试状态。区分轮盘登记、创建 AST 的 PROPOSED、Director 提交 REGISTERED 三步。已保存提案恢复时核对原 AST、source hash 和 selection boundary。沿 `ResearchDirectorR952.commitPreparedCandidateCP5` 的注册事务检查子 ID 和唯一 TRAIN 主键。本批签收至合法注册并入队，B06 接手训练。

正例在隔离工程库同时放入一个教师受阻的家族、一个可构造的独立家族，轮转、在 PROPOSED 后杀进程、恢复；以 family/variant/source_hash 为键查到一份 AST、一条注册和一个初始训练任务。反例换 AST hash、缺合法历史或教师，核对相应行与重试原因，拒绝伪教师或改写旧候选。

本卡签收原件。正例 `field211-b05-family-resume-valid.json`。反例 `field211-b05-family-resume-reject.json`。由本批 runner 读回并校验内容。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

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

本批发布沿用 B01 验证的签名调度、上一已签 APK 覆盖安装及持久 CHECK/accept，证据包含本批 run 与已签前批回执。

### B06 · R344-031 训练应能走到开发产物

沿 `TrainingRecoveryR343.verifyAndResume/commit`、`ResearchTrainingHookRegistryR952.drainTrainingSlotCP11/drainTrainingKindR65`、`DevelopmentProductionCP12.prepare/prepareBatch` 和 `DevelopmentTrainerCP9.step/restore`，记录每个合法后继在下一个有资源的原 TRAIN 槽是否实际领取，并以同一 candidate、action、protocol、input、cursor 读回。缺哪个资源记录哪个资源，后继 attempt=0 无法定位唯一原因。禁止扩大白名单或刷新旧失败记录。逐段核对租约、特征页、checkpoint、模型文件、开发收据和验证区间。同一训练重启后必须得到相同结果或原协议明示的误差范围。

正例分别走新任务、基础设施失败后的唯一后继。在特征页事务提交前后注入死亡、重试，验证原失败留存，一份模型及匹配的开发收据可重新打开。反例更换输入/协议、训练特征跨越目标期、混入验证标签、将开发验证计入自然未来或把旧 POST_TRAIN 计现代 TRAIN 均拒绝。测试在原协议划分的开发前缀内扰动截止之后的数据，要求截止之前已固定的特征、决策与输入哈希不变；标签进入其合法角色后，允许后续评价变化。

本卡签收原件。正例 `field211-b06-train-lineage-valid.json`。反例 `field211-b06-train-lineage-reject.json`。由本批 runner 读回并校验内容。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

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

本批发布沿用 B01 验证的签名调度、上一已签 APK 覆盖安装及持久 CHECK/accept，证据包含本批 run 与已签前批回执。

### B07 · R344-032 新家族和非 CREATE 演化应分别验证

`EvolutionControllerR952.claimEvolution` 的 SQL 明确排除 CREATE 及已有 family_creation 的动作。故其 registry 修复可改善非 CREATE 演化，对本报告 7 个 CREATE 不构成已证原因。先沿 B05/B06 的家族创建、报名与开发原件复核，再独立覆盖非 CREATE 动作的 durable proposal、图编译、真实子代、父代和训练入队。适用时由 `CreationChangeKindR343.receipt/shapeObject` 读出参数/来源改动与未验证的结构变化；固定双专家融合另需验证两位真实冻结父代及对应模型。对已合法的图级候选执行精确 registry 读取，对需要搜索的算子保留原范围。

让原调度器在多轮预算下接收至少两类可执行的不同数学结构及一项参数对照。登记未入选、失败、无变化和资源等待。正例逐项还原家族 AST 的算子、输入原子、父代、训练协议、结构变更分型与训练读回。反例引入同结构不同窗口、可交换项换序、未注册原子、教师错位、重复 action；核实同源训练与出生计数幂等。工程夹具检验多类结构能够被执行，自然稳定性由独立未来机会检验。

本卡签收原件。正例 `field211-b07-creation-routes-valid.json`。反例 `field211-b07-creation-routes-reject.json`。由本批 runner 读回并校验内容。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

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

本批发布沿用 B01 验证的签名调度、上一已签 APK 覆盖安装及持久 CHECK/accept，证据包含本批 run 与已签前批回执。

### B08 · R344-037 研究图消费验收

`strategyv2/ResearchContextR30R1.appendAppliedR335/allocationReadbackR335` 对 R08/R09 的分配建议有可跟踪入口。用同一 source、role、dataset、run、frame、contract 做真连接，分别读回变动前、提交后及下一轮实际采用的预算或权重，并验证正负方向。图表分子仅取合同允许的正式产出或合法消费。对只读 FORMAL 视图保留 N/A，对有输入但投影为空、不同版本帧、NO_OP 和待生成数据分别给实因。满足展示的数据在离开页面、重启并回到页面后仍从同一原件得到。反例将旧帧换进新 run、将 CONFIRM 传入优化，要求消费拒绝，保留历史可读和原图。

本卡签收原件。正例 `field211-b08-next-use-valid.json`。反例 `field211-b08-next-use-reject.json`。由本批 runner 读回并校验内容。

### B08 / R344-039 — 47 个入口、可绘数据、实际绘制与研究消费分别验收

已对比 220 与 222 的 `ChartsActivityR83`、`ResearchWorkbenchActivityR30R1`、`ResearchVisualDataR82` 和 `r952/ResearchChartViewR82`，上述四文件内容相同。实际路径是旧页 `ChartsActivityR83.load → addPanel` 与三组研究页 `ResearchWorkbenchActivityR30R1.load → addPanel`，最终交 `ResearchChartViewR82.onDraw`。旧页遇到任意非空 points/edges/轴就累计“有绘图数据”，而窗口仅对非 STATUS 且 HAS_DATA 挂载图形；即使挂载，onDraw 仍可局部失败。具体反例：只有区间、无中心值的 LINE，transport 接受有限 lower/upper，实际绘制会跳过非有限 value；edges 存在、points 为空的 GRAPH 会先画空态；仅 expected 有限的 TRIPLE 是绘图器支持的合法序列，transport 当前又漏判。对 220 的 28 行保留缓存不能反推此类手机虚增的张数，也不能凭经验补写“旧8图”的稳定 ID。

按图形 kind 共用可绘性判定。LINE 等普通点要求实际能绘的值，CANDLE 核对 close/open/上下界，TRIPLE/LINE3 独立识别三种可绘列，HEATMAP 核轴/单元且未知仍是未知，GRAPH 统计可绘节点和两端均存在的边。数值与拓扑分别计数。旧页汇总在接受当前 epoch 的 UI 更新时按同一规则计算；单图异常保留原因。两页均用注册 ID 绑定原 frame/hash。若输出实际绘制成功，必须来自同一帧有有效几何元素的 onDraw 结果；未展示的屏外项记未观察，生成报告不打开界面、不触发训练。按页分别核对 29 个旧注册项（含 status 状态卡）与 18 个 R01–R18，核对注册集合并逐项测试状态，适用的图才要求几何渲染。保留全部旧入口和交互；有原帧的旧图保存对应 ID、hash、点击样本和截图，缺历史身份单列，禁止凭名称认领旧8图。生产消费有效性仍由 R344-036/037 的原事务回执判定，R11/R14/R18 读正式结果保持只读。

同时修 `ResearchTablesActivityR31`。现有 `ResearchTableAdaptersR30R1.readPageR31` 会在 524288 字节页预算、262144 字节单元上限或首行错误时返回可变 nextOffset；上一页固定减 20。举例：固定快照中首 7 行能放入同一页，第 8 行会超页，下一页从 7 开始；若该页容纳 20 行，第三页从 27 开始。若第二页仅能容纳 4 行，第三页从 11 开始，此时“上一页”应返回 7，当前实现返回 0。按表 ID 和实际过滤条件记录已访问页起点；切换表或筛选后清空导航记录，按原每请求 SQL 快照说明源变更，避免把多页误写成一个冻结快照。保留同一 SQL 的总数、首行错误定位、跳过超限原件和屏蔽过期回调。

使用本批原 native/host 测试入口与 `b08_matrix_cases.py`。模拟器走两页真实导航，覆盖上述 LINE/GRAPH/TRIPLE、K 线少一列、有限零值、合法负值、时间超限、历史帧、单图异常、切组晚到、点击详情；将 `chart-ui-frames.jsonl` 和带真实截图 hash 的文件清单关联，只读验证原始表行数/水位无副作用。用 SQLite 构造 7/4/后续的分页及首行超限，保存 `table-page-navigation.jsonl`，断言 0→7→11→7→0，过滤后起点为 0。所有夹具仅作工程证据。B08 精确白名单追加两页 Activity、Panel 的 owner 和绘制类，已有的表 Activity/adapter 保留。

正例和拒绝场景分开引用。正例引用该卡的 JSONL 观测，并对照真实输入和行数。拒绝场景保留独立的 `chart-ui-frames-rejections.json`，收录输入、预期拒因、实际终态和对应观测行的哈希。

本卡签收原件。正例 `chart-ui-frames.jsonl`、`table-page-navigation.jsonl`。反例 `chart-ui-frames-rejections.json`。由本批 runner 读回并校验内容。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

- `app/src/androidTest/java/com/ethk3/novaonepro/R344B08MatrixNativeTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344ConfirmationProjectionTest.java`
- `app/src/androidTest/java/com/ethk3/novaonepro/strategyv2/R344SettlementProjectionTest.java`
- `app/src/main/java/com/ethk3/novaonepro/ChartsActivityR83.java`
- `app/src/main/java/com/ethk3/novaonepro/ChartsRepositoryR27.java`
- `app/src/main/java/com/ethk3/novaonepro/MatrixSnapshotFeedbackR930.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchMainlineContributionAuditR922.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchTablesActivityR31.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchVisualDataR82.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchWorkbenchActivityR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchWorkbenchRepositoryR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchChartViewR82.java`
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

**状态：EXISTING_FACTORY_NEEDS_CURRENT_SOURCE_EXECUTION。** 220 overallAcceptance=FAIL_RECORDED_METRICS、naturalQuality=NOT_PROVEN；同一44行的 r31Evaluation.status 中38 UNKNOWN_SOURCE_MISSING、3 INSUFFICIENT_ZERO_SAMPLES、2 MEASURED_REQUIRES_VALIDATION、1 NOT_PROVEN_NOT_NATURAL_ROLE。risk registry读取REGISTRY_READ_FAILED，validationPassed=null，不得当验证失败或通过的确定值。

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

本批发布沿用 B01 验证的签名调度、上一已签 APK 覆盖安装及持久 CHECK/accept，证据包含本批 run 与已签前批回执。

### B09 · R344-043 主链证书需要验证到实际结算

在隔离工程库从既有 R929 发布者运行到 `V51RuntimeOrchestrator.runR36/buildRankedActionStage`、`UnifiedResearchChoiceR932.freeze`、`CertifiedPredictionR974.prepare/evaluate`、`V51CandidateRealGateR915.evaluate/verifyAuthorized`、`DecisionGateEngine.decideV51B12`、`CertifiedPredictionR974.beforeInsert` 和 `SettlementEngine.settleFastByLatestDraw`。合法 exact proof 进入已存在的 CONTROLLED_PROBE 流程，需核实原签名授权通过、赛前唯一 K3 已提交、同一期开奖后同一张真实类型工程交易只结算一次。采用隔离工程身份，工程交易不进入自然证据或生产账本。不得启用全局 R35 常量或直接往 REAL 表填行。

以冻结前晚到、窗口外证书、错 selector、撤销、号码重复、目标期开奖后重放、两个合资格候选竞争同一期、同期开奖重复送达及进程重启做反例。原有资格和冲突规则决定是否授权。核对最终出手期号、评价分母、唯一交易标识、结算结果、影子分账和拒绝原因。原 B09 证书 raw CAL 及 registry 正反验收继续执行。

本卡签收原件。正例 `field211-b09-mainline-settle-valid.json`、`field211-b09-registry-valid.json`。反例 `field211-b09-mainline-settle-reject.json`、`field211-b09-registry-errors.json`。由本批 runner 读回并校验内容。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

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

本批发布沿用 B01 验证的签名调度、上一已签 APK 覆盖安装及持久 CHECK/accept，证据包含本批 run 与已签前批回执。

### B10 / R344-045 — 44 指标需要覆盖真正计算位置

在 220 与 222 同一份 `strategyv2/MetricEvaluatorR29.timeline` 中，M05 在 event_id 去重及 issue 归并之前递增 missingDurable 与 pendingTargets，输出字段却声称按目标期计数。同一缺失回执重复两次即可把 1 个目标显示成 2；在同一期多个重试同时包含缺失和有效证据时，任一缺失还会清空整个窗口 value。机会行挑选条件也可能由缺 deadline、较早 frozen 的另一行覆盖有 deadline 的行。修订3 B10 白名单只有定义、对象索引、报告章节，没有该 evaluator 的精确路径。

在 evaluator 先按已绑定的源、事件角色及真实 event ID 去重，再按同一机会键归并，分别输出 attempt 计数与独立目标期计数。用原有合法截止、冻结及持久化时间计算一次该期状态；不把一个重试的阶段嫁接到另一重试。冲突截止/身份、全缺提交后时间、尚未到期单列；同一明确截止且已有一份精确合法准时冻结的期，不因后续冗余重试缺提交时刻而丢掉既有成功证据。只有数据库中已登记截止的分母和完整外部日历分母分别披露，未验证全日历时只发布可解释的观测及界限。

`R344B10CoverageContractTest` / `R344B10CoverageNativeTest` 加入同一事件重复、同一期两重试、同一期 3 个冲突截止、未来尚未到期、全无耐久回执、合法准时/迟到边界的固定记录；正序/倒序/乱序输出一致。复算分子、期数、重试数和状态，与导出 JSON/可读报告对照，留存 `m05-opportunity-reconciliation.jsonl`。同样检查 96 检查、44 指标中的精确 ID 集，缺一行并复制另一行须失败；不得把 source 图表状态、模拟夹具或 0/0 写作自然质量 PASS。

### B10 · R344-045 同一 44 指标的两层结果

对每个 metric ID 保存 `metricResults[i].status` 与 `metricResults[i].r31Evaluation.status`、定义版本、role、分母及来源。220 顶层为 35 项 INSUFFICIENT、5 项 RECORDED_UNVALIDATED、其余 BLOCKED、UNKNOWN_SOURCE_MISSING、NOT_DEPLOYED、UNKNOWN_STALE_SYNTHETIC_SOURCE 各 1；同一 44 行的 R31 评价为 38 项 UNKNOWN_SOURCE_MISSING、3 项 INSUFFICIENT_ZERO_SAMPLES、2 项 MEASURED_REQUIRES_VALIDATION、1 项 NOT_PROVEN_NOT_NATURAL_ROLE。M06 顶层有未验证记录且 R31 同期样本为 0，两值须同时展示。正例逐 ID 复算两种直方图并校验总数各 44。反例交换两个状态、删掉一层、重复一个 ID 替换另一个、将缺分母转零或把工程回放计自然资格，都必须返回具体 ID 和字段。新版本按自身原件重算，无义务复制 220 的数值。

正例和拒绝场景分开引用。正例引用该卡的 JSONL 观测，并对照真实输入和行数。拒绝场景保留独立的 `m05-opportunity-reconciliation-rejections.json`，收录输入、预期拒因、实际终态和对应观测行的哈希。

本卡签收原件。正例 `field211-b10-metric-layers-valid.json`、`m05-opportunity-reconciliation.jsonl`。反例 `field211-b10-metric-layers-reject.json`、`m05-opportunity-reconciliation-rejections.json`。由本批 runner 读回并校验内容。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

- `app/src/androidTest/java/com/ethk3/novaonepro/R344B10CoverageNativeTest.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportCheckRegistryCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MetricDefinitionsR29.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MetricEvaluatorR29.java`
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

逐批逐份核正式调度 SHA、前一个可安装 APK 与实际资产读回，运行 [跨分支正式发布核查](audit/DISPATCH_UPGRADE_REVIEW.md) 中同名同字节续传、异字节阻断与签收中断恢复反例。

本批发布沿用 B01 验证的签名调度、上一已签 APK 覆盖安装及持久 CHECK/accept，证据包含本批 run 与已签前批回执。

## 本批精确文件白名单

共同交付文件见 EXECUTION_POLICY.commonDeliveryFiles。逐方法说明本卡改动或保全依据。

- `.github/workflows/build-apk.yml`
- `app/src/androidTest/java/com/ethk3/novaonepro/R344B11DeliveryNativeTest.java`
- `app/src/test/java/com/ethk3/novaonepro/R344B11DeliveryContractTest.java`
- `tools/r33/package_ci_candidate.py`
- `tools/r33/run_release_build.py`
- `tools/r341/publish_delivery_manifest.py`
- `tools/r342/release_delivery.py`
- `tools/r343/prepare_field_batch.py`
- `tools/r344/b11_delivery_cases.py`
