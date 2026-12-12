# 原先 144 份未决文件的第二条检查路线

[上一轮的 DEX 路径](../../STARCORE_R34_4_FIELD294_REV16/LEGACY.md) 对 296 的签名构建做方法与虚分派分析。144 份源码对应的普通入口关系仍无法证明。此次使用 JDK 编译器语法树解析 1,408 份生产 Java 和 378 份应用测试，忽略注释和单独的 import，区分符号与字符串。对 17 候选新增或变化的 45 份 Java 再扫一遍。另扫 84 个非供应商的清单、资源和原生等文件的词元。逐条见 [144 文件及方法](../audit/legacy.json)。

| 分组 | 数量 | 处置 |
|---|---:|---|
| OTHER_SOURCE_SYMBOL | 15 | 其他生产文件出现同名符号。继续核实际类型、条件、常量折叠、是否已被编译器删除及当前分支可达性 |
| UNRESOLVED_CLUSTER | 23 | 引用来自未决集合内部。反向找能从当前服务或组件进入的调用，不能用相互引用证明启动 |
| TEXT_ONLY | 29 | 其他生产路径仅见字符串或资源词元，核反射、注册和兼容读入口。清单说明文字不算调用 |
| TEST_SYMBOL | 4 | 仅应用测试出现同名符号，先迁移有效断言，不把测试工作量计入手机运行 |
| NO_PRODUCTION_LEAD | 73 | 本次筛查未找到上述线索。查历史导入、JNI 动态绑定、被拼接的反射名及构建分支，保留兼容，不自行启用或删除 |

分组互斥，按上表顺序归类。聚合另有 6 份出现测试符号、39 份有主代码字符串、19 份与候选变化文件存在词元或符号联系。三项有交叉。Java 扫描记录每个引用文件每类第一处及方法，只做符号线索，不等于完成类型解析或证明逐方法执行。候选新增来源与原行号分开。

## 优先复验

1. W01/A01 对照 AppConfig.java 中 ENABLE_V49_FULL_MOE=false、ENABLE_V50_PRIME=false、ENABLE_V51_TIANSHU=true。AutoFetchService.java 的旧历史导入条件在 296 同时关闭；源码中仍可找到类型。旧开关不得整体开启。把有效导入校验作为离线用例，生产写者只走当前授权入口。
2. W03/A08、W04/A11 查 AutoFetchService.buildDecision 和 settleLatestSafely、DeferredEvidenceWriterR35.enqueue。StrategyExecutionTraceEngine、DiagnosticObservationEngine、Final40ContractAuditor、旧 FullInformationLearningEngine 等先核进入条件、运行标识和真实消费者。旧结算路径与现在的 SettlementCoordinatorR815 互斥，证据按同一期进行双写反测。
3. W05/A14、W07/A22 核 DbStore.openResearchAtomCatalogAtCP12 的 AtomCatalogPinnedCP12.BYTES、旧 V48/V49 身份和 Batch34ResearchLifecycleR929.PER_SLICE_BUDGET_NS。可内联的常量需要在实际字节码或生成产物核对值。无运行时调用不表示常量无效。旧权重恢复一律复验历史边界、规则摘要、首个推理及下一次更新。
4. W09/A28、W10/A30 对 144 项逐项标注已进入、兼容保留、只用于测试、隔离待证或经迁移批准退出。给出构建差异、调用路径、实际开关、设备原件和替代项。并行重放时旧程序只能观测，不获得第二份真实决策或落库权。

这些结论只适用于已审原树及注明的修订 17 变化。新候选改变的文件仍须在最终签名构建重新跑入口图。
