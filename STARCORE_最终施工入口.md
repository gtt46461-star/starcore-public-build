# STARCORE 414 · Rev35 当前施工入口

从 [Rev35 总控](construction/plans/STARCORE_R34_4_FIELD414_REV35/README.md) 开始。按 [工程契约](construction/plans/STARCORE_R34_4_FIELD414_REV35/engineering35.md) 和 [十批 27 项工单](construction/plans/STARCORE_R34_4_FIELD414_REV35/work35.csv) 修改应用，用 [验收清单](construction/plans/STARCORE_R34_4_FIELD414_REV35/QA.md) 逐项签收。[直接复制施工提示词](construction/plans/STARCORE_R34_4_FIELD414_REV35/CODEX.txt)。

应用分支为 `construction/r344-repair-20261128`，增量核对 414 基线。main 管方案。[Rev34 的 463 键与 104 项子用例](construction/plans/STARCORE_R34_4_FIELD414_REV34/revision34.md) 继续有效。上期计划开奖后 4 秒停止接收，5 秒完成，目标开奖前 5 秒仅供后台。当前仅完成回放和参考测试，正式放行与稳定优势未证实。

<details>
<summary>历次入口原文 · 供追溯，旧版时序及执行顺序以 Rev35 为准</summary>

# STARCORE 当前施工入口 · R34.4 Rev34

2026-12-26 更新。当前依据为手机安装码 **577311414**，应用分支 `construction/r344-repair-20261128`，复核提交为 `e60d20a39ad3fcd6173761779d892e885d47242a`。从应用实际头增量修复。方案在 main，应用源码不在此处施工。

[Rev34 当前总控](construction/plans/STARCORE_R34_4_FIELD414_REV34/revision34.md) · [14 项补充能力](construction/plans/STARCORE_R34_4_FIELD414_REV34/abilities34.csv) · [名称与缺口](construction/plans/STARCORE_R34_4_FIELD414_REV34/capability34.md) · [教师核验](construction/plans/STARCORE_R34_4_FIELD414_REV34/binding34.md) · [全位置多窗](construction/plans/STARCORE_R34_4_FIELD414_REV34/windows34.md) · [选位集中](construction/plans/STARCORE_R34_4_FIELD414_REV34/position34.md) · [滚动矩阵](construction/plans/STARCORE_R34_4_FIELD414_REV34/matrix34.md) · [动态选择](construction/plans/STARCORE_R34_4_FIELD414_REV34/select34.md) · [轨迹网络](construction/plans/STARCORE_R34_4_FIELD414_REV34/temporal34.md) · [公式生成和递归](construction/plans/STARCORE_R34_4_FIELD414_REV34/diverse34.md) · [稳定性](construction/plans/STARCORE_R34_4_FIELD414_REV34/stability34.md) · [正反例](construction/plans/STARCORE_R34_4_FIELD414_REV34/cases34.csv)

Rev34 为当前方案。十批 27 项、463 键、104 个专项用例。原包 414 影子 63/209，正式已结 0。17 档历史长度，14 档有支持。1200 条不同探针轨迹没有转化为已确认优势。仅更新方案和离线参考工具，未修改 APK。

[诊断与完整方案](construction/plans/STARCORE_R34_4_FIELD414_REV34/README.md) · [27 项工单](construction/plans/STARCORE_R34_4_FIELD414_REV34/batches.md) · [Codex 施工指令](construction/plans/STARCORE_R34_4_FIELD414_REV34/CODEX.txt) · [研究与创造](construction/plans/STARCORE_R34_4_FIELD414_REV34/creation.md) · [胜率复算](construction/plans/STARCORE_R34_4_FIELD414_REV34/quality.md)

十批先解决短历史冻结、写队列阻塞、进化触发器冲突、缺表与反馈问题。原签发布、现场运行、自然未来和正式结算分别验收。此次仅更新方案与复核工具。原 W 发布协议保留，同级 Rev16、23、24 及原件不变。原发布绑定仍用 [932a83f3](https://github.com/gtt46461-star/starcore-public-build/tree/932a83f347b49353f8639c205fcf583885ea9213) 的干净检出，不可将覆盖构建标为正式签收。

[新增断点与复测](construction/plans/STARCORE_R34_4_FIELD414_REV34/findings.md) · [自我递归进化](construction/plans/STARCORE_R34_4_FIELD414_REV34/evolution.md) · [生成器源码修改点](construction/plans/STARCORE_R34_4_FIELD414_REV34/recursion_owners.md) · [构建与发布](construction/plans/STARCORE_R34_4_FIELD414_REV34/engineering.md)

[独立繁衍与生成程序](construction/plans/STARCORE_R34_4_FIELD414_REV34/factory.md) · [复试及功效](construction/plans/STARCORE_R34_4_FIELD414_REV34/validation.md) · [各批工程互证](construction/plans/STARCORE_R34_4_FIELD414_REV34/batch_gate.md)

[约 30% 的原因与复算](construction/plans/STARCORE_R34_4_FIELD414_REV34/math28.md) · [选择与淘汰反例](construction/plans/STARCORE_R34_4_FIELD414_REV34/selection_code.md) · [持续创造和升级](construction/plans/STARCORE_R34_4_FIELD414_REV34/upgrade28.md)

[Rev29 基础总控](construction/plans/STARCORE_R34_4_FIELD414_REV34/delivery29.md) · [矩阵及图表核查](construction/plans/STARCORE_R34_4_FIELD414_REV34/coverage29.md) · [四代实验](construction/plans/STARCORE_R34_4_FIELD414_REV34/forge29.md) · [Java 训练实测](construction/plans/STARCORE_R34_4_FIELD414_REV34/kernel29.md)

[Rev30 接收点](construction/plans/STARCORE_R34_4_FIELD414_REV34/integration30.md) · [六种环境对照](construction/plans/STARCORE_R34_4_FIELD414_REV34/channel30.md) · [并列命中拆解](construction/plans/STARCORE_R34_4_FIELD414_REV34/ties30.md) · [Java 排序复测](construction/plans/STARCORE_R34_4_FIELD414_REV34/java_ties30.md) · [两项递归实验](construction/plans/STARCORE_R34_4_FIELD414_REV34/branch30.md) · [创造与升级](construction/plans/STARCORE_R34_4_FIELD414_REV34/design30.md) · [最终决策核验](construction/plans/STARCORE_R34_4_FIELD414_REV34/decision30.md) · [8 个新增用例](construction/plans/STARCORE_R34_4_FIELD414_REV34/cases30.csv)

[Rev31 前版诊断](construction/plans/STARCORE_R34_4_FIELD414_REV34/revision31.md) · [退步定位](construction/plans/STARCORE_R34_4_FIELD414_REV34/margins31.md) · [权重上界](construction/plans/STARCORE_R34_4_FIELD414_REV34/ceiling31.md) · [互补核查](construction/plans/STARCORE_R34_4_FIELD414_REV34/pair31.md) · [新家族文法](construction/plans/STARCORE_R34_4_FIELD414_REV34/grammar31.md) · [双亲分解](construction/plans/STARCORE_R34_4_FIELD414_REV34/factor31.md) · [逐期学习](construction/plans/STARCORE_R34_4_FIELD414_REV34/rolling31.md) · [神经选择器](construction/plans/STARCORE_R34_4_FIELD414_REV34/selector31.md) · [反馈重放](construction/plans/STARCORE_R34_4_FIELD414_REV34/feedback31.md) · [新场景](construction/plans/STARCORE_R34_4_FIELD414_REV34/cases31.csv)

[Rev32 前版诊断](construction/plans/STARCORE_R34_4_FIELD414_REV34/revision32.md) · [八次初始化](construction/plans/STARCORE_R34_4_FIELD414_REV34/seeds32.md) · [Java 训练](construction/plans/STARCORE_R34_4_FIELD414_REV34/java32.md) · [随机重建](construction/plans/STARCORE_R34_4_FIELD414_REV34/rebuild32.md) · [共同失误](construction/plans/STARCORE_R34_4_FIELD414_REV34/rescue32.md) · [结构变异](construction/plans/STARCORE_R34_4_FIELD414_REV34/breed32.md) · [集合网络](construction/plans/STARCORE_R34_4_FIELD414_REV34/shared32.md) · [递归分流](construction/plans/STARCORE_R34_4_FIELD414_REV34/router32.md) · [后继冻结核验](construction/plans/STARCORE_R34_4_FIELD414_REV34/forward32.md) · [条件下界](construction/plans/STARCORE_R34_4_FIELD414_REV34/lower32.md) · [新场景](construction/plans/STARCORE_R34_4_FIELD414_REV34/cases32.csv)

[Rev33 前版诊断](construction/plans/STARCORE_R34_4_FIELD414_REV34/revision33.md) · [特征消融](construction/plans/STARCORE_R34_4_FIELD414_REV34/bottleneck33.md) · [递归诊断](construction/plans/STARCORE_R34_4_FIELD414_REV34/credit33.md) · [Java 判重](construction/plans/STARCORE_R34_4_FIELD414_REV34/gate33.md) · [结构创造](construction/plans/STARCORE_R34_4_FIELD414_REV34/family33.md) · [递归改写](construction/plans/STARCORE_R34_4_FIELD414_REV34/evolve33.md) · [整盘预测](construction/plans/STARCORE_R34_4_FIELD414_REV34/board33.md) · [窗口偏差](construction/plans/STARCORE_R34_4_FIELD414_REV34/sampler33.md) · [错失分流](construction/plans/STARCORE_R34_4_FIELD414_REV34/switch33.md) · [全程复算](construction/plans/STARCORE_R34_4_FIELD414_REV34/repeat33.md) · [新版本对账](construction/plans/STARCORE_R34_4_FIELD414_REV34/paired33.md) · [新场景](construction/plans/STARCORE_R34_4_FIELD414_REV34/cases33.csv)

---

<details>
<summary>历史入口，仅供回溯。以下旧版本指令不再作为本轮起点</summary>

# STARCORE 当前施工方案

当前施工入口为 **R34.4 修订 21（2026-12-12）**。10 批、31 卡、1504 个原验收键。应用分支 construction/r344-repair-20261128，源码 577311296（3d1743718be7905fd700856f6a336e26afe9f7c9），现场 577311294。以仓库七份报告和 294 交叉核账，恢复两份历史程序快照，按共同机会重放并逐亲对照。新增旧算法消费、选亲、观察冻结和报告反测。尚未证实新增合格资产，正式胜率缺已结分母。未发布新 APK。

[复验结果](construction/plans/STARCORE_R34_4_FIELD294_REV21/README.md) · [逐卡施工与反测](construction/plans/STARCORE_R34_4_FIELD294_REV21/STATUS.md) · [施工指令](construction/plans/STARCORE_R34_4_FIELD294_REV21/EXECUTE.md) · [复核方法](construction/plans/STARCORE_R34_4_FIELD294_REV21/VERIFICATION.md) · [新家族和替换规则](construction/plans/STARCORE_R34_4_FIELD294_REV21/PROTOCOL.md) · [离线看板](construction/plans/STARCORE_R34_4_FIELD294_REV21/INDEX.html) · [当前入口](construction/plans/STARCORE_R34_4_FIELD294_REV21/tools/wave21.py)

[仓库原件](construction/plans/STARCORE_R34_4_FIELD294_REV21/origin/NOTES.md) · [跨报核账](construction/plans/STARCORE_R34_4_FIELD294_REV21/compare/NOTES.md) · [旧高分](construction/plans/STARCORE_R34_4_FIELD294_REV21/legacy/NOTES.md) · [评分和反馈](construction/plans/STARCORE_R34_4_FIELD294_REV21/slice/NOTES.md) · [历史重放](construction/plans/STARCORE_R34_4_FIELD294_REV21/replay/NOTES.md) · [新公式对照](construction/plans/STARCORE_R34_4_FIELD294_REV21/lab/NOTES.md) · [训练与选亲](construction/plans/STARCORE_R34_4_FIELD294_REV21/consumer/NOTES.md) · [代际归因](construction/plans/STARCORE_R34_4_FIELD294_REV21/gen/NOTES.md) · [报告校验](construction/plans/STARCORE_R34_4_FIELD294_REV21/controls/NOTES.md) · [完整隔离候选](construction/plans/STARCORE_R34_4_FIELD294_REV21/patch/candidate21.patch)

[十批原清单](construction/plans/STARCORE_R34_4_FIELD294_REV16/BATCHES.md) · [修订 18 的现场报告复核](construction/plans/STARCORE_R34_4_FIELD294_REV18/README.md) · [唯一主链和 18 图](construction/plans/STARCORE_R34_4_FIELD294_REV20/RESEARCH.md)。从修订 21 目录调用 tools/wave21.py。使用 work 读取原卡和追加施工要求。执行前核实同一版本的原件，历史回放仅供研究。

保留 REV10–REV21 十二个同级目录。从仓库根运行 [整包重建程序](construction/distributions/build_rev21.py)（python3 -B construction/distributions/build_rev21.py）。同一压缩环境下完整 ZIP 为 15,318,351 字节，共 714 项，SHA-256 为 32a95dea7dbff039d9c06817273e442fc34f28bc6bb668c4e16da95fefd8a847。

## 历史方案

[修订 20](construction/plans/STARCORE_R34_4_FIELD294_REV20/README.md) · [修订 19](construction/plans/STARCORE_R34_4_FIELD294_REV19/README.md) · [修订 18](construction/plans/STARCORE_R34_4_FIELD294_REV18/README.md) · [修订 17](construction/plans/STARCORE_R34_4_FIELD294_REV17/README.md) · [修订 16](construction/plans/STARCORE_R34_4_FIELD294_REV16/README.md) · [修订 15](construction/plans/STARCORE_R34_4_FIELD294_REV15/README.md) · [修订 14](construction/plans/STARCORE_R34_4_FIELD294_REV14/README.md) · [修订 13](construction/plans/STARCORE_R34_4_FIELD294_REV13/README.md) · [修订 13 底稿 ZIP](construction/distributions/STARCORE_R34_4_FIELD294_REV13.zip) · [修订 12](construction/plans/STARCORE_R34_4_FIELD294_REV12/README.md) · [修订 11](construction/plans/STARCORE_R34_4_FIELD294_REV11/README.md) · [修订 10](construction/plans/STARCORE_R34_4_FIELD294_REV10/README.md)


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

</details>


</details>
