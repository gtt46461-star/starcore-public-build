# 开工、编译与签收的断点处理

适用基线为应用 e60d20a3 和原计划 932a83f3。以下依据仓库脚本逐项核对，已查发布件元数据与三份旧清单。完整 Rev10–24 工作单、Gradle、手机和签发须在具备原始依赖的工程环境执行。本页未对这些环节报通过。

## 1. 四个检出目录与原工单

MAIN 放新方案，PLAN_REPO 固定原 Rev24，APP414 只读回查，APP 在实际应用分支增量改造。可共享完整 Git 对象库。路径使用绝对路径，私有输出放在这些目录之外。不要清理用户已有修改。源码、Rev29 清单和历史回放分别记录成功与失败，缺原件只挂起依赖项。

```bash
set -euo pipefail
umask 077
BASE414=e60d20a39ad3fcd6173761779d892e885d47242a
PLAN_COMMIT=932a83f347b49353f8639c205fcf583885ea9213
test "$(git -C "$APP414" rev-parse HEAD)" = "$BASE414"
test -z "$(git -C "$APP414" status --porcelain)"
git -C "$APP" merge-base --is-ancestor "$BASE414" HEAD
test "$(git -C "$PLAN_REPO" rev-parse HEAD)" = "$PLAN_COMMIT"
test -z "$(git -C "$PLAN_REPO" status --porcelain)"
OLD="$PLAN_REPO/construction/plans/STARCORE_R34_4_FIELD294_REV24"
mkdir -p "$EVIDENCE/$RUN"
LOG=$(mktemp -d "$EVIDENCE/$RUN/attempt.XXXXXXXX")
collect_check() {
  local name=$1 rc=0
  shift
  "$@" >"$LOG/$name.out" 2>"$LOG/$name.err" || rc=$?
  printf '%s\t%s\n' "$name" "$rc" >> "$LOG/results.tsv"
}
collect_check verify24 python3 -B "$OLD/tools/verify24.py"
for wave in W01 W02 W03 W04 W05 W06 W07 W08 W09 W10; do
  collect_check "$wave" python3 -B "$OLD/tools/wave24.py" work "$wave" --source "$APP"
done
awk -F '\t' '$2!=0 {print "待复核",$1,$2}' "$LOG/results.tsv"
```

收集函数只为独立检查保留退出码。相应工单的结果必须为 0 且 JSON 为 WORKLIST_ONLY 才能进入映射。非零先查 err，其他独立施工照常。原 Rev16 的 wave16.py 接受 work 的 --source，使用当前 Git HEAD、逐路径对比旧锚。REMAP_REQUIRED 必须回查新调用者，不可复制旧实现。Rev24 无参数 verify24.py 会递归验同级原件并自测 10 份工单。它的 --source 专给 296 的 218 份锁定输入，--report 专给 294。传入 414 做旧版复现必然混淆来源。单独下载 Rev29 时缺原同级目录，须另取 PLAN_REPO。

## 2. 先备齐历史身份，再调用 Android 插件

`app/build.gradle` 484 行起在配置阶段要求 R33.5。之后 `tools/r33/verify_plan_binding.py` 及 `tools/r344/build_identity.py` 还读五份历史方案、策略、账本和多个 Git 对象。仅设置旧版说明的三个变量仍不够。以下在原仓库全历史可用时执行。对缺失对象先从同仓库原分支或原提交取回，再逐一校验，禁止生成替代账。下载前可将 R335_ZIP 指向已有同摘要原件。

```bash
set -euo pipefail
umask 077
H=$(mktemp -d "$EVIDENCE/$RUN/history.XXXXXXXX")
PLANS="$PLAN_REPO/construction/plans"
for ref in b5bf9de3c9a000f4f2f920f6f2c4b849ba22ee59 \
  c7fd5e8d08e3d8cc361a6b4d6c8fd978fb8fe93f \
  7ae8bdc059bfc80d9abe71d00a57f677cdccf7b6 \
  c8d179800de9de678ed52ef229d32fbc160cdc6b; do
  git -C "$APP" cat-file -e "$ref^{commit}"
done
if test -z "${R335_ZIP:-}"; then
  R335_ZIP="$H/33.5.zip"
  curl --fail --location --retry 3 --output "$R335_ZIP" \
    https://github.com/gtt46461-star/starcore-public-build/releases/download/r33.5-plan/33.5.zip
fi
printf '%s  %s\n' 01af8e98ae4d0917b7dd3abe4bff2c44ef8e47cd80136df635cbb0441d6b3a79 "$R335_ZIP" | sha256sum -c -
python3 -B "$PLANS/STARCORE_R33_5_REVIEW_20261119/prepare.py" "$R335_ZIP" "$H/prepared"
export STARCORE_R33_PLAN_ROOT="$H/prepared/STARCORE_R33_5_20261118"
export STARCORE_R34_PLAN_ROOT="$PLANS/STARCORE_R34_20261123"
export STARCORE_R341_PLAN_ROOT="$PLANS/STARCORE_R34_1_REPAIR_20261124"
export STARCORE_R342_PLAN_ROOT="$PLANS/STARCORE_R34_2_REPAIR_20261125"
export STARCORE_FIELD173_PLAN_ROOT="$PLANS/STARCORE_R34_3_REPAIR_20261126"
export STARCORE_FIELD211_PLAN_ROOT="$H/field211"
cp -a "$PLANS/STARCORE_R34_4_REPAIR_20261128_COMPLETE" "$STARCORE_FIELD211_PLAN_ROOT"
python3 -B "$STARCORE_FIELD211_PLAN_ROOT/tools/prepare_evidence.py" --repo-root "$PLAN_REPO"
export R344_PLAN="$PLANS/STARCORE_R34_4_REPAIR_20261201_REV4"
export R344_LEDGER="$H/EXECUTION_LEDGER.json"
git -C "$APP" show c8d179800de9de678ed52ef229d32fbc160cdc6b:construction/execution/R344_REV4/EXECUTION_LEDGER.json > "$R344_LEDGER"
```

R33.5 发布件大小 626717930 字节，旧 UPLOAD_PROGRESS 仅有 7/75 片，不能代替完整材料。R33.5 还原器需要 Python 3.11 或更高。211 的准备工具从仓库 27 片包恢复缺失的原始报告，只放在临时副本。可复用已经核过的 H，重试时重新导出上述八个变量并核原文，避免重复下载。若 PLAN_REPO 对应历史目录后来有变化，按应用中 release 下各 plan_binding.json 的 planCommit 和 tools/r344/build_identity.py 的 POLICY_COMMIT 从原提交恢复到独立目录，以验证器结果为准。

## 3. 工程内循环与设备测试

先写修前反例，修复后在施工分支检查语义依赖。对受影响的源码逐项更新有效依赖清单与代际失效声明，重生成受跟踪产物并检查差异。不能为了过检而重写旧训练凭证。原始工具会检验依赖闭合、新表结构和语义标识。inspection 的 build_identity 会主动拒绝未提交源码，R997 的资产生成也会拒绝未提交的构建输入。使用本地工程提交保存已审查的改动，确保工作树干净再跑下段。避免在有用户其他改动的目录执行。

```bash
(
  set -euo pipefail
  cd "$APP"
  unset W STARCORE_W_BINDING PARENT_LOCK_SUM DUOQU_API_KEY R13_SIGNING_P12 R13_SIGNING_PASSWORD
  unset STARCORE_SIGNING_P12 STARCORE_SIGNING_PASSWORD STARCORE_SIGNING_KEY_PASSWORD
  test -z "$(git status --porcelain)"
  python3 -B scripts/r967_semantic_identity.py --check
  python3 -B scripts/generate_strategy_su2_schema.py --check
  python3 -B scripts/verify_catalog_assets_cp12.py --check
  python3 -B tools/r344/build_identity.py --repo "$APP" --plan "$STARCORE_R33_PLAN_ROOT" \
    --r342-plan "$STARCORE_R342_PLAN_ROOT" --inspection > "$LOG/inspection-identity.json"
  bash gradlew --no-daemon -Pr24Inspection=true :app:testInspectionUnitTest
  bash gradlew --no-daemon -Pr24Inspection=true :app:assembleInspection :app:assembleInspectionAndroidTest
)
```

使用 JDK 17、Android 平台 36、Build Tools 36.0.0、NDK 28.2.13676358、CMake 3.22.1。先前生成的 R967 跟踪文件如已失效，须先审查原因，再在施工工作树运行不带 --check 的生成器，回看实际差异并提交。Gradle 的 inspection 任务白名单没有 connectedInspectionAndroidTest 和 clean。默认运行全套单测，并核 XML 中执行数、失败与跳过数。测试 APK 装好后另外执行 instrumentation。仅在已授权的隔离设备上，核对 SERIAL、两份构建出的 APK 和包名后运行。

```bash
adb -s "$SERIAL" install -r "$INSPECTION_APK"
adb -s "$SERIAL" install -r -t "$INSPECTION_TEST_APK"
adb -s "$SERIAL" shell pm list instrumentation
adb -s "$SERIAL" shell am instrument -w -r \
  com.starcore.research.r13.inspection.test/com.ethk3.novaonepro.strategyv2.Su1AndroidTestRunner \
  > "$LOG/inspection-device.log"
```

若设备列出的 runner 不同，先核实变体和目标应用。核验 INSTRUMENTATION_STATUS、失败堆栈与测试数，不能只看 adb 进程返回值。默认 Su1AndroidTestRunner.newApplication 会主动关闭测试环境的后台自启。F02、F03、F10 必须在无测试插桩的独立运行中复验，确认启用状态、真实业务推进和息屏前后同口径数据。禁止用清除用户数据来准备复测。

## 4. F 工作包与 W 发布互不替代

- F 工单汇总为 27 个子项，每项指定 W 原键、A 卡、命名场景、生产方法与正反例。用 route.csv 关联三种记录，保留原键的生产、消费、反例三类独立证据。W01–10 共 4512 个角色位置。新问题另建补充键，避免覆盖 414 旧基线。
- 原签覆盖候选在独立受控签名环境运行。显式清除 W、STARCORE_W_BINDING、PARENT_LOCK_SUM。按已审查的当前提交、树、原方案 932a83f3 和实际 release_manifest.json 摘要分别设置 R24_OVERLAY_SOURCE、R24_OVERLAY_TREE、R24_OVERLAY_PLAN、R24_OVERLAY_MANIFEST。由原签名设施提供凭据，执行 `bash gradlew --no-daemon -Pr24Overlay=true :app:assembleOverlay`。该变体只接受累计 W10 源码，不能生成 W 发布锁。
- 正式 W 发布另开干净环境。旧链的 EVIDENCE 指向原收据根，不能指向刚创建的空 F 输出。W 必须等于 release/repair_wave.txt。应用根目录通过 `source "$APP/tools/r344/wave_inputs.sh"` 读取原件与校验绑定，不能作为独立子进程运行后期待环境变量保留。当前 W10 需要 W09 已发布锁。binding 仅绑定父摘要，candidate 和 published 才会依次重验前序收据、构建产物及父锁。W09 缺失时回溯首个缺件的真实批次，不能手写锁或把 414 重命名为 W01。
- 在原工作单要求的双端独立观测和原件齐备后，按原 CODEX 执行 index、candidate。实际获授权的发布与下载重验成功后才运行 published。原链无法重建时，F 工程回归、隔离测试、合规的覆盖验证可以继续。对外区分代码已改、可编译、可覆盖、原发布已验证、设备已验证和自然未来表现。
