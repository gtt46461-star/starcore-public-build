# 位置 3 的三因子配方，从原编译器到下一期 K3

在应用提交 `3d1743718be7905fd700856f6a336e26afe9f7c9` 上，修订 8 的最小配方通过完整 AST3 解析、真实编译、数值训练、模型重新装载、冻结上下文重放及 1200 个动作的原评分审计。541 行是本例在开发切分中的最少历史。下一目标用第 542 个期号，夹具从未构造该期的开奖结果。数据库收到新配方、Android 后台自动领取、正式冻结写入与逐期结算仍须在施工后取证。这里使用带固定种子的合成排列，不能据此给出真实胜率。

## 复跑与识别同一对象

源树无需切换分支。命令从该提交导出应用目录的全部 1408 个 Java 源文件；需 Python 3.12、Git、JDK 21 和 Android API 36 平台。脚本不下载依赖。将下列三个路径换成本机位置。仅验编译和配方时可省略最后一个选项。

```sh
python3 tools/test_compiler_path.py \
  --source /path/to/starcore-public-build \
  --android-jar /path/to/android-sdk/platforms/android-36/android.jar \
  --runtime-device-evidence /path/to/field-296-device-evidence.zip
```

| 真实执行段 | 本次实际输入与结果 |
|---|---|
| 目录、构图与编译 | 从 `cp4_atom_registry.jsonl` 取位置 3 的 FREQUENCY(20,0)、FREQUENCY(120,0)、ENTROPY(20)，用原 `AtomSpecCP4.fromAssetLine` 重验；借用原工厂的 Builder、base、finishManifest 构造 n0、n1、n2。n3 为 n0 减 n1，n4 为 n3 乘 n2。按 [n3,n2,n4] 传入 LINEAR / SOFTMAX_LINEAR 后端，声明 `@MODEL`，维度 6。完整 `CandidateAstR952.parse`、`CandidateCompilerR952.compile` 检查了 manifest、原子集合、类型、内存与历史长度。 |
| 输入、协议、特征 | 541 期各含 1–10 的有效全排列。原 `DevelopmentInputCP9.write/read`、`TrainingCasCP12.open`、`PreparedProtocol` 派生完整开发协议与 seed。索引 0–119 热身，120–419 训练，420 隔离，421–540 验证。原 `HistoricalTrainingReceiptCP12.readFor` 走无绑定分支；`DevelopmentProductionCP12.dataAtoms`、`FeatureAtomHistoryR79`、`WorldFeatureComputationR974.rawTrainingRowCP11` 执行原图，420 行三项值和掩码逐一对独立计数、自然对数熵与乘积，容差严格小于 1e−11。 |
| 优化、封装、重放 | 训练300行，验证120行；归一化计数为300。在第315次数值操作处序列化并恢复 checkpoint。实际150次优化、15个 epoch。原 `ResearchTrainingHookRegistryR952.candidateBatchCP11` 构建 validationJson、receiptJson、带回执的模型；再次核对摘要并由原 Model.parse 重开。 |
| 赛前计算与动作 | 对未提供标签的 `202601010542`，冻结 120 行先前历史。真实 `FrozenGraphContextCP4.fromCaptured/fromRecipe` 与 `CandidateSandboxR952.execute` 独立运行两次，十个概率与三号掩码完全一致。独立复算三项特征的训练期 Z 分数及三个观测掩码。再调用 `FrozenCandidateAdapterR958.score(...,true)`，重算1200个动作、检查排序、扰动诊断和冻结前后模型字节。位置3选中 **2、5、10**，全局序号293；原审计的最大重算误差为0。其余九个位置打零分；该候选只代表位置3。 |
| 同场拒绝 | 把输入维度改成5，得 `AST3_FEATURE_DIMENSION`；少交一个原子，得 `UNKNOWN_ATOM`；去掉 AST3 冻结上下文，得 `AST3_CONTEXT_REQUIRED`；把原子来源期改为预测目标，得 `FROZEN_ATOM_PIT`；试图用已经学过该目标的模型回测为“赛前”得 `MODEL_TRAINED_AFTER_TARGET`。释放所有显式内存租约后用量为零。 |

固定夹具的 SHA-256 如下。代码还逐项断言特征、切分、150次优化和15个 epoch、动作一致、拒因与资源释放；更换真实设备的数据，必须依实际原件重算摘要。

| 对象 | 本次 SHA-256 |
|---|---|
| AST3 | `d969c2747c48886117f61f0f86298f33c217ba4cc5dadcc3b5630ee160bc5a68` |
| FeatureManifest | `fb05289b5deb4b3620efbcaa564ea81a972474f53a52a6badfe8ee56d7e03a1d` |
| Program | `338427ca7946582aa731299c853ef07c8766417f62be21126737a5765596ba3c` |
| SCDEV1 输入 | `de4c0522982e4d6d12b131e029679c208347fb4ae15303e383a7d71fea77fac6` |
| 开发协议 | `27c31a72fce1f6cd87612c6b547b7aeb394920ccc54ad27ff6322987ffd9ca79` |
| 开发训练回执 | `8e89008b1ec87700db0abf325ed9c1ae893777904e6e103d0d24c2f200899df2` |
| 模型、含训练回执 | `2fd78bc124d384c5abf084d9aa5c2647098c85e7bb9174427d6b9a5956519dca` |
| 验证预测有序序列 | `cf79fbc2cab184bffd996fc90f8a3e9e68c04b0d3148bd103502592b9f350a2f` |
| 1200动作排序 | `3b50e415607f6d3fd9bb56227fe056153f9efb2afc89496f31a0faefb49e66f6` |
| 1200动作分值 | `b214af69de024b1170db32843f05c27605ec18f0f605e8082478bfe605109ee0` |

## 注册、真实生产冻结与连续运行仍缺哪些施工

路径前缀为 `app/src/main/java/com/ethk3/novaonepro/`。现成代码能执行上述数学结构。首先要修的是普通后台从研究结果生成任意已支持图、把图交给原写者，再在后续每期找到同一候选和模型的路径。操作符或模型 ABI 中尚无实现的新数学机制，要另加带版本的输入语义、编译类型、计算核、缺失处理、资源界限、训练及预测一致性测试。

| 原断点 | 施工修改和必须取得的回执 |
|---|---|
| `r952/ModernFamilyFactoryCP12.java:10、20、34–43、311–325` 定义40种单枚举 variant、四档窗口和指定 seed 选择。宿主通过反射调用私有 Builder 只证明图可构造；正常服务没有“输入任意已支持配方图”的这个通用入口。旧编号与源哈希触发器会拦截重用的 family/variant。 | A20–A23 在原研究 worker 上增加配方到 AST3 的类型化转换，保留老协议的种子回放。以机制定义、来源截止、结构、运算语义、参数、候选及训练身份分别留痕。普通运行把含多个数学机制的提案按 graph/manifest 闭包生成并重读，使用独立稳定的开放提案身份；旧 family 枚举作为后端 ABI，新提案不得伪造第41号旧 variant。数值调参只累计试验，语义相同结构走原 NO_OP；切除交互项作为独立对照，探针中的单个例子不设新机制数量上限。 |
| `r952/DevelopmentProductionCP12.java:103–139、144–166` 从真实 SQLite 原子目录和已确认开奖重建特征源，校验 action 边界，在事务外发布、锁住 SCDEV1 文件。`r952/ResearchDirectorR952.java:507–558` 是现代候选唯一注册写者，检查父代/历史代次/CAS、结构及语义，创建 NURSERY 和 TRAIN_CANDIDATE。 | A09/A15/A20 记录并事务后重读 action、selection boundary、输入文件、protocol、candidate、task 六项 ID 及 SHA。断电和重试后，旧结构更新原 action 到 NO_OP，不产生新一代。窗口只够540期为 WAIT_HISTORY，541条如含未确认或断期仍须拒绝。正式 SCDEV 头 `game=PK10`、`scheduleRevision=TARGET_ISSUE_RESOLVER_R980`；AST 用 `ReleaseManifestR926.GAME_CODE`。保持两种记录各自的原编码，不可用单个显示名覆盖它们。 |
| `r952/DevelopmentProductionCP12.java:210–253、329–351、402–423` 与 `r952/ResearchTrainingHookRegistryR952.java:82–142` 负责原始特征任务页、前缀 CAS、训练切片及 receipt。`FrozenCandidateAdapterR958.java:197` 与 `ResearchTrainingHookRegistryR952.java:182–188` 有开发冻结路径。 | A15/A19 让实际 lease 读取刚注册协议，提交各页、恢复中断，再读出完整验证、模型和训练回执。将新提交的 model payload 与原开发冻结事务连接，按真实质量政策等待/淘汰/入选。记录被选者 freeze ID 或具体失败阶段。不得把模型对象已在进程中构造当作数据库已冻结。工程夹具的预测不得替换自然数据的晋级条件。 |
| `r952/ResearchDirectorR952.java:35` 开发捕获 SQL 明确排除 AST3；原冻结评价入口在 `ResearchPredrawCaptureR923.java:85、104`、`FrozenCandidateAdapterR958.java:361、692–765`。真实路径有排班、期限、DB 原件、准入调度、完整 proof 和写入事务。 | A19/A24 依据既有参与资格接入开发席位；正式冻结流保留原期限和真实状态。重启服务，用新连接重开同一期的候选、冻结输入与 PREDRAW 记录，十个概率、位置及 K3 与原 sandbox 重算一致。按每次到达的机会记录已选、合法弃权、资源延后或错过，保留实际耗时及原因。开发更新用下一期才可消费的新模型版本，并附上标签去重、旧头 CAS、训练截止。按既有长期观察、配对基线和质量门回归。 |

## 证据边界

本次编译使用 API 36 平台 jar SHA-256 `d9eb9da824d9e247a352f570f01e1169e725b2954bca9e283a71786c59b59f9a`。资源编号、构建标志及生成的源码指纹有宿主占位，SCDEV 头中的来源哈希标记合成输入。代码使用仓内 Base64、Debug、时钟、进程和 AOSP JSON 宿主适配；设备原生堆与功耗要在 Android 量取。可选 B05 子进程只取得产品类和平台 jar，自行加载其时钟适配，不与本探针共用测试类路径。

本探针从原工厂装配字节，在临时目录写入 SCDEV 后调用真实 CAS 读锁、协议构造、历史特征与训练回执计算。用于形状和 lease 的 Cursor 输入为隔离样本提供的列；赛前原子来自实际数学核和过去历史，冻结身份和来源哈希由夹具封装。此运行没有领取 Android 队列、提交注册/冻结/预测 SQL、执行原生 CAS 容量准入、运行报告导出或向线上写数据。后续施工必须按上表在普通入口重开这些业务原件，此处没有新增通过门，也没有对设备效果作推断。
