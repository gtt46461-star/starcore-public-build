# W03/W04　从开奖结果到下一期冻结、当期结算的交接

修订 9 对此部分的补正见[本版施工与核验](RUNTIME_CAUSAL.md)。

适用生产源码 `3d1743718be7905fd700856f6a336e26afe9f7c9`。下列源码位置相对于 `app/src/main/java/com/ethk3/novaonepro/`。294 原报告中 0327、0328 两个已绑定请求分别只有 13、14 行连续历史，两份历史哈希在修订5中已复算；0326 无绑定哈希。以下另外核对的是 296 的控制流、旧数据兼容性及可重复施工用例。本次没有执行新 Android APK 或重现手机写锁。

## RT1　24 期须贯通真正的取数、写入与重新唤醒

原 A09 规定正式周期路径最少 24、普通旧合同保留 12。还有四处施工边界需要同时落地。

| 位置与旧行为 | 可施工改法和验收 |
|---|---|
| `DbStore.savePredrawSuffixWithReceiptR342:2551–2576` 以 MIN_LIVE_HISTORY=12 读最近行，满足即回 ALREADY_DURABLE；随后 `R36AnalysisHistoryPolicyR364.bootstrapSuffixR32:33–44` 只接受 **单页** 自带完整连续窗。只向它提交缺失区间会走 SOURCE_SUFFIX_INCOMPLETE。 | 在原方法增加正式路径 required 与目标 base 的重载，原 12 期调用继续沿原合同。按同一权威 base 计算距离 0 到 required−1 的期号集合，在有界页合并数据库已有的干净原行和已核准的新行，按期去重排序，冲突转已有权威更正通路。支持原已存 13 行加单页补齐其余 11 行，也支持补段分两页、含重复 base、某页乱序。有缺失只回缺段，不能用总条数冒充连续。 |
| `DbStore.saveHistoryPageR32:2582–2583` 明文拒绝任何 bootstrap 批超过 12，抛 R32_SUFFIX_BOUND；该函数另有每次 8 行让出写者的分片。 | 沿原私有调用链传递同一个、受上限约束的 required。保留每片 8 行及事务间让出写者；可只写经比对确实缺失的合法行。最后从 DB 再读同一 base 的 required 个连续期，检查开奖尚未越过固定目标并唤醒。写入中途到下一期，保留已确认历史，禁止旧 target 获得 ready。 |
| `AutoFetchService:2713` 恢复时只读最近 12，`PredrawTailRecoveryR32:31` 判是否请求历史；`AutoFetchService.recoverPredrawSuffixFromPageR343:3705–3720` 按 receipt.ready 发 recheck。 | 正式 owner 的恢复探针、ready 回执及 wake 均使用同一 required。冷启动有 12/13/23 行的情况可触发补齐；24 行已到却丢了最后一次 callback 时，服务按已提交权威开奖水位仍能重建当前待办。旧纯 12 期消费者仍收到原结果。 |
| `AutoFetchService.prepareAnalysisHistoryR364:4645–4698` 短后缀安排 quick history、回补然后抛依赖等待；`scheduleQuickHistorySyncR71:11455` 合并调度，`performQuickHistorySync:11476` 有 1800ms 抑制。 | 留存任务的目标、所缺范围、最早下一可试时间及硬截止。已排队同一回补时合并唤醒；原有 1800ms 抑制、服务端退避、过期或新目标不能造成“HTTP 未跑也算补齐”。不在分析租约内同步联网。新数据可用时优先唤醒当前合法目标，网络回调晚于截止只作历史。 |

`V51RuntimeOrchestrator:105–120` 的五个 B05 组件分别校验。CycleRhythmEngine.buildB05Evidence:1510 硬拒少于 24；趋势与断裂模块保留其独立 12 门，窗口与漂移组件还校验滚动窗口本身。24 行仅满足周期长度下限；就算长度足够，其他输入不合格仍须分别报错。不得为了出号删除这些校验。

## RT2　旧 13/14 行冻结输入不能被原请求原地替换

`AutoFetchService.runAnalysisRequestR36:4378–4397` 先读已有 envelope，只有读不到时才执行 prepareAnalysisHistoryR364。数据库补齐后，旧已绑定请求仍会重复读出 13/14 行。另有双层格式耦合：`AnalysisInputEnvelopeR341.decode:105,121–123` 先按 12..240 判行数，再调用 V51RuntimeInputR36.freeze 重新计算原哈希。若把公共 12 一律升为 24，合法旧原件在覆盖安装后会变成 ROW_COUNT 或冻结异常，无法复核。

1. 在 `AnalysisInputEnvelopeR341` 与 `V51RuntimeInputR36` 分开旧格式重开、可验证内容和本版前向准入。对格式版本1维持原排序、编码和 12..240 的原始散列语义；新建正式请求在真正冻结以前要求满足当前管线的最小连续数。独立取一个 294 同型 13 行包，验证原 blob、历史哈希、owner、数据库身份、deadline 与读取结果未变；不得先删旧 envelope。
2. `AnalysisRequestStoreR36.readBoundInput:733` 和 `bindHistoryHash:763–786` 按 target/generation/requestHash 指定不可变原件，已有不同 historyHash 明确拒绝。对旧短输入，记录“原件可读、本管线输入不足”，先检查 canonical 和相同身份的合法 prepared；已有 canonical 只读复用，不触发重算。旧 prepared 必须继续通过 `PreparedCanonicalStoreR335.Prepared.requireReusable`、当前 bundle、固定截止、原证书检查及原合同等价验证；无法验证时保留原物并拒绝复用，不把旧结果充作新模型输出。
3. 若已有足够的新输入、target 未开且没过固定截止、没有已提交 canonical、没有可用 prepared、原单飞/数据库租约确已释放，采用 `AnalysisRequestStoreR36` 已有 rearm 的 CAS 模式，增加用于“旧短输入”的窄分支。在同一短事务核对原 target、base、generation、requestHash、状态、到期、租约和先前原件哈希；保留旧 attempt 和原时间线，生成 **新 generation 与新 requestHash**，新输入按实际知道时间冻结。若原请求未绑定过输入，优先在原身份完成首次绑定。多个 wake/重启最多产生一次继任，过期只封存漏期。不能复活已禁用的 `rearmStalePredrawDeadlineR947`，不能给排队时间到期的目标延长 55 秒。
4. `AnalysisRequestStoreR36.fixedDeadlineF01:481` 依赖同一个已提交 base、最新 head 及权威 deadline；`TargetIssueResolver.predrawDeadlineWallR20261008:101` 按现行游戏原合同由 base.openTime 推下一期。时钟和截止同时保留开奖壁钟、单调经过时间、boot 身份，跨 boot 重新依据权威来源判断，不继承前进程的 elapsed 绝对值。已有合法 prepared 的恢复经 `V51RuntimeOrchestrator.resumePreparedR335:557–569` 回唯一 canonical 提交。已开奖且未成功持久化的 prepared 只供诊断，不得成为事前冻结或有效命中。

## RT3　把同步请求写从抓取线程移出，并保全丢通知恢复

296 把新期开奖及重复读的分析通知提前到 UI 投影前，仍有同步执行。源码可顺着 `AutoFetchService.runFetchChannelOnce:3251`、`saveApiResultDraws:3807` 的 `durableLatestConsumerR57.run()`、`handleLatestDrawAfterSave:3420`、`postAnalysisForIssue:4002`、`postAnalysisForIssueR36:4124–4165` 追到 `AnalysisRequestStoreR36.ensurePending` 的 R36_ANALYSIS_REQUEST 写事务。方法名中的 post 不能保证调用者已换线程。下一轮由同一 fetchLoop 的 finally:800 再安排，当前请求写入阻塞可能挤掉抓取时槽。294 的 107 个 slotDelay 没有逐槽锁拥有者，不能全归因于该段。

- A07/A08 在权威开奖读回后只递交易合并的轻量信号给服务现有控制/调度 handler；同步待办写入、canonical 查询、UI 读回与 broadcast 走对应 owner。不得将网络、SQLite 大查询或同步等锁移到主线程。保留当前开奖的精确结算优先信号和已投递代次。适配复读及历史补录入口，验证回调不会混淆旧目标。
- 以已经提交的开奖 head 和截止前当前目标为恢复依据。启动、已确认的同期开奖重复读、控制 handler 恢复均可将“该有而尚无”的当前请求交给同一 `ensurePending`。Handler.post 返回 false、合并信号、投递后进程崩溃必须有明细；不在抓取线程无限重投，不补发已经揭晓期预测。用服务代次与目标序号阻止迟到的回调覆盖新目标。
- 工程测试在独立的请求写入阶段人为阻塞，保持 HTTP 和开奖读回无拥塞，用 `dispatchMono/dispatchReturnedMono` 和下一 fetch 唤醒记录，验证抓取线程先返回、后续可用抓取时槽如期处理。另设真正共享写库阻塞，准确分摊开奖持久化受阻与控制投递受阻。不可用网络、429、系统休眠及 SQLite 争用分别记分母。无积压无失败时，继续验实际一秒轮询和每期截止，不将单个耗时当分位数。

## RT4　相同期号重放与权威修订要按来源分开

`SettlementEngine.executeFromCoordinatorR815:128–149` 在检查领取者的 drawHash 之前，按 target 找到 terminal 可直接返回；`SettlementTaskStoreR36.terminal:718–739` 的投影没有 draw_hash，`SettlementEngine.reportFromTerminalR36:452–467` 不再比较传入的开奖结果。此快捷读本身无法证明已有结算属于同一版开奖。前序入库有来源校验，不能从这段推断 294 已发生错赔或重复结算。

1. W04/A11 扩展 terminal 的只读投影，带回原终态确实绑定的 draw 身份，优先从历史不可变回执复核；当前任务可变行被更正过时不可充原证。统一检查正常入口及恢复入口上把 `COMPLETED` 或 `NO_PREDRAW_CANONICAL_TERMINAL` 当作“本期已经关闭”的快捷分支，包括 `AutoFetchService.queueConfirmedSettlementR57:3505`。新权威 draw 与已结算原 hash 完全相同时返回旧回执。不同 hash 或旧版缺原 hash 时交现有权威开奖对账归属，保留冲突、原回执、涉及学习/报表记录及其版本。未确认修订不得覆盖原账、二次计数或发新标签。合法纠正只由既有结算 owner 产生可追溯修订，旧标签受影响时标记所关联模型/证书须重新核实。
2. `OosAfterDrawWriterR36.settleFrozenWithinTransaction:39–48` 已区分无冻结原件与 `hasFrozenDuty`。有既存 duty 但读不到原件时走 MissingSettlementInput→RETRY_WAIT，现有 `SettlementTaskStoreR36.returnClaimWaitingForInput:1357` 按目标期、租约和开奖哈希做条件更新。无事前冻结/无 duty 才可合法结束该期的漏预测义务，之后不得向学习、命中和 REAL 分子投递。测试无需改动原有效分支以制造差异。
3. W04/A12 从同一固定的 drawHash、freezeHash、模型及目标生成学习义务；模拟“结算已 commit、研究投递未 commit”及“研究已 commit、回执丢失”两种崩溃。前者从原结算读回补投、后者读取已有学习回执；同一候选/目标数值只更新一次。旧型原件不齐时保留已知范围，不用开奖后生成的概率伪造预测。

## 必跑测试及签收件

沿用 `app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java`、`R341RealtimeTestCases.java`、`R342RealtimeTestCases.java`、`app/src/test/java/com/ethk3/novaonepro/R344B04RealtimeContractTest.java` 和 `tools/r344/b04_realtime_cases.py`。把下述用例接在原 ordinary service/DB 调用上。测试回执要有目标、原/新 attempt、事件顺序、进程/线程、输入身份、固定截止、权威开奖及其读回、被触发的消费者、结果数。仅从假表插入最终 canonical 或命中不能通过。

| 用例 | 复算和验收 |
|---|---|
| 12/13/14/23/24/25；13行本地+11行缺段补页；重复页、乱序、冲突及跨日 | 24 行完整以独立查询重读实际原号码；旧 13/14 已绑定原包可重开。补齐后的新 generation/新 inputHash 方可进入正式推理。半数写入后崩溃可从已提交的片续做。重跑不多记一次开奖或动作。 |
| 同目标的新旧 envelope、合法 prepared、提交后掉回执 | 绑定发生前后分别杀进程。恢复顺序先已确认 canonical，再原 prepared 或已绑定可用输入，确需升级才建继任。新一期开出、旧代写入、证书更换、原输入差异及迟到回执均拒绝污染另一目标。 |
| 抓取运行时请求写阻塞、独立结算继续、两个唤醒者并发、用户退出 UI | 恢复后同目标只有一份有效冻结；抓取回调不等待候选计算或请求写锁。精确结算与下一期预测的各自时限分别报告。控制回调被系统取消时，重启按已提交开奖恢复。 |
| 同期同 hash 与异 hash，通过原入库触发；有冻结缺原件与合法无冻结 | 同 hash 只回一份结算，异 hash 进入修订对账。缺原件的已有义务保留，无冻结只生成漏期终态。每个工程标签均能从对应的事前冻结与权威开奖再算，追不到的单列。 |
| 混合场景回归 | 在同一有数据升级库同时运行 ordinary fetch/结算、研究任务和普通导出；分别重开当期结果、学习义务、导出包。关闭页面/多次导出不能改变开奖、候选训练和 K3 裁决。工程可控输入另标，24/72 小时手机和真正自然机会保留现场后验。 |
