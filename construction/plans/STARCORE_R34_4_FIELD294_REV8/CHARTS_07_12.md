# R07—R12 研究图的逐图施工与验收

294 的 DIAGNOSTIC_SCOPE.json 中，r27_policy 为 0 行、r27_lineage 为 0 行、r27_expert_proposal 为 24 行、r30_frozen_confirm 为 0 行、r33_research_applied 为 0 行。r30r1_chart_cache 保留 28 行、r30r1_analysis_run 保留 32 行、r30r1_research_measure 保留 538 行。R30_REPORT.json 的 objectIndex.researchCharts.objects 给六图都列了历史缓存引用，输入可用性皆为 null，当前来源产出、出生消费和非出生动作数皆为 0。以下缺件结论限于该快照；报告未保留每次尝试逐次发生的顺序。应用基线 296 的提交为 3d1743718be7905fd700856f6a336e26afe9f7c9。

W05 恢复不可变回放与版本，W07 从正常出生、谱系、训练及冻结 owner 供数据，W08/A24 修图的产消，W09 保持独立确认与资格隔离。若要用 R952 出生支持 R27 的现有研究图，先验证两端的每期十类概率、K3 动作、掩码、模型 ABI、位置和可见时间一致。无法忠实转换的图应从该引擎原生输出计算同指标并单列版本；禁止向 r27_policy 或 r27_lineage 注入替代终态。不依赖页面打开。所有帧记 view/run、source、ABI、dataset/revision、role、输入界限、原件与哈希、机会/有效配对/缺失数。所有研究动作再记来源帧、实际执行、前后值、产物、重试结果。R11 用正式只读回执，研究动作在 R11 为不适用。

## R07　分子协同与冗余贡献

**输入与现场。** SELECT；既有同位置二子 add 树，或两个不同同位置策略经合法组合。四臂是均匀分布、A、B 和 A+B。r27_policy 为零，快照中学生选择查询无输入。恢复时核 dataset、策略 hash、原更新器与四臂温度各自只在 TRAIN 拟合。

**当前实现与下游。** Observatory 用同一期十个号码的概率计算四臂半 Brier 损失 L=½Σ(p−y)²，交互量为 L_A+L_B−L_AB−L_0；返回四臂损失和 nodeCost。ResearchContext.molecule 仅消费 lower>0、深度≤3、节点≤16 的子树。DerivedAtomR27.molecule 把它作为真实构图输入。保留其探索分支。

**数学干预与拟修改。** 在同一组完整64期块上同时计算单亲优势 L_A−L_AB 和 L_B−L_AB。只有两者下界均为正、成本符合预注册约束且达到原支持门，才把增益明确的组合加入下轮候选。超加性为正并不保证超过最佳单亲。记具体子树、父节点、基准与实际使用该子树的后继 AST；性能不足的图可剪冗余分支并重新开发训练。

**通过。** 用真实四臂、完整块、原支持门与原版评分器复算；从下一轮出生记录打开新子树及来源 run。分别回归单亲胜出、组合胜出、置信区间跨零，保留后续快训、同机会配对与资源记录。

**拒绝或等待。** 缺组件、跨位置拼接、重复源、未来标签、超深树、协同为正但组合输给单亲都要留下原因。计时缺失单报未知。页面能打开空状态和历史数据。

固定源码　[ResearchInputContextR33.java:35](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchInputContextR33.java#L35) · [ResearchObservatoryR30R1.java:55](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L55) · [ResearchObservatoryR30R1.java:56](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L56) · [FusionStudyR30R1.java:12](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/FusionStudyR30R1.java#L12) · [ResearchContextR30R1.java:144](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L144) · [DerivedAtomR27.java:94](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/DerivedAtomR27.java#L94)

## R08　思路族行为差异与机制覆盖

**输入与现场。** TRAIN；同位置、同数据修订和同截止的稳定策略 AST，BirthGate 使用最多500期训练探针。r27_policy 为零，不能从快照抽到学生。旧缓存不构成当前探针测试。

**当前实现与下游。** Observatory 调原 BirthGate.check 取签名，对合法可比对的签名算 Jaccard。原出生门有 0.95 重复阈值。ResearchContext.mechanismCreditR335 按族内不同 position|signatureHash 记最多4个当轮信用，EvolutionLoop 实际分配家族预算，并有下一轮实际使用记录入口。信用上限不应转成新机制总量上限。

**数学干预与拟修改。** 以独立于显示名的机制键聚合并输出相似度、位置、签名支持与取样范围。用另一个有独立身份的 SELECT 开发帧测同目标误差相关；R08 原训练探针仍禁止读取这些标签。证实存在不同行为且能覆盖开发失败域的机制获探索配额，再入正常训练。统计每个受配额机制的实际出生、训练与弃权，不给换名同图追加信用。

**通过。** 固定 probe 比较异名同行为、同名异结构、相同/不同位置和全弃权；观察原配额、下一轮真实执行、实际子代及分母。修改探针后的开奖标签，验证当时探针和分配字节不变。

**拒绝或等待。** 拒跨位置硬比、改阈值就算新机制、空签名算胜率、把训练探针差异当独立质量；支持不足允许继续采集，禁止用虚拟签名填图。

固定源码　[ResearchInputContextR33.java:35](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchInputContextR33.java#L35) · [ResearchObservatoryR30R1.java:59](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L59) · [BirthGateR27.java:129](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/BirthGateR27.java#L129) · [ResearchContextR30R1.java:162](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L162) · [EvolutionLoopR27.java:218](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java#L218) · [ResearchContextR30R1.java:186](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L186)

## R09　专家处方落地与归因

**输入与现场。** SELECT。联表顺序为专家处方→子策略→父子谱系→同 dataset 父策略，且父子位置相同、都能重放。294 有24份处方、0条策略、0条谱系。这一次快照的连接结果必为空。

**当前实现与下游。** 296 的 stored 查询最多16个联表行并保留最多4个配对点。用原父与真实子代的逐期 SELECT 损失算 gain。ResearchContext.expertR335 要求支持≥200、区间方向明确再分配，保留 0.25 探索；EvolutionLoop 调用具体专家提议并形成候选。缺输入时回到原探索逻辑。

**数学干预与拟修改。** 出生事务保全失败簇、可反驳假设、专家、父/子实码及执行效果。按原处方身份分页追踪所有已提议项，包括拒绝与无子者，展示最多4点不限制审计分母。用同目标配对损失改进及反例更新下一轮专家权重，结果须回到真实被选专家、改过的子树与训练任务。

**通过。** 固定原权重作控制，记录同一条件下的处方、带来源的子代、对齐父子损失、区间、配额与下一轮实际调用。不同专家读取同一子代时确认原贡献来源，重复导出幂等。

**拒绝或等待。** 24份文字、审计型无子处方、缺父/谱系、跨 dataset、只挑最优子代或未完成训练均不可视作有效处方；分别报数，不伪造子代。

固定源码　[StoreR27.java:165](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StoreR27.java#L165) · [StoreR27.java:209](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StoreR27.java#L209) · [StoreR27.java:184](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StoreR27.java#L184) · [ResearchObservatoryR30R1.java:75](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L75) · [ResearchObservatoryR30R1.java:77](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L77) · [ResearchContextR30R1.java:164](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L164) · [EvolutionLoopR27.java:259](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java#L259) · [ExpertProposalsR27.java:29](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ExpertProposalsR27.java#L29)

## R10　变异算子增益与计算成本

**输入与现场。** SELECT；r27_lineage 中的父子、r27_policy 中的两份原件、真实算子、相同机会与已测资源。两表均为空。AST节点数、已提交/未提交尝试和各自的 CPU/墙钟时间各有单位。

**当前实现与下游。** Observatory 重放父子 proper loss，ImprovementStore.readOperatorCost 按身份取成本。ResearchContext.weights 优先用 EVOLUTION_CREDIT 矩阵，否则选 R10；EvolutionLoop 读取 opWeights。现有按区间调权并保留 0.25 探索，帧记录成本不代表下游已经按成本择优。

**数学干预与拟修改。** 补父策略的 dataset 过滤，并单报不可比项。在同预算上限中比较逐期 L_parent−L_child，同时核对原提交切片的 CPU、墙钟、失败和缺测。在预注册成本约束内保留增益与成本上不受支配的算子，再按原收益区间分配；缺成本保留原权重、登记补采。区分来源是图还是矩阵，回执关联实际选中算子和子代。

**通过。** 同种子、同机会、同预算分别跑原权重与新分配；重开成本原件、前后权重、下一轮实际算子、子代和净损失。覆盖高收益慢、低收益快、负收益三种算子并记录未提交尝试耗费。

**拒绝或等待。** 禁止把节点数换算 CPU、缺失耗时当零、把矩阵调整冒记为 R10、窗口不足仍签收益；只变预算没有执行记录不能签实际应用。

固定源码　[ResearchObservatoryR30R1.java:81](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L81) · [ImprovementStoreR31.java:90](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ImprovementStoreR31.java#L90) · [ImprovementStoreR31.java:111](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ImprovementStoreR31.java#L111) · [ResearchContextR30R1.java:146](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L146) · [ResearchContextR30R1.java:148](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L148) · [EvolutionLoopR27.java:212](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java#L212)

## R11　父子同期配对与独立确认

**输入与现场。** CONFIRM，只读。r30_frozen_confirm 的 task_key、父子身份、数据集、预冻结窗口、result_json 中的 pairedImprovementR31。294 本表零行，不能从快照恢复配对值。报告原对象 lifecycleR31.consumed 为 NOT_APPLICABLE。

**当前实现与下游。** FrozenConfirmationR30.freeze/evaluate 固化并评价独立确认，Observatory.confirmationPointR11 从完成状态和原 task/父子/dataset 匹配的结果投影。ResearchResultContractR31 禁止正式图进入研究优化。读图与真实确认原件之间要求可核；做一条研究消费回执反而违反合同。

**数学干预与拟修改。** 在正式图中逐机会对齐父子，只展示原指标 PAIRED_ACT_UTILITY_MINUS_BASE、样本数、区间、负差、状态与缺件。由原冻结确认及资格 owner 决定可否接续独立 FUTURE 评估。改进子代只准来自分离的开发 SELECT 比较；不以 R11 曲线改变参数、家族权重或模型，不把历史 CONFIRM 计为自然未来收益。

**通过。** 经原流程封存并比较同目标的正差、负差与无差例；重新读取同一 task、模型、窗口、分母和确认原件。核下游正式登记的真实来源，验证既无训练标签回流也无图表直接授权。

**拒绝或等待。** 错父、换窗、缺 hash、空表、摘要未附原值以及用确认结果优化提案时必须拒绝或显示未知。改变密封确认结果，先前已产生的开发分配及训练状态必须相同。

固定源码　[ResearchObservatoryR30R1.java:95](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L95) · [ResearchObservatoryR30R1.java:154](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L154) · [FrozenConfirmationR30.java:72](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/FrozenConfirmationR30.java#L72) · [FrozenConfirmationR30.java:104](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/FrozenConfirmationR30.java#L104) · [VerifiedImprovementR31.java:20](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/VerifiedImprovementR31.java#L20) · [ResearchResultContractR31.java:32](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchResultContractR31.java#L32) · [ReportResearchConsumptionR343.java:108](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportResearchConsumptionR343.java#L108)

## R12　融合互补与共同失败区域

**输入与现场。** SELECT；不同身份、同位置及同数据修订的两个可重放父策略。原实现对特定精确集合策略另作排除，不能直接套该算子。r27_policy 零行，此快照不能找到父对。

**当前实现与下游。** FusionStudy.pair 核十数概率合法性，在匹配行算标量 K3 残差 pHit−hit 的相关和共同失手数。ResearchContext.fusionFrameParentsR335 在未选矩阵分支要求两父都在档案、n≥200 且 |corr|<0.6；FusionOpsR27.fuse 生成独立身份。图中这一相关量与“十个概率分量逐一相关”含义不同。

**数学干预与拟修改。** 分列两父均出手、单方弃权、双方弃权、缺结果的分母。互补仅用于提出融合。仅在 TRAIN 拟合权重或门控，将融合子代与每个单体、等权概率组合在同一 SELECT 完整块比较。记父哈希及冻结、生成法、均匀对照、子代、成本与下一轮独立评估，以改进每期十数评分或弃权，任何正式资格由子代重新获得。

**通过。** 同域给一对互补父、一对冗余父和一对低相关但无收益父，核原聚合和相关；读双亲谱系、独立新模型、每个父及等权组合的损失差和区间、下一期冻结或具体拒因。矩阵作来源时另计归属。

**拒绝或等待。** 拒单父复制、跨位置、无方差残差强判互补、用父证书给子代、SELECT 改权后沿用同一批数据当独立检验、缺完整共同机会仍宣称进代。

固定源码　[ResearchInputContextR33.java:35](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchInputContextR33.java#L35) · [ResearchObservatoryR30R1.java:62](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L62) · [FusionStudyR30R1.java:47](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/FusionStudyR30R1.java#L47) · [FusionStudyR30R1.java:58](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/FusionStudyR30R1.java#L58) · [FusionStudyR30R1.java:134](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/FusionStudyR30R1.java#L134) · [ResearchContextR30R1.java:269](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L269) · [FusionOpsR27.java:17](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/FusionOpsR27.java#L17)
