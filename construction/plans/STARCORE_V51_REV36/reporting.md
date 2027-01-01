# S06 检测报告与 S07 界面、回归施工附录

本规范以 `gtt46461-star/starcore-public-build` 的 `construction/r344-repair-20261128` 分支提交 `156e0ce6ed4a89c03b70b110720f8192f6db5b19` 为基线。以下行号相对该提交，Java 路径相对 `app/src/main/java/com/ethk3/novaonepro/`。现状来自只读源码核对。下文的新增类、文件和用例为待施工项，未声称已在设备运行。新报告的完整规范由本页的八件、[源码诊断四件](source_audit.md) 与 [联合字段、422 断点及逐图验收](joint.md) 共同组成。新增列写入既定成员，不再加文件或入口。

## 一、先定位实际入口

|现有位置|当前作用|施工边界|
|---|---|---|
|`MainActivity.java` 7248–7249、9356，`DiagnosisActivity.java` 45–61|全文检测交给 `CompleteReportFileR927.export/openExportMenu`。详情复制、分享与整包是不同动作|保留整包入口。不要把旧文本拼装方法改成第二个统计源|
|`CompleteReportFileR927.java` 108–142|提交 `ReportExportServiceCP4.requestExport(FULL_REPORT,raw)`，轮询、恢复并等待可分享|只提交与展示。沿用默认诊断范围和显式原始证据范围，不因新增报告自动打开原始库导出|
|`ReportExportServiceCP4.java` 479–537、585–624、654–665|从快照副本构造 `ReportReadContextCP4` 和 `ReportCatalogCP4`。用 `strategyv2/ReportSnapshotR30.capture` 与 `ReportR29.fromSnapshotR30` 生成 `R30_REPORT.json`、`R30_REPORT.md`，建立语义收据并排序打包|在同一 copy 与同一水位上增加投影，在 618 行写语义收据前完成八件与源码四件共十二个新成员并登记。保留旧文档与检查目录|
|`ReportExportServiceCP4.java` 835–872，`ReportSemanticVerifierR31.java` 347–402|归档校验、单 ZIP 或分卷生成、实读后进入 READY_TO_SHARE。恢复也复验|把新成员校验接进现有发布与恢复两处共用的 verifyDelivery，禁止只查私有临时文件|
|`ChartsActivityR83.java` 244–272、428–429，`ChartRegistryR31.java` 31–76|旧图表实际经 `ChartsRepositoryR27.Page` 和注册表分派。R83 仅挂载 12 块。另有研究工作台|保留原 29 个旧面板与 18 个研究视图。在原 status 控制卡内增加同快照数值小图，新增详情单独呈现，不扩旧注册表|
|`strategyv2/ReportR29.java` 41–44|从同一输入生成 `p15_paired_improvement_r30`、`p16_capability_coverage_r30`，用 `DiagnosisRulesR30.evaluate` 形成第 12 章诊断|保留两个原图口径和原诊断。仅在详情里将同水位的原指标与新增证据交叉引用|

**不可变的兼容条件。** `ReportSemanticVerifierR31.validateDocument` 第 35–64 行校验固定 12 章、44 项指标、29+18 个图表、20 类矩阵、16 张逻辑表、82 项能力和对象身份。不要添加第 13 章或第 45 项。成员名在 `ReportMemberPlanCP12` 第 13 行、`ReportArchiveCP4` 第 24 行和 `ReportArchiveVerifierCP12` 第 190 行都只接受扁平名称。新成员全部位于 ZIP 根，不改正则，不使用目录，不改旧成员名、类型、已有校验字段和发布流程。原 96 个检测键和 165 个对象按身份逐一回归，不能仅核合计数。额外能力走新增明细，不占旧分母。

### 后台证据从哪里取

1. `AutoFetchService` 第 5039 行经 `V51AutoFetchBridge.runR36` → `ProductionPredictionDispatcherR815.dispatch` → `V51RuntimeOrchestrator.runR36`。生产入口已有所有权、历史和输出检查。以 S01 已持久化的正式提交、时限状态和权威结算为准。输入准备、模型算完、提交成功、及时可用、界面回读、结算分别留证，任两者不互相替代。报告不得再调用评估入口产生一张“原票”。
2. `AutoFetchService` 第 5053–5097 行检查 `CanonicalAckR35.usable`、读取 `CanonicalDecisionViewAdapterR36`，之后安排 `postResearchCaptureR907` 与 `scheduleDeferredDrainR36`。第 5430–5477 行通过 `ResearchCaptureQueueR946` 与 `ResearchPredrawCaptureR923.captureTarget` 做后台研究采集。第 3997、12502 行可定位 `SettlementCoordinatorR815` 的当前期与兼容结算入口。报告只能读取已有回执。补写未完成记等待，不阻塞预测、不触发第二次结算。
3. 在 `strategyv2/ResearchConsumptionStoreR31.completeWithin` 已有的出生事务回执上关联来源运行、提案、子策略、代次、消费者版本。由 `ReportSnapshotR30` 第 195–196、226、269–278 行取 `researchConsumptionR31`、`researchConsumptionR343` 与 `FrameConsumptionR35`。复用 `ReportResearchConsumptionR343` 对已提交运行、`r30r1_consume`、`r30r1_proposal`、`r33_research_applied` 的来源与身份校验。其 `PARTIAL_VALIDATION` 仅能给出核验下界。界面看过、研究产出、出生消费、训练读入、训练生效、正式推断引用须分开计数。开发 SELECT 消融只作开发证据。按 joint.md 修复 R08 对 TRAIN 来源的绑定和预算执行回执。15 个研究动作与 3 项只读投影分别验收。
4. `V51LedgerDiagnosisEngine.inspect` 校验旧账的期记录 1、号码 100、动作 10、排列 1、选中 0 或 1。此形状不证明已出票或及时。它与 `V51CohortDiagnosisEngine.summarize` 调用 `V51Repository.ensure`，不可在只读副本直接执行。后者只有 predictions 显式按 cohort 筛选，selected、settled 和 hits 查询没有同一条件。新增统计从 S01/S05 逐行按同一 scopeId 计算。模型身份参考 `V51ModelHealthDiagnosisEngine.build`，单期解释参考 `V51OpportunityDiagnosisEngine.explain`，只采快照中已有结构化事实，缺证留空。

## 二、S06 的唯一交付契约

### 2.1 切片与导出顺序

新增 `V51ReportProjection`、`V51ReportWriter`、`V51ReportVerifier`。前者只接受冻结副本、水位、取消信号和 S01–S05 的只读投影。后两者负责流式序列化及独立重算。沿用现有 diagnostics 进程、空间预算、作业租约与检查点。

1. 按正式当前构建的主决策整个观察段固定一个 scopeId。观察起点取 S01 已登记边界，终点取本快照截止前应作决定的最后日历位。不能从首张票起算、按成绩截尾或跳过缺口。策略切换在行内保留当时版本，根 policyHash 指该段冻结的主决策配置清单。当前配置不能回填旧期。其他研究、回放、对照、影子轨按各自身份在文字报告分表及发现记录中呈现，不混入根、事件串或窗口串。
2. 在读取旧快照处保留一次捕获的输入供旧文档与新增投影共用。额外大表在同一只读副本按稳定键分页读，优先键为 scopeId、seq、阶段内唯一 ID。开始、每页和写入前检查取消，使用原有 protected output、临时文件、同步落盘、关闭后发布。保持 250 张环形队列，禁止在内存中拼接整段 JSON、整库或全量图点。
3. 先生成六个 JSONL 和一份中文 Markdown，再写根 JSON，将八件通过 `ReportMemberPlanCP12.append` 逐件注册。所有正文 UTF-8、无 BOM，JSONL 一行一对象并以 LF 结尾，按各自约束允许零行。主轨发现集须常有 47 条 CHART 汇总。拒绝重复键、重复身份、无穷或非数值。时间为毫秒整数，期号为字符串，计数为整数，真假为 JSON 布尔。摘要均按原始文件字节计算 SHA-256 小写十六进制。
4. 任务创建时冻结是否要求新扩展并写入作业状态。新任务在 `R31_SEMANTIC_RECEIPT.json` 增加 `v51SummarySha256` 和 `r36SourceIndexSha256` 分别锁定两个根的字节，不在根内自哈希。旧收据无扩展且无新成员时走原校验。要求扩展的任务不允许因缺根、缺收据字段而降级。小型收据仍须符合原 65,536 字节读取限制。回读时按成员名收集长度和摘要，独立复算关键指标，不依赖 ZIP 条目顺序。手机读取新增 JSONL 使用独立有界流，原 ReportArchiveVerifierCP12.LineReader 第 141 行上限 131072 字节，不可直接按 4 MiB 构造。小行优先，超大对象分成稳定键子记录并在受控读端重组，禁截断。单卷、分卷、恢复、再次分享执行同一校验。
5. 发生取消、空间不足、跨水位或内容损坏，按已有作业状态保留错误及最近成功指针。旧 ReportSemanticVerifierR31.retireVerifiedCopiesR35 只清理验证过的白名单。将这 12 个受管渲染副本加入同一白名单并复验长度与摘要，禁止按扩展名扫删。清理后从真正的 ZIP 或分卷重建页面，不能再依赖已清理副本。恢复只能复用同 jobId、snapshotSha256、scopeId、版本与已校验的已完成页。观测本身缺证但文件结构完整时，仍可交付标注不完整的诊断包。文件校验失败时不得发布成功。

### 2.2 文件与必需字段

表中字段与 joint.md 第 1、3、4 节及 runtime.md 第 5.5 节的必填项合并执行。原文件只读。除新报告列和联验回执外，不重写历史数据。

|新增根成员|粒度与必需字段|
|---|---|
|`V51_SUMMARY.json`|唯一机器入口。下列根字段全部存在|
|`V51_EVENTS.jsonl`|逐日历位，按 seq 升序。scopeId、seq、issue、cutMs、firstSeenMs、issued、ticket、outcome、hit、reasonCode。附 eventId、decisionAtMs、policyVersion、factorRef、creationRef、trainingRef、settlementRef 追溯来源，无事实填 null。按 joint.md 增加 scheduledMs、openMs、inputMaxMs、artifactReadyMs、freezeMs、ackMs、driftMaxAbsMs、actionRef、blockerRef|
|`V51_FACTORS.jsonl`|每条因子版本及其输入证据。scopeId、factorRef、factorId、version、inputHash、asOfMs、validRows、missingRows、status、reasonCode|
|`V51_CREATION.jsonl`|每个候选的出生或拒绝记录。scopeId、creationRef、runId、proposalId、parentHash、childHash、factorRefs、generation、seed、budget、consumerVersion、receiptHash、status、reasonCode|
|`V51_TRAINING.jsonl`|每次训练尝试。scopeId、trainingRef、creationRef、datasetHash、splitHash、trainEndSeq、validationStartSeq、seed、artifactHash、consumedRows、appliedRows、status、reasonCode。拒绝、失败和零更新也保留|
|`V51_WINDOWS.jsonl`|每个连续 250 张已发票窗口一行。scopeId、startSeq、endSeq、hits、unknown、status、optimisticPass。按出票顺序逐张滑动，禁将未结从串中抽走|
|`V51_FINDINGS.jsonl`|逐个检查或异常区段。scopeId、findingId、stage、severity、reasonCode、status、observed、expected、firstSeq、lastSeq、evidenceRefs、repairStep、recheckId、blocksQuality、blocksRelease。scopeId 可指明另列的其他轨。主轨另含 47 项 CHART 的单图明细和六项运行阶段汇总|
|`V51_REPORT.md`|同一投影渲染中文阅读版。依次写范围与缺失、质量判定、因子和候选去向、训练更新、失败窗口、证据与修复、隔离对照、证书状态和复算结果。每个数字可回链文件与行键|

**根字段。** `schema` 固定为 `V51_REPORT_1`。身份字段为 jobId、snapshotSha256、sourceCommit、cutoffMs、scopeId、policyHash、datasetHash、mode。mode 在本协议中固定为 FORMAL，取当前正式主轨。日历登记字段为 calendarStartSeq、calendarEndSeq 和 calendarSourceRef。计数字段为 calendar、issued、settled、hits、unknown、windowCount、completeWindows、failedWindows、worst250、maxMissRun。判断字段为 evidenceComplete、certificatePassed、qualityPassed、releaseEligible。members 为对象，键恰为除根外的七个新增文件名，每值为 `{sha256,bytes,rows}`，Markdown 的 rows 为 null。根的 jobId、snapshotSha256 和 sourceCommit 与既有快照水位、语义收据一致。禁止导出身份凭据、设备标识、任意本地路径、未清理的异常栈或原始训练载荷。

**逐期约束。** seq 为连续整数，issue 由权威日历解析，缺结果不删行。事件 cutMs 为当期决策与确认的最终截止，根 cutoffMs 为报告冻结时刻。输入冻结上限 C 和确认上限 D 按 joint.md 对应 LiveWindowR35 的定义。firstSeenMs 是本期结果首次可见时间，未收到为 null。issued 为布尔。已发票的 ticket 形如 `{"position":2,"numbers":[1,4,10]}`，位置为 1–10，号码为 1–10 内严格递增的三个整数。未发票 ticket 和 hit 均为 null。已结 outcome 为按位置排列的 1–10 全排列，取 outcome[position−1] 在号码集合内则 hit 为 1，否则为 0。未结 hit 为 null，outcome 可空。即使补到结果，也只能通过有效结算回执改变结算状态，禁止改写原时点决定。对缺少原票事实的行标明未知并令 evidenceComplete=false，不能推断为主动跳过。

### 2.3 自动复算和判定

|指标|独立校验规则|
|---|---|
|总账|calendar 等于日历行数。issued 是出票数，settled 是 hit 有效的出票数，hits 是其中 1 的个数。unknown = issued − settled。按 issued/calendar 计算出手率，以 settled/issued 计算结算完成率，以 hits/settled 计算已结命中率。分母为零显示缺样本|
|滑窗|windowCount = max(issued − 249, 0)。逐张更新中数和未结数。含未结统一 UNKNOWN，另记 optimisticPass = hits + unknown ≥ 88。无未结才计 completeWindows，达到 88 为 PASS，否则 FAIL 并累计 failedWindows。worst250 为完整窗最少中数，无完整窗为 null|
|连挂|maxMissRun 在已结票序上计连续失的最大长度，无已结为 0。单列未知数和原证书限制。连挂试验只能作优化对照，不放宽旧正式证书上限|
|qualityPassed|必须证据完整、日历非空、出票至少 250、unknown 为 0、issued = settled、100 × hits ≥ 36 × settled、10 × issued ≥ 3 × calendar、completeWindows = windowCount = issued − 249、failedWindows = 0 且 worst250 ≥ 88。都用整数交叉乘法|
|certificatePassed 与 releaseEligible|前者由原正式证书系统按原约束核实，缺失、过期、版本不符或连挂超限不得通过。后者至多为质量与证书同时通过且既有所有授权条件满足。报告无晋级、切换、写正式账或放行权限|

写出时从 S05 取冻结汇总。回读时由独立实现从事件按顺序重建计数、连挂与所有窗口，逐字段核对两个 JSON 和窗口记录，逐行检查引用是否能返回同一 scope 下的证据。再验证正文关键数与投影一致。修复后使用新任务重跑，记录前后 jobId、差异项和重新核验结果。若只修显示，输入不变时各项统计及事件摘要应一致。禁止通过修改历史票面消除失败窗口。

### 2.4 异常、证据、修复与复验

新检查以以下原因码起步。每条发现给出影响范围、实际值、预期值、证据定位、修复责任批次和可复验条件。证据定位统一采用文件名和行内主键，例如事件的 eventId、窗口的 startSeq 与 endSeq、训练的 trainingRef。保留全部命中原因，第一条阻断只作界面摘要。未查清原因时写 UNKNOWN，禁止从相关性直接判断病因。

|原因码|必须展示的证据|处理动作和自动复验|
|---|---|---|
|CALENDAR_GAP / RECEIPT_PENDING|缺口的首末序号、预期与实际行数、首次可见及结算回执状态|S01 先补日历占位，再按权威记录对账。比对原决策不变、重复收件幂等、未结数与受影响窗口一致|
|DECISION_LATE / FUTURE_INPUT|原截止、输入可见上界、正式提交时间、原时限回执|S01 隔离越线记录，不删分母。S02/S04 仅用当时可见数据重建研究副本，截断未来后逐票对比|
|FACTOR_STALE / FACTOR_EMPTY|因子版本、输入摘要、水位、有效行和缺失行|S02 修复缺口传播和版本失效，复核同一输入重算相同、过期缓存不复用|
|PROPOSAL_UNUSED / CHILD_MISMATCH|研究运行、提案、子策略身份、代次和实际消费回执|S03 核对出生事务与来源。只有产出时标待消费，身份不符时隔离。核对一次成功消费只计一次|
|TRAIN_NO_UPDATE / TRAIN_LEAK|选样边界、训练和验证切点、实际读入与生效数、工件摘要|S04 检查失败批次和切分，保留旧工件。以同种子复跑受影响批次，再做隔离验证。训练完成不等于模型已使用|
|COVERAGE_LOW / RATE_LOW / WINDOW_LOW|完整日历分母、已结中数、首次失败窗口及最差窗口、未结乐观值、不可通过窗数|S05 对原账重算。按同一时点展示换票救回、丢失、修复窗与破坏窗。调整仅进入下一次研究计划，不从当前考核删除坏窗|
|CERTIFICATE_BLOCK / SOURCE_UNKNOWN|原证书绑定对象、拒绝原因、来源缺失与回执验证范围|使用原证书与健康检查判断，缺证保持未通过。恢复来源后比对版本、水位和回执，不把手工备注当证书|
|SUMMARY_MISMATCH / ARCHIVE_INCOMPLETE|成员名、行号、预期与实读摘要、旧新任务标识|S06 拒绝发布并保留最近成功包。先重读同一快照，再通过单卷和分卷读取器核对相同摘要|

## 三、S07 界面与回归

### 3.1 接入与交互

新增只读 `V51ReportDetailActivity`、`V51ReportReader`，在 AndroidManifest 中设应用内页面。入口放在 `DiagnosisActivity` 的整包导出按钮旁和 `ChartsActivityR83` 工具栏，统一打开最近已验证任务。入口只传 jobId、scopeId 和可选证据键，禁止把全文或数组塞进 Intent。持有 `ReportPublicationCP12.shared` 租约读取已发布索引与回执。只在后台验证、分页和生成缓存，按任务与摘要隔离缓存。离页取消，旋转恢复选中窗口和滚动位置，旧任务回调不得覆盖新任务。被清理后显示“本次报告已清理，请重新导出”，不静默换档。

|页面区域|用户看到的内容|点击后的验证路径|
|---|---|---|
|顶部结论|构建、范围、冻结时刻、最近成功时间。分开显示导出状态、证据完整性、质量门槛和原证书|查看每条规则的分子分母、阈值、阻断项与复验编号。无完整窗显示“暂无完整窗口”|
|质量与覆盖|日历横轴标出有票、主动跳过、输入缺口和待结。出票序横轴展示全部滑窗与 88 中线|点中窗口展开首末期、250 张明细、未结数和乐观上界。未知窗断线并配文字标记。缩放按桶保留极值及未知标志|
|因子、创造与训练去向|列出有效因子、产出、出生、已消费、读入、生效、正式引用。每项说明统计单位|从单期反查版本、候选谱系、工件和回执。不同单位禁止相除。未验证只显示下界或未知|
|诊断与修复|按阻断、待查、提示分组，列实测与门槛|展开原始证据键、责任批次、修复动作和复验条件。按钮只允许重算只读视图、查看原图或走原流程导出新包|

新页独立于旧注册表。旧图表的访问、渲染、后台消费三种回执继续区分。张数和日历轴必须标单位，颜色旁必须有文字。读取旧包时显示“该报告未包含新检测数据”，不显示零分。损坏包显示校验失败与定位，不能显示此前成功结论。默认保留旧导出动作，不增加上传或自动改变生产开关的入口。

### 3.2 需要落地的验收用例

|编号|输入与动作|必须满足的断言|
|---|---|---|
|S06-01|同一冻结副本分别做诊断范围和显式原始范围导出|新八件和源码四件齐全，身份与旧收据一致。默认无 snapshot.db 和 installed-app.apk，原始模式维持旧授权。旧 12 章、44 指标和对象全集不变|
|S06-02|缺第 251 张对应滑窗、重复事件、错误位置、错误命中、换入另一任务的摘要|逐一拒绝。每次重算成员摘要后仍能发现语义错误，不能只靠 CRC|
|S06-03|空日历、无票、249 张、250 张 90 中、覆盖恰好 30%、差一张低于覆盖门槛|零分母无伪比率。249 张无完整窗。总率和覆盖严格按整数边界判定|
|S06-04|完整窗口最低 87 或 88 中，总率均够。另放入一张未结跨越多个窗口|87 阻断、88 满足窗口条件。逐窗记录 UNKNOWN 和乐观值，未结不删除、不放行。补结后重算受影响窗口且原票摘要不变|
|S06-05|质量通过但缺证书、连挂超原限制、正式开关关闭、影子轨显示高分|前两项不得声称原证书通过。后两项不得触发升代。影子表现不进入根|
|S06-06|分页中止、压缩中杀进程、分卷丢失、空间不足、导出时收到新结算|已验证旧任务继续可读，不混水位。恢复成品与同一冻结任务结果一致。新结算只能进入新任务|
|S07-01|旧包、新包、损坏包轮流打开。切后台、旋转、连续刷新、返回原图|旧入口可用，坏包不展示通过。状态和滚动位置正确，旧图 ID 与访问回执不变，主线程不执行大文件校验|
|S07-02|同时执行抓取、正式提交、后台研究、结算和导出|原时间预算与前台响应门槛继续生效。无第二次决策或结算。禁用新增读取后，原票与回执不变|
|S07-03|研究已产出无消费、消费回执缺失、训练零更新、旧工件仍生效|三者和真实已引用状态能区分，页面与回读 JSON 一致。清除显示缓存不得使统计值改变|

在原工程保留 JVM 测试 `R31ChartRegistryTest`、`ReportResumeProgressTest`、`ReportZipR24Test`、`strategyv2/R30ReportSnapshotTest`、`R30DiagnosisRulesTest` 与 `R31ProductionReportTest`。设备回归至少覆盖 `ReportCheckSliceR344Test`、`ReportSnapshotRecoveryR344Test`、`R343ReportCancellationInstrumentedTest`、`ReportJoinedZipR34Test`、`ChartPagingR24AndroidTest`、`R31ChartLifecycleInstrumentedTest`、`R343ConsumptionReportInstrumentedTest` 及 `R344SettlementProjectionTest` 对应路径。留存构建身份、环境、失败用例与修复前后回执。以上均为待执行的应用回归，不能用下述合成自测代替。

## 四、交付包内的独立最低校验器与联合入口

在本目录用 Python 3.11 或以上版本和标准库执行。输入为已经合并好的单一 ZIP。分卷须先走应用原有分卷校验与拼接流程。

```bash
python3 -B report_test.py
python3 -B report_check.py FULL_REPORT.zip
python3 -B source_check.py FULL_REPORT.zip
python3 -B join_check.py FULL_REPORT.zip
```

- `report_test.py` 临时生成合成夹具并自动清理。以逐窗切片算期望值，对照校验器的滑动队列。八组用例覆盖门槛、未结、证书与声称升代、账目或摘要损坏、丢窗或重窗、路径或旧包、字节与重复键、证据引用。无需应用数据库。
- `report_check.py` 只读 ZIP 条目，不把成员解压到文件系统。扫描文件名防止重复、越界和歧义，只打开新增八件。检查 members、原始字节摘要、行数、必填字段、主轨引用、事件日历、票码、已结命中、每一窗口、连挂、质量与声称升代的必要条件。根 mode 固定为 FORMAL。事件的附加键必须存在，无对应事实为 null，eventId 和 issue 为非空唯一字符串。证据完整的已出票须有按时决定时间，已结须有 settlementRef。观测时间均不晚于报告冻结点。未来计划时间与真实观测时间分列。主轨同批记录用 scopeId 和引用键回连。
- 本地工具接受普通存储或 DEFLATE 压缩，根最大 1 MiB，每行最大 4 MiB，八件解压字节合计最大 2 GiB。超出检查能力会报错，不能据此推断模型质量。返回码 0 的 CONSISTENT_ONLY 只说明内部一致，可以是如实报告质量失败。1 表示检查未通过或读取错误，3 表示无新增八件，无法区分旧包与扩展整体缺失。命令参数错误为 2。
- 此工具不读取旧收据或原始数据库，不验证来源真实性、原证书有效性、训练真实性、Markdown 叙述与每条证据的业务含义。重写一整套自洽记录仍可能通过内部校验。即使两个声称字段同时为真，输出也固定 `authorizationVerified=false`。生产验收还需应用内同快照复算、旧收据绑定和原证书系统独立判断。

- 两个独立脚本分别提供逐域定位。新版以 join_check.py 联检为必要条件，联检已调用两个域的结构检查。另须应用内读回、CI 比较已登记的独立清单及真实消费者回执。详见 [联合回读](joint.md)。

## S06.2　首个断点和达标差距的必填说明

每个状态均带独立构建、范围、时段、最早受影响期、最后正常期、来源文件与方法、任务键、可复现输入和原始证据引用。按 [复查明细](review109.md) 消除空值变成功及重复执行。内存等待要记录剩余额度、等待多久、释放后游标及最终结果。新任务的整体 OK 必须是本轮全部必需检查成功并可回读，超时、失败、无产出和未测分别显示。保留最后一份成功记录并标旧，禁止拿旧结果覆盖本轮失败。

按同一登记日历附一张缺口表。出手缺口为 max(0,⌈3×日历/10⌉−已出票)，当前已结命中缺口为 max(0,⌈36×已结/100⌉−已中)。未结数量单列，最终达线还需按全部出票数重算。每个 250 窗列出起止、命中、未知和 max(0,88−命中)，有未结只算范围。不同窗口重叠，缺口不相加。用可在截止前提议的全部机会数计算条件上界，无法确认的机会另给乐观上界。只在乐观上界仍低于所需出票数时才可判当前输入和门槛下的频率不可达。不得把缺口解释成补写过去的动作。

定位次序为日历和首收、可用输入、执行、提交、受理、结算、派发、训练、发布、首用、后续独立效果。先按目标和根事件去重，再分别计算故障影响期与各阶段自身次数。每个能力标出未实现、未接入、未触发、失败、待消费、无更新、未发布、未首用、有效但无优势、证据不足或已验证的对应事实。举例，若同日历换成正确时钟后只改善可用率，禁止宣称胜率已改善。若全部工程环节成功而未来仍不达标，给出无优势或不确定的结论，列下一次单变量实验、对照、冻结点、失败时回退版本、复验命令。不得指定必胜公式。
