# 自检与复核边界

| 实际复核项 | 范围 |
|---|---|
| 报告字节 | 外层及内卷 SHA、内卷 CRC、清单 SHA、90 个正文字节长度及 SHA、报告 job/快照/安装源一致 |
| 原施工发布 | 下载 12 批 DELIVERY 与 CI_BUILD_RECEIPT 并对发布资产摘要；12 个 engineering-originals.zip 整包核 SHA，在每包定位验收文件并匹配 DELIVERY 中的 receiptSha256 |
| 逐卡原件 | 从全部批次的 field211-cases.json 逐件读出并校验 284 条原件引用；233 个不重复的内容摘要。B09 子问题的两份正反原件在母卡之内 |
| 版本与代码 | 12 个批次 source tree 和构建收据逐一相等、均为 294 的祖先。每批与上一发布做文件净差异比较。294 之后 3 个提交逐项复核 |
| 实际政策 | main 的旧 46 卡 ISSUES.json 与 7ae8bdc0 补充政策的该文件为同一个 Git blob。补充一是 B01 Release lint 的兼容修订，补充二是 R341DatabaseTestCases.slicedWrites 对现行 RESOURCE_QUEUE 类别的继承回归；发布绑定的 EXECUTION_POLICY.json 实算 SHA 与回执相同 |
| 现场关键复算 | 两个真实 history_hash 按冻结截止从报告数据生成且相符。以报告的原列、原行在内存 SQLite 执行五条失败训练及其继任的只读关联查询 |
| 方案覆盖 | 31 卡、10 批；旧 46+1 卡均有新卡。96 检查、44 指标、16 诊断规则、8 个能力方向及 165 对象均可跳到责任卡。165 个对象列出的报告来源文件都能在已审应用树找到 |
| 施工落点 | 128 个目标路径/方法或已有常量引用，106 个不同文件；在固定应用提交上逐个核对 Git blob 和所标行 |
| 可用性 | 解压后可运行标准库工具；根目录 SHA256SUMS 覆盖包中所有其他文件。报告对比工具显式保留未知值 |

在本目录执行：

```sh
python3 tools/verify_plan.py
python3 tools/verify_plan.py --source /path/to/starcore-public-build --report /path/to/original-294.zip
```

单用第一条可检查方案完整性。完整复核的应用 clone 需含 294、296 和 12 个批次历史提交；用 git fetch origin construction/r344-repair-20261128 获取应用线及其历史。在原报告上重复运行比对命令可验证同份数据没有变动。

公开附录仅保留身份、哈希、结论和操作范围，没有把用户诊断 ZIP 的完整运行日志、设备标识或数据库放入仓库。手机实际安装、运行、输出以这次 294 报告为证。旧签名工程原件证明当时用例的结果；本次没有执行 Android 新版施工、真机连续 24/72 小时或新的自然未来质量试验。
