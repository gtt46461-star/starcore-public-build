# R01—R18 研究、消费和手机图形的真实路径

适用应用提交 `3d1743718be7905fd700856f6a336e26afe9f7c9`，手机证据为 577311294。表内源码路径若以类名表示，除 UI 类外均位于 `app/src/main/java/com/ethk3/novaonepro/strategyv2/`；工作台 Activity、Repository、ChartPageReadR34 位于上级包，ResearchChartViewR82 位于 `r952/`。施工落在 W05/A15、W07/A20—A22、W08/A24—A25；诊断读数与 W01/A03、W10/A30 一同回归。

## 现场与两个真正的任务

294 的 `UPGRADE_DIAGNOSIS.json → capabilityRepairR32.rows` 中 18 张图的当版产生、消费标志都为 false，全部写成 `ResearchObservatoryR30R1.step` 与 `r27-observatory-r1`。打开 `R26_REPORT.json` 的原始任务行，回放数据任务状态 RUNNING、游标 3597847，研究观测任务状态 RUNNING、游标 2160、等待 IMMUTABLE_REPLAY_DATASET；进化任务游标 13、等待 r27-replay-dataset 指定的 pin `78827dff1fb517bfc64095e4fd0dd2b99dcc29fa943a03ebfe2ef8ece541d587`；独立的组件研究任务游标 0、BLOCKED、等待 r27-evolution。各游标单位不同。这组数据确定生产链先要打通不可变回放输入，单个图未走到哪一次数学运算仍要在同域重新取证。

1. `RuntimeR27.java:89–108,994–997` 分别登记、分派 `r27-observatory-r1` 和 `r27-study-r1`。前者在 `ResearchObservatoryR30R1.step:328–357` 从 18 个规范轮转，显式跳过 R06；其余 17 项共用数据集与任务调度前置检查，随后按各图角色读取 TRAIN、SELECT 或正式只读证据，R05、R07、R08、R12、R13 还依赖学生候选数据。R08 机器帧实际只用 TRAIN 范围。每轮学生至多 8 个，`ResearchInputContextR33.acquire/appendScan` 用每视图独立的排序键和分页游标继续；测试必须跨过首批 8 个、坏学生及末页到下一轮。保持单轮上限控制 CPU，避免常驻总量由分页大小决定。
2. R06 由 `ResearchStudyTaskR30R1.step:41–70` 读取固定数据、合法父代和组件路径，并从 checkpoint 接续配对反事实。RETRAIN_REMOVED 完成才走 `ResearchStoreR30R1.paired:251–272`；MASK_FROZEN 单独留研究测量。PRUNE_COMPONENT 取决于原对照实际证据。不能把第二个协议、无效父代、提案已登记当成已剪枝或已出生。
3. 公用主路径为固定图输入 → `stored/compute` 或 R06 配对 → `r30r1_analysis_run` 与 `r30r1_research_measure` 原件 → 研究消费者从原件重读 → 动作或只读观测。显示是并列读者。17 项用 `ResearchObservatoryR30R1.product/productR335` 将机器帧投影成 `r30r1_chart_cache`；R06 用自己的配对投影。缓存、UI 打开、静态的 `ResearchChartActionsR33.action` 说明文字均不能替代生产或消费。该说明目前由 `RepairDiagnosisR32.nextAction` 一类诊断代码读取。
4. `ResearchContextR30R1.read:42–77` 查同数据、修订与代码提交的原分析 run，校核原机器哈希，隔离错误行，拒绝 formal 来源。15 张行动视图各有自己的消费机制；3 张只读观测 R11、R14、R18 仅要求来源、归因和显示完整。BORN、非出生的预算或回放动作按 `ReportResearchConsumptionR343` 分开。效用必须另有对照。
5. `ResearchWorkbenchActivityR30R1.load` 以只读连接打开数据库，3 组、每组 6 图。`ResearchWorkbenchRepositoryR30R1.Page.pin/read/readFrame` 将本组帧 ID 固定，优先当前提交，历史帧标 HISTORICAL_ABI；每图复核原件及有界帧哈希。之后交 `ResearchChartViewR82.onDraw/draw0`。保持每图取消、超时、切换标签的 epoch 和历史标记。报告列出的 0 个当版产物不等同于手机必然没有显示历史数据。

## 本次查出的硬缺口和施工落点

| 编号 | 296 实际源码与可推出的结论 | 施工及失败反例 |
|---|---|---|
| RR01 | `DiagnosisTraceReaderR33:68` 对全部研究图只返回 observatory；`RepairDiagnosisR32:253–258` 缺路径时也统一回填其 step；工作台 `producerStatus` 缺帧时只查 replay、observatory、evolution，遗漏 R06 的 study。294 原件实见 R06 错归。 | W01/W08 在 `ResearchGraphSpecsR30R1.Spec` 集中登记图 ID、主 producer、依赖、动作消费类/方法、角色。诊断和工作台按同一登记取证。只阻断 study，检查 R06 指向 study/fence/parent，其他可用图正常；只阻断 replay 时显示共享上游和对象专用下游。 |
| RR02 | `StructureStudyR30R1:6,35` 有 8/32/128/512 四种窗，状态格的 supportCalendarIssues 为 window 或 0；`ResearchContextR30R1.window:128–136` 的 R01 分支要求至少 200，`ResearchActionPolicyR33.structuralWindow:35–40` 直接比较该字段。R01 直接动作永远选不中前 3 窗。R02 另有独立选择路径。 | W07/W08 同时保留 `lookbackRows` 和 `eligibleSelectIssueCount`。逐窗、逐维度用合法完成的历史目标去重计算后者，断档单记，前 3 窗亦可积累 200 个实际评估期。沿用原支持门及时间隔离。对四个窗均注入 199/200、正/负作用、单日历多位置重复和断档，证明窗口可独立取得资格且不会拿窗长替代样本数。 |
| RR03 | R05 的 `compute:36–49` 产生处方、拟议 replacementSpec 与 childHash；`stored:143–144` 对 R05 先返回 null，正常生产触不到 `ResearchProvenanceGraphR30R1.project` 内专门的 R05 边。该投影当前只要 childHash 非空即可拼“精确子代”边。 | W07/W08 让机器处方保留完整类型、来源与变更前 AST，供 `ResearchContextR30R1` 消费。另以同 run/proposal 查已提交 BORN、实际候选 AST、父代和后续开发结果，由工作台投影器按到达阶段画边。仅有预期子代哈希时显示“待执行”，不得以拟议哈希证明出生；拒绝/丢回执后重跑不可多生。 |
| RR04 | R15 帧追加 `ModelReplayStudyR30R1.summary`，见 `ResearchObservatoryR30R1:352`。该视图的 `sourceWatermarkR335:305` 只有 DATASET_AND_POLICIES；`step:345–349` 遇同 identity 直接跳过。在回放测量单独改变且其他输入未变时，显示内容可以长期使用旧结果。R16 另受日历每 64 期的粗水位和实际 CPU 进展不同步影响。 | W08 按视图登记真实输入变化。R15 分离用于生成新研究请求的 SELECT 漂移原件与独立 ONLINE_RESEARCH 已提交配对结果，显示时以两个确切 run/哈希合成，阻止摘要更新反过来反复制造同一期请求。R16 绑定已封存的预算窗口、真实 CPU 时间片与实际额度变更回执；避免以每个瞬时 CPU 读数无限刷新。单改研究结果不改数据版本也须刷新对应视图，其他图不重算。 |
| RR05 | `appendHeadR335:291–296` 向 input_hash 和 output_hash 写同一机器帧摘要；`product:210–214` 的 inputHash 也取输出帧序列化。能校验该帧内容，但不足以独立证明“用哪个输入算出哪个结果”。 | W05/W08 记录按稳定顺序编码的独立输入清单和 SHA（数据 pin/revision、候选或组件、先验模型、协议、截止、原始输入键），另存机器结果、图形分页、消费回执各自哈希。旧帧继续按旧协议可读，前端标未提供独立输入身份；新合同版本不可悄改旧哈希。用一份输入调换目标、父代、角色或输出后均拒绝。 |
| RR06 | `ResearchFrameBoundR30R1.project` 超轴、点、边或 262144 字节预算抛 IllegalStateException。`ResearchObservatoryR30R1.localFailureR341:368–377` 处理的本地错误类别不含这种 IllegalStateException。若某视图触发，当前调度未提交向下一图推进的游标，重试可重遇同图。此为源码条件风险，294 不能确定实际触发。 | W08 将已成功的科学计算与可续做的有界显示分页分别验收，用原 run/页号/页内容哈希重试。对明确的每图投影超限记录独立错误，稳定推进其他 view 的 CAS 游标；原件仍可追、坏页可补。数据库损坏、锁超时、真 OOM 按原基础设施处置。构造一图超预算、另 17 图有不同就绪条件；后续就绪图均能轮到。 |
| RR07 | R03 的图形注册为 GRAPH，`compute:29–31` 生成跨位张量和 100 个文字化“源位置→目标”点，初始 edges 为空；`ResearchChartViewR82.graph` 从独立 edges 字段绘边。R02 推荐文字提到赛前冻结，`StructureStudyR30R1.header` 的实际研究输入明确是因果历史回放；现有 R02 直接消费者按下界选窗口，不能据此宣称真实赛前误差已入 FailureProfile。 | W08 令 R03 的画面投影使用原张量映射源、目标、滞后、样本与值，对不同角色使用唯一节点 ID；无支持的边留空。R02 把历史回放与真实冻结→开奖误差分域，真实误差用精确冻结和权威标签回读并交失败簇；无冻结不回填。验证 R03 只绘有真实源的边、R02 各自有样本分母。 |

## 各图既有计算、约定动作和验收产物

下表的“验收”是待施工要求，均需走正常运行入口。每种研究保留“没有显著改善”“缺输入”“本次依法不动作”的结果。达到本图业务条件时又能实际推动下一步，避免把终态永远保留为空作为成功。

| 图 | 实际实现起点和输入 | 验收要读到的产物、后续作用及负例 |
|---|---|---|
| R01 多尺度结构 | StructureStudyR30R1.compute，前缀的奇偶/大小/同位重复概率；ResearchContext.window | 单窗状态、真实验证分母、窗口动作及其后子代；固定窗口与移除状态输入的同预算对照。执行 RR02。 |
| R02 结构误差 | 同一 study 的 errorPayload；现有 SELECT 配对分块和 window 分支 | 历史误差和真实期前冻结误差分别留来源；按位置/目标/块形成 FailureProfile，追到一项使用该簇的处方或有证据的拒绝。 |
| R03 跨位兼容 | MatrixResearchR30R1.build 产生 NUMBER_POSITION_COMPATIBILITY、CROSS_POSITION_FLOW；ResearchContext.cross 首选矩阵产物 | 保留源位置、目标位置和滞后，移除对应跨位项再跑同批目标。读实际使用的矩阵或 R03 run，来源优先时不同时记两份功劳。 |
| R04 集合交集 | SetIntersectionPolicyR30 在 10 个位置生产历史集合支持，当前研究示例用固定 32/128；intersectionHintR335 | 对照单集合与交集的有效命中/弃权分母，逐行证明事前阈值、同目标冻结等；它是研究基准之一，不能主宰全部创造类型。 |
| R05 失败处方 | 原候选 FailureProfile、替换 AST 的精确节点及待生子代；ResearchContext 中对源 run 的真实使用 | 见 RR03，逐级展示提案、执行、消费、是否进入训练；换同名候选或已丢父代则拒绝关联。 |
| R06 原子边际贡献 | ResearchStudyTask 配对原件，RETRAIN_REMOVED 与 MASK_FROZEN 分离，ResearchStoreR30R1.paired | 同组件同目标的完整/去除损失、支持期数、区间、成本；只有可执行且符合条件才发剪枝，用入库后的新子代证明动作。 |
| R07 分子协同 | 合法两输入加法 AST 或两个同目标父代拼成假设；复算 A、B、组合与均匀对照；ResearchContext.molecule | 读原成分哈希、交互损失与可执行分子、深度/成本门、移除组分的同域差值。单项不足或跨目标不组成改善证据。 |
| R08 家族行为差异 | 固定 TRAIN 探针、BirthGateR27 签名/Jaccard，预算与出生门为后续使用者 | 多个名称同一行为须去重；读真正的可执行变更、去重或真实预算变化。签名长度、健康节点数不能充当策略数量/质量。 |
| R09 专家处方归因 | 关联 r27_expert_proposal、policy 与 lineage，回放原父子；expertWeightsR335 在有足够支持时调整 | 同目标、同角色、比较后支持与上下界→下一轮实际专家额度→实际新动作。无真实子代的专家报告保留“未执行”。 |
| R10 算子效果与成本 | r27_lineage 与实际算子时间片；ResearchContext.weights/appendBudgetReceipt | 对照同机会父子损失、真实 CPU 与边界，重读下一轮预算和受影响算子；矩阵 EVOLUTION_CREDIT 优先时记真实选源。 |
| R11 父子确认 | stored 的历史冻结确认；confirmationPointR11 检查原任务、实验、角色及配对结果 | 只读显示同目标同期父子、区间、缺失及负差。故意输入缺注册或错 dataset 时只显示拒因，确认结果不能指导改参。 |
| R12 融合互补 | FusionStudyR30R1.pair 仅同目标双亲，融合控制器从输入选择可行候选 | 读实际进入可执行 AST 的双方及配对残差；对照较强单亲和固定组合，异目标或单亲冒名拒绝。子代重新训练与独立封存。 |
| R13 校准与域外风险 | SELECT 窗内原 K3 ACT、10 个置信分箱、二元 Brier 及支持；ResearchContext 对原 parentHash/event 有约束 | 读基准/校准前后、域外拒绝、无 ACT、离线建议送达同父代产生的新策略版本；正式校准与未来门另验。 |
| R14 模型和消费 | stored 及 ResearchProvenanceGraph 查询真实梯度、权重、概率面、冻结与模型调用 | 只读串联 checkpoint、weightsHash、位置、概率面与匹配的 call+冻结；缺梯度、只有权重、错期/错位置绝不画完整链。 |
| R15 漂移和回放 | 两个预定义历史窗的平滑分布 JS，在 ModelReplayStudyR30R1 进一步绑定 SELECT 请求、冻结配对、结算和回放分配 | 区分输入漂移、正式配对性能、实际回放动作。重开各自 run 及学习 checkpoint；固定与候选回放做同预算对照，未提供独立对照则不能结论“已改善”。 |
| R16 探索预算 | r26 任务进度、ResearchPoolR27.researchCosts 等原始 CPU；ResearchPoolR27 的 R16/矩阵资源策略读取 | 分角色分任务读取时间片、实际预算前后和唯一有用子代；CPU 大于零只能证明花过计算，验证分配有真实变化和可复核作用。 |
| R17 失败机制和资源重复 | FAILURE_MEMORY、原输入、反事实哈希、成本。ResearchContext 的父代/组件绑定及研究动作 | 查精确机制、父代、失败域和修订，重试去重；新数据、受保护资产、不确定上界均可重评。不能仅凭负样本永久禁整个家族。 |
| R18 研究→主链 | proposal → consume → policy → confirmation → registration/certificate，并联结 r974_exact_real_receipt 的权威回读 | 只读呈现真实走到的最后一步。工程合格例走原 DecisionGate 和 SettlementEngine；无证/应用权重为零/有证没冻结/没有同期开结算都保留断点。不以画图或缺真实出手倒推模块无代码。 |

## W08、W10 联合验收与旧版保护

每张图交一行结构化回执，包括图 ID、producer/task/claim、输入清单与哈希、角色/截止、原 run 与 measure、支持的独立目标数、显示帧/页 SHA、消费类型、真实消费者、动作前后值或明确拒绝、后续产物/读回键和效果对照。显示回执另外包含设备/模拟器身份、页面/分组、同一 frameId、应有图元与实得图元、截图/无障碍树或绘图测量、是否历史帧。formally read-only 的三项填只读关系及拒写用例。卡片显示“下一步建议”、已注册静态类、画了图形、记录了 CPU 或有正实验例，均不足以填“持续有效”。

以普通后台、同一有数据升级库推动服务，依次覆盖无 UI 研究、一次进程恢复、同目标去重、一张坏图隔离、study 阻断、学生分页换代、R15结果单独更新、错时间和角色、当前或历史图重开、切组取消、连续两次导出与低空间取消。逐图先验证源、消费者及后续作用，再从正负原件复核画面；切组、显示或报告故障不得更改机器原件或训练结果。对照 294 的不可变报告和原 SHA；没有实际新手机样本时分别签工程结果、待现场复测及待自然机会，不宣称自然优势。
