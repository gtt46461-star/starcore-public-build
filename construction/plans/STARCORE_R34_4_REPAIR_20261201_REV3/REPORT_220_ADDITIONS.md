# 新报告追加问题登记

本次保留原46卡ID，在原责任卡下增加一个必须独立验收的诊断子问题。临时审计编号 `R344-220-N01` 正式归为 **R344-043-S01 / B09 / 父卡R344-043**。它不是第13批，也不因为原计划卡数固定而被省略。

## R344-043-S01：风险合同registry读取失败缺精确原因

**证据。** 新220 `R30_REPORT.json#/lifecycleEvidenceR31/evidenceContractR31/value` 显示 `UNKNOWN_REGISTRY_UNAVAILABLE_OR_CORRUPT`、`REGISTRY_READ_FAILED`、`validationPassed=null`。这是不可验证状态，不能断言具体schema损坏，也不能把null猜成false/true。

**文件/方法。** `app/src/main/java/com/ethk3/novaonepro/strategyv2/EvidenceContractStoreR31.java::report` 以及其实际查询/校验步骤；报告消费者沿原 `ReportR30/ReportSnapshot` 生命周期证据入口读取，不新增平行资格owner。

**原因。** 当前catch将多种读取与验证失败压成一个笼统状态，使上游缺件、未就绪、错身份和真正读取失败无法准确归因，后续返修容易只盯证书数量或误改门槛。

**处理。** 保留fail-closed资格规则；逐读取步骤输出有类型的失败处置，记录发生阶段、缺失键/contract hash、source/database/role，以及有界异常原件定位。至少区分schema尚未就绪、原记录缺失、身份或hash不符、读取预算到期、用户取消、不可恢复异常。取消和fatal不得当成普通无样本；未知仍保留UNKNOWN与原因，不直接清零或标PASS。

**正验收。** 正确registry和完整工程contract可重新验证，120轮完整检出力夹具按原合同保留；不把工程合成结果当当前自然质量。生成 `field211-b09-registry-valid.json`，绑定本批source/APK/run及真实输入原件。

**反验收。** 分别注入上述错误，验证原因分型与原异常指纹准确，其他无依赖lane仍按原规则工作，REAL资格没有因诊断改动放宽。生成 `field211-b09-registry-errors.json` 与所引用原始日志。

**强制收尾。** 两份原件须进入本批engineering ZIP，登记在R344-043的case_originals中，并由本批真实内容验证器检查。review中分别列入positive/negative；`EXECUTION_POLICY.json.requiredOriginalsPerCase` 已要求它们，漏掉任何一方，guard拒绝本批签收。

## 控制来源别名

运行审计中的4个NRT编号只作为来源别名，不额外增加控制分母：NRT-CTRL-01→CTRL-01，02→CTRL-03，03/04→CTRL-05，并分别关联CTRL-02/04/06。最终计数为**46张主问题卡、1项新增子问题、8项执行控制、12个批次**。
