# STARCORE R34.4 返修方案 · 修订3 · 严格逐批施工

**2026-12-01（北京时间）｜46张原问题卡＋1项新报告诊断子问题｜8项执行控制｜12批严格串行。**

本修订依据用户刚提供的220 APK诊断报告、已发布220原件、221/222实际CI及当前源码逐文件复核。目标是把“方案要求”落实到真实代码、同源验收执行器和签名APK：**本批全部工程工作完成并交付后，才开始下一批；受阻时停在当前批，禁止跨批散改。**

本次完成的是方案更新、证据审计、候选差异准备和执行工具验证。没有把应用源码改动、Android构建或全部业务修复冒称为本次已完成。原修订2冻结资料保留；遇到执行顺序、手机验收前置与本文件冲突时，以用户本次要求和修订3为准。

## 一、先看真实结论

| 层级 | 已核事实 | 当前处置 |
|---|---|---|
| 已交付底座 | 220 / `fca1560f941925e306a2a621e71edab0c353e1ea`，B00原工程回执可核 | 保留B00的2卡原范围，不重做底座，不代表其余功能通过 |
| 用户新报告 | 同220 APK，快照时间2026-12-01 15:27:16.397；56个载荷全部SHA校验 | 作为本修订新增事实，完整原包另有分片与还原器 |
| 诊断读取改善 | 旧211为56执行/40读取错，新220为95执行/1读取错 | 保留改善；唯一读取错RSEC-018继续归B01 |
| 业务状态 | 44指标没有完整通过：35不足、5已记录未验证、其余4类各1 | 逐条区分工程、数据源和自然证据，不能把EXECUTED写PASS |
| 当前施工 | B01的6卡；222签名APK已构建但验收/发布未闭合 | 保留候选，修当前批脚本与产品缺口后完整重验 |
| 后续批次 | B02—B11共38卡尚不能工程签收；正式runner尚待各批实现 | 按序接入；候选分支和绿色子测试不算交付完成 |

222主签名run `46597616233` 实际失败在 `B01_REPORT_CHECK_IDENTITIES`：验收脚本错误要求连续001—096；冻结96项与应用目录实际为非连续编号，含301—324。另一run `46597616247` 的host/JUnit通过，lint因固定Gradle的新版本提示判error，模拟器步骤跳过。它们不能被笼统描述为“APK无法编译”或“报告导出不存在”。核查时间和原日志出处见[实际进度](audit/VERIFIED_PROGRESS_AND_BLOCKERS.md)。

## 二、施工直接入口

1. [CODEX_EXECUTE.md](CODEX_EXECUTE.md)：从当前真实位置继续施工的命令、顺序、失败处理和交付合同。
2. [STRICT_BATCH_EXECUTION.md](STRICT_BATCH_EXECUTION.md)：单线串行、五个签收门、共享文件边界、旧ledger保全及新报告回修。
3. [BATCH_INDEX.md](BATCH_INDEX.md)：12批与逐批完整文件；[CONSTRUCTION_PLAN.md](CONSTRUCTION_PLAN.md)为全量合订本。
4. [ISSUES.json](ISSUES.json)：原46卡全部原合同、当前原因、代码动作、文件、候选、正反验收和交接；[REPORT_220_ADDITIONS.md](REPORT_220_ADDITIONS.md)登记新增R344-043-S01。
5. [FILE_MODIFICATION_MATRIX.md](FILE_MODIFICATION_MATRIX.md)与[SOURCE_ANCHORS_222.json](SOURCE_ANCHORS_222.json)：精确文件归属和审计源码SHA，禁止靠目录通配符随意改文件。
6. [PIPELINE_ADAPTATION.md](PIPELINE_ADAPTATION.md)：本批runner、构建身份、政策绑定、原件内容验证及发布读回的实际消费者改造。
7. [CANDIDATE_INTEGRATION.md](CANDIDATE_INTEGRATION.md)：29个已分批生产片、15个测试参考片与本次确定性B01检查ID补丁。它们是候选，不能一键当成全部方案完成。
8. [EXECUTION_POLICY.json](EXECUTION_POLICY.json)、[EXECUTION_CONTROLS.json](EXECUTION_CONTROLS.json)、[tools/batch_guard.py](tools/batch_guard.py)：固定顺序、每批卡/文件/原件白名单与真实拒绝门。
9. [DELIVERY_AND_USER_REPORT_REVIEW.md](DELIVERY_AND_USER_REPORT_REVIEW.md)：施工方交付同签名APK，用户安装导出检测报告，再按同source/APK复核。

## 三、所有报告问题都有去向

- [新报告运行与存储深审](audit/NEW_REPORT_RUNTIME_AUDIT.md)：RSEC-018的真实查询、索引与分母，scope/pin候选已存在，31.906GB文件普查、取号短窗、冻结、结算和延后债务。
- [96检查与44指标逐条覆盖](audit/REPORT_220_COVERAGE.md)：完整列出实际执行、业务状态、责任卡及批次，机器版保留原observations与证据路径。
- [训练、演化与矩阵逐卡实现](B02_B09_CODE_INTEGRATION.md)：维护任务不能冒充训练；现代TRAIN还未claim；旧44条LEGACY_ONLINE产物保留；rolling有27事件但版本闭合为0；20矩阵静态绑定与真实快照分开。
- [七个关键文件实际相等证明](audit/SEVEN_CRITICAL_FILES_EQUAL_220_0913044.json)：220与222审计源码全文相同，候选分支中的必要修复尚未进入这些交付文件。
- [新报告原始校验结果](audit/REPORT_220_VERIFIED.json)与[原包分片说明](evidence/report220/README.md)：原包SHA `adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf`。

第五TRAIN精确恢复白名单已在当前源码实现，本方案明确保留，不再重复打该补丁；后续需验恢复原件、唯一successor及真正训练产物。RSEC-018查询已经有LIMIT120，不能再靠“加LIMIT”或单纯提高超时敷衍。

## 四、与修订2的关键变化

**执行顺序收紧。** 原“受阻时可独立推进后批”许可废止。只允许一个ACTIVE/BLOCKED批；前批真实验收hash、累计source与发布读回缺任何一项，下一批不能开始。

**每批实现和验收一起完成。** 当前工具只完整支持B00/B01，必须在所属批扩展真实case runner、case_originals、signed_originals及报告场景合同；不能先把38卡改REGISTERED，也不能等到B11再补验收。

**原件必须验证内容。** Guard调用当前源码已有 `release_delivery.py`，让原owner复核封包、升级行、取消、分享、预算恢复和报告内容；仅有hash和人工PASS不够。真正的aapt/apksigner核实际APK，新增政策绑定进入source/build/delivery/APK同一身份链。

**用户手机不作为出包前置。** 工程签名APK可交付，用户报告与自然未来样本分别待验。原PIT、证书、REAL、唯一决策/结算owner不放宽，缺自然样本不伪造PASS，缺某条旧checkpoint原件不阻断无依赖的新开发训练。

## 五、本次验证与边界

本次真实执行了40项主机回归：34项批次门故障注入与6项检查ID候选函数回归。另核B01补丁可应用上下文、29个生产片的独立/串行临时上下文、完整报告成员SHA、全46卡/12批及96/44覆盖。详见[SELF_CHECK.md](SELF_CHECK.md)。

这些是计划、工具和候选检查；没有用它们冒签Android产品验收。**最新已经发布的工程基线仍是220/B00；B01没有因本次更新而自动变成完成。** 后续必须按本目录逐批真正施工、构建、验收和交付。

原修订2的原报告、候选、基础源码、1832需求和299卡继续在[冻结目录](../STARCORE_R34_4_REPAIR_20261128_COMPLETE/README.md)，不删除、不重编号、不把历史未验项批量改PASS。
