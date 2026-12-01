# 逐批验收与发布恢复操作

## 本次可直接重跑的变更

修订3的 `check` 只返回屏幕结果，未写入持久候选身份。`accept` 可独立调用，无法确认公开的文件就是发布前已核的那批。`begin` 记录了启动提交，但验收只要求累计源码继承上一批，来自同一上批的另一条线也能进入。控制项还能引用交付目录里的松散文件。下列改动已实现在本方案的 `tools/batch_guard.py`，对应的 Android 发布工作流接线安排在 B01。

| 动作 | 真实输入与输出 | 失败及恢复 |
|---|---|---|
| 初始继承 | 初始 B00 回执的规范 JSON 摘要锁入 `acceptedBaselineReceiptSha256`。每次读账核摘要。 | 旧签收被手改后重新计算普通摘要仍拒绝。已经取得的新现场或更高批次签收先参考下节，切勿用初始化覆盖它。 |
| begin | 首次 B01 登记从已审查 222 源码开始，接受该提交及其后代；其余批按上批真实签收和干净应用树登记启动 SHA。init 如传入 --repo 会提前核对 222；离线建账只锁定 222 SHA，正式 begin 一定校验。 | 220 或只继承 220 的未审查旁支不能开启 B01。开批以后若切到不含开批 SHA 的分支也会拒绝验收。 |
| check | 核本批完整源码、签名 APK、工程原件和全部归档。写入 `checkedCandidateSha256` 及 CHECK 事件，批次保持 ACTIVE。同一候选重跑不增加事件。 | 新内容与已检查候选不同时，保留失败及原摘要，执行同批 block / resume 后重验。 |
| publish | 仅在持久账本已保存上述 CHECK 后，以存档候选同一字节包调用原发布工作流。 | 发布中断，按已核摘要恢复草稿，不能替换已公开同名文件。 |
| accept | 重新执行原发布校验器，下载全部公开资产并重开。候选摘要与原 CHECK 一致才落账，同时核对本批、前批、原件与正式读回。 | 无预检、换版本或换源码、换评审或资产索引均拒绝。公开成功但写账失败，使用原检查账本与候选重跑，无须重新构建。 |
| block / resume | 事件中保存原 blocker；重开同批时原检查失效，必须重新 check。 | 保留原阻塞、摘要和原件。任何后批仍须等待此前的 accept。 |

候选摘要结合批次、政策、前批回执、应用 SHA/tree、APK SHA、CI run、版本、DELIVERY 摘要、batch-review 摘要和既有发布 owner 的完整资产索引摘要。时间戳、临时文件路径和发布之后才可能取得的回执不计入候选摘要。验收仍独立验证这些发布后原件。本地文件锁只保护同一文件系统；跨 Actions 任务必须采用下面的持久化合同。

## B01 必须落实到工作流的操作

.github/workflows/build-apk.yml 的正式调度由 construction/r27-20261028 执行，应用位于独立 checkout。两端的精确 SHA 和差异见 [跨分支复核](audit/DISPATCH_UPGRADE_REVIEW.md)。已核应用 222 的 `.github/workflows/build-apk.yml` 里，`r342-candidate-build` 产生临时目录和 Artifact，`r342-publish` 调用 `tools/r342/release_delivery.py`、上传草稿再读回。该版本不具备持久 REV4 ledger、CHECK 指纹和跨 run 的并发控制。把下列步骤与实际双 job 的输入、输出及失败路径一起接入并跑通。

1. 确定唯一发布序列的持久账本和授权写入者。若采用 Git 状态分支，单独保存 ledger、按批的 review/check 及失败回执；不在应用源码树写这些运行文件。工作流选择 `concurrency.group` 时整个系列共享一个组，`cancel-in-progress: false`。必须同时校验前一状态的精确 commit OID，更新用非强推的快进提交或等价比较交换。遭遇竞争立即重读并比对任务身份，禁止覆写另一执行者的结果。CLI 文件锁不能替代此步骤。
2. 准备应用的原始 211 证据树：保持 CI 已有 `tools/prepare_evidence.py --repo-root ...` 与 `STARCORE_FIELD211_PLAN_ROOT`，保证原 211 报告已经还原。修订4的 guard 尊重已准备的路径；缺失时才使用相邻的原修订2目录。应用的原 owner 按固定 211 seal 验证，不能指定一个空副本。把 REV4 已提交的政策与 MANIFEST 从同一 40 位提交取到应用 Git 对象库，CI 检查源码、构建回执、交付和 APK 内嵌 `fieldExecutionR344` 完全相同。
3. 取持久 ledger（全新施工且只有 B00 已核时才 init），用其唯一活动批取得准确源码、前批哈希、policy SHA 与版本。工程批准身份固定到实际 commit，不使用可变共享分支头。已有 REV3 账本先只读核验和归档，若发现其有 B01 或后续正式签收，先逐个重开原发布资产、保留签收原件并明确迁移边界。不得因 REV4 格式变化自动删除已签记录或跳批继承。
4. 构建 job 产生同源 APK 与全部工程证据，连同人工/自动完成的真实 batch-review 入持久证据。发布 job 检查同一 run 的候选，执行 guard check，持久化 CHECK 及其账本版本后才允许执行任何公开操作。发布 job 如另用稀疏 checkout，保留 Git 对象和所需发布工具；guard 核方法时按提交读取文件，不依赖源码文件全部展开。
5. 恢复同名草稿时对已存在资产重读并对照文件名、大小和 SHA，只上传缺项；相同字节视作已传，已有异字节或目标 SHA 错误立即阻塞。同一公开版本只允许精确读回。一次读回后必须用 guard accept 重新验证已公开资产；成功后 CAS 持久化更新。若卡在“已公开/未落账”，精确恢复同 CHECK、同 review、同 run 和候选，再验原发布。CI 自动化不能用上传 Artifact 或下载页面 200 代替公开文件内容读回。
6. 在 B01 的临时仓库、模拟发布与正式授权签名通道分别覆盖并发双派发、首包上传后中断、发布后断线、CHECK 后逐字节改 review、错误 source/tree、错 run 和已读回后账本竞争。保留两条并发任务及恢复日志。之后每批复用这条链并封存本批结果。工程交付与手机现场、自然未来质量仍分别记录。

## 单卡评审新字段

填写 `BATCH_REVIEW_TEMPLATE.json` 后将 `templateOnly` 设为 false，`schema` 为 `R344_BATCH_REVIEW_4`。为每张卡补全以下字段并保留原正反场景。

- `productionMethods` 每个值为白名单相对文件路径加 `::` 加源内确实存在的符号名。guard 从本批实际提交读文件并查符号；本卡对应规则、生产调用可达性和输出正确性仍由 runner 与代码审查验证。
- `positive` 与 `negative` 引用本卡工程归档内成员；两边使用相同字节集合时，须另填 `sharedObservations`，分别指定 `file`、`path`（键名、数组索引的列表）、`equals`（JSON 标量）。例如同份联合结果可分别引用 `["normal","inserted"]` 与 `["invalid","rejected"]`，提供真实匹配值。guard 验两个实际位置及值；仍需本卡 runner 验证输入、场景、量纲、真实生产行为及期望语义。
- 控制项 `originals` 仅接受原发布索引内的资产及 `engineering-originals.zip::成员名`，值为实际 SHA256。故障日志、lint XML、查询负载等原来若仅在临时目录，所属批 CI 将其先封入工程归档并登记到正式回执，再引用。保留现有签名、报告原件格式和发布索引内容校验。
- 业务层 `field211-cases.json` 的实际格式以 `sourceTree + executionId` 绑定当前提交、批次、试跑编号和 APK；该结构没单列 sourceCommit。DELIVERY、CI 回执、fieldRepair211 身份须显式携带 sourceCommit 与 sourceTree，缺失即拒绝。

`validation/test_batch_guard.py` 复现缺预检、候选被替换、假继承、同字节冒充正反、跑错分支、控制项引用散件和 B00 被替换等场景。可离线在临时 Git 与 ZIP 夹具上验证；正式原签名构建、托管系统 CAS、授权发布和用户手机观察需在各自真实环境留证。
