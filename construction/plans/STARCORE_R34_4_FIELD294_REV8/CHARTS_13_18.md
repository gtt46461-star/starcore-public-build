# R13—R18 研究图施工及回读

294 的 UPGRADE_DIAGNOSIS.json 对这六张图逐一记录 currentSourceProducedFrames=0、actualSourceConsumptionReceipts=0、NO_RECORDED_OUTPUT。共享任务的等待原因不能证明某张图的唯一病因。296 固定源码为 3d1743718be7905fd700856f6a336e26afe9f7c9。W08/A24 按下面入口实施，与 W06 训练、W07 创造、W09 正式资格及 W10 整链用例共同签收。每次先由后台原生产者提交并独立读回源帧，然后验证该图规定的可写或只读消费者；UI 绘图成功单列。

## R13　置信度失准与支持域风险

294 报告对象摘要为 `f0c130debad0eda667265c2e5e8c1ed8724af3507f1e6103453b55ef57fbecc3`。现场要求为“按冻结前固定校准器复核支持域、加权误差和BSS，列出域外弃权及受影响的研究候选。”

**原始输入**　固定父代 policyHash、位置、语义版本和 SELECT 范围。从 FusionStudyR30R1.trace 读取真实未跳过且 ACT 的 pHit、K3 命中标签、目标期。另取事前登记且有冻结时间的正式校准行验证部署质量，按输入角色分别留哈希。

**研究算法与改法**　296 的 compute 用 10 个等宽箱计算支持数、平均预测、命中率及二元 Brier，当箱 n≥20 标为有支持；没有在此处拟合校准器。为该 SELECT 输出加完整机会数、漏记、弃权、各箱样本键、覆盖及匹配的基线损失。以 ECE=Σ n_b/N·|p̄_b−ȳ_b|、BSS=1−Σ(p−y)²/Σ(0.30−y)² 重算；分母为零或无样本记不可算。按训练截止前摄取的支持域冻结校准器，输出域外拒绝原因。Q05 的 fitRolling/固定 64 期块只读验证保留独立作用域。

**实际消费者与作用**　IdeaI13SelectorOnlyR27.generate 经 calibrationHypothesis 进入 calibrationFrameR335。现有合同要求相同父代与 ORIGINAL_ACT_K3，支持箱合计至少 200 ACT、有向加权误差绝对值至少 0.05；保留现有采样分支及硬交集策略禁用温度修订。满足时交付实际温度修订候选，温度升降与原误差方向对应，标为参数迭代。写父/子政策、run、变化前后温度与下轮训练 ID。生产中如两张矩阵先匹配走了矩阵分支，只给真正用到的来源记消费。

**配对与通过用例**　用同一预注册 SELECT 父代构造过度自信和不足两侧，固定 RNG 走到实际消费分支。父/温度子在未参与拟合的相同时序机会比较 Brier、支持覆盖、K3 命中和弃权；另重开正式冻结/校准行。置信箱已有输出而无需调整时明确记录有效观察、零动作。

**拒绝用例**　稀疏箱、总支持不足、signed 偏差互相抵消、错父代、硬交集、跨截止拟合、用 FUTURE 选温度均不能签“经 R13 创造新机制”。校准后命中未增加也要输出。

| 296 源码 | 行及识别文本 |
|---|---|
| [ResearchObservatoryR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L65) | 65 · `ORIGINAL_SELECT_STUDENT_REQUIRED` |
| [ResearchContextR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L275) | 275 · `calibrationFrameR335` |
| [IdeaI13SelectorOnlyR27.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/IdeaI13SelectorOnlyR27.java#L14) | 14 · `calibrationHypothesis` |
| [CalibrationRowsR27.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/CalibrationRowsR27.java#L79) | 79 · `fitRolling` |
| [CalibrationRowsR27.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/CalibrationRowsR27.java#L139) | 139 · `FUTURE_READ_ONLY` |

## R14　梯度、十位置概率面与策略消费

294 报告对象摘要为 `682b677535c7c5ec3269641bd1314619e5d1e6bbb20d35af6242e2d25275d512`。现场要求为“只读串联已提交权重、十位置概率面、调用模型哈希和冻结引用，列出第一条不匹配。”

**原始输入**　从 r34_atomnet_optimizer_step 与 r31_atomnet_publication 取 publication_id、梯度范数、权重前后摘要、optimizer 输入与训练截止；从 r30_model_artifact、r30_model_surface、r30_model_call、r27_live_frozen 取模型、位置、目标、probability_hash、调用和冻结时刻。294 另有 1 个模型 checkpoint，模型调用及十位置面均为 0。

**研究算法与改法**　恢复真实训练步和发布者，重开权重原件重算摘要。将每步的出版、模型和正确 ABI 绑定到独立目标 t 的十个位置概率向量。每向量有 10 个有限非负值且总和在模型既有数值容差内，完整覆盖 P1—P10；缺一位置标明该目标表面不完整。现图只展示最近 8 条精确调用链；增加按同水位去重的完整机会数、可回读调用数、首处缺环和逐键分页，完整节点只能由实际绑定得到。

**实际消费者与作用**　实际模型由 ModelSurfaceStoreR30.surface/prepareLive 和 I08 等可消费算法读取，calls 在原冻结处记录实际模型，研究图通过 ResearchProvenanceGraphR30R1.project 只读追踪。图中模型→概率面→策略节点对应相同 modelHash、target、position、probabilityHash 及 frozen_at。通过找出并修复首个缺环使实际模型能进入下一代的特征或专家；图页无权训练、签证或触发真实出手。

**配对与通过用例**　在同一目标冻结前分别运行有真实模型的策略与禁用该模型组件的合法对照；比对权重摘要、逐位置输出、实际 AST 调用、冻结动作为何相同或不同及赛后配对损失。模型只参与部分位置时分别报告完整的模型输出面与真实被策略读取的位置，不能把 10 个输出计为 10 次独立命中。

**拒绝用例**　只有 checkpoint、优化器零步、权重未变但标改善、丢位置、概率哈希或冻结时刻不匹配、旧 ABI、权重可用时刻晚于冻结、以非 REAL 观察结算冒认真实结算均失败。只读页打开不能写研究动作。

| 296 源码 | 行及识别文本 |
|---|---|
| [ResearchProvenanceGraphR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchProvenanceGraphR30R1.java#L37) | 37 · `optimizerParametersR342` |
| [ResearchProvenanceGraphR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchProvenanceGraphR30R1.java#L61) | 61 · `R14` |
| [ModelSurfaceStoreR30.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelSurfaceStoreR30.java#L16) | 16 · `void surface` |
| [ModelSurfaceStoreR30.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelSurfaceStoreR30.java#L82) | 82 · `void calls` |
| [IdeaI08NeuralRepresentationR27.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/IdeaI08NeuralRepresentationR27.java#L12) | 12 · `modelReady` |
| [ResearchActionPolicyR33.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchActionPolicyR33.java#L10) | 10 · `READ_ONLY` |

## R15　状态漂移、遗忘与回放价值

294 报告对象摘要为 `95407e7e61a99f223a7852d93f97db93103f41bb53ac058d35740a8306d06661`。现场要求为“按同机会比较无回放、固定回放和候选回放模型的遗忘与代价，记录后续回放选择。”

**原始输入**　取同一 SELECT 数据集最后两个连续时段，各最多 256 期且各至少 64 期，按十个位置分别计十数频率；旧/新已发布权重和在线研究窗口是另一组原件，须有冻结前模型 availableAt、训练边界、同目标标签。

**研究算法与改法**　沿 compute 对前后两段频数各加 1 平滑，逐位置求 JS 散度；现行 JS>0.05 仅触发配对研究请求。旧模型与当前模型同机会配对只能检验版本退化。补三臂研究：从相同训练时点、权重、优化器状态与种子复制，只改回放抽样为无历史回放、当前固定回放、候选回放。保持新增样本顺序、每臂总优化步预算、独立测试窗口相同，记录每步实际样本数、计算量和耗时差；无回放臂没有足量当期样本时不复制伪样本凑批。在未参与训练的旧知识/近期开发块分别计算每期平均十位置负对数似然及 Brier，逐期配对，固定分块区间与遗忘差。

**实际消费者与作用**　ModelReplayStudyR30R1.bindSelectRequestR335 绑定 SELECT 告警；研究窗口冻结同目标后 settle。replayPolicy 当前仅在合规 ONLINE_RESEARCH 协议、至少 4 完整块、至少 200 日历期、无漏且 upper95<0 时允许切换 OLD48_RECENT15；不得将旧/新退化直接宣称三臂胜出。给三臂另设版本化研究回执和共享输入哈希，在 allocateReplay 的原边界内仅允许通过独立开发配对、无显著旧块退化且在相同浮点/ABI 合同可执行的候选进入下一轮研究分配；无明确改善保留既有策略。保留原协议历史，recordReplayDecision 与真实 checkpoint 同提交，并重读下一轮用到的新旧样本序列。

**配对与通过用例**　控制相同输入运行三臂至少两个研究周期。用已预登记的比较指标及独立块对照当前固定方案；比较 95% 配对块下界，主指标新窗损失改善下界>0 且旧窗损失改善下界≥0 才将该候选标作双窗改进。计数按期，估计不足保留不可判。报告区分单纯漂移、模型退化、三臂优劣与实际回放选择。

**拒绝用例**　JS 告警但无完整配对、时间晚于目标的旧模型、只有两个版本即声称比较三种回放、重放旧样本挤入正式未来、损失对照不匹配、仅写 replayPolicy 文案未改变实际抽样均拒绝。

| 296 源码 | 行及识别文本 |
|---|---|
| [ResearchObservatoryR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L68) | 68 · `inputAlarm` |
| [ModelReplayStudyR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelReplayStudyR30R1.java#L7) | 7 · `bindSelectRequestR335` |
| [ModelReplayStudyR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelReplayStudyR30R1.java#L40) | 40 · `boolean settle` |
| [ModelReplayStudyR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ModelReplayStudyR30R1.java#L47) | 47 · `String replayPolicy` |
| [AtomNetRuntimeR30.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetRuntimeR30.java#L107) | 107 · `allocateReplay` |
| [AtomNetRuntimeR30.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetRuntimeR30.java#L115) | 115 · `recordReplayDecision` |

## R16　研究探索预算与有效产出

294 报告对象摘要为 `72f2d38258f2778955592c800903eb6be9b59732e4ff76c042fd53acd4c55001`。现场要求为“复核每类计算预算、CPU和唯一有效子代数，比较下一轮真实发放额度，重试去重。”

**原始输入**　本会话 ResearchPoolR27.researchCosts 中按 task/session 的实际 continuation CPU 纳秒，r30r1_task_progress 的 work_cursor、pending、commit clock、artifact_identity，r30r1_proposal 和 r30r1_consume 的提案→子代原键。CPU 与每次任务的实际获得时隙按同一会话和固定调度窗口做增量。

**研究算法与改法**　现图已报总 CPU 和 consume 行数，现分配按 CPU 占比给 100 或 200 ms；不能把 consume 总行数当作本任务创造的有效子代。为每个分配窗关联任务、动作、唯一 child hash、出生、开发已实训及开发入选回执；列 born/trained/accepted 三个不同分母。用相同龄期的已到评估截止的唯一子代/该窗 CPU 秒核效率，未成熟候选保留 pending，零 CPU 或归因多义记未知。并列显示申请、发放、实用和产物结果；以适用于研究时隙的 explorationFloor=0.25 对账，不能从一次 quantum 推断探索份额。

**实际消费者与作用**　ResearchPoolR27.resourceQuantums/调度线程为实际调度 owner。保留 100—200ms 上下限、实时抢占、热压、内存、writer 保护。在下一版预算协议对每个 4 个可分配且有合格探索任务的研究机会块保留至少 1 次探索，轮换未获时机制；其余按有完整对照的有效子代/CPU 秒排序并沿原时隙限额分配。无同龄产出样本保持原有 CPU 策略；中断、热压造成的不足明确记债。每笔变更绑定来源 run、实际 task 和实发量，在既有 recordResourceUse 的事务内扩展独立执行键，能分辨重复同一回执与不同轮次的相同额度。

**配对与通过用例**　在同设备、相同就绪任务和时长的可重复工程流中比较旧/新分配，记录每任务实际服务、CPU 秒、之后唯一达开发入选的子代及实时请求延迟。连续 4 次正常合格研究机会验证探索保留；紧急实时请求抢占时验证记录延期、并能恢复。不能要求每个时窗都产生赢家。

**拒绝用例**　重复消费或重试变多不能提高产出，同一动作有几个图页投影只能归因一次；不同 session 的 CPU 不混算，未训练子代不计入选，只有请求额度没有实际调度不计采纳。任何放宽实时截止或突破资源门的方案拒绝。

| 296 源码 | 行及识别文本 |
|---|---|
| [ResearchObservatoryR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L123) | 123 · `actualTaskCpu` |
| [ResearchPoolR27.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java#L235) | 235 · `actualQuantumR335=quantum` |
| [ResearchPoolR27.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java#L478) | 478 · `resourceQuantums` |
| [ResearchPoolR27.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchPoolR27.java#L493) | 493 · `recordResourceUse` |

## R17　失败机制记忆与重复消耗

294 报告对象摘要为 `e2b8d9d4fa38d3f4ab7fb0c18a549c38eb88ff2d649f48ef8b5cd4792d201129`。现场要求为“用失败机制身份匹配重复消耗，验证预算调整及活跃模型保护，保留负例。”

**原始输入**　读取同源码和 SELECT 数据集的 FAILURE_MEMORY，携带父 hash、组件路径、mechanismHash、删除该组件得到的 counterfactualHash、输入 hash、revision、有符号的配对差、有效期数、完整块、缺期与每对象 CPU。旧 ABI、换来源、候选超时只作各自故障。

**研究算法与改法**　复用现反事实比较，冻结父模型和仅删除指定组件的子代、同一期重打分；保留 WITH 组件相对 WITHOUT 方向以及损失/效用原始定义。现有准入要求同源码/语义/修订/父、至少 200 目标、至少 4 完整块、无缺期、upper<0、路径摘要和反事实子 AST 精确相等。加入同机制同域再次被提议、已知反证复用次数、跳过的等价重复试验、实际 CPU 节省/未知，以及新域或新增证据触发复验次数。凡未实际执行的节省只列预计值。

**实际消费者与作用**　MutationOpsR27 的 M_PRUNE→ResearchContextR30R1.measuredPrune/pruneNegativeMemoryR335 返回实际删除组件的新子代，并沿后续出生/训练核验。该反馈只约束相同机制+相同输入域的重复试验；在已有探索预算内保留挑战选项和受保护父代的主链服务。处理新设计时沿新源重做同目标反证；禁止因一个组件的负差封禁整个思路族。

**配对与通过用例**　同一父在固定源内受反证引导生成精确的移除子代；重启重投只消费一次，具有新假设/新适用域的后续提案仍可申请。匹配“启用负记忆”和“忽略负记忆”两组同预算开发流，比较重复执行、实际 CPU、收敛到的独立子代及未见期表现，保存负结果。

**拒绝用例**　将坏处方向取反、只看一次低命中、区间跨零、跨 ABI/数据修订、父组件找错、反事实与原 AST 相同、缺块、淘汰已合格在役父代或宣称整个家族无效，均拒绝。

| 296 源码 | 行及识别文本 |
|---|---|
| [ResearchObservatoryR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L83) | 83 · `FAILURE_MEMORY` |
| [ResearchContextR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L254) | 254 · `pruneNegativeMemoryR335` |
| [ResearchContextR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L256) | 256 · `completeBlocks` |
| [ResearchContextR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java#L258) | 258 · `counterfactualR31` |
| [MutationOpsR27.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/MutationOpsR27.java#L23) | 23 · `measuredPrune` |

## R18　研究处方到主链效果全链

294 报告对象摘要为 `2d678cf0acdcd591993508ab71e6e167bcdc6bb6a459ba266e354a467a618936`。现场要求为“只读串联处方、子代、证书、唯一决策和结算；有拒绝时给出拒绝者和对应源行。”

**原始输入**　R27 读取 run/proposal→consume.child_policy_hash→policy→frozen_confirm/登记实验→证书，现代 CP12 另读 finding→action→result binding→冻结模型寿命与证书。授权后取 r974_exact_real_receipt 原目标、模型、证书、authorization_hash、trade_id、开奖与结算摘要。不兼容身份留在各自协议内。294 现场独立未来、有效证书和真实消费均为零。

**研究算法与改法**　296 的 stored 先读最近至多 80 条真实归因，再以 policy 的 putIfAbsent 留一条，因此同一政策的早期交易不可从该缓存完整还原。保留原有按真实授权/交易/结算哈希核验，扩展为按实验/政策、模型版本、证书、目标期、授权和交易的多行分页；图表每条边须指向原始对象。给未抵达的阶段留可重开原因，例如尚未产子、子已训无独立资格、证书不适用、当期弃权、已授权待开奖、已结算。发布端的 80 条和图中的 10 条仅是页面上限，计总量按同一快照、同筛选全量去重。

**实际消费者与作用**　R18 属 FORMAL_READ_ONLY。实际单一路径由研究/训练/证书所有者交付候选，从当前 V51RuntimeOrchestrator 调用 decideV51B12，真实动作另经 verifyAuthorized 复验，SettlementTaskStoreR36 对应同目标权威开奖。图只提供归因，指向应由哪一 owner 修正的真实缺环。禁止图写决策或强行把证书变为 BET。有效变化要体现为后续版本同一正常入口真正生成/选择/消费，或明确拒绝。若用于研究新假设，只能从下一期另作研究登记，正式已揭晓数据保持只读。

**配对与通过用例**　用同一政策跨两目标各有不同 authorization/trade 的受控用例，两次都能逐交易复开；再用两个策略同一期及同一个孩子两个运行版本检查不会错归因。工程例分别走有效、弃权、过期、未开奖和真实自然未获证；只将 exactRealAttributionR34 已核的 SETTLED_EXACT 算作已结真实结果。对照封存父代或基线的自然机会另按 LEARNING 的配对协议，归因成功仅证明链路。

**拒绝用例**　单凭同一期或同一 policy、模拟训练、SHADOW、读图点击、无授权的证书、缺真实开奖、旧结算哈希冒充新交易均不得进入 REAL。证书和独立样本为零时应显示实际短链与原因，缺原表保留 UNKNOWN，不计作零命中。

| 296 源码 | 行及识别文本 |
|---|---|
| [ResearchObservatoryR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L133) | 133 · `exactRealAttributionR34` |
| [ResearchObservatoryR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L134) | 134 · `putIfAbsent` |
| [ResearchObservatoryR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L142) | 142 · `registration_experiment_id` |
| [ResearchProvenanceGraphR30R1.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchProvenanceGraphR30R1.java#L59) | 59 · `R18` |
| [ResearchMainlineContributionAuditR922.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/ResearchMainlineContributionAuditR922.java#L95) | 95 · `exactRealAttributionR34` |
| [DecisionGateEngine.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/DecisionGateEngine.java#L11242) | 11242 · `decideV51B12` |
| [V51RuntimeOrchestrator.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/V51RuntimeOrchestrator.java#L329) | 329 · `new DecisionGateEngine().decideV51B12` |
| [V51CandidateRealGateR915.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/V51CandidateRealGateR915.java#L58) | 58 · `verifyAuthorized` |
| [SettlementTaskStoreR36.java](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/SettlementTaskStoreR36.java#L1335) | 1335 · `requireSourceAtSettlement` |

