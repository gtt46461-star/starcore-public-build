# 18 张研究图逐图签收方法

在本方案根目录运行。两个命令在无网络、仅有 Python 3 的环境可用。

```sh
python3 tools/check_research_receipts.py --self-test
python3 tools/check_research_receipts.py /path/to/case-set/manifest.json
```

批次工程测试和手机后验各自交一份清单。普通后台服务、正式研究调度、模型或报告只读入口执行后，施工方将真实回执原件保存在同一取证目录，再生成以下索引。表、ZIP 内成员或日志记录保留原字节；从数据库投影时把原主键、快照、筛选条件及源报告/数据库指纹带入投影。工程私有种子和可控输入标 ENGINEERING；手机 FIELD 填实际安装源码。294 的诊断 ZIP 是诊断基线，没有这份新增索引不能推断新方案已施工。

## 文件合同

最外层 JSON 有 format（STARCORE_RESEARCH_RECEIPTS_1）、scope（ENGINEERING 或 FIELD）、sourceCommit（40 位 Git SHA）、quality（NOT_EVALUATED_BY_THIS_TOOL）、capture（取证身份 JSON ref）及 charts。charts 严格包含 R01—R18，每张是非空案例数组，同图 name 唯一。`ref` 表示 `{"path":"originals/…","sha256":"…"}`，SHA-256 取所指文件原字节，路径相对 manifest.json 的目录。下面用“生产回执”和“消费回执”称呼现场原件的带来源索引；任何归一化记录均有 original 指向原始事件，不能用一条人工编写的摘要证明业务执行。

| 对象 | 必须给出的字段和取值 |
|---|---|
| capture | scope、sourceCommit、runId、sourceArtifact（此次工程原始运行产物或手机报告原件 ref）。同一个取证包里的来源事件均绑定此 capture 文件 SHA。 |
| 正常案例、工程反例 | name、status、producer（生产回执 JSON 的 ref）、consumer（消费/拒绝回执 JSON 的 ref）。 |
| 生产回执 | chart、scope、sourceCommit、entry（类/方法及运行入口）、original（ref）、product（实际图帧/产物原件 ref）、domain。APPLIED 和 NO_ACTION 还带 labelsUsed（布尔值）、latestLabelOrdinal；确实用了标签必须给出最后序号，无标签明确为 false 和 null。 |
| domain | datasetHash、inputHash（64 位 SHA）、sourceRun、revision（非负整数）、abi、role、target、parent。APPLIED、NO_ACTION 另给 throughOrdinal、availableAt，消费端填 decisionOrdinal、preparedAt，使用同一时钟与序号定义。来源截止严格早于决定，availableAt≤preparedAt；有标签时 latestLabelOrdinal≤throughOrdinal。填原合同身份。范围型图的 target/parent 按生产合同用固定范围键或明确的无父对象域键，两端完全一致。 |
| 消费回执公用字段 | chart、scope、sourceCommit、entry、original（ref）、consumerVersion、name、status、producerSha256（生产回执文件 SHA）、sourceDomain（完整复制当时**被读来源**的 domain）、changedObjects（整数）。consumer 的自身角色和下一作用目标保留在 original；例如 R15 由 SELECT 研究来源改变另一个研究运行的分配。 |
| producer/consumer 的 original 事件索引 | JSON 对象填 chart、scope、sourceCommit、captureSha256、phase（PRODUCED/CONSUMED）、entry、eventKey、fragment（该原始事件片段 ref）。entry 用后端或研究所有者的 类全名#方法。两端必须是不同方法、不同事件键、不同原始片段 SHA，不能把展示 Activity、onDraw、同一个截图、同一个数据库或报告整包当作这两次执行。若同在一份日志或数据库，保留原容器和可定位的两个不同事件片段。 |
| APPLIED | 游标、预算、参数、样本选择、规则、训练候选等某个真实对象发生变化。changedObjects>0、kind、objectId、consumeKey、decisionOrdinal、preparedAt、before/after 两份对象快照 ref。回放和资源分配的 budget 必须大于零；其余无预算合同的行动给真实业务对象即可。正常 APPLIED 和 NO_ACTION 中仅 R08 可读 TRAIN，其他可动作图仅 SELECT。新建对象的 before 是同一主键创建前的可复核“无记录”读取回执。记录真实业务字段差异，只改时间戳不能签收。 |
| before / after 对象快照 | 两份 JSON 同 kind、objectId；rawState 是对应时点实际业务行/模型原件的 ref，businessFields 为实际业务字段。键清单和受支持类型定义在 object_snapshot。现行键包含 selectedWindow、temperature、研究预算、选取的父代等，语义可用 AST/weights/action/rule 的实际哈希表达。计时、写入时间或哈希信封外壳改变不会算业务变化。APPLIED 要求业务字段和 rawState 均真实改变；REJECTED 必须附上可定位的同对象、相同业务状态与相同底层状态内容 SHA，原件片段可独立验证未写入。新动作 ABI 需要扩充时，按版本更新此映射及正反例。 |
| NO_ACTION / REJECTED | changedObjects=0、具体 reason、gate（正常消费者的门槛输入/判定原件 ref）。NO_ACTION 表示真实走完决策后不需干预。REJECTED 用在反例，带实际错误对象、拒绝原因、前后状态和运行入口。用事后写的理由补一份“拒绝”无效。 |
| READ_ONLY | R11/R14/R18 才适用，changedObjects=0、sourceKeys（完整、非空、无重复原键列表）、readback（本图只读消费者独立查询/遍历的结果 ref，不得使用生产原帧、生产回执或生产事件片段）。R11 使用 CONFIRM，R14/R18 使用 FUTURE；读取并展示可以包含原始断点。不得为提高“消费”计数给这三图添加优化写路径。 |
| BLOCKED / UNKNOWN | 案例仅需 name、status、trace（JSON ref）；trace 带 chart、scope、sourceCommit、name、status、entry、reason 和 original（原错误、缺源或观察不足的 ref）。若当时甚至没有正式产物，使用这两种状态，不虚构生产回执。 |

工程包中，15 张可动作图每张须有 APPLIED 和 REJECTED 各至少一例。可制造有依据的条件变化，从软件普通入口走到真实消费者，变化可表现为预算、记忆、剪枝、路由、校准、数据选择等。每张图不承担生出新策略的固定配额。3 张只读图每张须有 READ_ONLY 和 REJECTED，拒绝例通过已有合同验证尝试将该帧用于优化时被拒绝，原业务状态没有改变。对来源域错误等拒绝例，sourceDomain 仍记被核查的真实帧域，另将错误请求与预期域放在 gate 原件中。

现场包逐图报告 APPLIED、NO_ACTION、READ_ONLY 及其他真实状态。合法无动作不是故障，也不能计入已应用数量。只有拒绝样本、没有可读回执或含有 UNKNOWN/BLOCKED 时，状态为 INCOMPLETE。两类清单各自检查，不能拿同一份工程运行改标签作手机后验。

输出 verificationLevel 为 INDEX_INTEGRITY_ONLY，androidExecution 为 NOT_VERIFIED。退出码 0 表示索引和必要证据关系检查通过，2 表示记录合法且尚有未签项目，1 表示身份、原件哈希、合同或关系错误。每图独立列出实况数。工具核验原件是否存在、字节摘要、共同来源、先后关系、状态和重复应用；无法鉴别一组伪造但内部自洽的原件，也不重跑 Android、解释每个原始二进制格式或证明概率优势。复核者须沿 entry 到事务/原消费者重放，独立检查变更有业务意义、普通入口可达、PIT 正确、对照样本和实际份额。自然效果另用同预算、预登记、独立未来对照；工程签收、手机可观测和自然质量分别记账。
