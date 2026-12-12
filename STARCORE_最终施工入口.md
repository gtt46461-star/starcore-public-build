# STARCORE 当前施工方案

当前施工入口为 **R34.4 修订 19（2026-12-12）**。10 批、31 卡、1,504 个验收键。应用分支 construction/r344-repair-20261128，已审源码 577311296（3d1743718be7905fd700856f6a336e26afe9f7c9），手机报告 577311294。本次修订方案、验收工具和四组候选代码，尚未签收修后整机或发布新 APK。

[现场核账及主链](construction/plans/STARCORE_R34_4_FIELD294_REV19/README.md) · [逐卡施工与反测](construction/plans/STARCORE_R34_4_FIELD294_REV19/STATUS.md) · [施工指令](construction/plans/STARCORE_R34_4_FIELD294_REV19/EXECUTE.md) · [复核方法](construction/plans/STARCORE_R34_4_FIELD294_REV19/VERIFICATION.md) · [离线查询](construction/plans/STARCORE_R34_4_FIELD294_REV19/INDEX.html) · [当前工具](construction/plans/STARCORE_R34_4_FIELD294_REV19/tools/wave19.py)

[历史与队列模拟](construction/plans/STARCORE_R34_4_FIELD294_REV19/history/NOTES.md) · [跨代矩阵](construction/plans/STARCORE_R34_4_FIELD294_REV19/family/NOTES.md) · [结算反馈](construction/plans/STARCORE_R34_4_FIELD294_REV19/loop/NOTES.md) · [研究图](construction/plans/STARCORE_R34_4_FIELD294_REV19/charts/NOTES.md) · [资格与证书](construction/plans/STARCORE_R34_4_FIELD294_REV19/quality/NOTES.md) · [报告校验](construction/plans/STARCORE_R34_4_FIELD294_REV19/report/NOTES.md) · [完整隔离候选](construction/plans/STARCORE_R34_4_FIELD294_REV19/patch/candidate19.patch)

[十批原清单](construction/plans/STARCORE_R34_4_FIELD294_REV16/BATCHES.md) · [修订 18 的现场报告复核](construction/plans/STARCORE_R34_4_FIELD294_REV18/README.md)。从修订 19 目录运行 tools/wave19.py。使用 work 读取每一张卡的追加施工、旧锚点与测试。执行前核实原件及当前分支，不能把主机回归算作现场签收。

保留 REV10–REV19 十个同级目录。从仓库根目录运行 [整包重建程序](construction/distributions/build_rev19.py)（python3 -B construction/distributions/build_rev19.py）。同一压缩环境下完整 ZIP 为 14,652,329 字节，SHA-256 为 99fc702a0d7c9b847ac3fe2dc87a189a6efb7efc9c8effdffa83ddfbd220e241。

## 历史方案

[修订 18](construction/plans/STARCORE_R34_4_FIELD294_REV18/README.md) · [修订 17](construction/plans/STARCORE_R34_4_FIELD294_REV17/README.md) · [修订 16](construction/plans/STARCORE_R34_4_FIELD294_REV16/README.md) · [修订 15](construction/plans/STARCORE_R34_4_FIELD294_REV15/README.md) · [修订 14](construction/plans/STARCORE_R34_4_FIELD294_REV14/README.md) · [修订 13](construction/plans/STARCORE_R34_4_FIELD294_REV13/README.md) · [修订 13 底稿 ZIP](construction/distributions/STARCORE_R34_4_FIELD294_REV13.zip) · [修订 12](construction/plans/STARCORE_R34_4_FIELD294_REV12/README.md) · [修订 11](construction/plans/STARCORE_R34_4_FIELD294_REV11/README.md) · [修订 10](construction/plans/STARCORE_R34_4_FIELD294_REV10/README.md)


历史施工入口为 **R34.4 修订 9**。应用线 construction/r344-repair-20261128。按 10 个 W 批次执行，共 31 卡。

[总表与现场原因](construction/plans/STARCORE_R34_4_FIELD294_REV9/REV9_AUDIT.md) · [31卡交接顺序](construction/plans/STARCORE_R34_4_FIELD294_REV9/CONSTRUCTION_ORDER.md) · [施工指令](construction/plans/STARCORE_R34_4_FIELD294_REV9/EXECUTE.md) · [复算范围](construction/plans/STARCORE_R34_4_FIELD294_REV9/VERIFICATION_9.md) · [下载完整方案](construction/distributions/STARCORE_R34_4_FIELD294_REV9.zip)

历史方案为 **R34.4 修订 8（2026-12-07）**。应用线为 `construction/r344-repair-20261128`，已审源码为 `3d1743718be7905fd700856f6a336e26afe9f7c9`。10 批、31 张母卡，18 张研究图逐项签收。294 手机原件与 296 工程原件分域验。

[方案与15组缺口](construction/plans/STARCORE_R34_4_FIELD294_REV8/REV8_AUDIT.md) · [施工任务书](construction/plans/STARCORE_R34_4_FIELD294_REV8/EXECUTE.md) · [296原件](construction/plans/STARCORE_R34_4_FIELD294_REV8/CANDIDATE_296.md) · [严格复算](construction/plans/STARCORE_R34_4_FIELD294_REV8/VERIFICATION_8.md) · [下载整包](construction/distributions/STARCORE_R34_4_FIELD294_REV8.zip)

上一版为 **R34.4 修订7 · 18项研究和实时主链严格复核**。按 W01—W10 顺序施工，共 31 张卡。应用线 `construction/r344-repair-20261128`，当前审计基线 `3d1743718be7905fd700856f6a336e26afe9f7c9`。[方案总入口](construction/plans/STARCORE_R34_4_FIELD294_REV7/README.md) · [施工任务书](construction/plans/STARCORE_R34_4_FIELD294_REV7/EXECUTE.md) · [整包下载](construction/distributions/STARCORE_R34_4_FIELD294_REV7.zip)

[18项逐图施工与主链](construction/plans/STARCORE_R34_4_FIELD294_REV7/CHARTS_AND_MAINLINE.md) · [294实数复算](construction/plans/STARCORE_R34_4_FIELD294_REV7/FIELD_REPLAY.md) · [其他9组现场缺口](construction/plans/STARCORE_R34_4_FIELD294_REV7/RESIDUAL_AUDIT.md) · [上版修订6](construction/plans/STARCORE_R34_4_FIELD294_REV6/README.md)

[全应用主链与 Java](construction/plans/STARCORE_R34_4_FIELD294_REV7/JAVA_CHAIN.md) · [开放数学创造](construction/plans/STARCORE_R34_4_FIELD294_REV7/CREATION.md) · [历史分拣与前瞻优势](construction/plans/STARCORE_R34_4_FIELD294_REV7/LEARNING.md) · [原报告保护](construction/plans/STARCORE_R34_4_FIELD294_REV7/PRESERVATION.md) · [修订 5 历史版本](construction/plans/STARCORE_R34_4_FIELD294_REV5/README.md)

[上版修订4](construction/plans/STARCORE_R34_4_REPAIR_20261201_REV4/README.md)

## 历史R34.3入口（保留）

此前方案为 **R34.3-173 修订2（2026-11-26）**，以安装577311173、源码`4d1de9d83692635b5c5ce39144fece1c8a31c8ac`为底座。

[完整施工方案](construction/plans/STARCORE_R34_3_REPAIR_20261126/CONSTRUCTION_PLAN.md) · [44项问题](construction/plans/STARCORE_R34_3_REPAIR_20261126/ISSUES.md) · [完整执行提示词](construction/plans/STARCORE_R34_3_REPAIR_20261126/CODEX_EXECUTE.md) · [12批施工](construction/plans/STARCORE_R34_3_REPAIR_20261126/BATCH_INDEX.md) · [原始报告](construction/plans/STARCORE_R34_3_REPAIR_20261126/report/ORIGINAL_DIAGNOSTIC_173.zip)

所有入口与附录见[CURRENT_FINAL_PLAN.md](CURRENT_FINAL_PLAN.md)。保留旧验收与成熟能力，精确补丁按before/after哈希串行施工；APK继续R34.2系列并绑定field173计划。

该轮10组67步64文件，补齐构建语义身份、滚动等待/回收和逐指标职责；完成方案、补丁准备和24条主机命令范围内的验证；实际应用施工、Android、设备长稳和自然质量分别验收，不假报软件完工。
