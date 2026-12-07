# 296 首次后台漏冻结的目标期、可排除原因与复验设计

296 工程失败可以定位到 **202612060425**。这一期的前驱 0424 已在启动前写入库，普通服务遇到的是重复的同期开奖。原始日志证实 0425 开奖已入库，事前冻结数为 0，任务关闭为 `NO_PREDRAW_CANONICAL_TERMINAL`。本次实跑原夹具、历史查询和 296 的 Java 计算组件后，已排除“给足夹具原来的 240 行也必然卡在周期模块”。仍缺 0425 请求提交、分析领取、输入绑定与 canonical 提交的分段原件，无法从该次 CI 判定最先失败的内部环节。

## 怎样锁定为 0425

证据源为候选 APK `e2afdd0be34339754710773533933dc08bde7db537c012748b45ab7e5e138a47`、应用源码 `3d1743718be7905fd700856f6a336e26afe9f7c9`、主运行 47619764818 的设备证据归档 `cc8663ff160e8ec8cf76a8a846d775f1f6e4d0241d309151c6cd5790e04a64ad`。取证脚本先核对归档摘要、CRC 和指定源码 Git 对象，再重开 `normalServiceFreezesAndSettlesWhileActivityIsStopped.log` 与 `continuity.json`。所有简写期号均属于 20261206。

1. `tools/r344/b04_realtime_cases.py:177–216` 接受 Android 注册的 `base, opened`。服务端用主机当前毫秒相对 opened 划分一分钟槽，槽 0、1、2、3、4 及其后返回的前驱偏移分别为 0、1、2、2、4。原记录的回应只有 0424（37 次）、0425（59 次）、0426（20 次）。在可响应偏移集合 {0,1,2,4} 中能容纳这三个连续期号的 base 唯一为 0424。第一个目标 base+1 为 0425，第二个为 0426。
2. `app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java:334–405` 按这两期顺序等待 `COMPLETED`。第一期成功才发首条 `r344ActivityVisibility`。原日志只有失败诊断、没有这条成功见证且断言栈直指第 390 行。因此在第一期即中断，第 2 期专用的 2,500 毫秒 projection 阻塞和第 3 期缺口测试均未执行。最后收到 0426 表示 provider 已推进，不能据此把失败目标写成 0426。
3. 同一方法第 299–318 行先建立 `opened`，添加 240 条、每期相邻一分钟的干净原行，要求 `saveDraws` 确实写入 240 并通过 DataGuard。其后才注册 provider、启动 Activity、点击启动并按 HOME。首个提供的 0424 和数据库最后一行的期号、openTime、十个号码一致。第一次对 0424 进行活动业务调度时，应观察 **同一期重读/重启对账** 路径。记录还应覆盖首次联网前由服务启动或看门狗先行投递同目标的可能性。
4. `tools/r344/vivo294_report_device.py:74–82,128–168` 每次仪器方法使用唯一的 `R344-field-<uuid>` 沙箱。导出流程和随后执行的后台用例分别使用原覆盖库与隔离沙箱。`Field173NativeEvidence.java:85–90` 检查数据目录。不能把导出工程库的 6.24 GB 或现场设备的 13/14 行套入此用例。
5. 该日志的 `activityStopped=true` 取自“曾经收到 stopped 回调”，起始观察前另断言页面不在前台。失败分支未输出失败时焦点或期间是否重开；持久可见性见证只在成功分支产生。116 次 TLS、0 次 TLS 错误及 106 次 `DRAW_INGEST_RETURNED` 是跨期统计，不能代替特定请求的写库回执，也不等于可用秒数。

## 已执行的有界复现

在原代码工作树独立运行 `tools/test_runtime_causal.py`。本机原 Python provider 实际创建临时证书，以 TLS 传输原 HTTP JSON。仅将 adb reverse 映射为本机回环，并确定性驱动 provider 取时，选用已知 0424 分钟内的一个示例毫秒。接着用内存 SQLite 运行 296 `DbStore.getDrawsBeforeIssue:2849–2883` 的过滤、排序及 240 上限，反序得到与生产相同的升序投影。未使用 296 设备原数据库，没有把示例毫秒充作原 CI 时间。

| 实际输入 | 读回 |
|---|---|
| 相对 opened 为 0、59,999、60,000、119,999、120,000、179,999、180,000、239,999、240,000 毫秒 | 0424、0424、0425、0425、0426、0426、0426、0426、0428。各期 openTime = opened + 偏移 × 60,000。|
| 按原号码公式构建 240 行，对目标 0425 读 `dirty=0 AND issue<?` | 0185 至 0424 连续 240 行。最后一行与 TLS 实际返回首期的时间、十号码及期号均相同。|

另外运行从 296 生产源码编译的 Java 类。调用原 `TargetIssueResolver`、`V51RuntimeInputR36.freeze`、当前与前一期的真实特征引擎、`RollingWindowCache` 校验、完整特征图与 replayHash、轨迹及五个 B05 组件。以 `System.nanoTime` 适配主机上缺失的 Android 单调时钟，构造同一示例 source clock 和有效请求身份，分别取 13、23、24、240 行。这里验证确定性输入、特征和 B05，不包含设备租约、SQLite 并发、推断后半段或 canonical 提交。

| 行数 | 输入冻结、PIT 特征、滚窗、特征图与轨迹 | 窗口、趋势、断裂、漂移 | 周期 |
|---:|---|---|---|
| 13 | 通过 | 全部通过 | `HISTORY_LT_24` |
| 23 | 通过 | 全部通过 | `HISTORY_LT_24` |
| 24 | 通过 | 全部通过 | 通过 |
| 240 | 通过 | 全部通过 | 通过 |

这组结果支持修订 8 对 12/24 不一致的返修，也表明它能否解释 296 仍取决于失败时实际绑定了什么输入。已有证据只证明夹具预置的数据和其中一种正确取数结果充足。查不到原 request 及 envelope，不能直接声称 240 行已经进入当次 Android 算法，也不能把 240 行通过 B05 当作整个端到端流程已跑通。

## 原生产路径及测量切点

以下 Java 路径相对于 `app/src/main/java/com/ethk3/novaonepro/`。

| 次序 | 生产代码 | 需要从同一期获取的判别证据 |
|---|---|---|
| 1　开奖可见与对账 | `AutoFetchService:3237–3284,3367–3428`，`DataGuard.isNewDraw:936–949` | 同一已保存期 `isNew=false`，走 `postAnalysisForLatest`。新开奖走 `postAnalysisForIssue`。用上次 DB head、原期 hash、此次 provider 期、读回时间、调用线程和服务代次确认分支。记下 0424 对 0425 的最早启动/回调/看门狗尝试；0425 新提交通常启动对 **0426** 的请求。 |
| 2　请求与时间 | `AutoFetchService.postAnalysisForLatest:3867–3906`、`BusinessReconcilerR36.reconcile:10–54`、`AnalysisRequestStoreR36.fixedDeadlineF01:481–488` | base 必须仍是最新已提交 head，target 必须恰好是 next。授权截止为该 base 的权威 openTime + 60,000。分别记录请求已存在、写成功、竞争延后、截止已过或 base 已变。保存真实 requestHash/generation 以及 Android wall/mono 和 boot。 |
| 3　队列、领取与输入 | `AutoFetchService.submitAnalysisRequestR36:4178–4257,runAnalysisRequestR36:4260–4397`、`AnalysisRequestStoreR36.claimDetailed:491` | 获取租约与 Handler 接纳/执行必须各有证据；计入排队、等待写者和运行时长。若重开或创建 `r341_analysis_input`，读回 target/base/request/hash/实际连续行数；记录运行时是否确实到了 B05 以及分别哪一项被拒绝。 |
| 4　准备、落库及结算 | `V51RuntimeOrchestrator`、`PreparedCanonicalStoreR335`、`CanonicalObservationWriterR36`、`OosAfterDrawWriterR36` | 区分 PIT 输入已冻结、准备产物已产出、canonical 已提交、结算读取到同一预测。按定代/定期重开原文件及 `v57_shadow_observation_r35`。开奖先到且无预冻结时，缺预测终态应保留；不得反写开奖前成功。 |

## 一次可判别的 Android 对照实验

在同一 API 34 配置以原普通服务、相同 APK 业务逻辑和原 provider 脚本运行；保留原失败用例不变作为回归。增设一组配对用例，将“首个 0424 是重读还是首次入库”作为唯一**设计上改变**的输入。A 按原法预置至 0424；B 预置至 0423，第一份原始 HTTP 0424 由正常 owner 写入。A/B 各用新隔离库，按同一规则准备 schema，使用相同相对时序、号码、网络、线程与前后台操作。两边在 0424 首次网络读回后，同一目标可见的 240 行、号码、时间相对关系都须匹配。相同期号请在可控制 wall/mono 的同一模拟器快照重复，保持时钟正常单调；按 wall 差重算设备与 provider 实际先后顺序。不得延长生产截止、人工构造 canonical、关闭校验或给被测服务增加旁路入口。

- 利用独立测试观察者从投递前开始捕获上表四处回执，在每个未执行/拒绝分支也落明确代码。对 host 注册及每个响应记录 host wall/mono、时隙及响应序号，对 App 同时记录请求前后 wall/mono 和“首次获知目标实际开奖”的时刻，保存 Activity stopped/reopened 与 focus。原 provider 用 host 时钟驱动，仅在注册时检查 `abs(host-now − device-opened) < 10,000ms`。此条件没有给出两端时钟偏差、UI 启动耗时或首个业务可用时长。
- 测试观察者在两组中重开实际 `v57_analysis_request_r36`、attempt、`r341_analysis_input`、prepared、canonical、权威 draw、结算任务与 OOS 标签，并按 target 与 generation 持久保存。失败时立即封存；遇到合法缺预测终态即可抓快照，同时保留原仪器用例的 150 秒等待断言做兼容。记录观察者丢失计数与重开校验结果，避免拿采集故障冒充业务断点。独立观察采用有界缓冲和异步读取，不阻塞抓取/预测写入。
- 先检查 0424 有无在页面停止后、生产截止前被接纳、直到首次看见 0425 的剩余时间。服务在固定截止前没有机会时，记下最先越界的动作及耗时，单列夹具开跑/时钟错位、Android 调度或落库耗时。若页面隐藏前已经合法冻结，作为前台先行样本另列，不能算通过本条后台见证。
- 核对两组在首次 0424 读回之前的存量 owner 和队列。B 可能已为尚未出现的 0424 发起请求；A 可能在第一次 HTTP 之前已为 0425 请求。保留这些真实差异，分别记下实际投入的 owner 和其占用，禁止仅凭 A 失败、B 成功认定重复分支有错。只有可用窗口与前置状态同等、B 成功且 A 的原路径在同一切点有确切丢失/拒因时，才分派到该分支。首个请求已提交则继续按未领取、短输入、具体模块拒绝、超时、prepared 不可复用、canonical 被拒、结算未读到原件逐项判定。无首个分叉见证则结果为“原因未判定”，不能签收因果闭环。
- 最终要求 A/B 的 0425 均在首次真实揭晓前产生可重开的 canonical，原后台用例的 0425/0426 各恰好结算一次。原第二期 2,500 毫秒延时和 0427 缺失、0428 跳期各自完成独立断言。故意把调度推过截止作为负向边界，须保留无冻结/缺预测；不可用零样本、删除原断言、取消保护或把历史补算写成当期成功来通过。

## 重跑本次主机核验

第一个命令运行原 artifact、provider 和 SQL 对照。第二个命令另行执行生产 Java 组件，需要从上述源码编译的 app class 目录及 Android SDK platform jar，JDK 应提供 jdk.compiler。将示例路径换为本机实际位置。

```bash
python3 tools/test_runtime_causal.py /path/to/app-checkout /path/to/field-296-device-evidence.zip
python3 tools/test_runtime_causal.py /path/to/app-checkout /path/to/field-296-device-evidence.zip --java-classpath "/path/to/app-classes:/path/to/android.jar"
```
