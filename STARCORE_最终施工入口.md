# STARCORE 当前施工方案

当前施工入口为 **R34.4 修订 20（2026-12-12）**。10 批、31 卡、1504 个原验收键。应用分支 construction/r344-repair-20261128，源码 577311296（3d1743718be7905fd700856f6a336e26afe9f7c9），现场 577311294。新增归因复核、旧影子逐笔核账、开放生成队列、五段回放、数量与功效检查、三组候选代码和严格回读。未签收新设备结果或发布新 APK，正式胜率暂无已结分母。

[现场核账及结论](construction/plans/STARCORE_R34_4_FIELD294_REV20/README.md) · [逐卡施工与反测](construction/plans/STARCORE_R34_4_FIELD294_REV20/STATUS.md) · [施工指令](construction/plans/STARCORE_R34_4_FIELD294_REV20/EXECUTE.md) · [复核方法](construction/plans/STARCORE_R34_4_FIELD294_REV20/VERIFICATION.md) · [主链及18图](construction/plans/STARCORE_R34_4_FIELD294_REV20/RESEARCH.md) · [离线看板](construction/plans/STARCORE_R34_4_FIELD294_REV20/INDEX.html) · [当前入口](construction/plans/STARCORE_R34_4_FIELD294_REV20/tools/wave20.py)

[质量指标与错误归因](construction/plans/STARCORE_R34_4_FIELD294_REV20/causes/NOTES.md) · [影子与实际消费](construction/plans/STARCORE_R34_4_FIELD294_REV20/signal/NOTES.md) · [开放队列](construction/plans/STARCORE_R34_4_FIELD294_REV20/queue/NOTES.md) · [矩阵与家族](construction/plans/STARCORE_R34_4_FIELD294_REV20/family/NOTES.md) · [训练与校准](construction/plans/STARCORE_R34_4_FIELD294_REV20/train/NOTES.md) · [历史复测](construction/plans/STARCORE_R34_4_FIELD294_REV20/experiments/NOTES.md) · [数量与稳定性](construction/plans/STARCORE_R34_4_FIELD294_REV20/screen/NOTES.md) · [资格与证书](construction/plans/STARCORE_R34_4_FIELD294_REV20/quality/NOTES.md) · [报告校验](construction/plans/STARCORE_R34_4_FIELD294_REV20/gate/NOTES.md) · [完整隔离候选](construction/plans/STARCORE_R34_4_FIELD294_REV20/patch/candidate20.patch)

[十批原清单](construction/plans/STARCORE_R34_4_FIELD294_REV16/BATCHES.md) · [修订 18 的现场报告复核](construction/plans/STARCORE_R34_4_FIELD294_REV18/README.md)。从修订 20 目录调用 tools/wave20.py。使用 work 读取原卡和新增施工及反例。执行前核实同一版本的原件，不把主机研究结果当作新独立样本。

保留 REV10–REV20 十一个同级目录。从仓库根运行 [整包重建程序](construction/distributions/build_rev20.py)（python3 -B construction/distributions/build_rev20.py）。同一压缩环境下完整 ZIP 为 14,974,271 字节，共 658 项，SHA-256 为 1575e80a99a5498872ae868c7dddb4b0686d72059bbded1b5fa4d847e8046895。

## 历史方案

[修订 19](construction/plans/STARCORE_R34_4_FIELD294_REV19/README.md) · [修订 18](construction/plans/STARCORE_R34_4_FIELD294_REV18/README.md) · [修订 17](construction/plans/STARCORE_R34_4_FIELD294_REV17/README.md) · [修订 16](construction/plans/STARCORE_R34_4_FIELD294_REV16/README.md) · [修订 15](construction/plans/STARCORE_R34_4_FIELD294_REV15/README.md) · [修订 14](construction/plans/STARCORE_R34_4_FIELD294_REV14/README.md) · [修订 13](construction/plans/STARCORE_R34_4_FIELD294_REV13/README.md) · [修订 13 底稿 ZIP](construction/distributions/STARCORE_R34_4_FIELD294_REV13.zip) · [修订 12](construction/plans/STARCORE_R34_4_FIELD294_REV12/README.md) · [修订 11](construction/plans/STARCORE_R34_4_FIELD294_REV11/README.md) · [修订 10](construction/plans/STARCORE_R34_4_FIELD294_REV10/README.md)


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
