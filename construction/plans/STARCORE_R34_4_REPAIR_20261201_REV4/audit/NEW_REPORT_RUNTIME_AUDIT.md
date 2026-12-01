# 220 新报告：诊断完整性、存储、实时取号与结算专项复核

## 1. 证据身份与结论边界

本审计依据用户新提交的 `STARCORE-33704fa64b1fe64462d81b6700f7b0e3b94e85d4265.zip`。外 ZIP 为 19,650,830 字节，SHA-256 为 `adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf`。以下报告路径均相对于该 ZIP 解出的完整报告目录；源码路径均相对于仓库。

| 身份 | 实际值 |
|---|---|
| versionCode | `577311220` |
| sourceCommit | `fca1560f941925e306a2a621e71edab0c353e1ea` |
| APK SHA-256 | `eae8de644abf813991ae46bd84a30ac963a98cdb8dc44207e344c295c7206fc9` |
| APK 字节 | `29940896` |
| 签名证书 SHA-256 | `d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7` |
| SQL snapshot SHA-256 | `522c74c37b9675b67dcfedbfe3d97020429452f0bb77237ff8f04e3a825c68dc` |
| SQL snapshot 字节 | `5414551552` |
| 报告 profile | `COMPLETE_DIAGNOSTIC_R68` |
| 原始数据库/APK/模型随包状态 | `rawEvidenceIncluded=false`；`DIAGNOSTIC_ONLY / ORIGINAL_BYTES_NOT_INCLUDED` |

220 是本次用户报告的对象。后续源码 `0913044f00ad8696862f0e2a0cbe3caa1529b29e` 是对照对象，不能把它的候选修复写成已经运行在 220 手机上的结果，也不能以 220 的旧缺陷否定后续源码已经完成的修改。B01/222 的工程与设备结果须另行绑定对应冻结提交与 APK。

报告的 56 个载荷成员原件可核验；这份报告已经成功导出并提供了大量可用证据。`EXECUTED` 表示检查代码完成读取，不表示对应业务全部健康。缺少原始数据库的诊断包也不等于导出失败；缺失原件仅限制需要原始字节的复现路径。

## 2. 必须保留的真实进步

`catalog-*.jsonl` 的 96 个 `check_result` 中，220 为 **95 EXECUTED、1 READ_ERROR**；原 211 为 56 EXECUTED、40 READ_ERROR。原先大面积报告读取失败已有实质改善，不能归零重写。

`runtime-observation.json` 显示本次观测的关键 schema `READY@612ms`、research schema 已就绪、legacy `READY@684ms`。这与旧报告的慢初始化问题不同，不能继续把旧的 53.7 秒数值写成此次启动实测。后台权限观测为 `CAPABILITIES_READY_DEVICE_SOAK_NOT_VERIFIED`，具备电池豁免、精确闹钟、前台服务及通知能力。保留这些已实现机制；实际连续运行仍须独立验证。

旧方案 R344-006/R344-008 在 220 报告中仍暴露缺口，但当前源码已包含两项相关修改：`ServiceHeartbeatStore.BusinessTruth` 将完整 `observationScope` 直接 `trim()`，以及 `ReportAttachmentClosureCP12.snapshotAnchor()` 的独立 owner/native pin 证据链。它们应进入 B01 的逐例验证和 222 后验，不能无证删除或重新实现一套平行机制。

## 3. 逐项事实与归属

| 发现 | 新报告证据 | 判断及范围 | 归属 |
|---|---|---|---|
| 唯一检查仍中断 | `catalog-*.jsonl`：RSEC-018，`REPORT_CHECK_TIMEOUT`，`budgetMs=20000`，SQLite `SQLITE_INTERRUPT` | 已证实当前 220 的剩余读错误；不能写 96/96 完整 | R344-003、004、005；B01 |
| 结构化 scope 仍截断 | `runtime-observation.json.r341BusinessScope` 恰为 300 字符，截于 `databaseIdentity` 中间，不能解析成 JSON | 220 已证实；当前源码已有修复候选，待实际输出核验 | R344-006；B01 |
| 快照缺少当前 writer 同钟证明 | `source-manifest.json.mainWriterFaultsR342`：`UNKNOWN / SNAPSHOT_CLOCK_ANCHOR_UNAVAILABLE`，`producerPid/pending/admitting=null` | 不能从此快照证明当前 writer 健康或当前拥堵数量 | R344-008、022；B01/B04 |
| writer 历史原件暴露落盘欠缺 | 同对象 `historicalOriginalJson`：pending 9、drainFailures 6、readBackRows 0、`BLOCKED_STORAGE`、`BLOCKED_PROTECTED` | 是哈希核实的历史投影，明确 `NOT_CURRENT_MAIN_STATE`；可用于追溯，不能改称当前 pending 9 | R344-011、012、015、022；B02/B03/B04 |
| 大量空间仍由报告快照占用 | `STORAGE_CENSUS.txt`：总 regular-file bytes 31,905,593,869；5 个 report/retention snapshot 共 24,463,597,568 | 文件字节普查，非 RAM，亦非同时刻原子快照；需要按原件保管契约回收 | R344-009、010；B02 |
| 主库及非 draws 表仍大 | 同普查：main DB+sidecars 5,420,034,835；`DIAGNOSTIC_SCOPE.json` draws=5000，event=923708，deferred jobs=3365 | draws 上限不能证明全库有界；不得靠删原始证据消除表象 | R344-010、023；B02/B04 |
| 短窗口 1 秒节奏未满足 | `fetchCadenceR31`：targetSlots16、wakes4、missed_tick12；PREVIOUS_ingest5、PREVIOUS_slotDelay7 | 当前服务实例的短窗口，不能外推成全天 75% 丢期；未满足该窗调度目标属实 | R344-018；B04 |
| 取号后的写入仍受阻 | ingest 最大 4149ms，slotDelay 最大 5413ms；`fetchWriteError=COMPLETE:WRITE_REJECTED:BUSY_DEADLINE` | HTTP、调度、提交需分别测量；网络最大 762ms 不能解释全部 ingest 延迟 | R344-015、016、018、022；B03/B04 |
| 时间线观测落盘失败 | `timelineCommitObservations`：pending1，oldest8699ms；`TEMP_TIMEOUT / WAIT / ROLLED_BACK`，operation `R30_TIMELINE_COMMIT_OBSERVATIONS` | 不能把失败写入视为已持久化；也不能把 telemetry 失败直接等同主业务提交失败 | R344-011、012、015、022；B02/B03/B04 |
| 可执行冻结/结算链仍有缺口 | heartbeat：`NO_PREDRAW_CANONICAL_TERMINAL / FROZEN_OBSERVATION_MISSING`；SQL snapshot `r958_frozen_predraw=0` | 对这条冻结链有明确缺件；不得反推系统全部历史预测均不存在 | R344-019、023、031、043；B04/B06/B09 |
| 延迟证据积压仍在 | SQL snapshot deferred jobs：203 COMPLETED、1286 PENDING、1710 RETRY_WAIT、166 RUNNING，共3365 | 全库历史/当前混合；需按 release/owner/lease/issue 和下一重试时间复核；不能将3162非完成条目全部称作本版新积压 | R344-023；B04 |
| 后台运行尚不能按业务通过 | capability：24h/72h均NOT_RUN，owner projection missing；heartbeat最新取号与最后分析/结算水位明显分离 | 权限齐、进程活与业务链持续推进是三种证据；新进程 START_GRACE 不等于已死锁 | R344-017、020、021、023；B03/B04 |
| 原件验证还有缺口 | manifest：checkpoint103 verified/556 missing/19 byteVerificationNotRun；fault originals3214 verified/8374待预算；startup originals6附入/6待验证 | 保留 verified 事实；预算未读不写 corrupt/missing；不同历史后台审核批次不能相加 | R344-007、012、013、025、045；B01/B02/B05/B10 |

## 4. RSEC-018 必须怎样修：已有 LIMIT 120，不能再以“加 LIMIT”交差

### 4.1 已证调用链和原查询语义

220 的栈为：`ReportReadContextCP4.runCheck()` → `ReportCatalogCP4.export()` → `SoftwareAuditR925.reportSnapshotCP4()` → `RuntimeObservabilityR925.performanceSnapshotCP4()` → `RuntimeAttemptObservabilityR926.acceptanceWindowSnapshotCP4()`，在 cursor `moveToNext()` 发生中断。源码中最后两者约为 539 行与 239 行；行号随修订变化，以方法及冻结 SHA 为准。

`RuntimeAttemptObservabilityR926.ACCEPTANCE_WINDOW` 已先选 `event_type='REQUESTED'`、指定 `game_code`、`created_at>=since`、非空 attempt，按 attempt 分组计算 MAX(seq)，按 MAX(seq) 倒序 **LIMIT 120**，之后 LEFT JOIN timing，并查 REJECTED/CANONICAL 与 resource 状态。因此：

- 120 限制的是分组后的结果；分组之前的候选扫描、排序和关联查询访问仍可能很大。
- `since` 来自 `v57_runtime_epoch_r925` 的 **`epoch_id='release-'+BuildConfig.VERSION_CODE`**，不是任意最近一天。本报告 `release-577311220.started_at=1796109996768`。必须把 `release_code/epoch_id/started_at` 写入新查询证据；缺失时继续 `RELEASE_EPOCH_MISSING`，不得回退为“当前时间减一小时”。
- 原语义分母是最近的请求 attempt，失败、没有冻结/提交、没有资源回执、冷启动/重载样本都阻止通过；不能改成挑选120个成功样本。
- REJECTED/CANONICAL 相关子查询当前按 attempt 查全部事件，并不额外带本轮 since；资源子查询同理。优化时不得悄悄新增过滤而改变历史拒绝/资源失败语义。
- timing 表以 `target_issue` 为主键，**未证明 `(attempt_id,release_code)` 唯一**。原 LEFT JOIN 可能放大行数；不能用任意 `first()` 消除此现象并报告通过。实现应保存原行集等价结果，并将重复 timing 独立报为 `DUPLICATE_TIMING_FOR_ATTEMPT`，不允许重复正好凑足120而通过。

核对 220 与当前源码，这个查询及相关表定义未改变。现有事件索引只有 `(game_code,target_issue,seq)`、`(attempt_id,seq)`，资源索引有 `(attempt_id,started_at)`；timing 仅上述主键，本源码未见支持 `(attempt_id,release_code)` 或 `(release_code,sample_class,durable_at)` 的专用索引。报告中的 event 表约956,788,736字节，resource表61,272,064字节。**这些事实支持查询访问成本问题；尚无该手机本次 EXPLAIN/分阶段耗时，不能宣称已精确测出哪个子查询消耗了20秒。**

### 4.2 B01 具体实施顺序

1. 在 `RuntimeAttemptObservabilityR926` 为 `release_epoch`、`request_window`、`event_flags`、`resource_flags`、`timing_join` 输出分段耗时、行数、页数、查询方案摘要及取消位置。字段值记录于同一 snapshot/slice，不采读 live DB 填洞。先用原 SQL 在可控 SQLite 夹具产生基准结果。
2. 将 request window 改为按 `seq DESC` 的键集分页，页上限256，筛选条件保持原样，读到120个不同 attempt 或穷尽条件行后停止。每个 attempt 第一次出现的 seq 即该条件集合的 MAX(seq)，seq 为唯一主键，因此该序列严格等价于原 `GROUP BY attempt_id ORDER BY MAX(seq) DESC LIMIT 120`。跨页保存 `last_seq` 与已见 attempt；分页上限不得当作窗口完整证据。created_at 可乱序，不能用看到旧时间就提前结束。
3. 索引候选必须明示而非只写“加索引”：请求窗口可用部分覆盖索引 `ON v57_runtime_event_r926(game_code,seq DESC,created_at,attempt_id) WHERE event_type='REQUESTED' AND attempt_id<>''`；关联事件可评估 `(attempt_id,event_type)`；timing 需覆盖 `(attempt_id,release_code,sample_class)` 与采样统计 `(release_code,sample_class,durable_at DESC)`；resource 可评估 `(attempt_id,status)`。由实际 `EXPLAIN QUERY PLAN`、访问计数、增量空间和写放大决定最终保留的最小集合，不能全部盲加。
4. **索引建设本身是 B01 的受控依赖。** 不能在 `acceptanceWindowSnapshotCP4` 或报告只读连接中 CREATE，不能直接向 critical startup 追加一个需扫描近百万行的无界 DDL。先在大表夹具验证既有 schema-owner 的迁移执行、取消和恢复路径，再决定是否能安全在维护窗口建立；未证实安全就采用“同一冻结快照的窄列分页依赖制备 + 有界检查片段恢复”实现，不强行改 live DB。其分页 cursor、snapshot SHA、source SHA、release epoch、覆盖状态和结果 hash 必须持久化，未穷尽且不足120时只能 UNAVAILABLE/PENDING，绝不能 COMPLETE_120。任何依赖制备/新增索引必须在当前 B01 里做完并验收，不转去 B02/B03 施工来规避本批阻塞。
5. 对至多120个目标 attempt 分批取 event flags 与 resource flags，用同一快照聚合两种 flag，避免每行重复查同一表；保留“任一 rejected / 任一非 CANONICAL_COMMITTED 即失败”的规则及无 resource 为失败。按原 join 多重性验证 timing。live/snapshot 两个 `acceptanceWindow` 入口必须共用同一纯算法；不得只修报告展示而保留另一套判定。
6. `SoftwareAuditR925.reportSnapshotCP4()` 现有14个子段共享 RSEC-018 的20秒本地预算，`performanceSnapshotCP4()` 在上述窗口前还有两个 timing 查询。将各子段作为独立、可定位的依赖制备/格式化阶段，沿用 `ReportReadContextCP4.memo()` 或受控持久分片；memo key 至少含 snapshot SHA、release epoch、source、查询版本、参数。全局取消继续生效；某段失败保持该段原始失败证据及检查不完整，其他已成功片段可保留，不能吞错变健康。
7. `ReportReadContextCP4.memo()` 当前上限32且会缓存依赖失败引用；设计分片时应给出总依赖数并区分“本片预算取消可续跑”与“同一快照确定失败”。不得把14×96个 key 塞进32槽后产生新 READ_ERROR，不得用 memo 重用上一版本的结果，不得取消整个导出的取消控制。

工程退出条件：等价与反例用例全部通过、无 live 写入/水位越界、逐段耗时和查询方案可见、超时/取消能正确定位并续跑、同签名 APK 的模拟器大表报告不再由 RSEC-018 饥饿；用户新报告再验证手机侧结果。单纯把20秒改为60/180秒不是完成证据。

### 4.3 必须有的正反夹具

| 夹具 | 正确结果/所防止的伪通过 |
|---|---|
| 0、119、120、121个 distinct REQUESTED；跨页重复 attempt | 与原 request-window 行集相同；119不能通过；121取准确最新120 |
| created_at 与 seq 反序、混合 game、跨 release、空 attempt | 不按时间/issue猜边界；保留 epoch 精确下界；不混入别的 game |
| REQUESTED后拒绝、缺canonical、冷样本、recovered样本、缺resource、多resource中任一失败 | 均不能 COMPLETE_120；禁止成功样本选择偏差 |
| 一个attempt多 timing、部分release不符 | 不静默去重，不以重复凑120；报告真实重复问题 |
| ≥1,000,000事件、足够非REQUESTED大payload、REQUESTED稀疏、≥20,000 resource；分别无索引/候选索引 | 保存 `EXPLAIN QUERY PLAN`、读页/行/耗时/DB体积；证明改动处理的是访问成本，不是只测空库 |
| 小于120有效请求且海量历史、页间取消、进程死亡后续跑 | 必须完整穷尽或标未完成；cursor绑定同snapshot且严格递减；不丢行、不跨源续跑 |
| 索引建设中断/磁盘不足/写入竞争、memo槽满/依赖失败、用户取消 | 不中断业务 owner，不制造健康零，不吞原始错误；无证据时可交工程包但对应检查保持不完整 |

## 5. scope 与 writer 同钟证据：验现有修复，保留失败的诚实语义

R344-006 对 `ServiceHeartbeatStore.BusinessTruth`、`ReportExportServiceCP4`、`ReportJobJournalCP12.collectObservation()` 做全链用例：超过300字符的结构化 scope 经过持久化、重启、导出后能完整解析，source/release/process/boot/database/clock不丢失；允许普通UI说明继续有独立短文本上限。不能将 `UNRESOLVED` 改成猜测的 databaseIdentity。

R344-008 的实现点为 `ReportAttachmentClosureCP12.snapshotAnchor()`、`MainWriterFaultProjectionR342.fromSnapshot()`、`WriterFaultSnapshotViewR343.project()` 以及原 native snapshot pin 的生产者。现有独立 pin 要求 before/after owner pid/epoch/boot 不变、pin interval在独立观察包围中、snapshot SHA和database匹配、writer样本TTL完整覆盖pin窗口。正例输出只能是 `OBSERVED_AS_OF_SNAPSHOT_INTERVAL`，不是“此刻 live”。缺anchor、换pid、换boot、过期、sidecar hash损坏等反例继续 UNKNOWN，保留验证过的历史 original。

报告中 historical pending9/capacityLoss0 不能提升为当前值；当前 UNKNOWN 也不能据此写“队列已经清空”。新报告应同时提供 current/as-of/historical 三种明确边界与原始附件引用，不用一句“writer正常”代替。

## 6. 存储与原件：按依赖退役，不能以删数据实现达标

本次完整普查文件总量31.906GB，报告/retention snapshot的24.464GB占主要部分。5个快照大小为5,414,551,552、4,900,036,608、4,823,912,448、4,767,498,240、4,557,598,720字节。另有受保护旧备份1,336,883,259字节；它们不能因为大就删除。`runtime-observation.storageMaintenanceSummary.phase=NEVER_REQUESTED` 只说明该维护观测未记录请求，不应反推所有存储代码不存在。

B02 在 `ReportJobJournalCP12`/报告交付回执、`StorageCensusSU2`、`StoragePolicyR341`、`StorageGcR31`、`LegacyBackupCustodyR335` 的实际所有者中建立“快照→引用者→交付回执→保留原因→可退役证据”的清单。只有在无活跃报告/续跑/恢复/检查点依赖、需保存的原始数据已有校验与可恢复托管、回收前后二次核对身份时才退役。进行中的33704快照、唯一复现原件、未知引用、历史故障凭据不得按TTL一刀切。回收必须记录目录与文件身份、可退役证明、实际释放字节、失败原因；删除失败不报释放成功。

大表占用包括 deferred job 1,281,323,008字节、event 956,788,736字节、K3 action space 926,789,632字节、chart cache373,882,880字节。先区分不可变原始事件、仍被任务/pin引用的输入、可重建缓存和冗余衍生副本，分别设生命周期。不能删除 PIT、历史输入、成熟图表、矩阵、模型或既有有效策略；不能改变历史结果来把读数变小。draws只保留5000不是削减历史原件的授权。

原件审核的控制必须有类别：checkpoint missing556与19项预算未校验是两种状态；fault originals当前3214已校验、8374预算待验，历史后台7305/4283属于不同采样，不可相加或替代；startup原件12引用中6已附入6待验。无外部旧模型/备份原件只挂起对应旧资产恢复，新训练与当前工程路径可独立验证。补件既不能伪造，也不能被用来停止整批能完成的工程交付。

## 7. 实时、后台与结算的具体施工边界

### 7.1 B03先修调度/写入，再进入B04

在 `DatabaseCoordinator` 的 write-class/admission/deadline 分类、`DeferredEvidenceWriterR36`、writer/fault owner 中按原R344-015/016处理写入原因和公平性。当前`BUSY_DEADLINE`与telemetry `TEMP_TIMEOUT/WAIT/ROLLED_BACK`应分别保留，不能被汇总成一个“RESOURCE_QUEUE”而恢复错任务。调度必须提供业务关键写、故障回执、普通telemetry及研究任务的明示预算和互不饿死证据；故障留存不能与高频遥测共用一个满即丢的队列。只在B03改这类责任，不提前顺带改B06模型或B08图表。

### 7.2 B04拆开四个时点，核查短窗原因

修改入口为 `AutoFetchService` 的 `PollCadenceR31`、取号round及ingest回调，`strategyv2/IssueTimelineWriterR30.flushCommitted()` 与数据库写入回执。每期至少分离 `scheduled_slot/wake/http_response/draw_commit`，进一步连到 `freeze/canonical/settlement`。分别记单调时钟、boot/process、target issue、真实提交回读以及重试原因。

本次16槽/4唤醒/12miss只允许判断该实例短窗，p95等数值的样本数仅3或4，不能作为24小时p95证书。修复fixture需覆盖慢ingest、上轮postcallback占用、网络失败/429、调度积压、重启和前后台切换；不能追赶时狂发HTTP把“1秒”数字做漂亮。业务需求应写为目标节奏、明确允许的退避与可观察未达原因，外部接口不可用时仍诚实记录失败。

### 7.3 缺少开奖前冻结不允许事后补造预测

`NO_PREDRAW_CANONICAL_TERMINAL / FROZEN_OBSERVATION_MISSING` 保持真实终态说明。本次 `r958_frozen_predraw=0` 说明该路没有可用冻结记录，不得拿已知开奖结果生成一条回填“开奖前预测”。B04修主实时冻结和结算调用；B06补真实训练产物到首个FREEZE；B09将合格证书接入主链，逐批推进，不能让B04等待未来B09证书才能完成其接口/拒绝/替身工程测试。

`DeferredEvidenceWriterR36.recoverResourceFailures()/drainAvailable()/drainSettledCatchup()/writeOneInternal()/complete()` 要以幂等job identity、owner lease、snapshot hash、提交后回读推进3162条非完成旧/新混合任务。区分正常RETRY_WAIT、失效RUNNING lease、不可恢复缺件、已结算待证据，保留每类数量与实际游标。fixture必须覆盖写后崩溃、claim后崩溃、资源暂缺、历史不可恢复、重复worker、相同issue重复回放；不重学、不双结算、不将无证据任务置COMPLETED。

### 7.4 后台验收交给用户运行，不阻断工程APK

`runtime-observation-backgroundRuntimeCapabilityR31.txt` 的24h/72h为NOT_RUN。当前targetSDK28、runtimeSDK34，不能凭设备Android14猜成target34权限拒绝。heartbeat存活并不证明分析、结算、学习推进，且此次新服务在START_GRACE中，不能把短暂等待直接定性为永久死锁。

施工方在模拟器/可控夹具验证权限路径、服务恢复、owner变更、睡眠/网络恢复、幂等性；然后交同签名APK。用户正常使用后导出新报告，核对有效运行时长、睡眠/后台分段、真实业务水位及故障。24h/72h与自然120期证明继续明确待验，不要求用户先提供这些输入才给工程APK，不把合成120期晋升为REAL。

## 8. 新增执行控制，不硬塞成“旧卡已全解决”

以下是原46问题卡之上的**执行控制补项**，由主方案统一编号并计入控制分母；不制造第13个批次。若主方案以独立控制账本管理，必须同时显示46张业务卡与控制项分母，不能以其中一个覆盖另一个。

| 暂定控制ID | 批次与责任 | 完成证据 |
|---|---|---|
| NRT-CTRL-01 | B00保留+当前B01落实；唯一集成线与批次互锁 | active_batch唯一、前批delivery身份、禁止夹带后续卡的diff检查；当前B00已核身份保留，B01未完成不开放B02 |
| NRT-CTRL-02 | 每批当批实施；本批runner与卡/报告证据绑定 | 现有38后续卡的runner不能预签；在相应批实现registry、case_originals、signed Android必要case，缺失即具体阻塞并给下一命令 |
| NRT-CTRL-03 | 每批交付；工程完成与用户运行后验分离 | 独立可下载APK及SHA/签名/源码一致；user-device pending不阻断已完成工程包交付；真实工程失败不准假完成 |
| NRT-CTRL-04 | 当前B01及以后每批；新报告逐项回归 | 新报告身份/原件/旧卡映射、已改善保留、当前批继续返修；已签收批以保留旧ledger的新修订/revalidation周期处理，不能靠旧211/旧APK证明当前版本 |

严格执行顺序以 `STRICT_BATCH_EXECUTION.md` 为准。机器state仅有 `NOT_STARTED/ACTIVE/BLOCKED/SIGNED_ENGINEERING_ACCEPTED`，用户后验状态另存证据字段；ledger位于plan和应用source两个checkout之外。暂停必须带具体失败case、证据、已核身份与下一条可执行命令，不得转去其它批散改。当前B01应先完成上述诊断返修及已有修复验证，交可运行APK，`check`实跑既有release_delivery全验证，`accept`完成真实发布后全资产下载/重开，再开启B02。当前工具没有reopen命令，已签收批不得手改旧ledger。

## 9. 本次专项审计没有证明的事项

本报告没有原始SQLite可供重放手机当时SQL计划，也没有24/72小时连续原件；所以不能承诺已测出手机上每条SQL用时、当前writer队列数量、全天稳定性或未来自然胜率。查询/调度/存储修复是待按批实施与验证的具体计划，不是本次审计已改好了应用。六类既有数学核心、历史训练与成熟图表/矩阵仍按原卡保全；本专项不以缺少某条新链路为由宣布全软件没有计算、没有历史收益或必须重写。
