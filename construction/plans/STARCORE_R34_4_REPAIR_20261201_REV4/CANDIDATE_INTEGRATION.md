# 候选修复如何按批进入真正交付源码

## 当前可以使用的材料

1. 原修订2的五组候选保持原件和原before/after身份，按当前合法后代三方对比，不能用211/173整文件覆盖。
2. 本修订 `candidates/B01_CHECK_IDENTITIES.patch` 修确定的96检查ID误报，只有一个验收脚本方法变化；已用真实新报告和冻结ID执行6项函数回归，仍保留018业务读取错。
3. `candidates/existing_branches/` 从16个明确源commit提取29个单文件生产片，另有15个测试参考片。manifest逐片列源commit/parent、目标文件、卡号、batch、Git blob SHA、0913044 SHA及临时应用结果。

**29片不是29个已经完成的问题，更不是46卡全部实现。** 单文件片只是便于审查差异；同一逻辑修复的关联方法/文件必须在所属批完整实现。仍须补当前卡未被候选覆盖的代码、生产入口、runner和原件。

## 已实际执行的上下文检查

对原0913044独立执行 `git apply --check`，25/29通过。按声明的前序顺序在隔离临时副本累计，29/29上下文通过。没有编译、没有运行验收、没有改应用工作树。

| 不能独立套原0913044的片 | 所属批 | 必要前序 |
|---|---|---|
| B02_REUSE / ReportExportService | B02 | 同批B02_REPORT |
| B02_SIDECAR / ReportExportService | B02 | 同批B02_REUSE |
| B05_PIN / RuntimeR27 | B05 | 已完整交付B03的fair API接线 |
| B07来源的DevelopmentProduction helper | **B06** | 同批B06_RUNWAY |

B07来源的 `DevelopmentProductionCP12.numericalComputeDeadlineCP12` helper已明确归B06，B07 RollingLearner仅消费已交付API。B04 cache片只取该commit本次方法差异，未继承其parent里的B05 pin；B09只取FrozenCandidateAdapter的raw CAL改动，未把祖先B06改动夹带进来。

## 实施时的精确操作

进入所属批后，读取manifest本批所有逻辑片及测试参考。先核当前目标方法与0913044及候选parent的三方差异；当前source已有有效改动时优先保留。精确原before hash匹配可进行常规 `git apply --check`，上下文有变化必须人工按方法整合，禁止 `--reject`、强制套用或整文件回写。

不要整分支merge。每一变更文件和hunk必须映射当前卡，记录当前before/after SHA、来源commit、保留/修改原因及实际入口。生成类、R967/R82语义元数据与release身份由原生成器从**最终真实累计源码**产生，不能从候选分支复制。

测试参考片尚未编译或适配当前API。它们保留后续fixture修正线索，到本批必须选择实际需要的测试并运行；不将“有测试文件”当“测试已过”。当前第五TRAIN精确白名单已经存在，不再套旧ST06；验证真实恢复和唯一successor。

## 最终怎样证明修复进了APK

本批review绑定最终干净sourceCommit/sourceTree；guard核它是前批已签收source的合法后代、diff文件完全在本批声明内。当前source生成的runner/catalog、构建身份、真实签名APK及report原件要互证；发布owner还要下载重开实际资产。另一branch的测试结果、同名文件或候选commit只能作为来源，不能签收当前APK。


## B01 两片需按序验证

220 真实 RSEC-018 超时和 222 旧脚本误拒 96 个合法 ID 是两个独立问题。第二片 [B01 报告语义候选](candidates/B01_REPORT_SEMANTICS.md) 在第一片后的精确前像上重算执行和业务两个分布，专门核正常候选工况的 009、010、018。原诊断样本保留 95 执行、1 读取错误。两片尚需在应用 B01 实施并跑原七个签名场景。
