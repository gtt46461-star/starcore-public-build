# 核验结果与重跑方法

## 身份与范围

| 核验对象 | 此次核对的内容 |
|---|---|
| 历史建设和发布 | B00—B11 的 12 个历史批次到 293；公开发布 294，施工源码 296；方案输入 main@9b04f26，签发输入 34a2282。当前完整方案入口以本修订发布提交为准。 |
| 用户现场 | 重开原始 294 包，20,160,015 字节；SHA-256 `48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264`。逐项回读报告的 96/44/165 与诊断路由，按原域对照 18 张研究图、冻结、训练与结算。 |
| 296 既有工程 | 重下主运行 47619764818 的 signed/device-evidence 与 47619816632 的 regression 三个原 ZIP。主运行的失败断言、已保存的系统导出、同 APK 的 23 个通过方法及摘要均可回读。末批公开 APK 仍为 294。 |
| 重新编译和运行 | API36 平台 jar SHA-256 `d9eb9da824d9e247a352f570f01e1169e725b2954bca9e283a71786c59b59f9a`。JDK21 宿主编译全产品 Java，ASM 逐类提取调用。Linux 编译器预处理 28 个生产 C 单元，并在 JVM 对当前 Java、JNI、SQLite、Zstd 执行存储反例。 |
| 仍需验证 | 本次交付为方案、审计原件和可重复测试。新 APK 的普通入口、用户设备上长时运行/多次导出、历史数据量与磁盘预算、独立预测稳定性及达标签发须在相应批次或自然时间窗验证。 |

## 先检查整包，再复算原件

解压后从本方案目录执行。Python 3.12、Git、JDK 21、Linux C 编译器、JNI headers 及源码解析依赖见 [全源码检查方法](SOURCE_COVERAGE.md)。repo 是干净的 296 应用检出，Git 对象库同时含审计时 main 与签发提交。提供真实 294 原报告、296 三份 CI 原件目录、已解压的修订7和 API36 平台库，位置由执行方设置。脚本都在临时库中运行。

```bash
sha256sum -c SHA256SUMS
python3 -B tools/verify_revision10.py
python3 -B tools/verify_revision10.py --source "$repo" --probes --jni-include "$jni" \
  --candidate-artifacts "$ci296" --android-jar "$android36"
python3 -B tools/verify_revision9.py --source "$repo" --report "$field294" \
  --candidate-artifacts "$ci296" --previous-plan "$rev7" --android-jar "$android36"
```

本版独立验证 26 个主责与涉及卡的完整映射，从 Git 重开每项定位行与 blob，逐文件比较 app/ 全部 1,970 个对象身份；校验旧卡、报告和逐图合同，运行新反例并复核全部编译后回执。原版已知反例在 296 重现是这个“基线复算”通过的条件。后续新候选的正常入口必须给出修复后相反结果，同时保留原始正例；不要改基线探针来掩盖失败。

## 两类容易误读的数字

- 35 份历史文件夹入 JVM 的环境提示，8 个旧 JSONL 混入日志，3 份特意损坏，1 份真实旧宿主 ABI 失败。三组配额测试还含 6,147 个刻意空文件和 99 个零填充文件，另有 3 个空旧 JSONL。逐文件回执把这些和生产故障分开。可用 `tools/star_historical_probe.py` 重验原始字节及 296 APK 成员。
- 168 是字节码文件调用图需另找证据的项目。132 是源码语法加已知动态装载关系后仍需分辨角色的项目。两种图有 121 个共同文件，另 47 个只在字节码待核表、11 个只在源码待核表；合并签收覆盖 179 个不同文件。实际安装包逐源对应、编译器生成代码、原生 ABI 和资源见 [DEX 核查](DEX_AUDIT.md)。

签名候选、现场报告及源码的工程复算摘要见 `audit/replay_receipt10.json`。全套发布核验从最后提交的 ZIP 再次解压执行。
