# W01/A02、A03 和 W10/A30　从报告原片到测量值逐项交叉读取

## 暴露的缺口和实测

在修订 18 的原入口先跑案例及回执读回，再交给本版 report/guard.py。所有控制都在临时目录或内存执行。现场原件未改。

| 层次 | 受控结果 | 返工位置 |
|---|---|---|
| 生产、消费、拒绝 | 275 个报告键各有 3 个采证角色。825 份带对象内容的合成记录能通过原十批索引。另用 W01 单项检查任意内容、别的运行、改值、错误拒因，4 组均可通过旧的原片外层校验，本版拒绝 | W01 先改采集适配器，再在每批重开真实原片。W10 同样检查 135 个末批报告键 |
| 报告内部 | 逐一改动实测、样本类型、子项水位、样本门槛、观测范围、评价、章节读数、M05 摘要、测量收据、原始单调时间，同时刷新正文外围摘要。10 组能通过修订 18 的 field_projection，本版拒绝 | 核验报告端、主机端和采集端。该实验只说明旧投影函数的遗漏，不能推断改过的 ZIP 可通过 Android 导出及完整签发 |
| 测量确实变化 | 主机将原件的 M04 样本改成合成的 500 ms，按相同规则更新派生值、测量收据、评价、章节引用和摘要。两版投影均通过，R31 仍待验证 | 这只是同协议正向控制。真实现场仍只有 45,758 ms 单点，不推断已解决 |
| 原始 294 | 96 条检查声明、44 条评价、65 条章节指标投影、7 份测量摘要匹配。原始全表内 7 项有实测数值，另外 37 项缺少测量收据 | 缺值保持未知。原始读取故障继续保全，不能拿此档案通过新包正例 |

## 源码和判定顺序

以下文件相对 app/src/main/java/com/ethk3/novaonepro。校验程序仅作用于主机，未在手机上另建生产者。

1. ReportCheckRegistryCP12.checks 与 ReportCatalogCP4 第 344–346 行是合同来源。普通菜单 DIAGNOSTIC 路径会把 evidence_member 投影到 DIAGNOSTIC_SCOPE.json。按该路径重建 96 条静态声明。另用 296 的 strategyv2/MetricDefinitionsR29、CheckMetricCrosswalkR31、JsonR27 及 ReportR27 原 freeze 方法编译并执行 44 条定义工厂。两组摘要只覆盖静态定义，不含任务、安装、快照、读取结果。与 294 档案中的声明一致。支持 R31_METRICS_20261108、R33_SHARED_EVIDENCE_REFERENCE_1 和现有 DIAGNOSTIC 模式。若改定义、分组、合同、载荷字段或协议，保留原版，显式登记新版本，从新源工厂重建映射并重跑新旧正负样本。禁止将现场任意摘要直接注册为信任基准。含完整原库的特殊导出不能代替既有菜单保全正例。
2. 对齐 source-manifest.json 与报告快照内的同名字段，允许报告附加诊断。重开第十二章完整证据和水位。当前 strategyv2/MetricEvaluatorR29 第 69–106 行由 capturedAt 取 snapshotAt，该档案此值为空。复算遵从原定义，另按已有 factsReadAt、快照及原始时钟查证，禁止填造时刻。应用若修正字段口径，须同步更新协议与交叉验证。
3. 按 evaluateCurrentR31 和 evaluateR31 第 480–493 行重算 44 项。用原 R30 定义版恢复测量原像，保留 JsonR27 的原始浮点字面量。分别验证原件摘要、scopeId、分子分母、样本、角色、最小样本、覆盖、原值、评价和缺证据。零样本、缺来源、非自然角色、工程记录和失败须分开。校验达到原公式仅表明报告遵从定义。M31 只证明行动字段覆盖，M23 只证明可调用，Q07 不能充作未来胜率。
4. 对照 strategyv2/ReportR29 第 41–51 行及 ReportEvidenceProjectionR33.metrics、snapshot、reference，核 12 章分组及 65 次原值引用、第十二章整组指标和对象引用、M05 专项摘要。遗漏或错分组应阻断，不能通过删章节减少分母。
5. 对照 MetricEvaluatorR29.currentMeasurement、timeline 与 IssueTimelineR30.Row.elapsed 和 pct，按事件角色、类型、冲突、实例去重、开机标识和单调时间重算 M03、M04 关键段。原件无有效 M03 时不得补值。按原事实核 M06、M22、M23、M27、M31、Q07。此处回读的是报告保留的事实和分段，未从不存在的整库重建全部真实行为。跨进程原始证据、独立测试、签名及自然未来效果继续单独验收。

## 采集端按原入口增加的要求

保留修订 18 的 observations.jsonl、trace、native 路径和摘要。W01 即要在对应实际 producer 输出、独立 consumer 读回和负例拒绝点分别采集，不能从一份原片复制出多个角色。trace.native 仍使用 path 和 sha256，所指内容统一为单件 UTF-8 JSON，原字节和设备时间线另行保全。

| 字段 | 取值来源 |
|---|---|
| protocol | R19_REPORT_CAPTURE_1 |
| identity、id、kind、entry、objectKey、run | 取同一角色实际采证上下文，必须与当前观察逐字段一致 |
| 正例 record | CHECK 取该项完整 check_result 对象。METRIC 取该项完整 metricResults 记录，保留原值、原范围、收据、定义和评价。禁止只给摘要或截取计数 |
| 反例 record | 单独拒绝回执，含 rejected、reason、readback。逐字段对照真实注入条件、错误对象、拒因和无越权写入记录 |

索引阶段在旧 cases 成功后运行 enforce_cases。候选与发布读回在旧报告检查成功后运行 enforce_reports。前者核 3 个角色的原片内容，后者检查 after_export、repeat_export 和适用时 5 份附加正例的完整报告。旧档案只作保全，原先只有任意字节的原片需从新采集作业取得证明。主机能检查一致性，不能独自证明两个角色在设备上确实独立运行，保留采集日志并由签发端审核。

测试命令为 python3 -B report/test.py --plan "$REV18" --source "$BASE296" --candidate "$CANDIDATE17" --field "$FIELD294"。需要完整 JDK，FIELD294 为内层原报告目录。test.py 的 fixture_capture 和 changed_measurement 只供合成试验，严禁写入现场证据、签发材料或公开仓库中的真实原片。
