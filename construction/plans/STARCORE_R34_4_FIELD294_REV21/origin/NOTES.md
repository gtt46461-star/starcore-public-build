# 仓库里找到了哪些检测报告

以方案仓库 gtt46461-star/starcore-public-build 的提交 850cca8100e404f0871d794d5a035bab82856e7e 固定历史原件。应用和旧算法档案固定在 3d1743718be7905fd700856f6a336e26afe9f7c9。现场 294 来自上轮提供的原始压缩包，未把它写成已在公开仓库中找到的第八个包。

|编号|实际位置与还原方式|报告自记源码前缀|
|---|---|---|
|870c、89d1、fabe|construction/evidence/STARCORE_R34_20261123/raw 下三个独立 ZIP|273641e8|
|9325|construction/evidence/STARCORE_R34_1_20261124/raw 下原件|5562f9b1|
|173|construction/plans/STARCORE_R34_3_REPAIR_20261126/report/ORIGINAL_DIAGNOSTIC_173.zip|4d1de9d8|
|0a0f|construction/evidence/STARCORE_REPORT_20261127_0a0f960b 按 REPORT_MANIFEST.json 还原两片，报告中版本为 209|ab2695b1|
|211|construction/packages/STARCORE_R34_4_211_20261128 按 PACKAGE_PARTS.json 还原 27 片，再取原始 211 报告|5c7f1b36|

每份都重读压缩目录，核重复项、CRC、成员唯一性、分片与整包摘要。内层用 R31_SEMANTIC_RECEIPT.json 的摘要核 R30_REPORT.json。程序不会执行原包中的脚本。完整原件留在受控目录。没有把历史报告中的版本名当作已证实的签名构建。回放使用各报告保留的最近数据，无法恢复更早已删除或从未导出的行。

[逐路径与原件摘要](../audit/originals.json) · [入口索引](inventory.json) · [只读取件程序](originals.py) · [跨报期号核账](../compare/NOTES.md)

## 早期材料边界

另核对应用树中用户原始 5.4.0 文本报告的 153 条 R908 基因、125 条资产档、R23 历史重放账与 294 的逐行导入清单。见[具体路径及旧成绩](../legacy/NOTES.md)。同一个程序出现两次按同一身份处理。

检查到上述固定方案提交下的 construction/plans/STARCORE_R33_5_CONSTRUCTION_20261118/PACKAGE_PARTS.json 列 75 个预期片段，指定 parts 目录可见 7 个。该路径不能单独重建所列两个原包。未纳入统计，也没有据此判定其他分支、上传渠道或用户持有副本的完整性。本轮无权声称已找齐全部年代的所有原件。

## 单独取件

统一复验会自动使用临时目录。单独核对时，从本版目录运行以下命令。PLAN_REPO 须能读取上述完整历史提交及其 Git 对象，PRIVATE_NEW_DIR 为专用未创建目录，手动取件不得把设备原件提交到公开仓库。

~~~bash
python3 -B origin/originals.py --repo "$PLAN_REPO" --out "$PRIVATE_NEW_DIR" > "$PRIVATE_NEW_DIR.check.json"
cmp "$PRIVATE_NEW_DIR.check.json" audit/originals.json
~~~

若使用手动命令，请把输出文件放到方案目录之外，避免影响方案全目录清册。
