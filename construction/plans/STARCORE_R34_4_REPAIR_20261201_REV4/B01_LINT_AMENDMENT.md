# B01-CTRL-02 补充授权 REV4-B01-LINT-1

继承提交 `451bba4b787c538b928247bc13d29fdd9777b622`。已审 222 与候选 223 的 Release lint 都有 42 项、9 个文件。224 修复本批白名单内的启动计数后，余下 41 项分布在以下 8 个文件。唯一执行账本的 B01 现场证据目录保存 222、223、224 的 XML、原始命令和逐项哈希。用户已授权施工负责人自行调整批内范围。

只在 B01-CTRL-02 授权对应方法。保持相同协议字节宽度，声明原有离线实验的 NIO 运行条件，在存储遍历入口执行原 API 保护，明确已有事务早退，测量当前文件系统实有空间。保留所有产品 lint、minSdk、原证书和签收顺序。修复后重跑 Release lint、真实资源错误反例、受影响保留/序列化和 B01 签名验证。其余各批合同、候选指纹、用户数据库和既有 B00 收据继续继承。

- `app/src/main/java/com/ethk3/novaonepro/CheckpointAuditContinuationR343.java::HEADER`
- `app/src/main/java/com/ethk3/novaonepro/SchemaDomainCoordinatorR926.java::retentionOriginalRootR34`
- `app/src/main/java/com/ethk3/novaonepro/StorageBudgetR31.java::scopeUsage`
- `app/src/main/java/com/ethk3/novaonepro/StorageMaintenanceFileR82.java::rebuildAndSwap`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/AtomNetR27.java::parameterHashR342`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/QualityExperimentR341.java::QualityExperimentR341`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchRetentionR30.java::clean`
- `app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchRetentionStoreR30.java::installProtectionUnitR34`

旧账本先用父政策记录 B01 的具体阻塞，再用本补充的 `tools/apply_b01_policy_amendment.py` 对同一账本执行单次原子继承。继承验证父政策、精确八文件差异、旧账本字节、B00 收据和后批未启动，并记录新旧政策及前像。随后使用原 guard 的 resume 恢复 B01。签名工作流、应用构建绑定和持久账本均指向发行本补充的同一 Git 提交。
