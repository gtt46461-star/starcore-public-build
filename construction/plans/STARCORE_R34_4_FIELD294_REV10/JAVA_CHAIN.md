# 296 应用的业务主链、逐 Java 文件对照与验收

修订 9 对此部分的补正见[本版施工与核验](CONSTRUCTION_ORDER.md)。

修订 8 增补的已核事实、施工边界和反例见[当前合同](ROLE_EVIDENCE.md)。

本节适用应用提交 `3d1743718be7905fd700856f6a336e26afe9f7c9`。固定对象是“每个已确认开奖产生本期结算义务，同时为下一期提出赛前分析请求”。两项工作各有事务及截止点。研究从已确认的业务事件接受义务，产生具备来源、可复算的训练输入和候选。候选获得独立证书、完成部署后，才由正常赛前入口提出真实动作。UI、诊断和报告各从有归属的结果读取，后台关闭页面仍应推进。

## 已从源码核对的实际入口

以下行号相对 `app/src/main/java/com/ethk3/novaonepro/`，类名后标出方法或调用点。路径带子包时写出子包。报告为 294，下面是 296 的静态源码，最新实现的现场效果需要下一份报告。

| 环节 | 可定位的源码 | 对接与签收 |
|---|---|---|
| 启动和抓取 | `app/src/main/AndroidManifest.xml` 声明 BootReceiver、ServiceWatchdogJobService、AutoFetchService；`AutoFetchService.java:1917` onStartCommand，`:3089` runFetchChannelOnce，`:3372` handleLatestDrawAfterSave | 记录服务代次、权威奖期、来源哈希、实际落库与独立回读时刻。前一次网络回调晚到应被代次检查挡住，过期历史可补档，不能触发已开期的赛前动作。 |
| 当期结算与下一期分析分开调度 | `AutoFetchService.java:3417` 和 `:3422` 把已开奖送结算调度，`:3420` 新开奖送下一期分析，`:3427` 同期开奖重复读亦会检查缺失请求；`:3505` queueConfirmedSettlementR57 | 相同 draw 重放、两个回调并发、服务重启，都应该重新找到既有义务。观察两路各自收到的键，避免后台被 UI 投影或研究写者挡在下一期截止之后。 |
| 请求、租约与冻结输入 | `AutoFetchService.java:4124` postAnalysisForIssueR36、`:4178` submitAnalysisRequestR36、`:4260` runAnalysisRequestR36；`AnalysisRequestStoreR36` 的 ensurePending、claimDetailed、readBoundInput | 沿用 game/target、base、requestHash、lease/generation、deadline 和 historyHash。重启优先重读已绑定输入。冻结输入必须胜任全部必经模块，A09 覆盖真实 13、14 期反例。 |
| 赛前计算 | `AutoFetchService.java:4397` → `V51AutoFetchBridge.java:29` → `ProductionPredictionDispatcherR815.java:50` → `V51RuntimeOrchestrator.java:20` | dispatcher 管控运行和输出合同。生产正式编排只从该入口进入。用只读研究算子生成条件分布、固定单位置 K3 动作或依法弃权；计算输入必须截至冻结点。 |
| 正式裁决 | `V51RuntimeOrchestrator.java:329` → `DecisionGateEngine.java:11242` decideV51B12 → 原有拒绝和证书验证；`V51RuntimeOrchestrator.java:333` 在 BET 分支复验 | 授权结果只能由这个门返回，解释函数读取原裁决。训练、影子、图表、证书签发、后台和手动研究均无单独写 REAL 的权限。有证但无适用部署、有证但过期、有部署但权重或预测缺失都走既有拒绝。 |
| 正式结果落库 | `V51RuntimeOrchestrator.java:414` 附近保存 prepared，`:425` 与 `:568` 分别是正常和恢复提交；`V51Repository.java:409` commitCanonicalBundleVerifiedR368 | 两条提交入口在同一事务实现汇合，预先计算后执行短写；租约、已开奖、目标、证书及冻结哈希以现有事务检查为准。事务回执丢失先重读，验证同一目标只有一个正式冻结。 |
| 精确结算与学习投递 | `SettlementCoordinatorR815.java:255` → `SettlementEngine.java:108` executeFromCoordinatorR815；`:165` 冻结观测、`:168` REAL、`:199` 写义务终态；`r952/PostSettlementResearchLoopR952.java:11`、`:42` 负责已提交事件到 POST_TRAIN 的创建、消费 | 用相同已开 draw、目标和事前冻结，验证一次合法 REAL/SHADOW 结算和一次适格研究输入。无冻结保存漏期理由。把派生研究投递失败注入事务之后，已确认结算必须能重读，派生义务可独立重试。 |
| 研究调度、产消和返回主链 | `AutoFetchService.java:2630` 建立 `strategyv2/RuntimeCoordinatorR26`，`:4789` 判研究所有者，`:4794` capture 入口遇既有 owner 唤醒，`:5954` 附近重复 tick 让出共享表；`strategyv2/RuntimeCoordinatorR26.java:1027`、`:1029`、`:1082` 训练、反馈及连续性调用 | 使用现有任务、持久化游标、每候选训练义务与单次反馈去重。原子和分子→特征→候选编译→历史开发→逐期独立预测与结算→验证/淘汰/新子代→独立资格与部署→回到赛前裁决。记录每段唯一产物、来源、消费者和等待/拒绝原因；A17—A29 执行细节仍适用。 |
| 观察、报告和显示 | Manifest 将 ReportExportServiceCP4 放在 `:diagnostics`，声明 DiagnosticReportProviderR923、ReportSchemaSourceProviderR335 等；图表和表页有独立 Activity | 报告从同 job 固定快照读取。研究图读取可证明产消的同域数据，导出、分享和查看的成功失败分别验收。报告或图表异常不得改变预测、交易或结算。 |

行号链接的固定起点为[已审应用源码](https://github.com/gtt46461-star/starcore-public-build/tree/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro)。主链不能串行等待全部研究、后台回补、报告和图表；这些工作分别在自己的资源预算内履行对应义务。遇资源不足时保留明确的期间欠账，按原输入和游标恢复。

## 一个结果只有一个有权写入者

1. W03、W04、W09 联合列出分析请求、正式冻结、授权、实际出手、同目标结算、研究投递各自的现有 SQL 表、唯一键、事务调用者和进程。审查所有写这些表的直接 SQL、通用 `insert/update/execSQL`、迁移与恢复入口，保留既有带 fence 的委托路径。新增 writer 必须回到原 owner；UI/报告/归档进程只获取允许的业务读视图。迁移在版本事务内改结构，禁止产生新期出手。
2. 在隔离工程库通过普通服务触发一次完整序列，把 API 输入、持久开奖、下一期请求、截止前冻结、授权结果、开奖、结算、学习回执按键关联。分别注入重复回调、越代回调、截止后历史回补、提交成功但回执丢失、数据库忙、已撤证、研究端重放、UI/报告同时导出。每个原键最多一个有效结果、每个消费只计一次、错误方不产生 REAL 或伪标签。对无合法结果保留真实拒绝及机会分母。重复的 `handleLatestDrawAfterSave`、单飞 retry、prepared 恢复都是此项检查对象。
3. R26 持有共享研究任务时，旧 capture/tick 只能唤醒或让出；显式模拟 owner 开始、停止、恢复和并发 wake，验证共享表同一任务键不存在第二次训练或重复子代。保留独立的存储维护时间片。用户退出页面时采集同源业务水位；心跳本身无法完成这条验收。
4. 校验 `app/build.gradle` 的版本、源集、运行时生成身份，模拟签名覆盖安装和不丢历史迁移。构建时记录合并 manifest、生产编译源文件、生成源码摘要、DEX 归属。签发前核归档用源、Android 替身、测试注入入口和测试证书均未成为运行时真实决策通道。

## 逐文件范围与复核方式

固定 Git 树中识别 **4259 个**原始文件名以 `.java` 结尾的文件。统计直接消费 Git 的 NUL 分隔记录，包含非 ASCII 路径。两份压缩表解压后为 UTF-8 TSV，可用电子表格筛选。

| 范围 | 个数 | 在方案中的用途 |
|---|---:|---|
| app/src/main/java | 1408 | 生产代码逐文件绑定源码身份、复核批、直接类型引用、入口线索及取证要求 |
| 已跟踪、Gradle 纳入 main 的生成 Java | 1 | ResearchSemanticsGeneratedR967；构建时重新生成校验 |
| app/src/test/java、androidTest/java | 199 + 179 | JVM 与设备测试，各核工程场景 |
| verification 中单独拷入 androidTest 的 RawUpstreamHarnessR932 | 1 | `app/build.gradle:213`、`:217`，仅供测试源集 |
| 历史方案和归档、工程工具、其他验证代码 | 741 + 294 + 1436 | 保全可追溯原件，按作用域使用 |
| 未跟踪的编译生成物 | 单列 | `app/build.gradle:237`、`:294` 及构建脚本生成 R967、BuildSourceIdentityCP12 等。AGP 还会生成 BuildConfig 等；不将这些额外生成物重复计入跟踪文件。 |

- [生产文件台账](audit/java_inventory_app.tsv.gz) 逐行包含文件路径、Git blob、稳定行 ID、责任批、原卡、manifest 属性、类型引用入边/出边、最短前驱、未接入线索的专门处置和待取证状态。[其他源码台账](audit/java_inventory_other.tsv.gz) 逐行含路径、blob、所属集合及使用方式。[复算汇总](audit/java_inventory_summary.json)
- `CARD` 是原方案显式落点，共直接覆盖 100 个生产 Java 文件。`REVIEW_ROUTE` 是按符号名称给出的复核分工，仅用于定位负责批及场景；跨域基础类交 W10 追到实际调用者。`EXCEPTION` 是逐名审过公开方法后登记的专项分工，含具体接收方。`BUILD_SOURCE` 按生产生成物核验。分工不能证明这份源码负责全部同名业务。
- `type_refs_out/in` 是源码去除注释、字符串及 import 声明后按同包、显式/星号导入及全限定类名解析的 **9986 条文件级类型引用线索**。`manifest_prev`、`service_prev` 是从 27 个已声明组件、或仅从 AutoFetchService 出发的最短前驱 ID；0 表示入口，空表示没有找到，沿前驱可回溯。manifest 可追到 1277 个文件，仅服务可追到 1274 个。112 个生产文件无入边。这里包括参数/返回类型、字段类型等；内部类、多顶层类型、静态导入、反射、SQL/注册名、资源/XML、JNI、接口分派和条件禁用会使线索有偏差。294 的检测没有逐类执行轨迹，1409 行均保留待按角色取证。
- 在方案目录执行 `python3 tools/java_inventory.py --source /path/to/repo`，程序从指定源码和固定 Rev5 Git 对象重算两份表的每个单元格、两个方向的边、每条分工、所有 blob 及汇总，逐行内容等值才通过。分支移前后先追加新树的新增/删除/内容变更清单与实际源集，保留原基线。
- W01 以 `id + blob + scenario` 建发行验证台账。每批填实现者核过的角色、入口/调用者、实际接收者、输入/输出键、现场或工程范围、测试原件哈希。W10 对所有生产行核销：运行功能交正常入口的计算与消费原件，纯函数交其调用处的已知输入输出，接口/DTO 交实际编码、传递、解码方，UI/按需功能交各自触发场景，迁移/保全交相应版本真旧库或等价有数据夹具，已退役交替代 owner 及旧入口拒绝反例。相同产物可支持多行，须逐行指明它见证哪次调用或字段。普通无数据状态、未覆盖、用途未定、只有引用都不能签成已验。工程探针限测试构建，避免在手机热路径给每个 Java 方法永久写日志。

## 132 个缺少 manifest 静态路径的专项接线

这些文件逐名写入生产台账的 `exception_policy`、`receiving_port_to_test` 和 `review_waves`。接收方是施工需要验证的边界。一项能力若已有等价在役实现，优先从现有消费者取证。仍缺必要功能时，在原 owner 增加同合同适配，把等价性、事前可见性、明确接收者和负例一并提交。每一行都要落到“已受控使用、兼容映射到在役实现、或有明确依据的退役隔离”的实证，原计划不能凭文件存在删减数学功能。

| 专项 | 逐文件施工和验收依据 |
|---|---|
| DIAG、PROJECTION | 逐个核旧指标/面板与现役快照的字段、来源、单位、空值；保留已向用户提供的语义，在原报告/工作台读回，覆盖空集、已有历史和并发导出。 |
| MAINT、RESTORE、TIMING | 用非空数据库、原哈希、旧 ABI、缺件或旧代次走对应恢复/调度入口。成功有事务和消费证据，拒绝不丢原件或挤占赛前时隙。 |
| LEGACY_OWNER、RETIRED | 老 R35 结算、冻结、调度和旧 Provider 按职能比对当前 owner，避免启动第二写者。例如 MutationPolicyR952.propose/proposeNovel 在 296 明确抛出 RETIRED_CP12_MUTATION_GRAPH_OWNER；验其拒绝和 MutationGraphCP12 的真实接替、谱系及子代训练，旧 DTO 单独验证回读。 |
| FEATURE、MODEL、FAMILY | 如 CrossPositionAssignmentResearchEngine 的位置互斥/碰撞特征、ResearchModelCandidateRuntimeR811 的小网络/注意力、ResearchIdeaFoundryR906 的创意来源，逐个在训练用同截止、同输入上比较原计算和在役算子。可用者通过原候选编译/开发训练登记为可选机制；输出须有损失/消融、行为差异及后续消费。禁用直接改候选分数或事后改真账本的旧接口。 |
| GRAPH、COUNTERFACTUAL | MoleculeGraphR952 的 add/compile 有不可变节点与环检测；先核 MoleculeCompilerR952/CandidateCompilerR952 的现有入口，对有环、缺原子、跨截止与可运行 DAG 各测一次。CausalValidationEngineR952.evaluate 接受汇总只给相关结果；evaluateMeasured 读取配对反事实行，须记录真实干预窗、负对照和后续研究动作，不能据汇总签出因果或证书。 |
| QUAL | 覆盖候选概率、预注册、独立留出、校准、多次比较、风险、证书、部署和多指标保留。CertificateEvaluatorR952 是只读门；ParetoArchiveR952 的 put 必须交现有开发评估 owner 用同域指标对账，避免另起资格库。由现役批准者消费并返回原本的合格/拒绝，再经唯一 DecisionGate，保留所有对照的开发与 Future 边界。研究程序独立入口（例如 QualityExperimentR341.main）以等价合同和离线用途验收，不把 main 强塞进服务。 |

此核销要求针对真实能力有效。将 1409 个类强行实例化、全塞进每一秒轮询，既破坏后台时限，也不能验证算法和用户实际功能。每项在它应当触发的路径上计算、传递、恢复或明确拒绝，才有可重读的结果。
