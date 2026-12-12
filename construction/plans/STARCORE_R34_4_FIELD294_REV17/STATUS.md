# 34 项逐条复核和 49 个候选文件的归属

[总入口](README.md) · [复跑与施工](EXECUTE.md) · [十批完整合同](../STARCORE_R34_4_FIELD294_REV16/BATCHES.md) · [逐项原证据](../STARCORE_R34_4_FIELD294_REV16/audit/findings16.json)

每行链接到原始诊断和批次，列出的验证要求均未完成整机签收。候选组只覆盖相应文档中明确验证的路径。W02、W05 未修改生产入口，按原计划继续做保留库、旧程序和恢复联测。

| 原因与代码 | 责任卡 | 本轮材料 | 仍须实测及补做 |
|---|---|---|---|
| [DX01 按已签包的调用者、真实执行与消费原件决定旧功能处置](../STARCORE_R34_4_FIELD294_REV16/LEGACY.md#dx01) | [W01/A01](../STARCORE_R34_4_FIELD294_REV16/batches/W01.md#a01) | [测试取证 · trace](trace/NOTES.md) | 对比原签名物的静态入口与修后签名包，按期取首次请求、领取、冻结、结算及真实消费。无直接调用的旧类逐一验反射和框架入口。 |
| [DG01 统一 F17 与旧 MATCHING 的成员归属并逐笔对账](../STARCORE_R34_4_FIELD294_REV16/DIAGNOSIS.md#dg01) | [W01/A03](../STARCORE_R34_4_FIELD294_REV16/batches/W01.md#a03) | [局部候选 · report](report/NOTES.md) | 在原手机导出入口对 24 族、混合候选和未归属条目复算，区分成员引用与独立训练次数。 |
| [DG03 报告保留旧目录，新增对象与需求分页无模板上限](../STARCORE_R34_4_FIELD294_REV16/DIAGNOSIS.md#dg03) | [W01/A03](../STARCORE_R34_4_FIELD294_REV16/batches/W01.md#a03) | 待施工 | 让第 166 个对象及多页旧目录通过原导出、恢复和重读。故意断掉一页时必须明确缺失。 |
| [SV01 区分合法等下期与传输失败，校验退避和重新请求](../STARCORE_R34_4_FIELD294_REV16/SERVICE.md#sv01) | [W03/A07](../STARCORE_R34_4_FIELD294_REV16/batches/W03.md#a07) | [局部候选 · runtime](runtime/NOTES.md) | 主备端纯等待和混合 429、超时分别测，核下一次真实请求、预算、首见与落库。纯等待严禁签出预测。 |
| [SV02 逾期旧票据允许及时换发，避免旧唤醒压住新工作](../STARCORE_R34_4_FIELD294_REV16/SERVICE.md#sv02) | [W03/A07](../STARCORE_R34_4_FIELD294_REV16/batches/W03.md#a07) | [局部候选 · runtime](runtime/NOTES.md) | 在 Android 主队列压住旧回调，恢复时只允许一次有效领取，过期任务不能挤掉新目标。 |
| [SV05 每秒目标时槽、预算、端点物理请求和实际落库分列](../STARCORE_R34_4_FIELD294_REV16/SERVICE.md#sv05) | [W03/A07](../STARCORE_R34_4_FIELD294_REV16/batches/W03.md#a07) | 待施工 | 逐轮记录计划、允许、主备物理请求、限额和未发原因。源配额未证实前不得宣布每秒一次达标。 |
| [SV04 结算首次完成只通知一次，同时核对下一期请求](../STARCORE_R34_4_FIELD294_REV16/SERVICE.md#sv04) | [W04/A11](../STARCORE_R34_4_FIELD294_REV16/batches/W04.md#a11) | 待施工 | 在收据提交前后各杀一次进程。同一期只有一个终态、一次结算通知，下一期仍能领取。 |
| [OW01 验已结原件和镜像内容，缺回执不得退出恢复队列](../STARCORE_R34_4_FIELD294_REV16/OWNERS.md#ow01) | [W04/A12](../STARCORE_R34_4_FIELD294_REV16/batches/W04.md#a12) | 待施工 | 从真实闭合逐项重算已选、授权、结果和两个事件。逐项删件，必须恢复或隔离，禁止靠闭合行退出补偿。 |
| [OW02 延迟反馈按未确认工作公平推进，不能反复扫描已完成前八项](../STARCORE_R34_4_FIELD294_REV16/OWNERS.md#ow02) | [W04/A12](../STARCORE_R34_4_FIELD294_REV16/batches/W04.md#a12) | [局部候选 · feedback](feedback/NOTES.md) | 复测并发认领、坏首项、归档和积压，按事件、版本、租约和输出核唯一确认，不能阻塞下期冻结。 |
| [SV03 初始化期间不覆盖异类命令，投递失败不能标记成功](../STARCORE_R34_4_FIELD294_REV16/SERVICE.md#sv03) | [W04/A13](../STARCORE_R34_4_FIELD294_REV16/batches/W04.md#a13) | 待施工 | 冷启同时投送多种命令、模拟调度拒绝后重启，按各自代次证明去重、保序和恢复。 |
| [DG02 区分旧父代、专家、未绑定教师和持续故障，避免误恢复](../STARCORE_R34_4_FIELD294_REV16/DIAGNOSIS.md#dg02) | [W05/A16](../STARCORE_R34_4_FIELD294_REV16/batches/W05.md#a16) | 待施工 | 旧 ABI、教师缺件、暂时写阻塞各造一个真实分支，核首因、原父代与有效继任者。 |
| [DX03 旧学习器的同键异真值冲突和重启后完整状态逐次复核](../STARCORE_R34_4_FIELD294_REV16/LEGACY.md#dx03) | [W05/A16](../STARCORE_R34_4_FIELD294_REV16/batches/W05.md#a16) | 待施工 | 旧学习器在同一输入前缀、不同隐藏历史下恢复，比较下一步权重及预测，冲突不得覆盖旧状态。 |
| [OW05 旧链开关不得切断新研究入口、训练或已发生的反馈](../STARCORE_R34_4_FIELD294_REV16/OWNERS.md#ow05) | [W06/A18](../STARCORE_R34_4_FIELD294_REV16/batches/W06.md#a18) | [局部候选 · lanes](lanes/NOTES.md) | 开关观察 1439 与 1440 期及队列重启、菜单双击，强制只留旧任务和只留新任务，核四项共享职责及旧任务停用，不绕开用户停机。 |
| [EN01 训练窗口按依赖预检，纯开奖与需要赛前见证的程序分流](../STARCORE_R34_4_FIELD294_REV16/ENGINE.md#en01) | [W06/A19](../STARCORE_R34_4_FIELD294_REV16/batches/W06.md#a19) | [原报告复算 · history](history/NOTES.md) | 先消化写故障积压并回读提交，再测纯开奖任务与需绑定任务并存。缺任一原件不得把历史补算写成未来成绩。 |
| [EN03 训练初始化不得依赖验证结果，核滚动与开发首轮权重](../STARCORE_R34_4_FIELD294_REV16/ENGINE.md#en03) | [W06/A19](../STARCORE_R34_4_FIELD294_REV16/batches/W06.md#a19) | [局部候选 · train](train/NOTES.md) | 旧库升级核 V1 原件和 V2 新规则，按真实输入重算首冻、训练及验证摘要。杀进程后数值、恢复和新模型实际消费均须一致。 |
| [DG04 诊断对象关联实际能力需求并区分共享故障与单项原因](../STARCORE_R34_4_FIELD294_REV16/DIAGNOSIS.md#dg04) | [W07/A20](../STARCORE_R34_4_FIELD294_REV16/batches/W07.md#a20) | 待施工 | 以 165 对象证据表逐个绑定真实报告处方和责任消费者。无原始关联的 153 项只作待证建议。 |
| [EN04 分子目录增长不重复使用旧来源，位置和号码独立覆盖](../STARCORE_R34_4_FIELD294_REV16/ENGINE.md#en04) | [W07/A20](../STARCORE_R34_4_FIELD294_REV16/batches/W07.md#a20) | [局部候选 · molecule](molecule/NOTES.md) | 不同导入进度和位置重放，确认每个槽位保留原件、后续来源继续推进，不把跨位置复制认作新机制。 |
| [MX05 分子及原子来源按有效压力与遍历游标开放探索](../STARCORE_R34_4_FIELD294_REV16/MATRIX.md#mx05) | [W07/A20](../STARCORE_R34_4_FIELD294_REV16/batches/W07.md#a20) | [局部候选 · molecule](molecule/NOTES.md) | 逐族核新来源、退役、已物化与未用池，另外验超出固定轮数和槽位的持续探索。当前仅修同族取源重复。 |
| [OS01 多轮开放结构搜索、重复粒度、断点重建及后段对照](../STARCORE_R34_4_FIELD294_REV16/ASSEMBLY.md#os01) | [W07/A20](../STARCORE_R34_4_FIELD294_REV16/batches/W07.md#a20) | 待施工 | 在生产工厂登记超出现有模板的新关系图，按实际输出行为去重，重启后生成下一轮并在独立未来与双亲比较。 |
| [DG05 资格失败按独立窗口完整归因，再转可执行的改造](../STARCORE_R34_4_FIELD294_REV16/DIAGNOSIS.md#dg05) | [W07/A21](../STARCORE_R34_4_FIELD294_REV16/batches/W07.md#a21) | 待施工 | 把资格拒因交到真实研究任务，按失败域定向产生结构子代。缺输入、模型问题、资格不足三者不得互换。 |
| [EN02 教师择优先核共同见证，保护仍可用的旧组合](../STARCORE_R34_4_FIELD294_REV16/ENGINE.md#en02) | [W07/A21](../STARCORE_R34_4_FIELD294_REV16/batches/W07.md#a21) | 待施工 | 构造最新教师不具备交集且次新合法，按冻结时可见区间回退选取。不能移动截止或用后来生成的教师。 |
| [MX01 迁移规则先验可用再分页，次选规则获得实际应用](../STARCORE_R34_4_FIELD294_REV16/MATRIX.md#mx01) | [W07/A22](../STARCORE_R34_4_FIELD294_REV16/batches/W07.md#a22) | [局部候选 · family](family/NOTES.md) | 重启后分页、旧游标、坏首条、换修订、满容量、未消费子代和多父代复测。不同掩码不直接算新家族。 |
| [MX02 历史和赛前条件矩阵固定同源样本和掩码](../STARCORE_R34_4_FIELD294_REV16/MATRIX.md#mx02) | [W08/A23](../STARCORE_R34_4_FIELD294_REV16/batches/W08.md#a23) | 待施工 | 将相同历史、相同截止和掩码分别送入训练与预测，两端矩阵向量、分母及缺失标记逐格比较。 |
| [MX03 过期配对隔离并补档，后续完整双亲继续推进](../STARCORE_R34_4_FIELD294_REV16/MATRIX.md#mx03) | [W08/A23](../STARCORE_R34_4_FIELD294_REV16/batches/W08.md#a23) | 待施工 | 过期父代缺件时先隔离并继续查下一条完整记录，核双亲覆盖和消费绑定。缺件不得构造代用值。 |
| [MX04 轴顺序、支持、单位及真实取值必须一起验证](../STARCORE_R34_4_FIELD294_REV16/MATRIX.md#mx04) | [W08/A23](../STARCORE_R34_4_FIELD294_REV16/batches/W08.md#a23) | 待施工 | 交换轴顺序及数据列，按轴名对齐后结果应一致。重复轴、缺轴、跨版和仅移动标签均须拒绝。 |
| [UI01 多折线颜色、图例和点选按真实系列区分](../STARCORE_R34_4_FIELD294_REV16/RENDER.md#ui01) | [W08/A25](../STARCORE_R34_4_FIELD294_REV16/batches/W08.md#a25) | [局部候选 · charts](charts/NOTES.md) | 在窄屏及平板分别点击第 1、12 条序列，核图例、颜色、点值和证据。确认所有 47 个图标空态也可见。 |
| [UI02 校准的支持、预测、损失及零值可见可追溯](../STARCORE_R34_4_FIELD294_REV16/RENDER.md#ui02) | [W08/A25](../STARCORE_R34_4_FIELD294_REV16/batches/W08.md#a25) | [局部候选 · charts](charts/NOTES.md) | 校准图真实的零值、缺分母、低支持、取消与损失量都在实际 Android 画布及详情核验。 |
| [UI03 各统计页按必需依赖读取，开奖超时不能连带清空](../STARCORE_R34_4_FIELD294_REV16/RENDER.md#ui03) | [W08/A25](../STARCORE_R34_4_FIELD294_REV16/batches/W08.md#a25) | [局部候选 · charts](charts/NOTES.md) | 模拟公共开奖读取超时，八项不依赖者各自读取并独立观测错误。其余四项恢复后应使用同一代次。 |
| [UI04 T09 保留 CPU 毫秒与份额语义，T01 稳定分页](../STARCORE_R34_4_FIELD294_REV16/RENDER.md#ui04) | [W08/A25](../STARCORE_R34_4_FIELD294_REV16/batches/W08.md#a25) | [局部候选 · charts](charts/NOTES.md) | T09 逐点核 CPU 毫秒、积压与份额，T01 并发增删数量相同仍须靠同一快照翻页，不能重复和漏项。 |
| [UI05 P15 代际提升读回完整验证列，合法确认能正常绘制](../STARCORE_R34_4_FIELD294_REV16/RENDER.md#ui05) | [W08/A25](../STARCORE_R34_4_FIELD294_REV16/batches/W08.md#a25) | [局部候选 · charts](charts/NOTES.md) | 用真实已验证的父子对照绘制 P15，校验据版本、样本、点击和数据恢复，不得用空值代替冲突。 |
| [OW03 实际出手、已结、影子与正式频率按同一部署日历重算](../STARCORE_R34_4_FIELD294_REV16/OWNERS.md#ow03) | [W09/A28](../STARCORE_R34_4_FIELD294_REV16/batches/W09.md#a28) | [局部候选 · stats](stats/NOTES.md) | 复核同一时刻主页、报告与图表。短窗、启用全日历、合格机会分别给分母。待结只计实际出手，不进胜率。 |
| [OW04 交易重放与正式结算按完整身份同判，半匹配拒绝](../STARCORE_R34_4_FIELD294_REV16/OWNERS.md#ow04) | [W09/A28](../STARCORE_R34_4_FIELD294_REV16/batches/W09.md#a28) | 待施工 | 用半匹配、旧别名、重复行和精确收据缺失做回放与结算一致性测试。任何歧义都须停止正式写入并保留证据。 |
| [DX02 旧模型比较与遍历顺序解耦，同批输入同一结论](../STARCORE_R34_4_FIELD294_REV16/LEGACY.md#dx02) | [W09/A29](../STARCORE_R34_4_FIELD294_REV16/batches/W09.md#a29) | 待施工 | 反转旧候选顺序并打乱同分项，结果须可重复。比较共同期历、下界和后续效果，无增益保留对照。 |
| [CV01 165个原对象绑定各自输入、消费与独立证据，禁止通用计数冒充](../STARCORE_R34_4_FIELD294_REV16/COVERAGE.md#cv01) | [W10/A30](../STARCORE_R34_4_FIELD294_REV16/batches/W10.md#a30) | [验收程序 · audit](audit/NOTES.md) | W10 每个对象使用本批真实三角色原件；核时序、负例与跨期同一后代。合成数据仅验证校验器自身。 |

## 生产改动与检验入口

文件名相对 296 的应用树。补丁为一套连续集成测试候选。每批正式施工只移植归属该批的改动，再针对实际提交重新生成身份。共同文件与旧发布身份不可整份覆盖。

| 批次 | 修改说明及反测 | 文件 |
|---|---|---|
| W01 | [report](report/NOTES.md) · [测试](report/test.py) | 改 <code>CapabilityRuntimeEvidenceR33.java</code> |
| W03 | [trace](trace/NOTES.md) · [测试](trace/test.py) | 改 <code>R344B04RealtimeNativeTest.java</code> |
| W03 | [runtime](runtime/NOTES.md) · [测试](runtime/test.py) | 改 <code>ApiClient.java</code>、改 <code>AutoFetchService.java</code>、改 <code>ServiceLoopTicketR341.java</code> |
| W04 | [feedback](feedback/NOTES.md) · [测试](feedback/test.py) | 改 <code>ResearchCompactLabelR906.java</code>、改 <code>ResearchOrchestratorR906.java</code>、增 <code>ResearchOutboxDrainR906.java</code>、改 <code>SettlementOutboxR906.java</code> |
| W06 | [lanes](lanes/NOTES.md) · [测试](lanes/test.py) | 改 <code>ResearchLearningContinuityR912.java</code>、改 <code>ResearchPredrawCaptureR923.java</code>、改 <code>SettlementPostCommitSidecarR909.java</code> |
| W06 | [train](train/NOTES.md) · [测试](train/test.py) | 改 <code>FrozenCandidateAdapterR958.java</code>、改 <code>DevelopmentProductionCP12.java</code>、改 <code>DevelopmentTrainerCP9.java</code>、改 <code>RollingFrozenPublisherR343.java</code>、改 <code>RollingLearnerR343.java</code> |
| W07 | [family](family/NOTES.md) · [测试](family/test.py) | 改 <code>AtomPublicationStoreR31.java</code>、改 <code>EvolutionLoopR27.java</code>、改 <code>ResearchConsumptionStoreR31.java</code>、改 <code>ResearchContextR30R1.java</code>、改 <code>RuntimeR27.java</code>、改 <code>TypedGenerationRuleR342.java</code>、增 <code>TypedRulePageR17.java</code> |
| W07 | [molecule](molecule/NOTES.md) · [测试](molecule/test.py) | 改 <code>ModernFamilyFactoryCP12.java</code> |
| W08 | [charts](charts/NOTES.md) · [测试](charts/test.py) | 增 <code>ChartHeadingR17.java</code>、改 <code>ChartPageReadR34.java</code>、改 <code>ChartsActivityR83.java</code>、改 <code>ChartsRepositoryR27.java</code>、改 <code>ChartsRepositoryR83.java</code>、改 <code>ResearchTablesActivityR31.java</code>、改 <code>ResearchVisualDataR82.java</code>、改 <code>ResearchWorkbenchActivityR30R1.java</code>、改 <code>ResearchWorkbenchRepositoryR30R1.java</code>、改 <code>ResearchChartViewR82.java</code>、改 <code>ReportChartsR30.java</code>、改 <code>ReportSnapshotR30.java</code>、改 <code>ResearchFrameBoundR30R1.java</code>、改 <code>ResearchMeasureProjectionR31.java</code>、改 <code>ResearchTableAdaptersR30R1.java</code> |
| W09 | [stats](stats/NOTES.md) · [测试](stats/test.py) | 改 <code>DbStore.java</code>、改 <code>MainActivity.java</code>、改 <code>Models.java</code>、改 <code>ReportReadContextCP4.java</code>、改 <code>UiFormatter.java</code> |
| 每批另核 | [依赖身份](patch/identity.json) | 改 <code>semantic_manifest.json</code>、改 <code>ResearchSemanticsGeneratedR967.java</code>、改 <code>r82_training_invalidation.json</code>、改 <code>research_dependencies_r967.json</code> |

## 除 34 项外还须保留的工作

[W02 数据与空间](../STARCORE_R34_4_FIELD294_REV16/batches/W02.md)核查热开奖 5,000 期上下界、在途保全、数据库忙、物理回收和连续导出。不得以删库达标。[W05 旧资产与恢复](../STARCORE_R34_4_FIELD294_REV16/batches/W05.md)按精确输入、历史水位、模型身份及消费回执验证，隔离旧 ABI 和无效父代。其它 1,504 个验收键中的继承项由各卡继续承担。此处 34 个编号属于上述总集。
