# STARCORE 414 · Rev35 当前施工入口

从 [Rev35 总控](construction/plans/STARCORE_R34_4_FIELD414_REV35/README.md) 开始。按 [工程契约](construction/plans/STARCORE_R34_4_FIELD414_REV35/engineering35.md) 和 [十批 27 项工单](construction/plans/STARCORE_R34_4_FIELD414_REV35/work35.csv) 修改应用，用 [验收清单](construction/plans/STARCORE_R34_4_FIELD414_REV35/QA.md) 逐项签收。[直接复制施工提示词](construction/plans/STARCORE_R34_4_FIELD414_REV35/CODEX.txt)。

应用分支为 `construction/r344-repair-20261128`，增量核对 414 基线。main 管方案。[Rev34 的 463 键与 104 项子用例](construction/plans/STARCORE_R34_4_FIELD414_REV34/revision34.md) 继续有效。上期计划开奖后 4 秒停止接收，5 秒完成，目标开奖前 5 秒仅供后台。当前仅完成回放和参考测试，正式放行与稳定优势未证实。

<details>
<summary>历次入口原文 · 供追溯，旧版时序及执行顺序以 Rev35 为准</summary>

# STARCORE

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

## 历史R34.2方案入口（保留）

> **历史施工方案：[STARCORE R34.2 · 152底座完整返修（2026-11-25）](construction/plans/STARCORE_R34_2_REPAIR_20261125/CONSTRUCTION_PLAN.md)。** [57项详细问题](construction/plans/STARCORE_R34_2_REPAIR_20261125/ISSUES.md) · [12批施工](construction/plans/STARCORE_R34_2_REPAIR_20261125/BATCH_INDEX.md) · [唯一Codex任务书](construction/plans/STARCORE_R34_2_REPAIR_20261125/CODEX_EXECUTE.md) · [全量覆盖](construction/plans/STARCORE_R34_2_REPAIR_20261125/coverage/README.md) · [实际自检](construction/plans/STARCORE_R34_2_REPAIR_20261125/SELF_CHECK.md)。应用基线为`eb8f82a8bda8db22f1f122095217132f07053bcb` / 577311152；main本次只更新方案和入口。方案自检不代签应用修复、APK、真机或自然质量。

## 历史发布记录

<!-- R29_CHECKPOINT06_POINTER -->
> **R29 历史应用源码：[bb607cf5ab69](https://github.com/gtt46461-star/starcore-public-build/commit/bb607cf5ab69f7286f859e43f87ada85a5bc456d)，施工分支 [`construction/r29-20261029`](https://github.com/gtt46461-star/starcore-public-build/tree/construction/r29-20261029)。** main仅发布方案入口，不是最新应用代码。
>
> R29.1 checkpoint06（577291006）是修复验证检查点，**尚未完整签收11批/52卡/44指标，也未验证自然命中率**。[施工账本](https://github.com/gtt46461-star/starcore-public-build/blob/construction/r29-20261029/construction/r29/STATUS.md)。
>
> APK按原安装证书选择：[原R13/R26证书](https://github.com/gtt46461-star/starcore-public-build/releases/download/r29-official-577291006-bb607cf5ab69/STARCORE-R29.1-bb607cf5ab69-release.apk)；[既有R27证书](https://github.com/gtt46461-star/starcore-public-build/releases/download/r29-CP06-R27-bb607cf5ab69/STARCORE-R29.1-bb607cf5ab69-release.apk)。二者不能交叉覆盖。真机长测与自然质量分别待验，不能把此检查点称为全部方案已完成。
<!-- /R29_CHECKPOINT06_POINTER -->

> R29 方案及发布说明见[历史提交](https://github.com/gtt46461-star/starcore-public-build/blob/96fb4355748a2f28e31927e1f9cb8cb61fac6547/CURRENT_FINAL_PLAN.md)。

## 历史工程档案 · 星核创研 R13 公有独立版

下列版本、功能、构建说明和验证结果对应 R13 历史交付。相应操作与证据按历史版本档案追溯；当前施工执行页首R34.4完整入口。

公有仓库的独立 Android 应用。包名 `com.starcore.research.r13`，显示名称“星核创研 R13”，版本 `R13-5.4.3.03-2026.10.24`，versionCode `577251062`。使用独立固定签名，可与私有原版 `com.ethk3.novaonepro` 及旧公有 SU1 同时安装；数据分别保存在各自应用目录。

本次 5.4.3.03 修复进程退出后遗留心跳状态和恢复锁阻止服务重新启动的问题，可直接更新既有 R13 并保留其数据。[启动修复与验收说明](construction/r13/startup-fix-54303.md)。

## 本轮来源与升级

- 私有成功发布的 5.4.3.00 源码：`f29ab95633b966e3a27906f99abba404d134f479`。
- 私有最新产品分支 `ccr-18baf6f2-no1yow`：`aae63bc692a1ca602fe4db7aacf87958d5f3fbd7`，源码版本已到 5.4.3.01。
- 保留公有 SU1 升级基线 `0f1fb606a2e49f5065ff46c02c46917216eea02e`，补齐最新图表、研究可视化和训练相关源码，再接入用户提供的 R13 35项施工方案及10个补丁。
- 对私有最新 `app/src` 的1063个文件逐项核对，零缺失。相同文件保持原字节；合并文件保留 SU1/R13 接线和公有独立身份。

[源码核对清单](construction/r13/source-reconciliation.json) · [施工说明与修复记录](construction/r13/README.md)。根目录 `SOURCE_COPY_MANIFEST.json` 记录的是此前 C024 首次导入，不能代替本轮最新核对清单。

## 已接入的功能

走势图表入口及14类图表；六类在线模型与持续训练；策略进化、频率分层、联盟主链选择；开奖前冻结和开奖后结算；证书与共享检验预算；存储统计、报告维护和研究控制页面。

图表读取已提交数据，缺少样本时说明原因。REAL 授权默认关闭，有效证书、当期冻结和唯一主链校验仍逐期生效。编译、模拟与自动测试不构成真实预测有效性或未来收益证明。

## 构建与验证

当前构建流程为 `.github/workflows/r13.yml`。在 Actions 的 **R13 restored latest APK** 中选择 `construction/su1-20261022` 分支，使用经认证加密的固定 R13 签名包及该分支的配置传输密钥缓存；不使用私有原版签名。

工具链：JDK17、Android SDK36、Build Tools36.0.0、NDK28.2.13676358、CMake3.22.1、Python3与NumPy2.3.5。

本地构建需要配置 Android SDK 路径，并从私有签名备份设置 `R13_SIGNING_P12` 与 `R13_SIGNING_PASSWORD`；有效接口配置通过本地环境变量 `DUOQU_API_KEY` 提供，凭据不得提交到源码。

```sh
python3 scripts/prepare_strategy_su1_identity.py
python3 scripts/test_r13_production_ddl.py
python3 scripts/verify_strategy_su1.py
./gradlew --no-daemon :app:verifyCanonicalPlanBuildCP3 :app:assembleDebug :app:assembleDebugAndroidTest
```

自动检查覆盖生产 Java/Python/SQLite、Android单测与lint、APK签名和包名、模拟器安装、真实接口请求及图表页面。本轮72项单测、21组生产主机检查、26项Android模拟器检查（Android 10、双核2 GB、测试类分别运行）及lint通过；另在 Android 10、15、16 上分别验证默认启用服务时的冷启动和强制停止后重启，每阶段检查新进程初始化及持续60秒的心跳。[构建与运行记录](https://github.com/gtt46461-star/starcore-public-build/actions/runs/40080151500)。[Android 10 分组测试](https://github.com/gtt46461-star/starcore-public-build/actions/runs/40082044526)。单核2 GB模拟器的高强度计算测试仍有系统低内存终止记录，详见启动修复说明；该限制不计为测试通过。最新交付记录见 [delivery.json](construction/r13/delivery.json)；用户真实设备持续运行和自然前推仍须单独验证。

私有 Git 历史、私钥和明文凭据未迁入本仓库。


</details>
