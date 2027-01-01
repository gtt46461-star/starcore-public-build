# S08 附录　原签名构建、覆盖升级与回退

本附录只执行主文 S00–S08 的交付部分。S00 记录下述身份和证据，S01–S07 随改动补测试和迁移，再由 S08 对同一候选签收。当前在建任务保持原分支、执行账、流水线和进程。下列命令用于后续获准施工的 **独立工作副本或隔离 CI**，本次编制只读核对仓库与 CI，在隔离副本复测身份和构建输入，未触发新签发。

## 1　先分清已验证的内容

仓库为 [gtt46461-star/starcore-public-build](https://github.com/gtt46461-star/starcore-public-build)。下文路径相对应用仓库根目录，Java 主目录指 `app/src/main/java/com/ethk3/novaonepro/`。本次抽查分支 `construction/r344-repair-20261128`。开工时若分支已推进，按主文接续新基线，保存差异及新增约束，严禁将旧快照覆盖到新代码。

|对象|已核事实|使用边界|
|---|---|---|
|分支快照|[156e0ce6ed4a89c03b70b110720f8192f6db5b19](https://github.com/gtt46461-star/starcore-public-build/commit/156e0ce6ed4a89c03b70b110720f8192f6db5b19)，树 `7580a0af46b3d877fd8d79eee74e471715478b7f`，2026-12-30 05:53:26 UTC|这次 F10.1 仅改动工作流和测试脚本。F10.2 在 `05bb553f0` 更新覆盖身份，后续 F02.4、F02.3 另改回执重试和并发请求配额。|
|实际应用测试对象|[ff3368b018fb7c46cff3e84ff2168b4e618fdd9d](https://github.com/gtt46461-star/starcore-public-build/commit/ff3368b018fb7c46cff3e84ff2168b4e618fdd9d)，树 `f853cee8163b4e2e8739520a32d097c0d69142e5`|[r35-clocked-android.yml 第 1–49 行](https://github.com/gtt46461-star/starcore-public-build/blob/156e0ce6ed4a89c03b70b110720f8192f6db5b19/.github/workflows/r35-clocked-android.yml#L1-L49) 显式分开 runner 和 app-source。触发条件限定父提交及文件，重跑旧任务无法验证新候选。|
|F10.1 结果|[运行 52690554486，第 1 次](https://github.com/gtt46461-star/starcore-public-build/actions/runs/52690554486)，作业 [API 34](https://github.com/gtt46461-star/starcore-public-build/actions/runs/52690554486/job/163066041417) 和 [API 35](https://github.com/gtt46461-star/starcore-public-build/actions/runs/52690554486/job/163066041818) 均成功|Android 14、15 模拟器，`installed` 离线检查，包名后缀 `.inspection`。此运行未提供正式签名 APK 的交付凭证，不能推断手机已安装 422 或已完成新方案。|
|另一路 422 原签覆盖|[受控分支提交 5f6253ae2fd9](https://github.com/gtt46461-star/starcore-public-build/commit/5f6253ae2fd90ad581e2473606a6e68976149eea) 的 [运行 52692605164](https://github.com/gtt46461-star/starcore-public-build/actions/runs/52692605164/job/163072692804) 成功。其 [输入清单](https://github.com/gtt46461-star/starcore-public-build/blob/5f6253ae2fd90ad581e2473606a6e68976149eea/.github/r31-field-rev24-overlay.json) 锁定相同的 ff3368b018fb 与 f853cee8163b，`publishable=false`、`publishedWave=null`。日志显示 Overlay APK SHA-256 为 `ee29cded26d86b20274b88eb8e7d7aec53bd256b4cf8d6e73ab36d10f94abab2`|[作业第 189–257 行](https://github.com/gtt46461-star/starcore-public-build/blob/5f6253ae2fd90ad581e2473606a6e68976149eea/.github/workflows/r31-field-rev24-overlay.yml#L189-L257) 与 [脚本第 144–297 行](https://github.com/gtt46461-star/starcore-public-build/blob/5f6253ae2fd90ad581e2473606a6e68976149eea/.github/r31-field-rev24-overlay.py#L144-L297) 用 API 34 离线模拟器、合成 5,000 行验证 294→422 和另一次 294→414→422、UID 和库身份、两次冷启及零交易。日志记录两次冷启、接力升级和 verification.json、upgrade.json 摘要检查成功。复核时这两个 CI 运行的制品列表均为空，以上依据作业步骤、脚本和日志，未取得该次原件独立重验。|

**证据界限。** 422 的 [清单](https://github.com/gtt46461-star/starcore-public-build/blob/156e0ce6ed4a89c03b70b110720f8192f6db5b19/release/release_manifest.json) 摘要为 `1ddf12f7072abc4fa30c24cb8f57a8465cde5cb7a9e1cb39988754319228e3c1`，与上述覆盖输入吻合。不能由同一版本码推断三种构建字节相同。旧运行只能证明特定用例通过，不能替代 422 现场报告、新功能、原签正式 Release 或长期表现。应用提交、测试控制提交、签发控制提交、方案提交分别登记。

`tools/rev35/clocked_android.sh` 第 92–119、155–177 行要求 `FetchTrace35Test` 的回填拒写与实时拒写分别使用独立进程、独立沙箱和一次单测回执。必须保留这一隔离，防止进程级数据库协调器复用上个夹具。新流水线保存测试类、方法、实际执行数、API、日志摘要，遇到跳过或没有运行的用例不可签收。

## 2　冻结本次交付身份

|项目|本快照的实际值及约束|
|---|---|
|发行身份|`release/release_manifest.json` 为可编辑发行身份源。包名 `com.starcore.research.r13`，Java 命名空间 `com.ethk3.novaonepro`。快照为 `577311422`、`R34.2-B12-2026-12-28-577311422`。|
|原有边界|`gameCode=Binance1-PK10`，`releaseMode=CONTROLLED_CANDIDATE_MODEL_NOT_PROVEN`。维持单位置、固定三码、每期至多一笔正式动作、现有唯一决策和结算入口。核对 `V51BuildManifest.java` 第 322–355 行的运行身份，保持既有全局校验；新增支路的启用、禁用与回退权按主文单独验证，构建通过不扩大授权。|
|数据库|`binance_k3_nova_one_pro_v57.db`，`user_version=36`，当前关键、研究、历史、事件域修订分别为 6、17、2、1。旧 R811、R815、R906 修订为 1、3、4，R925 为 `R925_SCHEMA_7`。|
|工具链|`gradle/wrapper/gradle-wrapper.properties` 指向 Gradle 8.14.6，根 `build.gradle` 为 AGP 8.12.2。JDK 17，Python 3.12，compileSdk 36、minSdk 21、targetSdk 28，Build Tools 36.0.0，NDK 28.2.13676358，CMake 3.22.1。|

**在冻结前完成版本分配。** S00.1 查询接续应用清单、原签覆盖包、正式交付与可核安装凭证、已预留编号，记录来源和可验证的最高值。S07.3 冻结候选前复查并在受控版本账登记严格更大的未用九位版本码，在本节命令完成后才冻结。S08.1 只读核对，禁止变更版本后沿用旧回归。若编号被其他构建占用、校验输入变化或候选代码有更新，作废失配凭证，回到 S07.3 重新生成、固定提交和树、重做同候选全回归。未获取手机状态时，只对已有凭证覆盖的前版列明结论。现有 `tools/r344/overlay_identity24.py`、`wave_identity24.py` 和 `V51BuildManifest.matchesBuildR35` 的历史下界仅为大于 577311421。另有 `tools/r344/verify_dex_version24.py` 要求 `R34.2-B12-YYYY-MM-DD-` 接九位数字。沿用现行系列，日期按实际构建约定，后缀等于版本码。S08 是计划批次，不改写发行系列、历史凭证或 `release/repair_wave.txt` 中的 W10。若接续版本改变规则，应在 S00 重新核实。

在 S07.3 的独立候选工作副本内更新发行清单后运行下面的生成命令。只在准备版本变更时执行 `--write`。它派生 `release/release_identity.properties`、Java 主目录的 `ReleaseManifestR926.java` 和 `verification/r36-stubs/com/ethk3/novaonepro/BuildConfig.java`。

```bash
python3 -B scripts/r926_release_manifest.py --write
python3 -B scripts/r926_release_manifest.py --check
python3 -B scripts/r926_release_manifest.py --drift-test
```

审阅 `release/research_dependencies_r967.json`、`release/research_gate_plan_r967.json` 及 `release/r82_training_invalidation.json`。逐项记录改动的训练依赖、角色、运行条件、旧产物可否继续使用和失效范围。保护 R81 历史基线。新旧规则不兼容时重建对应产物，原有预测和结算保留原身份。不得只更新摘要来绕过语义变更审查。候选改动入库后在干净副本复查。

```bash
set -euo pipefail
test -z "$(git status --porcelain)"
git rev-parse HEAD 'HEAD^{tree}'
python3 -B tools/r31/verify_baseline.py --identity-only
python3 -B scripts/r926_release_manifest.py --check
python3 -B scripts/r967_semantic_identity.py
python3 -B scripts/r967_semantic_identity.py --check
python3 -B scripts/r967_semantic_identity.py --self-test
python3 -B scripts/verify_catalog_assets_cp12.py --check
python3 -B - <<'PY'
import unittest
if not __debug__:
    raise SystemExit("Python assertions disabled")
for name, minimum in (("test_upgrade_identity.py",11), ("test_build_inputs.py",2)):
    tests = unittest.defaultTestLoader.discover("tools/rev35", pattern=name)
    count = tests.countTestCases()
    result = unittest.TextTestRunner(verbosity=2).run(tests)
    if (count < minimum or result.testsRun != count or not result.wasSuccessful()
            or result.skipped or result.expectedFailures or result.unexpectedSuccesses):
        raise SystemExit("Incomplete host suite: "+name)
PY
test -z "$(git status --porcelain)"
```

**已复现的空跑。** [test_build_inputs.py 第 17–81 行](https://github.com/gtt46461-star/starcore-public-build/blob/156e0ce6ed4a89c03b70b110720f8192f6db5b19/tools/rev35/test_build_inputs.py#L17-L81) 定义两个测试，直接运行该文件返回 0 却没有执行任何一例。本轮用 422 原始脚本、清单、波次及三份 R997 输入在隔离副本按测试发现方式跑通 11 个升级身份测试和 2 个构建输入测试。R997 历史账 1,832 项中 1,770 项“未检查”、62 项“已修改待验证”，只核原件保留，禁止将这些字段直接显示为当前版本能力状态。新增工单必须登记到另一本账，按实测消费者和产物回填。

同时扩展 `app/src/test/java/com/ethk3/novaonepro/UpgradeIdentity35Test.java`、`tools/rev35/test_upgrade_identity.py`，覆盖实际前版同号、旧号、错包名、错签名、旧 DEX、多 DEX 混入旧常量、错库版本、错清单及构建角色混用的拒绝路径。保留既有 421/422 用例。所有失败须给出可定位原因，禁止靠删除断言、清空旧数据或改测试下界通过。

## 3　分开构建与签收

### 3.1　先排除旧流水线的冲突

[签发分支 construction/r27-20261028 的工作流](https://github.com/gtt46461-star/starcore-public-build/blob/5f6253ae2fd90ad581e2473606a6e68976149eea/.github/workflows/build-apk.yml#L502-L625) 与应用树中的同名文件不同。该签发作业第 545–550 行要求已批准的源分支祖先关系，第 601 行要求该批批准的源提交，第 619 行只接收 ACTIVE。旧 [B11 批准记录](https://github.com/gtt46461-star/starcore-public-build/blob/c8d179800de9de678ed52ef229d32fbc160cdc6b/construction/execution/R344_REV4/B11/authorized-source.json) 锁定 80ed1895caee6cfc0b10b8fc004788580e2a88eb、577311293。[已签账](https://github.com/gtt46461-star/starcore-public-build/blob/c8d179800de9de678ed52ef229d32fbc160cdc6b/construction/execution/R344_REV4/EXECUTION_LEDGER.json) 的 B00–B11 均为 SIGNED_ENGINEERING_ACCEPTED。应用 [build_identity.py 第 106–122 行](https://github.com/gtt46461-star/starcore-public-build/blob/156e0ce6ed4a89c03b70b110720f8192f6db5b19/tools/r344/build_identity.py#L106-L122) 对含 `release/vivo293_repair.json` 的后续版本要求正是这份已签账和无活动批。直接重跑旧 B11 作业无法同时满足这些条件。旧任务还有发布步骤，不可作为本次自动构建入口。

**S00.1 建立新候选的受控作业契约，S07.3 冻结，S08 只执行已审定作业。** 在隔离整合树实现并测试 `tools/rev36/verify_candidate.py`，由独立受控签发树新增 `.github/workflows/rev36-release.yml` 并审定脚本摘要。签发树只在有相应权限时更新。在此之前可离线生成作业文件、运行输入校验和反例。不得修改在建工作流、重开已签 B11、直接允许任意分支使用签名或用候选代码自行批准自己的身份。

|步骤|需落地的控制及失败出口|
|---|---|
|核定来源|审批原件单独存放，固定仓库、允许的整合引用、候选提交与树、方案提交及 SHA256SUMS 摘要、已审定控制脚本、版本和上界来源、证书摘要、原批和 W 证据索引、是否允许交付。控制脚本独立比对实际检出、批准引用的祖先关系、审定差异及清洁状态。任何不一致在注入签名之前终止该作业。|
|继承|按已验的 422 输入恢复外部 R344 计划 7ae8bdc059bfc80d9abe71d00a57f677cdccf7b6 与账本 c8d179800de9de678ed52ef229d32fbc160cdc6b，恢复旧计划和 211 基线。照旧执行 `execution_binding` 的后继版本路径，核 293 的原签收、前置版本、策略及祖先。Rev36 施工账和审批单独绑定本次候选，禁止把 Rev36 提交传给 Rev24 的 PLAN_COMMIT。|
|岗位隔离|独立作业执行无正式凭证的编译与测试、受控 Overlay 演练、签名 Release、隔离模拟器验收、私有归档。签名只在批准的专用作业使用，模拟器只取已验安装包和受控夹具。构建作业无发布步骤，上传外部渠道另核授权。每个作业只消费匹配本次提交及摘要的原件。|
|返回结果|提交不符、错角色、历史账被改、未运行测试、缺 W 原件、换签、低版本、缺升级数据各作一例反向回归。代码或接入错误写 FAILED 并修复。真实外部原件、签发权限或授权缺失只挂受影响的交付项，写 EXTERNAL_PENDING，保留已完成产物、缺件名称、恢复入口和输入摘要，不空转。|

### 3.2　三个构建角色

每个全新正式副本先按 [实物复核](apk.md) 在 Gradle 前复核 R967，再执行下列正式入口。签发后用该附录独立校验实物。版本、证书和审批来源与此文相同。

**CI 准备。** 将审核过的候选 commit、tree 与测试脚本 commit 分开锁定并逐项比对。以 `tools/rev35/clocked_android.sh` 第 1–52 行与 `tools/r342/ci_plan_inputs.sh` 为现有输入契约，恢复历代封存计划、`release/r33_plan_binding.json`、独立 R344 账本和校验过的 SDK 依赖。历史脚本限定 GitHub Actions 环境、分支及事件。后续建立候选专用验证作业，明确新来源和可信脚本，保留祖先关系、清洁度、输入摘要及身份检查。不可伪造事件变量、复用旧成功结果或更改在建作业。下列片段均在输入已恢复的应用根目录运行，三个角色使用各自干净副本和隔离环境。

1. **隔离测试。** 不提供正式签名材料、接口密钥及 W 凭证。构建测试 APK，在一次性 API 34/35 模拟器分别执行原回归及 S01–S07 新增用例。保留既有离线、无外部动作限制。

```bash
bash gradlew --no-daemon --max-workers=2 --no-build-cache \
  -Pr24Inspection=true -Pr30Instrumentation=true \
  :app:assembleInspection :app:assembleInspectionAndroidTest
```

2. **原签名覆盖验证。** 仅在授权签名环境执行。按 `tools/r344/overlay_identity24.py` 第 28–56 行绑定源提交、源树、计划、发行清单摘要及固定证书，不带 W 绑定。隔离模拟器先安装已验证的同包名前版，再带数据覆盖，完成第 4 节。Overlay 记录固定为不可发布，不能充当 W 前序凭证。

```bash
bash gradlew --no-daemon --max-workers=2 --no-build-cache \
  -Pr24Overlay=true -Pr30Instrumentation=true \
  :app:assembleOverlay :app:assembleOverlayAndroidTest
```

3. **正式候选。** 按 `app/build.gradle` 第 158–185、223–250、487–509 行与 `tools/r344/build_identity.py` 第 370–395 行使用原签名、原接口配置和独立发布绑定。签名凭证只由获准的独立受控作业沿用原机制注入。禁止输出环境变量全集、口令、签名文件、密钥片段或未脱敏日志。现有 W10 路径按 `tools/r344/wave_identity24.py` 第 86–123 行验证 W01–W09 原件、发布回读和父锁。若既有发布槽位已封存，必须接续获准的新发布绑定，禁止覆写历史或以 S08 冒领 W10。缺签名或绑定时保留已过的测试，明确列出正式包缺项。

下列命令复用应用树 `.github/workflows/build-apk.yml` 第 484–518 行的构建步骤和 `tools/r33/run_release_build.py` 第 48–114 行。前者只用作步骤参考。受控作业需预先准备可信的预期证书摘要及外部临时目录。正式构建入口同时构建 Release、Debug 和 DebugAndroidTest，后两者仅用于验证。独立复核只认唯一 Release APK。运行前在单独准备步骤把 `PLAN_REPO` 指向只读 Rev24 方案检出 932a83f347b49353f8639c205fcf583885ea9213，保持 Rev10–24 目录同级。把 `EVIDENCE` 指向仓外本次专用证据目录，先从受控证据库按原始布局恢复 W01–W09 所有凭证、引用产物及已发布锁，核历史只读。W10 只在确认尚未封存且已获本次使用批准时准备。原件缺失不得靠新建空账补齐。具体恢复后执行如下片段，固定变量和构建在同一 Bash 进程进行。

```bash
set -euo pipefail
umask 077
: "${PLAN_REPO:?}" "${EVIDENCE:?}" "${R344_PLAN:?}" "${R344_LEDGER:?}"
: "${STARCORE_R33_PLAN_ROOT:?}" "${STARCORE_FIELD211_PLAN_ROOT:?}"
export APP="$(pwd -P)" ANDROID_BUILD_TOOLS="${ANDROID_HOME:?}/build-tools/36.0.0"
export W=W10
for wave in W{01..09}; do
  for item in candidate.json changes.json candidate.lock.json receipt.json published.lock.json; do
    test -s "$EVIDENCE/$wave/$item"
  done
done
test ! -e "$EVIDENCE/W10/published.lock.json"
test ! -e "$EVIDENCE/W10/candidate.lock.json"
source "$APP/tools/r344/wave_inputs.sh"
test -s "$STARCORE_W_BINDING"
```

`wave_inputs.sh` 只生成外部绑定。随后 `wave_identity24.py` 校验 45 个前置文件、W09 的发布锁与前置版本，并调用原 `wave24.py published W09` 核查全部九批的签名和下载回读，再复核输入未变。该调用要求全部旧锁已存在。若本候选已有匹配的 W10 候选锁，直接从已冻结原件继续交付验收，禁止重新构建并覆盖锁；不同候选或已发布的 W10 必须取得获准的后继发行契约。未查到历史锁的状态一律记未知，不能认定未占用。

```bash
set -euo pipefail
umask 077
test -z "$(git status --porcelain)"
test ! -e "${RUNNER_TEMP:?}/build"
python3 -B tools/r33/run_release_build.py --repo "$PWD" \
  --r342-plan "${STARCORE_R342_PLAN_ROOT:?}" --out "$RUNNER_TEMP/build"
bash gradlew --no-daemon --max-workers=4 :app:lintRelease
shopt -s nullglob
apks=(app/build/outputs/apk/release/*.apk)
test "${#apks[@]}" -eq 1
apk="${apks[0]}"
sdk="${ANDROID_HOME:?}/build-tools/36.0.0"
"$sdk/apksigner" verify --verbose --print-certs "$apk" > "$RUNNER_TEMP/build/certs.txt"
"$sdk/aapt2" dump badging "$apk" > "$RUNNER_TEMP/build/badging.txt"
python3 -B tools/r344/verify_dex_version24.py "$apk" release/release_manifest.json
sha=$(sha256sum "$apk" | cut -d' ' -f1)
jq -e --arg s "$(git rev-parse HEAD)" --arg t "$(git rev-parse 'HEAD^{tree}')" \
  --arg a "$sha" --arg run "${GITHUB_RUN_ID:?}" --slurpfile w "$STARCORE_W_BINDING" \
  '.schema=="STARCORE_R33_4_RELEASE_BUILD_1" and .gradleRelease=="PASS" and
   .sourceClean==true and .sourceCleanBeforeBuild==true and
   .sourceUnchangedDuringBuild==true and .sourceCommit==$s and .sourceTree==$t
   and .exitCode==0 and .wrapperExitCode==0 and .apkSha256==$a
   and (.ciRun|tostring)==$run and .postDeliveryRepair.versionCode==577311293
   and ($w|length)==1 and .repairWaveR344==$w[0] and .repairWaveR344.repairWave=="W10"' "$RUNNER_TEMP/build/CI_BUILD_RECEIPT.json"
test -z "$(git status --porcelain)"
```

独立从最终 APK 读取 `assets/diagnostics/build-identity-r31.json`、`build-identity-r334.json` 和 `construction-rev35.json`，与外部控制凭证逐个核对提交、树、清洁状态、W 绑定、前版身份、发行清单和角色。前两件使用 source_commit、source_tree，第三件使用 sourceCommit、sourceTree 及 role=W_CANDIDATE。保留 R997 旧档，新增本次方案与测试证据置于独立索引。按 `app/build.gradle` 第 84–86、412–421 行，单独执行 lint 时不属于请求打包 Release 的任务。禁止用 lint 后生成目录内的角色代替 APK 内嵌身份。另存 lint XML、返回码及摘要。核构建日志原件与 CI_BUILD_RECEIPT 的 gradleLogSha256 相同。

独立比对 `certs.txt` 内唯一签署者的证书 SHA-256 与 `tools/r33/run_release_build.py` 的 `EXPECTED_CERT` 及前版已验签 APK，必须三者一致。核对 `badging.txt` 包名、版本码、版本名、SDK 与非调试属性。禁止用包自身提供的证书作为唯一信任来源。以最终签名原字节在一次性模拟器完成启动、保数据覆盖和本方案关键路径，核对所安装 APK 的摘要。严禁用隔离包或 Overlay 的结果替代。不得把签名环境内其他产物一并分发。

## 4　同库升级与回退

1. **升级前。** 先在受控副本保存前版 APK 摘要、签名、版本、最后已结期、未结清单、唯一动作数、反馈游标、模型与配置摘要。在无写入的维护窗口制作一致性备份并试恢复。存在 WAL 时确认已安全合并，或以同一静止时点保存数据库及所需侧文件。旧 `DatabaseBackupEngine.java` 第 31–90 行校验主文件，恢复时清理侧文件。单独复制活跃数据库不能证明 WAL 已纳入。严禁将设备数据库打入交付包。
2. **同库 36。** `scripts/r926_release_manifest.py` 第 51–52 行要求 36。覆盖安装时不依赖 `onUpgrade` 被调用。新表、索引和必要列由主文指定域的唯一迁移程序拥有，安装、旧库补齐和中断重试共用同一路径。参照 `DbHelper.java` 第 208–249、389–391、7352–7388 行和 `SchemaDomainCoordinatorR926.java` 第 84–110 行。新域独立登记版本、预期结构、迁移步骤、指纹和完成状态，禁止改旧域印记冒充迁移完成。先校验前置结构，事务内增量建表，回读验证后提交，再冷开核验。冲突、残缺日志、磁盘不足、忙锁时保持旧数据，隔离未就绪的新路径并记录可恢复错误。不得每次打开全库修复。
3. **测试矩阵。** 分别覆盖空库首次创建、带未结和历史的前版库、同版本重复打开、迁移中断后重试、写入拒绝与恢复、空间不足、重复回执、并发重启。保存前后 `PRAGMA user_version`、`PRAGMA quick_check`、`PRAGMA foreign_key_check`、关键表列与索引、历史行摘要和新增迁移日志。要求版本 36，完整性返回 ok，无新增外键异常，旧期号、原票、命中和结算证据不被回写；同一未结、同一修订只结算一次。同一反馈可在确认丢失后重投，按消费者和修订计，净生效一次。
4. **回退演练。** 触发条件包括签名或身份漂移、启动失败、结构验收失败、历史变化、重复结算、旧功能退化。发布前直接扣留失败包。已部署时先停用新增路径，隔离其写入，保留原流程和待结责任。若需撤代码，在已验前版逻辑上制作同签且版本码更高的兼容修复包，保留可忽略的新表。不得强制降级或卸载清库。`DbHelper.onDowngrade` 第 307–310 行明确拒绝降库。只有在核实无新增有效记录或已完整保全并验证增量重放后，才能走受控备份恢复。恢复后复查上述全部不变量并记录差异。旧 `construction/ROLLBACK_PLAN.md` 只适用于其 R957 历史场景。

## 5　交付结论分栏

**只对相同字节签收。** 在隔离 API 34、35 上各做前版直升和完整冷启、可判定的离线结算路径、报告回读。被测前版清单包含已取得且校验过的最近正式版及最近覆盖版，缺哪版就列哪版未测。使用全新离线模拟器分别跑不同路径，已装前版的升级段只用 `adb install -r`，不可清数据。按原前版脚本补 294 直升、294→414→本次及可取回的 422→本次回归。不能把合成数据计入真实命中。非空升级过程中明确比较原库标识、应用 UID、历史逐行摘要、原未结转已结和净更新数、首屏与第二次冷启、已安装 APK 字节、导出包二次回读。正式包不嵌调试接口和被测开关，独立测试工具与正式 APK 分开。

**候选锁与发布回读。** 工单 `candidate.json` 与历史 `$EVIDENCE/W10/candidate.json` 置于不同目录，前者只引用后者及其摘要。由原受控采集器保留完整候选、差异、同版本原始用例与独立读写证据，复核 Rev24 `CHECKS.md` 规定的四路联合检查。原件齐备且批准锁定候选后，在外部证据副本执行下列命令，记录原始返回值及生成的候选锁摘要。该程序可写锁，禁止拿来试探缺件或写入历史原件库。

```bash
set -euo pipefail
audit="$PLAN_REPO/construction/plans/STARCORE_R34_4_FIELD294_REV24/tools/wave24.py"
args=(--source "$APP" --evidence "$EVIDENCE" --plan-repo "$PLAN_REPO"
      --plan-commit "$PLAN_COMMIT" --build-tools "$ANDROID_BUILD_TOOLS")
if [[ -n "${R24_FIELD_DIR:-}" ]]; then args+=(--field-dir "$R24_FIELD_DIR"); fi
python3 -I -B "$audit" candidate W10 "${args[@]}"
test -s "$EVIDENCE/W10/candidate.lock.json"
```

未获分发授权时停在正式候选私有交付，发布状态记未发布。获准且实际发布、重新下载、核对原件和生成 `receipt.json` 后才执行相同环境下的 `python3 -I -B "$audit" published W10 "${args[@]}"`。核本次 `published.lock.json`、独立远端交付记录和 APK/安装 ZIP 摘要，不以本地重验代替真实下载。

S08 的签收单列出候选提交和树、计划和模型摘要、版本来源、各测试命令及返回码、运行与任务编号、原签名核验、唯一正式 APK 和 SHA-256、只含该 APK 及校验或安装说明的安装 ZIP、源码和相对基线的变更、可恢复历史、构建回执、脱敏测试证据、模拟器升级及回退结果、未完成项。对照 `tools/r342/release_delivery.py` 的源码包、Git bundle、工程证据和 APK 绑定。只有获得分发授权后才发布，发布后下载原件复核摘要并单列回读状态。禁止将运行中的其他施工任务的结果挪作本批凭证。

**工程交付、对外发布、真机实测与长期效果分别记录。** 满足主文和本节的工程检查即可完成工程交付。真机验证可选，未做写“未测”。长期表现单独观察，未验证写“未证实”。两者均不作为工程完工前置条件，工程通过也不自动推导任何效果结论。
