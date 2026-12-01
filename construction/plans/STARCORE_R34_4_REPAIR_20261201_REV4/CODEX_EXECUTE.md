# 施工方唯一执行指令：修订4

从 B01 开始，依序实施到 B11。先读 README、当前批次、GUARD_AND_CI_REV4、PIPELINE_ADAPTATION 和 audit/DISPATCH_UPGRADE_REVIEW。每次只允许当前批次修改源代码并出包。用户要求是实际逐批完成：**只做当前批，完成本批全部实现、验收和可读交付再进入下一批。** 不能以方案文件、候选branch或“已构建APK”代替本批签收。

## 1. 认清三个位置与当前进度

1. 资料checkout：本目录所在的真实计划commit，修订4工具与相邻的冻结修订2材料均可读取。
2. 应用checkout：包含已审查222提交的实际唯一施工source。当前审计锚 `0913044f00ad8696862f0e2a0cbe3caa1529b29e` 是222/B01；开工先核是否已有更新合法后代，保留后续有效修改，不回滚。
3. 外部执行证据checkout：保存唯一ledger、各批journal、review、阻塞原件和构建/发布记录。必须位于应用与冻结计划目录之外，可独立提交证据分支；不能让ledger写入改变被验源码hash。

不要用main的旧app当应用底座。B00的2卡只按已核工程原范围继承；B01的6卡仍当前待完整验收；B02—B11不能预签。先暂停当前批之外的新业务修改，已经存在的候选保留为待到批次时复核的素材。

## 2. 先验证资料，恢复新报告原字节

下列命令从资料checkout根执行。`R344_SOURCE`和`R344_STATE`须设为实际已核的应用目录与独立证据目录；它们是路径参数，不是待实现的工具。

```bash
R344_PLAN="$PWD/construction/plans/STARCORE_R34_4_REPAIR_20261201_REV4"
R344_POLICY_COMMIT="$(git log -1 --format=%H -- "$R344_PLAN")"
R344_SOURCE="/absolute/path/to/the-reviewed-app-source"
R344_STATE="/absolute/path/to/the-separate-execution-checkout"
python3 -B "$R344_PLAN/tools/verify_offline.py"
python3 -B "$R344_PLAN/tools/batch_guard.py" validate-plan --plan "$R344_PLAN"
python3 -B "$R344_PLAN/tools/restore_report.py" --output "$R344_STATE/inputs/report220.zip"
python3 -B "$R344_PLAN/tools/audit_report.py" "$R344_STATE/inputs/report220.zip" \
  --check-registry "$R344_PLAN/../STARCORE_R34_4_REPAIR_20261128_COMPLETE/coverage/CHECK_RESPONSIBILITY.json" \
  --metric-registry "$R344_PLAN/../STARCORE_R34_4_REPAIR_20261128_COMPLETE/coverage/METRIC_RESPONSIBILITY.json" \
  --output "$R344_STATE/report220-rechecked.json"
```

完整旧211资料仍按修订2的 `tools/prepare_evidence.py` 恢复和原MANIFEST校验，作为已有build_identity验证的输入。新220报告原件补充本次事实，不替换旧报告hash。诊断包不含原5GB数据库，不能宣称已重放该库；工程夹具按真实计数与边界生成，现场性能由下一APK用户报告后验。

**先核祖先链。** 用浅克隆只能看见 222 的单个对象时，Git 会把 220→222 的真实祖先关系判为不可证。对 CI 的应用 checkout 取完整提交历史（Actions checkout 可设 `fetch-depth: 0`），或逐步加深直到下列第一个命令成功；若完整历史仍不能证明，保留失败并核对是否检出错误分支。同步本次资料提交的 Git 对象以供工作流校验绑定。原件、ledger 及其他用户改动均保留。

```bash
git -C "$R344_SOURCE" merge-base --is-ancestor fca1560f941925e306a2a621e71edab0c353e1ea HEAD
git -C "$R344_SOURCE" merge-base --is-ancestor 0913044f00ad8696862f0e2a0cbe3caa1529b29e HEAD
git -C "$R344_SOURCE" cat-file -e "$R344_POLICY_COMMIT^{commit}"
```

## 3. 初始化和只进入B01

```bash
python3 -B "$R344_PLAN/tools/batch_guard.py" init --repo "$R344_SOURCE" --plan "$R344_PLAN" \
  --ledger "$R344_STATE/EXECUTION_LEDGER.json"
python3 -B "$R344_PLAN/tools/batch_guard.py" status --plan "$R344_PLAN" \
  --ledger "$R344_STATE/EXECUTION_LEDGER.json"
python3 -B "$R344_PLAN/tools/batch_guard.py" begin --plan "$R344_PLAN" \
  --ledger "$R344_STATE/EXECUTION_LEDGER.json" --repo "$R344_SOURCE" --batch B01
```

以上 init 适用于首次建立修订4账本。若已有旧账本先依 GUARD_AND_CI_REV4 第2节核归档、已签收批与活动 source，保留未签收的 B01 工作和阻塞，核实无新的正式签收后在独立修订目录接续。若有不同于已核记录的较新正式签收，先重开发布资产并声明实际前缀。init 只核验并继承原B00验收文件，不能称为重新跑了Android。已有ledger不重复init，先status后继续。begin要求干净应用树及合法祖先；用户原有未提交工作先保留成独立明确提交/隔离工作树，不删除、不强制重置。

## 4. B01应按什么顺序完成

1. 保留220的95/96改善和222已出现的scope/pin/分片候选，逐方法核当前源码，避免重复重做。
2. 按顺序审查 candidates/B01_CHECK_IDENTITIES.patch 与 candidates/B01_REPORT_SEMANTICS.patch，复跑 validation/test_b01_report_semantics.py 并在真实签名工况核 018。修确定性检查ID脚本错误，按实际lint原件处理固定工具链提醒；保留此前import/工作目录/receipt字段兼容修复。
3. 处理RSEC-018真实查询成本与14子段预算，区分确定性依赖失败、本片预算耗尽、全局用户取消。完成六张B01卡的全部正反场景。
4. 在正式调度 construction/r27-20261028 与应用两个 checkout 分别落地本批消费者。按 PIPELINE_ADAPTATION 和 GUARD_AND_CI_REV4 接入修订4 binding、上一批签名包升级验证和严格 ledger 检查，继续用原版本事务。构建前观察已安装、已发布与已占用候选最高版号；不能硬写“下一版必为223”。
5. 冻结同一source/tree和runner身份，原签名通道构建。保存实际命令、日志、退出码、APK SHA/签名和完整工程原件。原CI的构建/Android/发布链用于真正验收，不绕过失败。
6. 填本批review，执行下述check；失败只修当前批，成功后原owner发布，再accept。

B01不能以“自然胜率没达标”当工程失败，也不能把report018、scope或pin真正工程错误改为自然待证绕过。

## 5. 每批通用收尾命令

完成本批实际源码、runner和证据后，设置真实目录及SDK build-tools目录。`R344_DELIVERY`必须是完整候选交付目录；`batch-review.json`在该目录内。

```bash
R344_BATCH="B01"
R344_DELIVERY="/absolute/path/to/current-batch-delivery"
R344_BUILD_TOOLS="/absolute/path/to/android-sdk/build-tools/36.0.0"
python3 -B "$R344_PLAN/tools/batch_guard.py" check --plan "$R344_PLAN" \
  --ledger "$R344_STATE/EXECUTION_LEDGER.json" --repo "$R344_SOURCE" --batch "$R344_BATCH" \
  --evidence "$R344_DELIVERY" --apksigner "$R344_BUILD_TOOLS/apksigner" --aapt "$R344_BUILD_TOOLS/aapt"
```

check 成功会记录候选指纹。将这一版账本以比较交换写回唯一持久状态后，由正式调度分支发布同一候选。此步骤必须真正执行并得到发布资产，不能仅在文档写“已发布”。再运行：

```bash
python3 -B "$R344_PLAN/tools/batch_guard.py" accept --plan "$R344_PLAN" \
  --ledger "$R344_STATE/EXECUTION_LEDGER.json" --repo "$R344_SOURCE" --batch "$R344_BATCH" \
  --evidence "$R344_DELIVERY" --apksigner "$R344_BUILD_TOOLS/apksigner" --aapt "$R344_BUILD_TOOLS/aapt"
python3 -B "$R344_PLAN/tools/batch_guard.py" status --plan "$R344_PLAN" \
  --ledger "$R344_STATE/EXECUTION_LEDGER.json"
```

accept会重新执行原内容验证，并让现有发布owner真实下载全部资产再次打开，可能耗时和占用临时空间。它不要求用户手机。缺网络/资产/SDK/原件时明确拒绝，不提供skip开关。交付可读后才begin下一批，前批完整签收hash自动串联。

## 6. 失败要怎样停、怎样恢复

外部 `blocker.json` 至少包含真实 `reason`、证据路径/哈希列表 `evidence` 和下一步可执行参数数组 `nextCommand`。命令仅记录下一动作，不会自动执行任意内容。

```bash
python3 -B "$R344_PLAN/tools/batch_guard.py" block --plan "$R344_PLAN" \
  --ledger "$R344_STATE/EXECUTION_LEDGER.json" --batch "$R344_BATCH" --blocker "$R344_STATE/blocker.json"
python3 -B "$R344_PLAN/tools/batch_guard.py" resume --plan "$R344_PLAN" \
  --ledger "$R344_STATE/EXECUTION_LEDGER.json" --batch "$R344_BATCH"
```

恢复只回到同批ACTIVE，原阻塞事实和历史保留。不能改activeBatch去后批，不删断言、不清数据库、不清失败账本、不放宽证书。外部旧原件缺失仅限制对应历史恢复路径；当前批无依赖工程继续做完。若只缺用户历史现场/自然样本而代码和工程验收完整，可以诚实交付；关键保全或签名无法确认则仍阻塞。

## 7. 到达后续批次时必须完成的事

逐批打开 `batches/B02.md` 至 `B11.md`。每批同时完成本批所有问题、必要候选最小合入、真实runner/content verifier、共用回归、同签名APK与发布读回。每个共享文件本次只改当前卡的方法；不能整branch merge。

本目录保留了实际候选来源与SHA。独立apply-check失败的4片要按已声明前序上下文整合，不能force。上下文通过不代表编译或语义正确。旧修订2五组候选不等于46卡的全部实现。

每批完成率分开写：原业务卡、R344-043-S01新增子问题、执行控制、用户报告和自然质量。B10检查96/44以及原需求/卡的覆盖与正确分型；不靠伪造样本刷PASS。B11核最终累计源码和全部批次交付，不代做前面未完成的业务。

## 8. 给用户的每次结果

明确写本批做了哪些卡、哪些已有功能被保留、实际source/APK/CI、哪些验收通过、哪些阻塞及下一命令。提供同字节APK或ZIP，用户安装导出诊断报告；收到后先核版本和SHA再逐项比较。用户无法打开GitHub时继续用已授权文件交付渠道，不把一个不可用链接反复作为交付成功。

工程完工、用户现场验证、自然策略质量分别表述；没有足够证据就保留待验。禁止“全部完美”但没有实际各批签收，也禁止因为无法拿到用户手机而永久不出工程APK。
