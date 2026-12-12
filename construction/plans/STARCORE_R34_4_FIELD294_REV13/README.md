# STARCORE R34.4 修订 13

2026 年 12 月 12 日。先读 [W01 开工页](batches/W01.md) 和 [按批执行的指令](EXECUTE.md)。当前方案基于 [应用 577311296](https://github.com/gtt46461-star/starcore-public-build/tree/3d1743718be7905fd700856f6a336e26afe9f7c9) 及 [手机 577311294 对应源码](https://github.com/gtt46461-star/starcore-public-build/tree/8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78)。应用施工分支为 construction/r344-repair-20261128。本次更新方案与检查程序，应用源码和已签包保持原样。

**本次最重要的调整是先让每批都能独立启动和交付。** 原发布端会拒绝新的 W 输入。原快训要求尚未明确哪条合法任务可以启动。仅调整研究内部顺序仍可能在实际选择前拿不到证明。原收据工具检查了母卡，未逐一验证所有专项，也不追溯整条前驱。修订 13 对这几处给出实际入口、修改顺序、复现脚本、正例与拒绝条件。

| 任务 | 从这里进入 |
|---|---|
| 10 批 31 张母卡，18 处新增或修正 | [分批清单](BATCHES.md) · [39 个源文件的 50 处定位](audit/findings13.json) |
| 按一期追查唯一主链和各环节边界 | [主链与首个断点](MAINLINE.md) · [手机原始时间复算](../STARCORE_R34_4_FIELD294_REV12/field.md) |
| W01 版本、签发与交付 | [W 身份、B 账和覆盖包](gate_release.md) · [逐批证据与命令](gate_handoff.md) |
| W01–04 保住导出、抓取、后台和冻结 | [等待与升级](gate_storage.md) · [主备源与原件绑定](gate_runtime.md) |
| W05–07 启动、训练与子代 | [冷启动与增量](gate_learning.md) · [多机制创造](../STARCORE_R34_4_FIELD294_REV10/CREATION_HANDOFF.md) |
| W08 图表与动作 | [三项签收纠正](gate_charts.md) · [十八图合同](../STARCORE_R34_4_FIELD294_REV10/CHART_HANDOFF.md) |
| W09 登记、资格和首次选择 | [激活名册与调度窗口](gate_decision.md) · [原七项资格问题](../STARCORE_R34_4_FIELD294_REV12/decision.md) |
| W10 工程验收、复跑及现场分离 | [末批清单](batches/W10.md) · [验收索引](audit/contracts13.json) · [自检实测与限度](VERIFICATION.md) |

## 执行边界

本目录为唯一当前入口。压缩包内修订 10、11、12 是相邻只读底稿，保留各自原始校验清单。上一版文字中的“当前”只指当时。先按本版明确的改动和签收口径执行，其余继续履行原合同。旧入口可查 [逐文件改动](../STARCORE_R34_4_FIELD294_REV10/README.md)、[历史修正](../STARCORE_R34_4_FIELD294_REV11/README.md)、[全树扫描及 32 项复核](../STARCORE_R34_4_FIELD294_REV12/README.md)。独立 ZIP 不携带安卓源码、SDK、签名材料或手机原始私有报告。

1,058 个应验项含历史专项、复核和末批复测。每项按同一 APK 分别观察生产者、读者及拒绝例。检查器能拒绝漏项和许多错绑，不能证明记录来自真实设备、所有业务代码都正确或所有问题已消除。当前只完成方案复核。只有应用实改、原入口运行、同包证据和发布读回才能签相应工程批次，现场效果另验。
