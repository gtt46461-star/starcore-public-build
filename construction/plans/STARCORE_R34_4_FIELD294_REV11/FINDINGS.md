# 296 源码新增的十项返修

每项列出原路径、已观察的故障、施工合同和可以推翻错误实现的用例。W 和 A 指既有十个批次和 31 张卡。修改从该项首责卡进入，读回卡复用同一业务写入者。行号均固定到已审的 296 源码。

## N01　S0 影子标签缺实际开奖时间约束

**首责 W04/A11**　关联交接 A10、A26

前一期估算的截止仍在未来，目标实际已开，手机稍后才取得开奖。 原 settleWithin 在内存 SQLite 返回。按时返回为 SETTLED/1，实际开奖后、首次抓取前返回也为 SETTLED/1，首次抓取后返回为 UNVERIFIED_PIT/null。

**代码原因**　判定取保存的预估截止和抓取时刻，未用该目标的权威 openTime 排除中间时段。S0 用它给基线打标签。

**施工修改**　在 settleWithin 的原更新事务读取原冻结、提交返回的双时钟、boot_id 和不可变开奖的 open_time、first_seen_at。冻结事务返回必须早于保存的截止、实际开奖和最早可证首次可见时刻。同一启动内比较单调时钟。跨启动分别核验记录来源，时间顺序无从确定时留未知。

**持久化与旧版**　以 game/target/role 唯一键重读。证据不全的旧行保留输入及原标签，另投影 PIT 复核状态并排除于有效分母。合法旧冻结继续可读。S0 沿用影子域。

**批内验收**　在真实保存入口冻结并注入早开、迟抓、时钟跳变、重启和二次结算。等于截止或等于实际开奖的标签不得计分。复读同一原件时命中及样本各增加一次。

**证据边界**　隔离库实测影子标签。294 此窗口没有已证正式冻结，不能从这个缺陷推算现场多算多少命中。

[BaselineShadowR34.java:98](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/BaselineShadowR34.java#L98) · [BaselineShadowR34.java:103](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/BaselineShadowR34.java#L103) · [SettlementTaskStoreR36.java:127](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/SettlementTaskStoreR36.java#L127) · [TargetIssueResolver.java:101](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/TargetIssueResolver.java#L101)

## N02　REAL 重放与归因读回漏验结果和收益

**首责 W04/A11**　关联交接 A24、A28、A29

旧 REAL 行已标结算，hit/actual、result 或 pnl 中只有部分字段被改坏，或旧版迁移保留了不一致字段。 对同一个 R36_REAL_REPLAY 终态摘要，原 matchesTerminal 分别接受 hit=1 与 hit=0。源码已按开奖复算 actual/hit，重放路径直接返回 oldPnl 并把 oldResult 用来建摘要。

**代码原因**　交易重放和只读归因有两套不等价的字段校验。归因端旧摘要没有包含 hit，结果与 pnl 也没有成对验证。

**施工修改**　将同一开奖位置、原 K3、原授权、旧模型和适用版本的 WIN/MISS 与净收益规则放入共享的纯核对方法。在旧摘要适配器校核原字段后再认旧摘要。新写法版本化并绑定开奖、动作、结果、命中和收益。发现冲突保留交易原貌及原始摘要，记录隔离理由。

**持久化与旧版**　校验有限数值和版本规定的比较精度。收益规则缺原件则标口径未知。唯一交易号和原始记账层控制幂等，读回验证无记账写权限。

**批内验收**　用命中、未中、翻转 hit、错 result、错 pnl、非有限值、双次重放及旧版正确摘要逐个过原账本和 R18 查询。合法重放计一笔，任何矛盾不计入收益或精确归因。

**证据边界**　实测旧摘要验证器，旧收益返回由源码定位。294 的 REAL 行为零，没有将历史交易认定为已损坏。

[SettlementEngine.java:344](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java#L344) · [SettlementEngine.java:381](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/SettlementEngine.java#L381) · [ResearchMainlineContributionAuditR922.java:139](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/ResearchMainlineContributionAuditR922.java#L139) · [ResearchMainlineContributionAuditR922.java:128](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/ResearchMainlineContributionAuditR922.java#L128)

## N03　同一期新增候选重试覆盖已有机会账

**首责 W09/A26**　关联交接 A25、A29

同一目标中前两项已冻结并结算，后续只剩一个新候选需要处理，第二次尝试已经过期。 从 296 文件抽出原 DDL 和原写入语句执行。按 scheduled/frozen/acted/settled/deadline_missed 排列，(2,2,2,2,0) 被改写成 (1,0,0,0,1)，两行原冻结还在。

**代码原因**　机会汇总主键只有目标期，写入使用当次 todo 的长度和本次计数。重试的子集替换了整期汇总。

**施工修改**　在已有研究 writer 内，按目标、候选及注册时角色持久化机会身份和阶段事实。可用独立明细或给已有关系补同等唯一约束。错过截止保留该机会。在同事务对去重后的登记集合汇总已有字段，按集合幂等重算。

**持久化与旧版**　冻结、行动、到期、结算采用可回放的阶段转移。恢复时以合规明细重建；旧期仅存汇总且成员不明时标记覆盖未知，保留原汇总值。不可无条件累加。

**批内验收**　重放相同候选、追加新候选、第二次超时、写后进程重启、双 worker 顺序互换。上述例应为 (3,2,2,2,1)，详情与报表同口径。

**证据边界**　SQLite 原 SQL 的子集重试反例。两次调度在目标手机上的发生频率未知。

[strategyv2/LiveShadowsR27.java:163](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java#L163) · [strategyv2/LiveShadowsR27.java:248](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java#L248) · [strategyv2/LiveShadowsR27.java:261](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java#L261) · [strategyv2/SchemaR27.java:78](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/SchemaR27.java#L78) · [strategyv2/ReportDataR27.java:140](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportDataR27.java#L140)

## N04　观察组结算混入正式影子机会的分子

**首责 W09/A26**　关联交接 A25、A29

同目标一项正式影子、两项旁路观察均有结算。 原 SQL 以同一期所有 hit>=0 的冻结行为分子，内存 SQLite 读回 scheduled=1、frozen=1、acted=1、settled=3。

**代码原因**　分母由 opportunity=true 的调度产生，结算汇总未连接注册时的机会成员。事后当前角色也可能与注册角色不同。

**施工修改**　closeSettleChunk 复用 N03 同一个机会明细。按目标、候选、登记时角色连接合法冻结和标签；观察通道保留自己的结算与显示。对照策略是否计入遵守当次实验协议且与分母一致。

**持久化与旧版**　每期及每候选同时断言 0≤已结算的合格冻结≤冻结≤登记，行动另按原定义计量。发射同一期不同策略时区分候选机会数与独立期数。

**批内验收**　一正式加两观察应显示正式 1/1、观察 2/2。加入控制、改角色、重复标签、缺标签及无行动的合法冻结；对各角色和按期去重另做重算。

**证据边界**　原 SQL 实测影响机会汇总及其读者。资格统计或 BET 是否消费该汇总需由消费者按键证明。

[strategyv2/LiveShadowsR27.java:113](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java#L113) · [strategyv2/LiveShadowsR27.java:127](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java#L127) · [strategyv2/RuntimeR27.java:778](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/RuntimeR27.java#L778) · [strategyv2/ReportDataR27.java:68](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportDataR27.java#L68)

## N05　滚动校准把整段验证明细作为一次无界写入

**首责 W02/A06**　关联交接 A19、A26

同一候选有足量回放及未来验证记录，需要发布滚动校准。 120 条开发输入和 600 条验证输入用原 fitRolling 与 JSON 结构得到 217112 字节。原预算在当前 bounded=false 时放行，改为 bounded=true 时拒绝。

**代码原因**　评估明细全部进入一次 JSON 绑定；研究 writer 的工作量声明跳过超限检查。扩大 JSON 可占用与实时业务共享的写者。

**施工修改**　按 policyHash、datasetHash、模型/校准版本、验证区间和稳定顺序写暂存分页。以实际编码后的绑定总字节、数据库行数与计算耗时切片。每个片持久化复合游标与摘要，重启逐页去重。最后一笔小事务核全体页后发布新摘要。

**持久化与旧版**　解析端以发布指针和同版清单分页读取，最后一页前继续读上个完整版本。旧单体 JSON 保留只读适配。峰值预算包含协议及所有列；单条过大有明确退回。控制 CPU 和写锁两段。

**批内验收**　600 行、跨页、重复页、截断页、压测与后台抓取并行、在发布前终止进程。验证每个已提交片≤65536 绑定字节，拟合结果与单体参考一致，无半版可见，采集正常抓取等待时长。

**证据边界**　原组件测得大小与准入行为。294 的超时另有来源，无法归因给本例的 600 行输入。

[strategyv2/LiveShadowsR27.java:471](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java#L471) · [strategyv2/ResearchWriteQueueR27.java:183](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchWriteQueueR27.java#L183) · [WriteBudgetR341.java:10](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/WriteBudgetR341.java#L10) · [WriteBudgetR341.java:40](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/WriteBudgetR341.java#L40)

## N06　剪枝消融的基准与实际选中父代不一致

**首责 W07/A21**　关联交接 A19、A29

挑中父代之后对其某子树剪枝。当前冠军与该父代不同，或冠军没有轨迹。 两个合法程序在同一确定性 SELECT 上的原 log-loss 为 1.078268 和 3.587963。相对增量 2.327525。无冠军轨迹时，原 pruneContribution 给出 0。

**代码原因**　有冠军时基准取冠军，缺冠军轨迹时基准取刚算出的剪枝子代本身，因此破坏性删除可被判为无损。

**施工修改**　在 mutate 调用点绑定本次 p.spec 的版本、决策协议、输入、时间切分和父代冻结轨迹。按预先约定的温度策略分别处理锁定参数的结构消融与另行重训的子代评分。同一日历、同一损失定义配对重算。

**持久化与旧版**　保留父/子结构哈希、算子、删除位置、样本数、两边损失、配对窗和误差。无有效父原件时记未测并停止该次择优，重新调度。父代消融、冠军挑战、独立前瞻分别有自己的结论。

**批内验收**　同父重算、换无关冠军、无冠军、剪去重要/无用结构、重复提交。受控例重算应为约 2.327525，切换无关冠军不应改变结果。

**证据边界**　生产算法在确定性合成数据上实测。此差值没有自然期收益含义。

[strategyv2/EvolutionLoopR27.java:248](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java#L248) · [strategyv2/EvolutionLoopR27.java:742](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java#L742) · [strategyv2/EvolutionLoopR27.java:747](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/EvolutionLoopR27.java#L747) · [strategyv2/MutationOpsR27.java:89](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/MutationOpsR27.java#L89)

## N07　条件算子剪枝测到了条件和阈值

**首责 W07/A21**　关联交接 A20、A29

合法四输入 if 的结构是条件、阈值、成立臂、不成立臂。 原 M_PRUNE 给测量器的两个替代式是 (c 0.1) 和 (regime 128)。该程序的取值臂实际是 (freq 1 32) 和 (freq 1 128)。

**代码原因**　通用二元分支遍历头两个孩子并用 1-k 选另一个。四元条件式的头两个孩子都用于判断。

**施工修改**　按 PolicyAstR27 已有算子签名建立可剪除位和保留位。二元保留原二选一；四元 if 显式构造取 then 或 else 的两个完整替代式，保留父级上下文。其他多元算子逐类定义或明确跳过，零有效比较不择优。

**持久化与旧版**　创建代码和执行图共用参数角色及类型校验，变体经法定 AST、维度、特征依赖和时点约束再进入 N06。仅改阈值归现有配方调参。

**批内验收**　用两个值臂会产生不同排序的四元式捕获测量器输入和最终候选。覆盖嵌套 if、交换两臂、二元对照、不可剪叶，读回真正进入训练的子代。

**证据边界**　生产变异算子接受合法测试树后实测。不能据此推断所有其他变异算子都失效。

[strategyv2/MutationOpsR27.java:81](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/MutationOpsR27.java#L81) · [strategyv2/MutationOpsR27.java:89](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/MutationOpsR27.java#L89) · [strategyv2/PolicyAstR27.java:153](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/PolicyAstR27.java#L153) · [strategyv2/PolicyAstR27.java:422](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/PolicyAstR27.java#L422)

## N08　独立确认集的最后一个使用名额可被两个旧视图同时领取

**首责 W09/A27**　关联交接 A21、A29

两个 worker 从同一持久记录恢复，然后顺序提交不同策略对同一确认块的首次读取。 同一 SQLite 预置 63 个不同非控制策略。两个原 ledger 各读到剩 1，两个原 reservation 依次提交。重开后独立暴露策略为 65。

**代码原因**　剩余额在读侧决策。写事务查重当前策略，但尚未在相同事务按全块重算暴露名额。

**施工修改**　在 reservation 的现有 writer 事务中同时检查旧版 exposure、已登记的确认读取、控制组身份、当前策略是否已用额以及本块去重总额。对新收费身份只在原上限仍有余量时插入。提交成功之后才准打开确认标签。

**持久化与旧版**　按现有协议保留控制组和已验证的缓存重用规则；同身份重复读取继续按原约束拒绝。回滚或容量满不能留下孤立占额或看到标签。旧版来源不明的已暴露身份守原隔离规则。

**批内验收**　重演 63+两项只可到 64。增加并发线程、同策略重复、控制、老 exposure、已满库、提交失败重启，在事务边界检查确认样本没有提前读取。

**证据边界**　使用两个陈旧 ledger 和顺序 writer 确证数据库可落第 65 项，手机同时开两个 worker 的发生率未知。

[strategyv2/FrozenConfirmationR30.java:145](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/FrozenConfirmationR30.java#L145) · [strategyv2/HoldoutLedgerR27.java:73](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/HoldoutLedgerR27.java#L73) · [strategyv2/ConfirmReadStoreR30.java:28](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ConfirmReadStoreR30.java#L28) · [strategyv2/ConfirmReadStoreR30.java:30](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ConfirmReadStoreR30.java#L30)

## N09　概率向量的非整 double 尾字节可穿过冻结证据读回

**首责 W09/A28**　关联交接 A26、A24

旧数据、缓存或损坏 BLOB 含有十个合法 double 以及 1–7 个尾字节。 原解码器对长度 80、81、82、83、84、85、86、87 均返回 10 项，88 返回 11。冻结证明使用重新 pack 的向量生成 probabilityHash。

**代码原因**　整数除法截掉余数。后续长度、归一化和有限值校验看不到原始尾部，两个原始字节串可被识别成相同概率。

**施工修改**　在十元概率的 freeze、read 和校准消费入口共用严格读取原件方法。先查类型与 byte length=80，再依固定字节序验证十项的范围、有限值和总和，保存或核对原始 80 字节哈希。泛用向量解码器至少要求长度是 8 的倍数，逐一复核其他合法长度调用者。

**持久化与旧版**　保留正确旧数据和原哈希算法。非规范旧行显式失效并保留原件；不能截短、补零或重写旧冻结。该候选缺合格概率则按正式门的原弃权规则处理。

**批内验收**　长度 0/72/79/80/81…88，叠加 NaN、负数、和错误、单比特损坏、合法旧证明。只有满足完整协议的 80 字节读取成功，证书和正式裁决仍从原路径验证。

**证据边界**　解码器实测，报告及冻结消费者按源码跟踪。没有证明已有真实交易使用异常向量。

[strategyv2/StoreR27.java:89](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/StoreR27.java#L89) · [strategyv2/MainlineFreezeProofR31.java:151](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineFreezeProofR31.java#L151) · [strategyv2/MainlineFreezeProofR31.java:166](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/MainlineFreezeProofR31.java#L166) · [strategyv2/LiveShadowsR27.java:458](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/LiveShadowsR27.java#L458)

## N10　R18 的全局 80 条上限掩盖较旧策略的真实归因

**首责 W08/A24**　关联交接 A25、A28

较新策略有大量交易，本页应显示的另一策略最近一笔落在全局第 81 条。 81 个可匹配的受控原件走原 Java JOIN。取 80 时较旧策略精确结算数 0，取 81 时为 1。

**代码原因**　SQL 全局排序截断在按本页实验选策略之前。报告将这一页没有命中映射成缺原始归因。

**施工修改**　先读当前研究图要展示的实验身份，再按实验和模型限定交易。固定报告快照，以 (target_issue,trade_id) 作稳定分页键，带回最后扫描位置和是否穷尽。区分已匹配、仍待翻页、已穷尽未获原件和历史身份不一致。

**持久化与旧版**　沿用原授权、冻结、开奖、结算原件连接及 N02 字段核对；有界分页保护导出预算。续扫保存断点，排序相同的期号按交易 ID 解平。在本图显示最相关原件并可回读同策略多笔明细。

**批内验收**　80 笔同策略加 1 笔旧策略、相同期号的稳定顺序、翻页中断、完整查无、错误授权和待结算。旧策略应指向原交易；读图不得新增 REAL 或结算。

**证据边界**　宿主 SQLite 原查询实测。294 真实交易为零，现场的空图仍应如实显示零。

[strategyv2/ResearchObservatoryR30R1.java:133](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L133) · [strategyv2/ResearchObservatoryR30R1.java:134](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L134) · [ResearchMainlineContributionAuditR922.java:95](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/ResearchMainlineContributionAuditR922.java#L95) · [ResearchMainlineContributionAuditR922.java:110](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/ResearchMainlineContributionAuditR922.java#L110)
