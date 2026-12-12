# 对照原报告重算抓取、来源和历史

手机 294 的完整报告外包 SHA-256 为 `48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264`。本次重新打开外包和内层 90 份正文，按 job、源提交、清单和快照核对。全程没有改写手机文件。以下行号从应用 296 的 `app/src/main/java/com/ethk3/novaonepro/` 起算。对比 294 → 296 的 app/src/main，7 个文件有差异。ApiClient、FetchLedgerR925、DatabaseCoordinator、DbStore 和两份 IssueTimeline 源码相同。AutoFetchService 有改动，主要在 3392–3494 附近的投递顺序。重现见 [脚本](tools/field12.py) 与 [逐轮毫秒数](audit/field12.json)。

<a id="f01"></a>

## F01　W02/A06　响应回来后，开奖写入之前还有两次同步等写者

**实测。** 同一次服务实例 23 轮，5 轮有持久读回（2 次新写、3 次重读），2 轮总截止，另外 16 轮各只有一次 HTTP 200，全部停在 INGEST_AND_DURABLE_READBACK。错误链逐一为 R48_DRAW_SAVE_RETRY_REQUIRED → F01_WRITE_FAILED → CP3_DB_BUSY_DEADLINE。16 轮的耗时相加可以复原每轮总时长。所有粗体数值来自原单调时钟。

| 16 次失败的互斥时段 | 最小至最大毫秒 | 合计毫秒 | 可判定的范围 |
|---|---:|---:|---|
| 唤醒 → 响应体收完 | 250–565 | 4,541 | 有发起前准备和传输 |
| 收完 → decodedMono | 4,016–4,093 | **64,476** | 包括响应回执、校验、解析、载荷回执和绑定。单独的 decode 计时只包住解析 |
| decodedMono → writeSubmittedMono | 0–8 | 41 | 绑定后至提交入库请求 |
| 提交入库请求 → 轮末 | 2,250–2,321 | **36,102** | 含写入失败及收尾 |
| 合计 | 6,527–6,833 | 105,160 | 仅上述 16 轮 |

按单次请求的响应体 SHA-256 与此前有读回的轮次匹配，**15/16** 已有相同正文的读回。第 10 轮不同，正文到第 11 轮才出现本组读回。该数据不等于 16 个不同目标漏开，也不能按哈希直接跳过本轮校验。另两轮有多次 HTTP，分开处理。原报告的 107、17、2 为上一轮启发式标签，详见 [逐槽复核](release.md#qa12-1)。现有抓取时钟没有两笔回执各自的开始和结束，无法断言每笔恰好卡住两秒或指定锁的拥有者。

**源码顺序。** ApiClient.java:663–664 结束 httpMs 后同步调用 complete。FetchLedgerR925.java:208–231 在记下待处理回执后运行 R925_FETCH_COMPLETE。ApiClient.java:1116–1122 在校验回调中调用 payload，FetchLedgerR925.java:267–317 再执行 R925_FETCH_PAYLOAD。ApiClient.java:90–103 的 decodeMs 只包解析。142 行调用 bindParsedResultR82，FetchLedgerR925.java:516、527–528 才记 decodedMono。所以报告可同时出现解析很快、响应体到绑定很慢。DatabaseCoordinator.java:91、97、1053–1059 给这两笔写和 R914_DRAW_SAVE_ATOMIC 都分配 DRAW_INGEST，每次进入默认有独立的 2,000 ms 期限，还受已有更早期限约束。DbStore.java:2345–2372 的开奖、结算入队和事件仍须等第三次写。

**代码修改。** 沿现有 PendingBeginR31、PendingResponseR31 和 DrawBindingR82 改。给通过校验的 LIVE 请求增加不可变的来源、校验决定、原响应时点、最新期与摘要。把 payload:282–304 的 SQL 提取为只能在调用者事务内运行的方法。不要在回调中等待两次完整写期限。主路径在现有 DbStore 事务调用 observeDrawWithinR82 以前，先写原 begin、响应及决定，核对 request、payload、provider、时钟、角色、issue、drawHash。确认同一条决定后再调用既有写者。正常成功、已有提交重复、并发回写、延迟保留四种结果分别读回。以下是事务顺序示意，方法名以应用为准。

```text
onBody(request, bytes, clocks) → retainExactResponse(request, digest, clocks)
onValidation(request, decision) → attachOnce(request, originalDecision, frozenSource)
if rejected or no draw → boundedReceiptQueue(request, decision, retryAt)
if admitted → existing draw writer, one shared absolute deadline
  begin
    ensureReceiptWithinR31(db, request)
    persistAndVerifyDecisionWithin(db, exactTuple)
    observeDrawWithinR82(db, draw)
    insertDrawInternal(db, draw)
    if accepted → canonicalDrawWithinR82 + settlement enqueue + acceptance event
    if deferred/conflict/outside → preserve original classification and trace
  commit → independent readback → retire pending tuple by exact identity
  rollback/unknown → preserve tuple, recheck durable identity, bounded retry
```

拒绝、无结果、备源失败和封存迟到的回执仍有各自身份，原传输超时、429 退避和冲突检查继续生效。异步队列只接非关键回执。队满时保留未完成 DTO 的所有权并施加背压，禁止静默挤掉活动请求。进程死亡且仅有内存原件的，恢复时报告缺口，不能用新请求重建旧时间。旧版只含 HTTP_OK_BODY_RECEIVED 的原件可读，缺少本次校验决定时不得自行推断已接受。不可在 SQLite 事务内部先清 pending。重复正文也须保留本次传输身份，并核对同一期原开奖、结算任务和新期请求均完整后才省掉重复的重写。

**验收。** 轮 1–8、10–16、18–23 分别作为三组顺序样例，9、17 单测多路。受控锁占用、成功、真实重复、同请求异正文、提交后杀进程、读回失败、回补抢先和限流分别回归。记录 complete、payload、等待、事务、提交返回、独立读回、业务派发的单调时钟与退避，失败路径也写结束点。10 轮失败不得因同正文后有成功而回填。W02 在原写者上核实一次事务和回滚，W03 以真实轮询重验 1 秒目标和漏槽分解，W04 分别验当期结算及下一期准备，没有完整计时的样本标未知。

<a id="f02"></a>

## F02　W03/A07　带新鲜度校验的历史回补会被登记为 LIVE

**路径。** AutoFetchService.java:11502、11512、11529–11536 用 fetchHistoryFresh 和 fetchTodayBackfillFresh 执行快速回补。ApiClient.java:161–172、214–223 两个方法都传非空校验器。1126 行用 gate 是否为空选请求角色。FetchLedgerR925.java:137、146 将其存入 request_role。strategyv2/IssueTimelineWriterR30.java:156–162 还有外层 LIVE 优先规则。对同一条已接受的最新行，FetchLedgerR925.java:569–575 只在 issue 与 latest_issue 不等时降为 BACKFILL。另一方向，若 payload 写入失败只保留 complete，latest_issue 为空，重建响应后实时事件也可能降为 BACKFILL。IssueTimelineWriterR30.java:190 的头按 issue+drawHash 先到者占有。ReportSnapshotR30.java:477 与 IssueTimelineR30.java:161–164 按 LIVE 和头身份汇总。

**实测边界。** 提取原作用域、选角表达式和降级判断，在 JVM 输入有校验器且 head 相同，得到 LIVE→LIVE。无校验器为 BACKFILL→BACKFILL，最新期为空时有校验器的输入为 LIVE→BACKFILL；外层 LIVE 加内层空校验器仍为 LIVE。未在 294 给这几种错分推算发生次数。

**改法。** 把请求目的作为显式参数从业务调用者一路传入 executeGoverned 和 begin。普通轮询 LIVE，快速历史、日期恢复、旧缺口 BACKFILL。校验器只判断内容；嵌套请求按 requestId 恢复外层语境，不继承其他请求的 LIVE。分别保存发起目的、返回行在页内的角色和最终采用结果。普通历史头仍可驱动真实“当前期获知后投递”，但不能把历史快照冒充实时抓取。第一笔落库事实不可改写。对同一 drawHash 有真实 LIVE 请求时另存首份合法实时见证，归因按请求和原观测时钟配对，不拿回补的时间给后来的实时请求。旧行缺证明标来源未知。

**验收。** 历史先到、LIVE 先到、相同正文不同身份、同请求不同正文、HTTP 已收校验写受阻、不同日期、备源、线程复用和嵌套恢复都要测。每期仍仅一条权威开奖、一次结算，一条合规的下一期请求。分母同步在 A03、A13、A30 对账，不能借此把没有及时预测的期从登记机会删掉。

<a id="f03"></a>

## F03　W05/A15　启用旧种子回放时，首尾同时在热库的完成条件不可用

**条件核查。** AppConfig.java:17、20 两个开关在 296 关闭。AutoFetchService.java:1660–1669、6103–6119 受开关控制，本条用于旧数据兼容和防止误接。HistoricalDrawImportEngine.java:17–23、38–47、57–83 把一万行的首尾期同时存在、数量与完成标记耦合。解压实际 history_seed.csv.gz，10,000 期各不相同，号码均为十位排列，按每日 1440 期序号有 6 处不连续。另有 70 处时间差不等于 60 秒，两个概念不能混算。以保留最新 5,000 期的内存 SQL 对照，首项为 202603051407，末项 202603110295，原首期 202603010251 已在窗外。无法再凭热表两端校验一万行。实验没有执行 Android 导入，也不把旧种子认作当前游戏真实历史。

**施工与验收。** 维持原开关。若现有资产需恢复，先验游戏、来源、数据许可、版本、摘要、期号和可见时点，未知域隔离。导入进度使用原件摘要、已核分段、最后游标、可重读归档及兼容版本。热窗由当前实时权威数据决定，禁止扩大或回灌，不得把旧版导入器直接接到当前服务。绑定训练从合法只读材料按期重开，遇缺口切段。模拟完整导入、处理半途重启、5001 期淘汰、首段归档丢失、同一期冲突及游戏不符。正确输入重开不得重复导入，缺失只恢复缺段，任何回放均不生成赛前真样本。
