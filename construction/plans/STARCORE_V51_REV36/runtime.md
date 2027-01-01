# S00–S01、S07　接入与运行契约

## 1　唯一所有者和输入协议

应用主目录 `app/src/main/java/com/ethk3/novaonepro/`。开工使用 anchors.json 指定的文件路径和符号回到实际应用头。行号只给定位线索。先画从入口到事务及读回的实际调用链，每条边列调用方法、线程、读写对象、来源、提交边界、观察点、失败去向。旧名称迁移时落实际命中点和上一版对比。主业务已存在的职责不得再建一套替身。

|职责及原入口|工作与唯一落点|失败路径与复查|
|---|---|---|
|AutoFetchService、BusinessReconcilerR36、现有 HTTP 与 SQLite 所有者|使用当前调度、滚动配额和并发数限制，约每秒检查一次，共用在途响应，按真实 GET 开始到完成计占用。权威日历补齐遗漏的机会，首见时间写后不改|断网、旧期重送、拒写重试不能重开首收时钟。分别报请求、原始到达、验证、落库。不得靠界面刷新启动|
|AnalysisRequestStoreR36、AnalysisSealR35、V51RuntimeInputR36、StageClock|绑定日历键、来源、修订、水位、身份、模型和配置。正式走业务库，研究用已有影子时钟|非同源、低历史、错顺序、过期、发布时间不早于冻结、时钟跳变均保留首拒。重启核会话和所有者|
|V51AutoFetchBridge → ProductionPredictionDispatcherR815 → V51RuntimeOrchestrator.runR36|保留既有正式执行顺序。新影子臂独立读取同水位不可变输入。使用封存副本、单步增量、固定预算|无连续历史禁止伪造，背景错过不能补填主线，原系统有效对照不被影子拖住|
|DecisionGateEngine.decideV51B12、V51Repository、CanonicalAckR35|只走已存在的真实授权和正式事务。决策、受理、及时持久确认、原票回读、显示、真实已结分别取证。每游戏每目标最多一项独立正式行动|系统过门才能写正式，拒绝有原因。晚确认保留真实动作并禁止重发。禁止用事后影子票转正式|
|SettlementCoordinatorR815、SettlementEngine、PostQueueR24|权威结果到达后结算原票，再为消费者发布幂等任务。报告进程只读|冲突保留两版来源，冻结受影响链，按修订冲销和重建。重启按提交水位继续|
|ShadowPipelineR35、TrialPipelineR35、TrainingPagesR24、KernelExecutionR35|受控工作池处理原始样本、逐代公式比较、训练和发布，输出进入后续推理、有现实消费凭据|列每一级进入、成功、拒绝、待办及最老年龄，未被引用不算生效|
|ReportExportServiceCP4、ChartsActivityR83|沿用旧捕获入口及表结构，加 reporting.md 与 source_audit.md 两组成员。消费者读冻结投影|任一新扩展损坏不能发新版成功，保留上次成功指针和旧版读取路径|

### 时钟

令 T 为目标计划时间，P=T−60000ms，O 为上期权威开奖时间。按 LiveWindowR35.java 第 12–14、35–38、65–85 行及 research/slowstage/StageClock.java 第 694–701 行核游戏、相邻性和 |O−P|≤999ms。D=min(P+5000,O+5000)，有更早业务封盘时再收紧 D。C=min(P+4000,D−1000)。保留 O+60000 的原期间身份，五秒判定使用单独的 D。上期收取、请求均须 ≥max(P,O) 且 <C，历史行按各自起点逐一核，所有输入和模型发布确认严格早于实际冻结，冻结≤C，正式持久确认≤D。等于 C 到达禁用。影子 BACKGROUND 截止 T−5000，输入仍严格早于冻结，严禁混成早线。账面用墙钟，耗时另用单调时钟，记录启动会话及两钟差。历史只有首见代理时，在报告明确标记。回放同时给出零额外延时及实测延迟分布，不能由首见推算手机已经提交。权威首个可验证接收到结算持久确认目标 ≤1000ms，还须单独报相对计划和实际开奖的总延时。所有延迟列 p50/p95/p99/最大值、有效分母、失败和超时数。冷启动和缺输入计入日历。

正常计划在 P 前建立并持久确认。StageClock.java 第 778–794 行支持冷启于 P 后建计划，保留原行为。记录 PREPLANNED、COLD_RECOVERED、MISSED 及实际时点。提前布置失败的冷启目标不能列入提前准备成功，不能临时挑试验，也不重开 D/C。ShadowPipelineR35.java 第 54–58、84–96、101–125 行有帧与动作两次独立确认。CanonicalAckR35.java 第 50–74 行校验业务事务结束、返回、读回、启动身份及双钟。业务计时仅 DURABLE 且双钟都满足截止才记及时，LEGACY 可兼容读取但不算五秒成功。偏差与漂移保留原边界。权威交易存在而 ACK 未观察到时继续按原交易结算，保留观察缺失，禁止再发。

反例 O=P−999 时 C=P+3001、D=P+4001，恰在 C 首收拒绝。O=P+999 不顺延。开奖偏差 1000、两钟漂移 251、事务按时但读回晚 1ms 均不得计及时。原双钟漂移绝对值 250ms 恰好合格，仍需其余条件同时满足。历史连续性测试取 0、11、12、13、23、24、47、48、63、64、95、96、126、127、240、241、384、5000 和 5001。12–23 仅限已支持的研究，正式须满足旧版适用门和至少 24，报警及训练照各自更长门。G6 需要 127。禁止以填零扩足。冻结时核模型父链、有效样本水位、发布确认、训练截止、校准与有效期。早线成功包括 PASS，只有明确 MISSED 才能用背景。都缺时登记缺因。单步投影须上期相邻、有预封动作、当时见到的输入与已确认回执相符，父版只差该笔且没有更早待办，投影只在私有副本做，后台仍消费一次。原单步投影只适用于旧接口允许的单笔反馈，不把 G6 的多头分批更新拆成临时单步。任一校验失败退回可用旧模型或拒绝，保留独立无投影对照。

### 原始候选、正式裁决和受理

P0_PROPOSAL 取 V51RuntimeOrchestrator.java 第 217–249 行已有 rankOne、selectedHitP、原策略身份及摘要，经事前锁定且有可核验时刻后供独立配对。冻结时间不可倒推，若输入可见时刻不早于该研究帧冻结或尚未取得原件，登记 PARENT_NOT_READY，跳过当期依赖它的预测头。P0_DECISION 为唯一裁决，不等于已有交易。P0_FORMAL 取业务库实际受理的原票和确认，真实中失只在权威结算后计入。严禁从最终是否受理反推、补造原始提案。影子任务不能延迟原事务，任一阶段缺件都须分层计数。

保留 V51RuntimeOrchestrator.java 第 651–682 行 UnifiedResearchChoiceR932.freeze → CertifiedPredictionR974.prepare。新图沿原 R27 适配路径，由 strategyv2/MainlineFreezeProofR31.java 第 262–287 行及 MainlineAdapterR31.java 第 15–32、62–92 行核原票、状态、时间、证书、选择和授权。经 V51RuntimeOrchestrator.java 第 254–276、310–316、413 行执行候选评估、裁决、提交前复核与原事务。V51CandidateRealGateR915.java 第 35–51 行拒绝无证明的原始分，第 83–113 行还核正式身份及编译契约。DecisionGateEngine.java 第 11254–11365 行保留原控制通道和 RealConsentR24 等原保护。V51BuildManifest.java 第 53–57、362–369 行的候选受控资格不证明实际出手。不得改写 PROVEN 标记冒充统计成立。

逐期记录原始拒绝码以及首个发生阶段，区分 NO_QUALIFIED_MODEL_PROOF、无原件、无授权、证书过期、重复、已有未结、非正式身份、接任回退、提交失败和读回超时。即使一项先拒，后续未评估项也须标为未评估，禁止伪填通过。对照合格夹具、选中号被替换、证明摘要不符、撤权和重试。正式构建无测试授权入口。

## 2　实际新增接口

在根包增 V51FrozenAdapter、V51TicketCodec、V51ResearchCoordinator、V51OpportunityAudit，策略包增 learning.md 指定的解释、繁衍与网络类。已有等价职责时用原实现作为唯一后端，新增接口只做类型约束和调用，不得再抢锁或自建服务。逐个列出落地的类、方法、调用者、消费者及测试。

1. `onFrozen(FrameRef, Map<Arm,Proposal>)` 在帧确认后读取已封输入生成同源提案，锁定动作并取得独立返回回执。输入不能在帧冻结后再补入。FrameRef 含游戏、协议、seq、issue、lane、会话、数据与历史摘要、状态水位、末次可见、截止、实际冻结、模型摘要、版本和发布时间。Proposal 取锁时动作、来源、位置、三号、100 格概率引用、预报头及理由。空提案也要记录。主链正式行动从原库回读，不由此入口下单。
2. `onCommitted(ReceiptRef)` 读取原结算已提交事件，主账有权威事实。稳定键是 scope（绑定游戏、协议、构建和来源）、原点、目标、lane、arm、原动作身份、修订、消费者、模型谱系和预测头。receiptId 绑定来源和结果摘要。重复同物净写零，重复异物隔离，修订保留两版并从有效检查点重放。不得就地修改旧动作。未出手也可产生有合法预报时点的研究样本，不能算正式命中。
3. `drain(Budget,Checkpoint)` 从原队列取已成熟键，分离十位置标签与各时距配对标签。锁外出新版本，核父指针和样本水位，原子落消费回执。上游 ACK 是本阶段承诺，不能借用研究 ACK 当成业务已结。跨库用业务已提交事实的可重扫投影和唯一幂等键，禁止假定跨文件同一事务。影子消费后若游标尚未推进，重读既有回执，查同摘要才前进。
4. `observe(Cut,Scope)` 只读汇出输入至消费者的图。对选择后的真实引用保留 modelHash、formulaHash、frameId、eligibleCount、veto、selectedId、正式 actionRef 或拒绝。未知是证据状态。故障码是已知证据。所有拒绝有定位与再验证用例。

## 3　存储、并发与清理

零代种子无亲本，后代代数为其全部直接亲本代数的最大值加一。参考表拒绝篡改与覆盖，重试先查原键并验内容。生产的删除仅限保留期与引用核验通过的受控清理，禁止删除受保护的动作、未结与谱系。

ledger.sql 为可运行的**隔离参考**，由 ledger_test.py 验证，不在手机直接执行。v51r36_scope 是一次规则与构建登记。form 记录结构、代次和亲本。choice 是研究原票或主动 PASS。delta 是从已结到模型变化的投影。pointer 控制活动模型。evidence 保存阶段收据、缺件、未出、延迟和回退。真实扩展只供研究，正式状态查询原业务账。研究表接入现有 StageClock 所属影子数据库的版本化扩展，依 ShadowDatabaseR35、ShadowSchemaR35、ExactSchemaR35 注册预期对象与迁移，事务外锁只由原所有者持有。除非业务域实际缺少不可替代的回执字段，主库只读既有收据，不创建上述六表。主库确需增列时按 release.md 的同版本扩展执行。影子库与主库版本绝不混用。

- 新增锁票按 scope、seq、lane、arm 区分，生产投影以 lane 与原 arm 名的规范数组编码为复合 arm，保持每个键无歧义。动作与摘要必须同一影子事务，另留提交返回后的持久确认状态。信用更新只读合格终态。原子发布的模型文件已经同步、重读校验，本库短事务中先检查去重键，再按预期 parent 与 generation 条件更新一行指针，再写本批 delta 和 ACK。任一不符全部回滚。无更新时 before=after，单列原因。写入前后可中断重做，不得用 REPLACE 破坏旧事实。
- 调度按正式时限、结算、待确认、训练、繁衍、导出维护的次序让出资源。保留旧工作者上限，新增后台重任务同时最多 1 个。每 16 个样本或 25ms 到先者检查取消与时限，单条大网络内层也需按通道或时间块检查，重计算拆至能暂停的批边界。距关键截止 1 秒以内不启动新重任务。采集与正式事务不等训练。后台积压时合并重复请求，只延后可重算任务，保留真实结算和模型投递。负载守卫前后查 P99 和漏期，若新增路径造成旧测试的额外超时或漏期即回退该路径。
- 历史滚动 5000 期，禁止无限保留每代 100 格明细副本。共用不可变输入块，保留活动、父代、在途、续训、未结、争议、证书、报告快照和试验预算的引用。按原保留策略先快照、计引用、读回，再分批回收无引用对象。永久风险序号不可清零。未结不得为节省空间删除。超预算先限研究并出原因。以 5001、10000、30000 个合成日历期检查库、WAL、缓存、队列、临时包和峰值内存，保留区外无引用大对象不得随轮次线性累积。
- 对超过本机明细上限的观察区间，留逐日历轻量清单、跨界最后 249 票环及分段摘要，已封存的离线证据走受控归档，避免继续留超限训练原始历史。导出如果取不回完整观察段，不得截短起点，标明不完整，质量不通过。没有新数据时返回等待，禁止忙轮询或假装创造。

## 4　端到端自动化

在现有测试树新增针对上述接口的单元、仪器与恢复用例，保留正式受控身份。夹具通过可注入的日历、来源、授权替身和测试输出适配器，在测试构建内走真实生产决策、提交、结算、反馈、报告代码，全程禁外部真实行为。生产构建不得带测试授权或旁路。用一份可复现实验把冻结输入、旧模型票、新模型票、消费、更新、下一期首用、窗口、图表和导出串起来。至少覆盖一次合规正式模拟、一次明确拒绝、一个未结、一次更正、一次中途崩溃、一次升级、一次退化回退。真机可选。应用关闭后操作系统阻断或无可靠时钟时如实记录，禁止宣称后台永不断线。

全流程跑两遍空库与非空库，另注入延迟、旧请求、进程中断、存储满、丢包、跨日、乱序、重复修订、发布错版、模型坏块、同一天重复报告。线上每期必须有日历状态，影子也有候选或缺因。交易授权不由任何新增组件推断。最终只凭实际测试回执判定哪条链路通过，任何“预期可行”不能代填。

## 5　必须复现的接线断点与诊断输出

本节只细化 S01、S02、S04、S06、S07 的现有工单。代码位置均以 422 为基准。每项同时写入对应工单原件和原报告中的 V51_FINDINGS，沿用 reporting.md 的字段，不增章节、成员、写库进程或正式入口。每个范围分别给出计数、第一条未完成的键、最老等待时长、缺失证据、复验条件。运行明细以稳定唯一键分页，引用原有快照和已归档原件。无权威证据时 observed 的相应项为 null，不能退化为 0。

### 5.1　S01.1 先核实际入口和五组分析

1. 对照 AutoFetchService.java 4496–4536。历史不新鲜时只排当前结算、补历史并允许研究调度，禁止倒填旧目标。新鲜时调用 BusinessReconcilerR36.reconcile，第 12–65 行先检查既有唯一原票与原时限、持久化下一期合法请求并尝试提交，再将当前期交给 SettlementTaskStoreR36.handoffCurrentExactR914。不得将两段改成持有同一写锁的同步串行训练。BusinessReconcilerR35 的类注释不能指定本版生产所有者。S01.3 仍要求先有权威结算再派发该笔反馈。
2. 在 AnalysisRequestStoreR36.ensurePending、V51RuntimeInputR36.build、V51RuntimeOrchestrator.runR36、EngineEvidenceR35.commit、AnalysisSealR35.finalCheck、原提交读回分别采集同一请求的时间。记录 target、generation、request_hash、history_hash、attemptId、lease 代次及会话。不得将不同历史修订、重试及 app 升级拼成一次成功。开盘窗口、服务守护、内存退避、已提交未确认要单列。按 S01.1 分别统计应分析、成功、过期、终止、缺收据及仍在途。
3. 旧版审计基准 e60d20a39ad3fcd6173761779d892e885d47242a 的 AppConfig.java 148、V51RuntimeInputR36.freeze 和 V51RuntimeOrchestrator.java 57 允许 12 行，CycleRhythmEngine.java 1510 却要求 24 行。其 105–120 行把任一组失败归成 B05_EVIDENCE_BUNDLE_INVALID。因此 12–23 行是可复现的冲突区间，单一旧错误码无法确定某次的具体失败组。422 的 R36AnalysisHistoryPolicyR364.LIVE、运行入口 52–64 行均已有 24 行保护。保留 legacy 恢复和既有 12 行影子支持，不再把下限改回 12。
4. 422 的 EngineEvidenceR35.java 41–90 已分 WINDOW、TREND、BREAK、CYCLE、DRIFT 五组，先入事务再 requireValid。S06.2 从快照读取 r35_engine_evidence，按四键逐组左连接，校验组集合、valid、detail、checksum、state_hash、graph_hash、feature_contract、observed_at 与冻结水位。逐组留结果，首错按上述固定顺序取。未达到门槛、引擎实际失败、事务超时、所有者已换或事后没观测到要分列。缺行不能推定该引擎计算失败。失败事务不得靠另一次成功覆盖。ReportDiagnosticEvidenceR64 的旧投影未列某表时，新增只读分页查询原库快照，不能依赖摘要搜索不到就判零。
5. 验收注入 11、12、23、24 行，24 行时再分别损坏五组各一次、变更租约、使写入超时、重启重放。前置拒绝时五组标未进入。已运行时五组结果全部可查，失败不提交正式票。只有证据完整才进入下一门。后续适格目标不被前一失败占锁。合成流要有真实合规和不合规两条隔离路径。

### 5.2　S01.2/S02.2 明确两种历史上限

- 原正式输入取 V51RuntimeInputR36 和 R36AnalysisHistoryPolicyR364 的已封存后缀，上限 240，禁止为新模型扩大原票 ABI。研究取 ShadowPipelineR35.freeze 第 39–96 行、VisibleHistoryR35.prepare/extend/capture 第 229–301 行已确认的同源快照，上限 5000。禁止从 240 行输入直接索取 384 行。二者均须验证同游戏、相邻目标、共同尾部逐行身份及冻结前可见性。不能借用晚线结果。
- 新模型进入下一阶段前使用在原截止前已经确认的只读因子原件。新增 V51FrozenAdapter.readAt 在原候选评估之前接收目标、lane、版本、输入根、冻结时刻与预计算原件引用。核最后 240 行或两者较短的共同后缀、超出短窗的原始来源、断档和修订、因子 asOf、发布时间。任一失配则拒绝该新候选并记录 LONG_SOURCE_MISMATCH 或 LONG_SOURCE_LATE，保留原路径。实时线程不得临时全库重算或同步等待后台。没有共同确认的早线原件只能进入相应的研究账。
- 首次达到连续 383 行时 384 窗掩码仍无效，384 行时按原输入逐格核验，385 行时核出窗及入窗边，5001 行时只保留可见后缀。例外用例包括同一行同号异修订、旧前缀变更、延迟一毫秒、过期模型和热启恢复。合格时长窗不能永远为零。对新模型实际读入的长窗另做去支试验。
- 复核输入时不得把每一历史行的取得时刻都强制限制在该行当年的四秒内。按 LiveWindowR35.validate，各行有各自最早合法时点，并共用本次目标的截止。某一行当时迟到，不得重发当时的正式票。到后续合法决策点可按当时可见事实重新取用。历史训练仍须逐原点复原，禁止让当时尚未到达的数据回流。

### 5.3　S01.3 将结算与反馈逐键对账

从原结算生成义务清单，保留启用水位与分支适用条件。原件以同一游戏、版本和有效修订隔离。以下是快照上的审核查询，表存在且模式吻合时使用。它只检查已经登记的两个直接消费者。查询参数按上一页末尾的 target、source、terminal 继续，稳定排序不跨快照。另做反向左连接，从应投递的权威已结集合查漏登。新功能启用前历史不能一律算漏登。

```sql
SELECT p.target,p.source,p.terminal,p.input_hash,p.state,p.attempts,p.generation,
       p.wake_after,p.lease_until,p.updated_at,t.completed_at,
       CASE WHEN t.target_issue IS NULL THEN 'NO_EXACT_TERMINAL'
            WHEN a.target IS NOT NULL AND p.state='DONE' THEN 'CHECK_RECEIVER_PROOF'
            WHEN a.target IS NOT NULL OR p.state='DONE' THEN 'INCONSISTENT_ACK'
            WHEN p.state='RETRY' AND p.attempts=0 THEN 'NO_CLAIM_RECORDED'
            WHEN p.state='RETRY' THEN 'RETRY'
            WHEN p.state='RUNNING' THEN 'CHECK_LEASE' ELSE 'CHECK_STATE' END AS review
FROM r24_post_retry p
LEFT JOIN v57_settlement_task_r36 t
 ON t.target_issue=p.target AND t.settlement_hash=p.terminal AND t.draw_hash=p.input_hash
 AND t.status='COMPLETED' AND t.completed_at>0 AND length(t.settlement_hash)=64
LEFT JOIN r35_post_delivery a
 ON a.source=p.source AND a.target=p.target AND a.terminal=p.terminal
 AND a.input=p.input_hash AND a.completed=t.completed_at
WHERE p.source IN ('ROLLING','BRIDGE') AND p.candidate=''
 AND (p.target,p.source,p.terminal) > (?,?,?)
ORDER BY p.target,p.source,p.terminal LIMIT 256;
```

第一页参数为三个空字符串。快照不支持行值比较时按同列等价展开 OR。尚未启用 r35_post_delivery 的原版报告只对比原始键、状态与次数，不可用不存在的新表推断原始故障。对 R952 等其他消费者用各自原契约，不能硬套空候选键。

- r952/PostQueueR24.register、directQuery、due、claim、ack 与 PostDeliveryR35 的 cursor、attempt、delivery 同查。按每一目标、输入和终态去重给出积压目标数，同时按 source 单列义务数。不得直接相加作为期数。对 RETRY 先检查 wake_after、完整原件及租约。attempts=0 仅表示账上没有尝试，不能反推线程从未执行。检查实际轮询轮次、最老键、时限抢占、退避、拒写和所有者租约。
- 若有应处理且已到期的键，先在原工作池按现有轮转和最老优先规则复现。检查每个有效调度轮是否真正到达该通道。无机会时修复定时唤醒，选到但未领取时修复入选条件与写入冲突，领取后无回执须由原接收者按原键复查并幂等续做。修复仅限证据命中的环节。不得用批量改 DONE 或清空过期任务消除红灯。
- 已 ACK 时另核 protocol、kind、proof、generation、ack_at 和下游业务原件。随后才核样本进入、参数更新、版本生效和下一次真实读取。两条投递的 DONE 不能证明梯度更新。回归覆盖双路均挂、仅一路、旧修订、伪 DONE、缺回执、过期所有者、重启、重复 ACK、发布后未使用和低内存。停止新写入并给予足量调度时，可执行积压应清零或逐件有明确合法拒因，下一目标仍按原时钟推进。

### 5.4　S04.1 从训练页回到模型

在 r952/DevelopmentProductionCP12.prepareBatch 第 356–383 行，TrainingScanR24.advance 未完成会发出 TRAIN_VERIFY_INPUT_PAGE。ResearchTrainingHookRegistryR952 第 236 行会让出时间片，属于可恢复路径。TrainingSliceR24 的 slot 聚合不能代替每个模型的所有历史记录。按 task、generation、输入摘要、页键和游标关联原任务、r24_training_input_scan、r24_scdev_block、r24_feature_page_proof、r24_training_page、r24_training_applied、优化器、发布和首用回执。落委派时、领取时、校验进度、让出前后游标和 nextWake。游标推进表示分片进行中。只在同一任务有可执行预算的连续三次领取且输入未变、游标与原件均无进展时触发复查，不自动注销任务。分别检查租期余额、页面上限、证据写入、调度恢复、训练权限和内存。

隔离夹具覆盖首轮分片、后续续扫、无进展、页已落未确认、进程终止、同键异内容、参数无变化、候选未发布及冷启首用。干预前后给出同预算的完成数、最老等待、主链 P95/P99、净使用、跨期增益和副作用。训练分片不能延长早线截止。只有原始业务事实与重新运行的差异均可查证才认定原因。

### 5.5　S06.2 / S07.2 手机报告要能指导返修

对每层单列预期、合法排除、待查、已尝试、成功、失败、未到期、待重试、首个缺件和最老等待。每个预期键在本阶段快照只归一种终态，尝试次数另列。逐键展示“没有实现、未注册、没有合法输入、没有触发、执行报错、已产出未消费、已消费未更新、已更新未发布、已发布未使用、已使用未增益、证据不足”。已执行无增益只在有合格独立对照时成立。对数据范围外的文件必须显示为何不适用。每个结论有可回读原件、代码范围、影响分母、复现、最小修改、撤回和验收条件。

在已有 V51_FINDINGS 的 stage 使用 INPUT_CLOCK、ENGINE_GROUP、POST_DELIVERY、TRAIN_PROGRESS、FIRST_USE、QUALITY_GAP 逐项输出同范围汇总和异常段。observed 必须含 scopeKey、eligible、excluded、pending、failed、ok、unknown、firstBreak、oldestMs、producer、consumer、sourceUnitRef、intervention、retest、rollback。eligible=ok+pending+failed+unknown，excluded 另列。上游证据缺失不能把后续全部判失败。用 CHART 既有专用行展示图表。不得用阶段行冒充图表行。详情复用已有根成员及原快照索引。将每项缺失关联具体文件、方法、字节段或明确不可归因的状态。未触发与代码缺失按 source_audit.md 的证据分开。各段独立质量差额按 acceptance.md 第 4 节复算。移动端先显示最早会影响结论的断点、可修复上限和复测入口，随后可展开每一阶段及完整同源记录。

宿主可选执行 `python3 -B trace_snapshot.py "$OLD_SINGLE_ZIP"`。仅适用具有同口径 DIAGNOSTIC_SCOPE.json 的完整单卷。检查来源、正文摘要、快照以及使用表的投影行数，对已有键聚合。drawClockProxy 是将留存开奖行的 fetch_time 代入 422 时间公式的可见性简查，未核全部网络原件、会话、版本、响应时点与提交，不能代替权威日历或正式出手率。该工具不改原报告，不为新报告增加必交文件。缺表、截断或模式不符时返回 UNVERIFIED。旧归档按旧读路径复核，不能因缺新字段拒绝用户读取旧包。

联检规定主 scope 的六种 stage 各且仅各一条汇总，其他逐笔发现使用对应名称加 _DETAIL。scopeKey 用来标识该阶段的实际业务范围，不将分支或分母相加。producer、consumer 写预期职责入口，不能由名称判断已执行。sourceUnitRef 指向同一源码索引或 null。oldestMs 填非负等待时长，无可测量起点时填 null。firstBreak 为 evidenceRefs 内最早断点的键，无断点可空。有失败、挂起、未知、来源不可定位时必须给出断点。无法得到整组守恒数时六个计数字段全为 null 并关联缺失检测，已知局部原数保存到明细。intervention、retest、rollback 必填非空文字，健康阶段注明维持原实现、回归用例与恢复位置。首错不等同于唯一根因。联检只检查字段关系，原件接收方须核观测来源及同源关系。
