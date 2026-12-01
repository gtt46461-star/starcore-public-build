# 220 家族创建、训练与主链逐批补充

原始依据是 220 的 `DIAGNOSTIC_SCOPE.json` 和 `R30_REPORT.json`。附带的 `tools/audit_220_family_pipeline.py` 先校验两个成员的 SHA-256，再对标记完整的表按 action、candidate、protocol、task、successor 关联。复核结果见 [逐家族原件关联](FAMILY_PIPELINE_220.json)。这些表记录了安装升级保留的历史。应用方法以 `0913044f00ad8696862f0e2a0cbe3caa1529b29e` 为审计锚，开工须比较后续合法源码。

| 220 冻结快照中的家族 | 创建记录 | 候选与开发协议 | 任务与行动 |
|---|---|---|---|
| FREQUENCY、MARKOV | 2 条 REGISTERED | 均为 NURSERY，有各自 AST 和协议 | 旧任务 FAILED_TERMINAL，动作 WAIT_FUTURE。两个可关联的恢复后继均 PENDING，attempt_count=0 |
| TRANSITION、STATISTICAL、RULE | 3 条 REGISTERED | 均为 QUARANTINED，有各自 AST 和协议 | 旧任务 FAILED_TERMINAL，动作 REJECTED。原错误均含 CP12_TRAIN_FEATURE_PAGE、ADMISSION 和 ROLLED_BACK |
| OMISSION、REGIME | 2 条 PROPOSED | 该候选 ID 在候选表及协议表无匹配行 | 动作 PROPOSED，无已关联 TRAIN_CANDIDATE |

7 个动作的 operator 全为 CREATE，action_type 全为 NEW_FAMILY，实际保留了 7 份 AST3 家族提案。5 个已登记候选的训练协议各自声明 1200 个训练样本、1 个间隔期和 120 个验证样本。开发收据 0，不能将这些计划样本计作训练完成。训练队列全表为 14,347 个 MAINTENANCE、44 个 POST_TRAIN、7 个 TRAIN_CANDIDATE。上述计数均从同一份导出复算。没有近期的有效性结论。另有 15 个家族游标，线性、逻辑、树、神经、混合五个游标记载 WAIT_MOLECULE_CATALOG_VERIFICATION，BANDIT、EXPERT、ENSEMBLE 三个游标记载 WAIT_FROZEN_TEACHER，均应保留各自依赖诊断。

## B05 · R344-028 家族创建与原件依赖

`r952/ModernFamilyFactoryCP12.java::maintain/prepare/register` 负责 CREATE。原子目录已核验的 data-only 家族可从自己的游标前进。需要教师、绑定或历史覆盖的家族保留原条件和下一可重试状态。区分轮盘登记、创建 AST 的 PROPOSED、Director 提交 REGISTERED 三步。已保存提案恢复时核对原 AST、source hash 和 selection boundary。沿 `ResearchDirectorR952.commitPreparedCandidateCP5` 的注册事务检查子 ID 和唯一 TRAIN 主键。本批签收至合法注册并入队，B06 接手训练。

正例在隔离工程库同时放入一个教师受阻的家族、一个可构造的独立家族，轮转、在 PROPOSED 后杀进程、恢复；以 family/variant/source_hash 为键查到一份 AST、一条注册和一个初始训练任务。反例换 AST hash、缺合法历史或教师，核对相应行与重试原因，拒绝伪教师或改写旧候选。

## B06 · R344-031 训练应能走到开发产物

沿 `TrainingRecoveryR343.verifyAndResume/commit`、`ResearchTrainingHookRegistryR952.drainTrainingSlotCP11/drainTrainingKindR65`、`DevelopmentProductionCP12.prepare/prepareBatch` 和 `DevelopmentTrainerCP9.step/restore`，记录每个合法后继在下一个有资源的原 TRAIN 槽是否实际领取，并以同一 candidate、action、protocol、input、cursor 读回。缺哪个资源记录哪个资源，后继 attempt=0 无法定位唯一原因。禁止扩大白名单或刷新旧失败记录。逐段核对租约、特征页、checkpoint、模型文件、开发收据和验证区间。同一训练重启后必须得到相同结果或原协议明示的误差范围。

正例分别走新任务、基础设施失败后的唯一后继。在特征页事务提交前后注入死亡、重试，验证原失败留存，一份模型及匹配的开发收据可重新打开。反例更换输入/协议、训练特征跨越目标期、混入验证标签、将开发验证计入自然未来或把旧 POST_TRAIN 计现代 TRAIN 均拒绝。测试在原协议划分的开发前缀内扰动截止之后的数据，要求截止之前已固定的特征、决策与输入哈希不变；标签进入其合法角色后，允许后续评价变化。

## B07 · R344-032 新家族和非 CREATE 演化应分别验证

`EvolutionControllerR952.claimEvolution` 的 SQL 明确排除 CREATE 及已有 family_creation 的动作。故其 registry 修复可改善非 CREATE 演化，对本报告 7 个 CREATE 不构成已证原因。先沿 B05/B06 的家族创建、报名与开发原件复核，再独立覆盖非 CREATE 动作的 durable proposal、图编译、真实子代、父代和训练入队。适用时由 `CreationChangeKindR343.receipt/shapeObject` 读出参数/来源改动与未验证的结构变化；固定双专家融合另需验证两位真实冻结父代及对应模型。对已合法的图级候选执行精确 registry 读取，对需要搜索的算子保留原范围。

让原调度器在多轮预算下接收至少两类可执行的不同数学结构及一项参数对照。登记未入选、失败、无变化和资源等待。正例逐项还原家族 AST 的算子、输入原子、父代、训练协议、结构变更分型与训练读回。反例引入同结构不同窗口、可交换项换序、未注册原子、教师错位、重复 action；核实同源训练与出生计数幂等。工程夹具检验多类结构能够被执行，自然稳定性由独立未来机会检验。

## B08 · R344-037 研究图消费验收

`strategyv2/ResearchContextR30R1.appendAppliedR335/allocationReadbackR335` 对 R08/R09 的分配建议有可跟踪入口。用同一 source、role、dataset、run、frame、contract 做真连接，分别读回变动前、提交后及下一轮实际采用的预算或权重，并验证正负方向。图表分子仅取合同允许的正式产出或合法消费。对只读 FORMAL 视图保留 N/A，对有输入但投影为空、不同版本帧、NO_OP 和待生成数据分别给实因。满足展示的数据在离开页面、重启并回到页面后仍从同一原件得到。反例将旧帧换进新 run、将 CONFIRM 传入优化，要求消费拒绝，保留历史可读和原图。

## B09 · R344-043 主链证书需要验证到实际结算

在隔离工程库从既有 R929 发布者运行到 `V51RuntimeOrchestrator.runR36/buildRankedActionStage`、`UnifiedResearchChoiceR932.freeze`、`CertifiedPredictionR974.prepare/evaluate`、`V51CandidateRealGateR915.evaluate/verifyAuthorized`、`DecisionGateEngine.decideV51B12`、`CertifiedPredictionR974.beforeInsert` 和 `SettlementEngine.settleFastByLatestDraw`。合法 exact proof 进入已存在的 CONTROLLED_PROBE 流程，需核实原签名授权通过、赛前唯一 K3 已提交、同一期开奖后同一张真实类型工程交易只结算一次。采用隔离工程身份，工程交易不进入自然证据或生产账本。不得启用全局 R35 常量或直接往 REAL 表填行。

以冻结前晚到、窗口外证书、错 selector、撤销、号码重复、目标期开奖后重放、两个合资格候选竞争同一期、同期开奖重复送达及进程重启做反例。原有资格和冲突规则决定是否授权。核对最终出手期号、评价分母、唯一交易标识、结算结果、影子分账和拒绝原因。原 B09 证书 raw CAL 及 registry 正反验收继续执行。

## B10 · R344-045 同一 44 指标的两层结果

对每个 metric ID 保存 `metricResults[i].status` 与 `metricResults[i].r31Evaluation.status`、定义版本、role、分母及来源。220 顶层为 35 项 INSUFFICIENT、5 项 RECORDED_UNVALIDATED、其余 BLOCKED、UNKNOWN_SOURCE_MISSING、NOT_DEPLOYED、UNKNOWN_STALE_SYNTHETIC_SOURCE 各 1；同一 44 行的 R31 评价为 38 项 UNKNOWN_SOURCE_MISSING、3 项 INSUFFICIENT_ZERO_SAMPLES、2 项 MEASURED_REQUIRES_VALIDATION、1 项 NOT_PROVEN_NOT_NATURAL_ROLE。M06 顶层有未验证记录且 R31 同期样本为 0，两值须同时展示。正例逐 ID 复算两种直方图并校验总数各 44。反例交换两个状态、删掉一层、重复一个 ID 替换另一个、将缺分母转零或把工程回放计自然资格，都必须返回具体 ID 和字段。新版本按自身原件重算，无义务复制 220 的数值。
