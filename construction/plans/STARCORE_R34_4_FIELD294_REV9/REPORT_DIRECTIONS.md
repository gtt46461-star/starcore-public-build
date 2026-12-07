# 294 检测报告给出的研究方向与返修验收

依据为 294 原包中的 UPGRADE_DIAGNOSIS.json、STRATEGY_MATRICES.json、DIAGNOSTIC_SCOPE.json。逐项回看 296 源码提交 `3d1743718be7`。三份正文 SHA、八组原始方法、现场表行数、同一期多尺度分母见 [报告取证表](audit/report_directions.json)。下文中 **报告观测** 指原包已见数据，**施工** 和 **验收** 是后续工作。

## 报告真正提出了哪些能力需求

报告列出八项有明确接口的需求。家族训练被标为已阻塞，其余七项有接口声明、运行待证。提议新增能力的数组为空。165 个对象的改进案例全部注明缺本案例所附的工程回执和新的独立效果证据。旧批次工程回执的核验范围另见旧批次对照。八项是这版诊断器能检查的集合，将来发现新的机制或缺失的消费环节均可登记扩展。

| 报告需求 | 296 现有生产方法 | 施工与验收 |
|---|---|---|
| TRAINING_FAMILY_EXECUTION | FamilyRegistryR26.build、FoundryCampaignR26.step | W05—W07 在同一候选重开训练输入、父代字节、ABI、游标、梯度和已提交权重。停于队列的恢复原任务；ABI 不兼容的保留父代，以独立新身份冷训练且成绩归零。 |
| TEN_POSITION_TRAINING_SURFACE | AtomNetRuntimeR30.step、ModelSurfaceStoreR30.surface | W06—W07 查十位置样本、优化器提交、已发布模型和同哈希调用。下方列出部分发布、缺位置、重启的拒绝用例。 |
| RESEARCH_ACTION_CONSUMPTION | ResearchObservatoryR30R1.step、ResearchConsumptionStoreR31.completeWithin | W07—W08 用同一输入帧、动作和原始结果核对下轮预算、算子或候选改变；重复执行同一动作仅留一份有效结果。 |
| INDEPENDENT_QUALIFICATION | FrozenConfirmationR30.evaluate、QualificationInboxR29.consume | W09 以同一独立机会的事前冻结、揭晓、协议、分母和证书重演；混入开发回放、复用父证、补录冻结均须拒绝。 |
| DECISION_SETTLEMENT | DecisionGateEngine.decide、SettlementEngine.settleLatest | W03—W04 对照正常服务实际选用的决策协议及其唯一提交者，以原决策 ID/期号回读权威交易和结算；重报开奖只结一次，遗漏赛前冻结逐期留因。旧目录的方法名不能替代当前链的实际调用。 |
| TABLE_SOURCE_AUDIT | ResearchTableAdaptersR30R1.readPageR31、ResearchTableAuditR32.audit | W08 在同快照逐表复算分母并核对两页及末页；有效空集、来源不可读、取消和筛选后空集分别显示。 |
| PERSISTED_FAULT_TRACE | DiagnosisTraceReaderR33.captureSingleSelect、DiagnosisProofR33.classify | W01/W02 用同水位的 event_id、owner、fence、operation 回读原故障再复演；共用 owner 的积压只用来定位。 |
| CAPABILITY_NEED_DISCOVERY | CapabilityNeedRegistryR335.needs、CapabilityNeedDiagnosticsR335.capture | W01/W07 给发现的新需求登记生产者、所需类型、正常消费者和正反例。资料不可读记未知；有方法但遗漏调用则补调用；既定功能的所有候选实现都经正确签名核实缺失，才登记新增实现。 |

## 六组必须接通的研究活动

**1. 原子、因子与分子。** 现场 `r30_atom_contribution=64`、`r27_atom_score=0`、`r952_world_atom=0`、`r952_world_molecule=0`；另有 `research_molecule_seed_v2=1303`（均标为 VALIDATED）、`research_molecule_use_cp12=0`。这些是不同来源、不同用途的行数。W05/A15 先让 `r27-replay-dataset` 发布 `r27-evolution` 实际请求的 pin。W07/A20、A22 从 `strategyv2/AtomWorldR27.atomsStep→score→derived/molecules` 读取同一 datasetHash、输入可见时间、缺值掩码和确切切分，保持原分块游标。对一项因子应能重演移除该输入后同一期的损失差、有效支持数、跨块一致性和成本。若不能区分支持稀少与真实增益，保留研究状态。将合格的有类型输入连到 `r952/MoleculeCompilerR952.compile` 的完整 DAG 入口，确认依赖、形状、滞后、缺失处理和图摘要。沿 `r952/ModernSeedFactoryCP12.maintain` 与研究 Director 既有登记路径，把合格种子、图、候选、实际训练消费逐键连起来。原 4200 行种子文件的校验和单图的深度/成本限制均需保留；另产出的新结构使用各自来源和身份。验收包括原子单独使用、前序交互、去边消融、缺原子、循环图、未来时点输入，以及进程重启后同一图只认一次消费。

**2. 十位置的真实深度学习。** 现场 `r30_atomnet_sample=2150`、`r31_atomnet_sample_stage=720`、`r31_atomnet_publication=19`；`r34_atomnet_optimizer_step`、`r30_model_call`、`r30_model_surface` 均为 0。报告 atomNet 汇总的训练样本、是否可消费等字段为 null，容量附录另一次只读观测给出 publishedPublicationRows=19、publishedModelRows=0。须按原 publicationId 重开状态，区分阶段提交与可供预测的权重。W06/A19、W07/A22 通过 `strategyv2/AtomNetRuntimeR30.step` 的既有恢复分支载入同 dataset 及 checkpoint，沿 `appendPositionInputs→AtomNetTrainerR27.pretrain/online→appendOptimizer→AtomNetPublicationR31.Prepared.publicationBatch` 的调用和事务顺序保存输入摘要、实际训练损失、模型前后哈希、优化器和重放随机状态。只有可消费发布才能由 `AtomNetStoreR30.publicationModelR31` 开出，再由 `AtomNetRuntimeR30.forecast→ModelSurfaceStoreR30.surface` 记录十位置研究预测与模型 ID，另核实正常在线 `ModelSurfaceStoreR30.prepareLive` 路径是否消费同一冻结模型。对合法已结算行按 role 分区学习；历史开奖生成的 PIT 训练行只进其原训练角色，无赛前冻结不能产生正式策略命中。验收用同 checkpoint 恢复和连续运行比较下一步输入、优化器与输出；故意缺一个位置或传错 epoch 应保住上一完整模型，同时留下缺项。另以有信号的工程样本验真实权重更新，以无信号样本验能训练且可以不被选中。归档 task 的失败和训练 task 的停点分别取证。

**3. 教师与学生。** `FamilyRegistryR26.build("F23")` 原依赖未绑定，报告的原教师供给与蒸馏效果都未确证。296 在 `strategyv2/RuntimeCoordinatorR26.ensureTeacherBindingR342` 已按启动和 foundry 时隙尝试注册，间隔最少 60 秒。W07/A22 在实际消费者进程沿 `LegacyTeacherOwnerR26.register→FamilyRegistryR26.bindLegacyTeacher→DistillationFamilyR26.update` 查原 `research/r967_history/R908_125_algorithms.tsv`、教师身份、状态摘要、语义角色、内存租约、当前行因果视图和重试理由。另查到一处跨进程取证缺口。App 清单将 ReportExportServiceCP4 放在 :diagnostics；CapabilityRegistryR30.all 从当前进程的 EXECUTABLE 和 ADAPTERS 判断 F23，ReportObjectIndexR30 也直接读取 FamilyRegistryR26.legacyBinding()。据此只能确认报告采集进程观测到未绑定。给实际 foundry 注册、生成学生、蒸馏更新各保留含进程代次和哈希的已提交回执，报告按快照只读关联，并分列“采集进程可见”与“生产进程实际绑定/调用”；分别验生产已绑定而导出进程未加载、两端均未绑定，保留两种结果。F23 已有来源是按原资产 VM 形成的偏好投影，学生有自己的先前状态和权重；不得用新神经模型或随机教师顶替这项兼容契约。对同一输入、随机种、预算及切分，比较保留教师和取消教师的学生；记录混合目标、教师实际被读的样本数、梯度、标签到达后的参数变化和下一次预测。无源、错状态、教师看见未来时只隔离相应训练，其他合格家族应获时。新的教师或表示学习机制以新来源另行登记。

**4. 多尺度、反证和分块研究。** R80 的研究探针固定窗 48/240/960、步长 1/2/4/8，294 在四个步长已结算目标依次为 3、3、3、2，命中 0、0、1、1；同一目标共识冻结为 0。总共观察到 6 个机会目标，各步长重叠。W07/A20—A21 继承 `MultiHorizonProbeR80.fit/captureOptional` 和其原协议，把每个尺度的冻结目标、输入窗口、基准、损失、出手和拒绝分别回读；新增尺度、机制、对照以独立版本预登记，禁止按这几行选胜再改旧协议。旧 S4 连续形态诊断建议仅检测，每 500 期重新拟合。报告旧文本写有 7229 次，结构化 findings 的标记为 `STALE_UNRECHECKED`，同快照 REFIT 实测历史总次数为 null。W08/A23 由 `strategyv2/ContMatSU2.update/verified/lastRefitOriginalSha256R335` 回读新观测的原件。原检验以两半同方向、每半至少 200 个有效格、全位置绝对 z≥2.5 或单位置≥3.5 为条件；当次未证实保留监测，满足也只进后续候选。稀疏交互可试去跨位边，状态模型可试去时长项，注意力可试均匀权重，多尺度时序可分别去长层/短层，符号公式逐子树消融。F01—F24 等每项原始对照见逐对象行动表。对每组另记等预算更简单基准、预登记切分和下游消费的结果。

**5. 教师、反馈、贡献矩阵和研究图。** STRATEGY_MATRICES 的 19 个 R930 类型加 1 个 SU2 因子教师束有 20 个可追踪静态绑定、0 个对象保留生产快照。R952 的 50 行矩阵快照与此并行存在；不能跨命名空间抵账。W08/A23—A24 保留 `MatrixSnapshotFeedbackR930.settle` 的目标与标签校核，让结算后生成的反馈只在后续合法目标生效；在 `r952/MatrixSnapshotBusR952.enqueueCP12/commitProjectionCP12/expireInputsCP12` 按输入键追投影的完成、过期和实际研究消费。要检验某因子或矩阵开关对策略的影响，交 `MatrixAttributionCP12.readStudyCP12/fenceStudyCP12` 固定相同冻结、候选、数据定义和截止。逐对象登记实际维度、单位、缺值掩码、producer、目标和源哈希；已有 20 类尽其原定用途接入算法，不拼成一张统计表。R01 追结构窗口到子代，R02 追预测误差到失败簇，R05 追处方到可执行 AST，R10 追算子比较到下轮预算，R18 只读串联证书、决策和结算。验收时重开研究图所引用的原帧、动作与实际消费者，调换目标、重复动作或只有图像都不得签收研究完成。

**6. 世代改善和研究处方。** `sourceEvidenceR335` 中 GENERATION、ATOMS、TEACHERS、MATRICES 各自记录 0，OPERATORS 与 REPAIR 的原进化检查点缺失，记录数为 null。另一个 R26 账本的 50 次尝试不解决这些缺件。W07/A21、W09/A26—A29 通过 `strategyv2/DiagnosisEvidenceR335.paired/operators/repairs` 读取真实双亲、变异/融合动作、同一目标的父子评分及执行代价。任何结构子代从开发分拣再到新独立冻结，沿已存在的证书与唯一决策入口。对子代无增益、贡献只来自少数分块或频率收缩、不确定区间跨零等情况保留结果及去向，原合格上层策略保持服务。原诊断的 9 个探针家族各自曝光为 0，同期无冠军证据。报告没有测出一条已验证优秀的新公式。后续结果以新增独立同目标样本、有效机会分母、频率和风险门原件判定。

## 批间验收原件

每个研究行为以“输入数据版本及可见截止 → 图/模型/父代 → 干预或优化器前后状态 → 同期对照与预算 → 下游产物及重开方式”留证。W06 验输入和训练；W07 验子代或真实拒绝；W08 验矩阵与图的生产消费；W09 验经认证者可精确结算及未达标者仍被原门拒绝；W10 在正常服务触发的同一运行中复验以上连接。可控数据的有信号正例和无信号反例写入工程账。手机数据继续按源角色生成报告，诊断导出保持只读、可取消、可重复。294 的已有数据与原始诊断回执只追加新证据，不重写旧结果。
