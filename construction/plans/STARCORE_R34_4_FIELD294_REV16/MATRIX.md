# 原子、分子和三套矩阵能否真正进入策略

**294 现场的 49 份 CP12 检查点全部早于热开奖中最早一个期号。** 它们与 91 条规格按矩阵 ID、类型、分区、窗口、清单和模式摘要对齐，但导出省略了所有 49 份二进制正文。仅确认元数据和历史进展。另两套协议 R930 快照表与 SU2 快照表在该报告均为零。下文依据 296 树。已有软件保留图编译、带掩码的数值计算、前缀验证和单一决策授权，新增约束接入原调用栈。

[复核程序](tools/matrix16.py) · [各类计数、样本数、矩阵合同和实验输出](audit/matrix16.json)。从本目录用 Python 3.11、JDK 21 运行下面命令，路径分别指向未改的应用树和 294 内层报告目录。

~~~bash
python3 -B tools/matrix16.py --source "$BASE296" --field "$FIELD294" | cmp - audit/matrix16.json
~~~

<a id="mx01"></a>

## MX01　同一批迁移规则，首条以外的创意很难轮到

**W07/A22，联验 A19、A20、A23。** strategyv2/AtomPublicationStoreR31.java:204–220 先按时间倒序取四条，再解码并验证来源。ResearchContextR30R1.java:80–88,170–182 在提出和记录迁移时均固定取第零项。TypedGenerationRuleR342.java:71–100 从替换掩码 1 开始，至多两条通过，generation 进入元信息。EvolutionLoopR27.java:237 走此路径。输入和门不变时，换代不会主动浏览后面的规则。此局部限制与其他工厂的生成能力分别计量。

**复现。** 原表 DDL 与原查询，在最小内存库放八条带顺序标识的候选元数据。首批返回 8、7、6、5。按原下标，若均合法只用 8。若取出的四条均因解码或来源失效被排除，后四条纵使合格也未进入这一页。这里验证选取范围和代码分支，未将合成元数据当作已验证规则。

**施工。** 保留单轮读取预算。为来源版本、目标数据集、选用时间和 ABI 持久化扫描上界、上次 created_at 和 rule_id。追加条件为 created_at 更小，或同时间且 rule_id 更大。每条读过的记录都推进扫描位置，坏原件另记隔离与重试时点。新增规则与旧积压交替服务，不许不断重置到第一项。掩码从上一轮保存位置继续，按规范结构和探针行为去重。生成时将每条子代绑定实际规则、掩码、来源版本和两位父代。appendBudgetReceipt 按绑定读取，不能仍用列表首项。检查点推进和真实出生或拒绝记录同批提交，未提交时不推进。跨域、已退役和不满足数据边界的规则保持拒绝。

**验收。** 八条合法、前四条坏、同毫秒八条、扫描中插入、新 ABI、重复结构、两条规则同一子代、崩溃恢复。静态八条在完整遍历预算内必须各有尝试或拒绝因。重试不能复制出生，原始与实际消费归属一致，新增规则不抹去旧轮次。

<a id="mx02"></a>

## MX02　相同的截止期仍可能给训练和预测两个不同的条件概率

**W08/A23，联验 A10、A19、A22、A24。** r952/MatrixHistoricalDrawCP12.java:31–40 在历史前缀逐期算五种状态，非匹配亦推进。MatrixSourceRouterCP12.java:77–104 给条件分区取数时仅选存在对应赛前五状态收据的期次。AtomRegimePolicyCP12.java:15–34 依赖连续百期并禁止开奖后补签，FrozenCandidateAdapterR958.java:715–733 为实际捕获入口。MatrixBindingsCP12.java:97–108 对拥有相同最后期号的现存开奖矩阵不再重建。缺中间收据与该期确实属于其他状态不能因此混为一类。294 的条件转移已登记 30 条、检查点 0，五状态回执在导出中 0。现场尚不能证明此差异已被某个候选实际消费。

**原值对照。** 编译未修改的 AtomEvaluatorCP4.java:61–63、AtomWindowCP4.java、MatrixMetricsCP11.java、MatrixProjectionCP12.java:142–149 和内存预算类。150 个连续序号，每期位置数字为序号模十。预热百期后 50 个目标均为高熵。取 50 期窗、滞后 1、状态 1，观察前值 9 转入 0。完整输入与仅最后 10 期有收据的输入都经过原二进制编码解码，末序均为 150。相应行支持为 5 与 1，平滑值分别为 0.55 和 0.25。仅检查截止期不能保证同义。实验直接驱动原数值类，未运行 Android 捕获事务。

**施工。** 将原开奖前缀重算作为可重建类的统一参考实现。在线复用检查点前，以同一分区、策略版本、目标、可见历史摘要、预热范围和逐期状态/无匹配标记构建覆盖证据。状态不匹配以明确的无输入推进。无收据只能在可按原时点重建的开发或赛前读取中重算，不能反填正式冻结。若分区要求真实收据，缺件时明确等待。封存前核训练和实时的同一节点数值、支持、掩码和双重来源，差异先隔离缓存并重建，不以零代替。对原窗口含 5,000 条且另需滞后或预热历史的配方，先检查总历史要求，超限提前给出明确拒因。不可在实时线程等待全表重建。

**验收。** 同样本逐期回放与分片增量结果一致。再删中间一条、只留末十条、以真实其他状态替代、跨日重启、扰动下一期真值。覆盖不足不允许直接采纳旧值，后验扰动不得改变已有冻结。

<a id="mx03"></a>

## MX03　双亲矩阵选到失去原件的旧期，后续完整样本也无法推进

**W08/A23，联验 A05、A12、A21、A26。** MatrixSourceRouterCP12.java:129–155 用已结对子和窗口取最早期，再经 loadFormalCP12 核验同一期两侧。后者另要求原开奖、完成任务、绑定、寿命和正式窗口版本。缺任一侧直接返回空。MatrixSnapshotBusR952.java:203–212 的过期清理仅管已进输入表的行。若候选仍有旧对子但未入矩阵输入表，选取范围不变就会重复。影响共同出现、候选相似、多样性、亲子及教师对。294 导出中该正式对子表为零，不能据此断言手机触发过此分支。

**复现与改法。** 用原两条 SQL 和只含相关列的 SQLite 最小表，两个窗口各两期，只移除第一期的热开奖。连续四次选到第一期，两侧内联均取不到。第二期本可取到两行。加按期号继续的查询可以看到第二期，仅用于证明可见性，不能据此跳过待恢复的第一期。

先让选取与加载共享版本、寿命、任务和来源口径，分别保存扫描进度、最早未决、业务已提交边界。当前缺件记录准确缺项与重试时点；已移出热窗则按原冻结和归档凭据尝试恢复。无法恢复时留缺口、原因和受影响范围，后续原件可先预备，未解决时不得越过缺口声称窗口完整。顺序归并或从缺口前检查点重建后再发布。保留方向性、位置、老师身份、命中重算和退役重查。旧件晚到时不能追加到已封存统计尾部。

**验收。** 五路分别覆盖首期无热开奖、缺一侧绑定、待结、热库已清但可归档恢复、错误谱系、后期已有凭据和重启。缺件可见，完整期能入预备队列，核验完才允许完整性签收。相同输入回放两次支持量不增加。

<a id="mx04"></a>

## MX04　轴名与值同时移动，原消费者仍会挑错位置

**W08/A23，联验 A20、A24、A25。** MatrixTensorR30R1.java:34–45 检查轴非空、不重名、长度和有限值。MatrixResearchR30R1.java:42–76 核角色、版本和五类固定维度，未完全核各轴含义、单位和日历支持。ResearchContextR30R1.java:263–267 按数组下标解释位置。原生产器按固定顺序生成，以下是旧缓存、迁移或新生产者输入不兼容时的防错实验。

取 10×10 号码位置表，位置 1 的偏差最大，原成功分支返回 PRODUCED，消费者选位置 1。把前两列的标签和数值同时交换，语义未变，仍返回 PRODUCED 却选了位置 2。再放入 7 作为概率、单位秒、日历 2 期且每格支持 300，仍返回 PRODUCED。脚本直接抽原 Tensor 构造器、produceR31 正常返回路径及位置读取方法，使用原统计、JSON 和期号类。未运行异常处理、持久化或完整研究调度。

**施工。** 原注册表补版本化轴契约，生产、持久化、读回和消费者共享同一校验。位置轴按明确 ID 归一化，任一轴变化同步变换数值、支持和掩码。未知标签、错误物理单位或非法概率阻断当前对象。号码位置列验证合法分布和共同日历。动态策略轴按实际哈希对齐，置信分箱按边界和顺序核，负残差、增益和滞后超额保留符号。单元格支持按该估计量规定的独立对象验证，零支持不产生假观测。新增原件校验应在确定本轮已处理之前完成。旧缓存仅作历史展示，重新验证通过方能进入研究动作。

**验收。** 交换版必须按轴还原位置 1 或明确拒收。异常单位、概率、重复轴、支持越界、掩码错位和跨版本错配均拒收。单表失效不得阻塞其他类型。故障清除后能产生新帧并从使用记录反查具体矩阵哈希。

<a id="mx05"></a>

## MX05　五个学习族在固定目录上只访问四十份分子起点

**W07/A20，联验 A17、A19、A22。** ModernFamilyFactoryCP12.java:33–43 的五个学习族按 variant 取位置和目录内偏移量，范围由第 10 行的 40 个槽限制。ModernSeedFactoryCP12.java:120–128 允许已验前缀继续用，但仍要求扫描验证完成、物化进度一致、库内 VALIDATED 行数相符。重新计算 296 的两份资产 SHA-256，与 294 报告匹配。分子全量 4,200 个图哈希及所用原子的位置逐项匹配；前 845,321 字节与 1,303 条材料化前缀摘要一致。五个等待分子验证的游标更新时间均早于该前缀记录，至少相隔 8,590,753 毫秒。不能仅按旧等待文本推断仍未满足条件，导出也没有完整二进制游标可证明当前可用。

用原 SELECT 在内存库重放，假设该前缀各行均合格，随后假设全量均合格。每族各 40 槽的 seed 选择规则相同。下表仅计工厂此步选择的原始分子，额外特征、变异、其他工厂与最终执行图不在此分母。

| 候选范围 | 不同分子起点 | 引用的不同原子 | 不同节点算子序列 |
|---|---:|---:|---:|
| 1,303 条前缀下的选择 | 40 | 48 | 2 |
| 4,200 条全目录下的选择 | 40 | 77 | 4 |
| 全部静态分子资产 | 4,200 | 3,810 | 4 |

前两次选择只重叠 14 个起点。算子序列不含参数、来源或连接，不能当家族数。已有 25,350 份原子目录定义也不能当作已被训练使用。

**施工。** 保留已登记不可变提案、既有位点和模型 ABI。原导入提交后按已验前缀代次重新唤醒等待中的学习族，重查精确条件和资源。新增来源列表按已验证新增、尚未访问、反例要求和旧有效种子分开公平扫描，按来源哈希与目录版本记去重和游标，新增行不应改变已选来源。再由失败特征和矩阵支持提出合法的新组合算子与连接，执行图必须有真实可用节点，并做原图、删除组件、替换来源与双亲对照。每轮限制预算，跨轮持久续扫。学习后端的类别不计为新思路。发布后追踪到下期实际使用的输入和消融结果，历史和资格分账。

**验收。** 在前缀不变、导入增长、恢复旧机、零有效种子、同构换名、训练中换目录和版本迁移下，旧提案保持不变。完整巡回后每个符合条件的来源有访问或明确拒因，能覆盖原偏移 3 之后的起点。若没有增益，保留失败结论和对照，不承诺自然成绩提高。

## 逐类接线与验收清单

### CP12 的 20 类投影

来源方法位于 MatrixSourceRouterCP12.java，事件类单列。每项按 MatrixProjectionCP12.java 的数值合同和 MatrixBindingsCP12.java 的允许指标核查。向量取一格时同时核维度、索引、单位和缺失位。登记不代表生产，已有检查点也不代表被候选使用。按原用途查开发图、策略视图、后台资源或保全，不能强塞所有指标给预测器。

| 种类 | 294 规格 / 检查点 | 原始入口 | 取值和反例 |
|---|---:|---|---|
| AtomRegimeMatrix | 0 / 0 | prepareFrozenAtomCP12 | 状态和配对消融 |
| AtomTargetMatrix | 0 / 0 | prepareFrozenAtomCP12 | 缺失与互信息 |
| CandidateDiversityMatrix | 0 / 0 | preparePairedFormalCP12 | 联合失败与互补支持 |
| CandidateErrorMatrix | 0 / 0 | prepareFormalCandidateInputCP12 | 漏捕获与已证失败分列 |
| CandidateSimilarityMatrix | 0 / 0 | preparePairedFormalCP12 | 同位固定三码的交并比 |
| CandidateWindowMatrix | 0 / 0 | prepareFormalCandidateInputCP12 | 合法机会与最长未中 |
| CoOccurrenceMatrix | 0 / 0 | preparePairedFormalCP12 | 四组和等于配对量 |
| ConditionalTransitionMatrix | 30 / 0 | prepareHistoryInputCP12 | 分五状态逐期证明覆盖 |
| ConfidenceMatrix | 0 / 0 | prepareFormalCandidateInputCP12 | 原分数和校准分列 |
| DriftMatrix | 6 / 6 | prepareHistoryInputCP12 | 两窗支持及分布差异 |
| FailureMatrix | 1 / 1 | 故障事件投递 | 恢复不计模型失败 |
| FreezeMatrix | 0 / 0 | 冻结事务投递 | 五份冻结原件 |
| FrequencyMatrix | 7 / 7 | prepareHistoryInputCP12 | 全窗连续才报完整概率 |
| LatencyMatrix | 24 / 20 | prepareLatencyCP12 | 单调时钟事件计数 |
| OmissionMatrix | 7 / 6 | prepareHistoryInputCP12 | 遗漏和间隔支持 |
| ParentChildMatrix | 0 / 0 | preparePairedFormalCP12 | 谱系方向和同期配对 |
| ResidualMatrix | 0 / 0 | prepareFormalCandidateInputCP12 | 缺期不计相邻 |
| RuleHealthMatrix | 0 / 0 | prepareRuleHealthCP12 | 规则可用与完整性 |
| TeacherMatrix | 0 / 0 | preparePairedFormalCP12 | 师生关系与损失差 |
| TransitionMatrix | 16 / 9 | prepareHistoryInputCP12 | 来源位、滞后和行支持 |

### R930 的 19 个研究对象及 SU2 的一套检查点

MatrixRegistryR30.java:23–34 声明消费者。下表生产位置分别对应 MatrixResearchR30R1.java:99–150 的 build、MatrixEvidenceR30R1.java:10–47 的 compute 和 stored，反事实走 ResearchStoreR30R1.java:252–279 的配对原件，SU2 走 MatrixSnapshotSU2.java 和 MatrixStoreSU2.java。原报告对应的 20 项诊断均为 INPUT_UNAVAILABLE。下表列出应复核的目标，不能据此给出实际调用证明。

| 种类 | 原始生产 | 轴及输入 | 声明消费，须核实际调用 |
|---|---|---|---|
| EVIDENCE_TEACHER | compute | teacher×target，合法教师冻结概率/ABI/支持 | ResearchContextR30R1.premiseHypothesis |
| STUDENT_ERROR | build | student×error-condition，学生事前预测与标签 | ResearchContextR30R1.calibrationHypothesis |
| FORWARD_REASONING | compute | rule×premise，可执行规则与PIT前提 | ResearchContextR30R1.premiseHypothesis |
| REVERSE_REASONING | compute | target×premise，目标与历史可用前提 | ResearchContextR30R1.premiseHypothesis |
| COUNTERFACTUAL | 配对实测 | component×context，精确with/without输出 | ResearchStoreR30R1.ready/consume |
| FEEDBACK | build | state×settled-error，事前状态与结算回执 | ResearchContextR30R1.calibrationHypothesis |
| CONTRADICTION | compute | claim×evidence，同口径主张/证据 | ResearchContextR30R1.premiseHypothesis |
| TEACHER_DIVERSITY | compute | teacher×teacher，固定probe教师输出 | ResearchContextR30R1.fusionParents / FusionOpsR27.fuse |
| TEMPORAL_PRECEDENCE | stored | source×target-time，availableAt与freezeAt | ModelReplayStudyR30R1.settle/summary |
| INVARIANCE | compute | condition×transform，预声明保持语义变换 | ResearchContextR30R1.premiseHypothesis |
| CAUSAL_SUPPORT | stored | mechanism×assumption，PIT条件与受控消融 | ResearchContextR30R1.measuredPrune |
| COUNTER_EVIDENCE | stored | hypothesis×counterexample，完整反例原件 | ResearchContextR30R1.measuredPrune |
| RESIDUAL_MECHANISM | build | condition×residual，同目标残差及机制标签 | ResearchContextR30R1.residualHypothesis |
| NUMBER_POSITION_COMPATIBILITY | build | number×position，严格滞后号码/位置特征 | ResearchContextR30R1.position |
| CROSS_POSITION_FLOW | build | position×lag，跨位滞后流 | ResearchContextR30R1.cross |
| ACTION_UTILITY | compute | action×outcome，合法冻结动作及真实结算 | ResearchContextR30R1.actionHypothesis |
| ALGORITHM_COMPLEMENTARITY | compute | algorithm×algorithm，同期残差与融合输出 | ResearchContextR30R1.fusionParents / FusionOpsR27.fuse |
| EVOLUTION_CREDIT | stored | operator×child，proposal/child/CPU/role | ResearchContextR30R1.weights/familyCredit/appendBudgetReceipt |
| RESOURCE_EFFICIENCY | stored | task×resource，CPU/内存/队列/真实commit | ResearchPoolR27.refreshResourceBudget/recordResourceUse |
| SU2 训练因子与教师快照 | capture | 因子×位置权重、教师和模型检查点 | support、maintain 与报告，证书另验 |

每一行在真实工作线程独立运行一次正例和一次拒绝例，保存预登记来源、输入完整性、生产版本、快照内容、读取者、改变的动作或明确只读用途。对实际改变策略的矩阵，去掉该来源、保留相同随机种子、时间窗口和预算重演，重新训练后比较相同目标期上的覆盖、误差、延迟和分块稳定性。无输入标明最早缺件、下次调度和恢复条件，零支持不画成零值。
