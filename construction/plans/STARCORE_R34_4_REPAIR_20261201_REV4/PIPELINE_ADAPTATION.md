# 构建、执行与发布链必须怎样改到真实可用

这些改造分配到当前B01及之后各自批次。仅发布本方案不表示应用链已消费修订4；当前222还没有下述 `fieldExecutionR344` 绑定，必须实际实现并通过本批构建验证。

## 1. 新政策独立绑定，旧身份不改签

保留 `release/field211_plan_binding.json` 对 c7fd 修订2、原211基线与原211报告的历史绑定。新增 `release/field211_execution_policy.json`，由当前批准备流程从已验封政策与真实ledger生成以下**完整精确字段集合**：

```json
{
  "schema": "R344_STRICT_EXECUTION_BINDING_4",
  "policyRevision": 4,
  "policyCommit": "本目录所在的真实40位Git提交",
  "policyPath": "construction/plans/STARCORE_R34_4_REPAIR_20261201_REV4",
  "policySha256": "EXECUTION_POLICY.json的实际SHA256",
  "report220Sha256": "adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf",
  "repairBatch": "本次唯一活动批次",
  "previousAcceptanceSha256": "ledger内上一批实际acceptance的SHA256"
}
```

不能在冻结政策中填写其自身提交SHA造成自引用。实际执行时取资料checkout的真实HEAD，把该commit作为外部对象获取到应用Git库；guard执行 `git show <commit>:<policyPath>/EXECUTION_POLICY.json` 与本地冻结字节精确比较。正式调度与应用是不同 checkout，两端分别记录 SHA。按 [工作流复核](audit/DISPATCH_UPGRADE_REVIEW.md) 与 [并发及恢复协议](GUARD_AND_CI_REV4.md) 改正式分支并验证。

修改消费者：

| 文件/入口 | 必须实现的行为 | 失败反例 |
|---|---|---|
| `tools/r344/prepare_field_batch.py::apply` | 先核外部ledger当前批和前批签收；继续用原四文件版本事务与锁；生成上述独立binding；记录journal | 前批未签收、错政策、错前批hash、跨批、版本冲突拒绝 |
| `tools/r344/build_identity.py::identity/bound` | 校验新binding与实际政策/ledger，旧fieldRepair211保持；总身份新增fieldExecutionR344 | 有文件但无消费者、改政策未改seal、旧APK身份拒绝 |
| `tools/r33/run_release_build.py` | 把同一个fieldExecutionR344写入CI_BUILD_RECEIPT，构建前后源码clean/unchanged仍必须成立 | 编译期间改source或metadata拒绝 |
| `tools/r33/package_ci_candidate.py` | 总build-identity、实际APK嵌入身份及DELIVERY新增完全相同fieldExecutionR344；既有embedded校验要覆盖它 | 只写外部JSON、APK里是旧身份拒绝 |
| `tools/r342/release_delivery.py::inspect_candidate` | 原内容验证继续完整执行，同时核新绑定与逐批验收；发布后仍下载全套资产重开 | 人工PASS但原件内容错、policy/source/APK不一致拒绝 |
| `.github/workflows/build-apk.yml` | 固定实际应用source、基础plan、修订4policy commit和ledger；check前不能发布，accept前必须完成真实发布读回 | checkout main旧app、并行后批、混入别次run原件拒绝 |

新binding属于共同交付文件，但每次变更必须映射当前批卡及具体理由。保持原签名、包名、数据库名、唯一DecisionGateEngine和SettlementEngine；schema不得低于上批签收值。

## 2. case_catalog 与 case_originals 不能停在B01

当前 `case_originals()` 对B02—B11直接抛 `FIELD211_CURRENT_BATCH_CASE_RUNNER_REQUIRED`，这是未实现，不是自然质量等待。到达某一批时，在该批一次完成以下配套：

1. 从原46卡的精确ID集合选择本批所有卡，每卡有生产入口、真实runner、输入/预算、输出与原件集合。
2. `case_catalog.py::catalog` 只把**本批已实现且可执行**项注册；未来批次继续PENDING。保存runner源文件SHA与原1832/299集合。
3. `build_identity.py::case_originals` 按明确批合同分派原件集合；保留B00/B01历史字段，未知或缺runner仍拒绝。
4. `signed_originals` 保留共用升级/UID/取消/分享/格式/原件hash核验，调用本批内容验证器。B02等不能落入“else仍用B01”逻辑。报告场景及数量属于每批合同，不能固定所有后批都7份。
5. `tools/r342/ci_candidate_tests.py` 按active repairBatch执行，不按legacy transport误判。测试运行必须到真实生产方法和当前签名release，不能只覆盖辅助函数。

建议新增runner的明确路径已经列入各批 `EXECUTION_POLICY.json.runnerContract` 和白名单。文件还不存在时，状态必须为待实现；不允许创建只打印PASS的stub来满足文件存在检查。

## 3. 当前B01先修已确认的验收工具错误

`b01_report_cases.read_semantics` 的连续001—096假设已被真实222日志证伪。应用注册表在220与222完全相同，原96ID合法。按 `candidates/B01_CHECK_IDENTITIES.patch` 修当前方法，使用冻结CHECK_RESPONSIBILITY的精确集合和SHA；现有6项候选函数回归保留018真实READ_ERROR，未把业务错误转为PASS。

处理另一run的lint工具版本提醒时，只在核原issue ID/路径之后作受控调整，保留全部真实产品lint；不得以关闭整门跳过本批被阻断的Android验证。还需保留此前修好的模块import路径、workspace路径、签名恢复schema读取修复，避免再次出现同名build_identity影子导入。

## 4. Guard的真实能力与完整调用

`tools/batch_guard.py` 已实现：冻结文件hash核验、固定12批/46卡、单活动批、前批签收链、source祖先/clean tree、精确变更文件归属、原件归档读取、实际aapt/apksigner、源码与APK元数据、schema不倒退、新政策binding、现有完整发布owner子进程及真正发布后二次下载。

`check`用于本批准备发布前的完整工程验证，将 CHECK 候选指纹写入持久账本，批次仍为 ACTIVE；`accept`在发布后重新验证并真实下载重开资产，才写 `SIGNED_ENGINEERING_ACCEPTED`。两者调用同一source的原 `release_delivery.py`，它会读取 `engineering-originals.zip` 的 `batch-receipt.json` 并调用 `signed_originals()`。因此最终交付目录必须含原发布合同完整文件集：APK、source ZIP、Git bundle、engineering ZIP、DELIVERY、CI_BUILD_RECEIPT、build identity、总封包、SHA表和实际gradle日志，而非几个手写摘要。

外部 `batch-review.json` 增加本批审查层，不能替代上述内容验证。结构模板见 `BATCH_REVIEW_TEMPLATE.json`；保留UNKNOWN/TODO，填入真实记录后才可验收。每卡positive/negative必须引用本卡已封入engineering ZIP的原件；每个变更文件映射本批卡。R344-043-S01的额外正反原件在B09被政策显式要求，不能漏签。

## 5. 不可假称已经具有的能力

本工具不是全程序形式化证明。它不能仅靠文件名判断SQL等价、模型质量或所有生产调用是否正确；这些必须由本批实际runner和代码审查完成。人工review字段不自动成为测试原件。

当前没有任意reopen/reset/跳批命令。新报告推翻已签收批时，应保留旧ledger、旧签收和最新累计源码，在新的有证据修订中声明受影响批及重验边界，重新绑定政策；不得手改已签收状态，也不得回滚用户数据库。若新增必要文件超出当前白名单，先形成可审查的本批政策修订和继承说明，再恢复本批施工，不通过扩大整目录白名单绕过。
