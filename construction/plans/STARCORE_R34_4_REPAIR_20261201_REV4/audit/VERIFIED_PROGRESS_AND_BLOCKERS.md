# R34.4 已核实进度与阻塞审计

> 审计对象：`gtt46461-star/starcore-public-build`；最后状态刷新：2026-12-01 08:16:44 UTC／北京时间 16:16:44；两条 222 run 均仍为 attempt 1、completed/failure。详见配套 `verified_progress.json`。此文是只读核查结果，不构成新批次签收，不替代原件验收；审计没有修改应用、触发构建或发布。用户的新 220 检测报告已经收到，并已按同源身份核验。

## 1. 目前能够签收的范围

| 范围 | 已核事实 | 签收结论 |
|---|---|---|
| R34.4 B00，R344-001、002 | 220 原签名 APK 已正式发布；交付回执限定 `SIGNED_ENGINEERING_ORIGINALS_ONLY`，有同源构建、覆盖安装及报告读回原件 | 保留 B00 的工程签收。它不是整套 46 卡完成，也不是自然收益证明 |
| R34.4 B01，R344-003～008 | 221、222 均已生成原签名候选 APK；若干专项复核通过；最新 222 完整交付门仍失败 | 仍是当前施工批次；6 卡尚不能整体签收，不得启动下一批施工 |
| R34.4 B02～B11，其余 38 卡 | 当前 `tools/r344/build_identity.py:case_originals()` 只有 B00、B01 分支；B02～B11 会抛出 `FIELD211_CURRENT_BATCH_CASE_RUNNER_REQUIRED`；catalog 登记为 `PENDING_IMPLEMENTATION` | 不能把散落分支或测试成功算成这 10 批已交付。各批真实 runner、正反例和对应代码必须同行落地 |
| 用户实际安装 220 的新报告 | APK/source/签名与正式 220 一致；96 检查中 95 执行、1 读取失败；44 指标仍有证据不足和阻塞 | 已有用户设备后验材料，需继续复核报告中的未闭合项；不冒充 222 的报告，也不把 95 执行写成 95 通过 |

冻结原计划的 46 张问题卡应全部保留。当前审计能证明的完整工程批次只有 B00；B01 的成功子项保留其各自来源和范围，不从局部成功外推整批完成。

## 2. 源码、APK 与批次身份

### B00 已发布基线 220

- 发布：[STARCORE R34.4 B00 · 577311220](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B01-fca1560f9419)，发布时间 `2026-12-01T04:44:48Z`（北京时间 12:44:48）。
- 应用源码：`fca1560f941925e306a2a621e71edab0c353e1ea`；Git tree：`7023323a476ec239b9d12195fe5bae7c73423521`。
- APK：`STARCORE-R342-577311220-fca1560f9419-release.apk`；29,940,896 字节；SHA256 `eae8de644abf813991ae46bd84a30ac963a98cdb8dc44207e344c295c7206fc9`。
- 首个构建 [46573828511](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46573828511) 的候选构建与 Android 验收通过，发布 job 失败；后续独立发布 [46577527979](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46577527979) 成功。不能仅凭前一个 run 总状态否定已发布事实。
- 固定包名 `com.starcore.research.r13`；原签名证书 SHA256 `d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7`；数据库 `binance_k3_nova_one_pro_v57.db`，基线 `userVersion=36`。禁止通过换包、换签名、清库或卸载绕过覆盖升级。

### B01 最新候选 222

- 应用分支 `construction/r344-repair-20261128`；源码 `0913044f00ad8696862f0e2a0cbe3caa1529b29e`；Git tree `36203e71af6bcf585b9e090cb4323d838a399bc5`；`versionCode=577311222`；`versionName=R34.2-B02-2026-12-01-577311222`。
- 调度分支 `construction/r27-20261028`；调度提交 `22e3d35e2a986d9c9e21efdf77c8a9ae36ae010b`。Actions 显示的 head 是调度提交，应用源码由请求文件另行锁定，二者不能混同。
- [field211_plan_binding.json](https://github.com/gtt46461-star/starcore-public-build/blob/0913044f00ad8696862f0e2a0cbe3caa1529b29e/release/field211_plan_binding.json) 明确 `repairBatch=B01`、`transportStage=B02`。旧 R34.2 运输编号比 R34.4 施工编号加一，工作流有对应断言；旧文件名中的 B02 不能被记作 R34.4 B02 已完成。
- 绑定原计划提交 `c7fd5e8d08e3d8cc361a6b4d6c8fd978fb8fe93f`，manifest SHA256 `26988ad3e5539b6464f9cf771bb1d46622ecd4e6975ee1a28d51a625e5bc45f2`。`CURRENT_FINAL_PLAN.md` 仍有 R34.3 旧入口、release proofBoundary 仍有 R33.5 文案；这是入口与标签残留，应修正映射，但不能据此断言实际绑定用了旧方案或跳批。

## 3. 最新 222 两条流水线：最终失败原因

| Run / job | 最终结果 | 已通过内容 | 真实失败点与归类 |
|---|---|---|---|
| [Build APK 46597616233](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46597616233)，`r342-candidate-build` / `142470562828` | attempt 1，`completed/failure`，最后更新 `2026-12-01T07:40:07Z` | step 13 同一干净源码编译原签名 APK；step 14 校验并保留签名原件 | step 18 `Verify cover upgrade, Android cases, and report exports on the same APK`：`ValueError: B01_REPORT_CHECK_IDENTITIES`。属于验收脚本的检查 ID 合同错误；封包与发布跳过 |
| [R27 46597616247](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46597616247)，`build` / `142470563336` | attempt 1，`completed/failure`，最后更新 `2026-12-01T07:38:13Z` | Repository verifiers、JUnit、HOST 检查通过 | step 15 `Assemble debug + release (and lint, as the canonical plan build)`：`gradle-wrapper.properties:3` 的 Gradle 8.14.6→8.14.8 更新提示被 `AndroidGradlePluginVersion` lint 判为 error；emulator 跳过。属于工具链/维护策略门，不能解释为产品算法失败 |

两个 run 均始于 `2026-12-01T07:20:59Z`（北京时间 15:20:59）。本次查询区分 run ID 和 attempt；没有把同 SHA 的旧尝试当成新成功。222 的构建原件存在，不代表最终工程验收或正式发布完成。

### B01 执行工具缺陷卡：冻结 96 ID 被误写成连续编号

222 日志调用链为 `ci_candidate_tests.py:main → cover_install → signed_reports → capture → read_semantics`。报告已经导出，随后 [b01_report_cases.py](https://github.com/gtt46461-star/starcore-public-build/blob/0913044f00ad8696862f0e2a0cbe3caa1529b29e/tools/r344/b01_report_cases.py) 第 40 行执行：

```python
require(set(checks) == {f'RSEC-{i:03d}' for i in range(1, 97)},
        'B01_REPORT_CHECK_IDENTITIES')
```

这个预期与冻结合同不符。冻结 `coverage/CHECK_RESPONSIBILITY.json` 是 96 行列表；每行 `check_id`，集合是 `001～007、009～044、048、052～079、301～324`，均带 `RSEC-` 前缀。该文件 SHA256 为 `e2e3cdafdf3adc9194f156912234628402f796c8c49bc52ced21c86682d4331e`。真实集合正好 96 个，不是 001～096。

三方实核：新 220 报告的 `checks` 集合 = 冻结合同集合 = 222 源码 [ReportCheckRegistryCP12.java](https://github.com/gtt46461-star/starcore-public-build/blob/0913044f00ad8696862f0e2a0cbe3caa1529b29e/app/src/main/java/com/ethk3/novaonepro/ReportCheckRegistryCP12.java) 的集合。注册表文件在 220→222 完全未变，SHA256 `6acbee129f52d63b5dab05875e72f5b5ea1adec1283ec26e7099903cccdbe429`。错误脚本排除了全部 301～324，并凭空要求另 24 个未注册 ID，所以这是确定性的验收工具误报。不得修改应用原检查枚举来凑测试。

修复应归入当前 B01 的执行工具工作，具体要求：

1. 从已通过 `build_identity.verify_plan()` 验封的 `STARCORE_FIELD211_PLAN_ROOT/coverage/CHECK_RESPONSIBILITY.json` 取 `check_id`，核对 schema、96 行、唯一 96 个有效 ID；不得从待验报告反推预期。
2. 按冻结集合做精确相等比较，失败日志分别列 missing/extra；保留对读取状态、证据语义、同源身份与重复键的检查，不能退化为只检查数量。
3. 正例采用冻结 96 ID，以及真实 220 报告的身份集合（只能用作工具回归样本，不能算新 APK 签收）；覆盖合法 301～324。反例覆盖缺一项、多一项、用另一个 ID 替换但总数仍为 96、重复键、冻结合同损坏/错版本。
4. 若 JSON 解析会默默覆盖重复键，应在读取阶段拒绝重复键；重复检查须作用于原始 JSON，不能在已变成 dict 后声称完成。
5. 工具修复会改变源码/runner digest；按正常版本事务生成新候选，再完整重跑 B01 的同源原签名 APK 验收。不得给旧 221/222 原件换标签冒签新源码。

R27 lint 应用受控工具链维护处理：确认工程批准的 Gradle/AGP/JDK 组合后升级或采用明确、范围最小的版本更新提示策略；保留真实 lint 缺陷门，不用整段关闭 lint 或泛化修改 baseline 绕过。

## 4. 先前失败的分层与可复用证据

| 事项 | 失败／修复实证 | 通过后的证据范围 | 本次如何使用 |
|---|---|---|---|
| 221 报告入口 UI driver | [46578461523](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46578461523) 的 `REPORT_ENTRY_NOT_FOUND`；后续修正暂停后观察原报告界面的 driver，进入 222 集成 | 221 已构建并输出报告，定位失败不是编译失败；222 已越过到报告语义核验 | 保留诊断与修复，不能把 221 失败整批判为完成 |
| 五个 READY 作业清理 | [46585719448](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46585719448) `ImportError: BASELINE_CODE`，同名 build_identity 导入顺序错误；修复 `56eefb5847c17f03344e0f8549aa610f3cc6a70b` 后 [46586104610](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46586104610) 成功 | 下载并测试原 221 签名 APK，精确 source 574914c；窄范围清理证明 | 可保留原件作历史及回归依据；最终新候选重跑 |
| 中断/预算回执字段 | [46585412181](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46585412181) `KeyError: encryptedOriginalSha256`；修复 `cfaf9b6e69fa1c83c93131788ebd5a2b67ca77e0` 区分 budget 与 interrupted 的真实字段，后 [46585516760](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46585516760) 成功 | 回执读取工具修复，不是应用 schema 必须改名 | 保留工具修复，重绑定新候选 |
| 低空间暂停 | [46583205602](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46583205602) `R344_B01_LOW_SPACE_NOT_PAUSED`；测试只剩 225MiB，低于持久控制记录 256MiB 底线；`171987819876297525e1251a3d19176e442319f3` 改为约 267MiB | [46584332402](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46584332402) budget、low-space 均通过，精确 221 原签名 APK；证明该压力区间 | 不能外推所有磁盘耗尽场景；B02 新配额/回收断言仍待该批实现 |
| 快照保管 Android probe | [46584332402](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46584332402) 调用了不存在的 `app-source/tools/r34/test_legacy_r335.py`，checkout 路径却是 custody-source；修复 `250bc469e74e540c8d2996e49e5e6cc574fa556c` 后 [46584740732](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46584740732) 成功 | `c7a2a23a979be4ae55aff2c25a1ebf316fa25d53` 的 debug/instrumented 工程来源；不是当前 222 签名 APK | 测试与修复可复用，不能直接并入222精确APK签收 |
| 图表生命周期 | [46585842917](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46585842917) `ACTUAL_CHART_LIFECYCLE_FRAME_NOT_READY`；直接测试入口跳过 MainActivity 的真实 DB schema 初始化；测试修复 `83c7be3951ae562aa34e6cbc4b9c215588a1a601` 后 [46587023582](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46587023582) 成功 | 不同工程 debug 来源上的生命周期证明，不证明所有图表业务数据齐全 | 后续所属批次精确源码/APK重验，不作为提前签收 B08 |
| 报告生产进程退出后的接收端读回 | [46587425213](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46587425213) 成功，工作流 `d7e18ba782f2e07237791c5e9d62f32e43377413` | 明确取原 221 artifact，校验 source/hash/签名/version，生产进程退出后接收同一 ZIP/hash | 保留这一窄范围强证据；新源码候选仍须原签名重跑 |
| source-scope SQLite 与升级负例 | [46586242044](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46586242044) 成功 | host/source 验证；不是已经核对当前签名 APK 的用户手机长测 | 可保留测试与反例，当前集成验收重新运行 |

上述结论依据具体报错和修复后的实证，不能泛化成“所有问题只是测试误报”。产品侧未闭合仍包括新报告中的 RSEC-018 读取错误、44 指标证据缺口，以及原计划剩余工程卡；应由各批具体原件定位，不混入工具报错数。

220→221 有实际报告相关应用修改；221→222 的 7 个提交、14 个文件主要是 AndroidTest/验收脚本和版本身份修复，生产 Java 变化仅版本生成文件。这不能被记作 B02～B11 全部施工已落地。

## 5. 用户新 220 报告：确已收到，结论按来源隔离

原上传 ZIP 为 19,650,830 字节，SHA256 `adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf`；报告 job `33704fa64b1fe64462d81b6700f7b0e3b94e85d4265e9d80743efb6ccf53fe6b`。`source-manifest.json` 的 source、APK SHA、安装版本、签名证书与正式 220 完全一致，`verifiedInstallationR341.state=VERIFIED_INSTALLATION`。这份报告证明的是实际安装 220 的这个观测快照。

- `R31_SEMANTIC_RECEIPT.json`：注册分母 96，`EXECUTED=95`，`READ_ERROR=1`。唯一读取失败 `RSEC-018`：`completes_contract=false`、`health=UNKNOWN`。执行状态与业务结论必须分别展示，95 执行不等于 95 PASS。
- `R30_REPORT.json.metricResults` 实际 44 项：`INSUFFICIENT=35`；`RECORDED_UNVALIDATED=5`（M06/M22/M27/M31/Q07）；`BLOCKED=1`（M23）；`UNKNOWN_SOURCE_MISSING=1`（M32）；`NOT_DEPLOYED=1`（Q02）；`UNKNOWN_STALE_SYNTHETIC_SOURCE=1`（Q08）。不能因数组有44项就判44指标已通过。
- 报告自身 `naturalQuality=NOT_PROVEN`，`overallAcceptance=FAIL_RECORDED_METRICS`；`physicalDevice=NOT_RUN_OR_RECEIPT_UNAVAILABLE` 是报告内的专门验收回执状态，并不否定用户实际设备已导出此报告。
- `previousReportComparison.status=INCOMPARABLE_SOURCE_OR_DEFINITION_VERSION`，`independentPeriodsAdded=0`。不得把旧211/旧定义与新220混算改善数量、连续时段或新增自然样本。
- profile 为 `COMPLETE_DIAGNOSTIC_R68`，`rawEvidenceIncluded=false`。manifest 声明快照 5,414,551,552 字节和 SHA256 `522c74c37b9675b67dcfedbfe3d97020429452f0bb77237ff8f04e3a825c68dc`；声明不等于已取得整份原数据库。报告 `sourceTreeSha256` 也是64位报告字段，不得与40位 Git tree 混用。

方案必须记录这份新报告及其哈希，把可定位的新问题纳入对应原卡/子项；不再使用“没有用户新报告”的前提。它可支持当前缺口识别，不能替代尚未完成的 B01 新候选验收。

## 6. 施工交付与后验分离

1. 保留 B00 220 工程基线及完整原件。B01 是唯一当前活跃施工批次，先修上文确定性工具错误，再在相同最终源码和实际原签名 APK 上完成全部 B01 正反例、覆盖升级、报告导出与接收端读回、取消/续跑/预算/低空间和既有 READY 清理的本批责任。
2. B01 原计划已明确移交 B02 的新快照回收、作业级重复制控制、总盘配额、fault drain 子断言继续标 `PENDING_B02`，不得倒置成 B01 必须提前实现，也不得标 PASS。
3. 完成一批的工程验收、签名 APK 和完整交付回执之后才打开下一批。B02～B11 的真实 runner、原件语义校验器、正反例和应用代码须同批完成；不能登记名义 `REGISTERED` 后沿用 B01 原件冒签。
4. 施工方的工程门不要求持有用户手机。先交付可覆盖安装的原签名 APK；用户自行安装、运行、导出检测报告，再作同源后验复核。用户手机未到位不挡工程 APK 交付；收到报告后有问题仍须如实登记和修复。
5. 自然质量、未来样本、OOS、训练/挑战者/证书、收益不能由编译成功、夹具、模拟器、计数存在或报告成功代替。保留原 REAL 资格、唯一 DecisionGateEngine、唯一 SettlementEngine、固定 K3 与每期最多一个 REAL 的门。
6. 旧源码或旧 APK 的通过原件永远保留为可审计历史；变更源码、runner 或签名 APK 后，要求同源的当前批门必须重跑。固定原计划、检查/指标定义、可信历史原件及测试设计可以复用；不得复用旧 PASS 标签作为新身份验收。

## 7. batch_guard 只读复核

复核的是修订3的施工账本工具，不是应用产品验收。更新后的工具已补入当前源码 `tools/r342/release_delivery.py` 的独立子进程完整内容验证，清理 PYTHONPATH，比较实证回执；从 engineering-originals.zip 读取 case 原件；真实运行 aapt/apksigner；核源码 release/数据库/runtime 合同，并在完成后复核源码 clean 与 HEAD。该改动实质修正了仅凭标签和哈希接受原件的主要缺口。

仍须以最终封包版本进行运行性校验：本轮复核时 `EXECUTION_POLICY.json`/`MANIFEST.json` 尚在生成，未对未封包工具声称端到端通过。内容验证是只读重验完整交付目录，调用时必须有对应 source、完整 source ZIP/bundle、总交付ZIP和原件，以及同目录真实 SDK build-tools；只有 APK 与几份回执不足以通过。

后续应保持控制项的实际断言有可验证输出，不能只有人工 PASS+任意文件哈希；数据库 schema 的非倒退还应针对上一签收版本，而不只对 B00=36。若 schema 变更，必须绑定本批迁移/数据保全实证，禁止通过 schema 版本数字掩盖清库。以上为复核建议，不表示这些能力已实现或当前产品已失败。
