# B01 继承回归适配

父政策提交 `8b003d850a5525b2f0c0b3d17e8e4c94af1f36f2` 的 B01-CTRL-01 实际执行了历史 Android 工程回归。候选 229 的正式运行 46706851407 在 R341-B02-01-T02 读到超额 DDL 准入拒绝 RESOURCE_QUEUE。历史断言仍检查 RESOURCE_WAIT。该生产分类来自累计提交 56a15414e4，由 R344-008 正式签名报告压力场景复核。

本补充依据用户对批内设计冲突的授权，只允许当前批修订以下 Android 测试方法。两条 DDL 同片必须在 SQL 前拒绝，校验操作、类别、阶段、回滚结果及原始原因。继续执行 10000 行分片、故障注入、恢复和 157 条提交收据回读。所有八条历史选择器继续在同一正式候选上运行。原业务数据和验收规则均继续受父政策约束。

- `app/src/androidTest/java/com/ethk3/novaonepro/R341DatabaseTestCases.java::slicedWrites`

先在父政策记录本批失败原件，再以当前账本 SHA-256 调用 tools/apply_b01_inherited_amendment.py。工具核对父提交、源文件、方法、B00 签收及后批状态，并向原账本追加政策变更事件，随后在新政策下恢复本批。
