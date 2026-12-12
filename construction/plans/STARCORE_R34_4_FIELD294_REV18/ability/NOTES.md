# 第十二章对账与能力判读修正

**W01/A03 负责报告投影，W07/A22、W08/A23–A25 负责原始观测，W10/A30 联验。** 补充修订 16 的 DG04、CV01 及修订 17 的验收程序。检测报告是对现场的观测，报告投影缺件和业务没有运行要分别记录。本次未提升任何对象状态，未修改 Android 生产树。

## 原件是否一致

从 294 的 R30_REPORT.json 第十二章取 capabilityRepairR32，逐值比对 UPGRADE_DIAGNOSIS.json 同名内容。两处相同，来自同一批观测。章节中的 objectIndex 是一个引用。按 reference 回根节点解析并验证完整摘要，再按分组和编号查原始对象，165 个对象的 sourceObjectSha256、caseKey、occurrenceId 均重算相符。保留这一导出机制。禁止把两份文件当作两个独立样本，也不能将引用本身当作空目录。

原件中 82 个能力、20 个矩阵、18 个研究图和 29 个统计对象合计 149 个生命周期。另有 16 张逻辑表走页证据，不应并入下述分母。149 项均标 implemented=YES、ran=UNKNOWN、status=NOT_PASS。produced 为 131 项 UNKNOWN、18 项 NO。consumed 为 101 项 UNKNOWN、32 项 NOT_APPLICABLE、16 项 NO。此处汇总的是生命周期字段，不能从这些值倒推出用户实际运行了零次，或称 149 项业务各有一项失败。

<a id="ad01"></a>

## AD01　生产报告路径丢失值证据和效果证据

文件相对 app/src/main/java/com/ethk3/novaonepro/strategyv2。ReportSnapshotR30.java 的 170、187 行分别是正常与失败回退的索引入口。ReportObjectIndexR30.java 的 79–113 行负责投影，162–179 行负责状态归约。ReportR29.java 第 52 行把对象索引交给 RepairDiagnosisR32.build。294、296 及修订 17 候选中的 ReportObjectIndexR30.java 为同一 Git blob。

1. buildProductionR31 第 92–105 行只读 currentSourceProducedFrames 判断已提交。这个计数由第 29 行的研究图分支写入。实际原件中其余 131 项均未提供该字段。矩阵、模型、旧图的专有证据不会经这个计数自动传到生命周期层。
2. 第 105 行给 ObjectFactsR31 的 running、frameHasValues、advantage 直接传 null。第 173 行只有明确的值证据才能得到 VALUES，第 176 行又将 VALUES 作为 PASS 的必要条件。因此即便上游产出数据，这条投影路径仍无法得到 PASS。此结论限于这一条报告逻辑，不能外推为正式决策门永远拒绝。
3. 主机抽取原 Java 投影和归约方法，逐个复算 149 个对象的 implemented、ran、produced、consumed、effective、status，结果全部一致。以合成 R05 行传入一帧、已实现、已消费，并附有值和效果字段，生产投影仍给 COMMITTED / UNKNOWN / YES / UNKNOWN / NOT_PASS。把明确的布尔输入直接给原归约函数可得到 VALUES 和 PASS。后者仅为证明入参丢失的对照，不是修法或真实提升。

### 替换规则及接口

在 ReportSnapshotR30 采集有界原件，ReportObjectIndexR30 按类型建独立的只读证据投影，RepairDiagnosisR32 和 ReportRepairCaseIndexR335 共用投影结果。保留旧字段、原摘要、原 caseKey，新增带版本的分层字段。以下为拟增加的接口，未接入应用。

| 字段与接口职责 | 必须读取的事实 | 不可替代的证据 |
|---|---|---|
| source，来源 | group、objectId、构建与规则版本、数据集、目标、可见时刻、读取起止、快照水位、原件键与摘要、读取是否完整 | 历史、其他进程或水位后的单独读取应单列。摘要不符或范围不合拒绝拼接 |
| execution，执行 | 原生产者、尝试号、租约、开始、最后推进、提交或拒因 | 方法存在、服务心跳和复用了旧缓存均不能证明本期执行 |
| production，生产 | 模型取已提交权重和模型版本，矩阵取轴、形状、掩码与有限单元，图取同版帧和可用点。分别记录 committed、hasValues、有效值个数、缺失原因 | 通过原件与来源校验后才可计值。空数组、非有限数、缺分母、缺必要轴不得填 0；经验证的实际零保留 |
| display，展示 | 图表和表页独立记录当前帧或页身份、手机实绘时间、点线数量、空态、点选及单位 | 数据库一行不证明实绘。纯模型未要求展示时标不适用。图标只证标题已绘制 |
| consumption，消费 | 先读注册的用途。适用时按输入产物摘要回查消费者、任务及实际提交。区分出生、非出生动作、拒绝和缺回执 | 读屏、打开页面、处方提交和模型调用申请不计完成。只读对象不派发优化任务 |
| effect，效果 | 适用时关联同一冻结版本、同机会父代与消融、独立未来、样本量、区间及纳入或排除原件 | 工程执行与质量效果分栏。有值和消费成功均不足以宣布有提升，未证实不能进入正式准入 |

按对象类型将验证后的 running、committed、hasValues、consumed、advantage 送入原归约器。没有证据继续给 UNKNOWN，反证和零行必须具备完整适用分母，不适用单列。新增工程状态和独立效果状态，保留旧状态为兼容投影。禁止将上游同名布尔值直接抄给归约器，禁止以当前有帧或可调用替代效果判定。正常读取、取消、部分回退和保留旧版本时逐项检查。

<a id="ad02"></a>

## AD02　缓存键被解释为生产成功，接着又追查不适用的消费

- ReportSnapshotR30.java 第 365 行只取 panel_id、key、updated_at。ReportObjectIndexR30.java 第 20–25 行看到缓存键就令 produced=true。294 原件中 P01–P14 都有同一更新时间，与报告事实水位相差 343,028,855 毫秒，约 95 小时 17 分。顶层 14 条均为 true，生命周期生产字段却全部 UNKNOWN。没有相应点载荷可据此证明 14 图有效。
- ReportObjectIndexR30.java 第 102–105、174–175 行已将 29 个旧统计对象和研究图 R11、R14、R18 的算法消费及效果标为不适用。RepairDiagnosisR32.java 第 266–270 行没有先看适用性，原件 P01–P14 均落在 CONSUMPTION_UNKNOWN，ReportRepairCaseIndexR335.java 第 24–30 行据此生成问题出现标识。受控实验再给 R11 一个有产出、无消费的输入，会得到 NO_RECORDED_CONSUMPTION。现场三张只读研究图实际均停在 NO_RECORDED_OUTPUT，不能把后一反例当作现场实况。
- 改法由 W08/A25 实施。把缓存命中改记为 cachePresent。复用 ChartCacheR27.java 第 43–64 行和上级 ChartsRepositoryR27.java 第 88–137 行对版本、摘要、最新期、时间、有效点和历史状态的检查。超过 90 秒只说明同版新鲜度条件不满足的风险，符合验证条件的历史帧可标历史单独展示。原件缺失、读取取消、旧帧、同版空集及同版有效值各有独立状态。
- W01/A03 在 RepairDiagnosisR32.build 与 nextCheck 共同按用途分流，先查来源、值和展示。只读图跳过算法消费与增益的缺失诊断。其余 15 张研究图仍须按实际合同验动作和下游回执。新旧诊断规则保留独立版本，旧 occurrenceId 只读，新增版本和修正前后缺口留可追溯映射，不改原报告。

## 八类需求如何用来指导升级

原观察关系有 15 条，仅直接涉及 12 个不同对象。16 个指定端点均取得声明。训练家族为 EXISTING_CAPABILITY_BLOCKED，其余七项为 EXISTING_CAPABILITY_DECLARED_RUNTIME_UNVERIFIED。CapabilityNeedDiagnosticsR335.java 第 32–36、47–71 行按声明、缺件与显式阻断分类。候选新增提案为零，只说明这八项在这套判定下没有产生新增提案。不能推出软件不缺能力。

| 原需求 | 对应施工 | 首先补的证据 |
|---|---|---|
| TRAINING_FAMILY_EXECUTION | W05/A16、W06/A19 | F01、F23 的旧数值身份、教师绑定、实际更新和消费分列。只有继任者完成新评估才能转为候选 |
| TEN_POSITION_TRAINING_SURFACE | W07/A22 | ATOMNET 的样本、梯度、检查点、十位置发布与模型读取同源追踪，R14 只读核对 |
| RESEARCH_ACTION_CONSUMPTION | W07/A21、W08/A24 | R05、R10 与 T15 连接处方、执行、子代或拒回，不把建议当作产出 |
| INDEPENDENT_QUALIFICATION | W09/A26–A27 | R11、T13 回查预登记、独立期、实际动作分母及有效证书；无样本不报零胜率 |
| DECISION_SETTLEMENT | W04/A11–A12、W09/A28 | R18、T16 回到唯一授权账、赛前冻结、结算与下一期实际消费 |
| TABLE_SOURCE_AUDIT | W08/A25 | T01、T15 逐页核原始总量、边界、缺页、过滤和空集，不能从页面行数反推全量 |
| PERSISTED_FAULT_TRACE | W01/A03、W10/A30 | 对 ATOMNET、F01 追原事件与首次断点。共用线程或任务名只作线索 |
| CAPABILITY_NEED_DISCOVERY | W01/A03、W07/A20 | 当前没有直接对象引用。新增需求须绑定来源、缺失机制、消费者和证伪条件。扩展目录分页，保留历史定义 |

**验收。** 分别跑主动研究图、三张只读图、旧图、矩阵、训练对象和无关表页。每类分别删除原件、错换版本、保留旧帧、模拟空值、真实零与缺消费者。输出不越权，不冒用旧证据。再交叉检查用例身份、报告引用、展示和下一期消费者。整机仍须同构建复验。

**复算。** 在本目录运行 `python3 -B test.py --field "$FIELD294" --source "$BASE296" --candidate "$CANDIDATE17"`。参数依次指向原报告内层文件目录、296 应用根及已还原修订 17 补丁的应用根。使用 Python 3 与 JDK 21，核原报告摘要、章间引用、五个原 Java 文件的 Git blob，以及 165 条问题链。主机实验只抽取 Java 投影、归约和部分缺口判定，替代基础类型读取与已登记研究图校验。输出为聚合数据，不包含设备标识或原报告。脚本用于复现旧缺陷，改动相关生产文件后需另建新版验收用例。
