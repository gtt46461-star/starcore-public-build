# R01—R06 研究图的生产、行动和复核

现场来源为 294 原包 UPGRADE_DIAGNOSIS.json 的 capabilityRepairR32.rows；代码基线为 296（3d1743718be7905fd700856f6a336e26afe9f7c9）。六项各自记录 NO_RECORDED_OUTPUT、本源码已产出帧 0、真实消费回执 0、输入是否可用和改善效果未知。原快照共享调度记录出现 IMMUTABLE_REPLAY_DATASET，未提供独立数值复演，不能据此确定六个对象各自的根因。各图的输入、介入及接受条件如下。W05/A15 先复核输入 pin，W08/A24 负责产消，研究和资格结果分别由 W07、W09 复核。

## R01　多尺度结构状态与可用窗口

报告登记量为 `STRUCTURE_STATE`，登记消费者为 `StructureGeneratorRegistryR30`。现场对象原件 SHA-256 为 `b940a4b87635f4a77e11fc30bd914d3c3ded898b4458a8686b1a301f36761ac4`。

**原始输入与现有计算**　不可变 ReplayDatasetR27 的 SELECT 前缀。十位置分别估计下一期奇数、大数、原位重号，预登记窗口 8、32、128、512。奇/大概率 (c+1)/(w+2)，重号 (c+1)/(w+10)，共 120 个单元。任一窗口遇断期返回不可用，保留各自可见末期、位置和支持数。

**源码问题与修改**　compute 现于 selectTo 计算预测，header 却给 dataset 最末行序号+1。若后面还有留出段，两者指向不同目标。改 header 接收明确的 base/target，按 selectTo−1 的合法基期和游戏日历解析下一目标，校验 dataset 边界。ResearchActionPolicyR33 当前仅要求 |value|>1e-12；在平滑概率下该条件几乎恒真。把 endpoint 和既定基准 0.5/0.5/0.1 传入 Window，允许平坦状态只记未触发；以 SELECT 之前预登记的资格/偏离检验筛候选。另有可独立复现的接线错误：生产者把 supportCalendarIssues 设为 window，所以 8/32/128 均无法通过消费者固定的 200 个支持期，512 窗则可能仅凭回看长度越门。分开存 lookbackRows（8/32/128/512）和 eligibleSelectIssueCount（同策略、尺度、endpoint、位置、结算及可见截止下合法、去重的 SELECT 目标）；产出源键、集合摘要、缺口和块范围，消费者只用后者对照原 200 期下限。回看长度仍执行原连续性门槛。旧格式缺分母标未知，在同固定快照重算，不能降门槛、借其他位置凑数或把窗长代作证据量。

**正常消费路径**　R02 有支持的窗口优先；无合格 R02 再走 R01。ResearchContext.window 传目标位置和 endpoint 给结构生成器，在原 AST 上实际应用选定窗；返回所选帧/位置/尺度和同输入无结构提示兄弟版本，仅实际选用者写消费。窗口变化仅计参数或窗口选择。

**通过证据**　在同一冻结前缀、相同候选结构和预算上，对比提示窗、固定窗和去提示版本，隔离后续时间块，逐期同目标保存 Brier 差、K3 动作与弃权。另构造带留出尾部的库，核 120 单元的目标均对应 selectTo。对 8/32/128/512 分别造 199 和 200 个合法独立 SELECT 机会；199 个全部拒绝，200 个仅在其他条件均通过时进入候选，每期十位不得将 199 放大为 1990。512 窗若只有 199 个机会仍须拒绝，短窗可在真实达到 200 个机会后进入。

**拒绝条件**　只有图点、均匀输入误触发、因后续留出标签改动而改变旧帧、将换窗算新机制、把 10 个位置算 10 个独立期，均拒签。

- [ResearchGraphSpecsR30R1.java 第 18 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchGraphSpecsR30R1.java#L18)
- [StructureStudyR30R1.java 第 11 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StructureStudyR30R1.java#L11)
- [StructureStudyR30R1.java 第 26 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StructureStudyR30R1.java#L26)
- [StructureStudyR30R1.java 第 34 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StructureStudyR30R1.java#L34)
- [ResearchContextR30R1.java 第 136 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L136)
- [ResearchActionPolicyR33.java 第 38 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchActionPolicyR33.java#L38)
- [StructureGeneratorRegistryR30.java 第 21 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StructureGeneratorRegistryR30.java#L21)

- [StructureStudyR30R1.java 第 6 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StructureStudyR30R1.java#L6)

- [StructureStudyR30R1.java 第 35 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StructureStudyR30R1.java#L35)

## R02　结构预测与下一期落地误差

报告登记量为 `STRUCTURE_FORECAST_ERROR`，登记消费者为 `FailureProfileR30`。现场对象原件 SHA-256 为 `67f851fd031b417736e356b56c78c8c09a0e1fdc43fef1b14e1b078ae35dd4c9`。

**原始输入与现有计算**　四窗×三终点。每个 SELECT 目标以其之前历史计算十位置概率，开奖后用当期二元结果与基准概率 0.5/0.5/0.1 配对。先对十位平均 Brier，再每期记一次 baselineLoss−modelLoss。代码保留 64 期一块、最少 4 完整块/200 期的描述性区间、遗漏及尾块。

**源码问题与修改**　已有曲线来自可复演 SELECT，不能证明手机当时存过预测。保留现有回放；增一份按 target、endpoint、position、window、preDrawHash、截止/可见时间绑定的在线结构预测，冻结提交后独立重开。揭晓后只关联同目标原冻结，写逐期 residual=y−p 和两臂损失，原件缺失则登记缺失。使用同一 Analysis 合同重建图，并标明回放/在线来源。

**正常消费路径**　目录指向 FailureProfileR30；当前可直接定位的消费是 ResearchContext.window 选 lower95>0 的窗口，而 FailureProfileR30.measure 用父策略 SELECT 的 K3 命中生成最差窗口。保留两项既有作用；为已实测的同目标结构误差按 endpoint/位置/窗口分桶，绑定到真实 parent policy 的同期失误，再向 FailureProfile 传明示的源帧键与失败簇，支持不足保留原策略路径。不得将结构 Brier 当作策略命中。

**通过证据**　同时验证 SELECT 回放曲线、真实赛前冻结与结算配对曲线、两者不同分母；注入已知偏置后，错误桶能重算并被后续父策略处方实际读取。有效性另在配对的新时间块与固定窗比较。

**拒绝条件**　补录冻结、错目标或跨 role 合并、事后挑窗口再回到同一组估计其效果、把十位置当独立重复，均拒绝。

- [ResearchGraphSpecsR30R1.java 第 19 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchGraphSpecsR30R1.java#L19)
- [StructureStudyR30R1.java 第 31 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StructureStudyR30R1.java#L31)
- [StructureStudyR30R1.java 第 32 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StructureStudyR30R1.java#L32)
- [ResearchObservatoryR30R1.java 第 23 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L23)
- [ResearchContextR30R1.java 第 132 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L132)
- [FailureProfileR30.java 第 32 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/FailureProfileR30.java#L32)

## R03　号码位置兼容与跨位结构

报告登记量为 `POSITION_COMPATIBILITY`，登记消费者为 `IdeaI04CrossPositionR27`。现场对象原件 SHA-256 为 `d1f3f90b1ac09ca2ebccbaae5814ccbf8741344dd7acba2cec8c41baee91a855`。

**原始输入与现有计算**　保留 10×10 号位兼容频率 (n+1)/(N+10) 和 10×40 流向张量，滞后 1、2、5、10。每格只用期号差等于 lag 的行，值为同号频率减 0.10，支持数分格。296 的图为 lag=1 写出 100 个带箭头文字的 point 标签，实际 Edge 数为 0。机器用的四滞后张量与可视连线分别验收。修订10的现状、返修及判空标准见 [CH5](star_charts.md)。

**源码问题与修改**　按 target/source/lag 存场景、张量哈希、有效掩码和支持。把自身滞后作为自回归对照，将跨位候选限定为另外 9 位；ResearchContext.cross 原循环也纳入自身，且只读 k<2。以张量列中的真实 lag 与 AST 合法范围交集生成（原 cross 仅 1—3，所以此处可直接消费 1、2）。5/10 保留研究观察并标记不可编译；另扩跨位长滞后时须版本化 AST、特征回放与执行契约。不要用列号当 lag。

**正常消费路径**　IdeaI04CrossPositionR27.generate 在同一目标位置把有效边编译为 cross(source,lag)。矩阵优先、图为回退；把实际被选择的源明确绑到政策哈希，矩阵自产生的选择不能记成 R03 图消费。单独测图回退分支与矩阵正常分支。

**通过证据**　同机会比较无跨位边、原位自回归、固定候选跨边和打乱源位的负对照，成本与输出动作一致。按真实 source/target/lag 重开样本与损失，边仅凭正频率差可提出研究假设，独立收益另评。

**拒绝条件**　自己指向自己的边算跨位、窗口断档还产生有效值、错误地把 5/10 截成 2、只凭相关边宣告有效，均拒绝。

- [ResearchGraphSpecsR30R1.java 第 20 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchGraphSpecsR30R1.java#L20)
- [ResearchObservatoryR30R1.java 第 29 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L29)
- [MatrixResearchR30R1.java 第 111 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixResearchR30R1.java#L111)
- [ResearchContextR30R1.java 第 143 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L143)
- [IdeaI04CrossPositionR27.java 第 15 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/IdeaI04CrossPositionR27.java#L15)
- [PolicyAstR27.java 第 170 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/PolicyAstR27.java#L170)

## R04　多位置围号交集与缩减证据

报告登记量为 `SET_INTERSECTION_SUPPORT`，登记消费者为 `SetIntersectionPolicyR30`。现场对象原件 SHA-256 为 `3fc97f076aaef148a1102441ee747c42373c3d1ccaebce127cd958157e4f3d85`。

**原始输入与现有计算**　逐目标位置重开原位短窗 32 的 freq 和邻位长窗 128 的 freqnb，两路各选前三号。保留 A/B 掩码、交并大小、合法截止、可用机会、并列顺序。交集不足 3 弃权，恰 3 才发一个固定位置 K3。两个集合各有三个元素时，恰 3 等价于两组完全相同。

**源码问题与修改**　原图只保存最后至多三条支持例及单 A 汇总。保留旧图，按同一研究快照可分页重开全部对齐的目标键，增加 B 单路对照、共同出手、并集与全日历三组分母。原策略在共同出手期的动作与 A/B 完全一致，其作用只能通过选择哪些期出手来评估；不要对这些期声称号码选择改善。

**正常消费路径**　ResearchContext.intersectionHintR335 仅在目标位置相同、可用支持≥200且已有动作时给窗建议。StructureGeneratorRegistryR30 走既有精确交集生成器，持久化提议窗口如何改变候选、哪一合法模型实际消费。把它留作对照族，开放创造不由该图垄断。

**通过证据**　在全期与相同频率参考策略上分列有效期、ACT、弃权、漏掉的单路命中及分块波动。构造 A=B、部分重叠、缺历史、断档和目标轮换四类以上场景，逐键验动作/弃权。

**拒绝条件**　填号扩大到三、回填缺失位置、把相同动作对当作额外增益、只报交集高命中而不报覆盖代价，均拒绝。

- [ResearchGraphSpecsR30R1.java 第 21 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchGraphSpecsR30R1.java#L21)
- [ResearchObservatoryR30R1.java 第 34 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L34)
- [SetIntersectionPolicyR30.java 第 33 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/SetIntersectionPolicyR30.java#L33)
- [ResearchContextR30R1.java 第 139 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L139)
- [StructureGeneratorRegistryR30.java 第 82 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StructureGeneratorRegistryR30.java#L82)

## R05　失败簇到假设到可执行子代

报告登记量为 `FAILURE_PRESCRIPTION`，登记消费者为 `ExpertProposalsR27`。现场对象原件 SHA-256 为 `649c175a412e2825413b89ce199b062e2926cb1878d78073cbd32bedcf4518f0`。

**原始输入与现有计算**　来自原父策略 SELECT 动作及其失误，不足 8 个动作的候选窗口不入最差窗比较。FailureProfile 按父、位置、窗口、失误期哈希提取失败簇。当前 Observatory 最多选 8 个支持父代，R05 仅以第一个父代尝试、仅取优先序中的首个合法窗口叶。

**源码问题与修改**　保留既有换窗路径并标记参数迭代。按 parent/role/dataset/失败簇设持久游标，限定每个时隙处理量而轮转所有待评父代。在同一冻结前缀设计可执行处方类别，例如切除确认冗余的输入、以经消融支持的算子替换失败子树、或只插入可测的条件门。每项保存 beforeNode/afterNode、路径、语义、实际 AST、支持证据和子代 hash；不能可靠归因时记录拒绝。

**正常消费路径**　ResearchContext.failurePrescriptionR335 核原父哈希及节点路径，再由 ExpertProposalsR27 的 E09 入口取得可执行提案。扩展原消费者核对应类别/类型/结构及训练义务；从真实出生、开发分拣回读子策略。R05 可视化关联失败簇到子代及独立结果。

**通过证据**　重演单纯换窗、真正结构替换、无合法替换三个案例；对照相同数据、预算和父/替换/去新增项三臂，新增子代须具独立身份，跨新时间窗跟踪失败簇是否消退、其他期是否恶化。

**拒绝条件**　过期的节点路径、不同父代、同结构改名、只有处方没有子代、在用于选最差窗的同批数据上宣布收益，均拒绝。

- [ResearchGraphSpecsR30R1.java 第 22 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchGraphSpecsR30R1.java#L22)
- [ResearchObservatoryR30R1.java 第 38 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L38)
- [ResearchObservatoryR30R1.java 第 43 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L43)
- [FailureProfileR30.java 第 12 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/FailureProfileR30.java#L12)
- [ResearchContextR30R1.java 第 277 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L277)
- [ExpertProposalsR27.java 第 51 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ExpertProposalsR27.java#L51)

## R06　原子条件边际贡献

报告登记量为 `ATOM_PAIRED_GAIN`，登记消费者为 `MutationOpsR27`。现场对象原件 SHA-256 为 `68d0e2e8233bd7ead0ff8ac4c7521b96267f9b5a06ba2556faf0ffabfddef2fc`。

**原始输入与现有计算**　真实生产者是 r27-study-r1。对同一父策略的 AST 子树路径、家族参数模块、选择器、校准器逐项找语义成立的反事实。父/子占用同一不可变数据版本、PIT 切分和同一机会。原研究任务按代轮转父代，以分片游标恢复。

**源码问题与修改**　纠正294报告将 R06 归到 r27-observatory-r1 的共用故障线索。该任务主动跳过 R06；取 r27-study-r1 的 task/fence、实际候选和组件运行记录。保留两种原协议 RETRAIN_REMOVED 与 MASK_FROZEN，前者重训两臂才生成原剪枝处方，后者只作固定模型遮蔽分析。完整块计 Δ=去组件的损失−保留组件的损失；一般用多类半 Brier，选择器用全机会 K3 效用损失。

**正常消费路径**　由 ResearchStoreR30R1.paired 保存实际反事实哈希和 R06 帧；保留 ResearchAdviceR30R1 的区间判决：上界<0 提 PRUNE_COMPONENT，下界>0 KEEP_FOR_CONFIRMATION，跨零、缺期或不完整块为 NONE。EvolutionLoopR27 在真实出生 BORN 后同批次消费原提案；“找到有害项”不能自动裁剪已在主链部署的父本。

**通过证据**　固定有害组件/无影响组件/有益组件三组，外加不支持组件，核对损失方向、原帧、提案与真实出生或适当 NONE；在两臂之间中断，恢复得到相同配对摘要并最多消费一次。再次独立比较剪枝子代与父代，允许子代失败。

**拒绝条件**　把遮蔽当重训、普通任务等待当 R06 唯一根因、用 165 原子数或图点数替代成对研究、缺块还签剪枝、未出生先消费，均拒绝。

- [ResearchGraphSpecsR30R1.java 第 23 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchGraphSpecsR30R1.java#L23)
- [ResearchObservatoryR30R1.java 第 332 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L332)
- [ResearchStudyTaskR30R1.java 第 18 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStudyTaskR30R1.java#L18)
- [ResearchStudyTaskR30R1.java 第 60 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStudyTaskR30R1.java#L60)
- [ResearchAdviceR30R1.java 第 19 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchAdviceR30R1.java#L19)
- [ResearchStoreR30R1.java 第 265 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchStoreR30R1.java#L265)
- [EvolutionLoopR27.java 第 101 行](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java#L101)
