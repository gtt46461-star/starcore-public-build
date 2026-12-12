# W01/A02 与 W10/A30　11 项读取失败的恢复

## 294 原件与对照

R30_REPORT.json → sourceHealthR341.sources、目录结果、R31_SEMANTIC_RECEIPT.json 的执行状态能逐条对上。两处超时都写明预算 20,000 ms。九处 REPORT_MEMO_LIMIT 都走 truth(ctx)。现场没有逐键时间线，不能凭这个错误反推耗时 SQL 或第 33 个实际键。不能把这九处算成九个独立运行故障。

| 原检查 | 派发处和缺失对象 | 本次受影响 |
|---|---|---|
| 018 | ReportCheckRegistryCP12.java 第 144 行调用 SoftwareAuditR925.reportSnapshotCP4 | M17 |
| 030 | 同文件第 197 行调用 V57CompleteDiagnosticReportEngine.hardGatesSnapshotCP4，依赖 model(ctx) | M05、M03 |
| 305、306、307、309、310、312、313、314、315 | 同文件第 279–292 行共享 business-truth | M32、M04、Q01、M17、M28、M03，逐项见索引 |

将 294 的 Git 版本、296 及候选树上各调用点展开到同一套受控顺序，用 296 和候选中的 ReportReadContextCP4.memo 方法体实际执行。共 39 个调用、22 个逻辑名称。294 路径形成 38 个类型键，容量 32，刻意把 truth 排在最后时 6 个不同键被拒。九项共用一个失败依赖即可全失效。296 与候选均已降至 23 键，模拟未溢出。不能再次把 294 的容量故障当成 296 的实机现状。

第 228 行 RSEC-056 的 K3_FUNNEL 仍未带类型，和 LiveResearchDiagnosisOrchestrator.java 中同名有类型入口会重复。保持原 factory，先验证两个入口的快照和阶段参数同一，再将此调用的前缀改为

~~~java
ctx.memo("diagnosis-stage-K3_FUNNEL",
    LiveResearchDiagnosisOrchestrator.StageArtifact.class,
    () -> new LiveResearchDiagnosisOrchestrator().stageSnapshotCP12(
        ctx, LiveResearchDiagnosisOrchestrator.Stage.K3_FUNNEL))
~~~

以实际原行剩余参数为准。核查同类 stage 的 snapshot、clock、source 和筛选参数，任一不同都应分键。类型对齐试验降到 22 个键，尚未在安装包上实测。禁止清掉错误缓存后回到活动库混读。另见 LiveResearchDiagnosisOrchestrator 第 4003、4212–4214、4236 行以及 ReportCatalogCP4 第 247–256 行。

## 两项不能只补超时

1. ReportReadContextCP4.java 第 190–223 行先看 memo.size()，待 factory.create() 完成才 put。实测先占 31 格，外层调用中嵌套一次新依赖，返回时已达 33 格。实现时按报告上下文维护正在计算的 key 集合。读命中优先，同键重入报环，未命中在执行 factory 前检查已完成数加预留数小于 32 并预留。在同一临界区把预留转换为值或失败引用。取消、中断、未完成一律 finally 释放，不能将取消变为永久失败。长 SQL 不占锁。上下文若允许并发，区分同线程环与其他线程等待，等待受取消信号和截止约束。父依赖失败保留最初 errorRef，原使用方分别登记受影响项。预先统计最大同时依赖与实际内存，再决定是否拆分阶段。
2. ReportCheckSliceR344.java 第 32–80 行及调用方为 018 记录 14 个审计节。模拟节号 0、0、1、1 连续触发，018 重试许可为 1010，030 为 1000。前者只有完成新节才重新给机会，后者同一连续检查仅能多试一次。保存已完成节的长度、摘要、快照和检查定义，原子写文件再发布游标。超时必须取消旧查询并等其停止。核对恢复后结果逐字节相等，坏节从前个有效边界重做，禁止跳过重项。
3. 030 先给 model(ctx)、硬门各子查询、序列化分别计时，采集实际查询计划、读取行和取消点，分清缓存命中、等锁和扫描。仅对实测热子查询按稳定主键分片，在同一份冻结快照内续读，保留所有证据和三态。没有进度时停止有界重试，将子项、根因和未完成项导出，不能从空门得出 PASS。
4. 记录 run、source、snapshot、成员校验、check、逻辑依赖、类型、peak、预留、耗时、attempt、section、进度与取消原因。目录仍逐检查发一份终态，错误可导出，禁止改变 96 分母。原包额外保存、系统分享、跨进程读回和连续复导沿用原流程。

正例须覆盖真实大库首导、同机连导、重启继续和前台退出，逐项重开 96/96 并核对 44 指标。反例注入边界 31、32、异类型同名、同键重入、取消后重试、坏节、错快照、旧 worker 未停、共享真值失败。预留不能泄漏，实际峰值不得越界。不得用增加预算、跳过检查或填零验收。现场失败可原样保全，工程成功样本单独采集。
