# 165 个对象逐项修复与验收

每项带回 294 报告中的使用目的、首个缺口及下一次真实操作。保留量、当前产出、下一步实际消费、数值效果分别核对。能力入口里的 MATRIX 代表调用入口，独立矩阵对象代表留存的生产快照，这两层保持各自分母。完整路径、方法、原报告验收入口和效果状态在 [对象清单](audit/object_actions.json)。

## 82 个能力入口

| 对象 | 名称或作用 | 294 现场 | 施工时打开的数据与下一步动作 | 主责 |
|---|---|---|---|---|
| F01 | F01 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：稀疏跨位置滞后组。固定目标期，切掉跨位置边并保留本位置，检验组收缩后独立 SELECT 的概率损失、K3 动作和成本。 | [A20](batches/W07.md#a20) |
| F02 | F02 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：排列链相邻因子。将同一冻结图的相邻成对因子归零，保留一元项，检查合法排列边际和同期差。 | [A20](batches/W07.md#a20) |
| F03 | F03 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：类型化三元消息。屏蔽一种三元消息通路，保持参数预算，核验真实梯度、十位置输出及差值。 | [A20](batches/W07.md#a20) |
| F04 | F04 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：膨胀时间卷积。分别屏蔽长滞后卷积层与短滞后层，对同一序列做断点重置和未来输入扰动测试。 | [A20](batches/W07.md#a20) |
| F05 | F05 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：时间注意力。对过去可见行比较已学权重和均匀权重，延迟新特征一步并验证未来标签不改变旧输出。 | [A20](batches/W07.md#a20) |
| F06 | F06 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：选择性状态空间模型。分别冻结选择门与重置时序状态，跟踪梯度、代价及跨断期后的恢复值。 | [A20](batches/W07.md#a20) |
| F07 | F07 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：图结构 GRU。分别切图边和循环门，保持训练窗口及资源相同，对照独立期概率损失和行为变化。 | [A20](batches/W07.md#a20) |
| F08 | F08 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：因果 HMM 过滤。按原图变体切除状态转移记忆，比较过滤概率与重启前后状态。 | [A20](batches/W07.md#a20) |
| F09 | F09 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：显式时长半马尔可夫。固定发射分布，进行移除时长项的对照，按停留时长分层检查校准及稀疏支持。 | [A20](batches/W07.md#a20) |
| F10 | F10 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：在线变点。记录每次变点判断的可见数据末期，与冻结危害率的对照计算延迟、误报和换窗后损失。 | [A20](batches/W07.md#a20) |
| F11 | F11 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：仅历史片段检索。对每个被选邻居验证结束期早于目标，固定或打乱距离权重比较 SELECT 概率损失。 | [A20](batches/W07.md#a20) |
| F12 | F12 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：关系后缀自动机。比较有支持的状态分裂与退回父状态，列最小支持、失败片段和跨期预测差。 | [A20](batches/W07.md#a20) |
| F13 | F13 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：类型化符号公式。固定公式树逐叶消融，保留函数类型、系数和合法滞后，记录真正改变 K3 的子树。 | [A20](batches/W07.md#a20) |
| F14 | F14 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：共享状态宏。用相同单头特征比较共享宏启用与关闭，验证十位置共用状态重启后可复演。 | [A20](batches/W07.md#a20) |
| F15 | F15 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：单路集合风险。固定概率面比较风险评分与简单 top-3，记录 1200 个候选动作中最终一个位置和三个号码。 | [A20](batches/W07.md#a20) |
| F16 | F16 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：双路集合路由。比较原软路由、左右单路和固定等权，用同机会出手集合检查风险校准收益。 | [A20](batches/W07.md#a20) |
| F17 | F17 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：跨位置滞后一的排列读出。打乱源位置或切滞后项，验证输出仍是合法边际且选出的三号码可复算。 | [A20](batches/W07.md#a20) |
| F18 | F18 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：掩码自回归。保持已用号码约束，比较移除顺序依赖的较简模型；验证重复号码拒绝和边际归一。 | [A20](batches/W07.md#a20) |
| F19 | F19 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：CP 关系张量。按现有变体移除位置或状态模式，保持 AdaGrad 累积量可恢复，在相同训练步比较十位置损失。 | [A20](batches/W07.md#a20) |
| F20 | F20 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：因果状态片段。比较匹配检索、错配检索与过期记忆，核对检索只用旧片段和覆盖变化。 | [A20](batches/W07.md#a20) |
| F21 | F21 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：折扣关系统计。冻结折扣因子并打乱源位置，与边际频率配对，报告有效支持和真实增量更新。 | [A20](batches/W07.md#a20) |
| F22 | F22 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：冻结父代后的残差学习。固定父参数和分段边界，比较父单体、关闭残差门和子代，子代证据从零开始。 | [A20](batches/W07.md#a20) |
| F23 | F23 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：教师蒸馏。先由 FamilyRegistryR26.bindLegacyTeacher 校验 asset、teacher、state 和 ABI，再对同输入比较学生与去教师学生。缺教师只挂起 F23。 | [A22](batches/W07.md#a22) |
| F24 | F24 | PERSISTED_OBJECT_BLOCKER_RECORDED | 先按候选原state/checkpoint与当前数值ABI逐键核验；保全旧父代字节与证据，不能清零或冒充兼容。仅由已验证的冷启重生事务建立独立新子代、重新训练并从零积累确认/未来证据。随后执行：三模型组合。对 F01、F09、F11 各做单体和等权对照，再比较学习路由，记录权重、选择范围和同期净差。 | [A20](batches/W07.md#a20) |
| E01 | 证据与泄漏审计 | RUNTIME_ROWS_RECORDED_VERIFY_ARTIFACT_AND_EFFECT | 逐条扰动 t 或 t 以后的标签，赛前输入哈希和当期动作应恒定；审计回执关联违规原件。 | [A21](batches/W07.md#a21) |
| E02 | 旧资产复现 | RUNTIME_ROWS_RECORDED_VERIFY_ARTIFACT_AND_EFFECT | 同一旧资产恢复模型和状态并重放，记录首次分歧，兼容声明通过后才可提出 warm 子代。 | [A21](batches/W07.md#a21) |
| E03 | 状态窗口发现 | PERSISTED_OBJECT_BLOCKER_RECORDED | 在 DEV 登记短期窗口的出现与失效，SELECT 作同机会去窗口对照，未来只验证。 | [A21](batches/W07.md#a21) |
| E04 | 多尺度关系发现 | PERSISTED_OBJECT_BLOCKER_RECORDED | 固定不同尺度的特征终点，删除长窗复验，分开报告滞后与信号增量。 | [A21](batches/W07.md#a21) |
| E05 | 位置交互发现 | PERSISTED_OBJECT_BLOCKER_RECORDED | 切除跨位边并保持单位置边际，只有改变实际选择或损失才记录贡献。 | [A21](batches/W07.md#a21) |
| E06 | 号码组结构发现 | PERSISTED_OBJECT_BLOCKER_RECORDED | 记录号码组围号及其合法支持，取消组结构重放，区分更窄覆盖和真实增益。 | [A21](batches/W07.md#a21) |
| E07 | 表征学习 | PERSISTED_OBJECT_BLOCKER_RECORDED | 将表示学习提案绑定可消费权重哈希，对相同输入移除表示分支，记预测差。 | [A21](batches/W07.md#a21) |
| E08 | 程序与公式合成 | PERSISTED_OBJECT_BLOCKER_RECORDED | 产出可执行的类型化公式，拒绝改名与同构；完成首步数值训练再计有效出生。 | [A21](batches/W07.md#a21) |
| E09 | 残差失败修复 | PERSISTED_OBJECT_BLOCKER_RECORDED | 把具体失败簇绑定到父规则和拟替换节点，测试修复在独立段是否过度专门化。 | [A21](batches/W07.md#a21) |
| E10 | 互补融合 | PERSISTED_OBJECT_BLOCKER_RECORDED | 选择同时期且残差互补的双亲，缺父代时留原因，融合后与两个单亲配对。 | [A21](batches/W07.md#a21) |
| E11 | 学习状态迁移 | PERSISTED_OBJECT_BLOCKER_RECORDED | 核对继承的参数与优化器 ABI，错版本只允许合规冷启，子代不得继承父胜率。 | [A21](batches/W07.md#a21) |
| E12 | 校准与门控 | PERSISTED_OBJECT_BLOCKER_RECORDED | 从冻结概率重算校准和门控，与固定阈值比较覆盖、ECE、Brier 及机会损失。 | [A21](batches/W07.md#a21) |
| E13 | 稳定性与漂移 | PERSISTED_OBJECT_BLOCKER_RECORDED | 固定漂移触发点，检查分块损失、最差块和错误报警，并提出降权或退役的依据。 | [A21](batches/W07.md#a21) |
| E14 | 资源与编译 | PERSISTED_OBJECT_BLOCKER_RECORDED | 按原资源与编译审计职责记录真实 CPU、内存和可执行 ABI；审计回执单独计数。 | [A21](batches/W07.md#a21) |
| E15 | 资格与主链 | RUNTIME_ROWS_RECORDED_VERIFY_ARTIFACT_AND_EFFECT | 审计从资格原件到主链的冻结键，列撤销竞态和拒绝原因；只有 DecisionGate 可签 REAL。 | [A21](batches/W07.md#a21) |
| E16 | 诊断与复现实验 | RUNTIME_ROWS_RECORDED_VERIFY_ARTIFACT_AND_EFFECT | 冻结输入和复现实验版本，给首个阻塞、反例与保全原件；审计记录无需制造一个新子代。 | [A21](batches/W07.md#a21) |
| I00 | 随机基线族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 预注册随机对照的种子和机会集，记录误报及配对下界，仅作负对照。 | [A21](batches/W07.md#a21) |
| I01 | 频率回归族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 比较短长窗频率与同位置平滑频率，固定收缩规则后只在新窗口计分。 | [A21](batches/W07.md#a21) |
| I02 | 遗漏周期族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 只用上次出现以前的遗漏序列，和无周期项的规则同机会比较。 | [A21](batches/W07.md#a21) |
| I03 | 转移链族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 冻结转移阶数，稀疏转移退回低阶，检验退回前后概率损失。 | [A21](batches/W07.md#a21) |
| I04 | 跨位置关系族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 保留目标位置，打乱其他位置或切跨位边，检验非边际信息。 | [A21](batches/W07.md#a21) |
| I05 | 排列一致族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 在同一概率面上开关排列约束，检查输出是否改变 K3 及校准。 | [A21](batches/W07.md#a21) |
| I06 | 状态切换族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 固定状态切换和失效条件，按切换前后独立窗口核对延迟和误率。 | [A21](batches/W07.md#a21) |
| I07 | 相似片段检索族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 历史候选片段的结束期先于 t，去掉相似检索后比较同目标损失。 | [A21](batches/W07.md#a21) |
| I08 | 神经表示族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 只接受已发布的同 ABI 权重面，按 model_hash 找到调用后预测，与去表示模型对照。 | [A21](batches/W07.md#a21) |
| I09 | 符号公式族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 记录类型化 AST、可用特征与滞后，等价表达式规范化去重，逐子树消融。 | [A21](batches/W07.md#a21) |
| I10 | 失败修复族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 按时间冻结失败簇，对同一失败机制比较原父代和指定修复子树。 | [A21](batches/W07.md#a21) |
| I11 | 组合互补族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 先验证双亲在同一期有互补误差，再与优良单亲和等权融合比较。 | [A21](batches/W07.md#a21) |
| I12 | 旧资产族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 对旧资产重放冻结输入，核对语义 ABI 和输出，再登记新子代独立证据。 | [A21](batches/W07.md#a21) |
| I13 | 出手选择族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 预注册出手分数阈值；分别报告全机会、共同出手、动作并集的质量与频率。 | [A21](batches/W07.md#a21) |
| I14 | 集合交叉族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 记录围号两个来源位置、号码集合、交集与投影规则；用单来源对照复验固定位置 K3。 | [A21](batches/W07.md#a21) |
| I15 | 窗口差分族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 只用两个截止于 t 以前的窗口，冻结差分符号与窗口长度，比较去差分基线。 | [A21](batches/W07.md#a21) |
| I16 | 位置轮换族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 以预登记的位置轮换顺序和固定位置作配对，分解覆盖变化与真实收益。 | [A21](batches/W07.md#a21) |
| I17 | 遗漏回补族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 设置遗漏回补触发与失效期限，在相同遗漏长度桶对照简单频率，记录稀疏支持。 | [A21](batches/W07.md#a21) |
| I18 | 邻号转移族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 拆分邻号与原位转移贡献，打乱邻接关系后重新冻结并比较。 | [A21](batches/W07.md#a21) |
| I19 | 奇偶大小状态族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 只用已揭晓期组合奇偶大小状态，在同支持数下比较去状态与平滑边际。 | [A21](batches/W07.md#a21) |
| I20 | 条件交集族 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 把条件发生、交集产生及不足而 HOLD 分别记账；条件在 t 以后出现不得改变已冻结结果。 | [A21](batches/W07.md#a21) |
| ATOMNET | AtomNet十位置 | NO_MATCHING_RUNTIME_ROWS_IN_CAPTURE | 核对十位置同一epoch、optimizer、非零更新及权重哈希。完成一轮后回读发布的模型，再追踪在线预测的模型引用。 | [A22](batches/W07.md#a22) |
| MATRIX:R930:EVIDENCE_TEACHER | R930:EVIDENCE_TEACHER | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:STUDENT_ERROR | R930:STUDENT_ERROR | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:FORWARD_REASONING | R930:FORWARD_REASONING | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:REVERSE_REASONING | R930:REVERSE_REASONING | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:COUNTERFACTUAL | R930:COUNTERFACTUAL | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:FEEDBACK | R930:FEEDBACK | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:CONTRADICTION | R930:CONTRADICTION | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:TEACHER_DIVERSITY | R930:TEACHER_DIVERSITY | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:TEMPORAL_PRECEDENCE | R930:TEMPORAL_PRECEDENCE | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:INVARIANCE | R930:INVARIANCE | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:CAUSAL_SUPPORT | R930:CAUSAL_SUPPORT | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:COUNTER_EVIDENCE | R930:COUNTER_EVIDENCE | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:RESIDUAL_MECHANISM | R930:RESIDUAL_MECHANISM | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:NUMBER_POSITION_COMPATIBILITY | R930:NUMBER_POSITION_COMPATIBILITY | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:CROSS_POSITION_FLOW | R930:CROSS_POSITION_FLOW | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:ACTION_UTILITY | R930:ACTION_UTILITY | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:ALGORITHM_COMPLEMENTARITY | R930:ALGORITHM_COMPLEMENTARITY | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:EVOLUTION_CREDIT | R930:EVOLUTION_CREDIT | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:R930:RESOURCE_EFFICIENCY | R930:RESOURCE_EFFICIENCY | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| MATRIX:SU2:LEARNED_FACTOR_TEACHER_CHECKPOINT | SU2:LEARNED_FACTOR_TEACHER_CHECKPOINT | REFER_CANONICAL_MATRIX_EVIDENCE | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |

## 20 种矩阵

| 对象 | 名称或作用 | 294 现场 | 施工时打开的数据与下一步动作 | 主责 |
|---|---|---|---|---|
| R930:EVIDENCE_TEACHER | R930:EVIDENCE_TEACHER | 库存 0；ORIGINAL_TEACHER_SAME_TARGET_FROZEN_PROBE_AND_ABI_REQUIRED | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:STUDENT_ERROR | R930:STUDENT_ERROR | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:FORWARD_REASONING | R930:FORWARD_REASONING | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:REVERSE_REASONING | R930:REVERSE_REASONING | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:COUNTERFACTUAL | R930:COUNTERFACTUAL | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:FEEDBACK | R930:FEEDBACK | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:CONTRADICTION | R930:CONTRADICTION | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:TEACHER_DIVERSITY | R930:TEACHER_DIVERSITY | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:TEMPORAL_PRECEDENCE | R930:TEMPORAL_PRECEDENCE | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:INVARIANCE | R930:INVARIANCE | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:CAUSAL_SUPPORT | R930:CAUSAL_SUPPORT | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:COUNTER_EVIDENCE | R930:COUNTER_EVIDENCE | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:RESIDUAL_MECHANISM | R930:RESIDUAL_MECHANISM | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:NUMBER_POSITION_COMPATIBILITY | R930:NUMBER_POSITION_COMPATIBILITY | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:CROSS_POSITION_FLOW | R930:CROSS_POSITION_FLOW | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:ACTION_UTILITY | R930:ACTION_UTILITY | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:ALGORITHM_COMPLEMENTARITY | R930:ALGORITHM_COMPLEMENTARITY | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:EVOLUTION_CREDIT | R930:EVOLUTION_CREDIT | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| R930:RESOURCE_EFFICIENCY | R930:RESOURCE_EFFICIENCY | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |
| SU2:LEARNED_FACTOR_TEACHER_CHECKPOINT | SU2:LEARNED_FACTOR_TEACHER_CHECKPOINT | 库存 0；NO_RETAINED_PRODUCTION_SNAPSHOT | 写入带role、目标期、可见时间、版本、shape及artifact hash的矩阵；沿本行消费者重演并移除矩阵比较输出。 | [A23](batches/W08.md#a23) |

## 18 个研究图

| 对象 | 名称或作用 | 294 现场 | 施工时打开的数据与下一步动作 | 主责 |
|---|---|---|---|---|
| R01 | 多尺度结构状态与可用窗口 | 本版生产 0；可行动，消费 0 | [R01 原输入、研究改法、消费者与反例](CHARTS_01_06.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R02 | 结构预测与下一期落地误差 | 本版生产 0；可行动，消费 0 | [R02 原输入、研究改法、消费者与反例](CHARTS_01_06.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R03 | 号码位置兼容与跨位结构 | 本版生产 0；可行动，消费 0 | [R03 原输入、研究改法、消费者与反例](CHARTS_01_06.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R04 | 多位置围号交集与缩减证据 | 本版生产 0；可行动，消费 0 | [R04 原输入、研究改法、消费者与反例](CHARTS_01_06.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R05 | 失败簇到假设到可执行子代 | 本版生产 0；可行动，消费 0 | [R05 原输入、研究改法、消费者与反例](CHARTS_01_06.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R06 | 原子条件边际贡献 | 本版生产 0；可行动，消费 0 | [R06 原输入、研究改法、消费者与反例](CHARTS_01_06.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R07 | 分子协同与冗余贡献 | 本版生产 0；可行动，消费 0 | [R07 原输入、研究改法、消费者与反例](CHARTS_07_12.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R08 | 思路族行为差异与机制覆盖 | 本版生产 0；可行动，消费 0 | [R08 原输入、研究改法、消费者与反例](CHARTS_07_12.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R09 | 专家处方落地与归因 | 本版生产 0；可行动，消费 0 | [R09 原输入、研究改法、消费者与反例](CHARTS_07_12.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R10 | 变异算子增益与计算成本 | 本版生产 0；可行动，消费 0 | [R10 原输入、研究改法、消费者与反例](CHARTS_07_12.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R11 | 父子同期配对与独立确认 | 本版生产 0；正式只读，写入不适用 | [R11 原输入、研究改法、消费者与反例](CHARTS_07_12.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R12 | 融合互补与共同失败区域 | 本版生产 0；可行动，消费 0 | [R12 原输入、研究改法、消费者与反例](CHARTS_07_12.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R13 | 置信度失准与支持域风险 | 本版生产 0；可行动，消费 0 | [R13 原输入、研究改法、消费者与反例](CHARTS_13_18.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R14 | 梯度到概率面到策略消费 | 本版生产 0；正式只读，写入不适用 | [R14 原输入、研究改法、消费者与反例](CHARTS_13_18.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R15 | 漂移、遗忘与回放价值 | 本版生产 0；可行动，消费 0 | [R15 原输入、研究改法、消费者与反例](CHARTS_13_18.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R16 | 研究探索预算与有效产出 | 本版生产 0；可行动，消费 0 | [R16 原输入、研究改法、消费者与反例](CHARTS_13_18.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R17 | 失败机制记忆与重复消耗 | 本版生产 0；可行动，消费 0 | [R17 原输入、研究改法、消费者与反例](CHARTS_13_18.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R18 | 研究处方到主链效果全链 | 本版生产 0；正式只读，写入不适用 | [R18 原输入、研究改法、消费者与反例](CHARTS_13_18.md) | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |

## 29 项既有图与面板

| 对象 | 名称或作用 | 294 现场 | 施工时打开的数据与下一步动作 | 主责 |
|---|---|---|---|---|
| status | 研究状态/同报告快照 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p01_three_scores | 三类成绩并列 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p02_generation_holdout | 每代冠军留出：主/打乱/随机 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p03_evolution_events | 每代进化事件 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p04_seven_counters | 进化七计数累计 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p05_lineage | 父子谱系最近60条 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p06_idea_survival | 思路族存活率 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p07_funnel | 淘汰漏斗 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p08_bss | 深度学习A：累计BSS及区间 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p09_rolling200 | 深度学习B：滚动200 Brier | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p10_train_holdout_loss | 深度学习C：训练/留出损失 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p11_eprocess | 序贯进度 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p12_mainline_weight | 主链算法参与权重 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p13_runtime_health | 研究运行健康 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p14_atom_scores | 原子回放评分分布 | CONSUMPTION_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p15_paired_improvement_r30 | 逐代配对提升/独立确认 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| p16_capability_coverage_r30 | 能力覆盖与阻塞 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_algorithm_all | 全部算法逐期实盘榜 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_algorithm_rank | 算法实盘排行榜 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_best_curve | 最佳算法累计命中 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_action_candles | 出手资金K线 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_all_hit | 全部预测命中率走势 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_act_hit | 出手命中率走势 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_number_candles | 当前所选位置号码K线 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_number_line | 当前所选位置号码轨迹 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_omission_heat | 号码遗漏热力图 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_hot_cold | 当前所选位置冷热号 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_calibration | 预测概率校准 | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |
| r83_brier20 | 短期波动参考：滚动20期Brier | OUTPUT_UNKNOWN | 对照本行source的只读查询，记录分页、空集、取消、快照版本与新鲜度；展示用途和数据范围。 | [A25](batches/W08.md#a25) |

## 16 张逻辑表

| 对象 | 名称或作用 | 294 现场 | 施工时打开的数据与下一步动作 | 主责 |
|---|---|---|---|---|
| T01 | T01 | 保留 32，当前归属 0，本页 8 | 按 dataset_hash 和 role 连接训练运行水位，逐期拒绝晚到标签，报告第一处可见时间冲突。 | [A25](batches/W08.md#a25) |
| T02 | T02 | 保留 0，当前归属 未知，本页 0 | 核查 r31_atom_score_visible 已提交的评分版本与 n_select，缺失率过高的原子暂停供给，回放同一输入。 | [A25](batches/W08.md#a25) |
| T03 | T03 | 保留 0，当前归属 未知，本页 0 | 用 target_ordinal 对齐赛前 frozen_at、deadline_at 与开奖结算。按策略列缺失冻结和逾期，并保留只读未来角色。 | [A25](batches/W08.md#a25) |
| T04 | T04 | 保留 3，当前归属 0，本页 3 | 把失败窗口绑定到具体 parent_hash、输出和误差，再登记可复验的修复操作，追踪下一次出生。 | [A25](batches/W08.md#a25) |
| T05 | T05 | 保留 0，当前归属 0，本页 0 | 在同一 SELECT 原始期比较保留或移除原子的增益与下界，无配对支持的原子返回等样本。 | [A25](batches/W08.md#a25) |
| T06 | T06 | 保留 1，当前归属 0，本页 1 | 从同一父程序提供两个合法加法组件，分别消融A、B及组合，记录配对分母、协同差和成本。 | [A25](batches/W08.md#a25) |
| T07 | T07 | 保留 0，当前归属 未知，本页 0 | 固定 dataset_hash 与 probe_set_hash，重演父子行为；同一签名合并来源，保留去重和释放槽的记录。 | [A25](batches/W08.md#a25) |
| T08 | T08 | 保留 24，当前归属 未知，本页 8 | 把专家、提案和出生后的可执行 policy_hash 对齐，统计真正被接纳、拒绝和待处理的提案。 | [A25](batches/W08.md#a25) |
| T09 | T09 | 保留 4，当前归属 0，本页 4 | 按 role、kind、tier 读取 frame.points 和 unit，在同预算下比较算子净增益，再调整下一代份额。 | [A25](batches/W08.md#a25) |
| T10 | T10 | 保留 1，当前归属 0，本页 1 | 提供同目标同角色的两个已冻结父策略，分别与子代、移除一方和均匀组合比较，写独立子代证据。 | [A25](batches/W08.md#a25) |
| T11 | T11 | 保留 0，当前归属 未知，本页 0 | 追踪权重版本到逐位置 model_surface、训练水位和真实预测的同一模型哈希；追查缺失的位置与发布事务。 | [A25](batches/W08.md#a25) |
| T12 | T12 | 保留 0，当前归属 未知，本页 0 | 返回构成校准缓存的冻结概率和揭晓结果，按同机会重算分箱、ECE与支持数，错误缓存应失效。 | [A25](batches/W08.md#a25) |
| T13 | T13 | 保留 0，当前归属 未知，本页 0 | 核对锁定块、策略哈希与 registration_experiment_id；未通过确认和登记失败分别计数，保留未来统计角色。 | [A25](batches/W08.md#a25) |
| T14 | T14 | 保留 20，当前归属 未知，本页 8 | 从最老待办查进展、lane及阻因，比较重启前后已提交游标，修复有输入而永久得不到服务的任务。 | [A25](batches/W08.md#a25) |
| T15 | T15 | 保留 0，当前归属 0，本页 0 | 以 proposal_id 关联 consume.receipt_hash、child_policy_hash 和独立验证，给出未消费的具体阻因。 | [A25](batches/W08.md#a25) |
| T16 | T16 | 保留 4471，当前归属 未知，本页 8 | 从决策说明追到同一期权威冻结、trades 与结算，分别列真实出手和HOLD，缺结算保持未观察。 | [A25](batches/W08.md#a25) |
