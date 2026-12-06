# 构建范围与 Java 以外的原件

以应用提交 `3d1743718be7905fd700856f6a336e26afe9f7c9` 的 Git 树列出 app 下全部 183 个非 Java 跟踪路径及 blob，见[逐件清单](audit/non_java_app.tsv)。其中 165 个位于 src/main。源文件枚举和静态引用提供审计边界；每个具体能力的生效由同源运行原件证明。对新增、生成、改名和删除文件要重建候选清单，与基线逐项对照。

| 源码或入口 | 工程验证 |
|---|---|
| AndroidManifest.xml 及 Gradle 的 sourceSets | 由系统解析候选 APK 的 manifest，核后台服务与诊断进程身份、SDK、providers/URI 授权。Gradle 生成的版本、数值语义和资产要从实际 assemble 产物读回，三方工具、历史归档和设备测试各走自己的执行入口。 |
| app/src/main/cpp/report_native_cp4.c | 在实发 ABI 上从报告服务进入 backup0、compress0、decompress0 和 verifyArchiveDirectory0；同时生成、另存、回读、取消及再导出。无原生 ABI 或原库无法解码时验收失败。 |
| 原子/分子 registry、教师和 golden 资产 | 从签名 APK 读取资源、核内容哈希。以持有 ABI 的正式 owner 解码，核冻结引用与下游动作。单独存在 APK 里不能计为已训练。 |
| app/src/main/res、报告入口和旧页面 | 在原功能可用的上批版与候选版使用相同期号和保留数据比较，可打开、查询、图形、分享、撤销和重入各走一次实际 UI。 |
| SQLite、Zstandard、签名与构建配置 | 复用已有锁定依赖及版本工具，除非本卡原始故障证明必须修改。若改则验证旧格式可读、大小边界、损坏和取消情形，再由正式使用者处理原件。 |

完整 Java 与声明入口见[应用主链](JAVA_CHAIN.md)，每批要交的功能保全见[保全规程](PRESERVATION.md)。