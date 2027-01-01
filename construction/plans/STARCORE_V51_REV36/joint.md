# S06.3 与 S07.1 联合回读和逐图验收

本页细化 reporting.md、source_audit.md 的必填字段与联检。新任务只用同一份报告。原收据绑定八件与四件的两个根，下面增加的字段放在既有文件里。图表和检测只读运行事实，任何校验器均无放行权。

## 1　先保留故障原件，再检查报告是否讲得通

**范围与出手。** 在 V51_SUMMARY.json 加 calendarStartSeq、calendarEndSeq、calendarSourceRef。前两项取 S01 登记观察段应有的首末日历序号，闭区间长度与 calendar 一致。空段两端为 null。第三项为非空登记或缺件单号。生产回读从原日历重新核起止、期号和每个计划时间。不能按票筛段。无法确认边界必须声明证据不完整并列缺件，无法恢复原件的格按权威日历占位。完全没有可用日历时按空段导出，标 UNKNOWN，不能据此声称观察期间没有机会。

**时间列。** 在 V51_EVENTS.jsonl 每行增加以下字段。所有时间为整数毫秒，观测缺失写 null。scheduledMs 来自目标日历，在本期出票时尚可晚于报告水位。其余观测不得晚于报告水位。

|字段|唯一含义|
|---|---|
|scheduledMs、openMs|目标计划时间 T 和上期权威开出时间 O。firstSeenMs 仍指目标结果第一次可见时间。不得以本期或上期网络返回时刻代替 O|
|inputMaxMs、artifactReadyMs|实际使用输入最晚可见时刻、冻结工件最晚可用时刻。静态规则取已核实规则版本启用时刻。上期数据首次接收、模型发布、策略启用分别保留原回执|
|freezeMs、decisionAtMs、ackMs|真实冻结、正式决定、正式持久确认返回。研究库 ACK 不可代填。driftMaxAbsMs 是对应会话收取、冻结、决定、确认各点墙钟与单调钟差的最大绝对值，保留有符号原值供复核|
|actionRef、settlementRef|逐笔正式受理键与该笔有效结算键。批次收据必须带行键。同一观察轨内各自唯一。已结才登记有效结算，修订以原引用和修订号追前版。未出手两项为空|
|blockerRef|该格存在原票证据不足、时间违规、模型引用异常等影响质量的事实时填同轨 V51_FINDINGS.findingId，要求 blocksQuality=true 且首末序号覆盖该格。无此类问题填 null|

按 LiveWindowR35.java 第 10–20、35–38、65–86 行和 research/slowstage/StageClock.java 第 59–74、694–701 行复核。P=T−60000，O 距 P 至多 999。先取 D₀=min(P+5000,O+5000)，如有更早权威业务封盘则将 D 收紧至该时刻，否则 D=D₀。cutMs=D，C=min(P+4000,D−1000)。按期出手必须有非空 policyVersion、actionRef，且满足下式。cutMs 是决策上限，C 是输入截止。

```text
max(P,O) ≤ inputMaxMs < freezeMs ≤ C
artifactReadyMs < freezeMs ≤ decisionAtMs ≤ ackMs ≤ cutMs = D ≤ D₀
driftMaxAbsMs ≤ 250
firstSeenMs 已知时 ackMs < firstSeenMs
```

生产核验另查游戏、日期跨界、相邻期、来源、修订、计划预建、会话与全部历史行。历史窗口范围及开关按 runtime.md。已出票的迟到、后来撤销、首收或冻结缺证均保留真实位置，列影响与原始原因，不重发、不补影子。缺证或违规格填 blockerRef 并将主轨 evidenceComplete 置 false，仍可导出诊断，qualityPassed 必为 false。没有出票且缺原行为凭据的格写 issued=false、reasonCode=SOURCE_UNKNOWN、blockerRef 指向缺件单，另计未知行动，不得解释为主动 PASS。unknown 按原定义只计已出票未结。未结本身不等于造假，保留原位，不签质量。结构或引用损坏、错账、漏页仍阻断本次发布。主轨缺证、源码缺证与原证书状态独立。

**引用。** factorRef 必须回到同 scope 的版本实例，实际被使用的 inputHash 是输入摘要，asOfMs 为该实例最晚事实时间，严格早于冻结。每张票的 trainingRef 只指实际被引用、更新已生效的原训练事件。不可填写最近一次无效尝试。无训练工件的原规则允许 null 并记录原始规则身份。被引用训练的 trainEndSeq 小于当前 seq，存在 validationStartSeq 时必须大于 trainEndSeq，artifactHash 有效。consumedRows、appliedRows 对同一次训练采用相同的样本键粒度与去重口径，后者不能超过前者。不同轮次训练次数、梯度步数、各头标签数另列。拒绝、零更新、越界未用于出手的尝试原样保存并诊断，不计实际使用。无效尝试确被引用时按上段 blockerRef 处理。完整的父子、融合双亲、模型与首次引用路径仍须按 learning.md 在源端复核。

**修复单。** 每条 V51_FINDINGS 的 firstSeq 和 lastSeq 同空或为有序闭区间。stage、severity、repairStep、recheckId 必须有值。evidenceRefs 为非空去重字符串数组，缺证时回指实际执行的缺件检测。R36_SOURCE_FINDINGS 的 owner、repairStep、counterexample、recheckId 与证据键同样必填。缺文件时 contentRef=null，列文件级 reasonCode 且源码 evidenceComplete=false。kind=BINARY 的 encoding、lineCount、codePoints 为空。源码未知与实际故障分列，缺证写如何补证和反例。V51 的 releaseEligible 仅表达原正式策略资格声明，对 APK 交付无授权效力。

## 2　422 实际断点、修改位置和反例

以下 Java 类均在 app/src/main/java/com/ethk3/novaonepro 下，策略类在其 strategyv2 子包。

|已核对的代码事实|具体施工与验收|
|---|---|
|ChartsRepositoryR27.headline 和 headlineSnapshotR30 在第 101、229 行均返回 STATUS 类型。ResearchVisualDataR82.Panel.canDraw 第 102 行排除 STATUS。ChartsActivityR83 第 329–348 行单独展示文字。ChartReadbackR24 第 114 行对 status 置 produced=null|保留原状态卡、控件、文字和原 produced 语义。在同一 status ID 内增加独立 BAR 小图，用 ReportChartsR30.COMMON 的 qualifiedExperiments 与 activeCertificates 同帧已知原数，分别标“合格试验数”“生效证书数”，不可相加。只画原件支持的值，缺项明示。真实 0 要显示 0 标签，双缺显示原因。将小图对象独立传给 ChartMountR24，保留小图原始摘要、绘制摘要和可见标记的单独回执。原控制卡仍可用，新增图不挤占 p15、p16，也不增加第 48 项。|
|MechanismStudyR24.probe 第 19–23 行生成 R08 TRAIN。ResearchActionPolicyR33.Source.requireAction 第 19–24 行只准该轨 TRAIN。FrameConsumptionR35.binding 第 16–29 行统一按 SELECT 匹配，project 第 121–134 行因此可能丢失当前帧消费状态|只修当前帧身份校验。先排除三项只读，再按视图契约令 R08 必须 TRAIN，其余研究动作必须 SELECT。把 run、frame、payload、dataset、input、原件、提交、角色与显示摘要一起核。不得扩大 ReportResearchConsumptionR343.validateBorn 的 SELECT 范围。对 R08 的 TRAIN 和 SELECT 两种输入正反测，对其他动作和只读视图测隔离。|
|FrameConsumptionR35.Match.action 仅对 DUPLICATE_REJECTED 与 MECHANISM_SKIPPED 累加直接执行。ResearchContextR30R1 第 559–610 行对 R08 记录 FAMILY_ALLOCATION，对 R09 记录 EXPERT_WEIGHTS，算子分配用 OP_WEIGHTS|在原验证动作后按 source_run、consume_key、after_hash、对象和 g+1 关联 NEXT_USE 及 BudgetUseR35 的 R35_ALLOCATION_DRAW 和 R35_ALLOCATION_FIT。区分预算已写、实际调用、有效输出、出生、实训、独立收益。预算改变本身不能计有效输出。仅在同源下一代确认调用且有 OUTPUT 时把此预算路径计为已消费。NO_CALLS、EMPTY_OUTPUT、SUPERSEDED 等按原状态解释，缺回执为未知。R16 沿 GrantR24 的独立执行回执。不得拿另一帧或其他代次代填。|
|ResearchConsumptionStoreR31.typedRuleReportR343 第 175–219 行可从 r344_typed_raw_child 和 r344_typed_rule_pair 回填前三个计数，但把 independentFutureResults 初始化为未知，之后没有回填。ReportResearchConsumptionR343 第 146–148 行将 typedRule 出生与普通视图分离|保留专用归属和旧字段。新增规则专属投影，沿 rule_id、proposal_id、typedRuleUseReceipt、child_hash、generation、dataset、revision、协议和冻结目标连接正式注册后的独立观察。开发集分数不能顶替。区分有出生无注册、已注册未成熟、缺配对、已比较无增益和已比较有增益。对一子重复回执、同名异代、开发集误入、父子错位各做反例。|
|ChartReadbackR24.census 第 148–186 行只回查最近至多 32 帧。ReportResearchConsumptionR343 第 13、137–168 行限制 512 行、单元 262144 字符和累计 2 Mi 字符|原快捷摘要保留范围标签。完整分析在冻结副本上按稳定键分页，记录起止、水位与尚未验证量。证据不全仅报已验证下界。禁止用摘要把第 33 帧或第 513 笔算成不存在。|

**隔离复现。** 只读 422 检出根上执行 `python3 -B r08_probe.py "$PINNED_422"`。脚本先核四个文件的固定摘要，再按原字面抽取角色判断和绑定方法，使用两个原辅助类及最少的构建标识、图表常量和协作轮询替身。JDK 21 七组输入的原判断出现两项错配，均为 R08。只在临时副本模拟按视图匹配后为零。此结果限定在两个方法的角色判断。该脚本不验证实际数据库写入、安卓绘制或主链接任，不能给施工关单。

## 3　逐图交付

在 V51_FINDINGS.jsonl 中，为主 scope 的 47 个固定 ID 各写一条 stage=CHART 的汇总行，即便未打开过图也须存在。其他明细使用 CHART_DETAIL，按 findingId 回引。observed 对象按下列约定填。角色是联检分类，不覆盖原页面 role 或 scope。

- view 是 charts.tsv 的 ID。29 个原面板按 DIAGNOSTIC。R08 为 TRAIN。R11 为 CONFIRM。R14、R18 为 FUTURE。这三个只读，依 ResearchResultContractR31 第 24–33、68 行与 VisualProofR24 第 179–185 行查原记录，禁止反向控制或作为优化输入。其余 14 个研究视图为 SELECT。
- verifiedSource、canDraw、historical 各为布尔或 null。历史帧单列，不能声称已验证当前来源。displaySha256 和 originalSha256R35 填原始绘制和源摘要，缺证为 null。没有源摘要的旧访问只能列在旁证。status 汇总的对象是新增小图。
- shown=true 要有同源同版本同帧实际可见回执。两摘要均有效，verifiedSource=true、historical=false、canDraw=true，0＜visibleMarks≤drawnMarks。无访问、记录缺页或无法配对填 shown=null，两数为 null。已发生且有确切证据的绘制失败填 shown=false，failureRef 指向 evidenceRefs 中的失败键，visibleMarks 填实测 0 或 null，drawnMarks 取实际非负数或 null。部分可见且有错误另列明细，不冒充完全成功。ChartVisitsR24 的访问日志在数据库水位之外，另记访问时刻、进程、版本与来源状态。无法把无回执解释为用户从未打开。
- runId 是经核实的运行摘要或 null。15 个研究动作的 consumed 只认同一确证帧。true 须有实际消费，false 须有完整核验下的否定证据。两者都要 verifiedSource=true、有效源摘要、runId、consumerRef，后者必须在 evidenceRefs 中。未能判定则 consumed、consumerRef 同为 null。只读和原诊断面板这两项恒为 null。后台确已消费但显示帧无法绑定时保留另一条后台证据，明示范围。严禁用页面访问触发训练来满足验收。

S07.1 的 charts.json 对每一 ID 执行非空真实计算夹具、缺输入、源损坏、旧帧四类，合计至少 188 格。单列访问、绘制、可见、来源、消费与实际收益，并按刷新、切档、旋转和重启复验。每项留原查询、原始行或页键、读出值、绘制点、断言差异、理由和复测编号。非空夹具必须能画并验证可见。现场确实无样本时只报告真实状态。

## 4　新增反例与处理

**原件、检查键与目录。** 旧联检合成夹具将正文换成一行任意文本、用 96 个无关键填满收据，重算摘要后仍能得到一致结论。现按 422 的 ReportSemanticVerifierR31.java 第 35–78、85–105、375–401 行复核旧结构。只读同目录 inherit.tsv 的 KEY 行，按名称集合逐项对齐 96 个检查、44 个指标、82 项能力、20 项矩阵、16 张逻辑表和 47 个面板。12 章与第十二章的完整证据使用同一水位，核任务、快照、提交、原始导出状态和可用的安装包摘要。检查旧目录各页的 check_result，逐键核执行、领域结果、健康及履约状态。检查失败、超时可以如实交付，少键、重键、换键、与目录不一致均不得签收。复算目录页数与原 catalogHashXor。该字段采用原实现的逐页摘要异或，不能代替外部原件身份核查。

**单期与家系。** 当前产品 Binance1-PK10 的所有日历格按 StageClock.due 的 UTC 日期和日编号 0001–1440 复算，scheduledMs 与期号一致且相邻差 60000ms。日期跨界连续。未受阻格的本期结果首见时间如已知不得早于该期计划前 999ms。遇到实际时钟异常保留原值、指向阻断，不把异常改成合法时间。日历和分母仍须独立从权威源复验，未受阻格的 cutMs 不得晚于计划上期时间加 5000ms，含未出手格。有更早封盘时保留原截止。逐期沿直接 factorRef、直接 creationRef 所列 factorRefs、trainingRef 所连接 creationRef 的 factorRefs 三路合并去重，每一个有效输入的 asOfMs 都要严格早于本票冻结。实际使用的训练还需可核的 datasetHash 与 splitHash，均为小写 64 位十六进制 SHA-256。时间相等、仅间接引用的未来因子、缺训练切分摘要都要构造反例。原票不删，按第 1 节留 blockerRef 和缺证诊断。更深的祖先与训练分样本边界仍需回到生产回执逐一核实。

**同帧图表。** 在每项 CHART 的 observed 中再保留以下四个键。verifiedSource=true 时 frameHash 由源端生成，其余情况为 null。取固定顺序的字符串数组 [buildId,scopeId,view,role,sourceFrameKey,originalSha256R35]，以 UTF-8 无 BOM 紧凑 JSON 序列化后取小写 SHA-256。序列化等同 Python 的 json.dumps(values, ensure_ascii=False, separators=(",",":"))，禁止尾换行。sourceFrameKey 取不可变源帧唯一键，须能回查原版本、输入及水位。无源摘要或无键时不得宣称已验证。画图与消费分别从各自原回执取得这组输入计算摘要，禁止将源端值复制到另两栏。

- shown=true 要求 displayFrameHash 等于 frameHash，drawRef 为 evidenceRefs 中独立的可见回执键，与 consumerRef 不同。shown=false 或 null 时这两项都为 null，失败沿用 failureRef。
- consumed=true 或 false 时 consumerFrameHash 必须等于 frameHash，其余为 null。训练成功不能证明页面可见，页面可见也不能证明下一代调用。后台有消费但前台未访问时允许 shown=null。
- 任一回执错帧，保留异常原件，汇总中只承认已核实的部分。S07.1 必测只替换消费帧、只替换显示帧、复用同一证据键三种错误。离线检查对照三个声明，应用及 CI 必须分别从原回执重算。

**区段和构建。** 同一 origin 内 pathLabel 唯一，生成物和依赖同名时用稳定的模块、变体或来源代号消歧。原始路径另存受控映射。已知文本行按从 1 开始的闭区间登记，换行字节归前行。相邻区段可共行或紧接下一行，不能倒序、跳行或遗漏尾行。空文件零行。TEXT 缺 encoding、lineCount 或 codePoints 需标源码证据不完整并给 reasonCode。某 buildId 明确 NOT_PACKAGED、EXCLUDED 或 REMOVED 时，不得将该构建的执行命中或具备完整覆盖的未命中记在该文件上。测试变体单独建号。不能由这项一致性检查推断原件已覆盖，还须按 source_audit.md 回读实际构建输入和原始字节。

## 5　运行和边界

```bash
python3 -B join_test.py
python3 -B join_check.py "$NEW_SINGLE_ZIP"
```

联检在同一归档内调用两套独立结构检查逻辑，另验命名、必需旧成员、原收据的章节与指标数、96 个检查键的集合及对应目录记录、旧正文摘要、诊断或显式原始模式、日历边界、出手时钟、因子与训练、逐图角色、二进制字段与修复单。原始模式核已装 APK 和快照实际字节，artifactSha256 取安装原件，外部构建证书仍需另验。脚本没有向外发送任何内容。宿主联检用标准库读取旧 R30_REPORT.json，上限 128 MiB。超过则返回 DOCUMENT_OFFLINE_LIMIT，须在受控宿主增加有界读取能力再复验，禁止删减正文。手机沿用原生有界路径。离线核对不能代替应用原有完整正文、附件、分卷与来源校验。

十组联检测试以合成数据重算两个根和收据，验证坏证据不能因摘要自洽而通过。0 仅表示这些内部约束一致，1 表示不一致或读取错误，2 为命令参数错误，3 表示未提供或整体缺失。旧任务依旧按原读路径处理。只有八件的过渡包不能作为本次新版交付。在无法获得真实任务状态、权威日历、原始证据目录和签发系统时，离线工具无法证明不存在自洽的删改，无法认定预测有实际增益。
