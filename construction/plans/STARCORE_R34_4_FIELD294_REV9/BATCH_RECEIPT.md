# 逐批收据与失败处置

每一批分别交付本批代码、签名 APK、工程原件和前序签收。原工程测试及发布原件继续按原格式写入。W01 在已有回执旁加一层薄索引，使用下列字段引用旧原件。各批从普通应用入口采集，按系统权限可使用工程设备、外置隔离数据源和签名构建。保留工程、294 真机与施工后手机这三个数据域。

| 内容 | 索引记录与读回 |
|---|---|
| 发行身份 | `identity={wave,source,apk,signer,version}`。source 为施工源码提交，apk 与 signer 是实测 SHA-256，version 是 Android versionCode。`apk={path,sha256}` 指向实际包。W01 的 previous.source 用本方案审计基线 296，另存实际开工 HEAD 与基线之间的差异。W02 起 previous 带上一批 source、receiptSha256。 |
| 本批卡 | cards 每行有 id、producer、consumer、negative。三项均为 {path,sha256}，指向 UTF-8 JSON 观测记录。记录含 identity、id、kind、entry（实际方法）、run、objectKey、raw={path,sha256}。生产者必须记录 outcome=ACCEPTED，独立消费者必须记录 outcome=READ_BACK。两端各存 valueHash，表示同一业务对象规范化后的摘要；须同场景、同键同值、两端实际读回。拒绝例另存 outcome=REJECTED、非空 reason 与独立原件。 |
| 保全 | preservation 的 before_export、after_export、user_saved_zip、repeat_export、upgrade_readback 各指向包含 identity、kind、result、raw 的结果。before_export 的 identity 标记本批验收工作，实际旧版本从该次导出 ZIP 的 verifiedInstallationR341、实际 APK 字节和覆盖安装观测三方核对，按 [保全规程](PRESERVATION.md) 独立对比原件。用户另存的 ZIP 要有真实提供程序的重开、CRC 和成员摘要，不能复用应用缓存路径。 |
| 现场状态 | fieldStatus=AWAITING_NEW_REPORT 或 SEPARATE_FIELD_EVIDENCE。后者须在私有取证目录提供 fieldEvidence={archive:{path,sha256},definition,observationWindow}；其独立报告须与本批源码、APK、签名和 versionCode 匹配，且有不同于三个工程导出的 jobId。通过 --field-report 提供工程包目录以外、从用户原始提交独立取得的文件；逐字节比内卷。采集设备及来源仍须由收件来源独立确认。没有自然未来和手机长时窗时继续可签工程交付，现场栏保持待证。 |

## 覆盖安装与原菜单导出的五份原件

在工程设备原菜单生成紧凑报告。每份 ZIP 使用直接可解压、含 ARCHIVE_MANIFEST.jsonl 的原始内卷；平台若外面再包一层 index 或分卷，另留交付原件及重新组装的摘要，提交给本工具的是验证后的同一内卷。报告校验覆盖内卷全部成员长度、SHA 和解压 CRC，重开 source-manifest.json、R31_SEMANTIC_RECEIPT.json 得出执行 APK、实际安装版本、源码、签名、job、快照。Rev9 直接重开包内归档 header.report_id、footer.members/evidence_complete、原 96 个非连续检查 ID，以及每项 execution_state/domain_outcome 与两份分类合计。业务失败、读取错误据实保留。before_export 可以是 294 的 85 项执行、11 项读取错误；W01 修好的检查在当批专项正常场景须按本卡目标验收，故障注入仍应如实报错。报告内容完整性和算法成功率分别判定。

1. before_export、after_export、repeat_export 各在该项 JSON 内附 archive 的相对路径与 SHA。每项 raw 指向本次导出事件的规范化 JSON，含 operation（对应本项）、jobId、apkSha256、archiveSha256、eventOriginal={path,sha256}。eventOriginal 指从原运行中读出的该 job 的独立事件，例如已持久化的发布指针、通知或 UI 驱动采集的具体生成记录。不得复用另一 job 的事件。前版一次，当批版至少两次独立新建，三份均从原菜单生成 DIAGNOSTIC、对应同一 r341SqlObservationScope.databaseIdentity，且与覆盖安装行证据中的数据库身份相等。三份 job 不同，按 rawPayloadCoverageR341.snapshotCapturedAt 的实际毫秒值严格递增。此例在同台工程设备、同库、稳定时钟下串行执行；若时钟跳变，保留首次失败，再在工程环境重跑同一用例。这个比较只用于工程覆盖序列，独立现场报告不需与工程时钟比先后；同次重复点击只恢复原 job，不算第二次导出。
2. 覆盖安装在同一设备、同一未清理应用数据上完成。W01 的 previous.source 固定为 296 审计起点，本批另存 predecessorApk={path,sha256}，指向**实测的上一可覆盖安装正式包**，例如核证的 294。不要拿 296 源码提交冒充旧安装版本。发布负责人将该 APK 核对到真实发布标签、构建回执及签名；若有更近签发的适用版本则记录实际选择依据。W02 开始，before_export 实测四元组必须等于 --previous 所指前批的 source、apk、signer、version；前批附带的实际 APK 与收据均从字节重验。
3. user_saved_zip 的 archive 指通过系统 DocumentsUI 选择并自 ContentProvider **独立重开**导出的文件；本批验证序列以 after_export 的 job 做保存对照。将重开所得字节写入单独的取证文件，不能重用应用私有 archive 路径。两份 SHA/长度应一致。raw 指原 SAF 回执，至少含 state=VERIFIED_READBACK、jobId、actualSha256、actualBytes、localReceiptDurable=true、destination=content://…。
4. upgrade_readback.raw 使用现有工程覆盖安装证据形状，必须有 beforeInstall/afterInstall（uid、versionCode、apkSha256）、databaseIdentity、tables。升级身份对比与前后报告一致；按生产 upgrade_readback.KEYS 的确切列检验身份、开奖、模型、证书、holdout 暴露、撤销的历史行，并检验 alpha 预算组。数据库身份恰 1 行；覆盖安装的非空工程场景至少有一组既有业务原件。其余表分别允许原有 0 行，包括尚无证书、暴露、撤销或 alpha 的正常旧库。前六表 originalRows>0 用 ORIGINAL_ROWS_READ_BACK、等于0用 NO_ORIGINAL_ROWS_IN_FIXTURE，missingRows 均为0。alpha 按 FAMILY_INITIAL_ALPHA_AND_MONOTONE_INDEX，originalRows 可为0、missingOrRegressed 为0。源快照和校验输出保存在工程证据。缺某类历史对象标“本库无样本”；相应能力另用既有隔离工程实例验证。不得为满足升级验收向用户库添加证书或其他业务行。
5. 五种保全回执的 raw 各自独立。工程数据及另附私有手机报告原件可以保存在内网取证目录；公开方案、公开 APK 或单批工程收据不必公开原数据库或手机报告。没有新自然报告填 AWAITING_NEW_REPORT，照常验工程交付。声明 SEPARATE_FIELD_EVIDENCE 时，独立原件须来自用户原始提交或经另行核验的手机保管来源，支持直接内卷、或带 index.json 的单 ZIP 外层封装；四份工程生成件换名或复制到包外仍属于工程数据。工具能验证所给文件与独立原件字节匹配，无法鉴定文件的提供者，来源不明时保留待证，不把另一份任意工程报告指定为原件。

## 本批签收与下一批开工

每批的“下一消费者”指**在本批 APK 已有正常代码路径中**能重新读取本卡产物的下一环。W04 用真实服务将本期结算投递到可重开的学习义务，不等待 W06 已训练出优胜模型。W06 用已有合法候选签快训与逐期开发跟跑，不等 W07 的新家族。W07 由本批产生的新子代经过已完工的 W06 训练路径回读，不以 W09 的自然证书作前置。W08 用隔离工程源及实际只读入口验证产消，W09 再验整套资格与主链授权。W10 才把这几段放在同一发行包重走。各卡原有验证目标、旧回归与拒绝样例仍需本批完成，普通读者未接上时不得拿下一批的计划文字替代。

在收据根加入 deliveryState，完成次序如下。

1. 工程阶段填 CANDIDATE_ONLY，省略 publishedReadback。本批正常入口、保全、卡内读回和工程签名先验，不需预知未来的下载时间或收据哈希；这份收据不能授权下一批。
2. 完成同一 SHA 的实际公开发行后，从公开地址重新下载 APK 和安装 ZIP。另写 PUBLISHED_READBACK 收据，与候选的工程原件和 APK 身份保持一致；publishedReadback 的 apk、installZip 各含 url、httpStatus、fetchedAt（下载完成时 UTC Unix 毫秒）及 file={path,sha256}。使用该仓库公开 release/download 或固定提交 raw.githubusercontent.com 地址，保留实际 CI 下载日志与对应发布资产 ID。下载 APK 为独立文件，ZIP 中唯一 APK 的字节必须与该批实装/签名包一致。文件须在本批私有取证目录中可回读；下载包可以包含安装说明。
3. 签发流程检查远程实际状态和发布后的下载，以预期前序 SHA 原子追加 W 账，保存发布阶段最终收据摘要。W02 起 --previous 必须是前批最终状态 PUBLISHED_READBACK；前批工程候选或失败记录不能替代。当批可完成独立工程签收，不等待下一批和手机自然报告。离线收据工具验证下载记录与实际保管的字节之间的关联，服务器是否真的发布、时间来源与先后顺序仍需原发布工作流读回核实。

每份 JSON 原件内引用的 raw 与索引里的所有路径均相对本批收据目录。施工方应按 W01 至当前批的顺序保留并验证各批原件，上一批收据旁的 APK 和各观察原件应仍可访问。先用下面第一条指令自测工具，再验证实际施工收据。第二、三条演示 W01 和 W02。

```sh
python3 -B tools/test_batch_receipt.py
python3 tools/check_batch_receipt.py /work/W01/receipt.json
python3 tools/check_batch_receipt.py /work/W02/receipt.json --previous /work/W01/receipt.json
python3 tools/check_batch_receipt.py /work/W02/receipt.json --previous /work/W01/receipt.json --android-build-tools "$ANDROID_HOME/build-tools/36.0.0"
```

自检在临时目录跑 9 个合法合成包和 50 个破坏例，覆盖卡号、读写身份、父批独立性、保全原件、冒充旧安装、同一 job 当作重复导出、SAF 复用缓存、APK 或 ZIP 字节错误、UID 变化、升级遗失数据以及错误标注现场。包含待新报告的 W01/W02、有开奖但无证书等可选历史对象的旧库、开奖为空而其他业务有保留数据的旧库，以及单独工程夹具构造的内卷/外封装“有现场索引”分支，均只用于测试签收器。已打包目录直接运行；也可 --plan 指定含 audit/repair_cards.json 的目录。

声明现场时另加参数，例如 --field-report /private/incoming/original-phone-report.zip；工程待后验时无需提供文件。前三条命令分别做自检、W01 关系核对、W02 含直接前批的关系核对。关系核对返回 RECEIPT_INTEGRITY_AND_JOINS_OK，未提供 Android 工具时 androidApkVerification=NOT_RUN。第四条演示真实发布签收用法；W01 同样可加 --android-build-tools。它调用可信 SDK 的 apksigner 验证签名、取证书 SHA，并由 aapt 独立读包名和 versionCode，与前后原报告和实际包 SHA 比对。必须获得 androidApkVerification=VERIFIED 后才有此项签包证据。W03 起按 W01—当前批逐个连续验，传一份前批收据只会重开直接前批及其工程原件。前批的独立手机附件可以继续私有归档；验证下一批无需取回前批的手机附件，也不会因此重签前批的现场结果。仍须从实际设备复核 UID/覆盖安装、采集来源和系统另存操作，在普通消费者处复跑，不以自填记录充作现场结果。

出现回归，记录最早断开的对象、来源版本、最后正常的生产者及首个失败的消费者；本批保留失败 APK 和原始失败。修正该批，重跑该卡、受影响上下游和全套报告保全。上批结果若在当前构建失效，把上批对应卡加入回归集合并重新验证后再签当前批。当前未签的 APK 保留为诊断交付，不能用作下一批已通过基线。用户设备遇故障走保数据的同签名更高版本修复。已上线数据迁移须通过新旧数据双读及断电恢复验证，严禁清库制造通过。

## 用原签历史 APK 验证 Android 工具接口

2026-12-07 从原 GitHub Release 重新下载 294，并从 Actions 工件 15974799928 的 field-296-signed.zip 读取候选 296。工具来自 Google 的 Android SDK Build-Tools 36.0.0 Linux 包，63,737,259 字节，下载后比对官方索引 SHA-1 `b0b6376977657e8ad9b969bacf4093601da2c6fb`，本地 SHA-256 为 `5d9ac77fb6ff43d9da518a337b4fcf8f9097113df531d99ccefe80ef7ce8250b`。[Google 工具索引](https://dl.google.com/android/repository/repository2-3.xml) · [294 发行记录](https://github.com/gtt46461-star/starcore-public-build/releases/tag/field-startup-577311294-8999f58fab1e) · [296 候选运行](https://github.com/gtt46461-star/starcore-public-build/actions/runs/47619764818)

| 原件 | 字节 | 包名 | 实测 versionCode | 实测 APK SHA-256 |
|---|---:|---|---:|---|
| 294 已发布 APK | 30,089,216 | com.starcore.research.r13 | 577311294 | `4801b5db8315d55b284a1cb25765ed7040975f3bf51c08275c98270cfcd003be` |
| 296 已签候选 APK | 30,090,687 | com.starcore.research.r13 | 577311296 | `e2afdd0be34339754710773533933dc08bde7db537c012748b45ab7e5e138a47` |

使用 `apksigner verify --verbose --print-certs` 与 `aapt dump badging` 对每个 APK 分别执行。两包均返回 0，均为同一签名者，其证书 SHA-256 为 `d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7`，v1 与 v2 通过，v3、v3.1、v4 均未使用。同一实物再经本版 verify_android 函数读取，两个精确版本均通过；故意对 296 传入 294 版本号或全零证书摘要，两项均拒绝。294 的签包及安装身份也与本次手机报告的 verifiedInstallationR341 一致。296 的运行状态仍按 [候选工程原件](CANDIDATE_296.md) 登记。W01—W10 各批需要在其自己的候选 APK、发布下载件和工程/手机报告上分别验收。

证书主体的自报名称含 CI TEMPORARY KEY。上述比对确认的是当前已发布294与候选296的 Android 签名/覆盖身份连续性，证书名称本身不证明其他发行渠道的身份。
