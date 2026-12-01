# B01 产品 lint 修订申请（待审）

本申请对应冻结政策 451bba4b787c538b928247bc13d29fdd9777b622 的 B01-CTRL-02。独立检出已审 222 和签名候选 223，分别运行 `:app:lintRelease`。两份 XML 的 42 个 Error 在 issue ID、路径、行、严重度和消息上完全一致。九个文件在两个提交中的 Git blob 均相同。原始 XML 和逐项比对见 [host/lint-comparison.json](host/lint-comparison.json)、[222 XML](host/lint-release-222.xml)、[223 XML](host/lint-results-release.xml)。

修订4已涵盖 `MainWriterFaultProjectionR342.bootIdentity`。已在候选 224 将 Android 系统启动计数读取限定在 API 24 及以上，并保留内核 boot ID 和 owner epoch 回退。其余 41 项在下表八个白名单外的文件中。源根为 `app/src/main/java/com/ethk3/novaonepro/`。

| 文件及范围 | 项数 | 拟授权的最小边界及复验 |
|---|---:|---|
| strategyv2/AtomNetR27.java 中的 parameterHashR342 | 1 | 将宽度常量改为 API 21 可用的等值表达式，逐字节比对参数哈希 |
| CheckpointAuditContinuationR343.java 中的 HEADER | 2 | 固定序列化头内两个 32 位字段的原宽度，交叉读回已有游标 |
| SchemaDomainCoordinatorR926.java 中的 retentionOriginalRootR34 | 1 | 保持原 64 位编码长度和散列输入，回读受保护行摘要 |
| strategyv2/QualityExperimentR341.java 中的 main、run、preserveTrial、read、write | 28 | 明确 JVM 实验入口的适用平台或提供兼容 I/O。验证文件锁、原子写、断点续跑和相同输入输出 |
| StorageBudgetR31.java 中的 scopeUsage | 5 | 使 API 26 边界对 lint 可证明，保留低版本明确拒绝、遍历界限和 symlink 拒绝 |
| strategyv2/ResearchRetentionStoreR30.java 中的 installProtectionUnitR34 | 1 | 明确事务检查和早退的括号与缩进，验证原表、保护触发器及重入结果 |
| strategyv2/ResearchRetentionR30.java 中的 clean | 2 | 区分实测物理空闲空间与系统可分配空间，验证清理前后相同口径及原保留策略 |
| StorageMaintenanceFileR82.java 中的 rebuildAndSwap | 1 | 明确实际空间预检和版本条件，验证空间不足保全、恢复和原库字节 |

建议沿用原 B00 签收、唯一持久账本、所有 B01 现场原件和已占版本号。待审政策需要说明新旧政策哈希的继承和 guard 重新绑定步骤。修改范围逐文件逐方法限定，保持 minSdk、原证书、原 DB、既有预算、检查编号和后批业务边界。以上申请不改变冻结政策，也不构成修改这些文件的授权。

在候选 224 的干净检出上重跑 `:app:lintRelease`，退出码为 1，余下 41 项均在上述八个文件内。另在一次性检出的 debug 资源中注入硬编码字符串，得到 `HardcodedText` 和 `UnusedResources` 两个 Error；移走夹具后重跑 release。对应原件为 [224 Release XML](host/lint-release-224.xml) 和 [反例读回](host/lint-injection-readback.json)。
