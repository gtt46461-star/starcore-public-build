# S08　正式 APK 实物复核

本节补足 [发布附录](release.md) 第 3、5 节。沿用 422 原系列与 W10，审批、分配版本、APK 检查、带数据升级、发布回读分别签收。以下命令只适用于获准的隔离构建和复核作业。任务进行中不改原作业、账本或发布锁。

## 防止全新工作副本在打包前失败

1. 对每个独立副本按原流程恢复历史提交、计划、R344 的已签账及 SDK。应用检出需可查祖先及历史对象。检查 `tools/r342/ci_plan_inputs.sh` 和 `tools/rev35/clocked_android.sh` 的 inputs 步骤。它们写入 `GITHUB_ENV` 的变量在后续步骤使用。不要在同一 shell 刚写完该文件就假定已生效。签发控制器先核源码审批、实际提交和树、脚本与计划摘要、已审差异、前序及 W 链，禁止使用待签代码自批。受控环境保留干净副本，不带本地旧构建目录或 `STARCORE_SOURCE_RECEIPT`。
2. **每个全新正式副本都要在构建前核对 R967。** `tools/r33/run_release_build.py` 在启动 Gradle 前执行 `build_identity`。它经 `tools/r33/verify_plan_binding.py` 调用 `tools/r344/build_identity.py` 第 177 行，直接读取下列文件。422 已跟踪该文件及对应生成 Java。S07.3 若有语义变更，先在整合树更新受管输出并审核入候选。下方在 S08 仅重生成比对，出现任何受管差异都拒绝并回到 S07.3。若先执行 clean 删除生成物，须恢复同一冻结输入并验证，不能等 Gradle 的 preBuild。在恢复历史输入后、加载签名材料前，在应用根目录运行下段。比对受控冻结时保存的 `training_rule_sha256`，同一训练身份需贯穿清单、成包和 CI。
3. 正式包的签名及接口配置沿用既有受控注入。Android 任务读取的环境变量必须实际导出到子进程。每个角色使用单独的作业。下段只查公开路径和身份，不打印敏感输入。

```bash
set -euo pipefail
umask 077
: "${STARCORE_R33_PLAN_ROOT:?}" "${STARCORE_R34_PLAN_ROOT:?}" "${STARCORE_R341_PLAN_ROOT:?}" "${STARCORE_R342_PLAN_ROOT:?}"
: "${STARCORE_FIELD173_PLAN_ROOT:?}" "${STARCORE_FIELD211_PLAN_ROOT:?}" "${R344_PLAN:?}" "${R344_LEDGER:?}"
export STARCORE_R33_PLAN_ROOT STARCORE_R34_PLAN_ROOT STARCORE_R341_PLAN_ROOT STARCORE_R342_PLAN_ROOT
export STARCORE_FIELD173_PLAN_ROOT STARCORE_FIELD211_PLAN_ROOT R344_PLAN R344_LEDGER
test -z "${STARCORE_SOURCE_RECEIPT:-}"
test -x ./gradlew
test -z "$(git status --porcelain --untracked-files=all)"
python3 -B scripts/r926_release_manifest.py --check
python3 -B scripts/r967_semantic_identity.py
python3 -B scripts/r967_semantic_identity.py --check
test -s app/build/generated/r967/semantic_manifest.json
jq -e --arg t "${APPROVED_TRAINING_SHA256:?}" '.training_rule_sha256==$t' app/build/generated/r967/semantic_manifest.json
test -z "$(git status --porcelain --untracked-files=all)"
```

仅 Overlay 作业按 `tools/r344/overlay_identity24.py` 导出 `R24_OVERLAY_SOURCE`、`R24_OVERLAY_TREE`、`R24_OVERLAY_PLAN`、`R24_OVERLAY_MANIFEST` 和 `R13_EXPECTED_CERT_SHA256`。依次取审批的应用提交、树、下文 Rev24 固定提交、发行清单字节摘要、固定原证书摘要。该作业禁带 `W`、`STARCORE_W_BINDING`、`PARENT_LOCK_SUM`。正式作业独立执行发布附录的 W 准备、受控构建、lint 和 DEX 复核。Rev24 计划固定为 `932a83f347b49353f8639c205fcf583885ea9213`。W10 已占用或原件不齐按附录处理。禁止用 Overlay、Debug、Inspection 或改名包填空。

## 独立核验输入

复核机使用可信 Linux、Python 3.12、JDK 17 和原装 Android Build Tools 36.0.0，只读挂载原件，无签名凭证。先在控制端核对工作流来源、审批单及实际作业编号，固定经审定版本的脚本和运行镜像。独立受控作业从批准记录、版本账、前版归档、W09 完整回读和工具镜像出具一个 JSON 对象。文件和文件的预期 SHA-256 分开传入。摘要取独立的只读审批记录，不能现算待验文件的摘要当预期值，不能从候选目录、APK 或构建回执倒填。禁止为跑通脚本伪造来源。

|JSON 字段|类型与来源|
|---|---|
|schema、certificateSha256|字符串 `STARCORE_S08_APK_PINS_1` 和固定公证书 SHA-256 `d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7`。与受控历史 `tools/r33/run_release_build.py` 的 EXPECTED_CERT 及 `tools/rev35/verify_overlay35.py` 的 CERT 对照|
|sourceCommit、sourceTree、planCommit、controllerCommit|应用提交、应用树、本施工方案提交、签发控制提交的 40 位小写 Git ID。控制提交由独立作业对照 CI 平台原件核准|
|planSealSha256、manifestSha256、trainingRuleSha256|当前方案 SHA256SUMS 的原字节摘要、冻结提交中 release/release_manifest.json 原字节摘要、复核后的 R967 训练规则摘要|
|w09LockSha256、ciRun|原链 W09/published.lock.json 的原字节摘要、受控签发运行号的十进制字符串。控制端另核作业号、尝试序号、W01–W09 全链和 W10 占用状态|
|versionCode、versionCeilings|批准的九位整数、分配本号之前核实的五项版本上界对象。键固定为 source、overlay、release、reserved、installed，各值为整数，覆盖接续源码、覆盖版、正式版、其他预留、可核安装凭证。source 至少 577311422。仅在核实无其他预留或无安装凭证时，相应项可填 0 并在版本账记录范围。未知的发布或占号状态不得填零放行。候选号严格大于五项最大值，主回执 previousMax 等于该最大值|
|previousVersion、previousSha256|本次升级路径的真实前版整数版本和归档 APK 的 SHA-256。按每个取得的前版分别核验，不能由包自报。422 覆盖任务的历史摘要可用于比对，但仅有日志无法代替 APK 原件|
|tools|三个固定键 `apksigner`、`lib/apksigner.jar`、`aapt2`，分别填受控 SDK 镜像中对应普通文件的 SHA-256。所有 SHA-256 均为 64 位小写十六进制|

## 验收顺序

1. 按 [签收要求](acceptance.md) 生成 S08.1 的 `candidate.json`，先作为待复核原件冻结。其 `_execution.files` 必须绑定 `apkRef`、`manifestRef`、`ciRef`、`logRef` 对应的实际文件，保留原日志于私域。APK、旧包、SDK 和控制输入所在路径在验收过程中只读，前版、SDK 和审批文件置于工单目录外。使用一个新输出目录，按前版分开保存回读。以下环境变量为路径或控制端给定的摘要。PLAN_DIR 为本方案目录，WORK 为工单回执根目录。
2. 受控复核机先运行以下命令。退出 0 才接受这一项。任何其他返回值、超时、缺件、解析差异或 SDK 不兼容均停止该项，记录具体失败。不得直接消费已生成的 certs.txt、badging.txt 或手工 JSON 代替验证。单元测试仅覆盖解析和拒绝路径。

```bash
set -euo pipefail
umask 077
: "${PLAN_DIR:?}" "${WORK:?}" "${PINS:?}" "${APPROVED_PINS_SHA256:?}" "${PREVIOUS_APK:?}" "${ANDROID_BUILD_TOOLS:?}" "${RESULT_DIR:?}"
mkdir "$RESULT_DIR"
python3 -B "$PLAN_DIR/apk_test.py"
python3 -I -B "$PLAN_DIR/apk_check.py" --folder "$WORK" --previous "$PREVIOUS_APK" \
  --pins "$PINS" --pins-sha256 "$APPROVED_PINS_SHA256" --build-tools "$ANDROID_BUILD_TOOLS" \
  > "$RESULT_DIR/offline.json"
jq -e '.scope=="OFFLINE_APK_ONLY"' "$RESULT_DIR/offline.json"
sha256sum "$RESULT_DIR/offline.json"
```

3. 脚本直接对两份 APK 调用 apksigner，检查默认范围以及 API 21、24、28、33、35 的唯一原签名。用 aapt2 读取编译后的清单，核包名、前版号、候选版本码与名称、SDK 21/28/36、非调试、非测试、单包。读取所有 DEX 的版本标签、三种 ABI 的板引擎文件头、R31/R334/R342、Rev35、R997 历史附件、W10 绑定和 CI 日志摘要。脚本无模拟验签入口。签名通过仍需实装，库文件头和版本标签不能证明功能正确。
4. 在授权的离线模拟器按发布附录完成正式字节带数据升级、冷启、回退与报告回读。复核 S08.1 后，S08.2 的 delivery.json 增加非空、去重的 apkCheckRefs 数组，每个前版原件一条相对路径。受控版本账独立核齐应验的前版。其 `_execution.files` 加入每次 offline.json 的相对路径与摘要，记录其 candidateSha256、apkSha256、pinsSha256 与实际原件一致。该输出不回填 S08.1，避免文件摘要循环。对最终交付字节重新执行本检查及 close_check.py，核唯一安装包、前 28 单、源码及 Git 历史。仅结构核账时 `signatureVerified=false` 维持不变。独立验证结果的范围限于 APK，审批来源、未取得的前版、实际升级、分发授权和远端回读须分别留证。
5. 在受控复核机另测前版原件被替换、异签名、同号、错包名、过期 W09、第三方替换 SDK、Overlay 冒充正式包、ZIP 内 APK 不同等反例。保留真实拒绝原因。未做实物测试的项保持待验。版本分支、W 绑定或工具输出契约发生变化时，先更新审批、验收器与反例再冻结。
