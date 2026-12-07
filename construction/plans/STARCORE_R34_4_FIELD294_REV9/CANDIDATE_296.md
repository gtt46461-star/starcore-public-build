# 296 候选版实测原件与验收边界

应用版本 577311296 的构建、签名、Android 系统文件保存和 23 个跨批回归方法都有可核验原件。同一个候选 APK 在 Android 14 受控环境出现过一次明确的后台业务失败。退到桌面后，服务收到了目标期的开奖，库中没有该期的开奖前冻结记录，结算任务以缺预测状态终结。主工作流因此跳过发布。当前可供返修使用的是候选版工程证据。294 现场样本的诊断以及 296 工程样本的诊断须分别保留来源。

## 两个工作流逐步核对

| 运行（均为 attempt 1） | 调度仓提交 | 结果与第一处失败 |
|---|---|---|
| 主运行 47619764818，build-and-test 作业 145987964955 | `658cb432abd69ccddfaa44554d664dad83adaede` | 步骤 11 构建和签名验证成功，12 保存签名包成功。第一个失败是步骤 15 `Open the archive layout on 294, cover install, generate and save the report on Android 14`。同一步里有导出和后台闭环两类检查，失败断言见下文。16 封存已保存的系统报告成功，17 打包已验候选跳过，18 上传设备证据成功，19 上传已验候选跳过，publish 作业 145992362951 跳过。 |
| 跨批运行 47619816632，作业 145988130845 | `5d76b828300aba2b92b03dd3007bc51aecd56f74` | 运行成功。步骤 12 等待主运行的签名产物，13 下载，16 执行跨批方法，17 归集结果，18 上传回归证据。 |

调度仓均为 `gtt46461-star/starcore-public-build`，分支均为 `construction/r27-20261028`。两个调度提交的 `.github/field-296.json` 均绑定应用源码 `3d1743718be7905fd700856f6a336e26afe9f7c9`；两个调度 SHA 与应用源码 SHA 分别锁定取证对象。主运行上传了签名候选和设备证据，未上传 `field-296-tested-candidate`。跨批记录只引用同一签名候选。此次查阅的公开发行列表中最高可见现场版为 577311294，tag 为 `field-startup-577311294-8999f58fab1e`。未取得 296 用户设备的现场报告原件。

[主运行逐步结果](https://github.com/gtt46461-star/starcore-public-build/actions/runs/47619764818/job/145987964955) · [主运行产物元数据](https://api.github.com/repos/gtt46461-star/starcore-public-build/actions/runs/47619764818/artifacts) · [跨批逐步结果](https://github.com/gtt46461-star/starcore-public-build/actions/runs/47619816632/job/145988130845) · [跨批产物元数据](https://api.github.com/repos/gtt46461-star/starcore-public-build/actions/runs/47619816632/artifacts) · [公开发行列表](https://github.com/gtt46461-star/starcore-public-build/releases)

## 受控后台哪一步失效

`normalServiceFreezesAndSettlesWhileActivityIsStopped.log` 记录的原断言为 `Actual background owner closed the controlled issue: expected COMPLETED, got NO_PREDRAW_CANONICAL_TERMINAL`，该方法执行 1 次、失败 1 次。测试源码 `app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java` 第 253 行从 Android 受控 provider 和 240 行初始历史进入，点击应用启动按钮，再通过系统 HOME 将 Activity 切入后台。以下数值来自归档的仪器输出与服务观察记录，本次在工作站重新读取原件。

| 同一次仪器见证 | 原值 | 能够确定的业务事实 |
|---|---|---|
| 页面与服务 | `activityStopped=true, serviceState=RUNNING` | 活动已停止，服务仍报告运行。 |
| 目标期 SQLite 读取 | `drawRows=1, frozenRows=0` | 该期只查到一行开奖，没有查到该期的开奖前冻结行。 |
| 任务与工作轮 | `taskState=NO_PREDRAW_CANONICAL_TERMINAL, DRAW_INGEST_RETURNED=106, writerCodes=[], roundFailures=[]` | 结算已进缺预测终态。收数轮数、无异常摘要和服务心跳，均不能证明成功冻结。 |
| `continuity.json` | `tlsRequests=116, tlsErrors=0`；受控源回应尾号 0424/0425/0426 各为 37/59/20 次 | 受控网络确实服务过三期。最后成功接收的期号为 `202612060426`，是传输观测字段。 |

这一次失败已证实普通运行路径存在从收数到开奖前冻结的缺口。现存原件没有逐次记录 request 的有效期、prepared、全部前置条件及 canonical 写入拒因；据此不能判定是 12/24 窗口、唤醒、锁等待还是其他分支单独导致。修复时在 W03 捕获同一目标期的有效期、请求与准备输入、唤醒及排队时点、冻结决策、写入及读回，在 W04 对账同一期 draw/freeze 与结算终态。保留普通服务入口、Activity 停止、原 provider 节奏及原断言复测。通过门槛为开奖前已提交可读且身份匹配的冻结，随后权威开奖入库且结算恰好一次。故意延迟到开奖之后的互补用例应继续关闭为缺预测，严禁回填。复测同时运行本节失败用例和下节 23 个原回归方法，保存新旧两个 APK 的 SHA、原始日志及逐期证据。

## 哪些功能有成功回执

- `export.json` 回执为 `VERIFIED_ANDROID_SAF_ZIP`。Android 系统保存读回的 ZIP 共 3,627,564 字节，43 个成员，12 章、44 项指标、96 项检查，`incompleteChecks=[]`，19 种矩阵；报告准备 104.427 秒，计入系统保存 116.079 秒。导出档 SHA-256 为 `b358ef0b797a3f4cbdfa7562bb811a9b44814ec45c1968a5884fefa02ca0d30f`。流程暂存名 `field295.zip`，运行身份、包版本及签名以构建回执和实际 APK 为准。96 项是工程样本的执行记录，不能从空缺清单推导所有业务值合格。
- `field-fixture.json` 标注业务行范围为 `engineering sentinel only`，`export.json` 标注 `ARCHIVED_LAYOUT_SYNTHETIC_FREE_PAGES`、数据库 6,241,619,968 字节、`COMPACT_DIAGNOSTIC`、`rawEvidenceIncluded=false`。主运行保留了 `field-report.cms` 密封报告。这里读到的是原始导出回执和密封文件，未解密报告正文。该规模和耗时用于工程对照；用户手机数据及自然期质量仍需现场取证。
- `cross-batch.json` 的 B01–B11 共 23 个方法分别有独立摘要和 `OK (1 test)` 原始日志，APK SHA 与主运行一致。B04 覆盖 `currentPreservesOriginalAndSettlesOnce`、`heartbeatWithoutBusinessRecordsDoesNotShowProgress`、`actualDrawBeforeFreezeLeavesNoCanonicalReceipt`。跨批方法集合没有上节的退后台用例，两组结果可以同时成立。
- `CI_BUILD_RECEIPT.json` 记录构建退出码 0，设备验收与自然质量均标注 `NOT_INFERRED`。`badging.txt` 标识包 `com.starcore.research.r13`、versionCode 577311296，`apksigner.txt` 记录 v1/v2 验签通过，证书 SHA-256 为 `d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7`。实际提取 APK 为 30,090,687 字节，重算 SHA-256 为 `e2afdd0be34339754710773533933dc08bde7db537c012748b45ab7e5e138a47`。本次复核重算的是文件摘要，签名结果来自 CI 保存的原始验签记录。

## 原件与独立复核

| GitHub artifact 名 | 官方 ID | ZIP 字节 | API digest（SHA-256） |
|---|---:|---:|---|
| field-296-signed | 15974799928 | 17,786,105 | `1ae6d757e00630ee747ff00576a7294506f4cdd1c8c879b0a12c5bd3a2e85bae` |
| field-296-device-evidence | 15974544759 | 3,651,092 | `cc8663ff160e8ec8cf76a8a846d775f1f6e4d0241d309151c6cd5790e04a64ad` |
| field-296-regression | 15976077851 | 54,442 | `64ed72f3ac030452020135269a9989df08f405ddb8fda4cfa777088c0002f5d6` |

三份 ZIP 均已取得，直接比对 GitHub Actions API 的大小、SHA-256，逐 ZIP 校验条目 CRC，随后重算原 APK 和每个跨批用例日志的 SHA-256。可用 GitHub Actions 页面取得同名 ZIP，也可经 nightly.link 的公开缓存按运行号及严格同名产物取回；无论取自哪一处均以表中官方摘要为准。官方元数据标注归档到期日为 2027-03-06 UTC。

在任意已取回三份原件的目录运行下列命令，将脚本路径替换为本施工包的实际位置。前三项路径依次为签名包归档、主运行设备证据、跨批回归归档。输入不匹配会非零退出。工作流中各步骤的结论请另按上述运行链接核对。

```bash
python3 tools/reopen_candidate_296.py field-296-signed.zip field-296-device-evidence.zip field-296-regression.zip
```
