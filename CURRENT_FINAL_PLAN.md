# 当前方案：STARCORE R34.4 修订3 · 严格逐批施工

2026-12-01用户要求：从刚交付220 APK的新检测报告出发，查清已好与未完成，严格B00→B11逐批施工；施工方交付签名APK，用户安装导出报告后验，不把施工方没有真机设为出包前置。

- [当前完整入口](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/README.md)
- [唯一施工指令](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/CODEX_EXECUTE.md)
- [12批与逐卡详细实施](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/BATCH_INDEX.md) / [全量合订本](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/CONSTRUCTION_PLAN.md)
- [新220报告深度审计](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/audit/NEW_REPORT_RUNTIME_AUDIT.md) / [96检查和44指标](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/audit/REPORT_220_COVERAGE.md)
- [已完成与未完成的实证](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/audit/VERIFIED_PROGRESS_AND_BLOCKERS.md)
- [执行政策与真实批次检查工具](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/EXECUTION_POLICY.json) / [执行链改造](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/PIPELINE_ADAPTATION.md)
- [实际自检与边界](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/SELF_CHECK.md) / [新报告原字节还原](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV3/evidence/report220/README.md)

46张原业务卡、1项新报告子问题、8项执行控制、12批。B00的2卡只按原工程范围继承；B01的6卡仍未完整签收；后38卡按批推进。220读取已改善到95执行/1读取错，不能当业务全部PASS。222正式验收失败有确定的检查ID脚本误报，具体见进度审计。

本次只更新方案、审计、候选与执行工具；没有在main覆盖应用代码，没有声称新APK或全部修复已经完成。应用继续准确211基线的已核合法后代，已发布220=`fca1560f941925e306a2a621e71edab0c353e1ea`；审计候选222=`0913044f00ad8696862f0e2a0cbe3caa1529b29e`。**main是资料分发入口，不能当当前应用源码。**

原[修订2冻结资料](construction/plans/STARCORE_R34_4_REPAIR_20261128_COMPLETE/README.md)和[原完整包](construction/packages/STARCORE_R34_4_211_20261128/README.md)保持原样。修订3废止跨批独立施工许可；其余原有效保全、PIT和资格要求继续执行。
