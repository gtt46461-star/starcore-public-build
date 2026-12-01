# B00、B01、B10、B11 的逐卡施工补充

本文件使用 2026-12-01 用户新提交的 220 版诊断包，以及已安装 220 与审计源码 222 的实际差异。旧卡标题中的旧数值只标识原问题，最新状态以本文件和 `audit/REPORT_220_VERIFIED.json` 为准。所有路径均相对应用源码根目录；旧修订2合同中的保全和反例继续生效。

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

## B01 补充执行缺陷：在本批修复验收工具

### B01-CTRL-01：96检查编号错误

222正式签名run `46597616233` 的第18步在 `tools/r344/b01_report_cases.py:40` 报 `B01_REPORT_CHECK_IDENTITIES`。该方法错用 `RSEC-001` 到 `RSEC-096` 连续集合；实际冻结96项含 `RSEC-301`—`RSEC-324`，且低位号有空缺。220/222应用 `ReportCheckRegistryCP12.java` 内容相同，编号与冻结目录和新报告一致。

本修订附 `candidates/B01_CHECK_IDENTITIES.patch`，只改验收方法，从冻结 `coverage/CHECK_RESPONSIBILITY.json` 读取精确集合并校验其SHA、96项数量和唯一性。准确before hash上 `git apply --check` 后才能用；后代有改动则做同方法三方审查。反例包括缺一项、重复注册、同数目错编号、伪连续001—096以及注册表字节变化。不能删身份检查或改app枚举来使测试变绿。

### B01-CTRL-02：工具版本提示不应成为随机的功能失败

同源R27 run `46597616247` 中host/JUnit已过，lint因Gradle 8.14.6与探测到的8.14.8版本提示触发error。修改点是该source的Gradle/lint配置及workflow，不是产品运行逻辑。先核 `lint-results-*.xml` 的issue ID、位置和严重度；若仅固定工具链的在线新版本提醒，则只为该确切提示配置受控warning，并继续固定下载SHA与实际版本。不得笼统关闭lint、`abortOnError=false`、生成整份baseline吞掉新错误，或顺手升级全部依赖。若选择升级Gradle，必须独立说明兼容性和重跑原构建/测试，仍留在B01。

## B10：R344-045 全量覆盖与有效数据判定

**新证据。** 44指标为35 INSUFFICIENT、5 RECORDED_UNVALIDATED、1 BLOCKED、1 UNKNOWN_SOURCE_MISSING、1 NOT_DEPLOYED、1 UNKNOWN_STALE_SYNTHETIC_SOURCE。96检查已执行95，并不是44指标已经通过。20矩阵静态注册完整也不等于20矩阵有运行快照或动作消费。

**涉及文件/方法。** `strategyv2/MetricDefinitionsR29.java`、`strategyv2/ReportR29.java`、`strategyv2/ReportObjectIndexR30.java`，实际projection owner、`ReportCheckRegistryCP12.java`、`tools/r344/case_catalog.py`、新建 `tools/r344/b10_coverage_cases.py` 与其调用的host/native验证文件。

**施工。** 全量精确集合覆盖96检查、44指标、18新增研究对象合同、20矩阵和原历史需求/卡。每条列数据owner、SQL或原件路径、计数口径、current/retained/future分层、上游ID和真实状态；指标先验证来源与语义，再判断样本是否够和自然质量，不由REGISTERED/EXECUTED直接推出PASS。B01—B09每个最终patch按hash核在累计source，使用对应生产入口回归，解决缺边/旧别名/对象投影与动作回执不一致。

**验收。** 0样本、陈旧合成源、未部署、原件缺失、失败、真实充足样本分别输出正确状态；模拟未来泄漏样本必须拒绝。无依据历史PASS必须拦截。缺自然未来样本保留INSUFFICIENT/NOT_PROVEN并可交付工程APK；它不允许REAL资格提升。工程验收要求所有覆盖关系和计算/分型规则已实际跑通，不要求靠伪数据把44个自然指标刷成PASS。

## B11：R344-046 最终累计源码和可取得APK

**涉及文件。** `tools/r344/prepare_field_batch.py`、`tools/r344/build_identity.py`、`tools/r344/case_catalog.py`、新建 `tools/r344/b11_delivery_cases.py`、`tools/r33/run_release_build.py`、`tools/r33/package_ci_candidate.py`、`tools/r342/release_delivery.py`、`tools/r341/publish_delivery_manifest.py`、`.github/workflows/build-apk.yml`。

**施工。** 只在B10工程已签收后进入；核全部12批链、最终累计diff和每卡最终owner，不把“有候选branch”当已合入。原签名release通过实际构建、覆盖安装保全、report UI与SAF外部读取、原件内容验证、签名/APK嵌入身份和发布后二次下载字节验证，形成最终安装包及源码/测试原件。版本由原事务工具按实际已安装/最高发布/当前源码最大值推进，不能重复占号或复用旧APK改名。

**交付。** 发布链接之外，按用户能取得的渠道提供同SHA APK或仅含该APK的ZIP。逐一说明最终工程通过范围、待用户新报告项目、自然质量状态与确实缺失的外部历史原件。用户负责安装导出检测报告；收到后验证exact APK/source再复核每项。用户尚未导出或执行环境无真机，不否决工程APK交付；发布/下载本身失败则必须明确是交付未闭合。

**最终反例。** 缺任一批签收、错源码/版本/证书、ZIP改字节、旧APK冒名、报告属于别版、最后一批一次勾完前面未做卡、清库绕过保全，全部拒绝。自然质量不能由工程签收工具标PROVEN；不承诺未来胜率或每轮模型必然进步。


本修订 B01 正常/异常读取、持久状态与 B10 双层指标的完整约束见 [B01](batches/B01.md) 和 [B10](batches/B10.md)；源文件、原件和工具均已落入本批。
