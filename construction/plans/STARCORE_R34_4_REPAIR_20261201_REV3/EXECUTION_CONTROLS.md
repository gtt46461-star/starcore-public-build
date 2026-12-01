# 8项执行控制详细卡

原46业务卡与R344-043-S01分开登记；这8项控制约束每批实际执行，不冒充8项产品已修功能。

## CTRL-01 · 上批真实签收后才能开始下一批

适用：B01-B11。

原因：原方案允许受阻时继续独立后续工程，版本推进只验证binding顺序，未强制前批签名原件和发布读回已验收。用户已要求严格串行。

涉及文件：`tools/r344/prepare_field_batch.py`, `tools/r342/ci_candidate_tests.py`, `.github/workflows/build-apk.yml`, `tools/batch_guard.py`。

处理：
- 在版本准备前核唯一外部ledger、活动批次、前批签收hash和source祖先。
- 当前源码构建的签名原件完整核验后才能check；发布后真实下载重开通过才能accept。
- 失败只block当前批，并记录具体原因、证据、下一命令；不得切换后批改业务。

正验收：B00继承后只能begin B01，B01接受后才能B02；同批失败可block/resume且证据历史不丢。

反验收：跳批、两个ACTIVE、手改前批签收、缺发布读回必须拒绝。

## CTRL-02 · 候选只按本批最小差异合入累计源码

适用：B01-B11。

原因：候选分支与交付源分叉；后分支继承前批或别批改动。分支绿色不证明代码进入APK。

涉及文件：`tools/batch_guard.py`, `FILE_MODIFICATION_MATRIX.md`, `SOURCE_ANCHORS_222.json`, `CANDIDATE_INTEGRATION.md`。

处理：
- 以本批之前的最后签收source为diff基线；每个变更文件映射本批卡和原因。
- 共享文件逐方法三方对比，保留当前有效改动；候选patch先核before hash及git apply --check。
- 新增必要文件先在本批白名单/方法矩阵登记并审查；不使用force/reject/整文件覆盖。

正验收：最终source包含本批必要方法改动及可达调用；受影响旧能力回归保持。

反验收：把B06预算修复随B09候选整branch带入、旧文件覆盖、新增无卡文件或删除成熟文件应被拦截。

人工审查边界：文件白名单不能理解代码意图；必须审查每个diff hunk和生产入口，不能把人工review字段当自动语义证明。

## CTRL-03 · 本批runner和原件内容验收同时实现

适用：B01-B11。

原因：case_originals只支持B00/B01，后38卡runner未接入；单纯登记REGISTERED或hash不能证明内容通过。

涉及文件：`tools/r344/case_catalog.py`, `tools/r344/build_identity.py`, `tools/r342/ci_candidate_tests.py`, `tools/r342/release_delivery.py`。

处理：
- 本批每卡绑定真实host/native/签名Android执行器、输入、正反场景和原件集合。
- case_originals、signed_originals和case_catalog按本批合同显式分派；未知/未实现批次仍拒绝。
- 报告数量按各批真实场景声明，不能用B00 else 7泛化，也不能删旧升级/取消/分享断言。
- 发布前与accept时执行原release_delivery内容验证；其读取原归档并核signed_originals、catalog/runner seal与APK/source/run。

正验收：同一source/APK的本批全部cases由内容验证器实际复核通过，原始日志与native输出可读。

反验收：未注册runner、只写PASS、内容断言失败但hash正确、错源码或别批回执全部拒绝。

## CTRL-04 · 版本、源码、数据库、原签名和APK嵌入身份一致

适用：B01-B11。

原因：运输批次与修复批次同名、构建成功与整批接受混用，易将旧APK或不同branch证据当本批结果。

涉及文件：`release/release_manifest.json`, `release/field211_plan_binding.json`, `tools/r344/prepare_field_batch.py`, `tools/r344/build_identity.py`, `tools/r33/package_ci_candidate.py`, `tools/r342/release_delivery.py`。

处理：
- 保留旧封印和211基础报告身份；新增rev3执行政策hash与220报告hash独立绑定。
- 由原版本事务按最高已知版号推进；original signer、包名和数据库名保留。
- 用真实aapt/apksigner读候选APK，核source release元数据与嵌入身份，禁止构建中改源。
- schema不得低于上一签收版本；迁移在所属批有重入/保全证据。
- release/field211_execution_policy.json与CI_BUILD_RECEIPT、DELIVERY、build-identity的fieldExecutionR344一致；嵌入实际APK且由原封包owner读回。

正验收：最终source/tree、APK/版本/证书、runner、报告、发布读回互相一致。

反验收：旧APK改名、错证书、同版号、schema37回退36、错source/transport映射必须拒绝。

## CTRL-05 · 工程交付、用户报告和自然质量分层

适用：B01-B11。

原因：把施工方没有手机/未来样本当出包前置，会造成永远无法交付；反过来把工程成功当自然成功也会产生假完成。

涉及文件：`EXECUTION_POLICY.json`, `DELIVERY_AND_USER_REPORT_REVIEW.md`, `tools/r344/case_catalog.py`, `tools/r344/build_identity.py`。

处理：
- 签名工程验收完成即可交付APK并按序继续；USER_REPORT_PENDING与NOT_PROVEN分别保留。
- 收到用户报告后先核exact APK/source/snapshot再复核，不用220报告替222证明。
- 原PIT、冻结、证书、唯一DecisionGateEngine和SettlementEngine规则不放宽；独立DEV不依赖未获自然资格。
- 已签收批若被新报告推翻，固定旧ledger/acceptance及新报告原件，在最新合法累计源码建立有证据的新修订/revalidation周期；当前guard没有reopen命令，禁止手改旧状态冒充重验。

正验收：缺手机和自然未来样本时仍能完成适用工程门，交付诚实候选。

反验收：把fixture写成真机PASS、把自然待证写PROVEN、降低REAL门槛或捏造历史原件必须拒绝。

人工审查边界：运行资格代码必须由原正反测试和实际源码审查验证；合同字段不等于全程序形式化证明。

## CTRL-06 · 交付字节真实可读并保留未验项

适用：B01-B11。

原因：此前用户多次无法下载；上传/Actions有artifact不能等同已交付。

涉及文件：`tools/r342/release_delivery.py`, `tools/r341/publish_delivery_manifest.py`, `.github/workflows/build-apk.yml`, `DELIVERY_AND_USER_REPORT_REVIEW.md`。

处理：
- 先通过check，再由原发布owner发布；accept必须调用--received真实下载全部资产并重新核验。
- 给用户同SHA APK或仅包入该APK的ZIP，记录实际能用的交付入口；聊天转交与GitHub资产保持字节一致。
- 最终说明工程已验范围、用户报告待验与自然未证；下载失败保持明确未交付，不拿旧包代替。

正验收：已发布字节与本批source、APK、原件一致，用户可取得同字节文件。

反验收：404/空包/网页HTML冒APK/哈希不匹配/旧版本链接不能签收交付。

## B01-CTRL-01 · 按真实冻结96ID验证报告

适用：B01。

原因：222正式run46597616233在b01_report_cases.py:40错误要求连续RSEC001..096；真实96 ID非连续且含301..324。

涉及文件：`tools/r344/b01_report_cases.py`, `candidates/B01_CHECK_IDENTITIES.patch`, `coverage/CHECK_RESPONSIBILITY.json`。

处理：
- 从已验封的原coverage/CHECK_RESPONSIBILITY.json读取check_id精确集合，验证原文件SHA、数量、唯一性。
- 保留原应用目录与每项检查；不能跳过身份检查或改应用ID迎合脚本。
- 候选仅为本批工具修复，须在准确source应用后以新runner身份完整重跑。

正验收：新220原件的实际96ID以及222保持不变的注册表一致，通过身份集合检查。

反验收：缺项、额外项、等数量换号、连续fake001..096、注册表篡改均失败；读取通过不把018业务失败改PASS。

## B01-CTRL-02 · 受控处理固定工具链新版本提醒

适用：B01。

原因：222 R27 run46597616247的host/JUnit通过；lint在固定Gradle8.14.6的新8.14.8提醒处判error，emulator因此跳过。

涉及文件：`app/build.gradle`, `gradle/wrapper/gradle-wrapper.properties`, `.github/workflows/r27.yml`, `app/lint.xml`。

处理：
- 先核原lint XML中确切issue ID/路径/严重度。仅工具版本提醒可作受控warning，并继续固定版本及下载SHA。
- 若选择升级只改本次确切工具链并跑兼容验证；不能关闭所有lint、abortOnError=false或以baseline掩盖新错误。
- 修工具后重跑本批真正被跳过的Android验证，不能沿用host绿色签收整批。

正验收：相同固定工具链可重复构建；产品lint/native检查继续执行并保留结果。

反验收：注入真实资源/权限/代码lint错误仍失败；只把整门关闭的修改被拒绝。
