# 从“步骤都有记录”到“同一后代真的被用过”

沿用[修订 14 的四项交接](../STARCORE_R34_4_FIELD294_REV14/INTEGRATION.md)，其中 XR04 增加下列字段与读回。旧验收键全文保持不动。新的 [wave15.py](tools/wave15.py) 在 index、candidate、published 都核同一组附件。

<a id="ev01"></a>

## EV01　按同一个模型跨期追到下一次反馈

**W10/A30，A01、A19、A27、A28 联验。** W01/A01 先按通用独立原件格式提供适配器，后续各批随生产者交付相应字段。W10 合跑。接线点为 AutoFetchService.java、SettlementEngine.java、RollingLearnerR343.java、ResearchDirectorR952.java、UnifiedResearchChoiceR932.java、V51RuntimeOrchestrator.java、V51Repository.java 和原消费者，不增加第二套业务数据库。

修订 14 校验已经核八段顺序和哈希格式，但只看匹配的文本，替换 child、改样本量或把两边都写成同样的错误值仍有通过风险。修订 15 用 19 个新增构造逐一确认旧校验的局限，再用新校验拒绝。另测复用角色原片、跨运行、跨对象、替换入口、替换证书、缺段及改写来源七例。自测不触发交易。

**按实际证据生成。** 使用 [integration15.py](tools/integration15.py) 和 [integration14.py](../STARCORE_R34_4_FIELD294_REV14/tools/integration14.py) 两组字段。JSON 哈希的统一编码采用 UTF-8、键排序、无空白分隔符、保留 Unicode、禁止 NaN。原文件摘要直接按原字节计算。证明对象须来自应用原件和独立读者，不能使用自测生成器。

- XR04 的 producer 与 consumer 都有自己采集的 trace。顶层另附 stageRefs，八个键为 draw、training、child、independent、proof、decision、settlement、consumption，每项为相对本批目录的 path 及 sha256。引用的公共业务收据包含 identity、run、objectKey、stage、source、facts。source 指向原始证据文件，facts 为该阶段业务事实，去掉 receipt 字段。该文件实际 SHA-256 才能作为相应阶段 receipt。两方可以引用同一张公共收据，但须各自复算业务字段。
- 本例的 trace 本身是 JSON，含 identity、kind、entry、run、objectKey 与 observed。每个 observed[阶段] 有 facts 和 extract。前者含 receipt，后者指向该角色独立导出的原片。原片需与公共来源文件区别，须保留独立查询来源、参数、输入与真实结果，不得用相同原片改文件名重交。每个 path/sha256 都必须可在批次目录内独立打开。原图、原库、签发身份和生产入口还须人工或专用适配器核对，校验器无法证明任意原片由真机产生。
- draw 与 settlement 均增加 drawNumbers、firstSeenAt，用十个号码和期号按原 R815_DRAW_V2 重算。前段 draw 另带 numbers、position、actual、hit、frozenAt、deadline、openedAt。两次都验单位置 K3 和结果。training 只在数值实际应用后报告 steps 和前后版本。接收后段反馈的 consumption 带 issue、decisionId、versionBefore、versionAfter，后两者必须不同。没有可更新动作时保留原证据，不拿该行签正例。
- child 增加 calendarId、firstIssue、lastIssue、exclusionRule。independent、proof、decision 均带同一 calendarId、child、program、experiment、frozenModel。independent.rows 依 TargetIssueResolver.java 的 12 位期号、每日 1,440 期逐个列出预登记起止的完整范围，包含合法排除项。每行带 issue、calendarId、child、program、experiment、frozenModel、partition=INDEPENDENT、status 和 openedAt。SCORED 行还需 freeze、settlement、frozenAt、deadline、firstSeenAt、settledAt、drawNumbers、drawHash、numbers、position、actual、hit。EXCLUDED 需 rule 和 reason，规则必须预登记，排除行不得写入命中分母。未解决项不许改成排除。判定合法性由原协议与独立读取核实。封存文件只读，正式决定必须晚于此窗口。
- independent.calendar 取完整 rows 统一编码后的 SHA-256，n、hits 分别取实际计分数和命中数，proof 携相同三项。真实计数和机会分母同时保留，核对各协议要求。用 [QF02](QUALITY.md#qf02) 复核跨窗口污染，不能以工程自测的小样本代替自然资格。

**验收边界。** 当前通用检查能拒绝格式、关联、顺序、算数和原件摘要不符，不替代授权算法、模型梯度、完整日历来源、退役政策、正式证书核验和自然效果。选择有资格的固定一个或多个模型做隔离测试，正式写入仍只能由原门触发。反例另跑，原始账与隔离工程账永不混合。没有合格样本、没有签名或没有真机均如实列为未验，不能用自制正例补齐。
