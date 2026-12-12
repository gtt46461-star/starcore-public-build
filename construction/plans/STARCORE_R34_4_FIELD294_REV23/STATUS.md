# 十批施工与独立验收

全部为待施工或待同版验收项。每卡先读 [原路径与方法](../STARCORE_R34_4_FIELD294_REV22/audit/work22.json)，按 [工程说明](ENGINEERING.md) 合入。每行的场景数是每个正例角色的必备数量，查 [逐个场景](audit/scenarios.json) 和 [证据格式](CHECKS.md)。原拒绝例和扩展验证必须保留。

## W01　版本、原报告与导出

[原 80 个验收键与文件职责](../STARCORE_R34_4_FIELD294_REV16/batches/W01.md) · 每端 90 个命名场景

### A01　buildIdentity　·　2 项

把发布身份、源提交、应用规则、校验值写入两次独立导出。分别标明 294 现场与 296 审查树。锁定实际参与调用的代码与构建树。294、296 及施工版分别采集。

交换任一报告的来源或版本必须拒绝。核对两份本批包与当前构建的绑定。

核对文件包括 `release_identity.properties`、`prepare_field_batch.py`、`build_identity.py`、`release_delivery.py`、`advance_release_version.py`。

### A02　reopenedManifest　·　6 项

在同一旧库连续导出三次，第二次同时触发清理，第三次进程重启后执行。原 ZIP 和章节按同一截止点分页。

逐个解压核对清单、大小、行数和省略数。另做写满、读失败和中断，旧成功包仍能打开。

核对文件包括 `ReportCheckSliceR344.java`、`ReportReadContextCP4.java`、`ReportCatalogCP4.java`、`LiveResearchDiagnosisOrchestrator.java`、`ReportExportServiceCP4.java`。

### A03　capabilityEvidence　·　82 项

能力页补来源、启动、产物、使用者、效果、缺口和下一次修正。动作按 action_type 和 operator 双轴展示。能力台账分清历史、实时、开发、未来、正式。新增 trace.cases23 的原片双向重建。

82 项逐一回读。294 对照应为 7 个动作、5 个协议、0 个开发回执。禁止按 CREATE 过滤掉 NEW_FAMILY。

核对文件包括 `RuntimeObservationScopeR341.java`、`MainWriterFaultProjectionR342.java`、`ReportAttachmentClosureCP12.java`、`ReportSemanticVerifierR31.java`、`MetricEvaluatorR29.java`、`DiagnosisRulesR30.java`、`DiagnosisTraceReaderR33.java`、`CodeOwnershipCompletenessAuditEngine.java`、`LiveResearchDiagnosisOrchestrator.java`、`K3FailureDiagnosisEngine.java`。

## W02　热库、空间、可恢复维护与短写

[原 38 个验收键与文件职责](../STARCORE_R34_4_FIELD294_REV16/batches/W02.md) · 每端 46 个命名场景

### A04　recoveryReceipt　·　3 项

报告临时写、校验后改名、发布登记三处分别断电重启，旧包在新包可读前保持可见。

三处分别核对保留、恢复或明确作废。不能永久占用导出配额，不能把空 ZIP 作为最近一次成功。

核对文件包括 `ReportPublicationCP12.java`、`ReportCleanupR31.java`、`ReportJobJournalCP12.java`、`ReportBudgetSU2.java`。

### A05　datasetWatermark　·　3 项

按 4999、5000、5001 期测滚动。先保全未结、模型依赖、证书撤销及聚合口径，再按短事务裁剪。

核对热历史、累计分母、主库、WAL、临时文件及保留例外。超限有归因，禁止静默删失败期。

核对文件包括 `DataRetentionGovernorR900.java`、`RetentionTableRegistryCP12.java`、`RetentionRevisionSchemaCP12.java`、`StorageMaintenanceServiceR82.java`。

### A06　classification　·　40 项

在写入协调器保全操作、阶段、事务结果和原始错误。为训练重入提供按页查提交结果的只读接口，W06 接入。

覆盖五类外层乘八类内层，冲突或未知先查原事务。错误、损坏和证据不完整不能降格为忙重试。

核对文件包括 `WriterHoldFaultsR31.java`、`RuntimeFaultOriginalStoreR335.java`、`DatabaseCoordinator.java`、`ResearchWriteQueueR27.java`。

## W03　后台抓取、连续历史和赛前冻结

[原 69 个验收键与文件职责](../STARCORE_R34_4_FIELD294_REV16/batches/W03.md) · 每端 15 个命名场景

### A07　visibleHistory　·　4 项

抓取、开奖首见、入库分别打点。接收重复、乱序、跨日和迟到时按原始业务键重新排列历史。按目标和实际决策时间保全首见、提交、冻结、上游修订。迟到标签独立排队。

四类输入独立回放，连续尾不足时按用途等待。迟到标签不能让已生成的赛前向量改变。

核对文件包括 `AutoFetchService.java`、`FetchLedgerR925.java`、`IssueTimelineR30.java`。

### A08　serviceTrace　·　4 项

抓取和下一期计算均由合法服务持有，页面订阅同一已提交快照。记录所有者、单飞令牌、最老待办与拒绝原因。

前台、退后台、熄屏、进程恢复各取完整链。系统禁止运行时如实报告断档，重启不得伪造过去的冻结。

核对文件包括 `AutoFetchService.java`、`AnalysisRequestStoreR36.java`、`AnalysisSingleFlightR36.java`、`PreparedCanonicalStoreR335.java`、`V51RuntimeOrchestrator.java`。

### A09　deadlineResult　·　4 项

分别计算上期开奖至决策耗时及距下期截止余量，给实时路径预留预算，大任务在分页边界让出执行权。对比实际预测时钟和开奖前五秒重建，保存两个输入摘要。

两个边界分别测相等与越过 1 毫秒。合法输入及时冻结，逾截止保留未行动事件，不能追补。

核对文件包括 `R36AnalysisHistoryPolicyR364.java`、`AutoFetchService.java`、`V51RuntimeInputR36.java`、`V51RuntimeOrchestrator.java`、`CycleRhythmEngine.java`、`V51PermutationFeatureEngine.java`、`DbStore.java`、`AnalysisInputEnvelopeR341.java`。

### A10　snapshotIdentity　·　3 项

主屏、历史、报告共用同一水位和统计口径，明确应到、已见、已结、弃权、未知及累计窗口。

同一提交逐字段比三处。失去来源时显示缺件，重启和窗口滚动都不改变已保全的累计结论。

核对文件包括 `V51RuntimeOrchestrator.java`、`ServiceHeartbeatStore.java`、`LiveShadowsR27.java`、`MetricEvaluatorR29.java`。

## W04　正式/影子结算和后台投递

[原 96 个验收键与文件职责](../STARCORE_R34_4_FIELD294_REV16/batches/W04.md) · 每端 11 个命名场景

### A11　effectiveSettlement　·　5 项

以目标、角色和冻结身份幂等提交，正式、影子、研究配对独立记账。事务内同时登记后续义务。对 R952 快照与完成结算作左联接，单列无反馈、缺热库、时序不足和已核验。

重复开奖、写中断、写后丢响应、来源更正各验一次。保持唯一有效结算及更正沿革，冻结缺失禁止补造。

核对文件包括 `SettlementTaskStoreR36.java`、`SettlementCoordinatorR815.java`、`SettlementRecoverySupervisorR906.java`、`SettlementEngine.java`。

### A12　optimizerRevision　·　3 项

逐期读回师承、模型、特征和状态，追踪结算更新到下次评分。记录禁用学习对照和首个差异目标。在 FeedbackMatrixRegistryR952.postDraw 事务核验冻结、权威实号、结算及下一生效期。

正常、重复、撤销各一组。重复不多学习，撤销后从合法检查点重演。未读到新版本不能报生效。

核对文件包括 `DeferredEvidenceWriterR36.java`、`ResearchOutboxR952.java`、`PostSettlementResearchLoopR952.java`、`ResearchFeedbackCP12.java`。

### A13　leaseResolution　·　3 项

将历史快训、双臂和生成拆为可恢复的短片，保留不足预算的下一个所有者。实时动作和结算不依赖界面。

长任务抢占、队列满和租约接管分别测。逐目标输出丢失原因与恢复时间，迟到双臂不判赢。

核对文件包括 `AutoFetchService.java`、`RuntimeHealthLedgerR36.java`、`BackgroundRuntimeCapabilityR811.java`、`ServiceHeartbeatStore.java`。

## W05　旧资产、回放来源和可恢复种子

[原 30 个验收键与文件职责](../STARCORE_R34_4_FIELD294_REV16/batches/W05.md) · 每端 12 个命名场景

### A14　legacyDisposition　·　3 项

旧程序按原语义、退役状态和最后真实赋值筛查。保留可重放程序，冲突隔离，贡献不明先做去支对照。

原机制、未被读出的计算、退役冲突各测一类。不能靠名字或旧高分复活证书。

核对文件包括 `CheckpointReportAuditR32.java`、`CheckpointAuditContinuationR343.java`、`CheckpointRecoveryR335.java`、`CheckpointArtifactsR26.java`。

### A15　featureIdentity　·　6 项

固定训练、选择、后续观察三个时段及每个标签可见时间。特征缓存只共享相同规则与前缀。落实 AtomInputPlanR23，禁跨段洗牌，原确认与开放边界锁死。测试 25 组及批量标签交换。

对同一日历比较原版与优化版逐期轨迹。提前标签、缺期跳窗及跨分段缓存污染都应失败。

核对文件包括 `ResearchInputPinR30R1.java`、`RuntimeR27.java`、`EvolutionLoopR27.java`、`LongScaleSummaryR80.java`。

### A16　initialState　·　3 项

旧权重仅作已标识的热启动种子，输入或标签契约变化时另立版本。对照冷启动、合法热启和不兼容迁移。旧游标与新样本映射不得混读。旧库升级、失败退回和中断接续全部留证。

三路分别核验首个预测、训练边界和完整状态。禁止继承旧未来样本或回填历史首次可用时间。

核对文件包括 `ColdRebirthR34.java`、`WarmCandidateR26.java`、`ModelPublicationR31.java`、`ModernFamilyFactoryCP12.java`。

## W06　每期义务、快速历史分拣和持续训练

[原 84 个验收键与文件职责](../STARCORE_R34_4_FIELD294_REV16/batches/W06.md) · 每端 55 个命名场景

### A17　resolution　·　45 项

把事务裁决接入重新领取后、进入数值实现前。按原始输入重新核准可恢复任务，持久化等待原因与重试水位。

逐格执行 45 个结果组合并读回任务、页、回执、训练次数。另测真实来源缺失及旧白名单以外的普通失败。

核对文件包括 `TrainingRecoveryR343.java`、`ReportDiagnosticEvidenceR64.java`、`ResearchTrainingHookRegistryR952.java`、`DevelopmentProductionCP12.java`、`TrainingInfrastructurePolicyR343.java`、`ResearchTaskQueueR967.java`。

### A18　checkpointDigest　·　6 项

训练按单期十位置共同前缀推进。恢复随机状态、优化器和在线记忆，完整模型才可发布。旧算法与现代学习族公平轮转。AtomNetRuntimeR30、AtomNetStoreR30、AtomNetSessionR30、AtomNetProgressR33、AtomNetPublicationR31 同步改样本、游标与身份。

倒退序号、期内换序、重复位置、换输入四例须拒绝且状态字节不变。合法分段与连续运行逐步一致。

核对文件包括 `RuntimeCoordinatorR26.java`、`ResearchPoolR27.java`、`ResearchDirectorR952.java`、`ResearchTrainingHookRegistryR952.java`、`RollingLearnerR343.java`、`AtomNetSessionR30.java`、`AtomNetTrainerR27.java`。

### A19　modelReadback　·　4 项

冻结频率对照、冻结神经网络、实时更新网络同机会比较。独立跟踪命中头标签、十分类头和动作校准。比较相同日历与可用日历，分开最多 120 行对照和单独 128 行实验。

三支分别读回更新数、分数、动作、耗时与失败。恒定 0.30 或只更新权重不能计为策略提升。

核对文件包括 `DevelopmentTrainerCP9.java`、`DevelopmentProductionCP12.java`、`RollingLearnerR343.java`、`RollingFrozenPublisherR343.java`、`ResearchDirectorR952.java`、`DevelopmentInputCP9.java`、`AtomReplayR27.java`、`AtomNetR27.java`、`NumberRankerAdapterR30.java`。

## W07　多机制创造、父代消融、进化和融合

[原 171 个验收键与文件职责](../STARCORE_R34_4_FIELD294_REV16/batches/W07.md) · 每端 1149 个命名场景

### A20　direction　·　722 项

修复差窗生成，按有效输入和可执行输出登记新思路。按编译通过、行为新颖、独立确认分层分配预算。新增嵌套和反向各 240 组。对全库与亲本分别判重。每个机制都要看到行为与数学假设。

10 位置乘 6 对窗口乘 4 提示。非平坦探针不许同窗归零。另完成第 16 机制、第 41 结构的原边界回归。

核对文件包括 `ModernFamilyFactoryCP12.java`、`CandidateCompilerR952.java`、`CreationChangeKindR343.java`、`ResearchDirectorR952.java`、`CandidateAstR952.java`、`StructureGeneratorRegistryR30.java`、`ResearchContextR30R1.java`。

### A21　offspring　·　424 项

有序差窗变异越界时尝试反向，相邻窗口不能塌缩。对嵌套图递归复核每个相关节点，失败不计出生。补 CrossoverOpsR27、BranchR23，测 120 次窗口移动、240 次交叉、60 次自交和四种消融条件。

60 种端点移动逐例核对。双亲融合另做分别去支和同源重复，任一支无贡献不能算有效融合。

核对文件包括 `ResearchFeedbackCP12.java`、`MutationGraphCP12.java`、`EvolutionControllerR952.java`、`TypedGenerationRuleR342.java`、`ResearchConsumptionStoreR31.java`、`MutationOpsR27.java`。

### A22　generationDecision　·　3 项

按确认后真实增益保留冠军。研究保留失败图用于定向修复，探索支路须记录冷却、撤销及新的独立目标。研究可继续，三轮未胜不得晋级。保留父代摘要、同目标配对、失败归因、淘汰和新预算。

完成三轮故障注入或回放，分别验证两亲、简单对照和旧冠军。改写后段标签不得改变早期选择，负收益不晋级。

核对文件包括 `FamilyRegistryR26.java`、`FoundryCampaignR26.java`、`AtomNetRuntimeR30.java`、`AtomNetPublicationR31.java`、`ModelSurfaceStoreR30.java`、`MatrixBindingsCP12.java`、`PolicyAstR27.java`。

## W08　矩阵、18 项研究图和动作消费

[原 237 个验收键与文件职责](../STARCORE_R34_4_FIELD294_REV16/batches/W08.md) · 每端 119 个命名场景

### A23　matrixReadback　·　47 项

矩阵依类型选择合法输入。条件转移的训练和冻结使用同一完整前缀。非开奖型矩阵必须核对原始回执。R930/SU2、CP12、R952 分账。两类纯来源先跑，三类学生与其余证据各有唤醒源。

20 类分别按真实数据或明确缺件核对权威来源，另测同末期不同支持数、乱轴、断期、超时和缺回执。

核对文件包括 `MatrixResearchR30R1.java`、`MatrixRegistryR30.java`、`MatrixSnapshotFeedbackR930.java`、`ResearchStudyTaskR30R1.java`、`MatrixBindingsCP12.java`、`MatrixHistoricalDrawCP12.java`、`MatrixProjectionCP12.java`。

### A24　researchEffect　·　27 项

逐图记录问题、样本、消融、下一消费者和实际变化。只读图登记其读取动作。依据原始研究数据生成，禁止读图缓存反训。从 StructureStudyR30R1 经 ResearchContextR30R1 到修改及首次消费，补九组 128 种子无效输入和随机流检查。

逐张完成有数据原件、缺失原因和复测。无效提示 512 组输入（128 个种子）不得改变未干预随机流或记有效贡献。

核对文件包括 `ResearchObservatoryR30R1.java`、`ResearchContextR30R1.java`、`ResearchConsumptionStoreR31.java`、`ResearchPoolR27.java`、`ResearchStudyTaskR30R1.java`。

### A25　renderedData　·　45 项

修复统计图、图标、标题、单位、窗口与明细。来自同一版本的已提交数据，保留真实零、空、等待、读取失败。把 16 张逻辑表纳入与 29 张图同一读回程序，逐项核图标、数值、日期与空态。

29 项统计视图逐一验点、图标及明细。对象台账内其余表和图沿用原键验收，不以截图数量代替。

核对文件包括 `ResearchWorkbenchRepositoryR30R1.java`、`ResearchTableAdaptersR30R1.java`、`ReportObjectIndexR30.java`、`ChartsRepositoryR27.java`、`ResearchWorkbenchActivityR30R1.java`。

## W09　独立未来、选择、证书及唯一真实门

[原 177 个验收键与文件职责](../STARCORE_R34_4_FIELD294_REV16/batches/W09.md) · 每端 53 个命名场景

### A26　armOutcome　·　6 项

冻结配对双方、规则、时段、弃权口径、预算和停止条件。锁定未来开始点，禁止回填。

两臂同机会且实际完成，缺臂、迟到、重训后混版本和选择段复用均拒收。工程夹具必须隔离。

核对文件包括 `FrozenCandidateAdapterR958.java`、`CandidateCalibrationR932.java`、`ResearchEvaluationRunR967.java`。

### A27　qualityDecision　·　16 项

逐项落实 Q01 至 Q08，复算每个必要亲本、消融、强对照与冠军的配对差异及校正后下界。选择段第一不能直接晋级。原八门各测正反例，拒绝重复使用历史区间。

八门各验正反边界。历史命中高、恒分、小样本、重选起点、超预算均不得通过全部质量门。

核对文件包括 `SequentialQualificationR27.java`、`CertificateGateR27.java`、`FixedResearchWindowR932.java`、`CertifiedPredictionR974.java`、`CertificateBundleServiceR929.java`、`ImprovementStoreR31.java`。

### A28　gateReason　·　23 项

追踪合格池到唯一正式入口的实际选择，记录被更高优先级占用和最终拒因。重验授权、冻结及申领时点。在原 18 个方法场景外验五个应用场景。生产写入必须唯一、可核、可结算，关闭外部交易。

受控正例和 17 个异常条件逐一验证。另在隔离完整应用测合法写入一次、同键重入、撤销、回滚及结算，禁用外部交易。

核对文件包括 `EvidenceContractStoreR31.java`、`DecisionGateEngine.java`、`CertifiedPredictionR974.java`、`SettlementTaskStoreR36.java`、`V51RuntimeOrchestrator.java`、`V51CandidateRealGateR915.java`、`UnifiedResearchChoiceR932.java`、`MainlineBridgeSU2.java`、`MainlineAdapterR31.java`、`MainlineFreezeProofR31.java`。

### A29　populationDigest　·　8 项

按独立结构、有效行为、已训练、已使用、独立未来、持证、正式冻结、正式已结八段展示名单与阻断。

逐项重算八段分母和集合差异。可解释每个持证未用目标，回放、影子与正式的命中互不借用。

核对文件包括 `FactoryCapabilityExperimentR31.java`、`FactoryCapabilityStoreR31.java`、`FrozenConfirmationR30.java`、`XiIncumbentSU2.java`。

## W10　整包联测、回归与发布读回

[原 522 个验收键与文件职责](../STARCORE_R34_4_FIELD294_REV16/batches/W10.md) · 每端 12 个命名场景

### A30　retestDigest　·　10 项

从旧库升级和干净安装两路重跑，逐批对照实际合并树。重启、后台、矩阵、图表、导出和报告反算合并验证。

十批的改动、测试、原件和冲突逐一重放。隔离补丁的字节核对不等同于 Android 联编通过。

核对文件包括 `vivo294_report_device.py`、`b10_coverage_cases.py`、`ReportSnapshotR30.java`、`ReportSemanticVerifierR31.java`。

### A31　packageDigest　·　2 项

使用原签发链上更高版本。包内身份与构建、发布、重新下载逐字节核验，保留旧证书与数据库。工程的隔离传输与真实发布下载分开。重验已交付字节和签名身份。

候选文件和授权交付回读各验一次。工程测试可隔离验证本地传输，正式发布仍须独立真实下载回执。

核对文件包括 `b11_delivery_cases.py`、`build_identity.py`、`release_identity.properties`、`prepare_field_batch.py`。
