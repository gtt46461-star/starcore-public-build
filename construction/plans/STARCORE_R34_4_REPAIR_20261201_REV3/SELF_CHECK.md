# 本次实际验证与边界

本次交付为修订3计划、真实审计原件、候选差异和逐批执行检查工具。以下记录均来自本轮实际执行，不能代签应用产品完成。

| 验证 | 实际结果 | 原件 |
|---|---|---|
| 批次工具故障注入 | 34/34通过；临时Git、ZIP与政策夹具；原件内容验证失败无法被人工PASS覆盖 | validation/test_batch_guard_results.json、test_batch_guard.log |
| 检查ID候选函数 | 6/6通过；复现原函数误拒绝，真实96ID通过，缺项/多项/伪连续/篡改目录拒绝，018业务错误仍保留 | validation/test_registry_candidate_results.json、test_registry_candidate.log |
| 完整新报告还原 | 10片还原19,650,830字节与原SHA完全相同；内外ZIP及56载荷逐项校验通过 | validation/report-roundtrip.json |
| 220/B00工程原包 | 28个ZIP成员、其中27个封存原件的SHA及CRC全部通过，原批回执状态ENGINEERING_CHECKS_PASSED | validation/b00-original-archive.json |
| 正式政策+真实B00初始化 | 原已发布基线字节可继承，下一批B01；直接begin B02确实被拒绝 | validation/real-baseline-smoke.json |
| 候选代码上下文 | 29生产片中25独立check通过；按前序在scratch累计29/29上下文通过；15测试片仅参考 | candidates/existing_branches/manifest.json |
| 全量计划核查 | 46原卡、1新增子问题、8控制、12严格批次；96实际检查ID、44实际指标ID；所有文件hash、候选hash及本地链接通过 | validation/plan-verification.json |

## 测试究竟证明什么

34项中Android签名检查和完整大包发布验证在普通夹具路径使用明确边界替身；也实际启动失败子进程来确认拒绝传播。真实source政策Git提交和新binding验证没有mock。它们证明执行门控制逻辑，不证明Android业务、用户性能或自然质量。工具实际check/accept没有替身开关，必须调用原内容验证器及真实aapt/apksigner；accept还要真实发布下载。

候选ID函数回归通过临时副本应用真正patch，再AST提取实际方法；它不是完整Android/JUnit。生产片上下文检查不是编译或运行。新报告是DIAGNOSTIC，不能由其还原缺失SQLite/模型二进制。

## 确实发现并修复过的资料工具问题

首轮批次门测试26过/2错，查到publicationReadback为None时未结构化拒绝，已修并完整重跑；初次失败原件保留于validation/test_batch_guard_first_run.json。组装检查还纠正了44指标的编号假设：实际是M01—M36加Q01—Q08，已用冻结目录集合，并按原数组位置修正Q项证据路径。详见validation/plan-assembly-corrections.json。

## 本次没有宣称完成的范围

- 未修改main或应用施工线的应用源码，未在本次更新中触发新的签名APK构建。
- 未应用29生产片到应用仓库；未把尚未实现的B02—B11 runner改成REGISTERED。
- 未运行用户手机、24/72小时现场观察或未来自然质量验证。
- 未将B00工程底座等同原1832需求/299历史卡全部业务通过；未将B01/222失败候选签收。

后续施工必须按CODEX_EXECUTE实际接通新政策消费者、逐批实现与验收。用户手机报告后验独立；缺手机不挡已充分工程验收的APK交付，REAL资格规则保持。

## 可重跑命令

从本目录执行：

```bash
python3 -B tools/verify_plan.py
python3 -B validation/test_batch_guard.py
python3 -B validation/test_registry_candidate.py
sha256sum -c MANIFEST.sha256
```

测试输出若另存JSON/日志，应写到冻结目录外；不要覆盖本次原始验证回执。完整报告用tools/restore_report.py还原到外部目录后再运行audit_report.py。
