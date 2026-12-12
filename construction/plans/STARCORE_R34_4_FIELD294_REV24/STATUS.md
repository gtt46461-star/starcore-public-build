# 施工清单与修订 24 增量

每卡先读原卡及修订 23 场景，再合并下面的变更。文件是核查和接线起点，逐项通过调用者定位实际改动范围。均为待施工或待同版复验。

## W01　版本、原报告与导出　80 个原验收键

### A01　2 个命名场景

把发布身份、源提交、应用规则、校验值写入两次独立导出。分别标明 294 现场与 296 审查树。

**本次补充**　保留 B11/B12 旧证据，在干净提交生成 r334 的 repairWaveR344，重算父锁并从 APK 内回读。

**验收**　交换任一报告的来源或版本必须拒绝。核对两份本批包与当前构建的绑定。

**相关文件**

- `release/release_identity.properties`
- `tools/r344/prepare_field_batch.py`
- `tools/r344/build_identity.py`
- `tools/r342/release_delivery.py`
- `tools/r33/advance_release_version.py`
- `app/build.gradle`
- `release/field211_plan_binding.json`

### A02　6 个命名场景

在同一旧库连续导出三次，第二次同时触发清理，第三次进程重启后执行。原 ZIP 和章节按同一截止点分页。

**本次补充**　原始 ZIP 单独封存。报告增加业务和采样时钟、进程代次、数据库快照、水位及导出完成时间，跨进程分栏。

**验收**　逐个解压核对清单、大小、行数和省略数。另做写满、读失败和中断，旧成功包仍能打开。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/ReportCheckSliceR344.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportReadContextCP4.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportCatalogCP4.java`
- `app/src/main/java/com/ethk3/novaonepro/LiveResearchDiagnosisOrchestrator.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportExportServiceCP4.java`

### A03　82 个命名场景

能力页补来源、启动、产物、使用者、效果、缺口和下一次修正。动作按 action_type 和 operator 双轴展示。

**本次补充**　逐能力显示本版与累积的分子、分母、首次执行和最近消费。心跳 RUNNING 且业务失败时禁止显示正常。

**验收**　82 项逐一回读。294 对照应为 7 个动作、5 个协议、0 个开发回执。禁止按 CREATE 过滤掉 NEW_FAMILY。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/RuntimeObservationScopeR341.java`
- `app/src/main/java/com/ethk3/novaonepro/MainWriterFaultProjectionR342.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportAttachmentClosureCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportSemanticVerifierR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MetricEvaluatorR29.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/DiagnosisRulesR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/DiagnosisTraceReaderR33.java`
- `app/src/main/java/com/ethk3/novaonepro/CodeOwnershipCompletenessAuditEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/LiveResearchDiagnosisOrchestrator.java`
- `app/src/main/java/com/ethk3/novaonepro/K3FailureDiagnosisEngine.java`

## W02　热库、空间、可恢复维护与短写　38 个原验收键

### A04　3 个命名场景

报告临时写、校验后改名、发布登记三处分别断电重启，旧包在新包可读前保持可见。

**本次补充**　按压缩包、目录、临时文件分别校验大小与摘要。中途失败重试保留上一份有效包。

**验收**　三处分别核对保留、恢复或明确作废。不能永久占用导出配额，不能把空 ZIP 作为最近一次成功。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/ReportPublicationCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportCleanupR31.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportJobJournalCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportBudgetSU2.java`

### A05　3 个命名场景

按 4999、5000、5001 期测滚动。先保全未结、模型依赖、证书撤销及聚合口径，再按短事务裁剪。

**本次补充**　在淘汰热开奖前校验 CP12 依赖读回。缺失的历史实号不得用摘要冒充重新验真。

**验收**　核对热历史、累计分母、主库、WAL、临时文件及保留例外。超限有归因，禁止静默删失败期。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/DataRetentionGovernorR900.java`
- `app/src/main/java/com/ethk3/novaonepro/RetentionTableRegistryCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/RetentionRevisionSchemaCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/StorageMaintenanceServiceR82.java`

### A06　40 个命名场景

在写入协调器保全操作、阶段、事务结果和原始错误。为训练重入提供按页查提交结果的只读接口，W06 接入。

**本次补充**　把 WAIT、事务内异常、确认回滚和提交未知分开。只传原始类型化因果到调用方，不解析日志决定重试。

**验收**　覆盖五类外层乘八类内层，冲突或未知先查原事务。错误、损坏和证据不完整不能降格为忙重试。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WriterHoldFaultsR31.java`
- `app/src/main/java/com/ethk3/novaonepro/RuntimeFaultOriginalStoreR335.java`
- `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchWriteQueueR27.java`
- `app/src/main/java/com/ethk3/novaonepro/WriteBudgetR341.java`
- `app/src/main/java/com/ethk3/novaonepro/R36AnalysisLeasePolicyR365.java`
- `app/src/main/java/com/ethk3/novaonepro/AnalysisRequestStoreR36.java`
- `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java`
- `app/src/main/java/com/ethk3/novaonepro/TargetIssueResolver.java`

## W03　后台抓取、连续历史和赛前冻结　69 个原验收键

### A07　4 个命名场景

抓取、开奖首见、入库分别打点。接收重复、乱序、跨日和迟到时按原始业务键重新排列历史。

**本次补充**　对每一秒标记计划、唤醒、退避、HTTP、持久读回、发起分析。用 149 槽样本核加总，禁止并发追打。

**验收**　四类输入独立回放，连续尾不足时按用途等待。迟到标签不能让已生成的赛前向量改变。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java`
- `app/src/main/java/com/ethk3/novaonepro/FetchLedgerR925.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/IssueTimelineR30.java`
- `app/src/main/java/com/ethk3/novaonepro/AnalysisRequestStoreR36.java`
- `app/src/main/java/com/ethk3/novaonepro/TargetIssueResolver.java`

### A08　4 个命名场景

抓取和下一期计算均由合法服务持有，页面订阅同一已提交快照。记录所有者、单飞令牌、最老待办与拒绝原因。

**本次补充**　在服务进程、无页面、已有持久回放条件下验证下一目标进入请求。旧所有者完成时不可清掉新令牌。

**验收**　前台、退后台、熄屏、进程恢复各取完整链。系统禁止运行时如实报告断档，重启不得伪造过去的冻结。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java`
- `app/src/main/java/com/ethk3/novaonepro/AnalysisRequestStoreR36.java`
- `app/src/main/java/com/ethk3/novaonepro/AnalysisSingleFlightR36.java`
- `app/src/main/java/com/ethk3/novaonepro/PreparedCanonicalStoreR335.java`
- `app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java`
- `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java`
- `app/src/main/java/com/ethk3/novaonepro/WriteBudgetR341.java`
- `app/src/main/java/com/ethk3/novaonepro/R36AnalysisLeasePolicyR365.java`
- `app/src/main/java/com/ethk3/novaonepro/TargetIssueResolver.java`

### A09　4 个命名场景

分别计算上期开奖至决策耗时及距下期截止余量，给实时路径预留预算，大任务在分页边界让出执行权。

**本次补充**　接 ClaimRecoveryR24。原期限保留到期墙钟和单调钟，另算双时限。只对同目标同代确认回滚的干净等待限次重领。

**验收**　两个边界分别测相等与越过 1 毫秒。合法输入及时冻结，逾截止保留未行动事件，不能追补。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/R36AnalysisHistoryPolicyR364.java`
- `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java`
- `app/src/main/java/com/ethk3/novaonepro/V51RuntimeInputR36.java`
- `app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java`
- `app/src/main/java/com/ethk3/novaonepro/CycleRhythmEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/V51PermutationFeatureEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/DbStore.java`
- `app/src/main/java/com/ethk3/novaonepro/AnalysisInputEnvelopeR341.java`
- `app/src/main/java/com/ethk3/novaonepro/DatabaseCoordinator.java`
- `app/src/main/java/com/ethk3/novaonepro/WriteBudgetR341.java`
- `app/src/main/java/com/ethk3/novaonepro/R36AnalysisLeasePolicyR365.java`
- `app/src/main/java/com/ethk3/novaonepro/AnalysisRequestStoreR36.java`
- `app/src/main/java/com/ethk3/novaonepro/TargetIssueResolver.java`

### A10　3 个命名场景

主屏、历史、报告共用同一水位和统计口径，明确应到、已见、已结、弃权、未知及累计窗口。

**本次补充**　33 个目标分层，22 个已开奖再按请求与正式记录分层。19 个待办用任务身份复核，不能一并归为超时。

**验收**　同一提交逐字段比三处。失去来源时显示缺件，重启和窗口滚动都不改变已保全的累计结论。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java`
- `app/src/main/java/com/ethk3/novaonepro/ServiceHeartbeatStore.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MetricEvaluatorR29.java`
- `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java`
- `app/src/main/java/com/ethk3/novaonepro/AnalysisRequestStoreR36.java`
- `app/src/main/java/com/ethk3/novaonepro/TargetIssueResolver.java`

## W04　正式/影子结算和后台投递　96 个原验收键

### A11　5 个命名场景

以目标、角色和冻结身份幂等提交，正式、影子、研究配对独立记账。事务内同时登记后续义务。

**本次补充**　分别复算 OOS、REAL 与 R36 终态。终态提交和后续义务同事务。重复回调不得二次计入。

**验收**　重复开奖、写中断、写后丢响应、来源更正各验一次。保持唯一有效结算及更正沿革，冻结缺失禁止补造。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/SettlementTaskStoreR36.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementCoordinatorR815.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementRecoverySupervisorR906.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchSettlementHookRegistryR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchLearningContinuityR912.java`
- `app/src/main/java/com/ethk3/novaonepro/DrawDependencyInputCP12.java`

### A12　3 个命名场景

逐期读回师承、模型、特征和状态，追踪结算更新到下次评分。记录禁用学习对照和首个差异目标。

**本次补充**　分开处理晚捕获拒绝与近截止待核。标签、反馈、派发、模型父链、首次消费分别对账。

**验收**　正常、重复、撤销各一组。重复不多学习，撤销后从合法检查点重演。未读到新版本不能报生效。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/DeferredEvidenceWriterR36.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchOutboxR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/PostSettlementResearchLoopR952.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchFeedbackCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementCoordinatorR815.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchSettlementHookRegistryR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchLearningContinuityR912.java`
- `app/src/main/java/com/ethk3/novaonepro/DrawDependencyInputCP12.java`

### A13　3 个命名场景

将历史快训、双臂和生成拆为可恢复的短片，保留不足预算的下一个所有者。实时动作和结算不依赖界面。

**本次补充**　补独立唤醒、按业务键退让及失效租约回收。四种来源均测首行无进展、后继可执行和重启。

**验收**　长任务抢占、队列满和租约接管分别测。逐目标输出丢失原因与恢复时间，迟到双臂不判赢。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java`
- `app/src/main/java/com/ethk3/novaonepro/RuntimeHealthLedgerR36.java`
- `app/src/main/java/com/ethk3/novaonepro/BackgroundRuntimeCapabilityR811.java`
- `app/src/main/java/com/ethk3/novaonepro/ServiceHeartbeatStore.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementCoordinatorR815.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchSettlementHookRegistryR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchLearningContinuityR912.java`
- `app/src/main/java/com/ethk3/novaonepro/DrawDependencyInputCP12.java`

## W05　旧资产、回放来源和可恢复种子　30 个原验收键

### A14　3 个命名场景

旧程序按原语义、退役状态和最后真实赋值筛查。保留可重放程序，冲突隔离，贡献不明先做去支对照。

**本次补充**　从 44 个旧产物复算父链及末端游标，四个退役依赖不得复活。按不同候选计学习者。

**验收**　原机制、未被读出的计算、退役冲突各测一类。不能靠名字或旧高分复活证书。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/CheckpointReportAuditR32.java`
- `app/src/main/java/com/ethk3/novaonepro/CheckpointAuditContinuationR343.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CheckpointRecoveryR335.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CheckpointArtifactsR26.java`

### A15　6 个命名场景

固定训练、选择、后续观察三个时段及每个标签可见时间。特征缓存只共享相同规则与前缀。

**本次补充**　把提交前写入的时间和持久读回分开。5000 行固定材料只用于回放，所有筛选先锁定时间边界。

**验收**　对同一日历比较原版与优化版逐期轨迹。提前标签、缺期跳窗及跨分段缓存污染都应失败。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchInputPinR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/LongScaleSummaryR80.java`

### A16　3 个命名场景

旧权重仅作已标识的热启动种子，输入或标签契约变化时另立版本。对照冷启动、合法热启和不兼容迁移。

**本次补充**　旧种子与新开发回执隔离。旧样本只供学习，不能给新版本继承独立未来、资格或授权。

**验收**　三路分别核验首个预测、训练边界和完整状态。禁止继承旧未来样本或回填历史首次可用时间。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ColdRebirthR34.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/WarmCandidateR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelPublicationR31.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ModernFamilyFactoryCP12.java`

## W06　每期义务、快速历史分拣和持续训练　84 个原验收键

### A17　45 个命名场景

把事务裁决接入重新领取后、进入数值实现前。按原始输入重新核准可恢复任务，持久化等待原因与重试水位。

**本次补充**　清点五个终止、一个待输入和一个排队任务。新任务必须追到独立开发回执，原失败不可擦除。

**验收**　逐格执行 45 个结果组合并读回任务、页、回执、训练次数。另测真实来源缺失及旧白名单以外的普通失败。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/r952/TrainingRecoveryR343.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportDiagnosticEvidenceR64.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchTrainingHookRegistryR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentProductionCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/TrainingInfrastructurePolicyR343.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchTaskQueueR967.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementCoordinatorR815.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchSettlementHookRegistryR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchLearningContinuityR912.java`
- `app/src/main/java/com/ethk3/novaonepro/DrawDependencyInputCP12.java`

### A18　6 个命名场景

训练按单期十位置共同前缀推进。恢复随机状态、优化器和在线记忆，完整模型才可发布。旧算法与现代学习族公平轮转。

**本次补充**　以连续样本号迁移 AtomNet 游标，测中断后梯度、权重、优化器、随机流、首次推理与连续运行的一致性。

**验收**　倒退序号、期内换序、重复位置、换输入四例须拒绝且状态字节不变。合法分段与连续运行逐步一致。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeCoordinatorR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchTrainingHookRegistryR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/RollingLearnerR343.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetSessionR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetTrainerR27.java`

### A19　4 个命名场景

冻结频率对照、冻结神经网络、实时更新网络同机会比较。独立跟踪命中头标签、十分类头和动作校准。

**本次补充**　十位置概率、选位后 K3、是否行动分别校准。冻结对照、关反馈和同机会频率作配对消融。

**验收**　三支分别读回更新数、分数、动作、耗时与失败。恒定 0.30 或只更新权重不能计为策略提升。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentTrainerCP9.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentProductionCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/RollingLearnerR343.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/RollingFrozenPublisherR343.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentInputCP9.java`
- `app/src/main/java/com/ethk3/novaonepro/AtomReplayR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/NumberRankerAdapterR30.java`

## W07　多机制创造、父代消融、进化和融合　171 个原验收键

### A20　722 个命名场景

修复差窗生成，按有效输入和可执行输出登记新思路。按编译通过、行为新颖、独立确认分层分配预算。

**本次补充**　按思路假设、策略机制、结构、参数及行为五层去重。无新行为时报告净增零并切换搜索方向。

**验收**　10 位置乘 6 对窗口乘 4 提示。非平坦探针不许同窗归零。另完成第 16 机制、第 41 结构的原边界回归。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/r952/ModernFamilyFactoryCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/CandidateCompilerR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/CreationChangeKindR343.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/CandidateAstR952.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/StructureGeneratorRegistryR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java`

### A21　424 个命名场景

有序差窗变异越界时尝试反向，相邻窗口不能塌缩。对嵌套图递归复核每个相关节点，失败不计出生。

**本次补充**　变异必须改变可执行结构或状态更新。测嵌套差窗、非法退化和恢复后一致性，拒绝伪变异。

**验收**　60 种端点移动逐例核对。双亲融合另做分别去支和同源重复，任一支无贡献不能算有效融合。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/ResearchFeedbackCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/MutationGraphCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/EvolutionControllerR952.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/TypedGenerationRuleR342.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchConsumptionStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MutationOpsR27.java`

### A22　3 个命名场景

按确认后真实增益保留冠军。研究保留失败图用于定向修复，探索支路须记录冷却、撤销及新的独立目标。

**本次补充**　双亲去支与禁反馈都要重算。子代淘汰也保留负证据，使下一轮提案发生可核对变化。

**验收**　完成三轮故障注入或回放，分别验证两亲、简单对照和旧冠军。改写后段标签不得改变早期选择，负收益不晋级。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FamilyRegistryR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FoundryCampaignR26.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetRuntimeR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetPublicationR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelSurfaceStoreR30.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/MatrixBindingsCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/PolicyAstR27.java`

## W08　矩阵、18 项研究图和动作消费　237 个原验收键

### A23　47 个命名场景

矩阵依类型选择合法输入。条件转移的训练和冻结使用同一完整前缀。非开奖型矩阵必须核对原始回执。

**本次补充**　分开登记 R930/SU2、CP12、R952。候选快照对 payload_hash，再由 MATRIX1 合成矩阵快照键。

**验收**　20 类分别按真实数据或明确缺件核对权威来源，另测同末期不同支持数、乱轴、断期、超时和缺回执。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixResearchR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixRegistryR30.java`
- `app/src/main/java/com/ethk3/novaonepro/MatrixSnapshotFeedbackR930.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStudyTaskR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/MatrixBindingsCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/MatrixHistoricalDrawCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/MatrixProjectionCP12.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`

### A24　27 个命名场景

逐图记录问题、样本、消融、下一消费者和实际变化。只读图登记其读取动作。依据原始研究数据生成，禁止读图缓存反训。

**本次补充**　对每张研究图逐点查原始输入及消费动作。按只读与可驱动研究分开，禁止读图缓存反训。

**验收**　逐张完成有数据原件、缺失原因和复测。无效提示 512 组输入（128 个种子）不得改变未干预随机流或记有效贡献。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchConsumptionStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStudyTaskR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/r952/ResearchDirectorR952.java`

### A25　45 个命名场景

修复统计图、图标、标题、单位、窗口与明细。来自同一版本的已提交数据，保留真实零、空、等待、读取失败。

**本次补充**　从绘制现场读系列、图标、单位及时间段。按版本分账，不把旧影子或训练记录显示成当期真实命中。

**验收**　29 项统计视图逐一验点、图标及明细。对象台账内其余表和图沿用原键验收，不以截图数量代替。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/ResearchWorkbenchRepositoryR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchTableAdaptersR30R1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportObjectIndexR30.java`
- `app/src/main/java/com/ethk3/novaonepro/ChartsRepositoryR27.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchWorkbenchActivityR30R1.java`

## W09　独立未来、选择、证书及唯一真实门　177 个原验收键

### A26　6 个命名场景

冻结配对双方、规则、时段、弃权口径、预算和停止条件。锁定未来开始点，禁止回填。

**本次补充**　训练、开发、选择后独立确认和正式已结各用单独分母。每个版本锁资格开始时间及可见前缀。

**验收**　两臂同机会且实际完成，缺臂、迟到、重训后混版本和选择段复用均拒收。工程夹具必须隔离。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/FrozenCandidateAdapterR958.java`
- `app/src/main/java/com/ethk3/novaonepro/CandidateCalibrationR932.java`
- `app/src/main/java/com/ethk3/novaonepro/ResearchEvaluationRunR967.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/StrategyResearchActivitySU1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RealAuthoritySU2.java`
- `app/src/main/java/com/ethk3/novaonepro/CertifiedPredictionR974.java`
- `app/src/main/java/com/ethk3/novaonepro/UnifiedResearchChoiceR932.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineBridgeSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterSU1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java`
- `app/src/main/java/com/ethk3/novaonepro/DecisionGateEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/V51CandidateRealGateR915.java`
- `app/src/main/java/com/ethk3/novaonepro/V51Repository.java`
- `app/src/main/java/com/ethk3/novaonepro/DbStore.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java`

### A27　16 个命名场景

逐项落实 Q01 至 Q08，复算每个必要亲本、消融、强对照与冠军的配对差异及校正后下界。

**本次补充**　核多重搜索和重复查看预算，失败不能换名清零。低样本、低覆盖或优势不明时不得强行晋级。

**验收**　八门各验正反边界。历史命中高、恒分、小样本、重选起点、超预算均不得通过全部质量门。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/SequentialQualificationR27.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/CertificateGateR27.java`
- `app/src/main/java/com/ethk3/novaonepro/FixedResearchWindowR932.java`
- `app/src/main/java/com/ethk3/novaonepro/CertifiedPredictionR974.java`
- `app/src/main/java/com/ethk3/novaonepro/CertificateBundleServiceR929.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ImprovementStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/StrategyResearchActivitySU1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RealAuthoritySU2.java`
- `app/src/main/java/com/ethk3/novaonepro/UnifiedResearchChoiceR932.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineBridgeSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterSU1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/FrozenCandidateAdapterR958.java`
- `app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java`
- `app/src/main/java/com/ethk3/novaonepro/DecisionGateEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/V51CandidateRealGateR915.java`
- `app/src/main/java/com/ethk3/novaonepro/V51Repository.java`
- `app/src/main/java/com/ethk3/novaonepro/DbStore.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java`

### A28　23 个命名场景

追踪合格池到唯一正式入口的实际选择，记录被更高优先级占用和最终拒因。重验授权、冻结及申领时点。

**本次补充**　四条来源分别验证选中与被占用。统一撤销代次，事务内重核。补 integratedOnce 的 journeys24。

**验收**　受控正例和 17 个异常条件逐一验证。另在隔离完整应用测合法写入一次、同键重入、撤销、回滚及结算，禁用外部交易。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvidenceContractStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/DecisionGateEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/CertifiedPredictionR974.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementTaskStoreR36.java`
- `app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java`
- `app/src/main/java/com/ethk3/novaonepro/V51CandidateRealGateR915.java`
- `app/src/main/java/com/ethk3/novaonepro/UnifiedResearchChoiceR932.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineBridgeSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineFreezeProofR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/StrategyResearchActivitySU1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RealAuthoritySU2.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterSU1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/FrozenCandidateAdapterR958.java`
- `app/src/main/java/com/ethk3/novaonepro/V51Repository.java`
- `app/src/main/java/com/ethk3/novaonepro/DbStore.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java`

### A29　8 个命名场景

按独立结构、有效行为、已训练、已使用、独立未来、持证、正式冻结、正式已结八段展示名单与阻断。

**本次补充**　显示入池、仲裁胜负、拒因、授权代次和交易回读。无候选时也必须能关闭开关。

**验收**　逐项重算八段分母和集合差异。可解释每个持证未用目标，回放、影子与正式的命中互不借用。

**相关文件**

- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FactoryCapabilityExperimentR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FactoryCapabilityStoreR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/FrozenConfirmationR30.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/XiIncumbentSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/StrategyResearchActivitySU1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RealAuthoritySU2.java`
- `app/src/main/java/com/ethk3/novaonepro/CertifiedPredictionR974.java`
- `app/src/main/java/com/ethk3/novaonepro/UnifiedResearchChoiceR932.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineBridgeSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterSU1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/FrozenCandidateAdapterR958.java`
- `app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java`
- `app/src/main/java/com/ethk3/novaonepro/DecisionGateEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/V51CandidateRealGateR915.java`
- `app/src/main/java/com/ethk3/novaonepro/V51Repository.java`
- `app/src/main/java/com/ethk3/novaonepro/DbStore.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java`

## W10　整包联测、回归与发布读回　522 个原验收键

### A30　10 个命名场景

从旧库升级和干净安装两路重跑，逐批对照实际合并树。重启、后台、矩阵、图表、导出和报告反算合并验证。

**本次补充**　最终同版重新采集 W09 四路联合证据，加入重启、乱序、双写、撤权及等待队首无进展反例。

**验收**　十批的改动、测试、原件和冲突逐一重放。隔离补丁的字节核对不等同于 Android 联编通过。

**相关文件**

- `tools/r344/vivo294_report_device.py`
- `tools/r344/b10_coverage_cases.py`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportSnapshotR30.java`
- `app/src/main/java/com/ethk3/novaonepro/ReportSemanticVerifierR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/StrategyResearchActivitySU1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/RealAuthoritySU2.java`
- `app/src/main/java/com/ethk3/novaonepro/CertifiedPredictionR974.java`
- `app/src/main/java/com/ethk3/novaonepro/UnifiedResearchChoiceR932.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineBridgeSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterR31.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterSU1.java`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineAdapterSU2.java`
- `app/src/main/java/com/ethk3/novaonepro/FrozenCandidateAdapterR958.java`
- `app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java`
- `app/src/main/java/com/ethk3/novaonepro/DecisionGateEngine.java`
- `app/src/main/java/com/ethk3/novaonepro/V51CandidateRealGateR915.java`
- `app/src/main/java/com/ethk3/novaonepro/V51Repository.java`
- `app/src/main/java/com/ethk3/novaonepro/DbStore.java`
- `app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java`

### A31　2 个命名场景

使用原签发链上更高版本。包内身份与构建、发布、重新下载逐字节核验，保留旧证书与数据库。

**本次补充**　解包回读 r31 与 r334、原证书和真实下载摘要。W02 起验证上批发布锁，缺件保持未签收。

**验收**　候选文件和授权交付回读各验一次。工程测试可隔离验证本地传输，正式发布仍须独立真实下载回执。

**相关文件**

- `tools/r344/b11_delivery_cases.py`
- `tools/r344/build_identity.py`
- `release/release_identity.properties`
- `tools/r344/prepare_field_batch.py`
- `app/build.gradle`
- `tools/r342/release_delivery.py`
- `release/field211_plan_binding.json`
