# 414 运行链专项复核与返修工单

基线为安装码 577311414、提交 `e60d20a39ad3fcd6173761779d892e885d47242a`，下列源码相对 `app/src/main/java/com/ethk3/novaonepro/`。行号对应此提交。报告提供不可变快照的选定元数据、各类汇总与独立进程观察，未提供原始 SQLite、模型参数或可执行 APK。这里列出的是已复算事实、源码约束和接下来应运行的验收，不声称已经完成 Android 施工。

## 1. 两个末端请求在哪一步失败

`REPORT_DETAILS.txt` 的 RSEC-052 同时出现服务存活、业务失活、最近 30 个已观测关闭开奖中预测覆盖 0、无赛前终态 30。最后成功预测期为 202612231435，最后严格样本外结算期为 202612231434，最新开奖为 202612250528。RSEC-053、057 的目标证据空缺与这条失败链一致。RSEC-070 的阻断项是 PRODUCTION_RUNTIME。RSEC-305 的 CORE=PASS、FULL=PENDING 不能代替这些检查。

从 `runtime-opportunity-cohort.json` 读取的窗口覆盖 202612250410 至 202612250529。120 个目标中有 98 个在本窗口缺开奖，21 个已观察开奖均无赛前正式预测，尾期 1 个未观察到开奖。仅两个目标留下请求。这里有历史补入与观察缺口，不能把 120 全算作实时预测机会。文件中跨本发布版的 canonicalCommits=211 也说明过去有过正式提交，不能将末段的零覆盖外推为整版从未运行。

| 目标期 | 请求时已见连续尾长 | 绑定时连续尾长 | 持久尝试计数 | 请求至终止 | 终止距截止 | 结果 |
|---|---:|---:|---:|---:|---:|---|
| 202612250528 | 1 | 12 | 4 | 19,292 ms | 2,726 ms | FAILED_TERMINAL |
| 202612250529 | 13 | 13 | 3 | 7,765 ms | 47,456 ms | FAILED_TERMINAL |

复算使用 `DIAGNOSTIC_SCOPE.json → recentEvidence → draws` 的 first_seen_at 区分请求时与 HISTORY_BOUND 事件时已观察的记录，前者是可见性的近似量，不能替代实际提交返回时刻。后者另按 `V51PermutationFeatureEngine.java:423–458` 的排序和序列化重算历史摘要。202612250516 至 0527、0516 至 0528 两串分别与两个请求的完整 history_hash 相等。0528 的输入是 12 行，0529 是 13 行。两次均有历史冻结事件，均无正式预测冻结回执。

- `report-text-efb15e8d…txt` 的 B05_RESOURCE_RAW_LAST_120 中，0528 可见两次 `R31_DEPENDENCY_HISTORY_BOOTSTRAP_PENDING|contiguous=1`，另一次包含历史回填延后记录，最后一条进入 INFER 后未提交且错误尾部为空。不可将第二次伴随的恢复日志认定为本次计算的唯一异常。
- 0529 的首尾错误在 RSEC-052 均为 `B05_EVIDENCE_BUNDLE_INVALID`，资源行也有同一异常。只有机会窗口中脱敏后的通用错误码会遗漏这项证据。该期另有一条 STARTED 且未测量的资源行，不可补算为成功或零耗时。
- `R36AnalysisHistoryPolicyR364.java` 的 MIN_LIVE_HISTORY 与 `AppConfig.java:148` 的 R815_MIN_CANONICAL_HISTORY 都是 12。`V51RuntimeInputR36.freeze` 只冻结以 base 为尾的合法连续段，最长 240。`TrendStateMachine.java:777`、`BreakRecoveryEngine.java:800` 要求至少 12，`CycleRhythmEngine.java:1510` 明确在少于 24 时返回 HISTORY_LT_24。`V51RuntimeOrchestrator.java:105–120` 只要五组证据任一无效就抛统一异常。由此可证，两个已绑定输入都不可能通过当前必选周期检查。0529 还有直接异常证据，0528 不能断言最终抛出的唯一错误文本。**持续重试相同的短输入不会补足其数据。**
- 另一处独立故障来自资源调度。`v57_runtime_event_r926` 可见 0527 的 R926_R50_HISTORY_BACKFILL_DEFERRED，一页已提交 8 行，下一块在 ADMISSION 被 R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN 拒绝。0528 的 outbox 又记录 R914_TELEMETRY_STATE_BATCH 等待超时。这能直接证明回填和投影受阻，无法单独解释全部缺期。

### 应改的调用链和验收

1. 建议在 `R36AnalysisHistoryPolicyR364` 增加按模型版本冻结的输入契约。把旧证据可读下限 12、当前完整推理硬下限 24、预取目标 100、冻结上限 240、总历史保留 5000 分开。新推理要求取必选特征、模型和校准实际要求的最大值，超过上限时在注册阶段拒绝。周期模块保留 24 的原定义。严禁填充历史、跳过不合格模块、把所有合法窗口一律扩大到 240 作为启动条件。
2. 在 `PredrawTailRecoveryR32.reconstruct`、`AutoFetchService.java:2736–2743,3778–3797,4772–4825,11600–11695`、`DbStore.java:2563–2588,2636–2679` 同步使用当前契约。按数据库内已验尾段与接口真实返回合并，在期号、排列、来源、冲突核对后优先补齐离 base 最近的缺段，跨日走 TargetIssueResolver。保留每块至多 8 行和写前/写后验头。单页不够则存游标，不重复从最老块开始。只把当期所需的有界尾段走 R32_PREDRAW_SUFFIX，其他历史继续用 R914_DRAW_HISTORY_BATCH。每块后复读连续度，达到要求才唤醒同一目标请求。
3. `AutoFetchService.java:4493–4512` 在首次创建 envelope 之前校验，未达门槛进入可恢复依赖等待。截止、目标更替、进程恢复都要由持久 lease 与 generation 再确认。未绑定请求可在截止前使用新到达的合法历史。已绑定请求保持原始字节，禁止用补入记录改写历史摘要。`AnalysisInputEnvelopeR341.java:93–125` 解码旧对象仍会调用 freeze，须保留旧格式的 12 行验读路径，并在进入新推理前另行校验。旧短输入明确标注契约不适用，不能重开事后预测。
4. `AnalysisRequestStoreR36.java:676,876–892,946–969` 对非恢复领取递增 attempts，当前异常是否耗预算和累计领取次数共用判断。拆分领取、依赖等待和实际计算故障计数。依赖等待须有数据变化触发、退避和原截止，不能无限重试。固化五组证据的有效位、首因、行数、最小要求与输入摘要。保留旧总错误码兼容，拒绝将缺依赖误判成三次模型故障。
5. 测试 0、1、11、12、13、23、24、25、100、240、241 行，以及中间缺期、跨日、脏行、冲突、重复回调、旧短 envelope、进程死亡重领、开奖已到。前六种不得提交完整模型结果，24 行开始须真正通过周期长度检查，其他约束仍须独立满足。模拟 1→12→24 的真实回填，在 12 时不绑定，满足条件后只绑定一次。用 0528/0529 作为失败回归夹具，不得用后来开奖还原成真实预测。

## 2. 唯一调度、耗时与故障排空

`runtime-observation-fetchCadenceR31.txt` 记录启动时 5 个目标槽、3 次唤醒、2 次 HTTP_OWNER_BUSY、1 次新提交、3 次漏拍归因为 PREVIOUS_postcallback。唯一一次完整轮次的网络阶段 1,051 ms，入库阶段 721 ms，后处理 2,412 ms。样本极少，不能作为全天统计。0528 开奖至 first_seen_at 已相隔 4,125 ms，来源可见性、应用轮询和应用处理须单列，不能把这一段全归因给接口或数据库。RSEC-052 的 120 个耐久返回样本 P95 为 8,755 ms，本版健康摘要 183 事件的 P95 为 13,052 ms，RSEC-305 最近 96 个为 10,350 ms。三者分母不同，均超过 5 秒目标。

`source-manifest.json → mainWriterFaultsR342` 在该次投影中记录 drainAttempts=14、drainFailures=14、readBackRows=0、totalPendingOriginals=1918、maxSpooledOriginals=2048、researchDeferred=true。最后一次 2,974 ms，其中 VERIFY_SCHEMA 916、RESOLVE_RECEIPT 1,459、WRITE_RECEIPT 593 ms，末次故障为 R31_WRITER_HOLD_FAULT 等锁超时回滚。faultArchiveState=WAIT_READER、详情 REPORT_INPUT_PIN。spoolLossCount=3759 来自可跨进程恢复的累计丢失回执，旧范围已有摘要，无法全归给 414，更不能当成丢失的开奖数。

- 保留 `AutoFetchService.java:3467–3507` 已有的独立结算与下一期分析所有者。拆出回调内同步查询、状态写、UI 通知与统计。确认开奖、小型持久待办和幂等键在唯一写入端提交后即释放轮询占用，独立消费者按目标期取件。重启扫未确认待办，迟到旧 generation 不得覆盖新头。按单调时钟跟踪计划槽、唤醒、响应结束、读回、投递、赛前返回与结算返回，缺失计未知。不要开第二个轮询器。
- `DatabaseCoordinator.java:98–110,1278–1336` 已有实时优先和服务槽。`strategyv2/WriterHoldFaultsR31.java:29–30,550–679,880–911` 在合并待处理量达到 24 时限制研究写，批上限 4。1918 项即使无新增也至少需 474 个满批才能降到 24 以下。单靠 `DbStore.java:2608–2633` 的空闲间隙最多三次尝试无法清空。将校验与回执解析分阶段持久化，按数据库身份和结构世代缓存已核验结构，迁移即失效。事务内只做必要条件写，事务外读回后才退役。UNKNOWN 先查旧提交身份，禁止重复生效。保护赛前、当期结算和受控排空的最小执行机会，次要遥测合并，故障本体保留。跟踪每分钟新增、排空、最老年龄与每个研究通道的真实消费水位。严禁删除队列或整体取消限流。
- 夹具从 1918 项起，连续注入锁超时、报告占用、旧回执、写成后进程退出、磁盘不足。解除故障后必须出现独立回读，净积压下降，低于阈值后研究实际恢复。验收要求新增丢失为 0、重复应用为 0、未知结果有未决清单。分别报 1 秒轮询漏槽率、开奖至结算、首次可验证响应至持久结算的超时率、请求及上一期开奖至下期提交的 5 秒超时率。每个指标列分母、未测、P50、P95、P99、最大值。逐期硬目标还要看每次超时，不能只报成功样本 P95。

## 3. 结算与统计分母

| 同一快照的口径 | 已完成 | 无赛前预测终态 | 开放 |
|---|---:|---:|---:|
| v57_settlement_task_r36 全部 15,544 项 | 4,936 | 10,440 | 166 PENDING 加 2 RETRY_WAIT |
| 与 draws 留存 5,000 期取交集 | 1,684 | 3,310 | 5 PENDING 加 1 RETRY_WAIT |

168 条开放任务全部带 R344_WAIT_FROZEN_ORIGINAL，在热表未匹配同目标 shadow，其中 162 项在留存 draws 也未匹配。反向检查另有 15 条已冻结未结算 shadow，在热 draws 及任务表均无匹配，含 202612231435。这两组应分别追踪，不能推断归档也缺失。0527、0528 的任务终态均为 FROZEN_OBSERVATION_MISSING，不能把 SETTLED 事件或 hit=-1 计入命中率。RSEC-305 的 1684/1684 只描述该窗口已形成预测结算的子集。

- 在 `SettlementTaskStoreR36.classifyUnresolvedLiveRetries:1404–1442` 之外增加反向扫描。以明确的期号、版本、开奖摘要、原预测摘要、开奖前提交时钟核对热表、DrawDependencyInputCP12、归档索引与冻结原件。两种来源分别记录状态，禁止用单一最后错误掩盖双缺失。定期复核 15 条孤立义务，真实开奖到达后仅由原结算入口创建幂等任务。重复导入、晚到冲突、冷归档缺字节、真无赛前、先写后崩都要可复核。
- 保留 `SettlementEngine.java:163–179`、`OosAfterDrawWriterR36.java:47,76–79,159–170` 已有分流。合法未校准 SHADOW 可仅计命中，未知概率不进 Brier、校准或 REAL。只有原赛前证据确凿才走既有误终态修复。找不到原件时等待或明确不可恢复，禁止补造预测、吞掉义务或按失败命中扣分。展示“开奖任务已处理”“存在预测并结算”“严格未来样本”“有实际主链出手”四个计数，并单列无预测原因。

## 4. 后台、启动与崩溃边界

`runtime-observation-heartbeatSummary.txt` 取样时 RUNNING、BUSINESS_READY，同时 WAITING_CANONICAL。`runtime-observation-backgroundRuntimeCapabilityR31.txt` 显示前台服务、通知、电池豁免、精确闹钟具备，ownerState=BUSINESS_PROJECTION_SCOPE_MISMATCH，24/72 小时均未运行验收。`runtime-observation.json` 的启动与业务进程世代不同，偏好观察不与 SQL 同步。服务存活不证明持续分析。

`runtime-observation-crashSummary.txt` 总计 8,302，近期索引 64 个均为历史范围。`runtime-observation-processStabilityR344.txt` 当期匹配 0、fatalCrashCount=null、系统退出未逐条可靠关联。两份启动日志均为 OBSERVABILITY_DEGRADED / R341_JOURNAL_PROTECTED_CAPACITY。按大端长度、CRC32 解析 42 段关闭日志，并合并两份当前 frames，服务 3,010 帧、研究 6,705 帧，均未匹配 414 发布哈希或提交。38 个附带启动失败原件不能据此认定为本版闪退。

- 补齐启动日志受保护容量预警、已归档段的逐哈希回读与有界轮转。当前发布/启动世代/数据库身份绑定后再投影。保留原生退出来源和未能归因状态，禁止清零历史美化当前版。恢复控制请求须由同世代的新开奖、预测、结算或具名依赖等待回执确认，过期租约可重领。
- 在前台、息屏、切后台、网络断续、进程退出重启、用户显式停止、跨日、导出并发下分别验收。区分服务不可用、无来源、来源滞后、历史不够、分析失败、未冻结、结算失败。复启只补合法义务。无真机连续 24/72 小时数据保持未验，用户主动停止后不得强制重启。

## 5. 导出查询、磁盘和模型原件

### 唯一检查读取错误

RSEC-018 的 20,000 ms 预算耗尽并产生 SQLITE_INTERRUPT。栈为 `SoftwareAuditR925.java:49` 第 2 号分节 → `RuntimeObservabilityR925.java:539` → `RuntimeAttemptObservabilityR926.java:267`。现有 `ReportCheckSliceR344.java:32–80` 在读取完整分节后才保存，反复重跑同一节无法保证前进。

`RuntimeAttemptObservabilityR926.java:42–65` 按 max(seq)−4096 取尾段。按 release-577311414 的 started_at 和同玩法过滤，实际仅 24 个不同 REQUESTED，必走 older 分支。全事件表 1,224,024 行。本地 SQLite 3.55.0 使用报告的三表五显式索引定义，在空表上做原查询 EXPLAIN QUERY PLAN，旧段走 idx_r926_event_issue 的 game_code 前缀及临时分组、排序。设备实际计划、I/O 和每段耗时仍需真机记录。

- 在不可变快照上按 seq 降序分有界页，固定上界，按原玩法、起点、非空尝试 ID 筛选 REQUESTED。每个 ID 取首次遇到的最大 seq，直到取得 120 个不同 ID 或扫描完整范围。游标须按已消费的事件页推进，空匹配页也能前进。原子保存快照摘要、发布、查询版本、上一页末 seq、已选 ID 和校验值。再逐页执行原 REJECTED、CANONICAL、resource 和 timing 规则，不裁减失败及未测样本。
- 先测原 SQL 与分段 SQL 的逐行等价、查询计划和总耗时，再决定有无索引迁移必要。用稀疏请求、跨 4096 边界重复、同 ID 多资源、119/120/121 个请求、尾段空、同页进程退出、密集大库测试。不得扩大超时掩盖错误。导出测试必须同时核对 96 项齐全、无 READ_ERROR、ZIP 可校验、旧版报告可读、失败后可续，检查业务失败可照常导出。

### 容量

`STORAGE_CENSUS.txt` 记录常规文件长度 35,244,200,892 字节，其中报告类 26,641,383,423，五份 snapshot.db 合计 26,111,012,864，约占总量 74.1%，含本次快照。主库约 7.07 GB。数据库按表和所属索引测得 v57_deferred_evidence_job 1,802,186,752 字节、v57_runtime_event_r926 1,658,929,152、v57_k3_action_space_1200 1,007,964,160、r27_chart_cache 600,096,768。磁盘容量与进程内存分开报告。

- `FILE_STATE.jsonl` 中四个较早快照目录可见 inputs-complete.json，未列出 published.json。当前导出临时项有排除规则，无法仅凭清单证明四份已发布或可删。`ReportCleanupR31.java:17–20,30–67` 保护未发布工作区，`ReportPublicationCP12.java:515–546` 的失败发布恢复需要 published.json。增加按 job.json、任务租约、归档与恢复证明分类的对账，单列未发布、仍有效、已交付可清、无法验证。已成功发布件须验证可恢复、无读锁、无引用、保留交付件后才释放可重建副本。未知、备份、持有引用和唯一原件继续保护。空间不足给出精确需要和受保护理由。
- 对大表按所有者分别处理。延后证据按消费者回执清理可重算负载，事件保留不可变摘要及可回读归档，动作空间保留完整 1200 动作可复验性，图表缓存须验证可重建。禁止清库、强删快照或用裁剪动作集合换耗时。重复导出、导出被打断、低空间、读者仍在、已交付件校验失败均应覆盖，比较前后物理分配量和保护清单。

### 检查点

`r32-checkpoint-observations.jsonl` 的 678 个对象中，84 个字节已验、19 个清单已验、556 个缺失、19 个因紧凑核验预算未验。未知子集合 575。源闭包未获验证，不能断言 556 个模型都损坏。按 `strategyv2/CheckpointRecoveryR335.java:135–226` 已有流程查找受信原件并恢复，分离 WAIT_SOURCE、WAIT_CHILDREN、WAIT_BUDGET、哈希冲突。等待回执超时需保留游标。完整核验后才允许依赖该闭包的模型载入或进入有证明的回收流程。不受影响的模型按独立引用继续训练。找不到原件可在合法数据上另建新版本，禁止冒充原模型或继承原证书。

## 复算

在本文件旁运行 `python3 runtime_check.py "/本地路径/STARCORE_FULL_REPORT (1).zip"`，亦可传入解压目录。脚本只读本次指定提交和快照，按表范围校验、核对两次历史摘要、结算交叉分母、查询尾段、排空、检查点与快照容量。已用原 ZIP 和解压目录运行，两种输出一致。脚本成功表示当次证据可复算，不能作为返修后的通过证明。
