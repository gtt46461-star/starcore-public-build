# 修订 9 如何复查

完整性验收使用不可变应用提交 3d1743718be7905fd700856f6a336e26afe9f7c9、签发基线 34a22825b42d84c842495313d0a7985f1c6f70f1，上一公开方案为 2bb7b6414d0160341811ca417583ab30f61cc949。本次继续用 294 的原导出和 296 的三份工程原件比对。材料和数据域分别见[294 手机](FIELD_AUDIT.md)、[296 候选](CANDIDATE_296.md)、[来源及签名](BATCH_RECEIPT.md)。

| 检查 | 实跑范围 | 结论边界 |
|---|---|---|
| 主卡、源码与报告 | 10 批31卡逐句对机器清单，172 个母卡锚点、123 个不同文件、另 114 个逐图锚点；逐字节核 296 app 树 1,970 个路径；96/44/165、16 诊断规则、8 能力方向及原 B 批归属保全。新增逐行核 96 个检查、4 组共 51 条原始子判定与 17 条镜像。 | 复核源码范围和报告事实，真实调用按每个发行版单独观察。 |
| 旧版 APK 与验收状态 | 用 SDK 36.0.0 独立重验实际 294 与 296 的 APK 字节、包名、versionCode 和证书，两者 v1、v2 签名通过。新收据工具核 9 个合法、50 个异常夹具。 | 294 为已发布旧包，296 为已有原签候选。工程候选、已发布、现场确认按各自原件签收。 |
| 296 后台因果 | 从原 CI 日志与真实提供方代码恢复首期，主机走原 TLS 回应和 SQLite 历史查询，JVM 原冻结与 B05 13/23/24/240 四组对照。 | 首期失败、夹具已有 240 期、第二期延时未执行都有证据。具体失去冻结的 Android 阶段须按对照实验重跑。 |
| 存储、逐期跟跑 | 用 294 原导出及 SQLite/文件锁重放十项存储故障合同；提取 296 实际查询，用独立 SQLite 连接复现并发超额、重启漏结算，记录正确事务和补洞的对照。 | 设备可回收空间、W 候选容量与实际时延仍待该 APK 连续实测。 |
| 新配方与图 | 完整 296 应用 Java 生产源码在 JDK21/API36 环境用宿主适配编译，探针使用真实数学与训练类。运行完整图编译、训练/中断恢复、冻结模型 1,200 动作评分；通过原研究 SQL、Java 搜索/漂移逻辑与 294 保留的开奖检查分页和时间窗。 | 计算机会、配方逻辑和固定反例有实测。Android 上持久注册、屏幕后实时出号、18图消费及独立代际优势仍由 W 批交付。 |
| 总体验收 | 签收不变式包括同一数据身份、卡依赖无环、祖先已发布、每卡当批有产物、整批后置发布。故意改写同卡说明、伪造未来批依赖或移走报告归属，重算清单后也应被发现。 | 本轮未修改应用源码，未生产 W01—W10 新 APK。 |

在解压目录执行。完整模式需要 Git 工作副本（含应用、签发和 main 的固定历史），Python 3、JDK 21 的 java/javac、Android SDK Platform 36 的 android.jar；工作区应有该主机编译所需内存与临时空间。资料可独立按项提供；结果注明回读了哪些原件。previous-plan 特指修订 7 的旧验收工具，只用于重演旧误判，施工入口仍为本修订。

```sh
python3 -B tools/verify_revision9.py
python3 -B tools/verify_revision9.py --source /path/to/repo --report /private/original294.zip --candidate-artifacts /path/to/296-artifacts --previous-plan /path/to/STARCORE_R34_4_FIELD294_REV7 --android-jar /path/to/android-sdk/platforms/android-36/android.jar
```

296 工件目录应含 field-296-signed.zip、field-296-device-evidence.zip、field-296-regression.zip。目录中原始工件需保持官方 SHA。真实 APK 验签命令与摘要见[批次收据最后一节](BATCH_RECEIPT.md)。分项重跑及各项限制见[存储](STORAGE_RECOVERY.md)、[后台](RUNTIME_CAUSAL.md)、[容量](LIVE_CAPACITY.md)、[策略编译](COMPILER_PATH.md)、[18 图](RESEARCH_ACTIVATION.md)。全部测试均不会修改外部应用仓库或用户设备。
