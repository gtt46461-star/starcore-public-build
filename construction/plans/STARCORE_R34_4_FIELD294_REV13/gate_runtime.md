# W03 交接复审　备源切换和正式冻结的来源证明

应用基线 296，文件均相对于 `app/src/main/java/com/ethk3/novaonepro/`。下列两项补充修订 12 的 F01、F02、RT12-1。共同原则是保留三件独立事实，即请求为什么发出、哪份内容获准用于什么用途、实际被哪笔开奖或预测采用。

<a id="gr1"></a>

## GR1　W03/A07　已到下一期的响应怎样既让出备线，又能供历史结算

**会引入的回归**　RT12-1 要求把年龄 95 秒的主源 A 交历史通道，并尝试备源 B。若只改 `ProviderFreshnessGateR3611.java:22–46`，A 的实时拒因 AWAITING_NEXT_ISSUE 会被 `ApiClient.java:1116–1123` 直接当作载荷拒绝写入。`FetchLedgerR925.java:284–298` 使用的原分类器对 HTTP 200 和该拒因给出 PAYLOAD_REJECTED_BUSINESS。此次主机复跑第 560–563 行，历史写入也会被原校验拒绝，报 HTTP_REQUEST_NOT_ACCEPTED_SOURCE_RECEIPT。仅改为 accepted=true 又会在 `ApiTransportGovernanceEngine.java:436–455` 提前返回，B 根本没有机会。两线都拒绝时，第 490–498 行只返回空正文。等待选线结束后再绑定 A 还可能经过 `ApiClient.java:565–586,1151–1160` 读到 B 的线程局部请求号。

**改正合同**　W02/A06 先让 F01 的回执接口携带不可变请求号和校验决定。旧版的 status 与错误原因保持原意，不能把拒绝改写为成功。W03/A07 再按以下位置施工。

1. 在 `ApiClient.requestGet` 开始时为每次实际 HTTP 尝试固定 requestId。在 `executeGoverned` 的传输适配器和 `auditedGate` 之间携带同一个尝试对象，至少含 id、来源、原响应摘要、完整性、时钟和请求目的。将 `rawSuccess`、`bindRawResultR82`、`bindParsedResultR82` 的输入固定到这个尝试，禁止事后用线程上最后一次 id。未指派新 id 就超时的尝试不能继承上一个 id。
2. 保持原 PayloadDecision 的实时选线语义。只有通过游戏、号码、时钟、响应完整性、冲突、历史范围等原校验，且**唯一实时拒因是 AWAITING_NEXT_ISSUE** 的有效旧行，才另记历史验收结果。在下一条线路执行前保留原请求绑定。保留本轮投递对象至传输返回，成功、无新结果、备源超时和进程内取消分别归还其所有权。停止后不触发新预测，恢复沿持久原件对账。
3. `DbStore.java:2345–2369,2617–2629` 分别为实时和历史写入者。历史验收与旧行绑定在原历史分片事务内先写再核，独立带上经验证的历史用途、原请求、正文、开奖、来源和角色。为 `FetchLedgerR925.checkedBindingR82:546–565` 增加明确用途入参。历史调用须同时命中同一尝试的独立历史验收原件及允许的实时拒因，才能在历史分支继续。禁止将 PAYLOAD_REJECTED_BUSINESS 加进通用白名单。不得因仅见 HTTP_OK_BODY_RECEIVED 而推定已校验，旧行保留原义。继续走 `observeDrawWithinR82 → insertDrawInternal → canonicalDrawWithinR82 → enqueueConfirmedWithinWrite`，冲突和延后沿原分类退出。按原去重键只结算一次。
4. `FetchLedgerR925.timelineDrawR30:568–575` 同时保留原请求角色和本行采用用途。历史专用行即使恰为页首也不算 LIVE 最新，不得在后续重放升级。按 F02 另存真实 LIVE 见证。业务派发只重读当前权威库头并检查原期限，不能从过期旧期行直接发预测。沿 F01 共享本轮绝对时限，历史及拒绝回执不阻挡实时写者。

| 对照 | 预期实时出站 | 预期历史出站 |
|---|---|---|
| A 已旧，B 准时 | 仅 B，携 B 的请求和摘要 | 仅 A，保留 A 的拒因及单独历史验收 |
| A、B 均已旧且内容相同 | 无 | 保留两份来源回执，同开奖业务只有一份 |
| A 历史验证失败，B 时钟隔离 | 无 | 无。保留各自失败原因 |
| A 新鲜且合法 | A 立即交现有实时入口 | 不为同一行另补历史义务 |

<a id="gr2"></a>

## GR2　W03/A10　正式冻结必须绑定这次确实采用的开奖回执

**故障条件**　F01 把校验决定和开奖写到同一事务，仍保留有决定但冲突或等待的请求。`DbStore.java:2352–2363,2394–2410` 中部分分支跳过 canonicalDrawWithinR82，回执与已采用开奖因此有不同含义。`RuntimeEventHooksR926.java:68–74` 调用 `Batch2GateEvidenceR926.java:173–183,259–309`。后者仅按 base、两项时间与三种状态筛出排序第一行，未校验请求和开奖绑定，也未取 role。对照库先采用 A，再加入截止前较晚、没有开奖关联的 B，原 SQL 选中 B，原 sourceEvidence 仍报 PREDRAW_SOURCE_EVENT_BOUND。把 A 对应的号码改成另一排列，或破坏绑定事件正文摘要，原方法也报已绑定。此处验证的是来源证明，未执行完整授权，不能推断实际发生了错误交易。

**改正合同**

- W02/A06 的 F01 原事务沿用 `FetchLedgerR925.java:578–614` 的 FETCH_CANONICAL_BINDING_R82 / DRAW_COMMIT_LINKED。事件 attempt_id 是 HTTP 请求号，epoch_id 是 draw_fingerprint。事件的 payload_hash 覆盖事件 JSON，JSON 内的 http_payload_sha256 才是 HTTP 正文摘要。两者要分别复算。冲突、延后、仅已解析记录都不能取得这项绑定。只做重复读优化时保留首份采用证明和本次独立读回，禁止把新响应冒充首写。
- W03/A08 在 `AnalysisRequestStoreR36.ensurePending:65–133` 创建请求时，为同一 target、generation、requestHash 固定所采用的 base 回执引用。优先从已提交的同一原请求交接，恢复时按既有冻结引用或可唯一确认的原始采用事件恢复。多个关联而无法确定真实来源时留未知。可在已有事务用 `RuntimeEventLedgerR926.appendWithinTransaction:330–350` 写版本化来源引用，去重键含目标和本次请求身份。重复插入须按键重读原文并核相等，否则报冲突。A09 补齐前史时保留原前驱来源，新增行按各自可见时间进入合格的新输入代次。不要用后到的重复回执替换。
- W03/A10 将 `sourceEvidence` 改为以该引用精确取原绑定，再由原请求号读回 `v57_fetch_ledger_r925`。逐项核对游戏、期号、请求目的、采用用途、provider、HTTP 状态、正文、绑定事件、十位排列、原 openTime 及 `DrawHashR36.java:24–35` 的 V2 摘要。V2 不含时间，须单核 openTime。保留原截止和时间校验，核对实际读取原件的时点与同启动单调时钟。事件内 created_at 不代表 COMMIT 返回，跨启动或丢失返回时分列未知。A07 的历史专用行不得成为实时取证。正常回补先到且启动了合法分析时如实登记 BACKFILL，准入依原正式策略，不能冒作更早的 LIVE。
- W09/A28 复验新 hash 进入 `dataHash` 及最终证据，普通和 prepared 恢复必须读到相同来源。遇未知、冲突、旧版证据不全时，优先在正式门前识别并按现有策略处理，保持合法影子通道。最终事务发现身份漂移仍须整体回滚，禁止在事务后改写授权。保留 `Batch2ContractCoreR926.java:201–241` 的原始约束。历史无定位凭证不可重签。F02 的报表按实际请求分开统计，首份 LIVE 见证不改写原预测输入。

**复现与验收**　运行 `python3 -B tools/gate_runtime.py /path/to/296`，需要 JDK 21 和 Python 3.11+。脚本核验七个源码文件。GR1 在 JVM 运行原分类器、原绑定状态分支，另给双用途路由的参考断言。GR2 使用原回执表、事件表 DDL 及原来源选择 SQL，在内存 SQLite 运行，查询结果交原 Java sourceEvidence 方法，游标和时钟等采用宿主适配。七组包含单独合法记录、后到未关联、异号码、事件摘要损坏、回补先到、来源未知、过截止。参考检查直接给定 A 为已采用请求，只检验来源关联。上线前还须由真实入口生成这一引用并实测提交时钟。

在 `app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java` 及 `tools/r344/b04_realtime_cases.py` 增设双线、双旧、双源同一期冲突、写后掉回执、重启、历史先到和来源漂移。按每个真实请求核原文及采用事件，重开相同一期的请求、预测和结算。W03 使用正常影子入口先签来源，W09 在独立受控资格正例中加验最终授权。脚本未运行设备、网络或完整业务事务。

脚本的 GR2 样例限定 base 位于响应页首。非页首回补按真实请求号、原绑定事件和目标行查证，不得给整页加上目标期等于页首期的过滤条件。
