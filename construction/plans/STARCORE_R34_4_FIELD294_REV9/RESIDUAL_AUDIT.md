# 294 报告第二次逐源复核：报告未展开的数据、调度与显示

下列数字来自同一份 294 诊断 ZIP，安装提交 `8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78`。源码落点基于 296 提交 `3d1743718be7905fd700856f6a336e26afe9f7c9`。本页处理可复核的旧链路和反例；它们与原卡相关，不能把条目数累计成新发现的独立故障数。本文中的 Java 路径相对应用目录 `app/src/main/java/com/ethk3/novaonepro/`。

| 责任卡 | 原始证据与能够下的判定 | 必须改到的代码与本批验收 |
|---|---|---|
| W01/A01、A03　报告还在指派旧方案 | `R30_REPORT.json → diagnosis.findings[*].action.currentPlan` 16/16 写的是 `STARCORE_R31_UNIFIED_FINAL_20261112`。296 的 `strategyv2/DiagnosisRulesR30.evaluate` 第 186–187 行仍填旧 R30/R31，卡号另含历史 FR/UF 映射。仅更新仓库入口无法改变 APK 出报告时的派工。 | 让已签发行的规则→责任卡映射带方案版本和摘要随包加载；原 FR/UF 字段保留为历史，新增本次有效 W/A、校验原件和方法定位。用同一历史报告核 16 个旧映射未被改写；新 APK 对 16 个原规则逐一回读有效卡，规则不认识或未绑定时明确列缺映射，禁止假借当前版本。 |
| W01/A02、A03　有 64 条原子和 64 条分子，紧凑包内联都为零 | `objectIndex.boundedPayloads` 的 atoms 总量 64/展示 0、molecules 64/0、decisions 4471/0、runtimeCaches 23/0、timelineEventRows 229/7。理由是展示预算。其 fullOriginal 文本指向 snapshot.db / catalog；`DIAGNOSTIC_SCOPE.rawDatabaseIncluded=false`，catalog 首页明确 `raw_values_omitted_from_text=true`。表或目录本身不是该行的原始字节。若另有专门附件或选定行，须逐项定位。 | 扩充 `strategyv2/ReportSnapshotR30.capture` 第 88 行的展示元数据和第 200 行的生命周期引用：针对每组分别给总数、展示数、未展示数、同快照哈希、实际可从本包打开的成员/键，以及须另存完整备份的情况。近端已有原件先复用，不将全部大库塞回快速导出。两种导出模式分别生成、取消、重试，经 SAF 重新打开，依次测试部分行、零内联但有总量、无原件和读查询失败。 |
| W08/A24、A25　有旧图帧时看不到本版错误，工作台停留时新图不会自行重读 | 原库表计数 `r30r1_analysis_run=32、r30r1_chart_cache=28、r30r1_research_measure=538、r30r1_consume=0、r30r1_proposal=0`；T01 的 32 个分析运行里可归本版本的数为 0。现有 R01–R18 本次生产/消费均 0。296 `ResearchWorkbenchRepositoryR30R1.Page.pin/read` 第 34–61 行仅在无帧分支调用 `viewSourceError`；取到历史帧后第 96–102 行标 HISTORICAL_ABI，却不显示当前来源的调度错误。`ResearchWorkbenchActivityR30R1` 第 24、28、35 行仅启动/点组选项触发 load。报告没有逐屏截图，不能倒推当时显示了哪张旧帧。 | `Page.read` 保留验证成功的历史帧，同时附独立的当前生产状态、run/source/首次阻塞原因；损坏的当前原件单列。页面可见时由现有正常生产者的已提交水位触发一次异步失效重读，或对同一轻量水位作有界轮询；按 epoch 合并，停止页面时取消。保留 `ChartPageReadR34` 每图超时隔离。用“旧帧 + 当前错误→后台提交当前帧→页面不动更新→关页再重开”跑三组六图。分别验证空、读取错误、历史可看、当前有产出但没消费、真实已消费；观察 UI 不新增业务行。 |
| W05/A15、W01/A03　同名 UNAVAILABLE 掩盖缺行和 SQLite 读错 | `R30_REPORT.json.lifecycleEvidenceR31.replayKnowledgeR31.value` 的 status=UNAVAILABLE_REPLAY_KNOWLEDGE，datasetHash/provenance 均 null。296 的 `strategyv2/ReplayKnowledgeStoreR31` 第 38–51 行先生成无数据结果；没有元数据时返回它，抛 SQLiteException 也输出同一状态；其他非法格式另标 INVALID。报告无法独自裁定 PIN 原字节缺失。 | 原发布者仍为 `strategyv2/RuntimeR27` 第 364 行新 PIN 事务及第 388 行恢复投影。额外返回缺元数据、表未就绪、SQL 读错、内容/哈希出错、旧数据知晓时间未知的原因及同源键；保留原 UNKNOWN 或 INVALID 投影供旧读者读取。以五种输入做原写、原读和演化消费复验。恢复元数据即使成功，也不授予未来样本或回填赛前预测。 |
| W06/A18 联 W09/A26　研究时隙记录能读，任务并未完成 | `DIAGNOSTIC_SCOPE.researchSchedulerState` 有 `r65_director_last_slot=TRAIN`，但 `r912_research_continuity_status` 保留的是 `PERIOD_PENDING|REVIEW_ONLY`、watermark=202612010462、taskWatermark=202612010459、reviewedLanes=0/22、lane=0、R932_FREEZE_INDEPENDENT_CHAMPION 在 ADMISSION、RESOURCE_QUEUE 被拒且 ROLLED_BACK。此为上次留存的 12 月 1 日实例，不能外推为 12 月 6 日所有时隙和 22 路全部失败。 | `ResearchLearningContinuityR912.pulseWithinR927` 第 269–326 行按 taskId、租约、lane 和具体原事务回执区分领取、让步、回滚、成功；`FixedResearchWindowR932` 第 42–56 行在同 target 固定冠军，重开后检查同预测哈希。按真实截止在允许时复约，过期作为漏期；其他有输入的 lane 应按现有轮转获时。工程测试让 lane 0 连续受压，证明其他就绪 lane 和训练可以前进，放开写入后同键只冻结一次；同一已开奖目标不得补冻。报告按源实例另给成功计数和水位年龄。 |
| W07/A22 联 W05/A14　有发布行仍没有可推理模型 | `lifecycleEvidenceR31.atomNetPublicationCapacityR33.value` 中 publishedPublicationRows=19、publishedModelRows=0、activeSampleRowsRemaining=99280、activePublicationRowsRemaining=4084；artifactRootUsage=NOT_MEASURED_BY_THIS_SQL_QUERY。294 的模型调用及十位置概率面也为 0。当次 SQL 有保留空间，尚未得出文件系统实际可用或已耗尽的结论。 | 在 `strategyv2/AtomNetPublicationR31` 的容量观测、原发布事务与 `ModelSurfaceStoreR30.prepareLive` 之间列出阶段：样本/断点已准备→训练到发布端点→权重字节与 ABI 重开→模型身份绑定→正式获准使用的推理实际输出。分别记录 SQL 保留空间、文件容量读回、原件写失败和模型不可用。用“只发样本”“已有模型原件但不兼容”“合格模型实际被单次合法决策使用”三例验收；十位置可评分且真实动作保持现有单位置固定 K=3。 |
| W07/A20、A21　已有假设信用与择优接口，但实际尚无已登记假设 | `lifecycleEvidenceR31.hypothesisCreditR31.value` 给 registeredHypotheses=0、supportedHypotheses=0、pendingBindings=0、newFailureResearchAdmission=AVAILABLE。回放知识不可用也有独立报告。入口写“可接纳”不能证明已产生或支持新想法。 | 复用 `strategyv2/FoundryCampaignR26` 第 238 行登记、216 行 SELECT 记录、319 行完成发布，及 `HypothesisStoreR31.registerWithinR31/recordSelectWithinR31/prepareOutcomesR31`。把新研究问题、证据、结构与变体及开发失败对照接回原身份，按真实已结算样本和支持度记录接受/驳回，再由合法候选消费者读取。测输入存在、已重复、统计支持低和过 ABI；被驳回结果也保留。开发信用不能转实盘证书。 |
| W07/A20 联 W09/A29　程序还有一条真实多预测期研究产品，已记录机会很少 | `DIAGNOSTIC_SCOPE.multiHorizonProbeResearch` 的 h1/h2/h4/h8 各已有 3 个冻结，已结算分别 3/3/3/2，命中 0/0/1/1。fixedSameTargetConsensus 固定同目标共识冻结/结算 0/0，observedOpportunityTargets=6，独立日历机会数未知。h8 仍待 1。窗口 48/240/960 是原协议，h1/h2/h4/h8 是预测距离；相关 horizon 不能相加成独立样本，h8 的 1/2 不能被挑为优胜。 | 保留 `MultiHorizonProbeR80.PROTOCOL、captureOptional、addConsensus、settle、reportJson` 的 PROBE_RESEARCH_ONLY 角色。需要这一路提出新假设时，从已结算且部署时可见的残差按角色发布开发问题，走独立候选与新冻结。分别测试同目标跨 horizon 配对、缺一份时明确等待、晚到冻结拒绝、重复结算幂等、门槛 0.40 无样本报告未知；旧探测账不可给主门直接供权。 |
| W05/A14、W01/A03　诊断性重拟合原件缺席有明确边界 | `lifecycleEvidenceR31.s5RefitOriginalsR335.value` 显示来源表 0 行、declaredRowCapacity=1、currentLedgerReference=UNKNOWN_OR_NOT_YET_RECEIVED、INSUFFICIENT_NO_ORIGINAL。容量边界通过与保护触发器名字存在仅证明元数据。 | `strategyv2/DiagnosisShadowReceiptR335` 第 111、208–227 行处理保护槽、原哈希、分片读取；`DiagnosisRefitReportR335.capture` 输出有无实际原件、何时按原哈希验证、占用而无法提交及待关联的 case。测试为空、正常写入、槽已占、压缩原件损坏及重启重读。继续保护旧原件；这个单槽诊断库不作策略工厂容量上限。 |

## 定位顺序与判定

1. 图表值为零时，先定位 rawDatabaseIncluded、原表范围、当前 source 和采集时间，再核本期实际存在的 committed run/主键、缓存哈希、消费者回执和 UI epoch。若只有历史帧，显示历史时点；当前源失败仍同时保留。若导出只给摘要，在同固定快照按键补取可负担的原件，或明确需要哪个完整备份成员，不将空数组作不存在。
2. 研究没有新模型时，从实际目标收据追到最后一次数值更新、假设登记/SELECT、下一版权重和在役消费者。把 review-only、内部行数和容量与模型数分栏；先修第一处不可重开对象。维护和研究时隙的旧时间不能当当前设备活动证据。
3. 这些新反例都用同一批 APK 的正常入口运行。工程夹具齐全才可验证边界；294 只有紧凑报告时，不能判断缺失模型原件最终能否找回、某历史帧能否在当时那台手机显示、某候选能否在未来超过比较基准。

复核原目录解压后的关键数字可用 Python 标准库，不修改数据库：

```python
from pathlib import Path
import json
root = Path("report")                 # 内卷解压目录
report = json.loads((root / "R30_REPORT.json").read_bytes())
scope = json.loads((root / "DIAGNOSTIC_SCOPE.json").read_bytes())
tables = {x["table"]:x["rows"] for x in scope["tables"]}
print([tables[k] for k in ("r30r1_analysis_run","r30r1_chart_cache","r30r1_research_measure","r30r1_consume","r30r1_proposal")])
print([(k,report["objectIndex"]["boundedPayloads"][k]["total"],report["objectIndex"]["boundedPayloads"][k]["shown"]) for k in ("atoms","molecules","decisions","runtimeCaches","timelineEventRows")])
print({row["action"]["currentPlan"] for row in report["diagnosis"]["findings"]})
print(next(x["value"] for x in scope["researchSchedulerState"] if x["key"]=="r912_research_continuity_status"))
print([(k,v["settledTargets"],v["hits"]) for k,v in scope["multiHorizonProbeResearch"]["separateTargetDenominators"].items()])
```
