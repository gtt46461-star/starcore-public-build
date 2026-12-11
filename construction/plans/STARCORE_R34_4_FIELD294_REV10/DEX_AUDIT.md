# 296 签名候选实际装入了哪些源码、资源和原生库

读取已签候选本体的两个 DEX class_defs 和 SourceFile 字段，逐个连接到固定应用提交的正式源码清册。1,408 份 `app/src/main/java` 和 1 份仓库跟踪的生成源码 `ResearchSemanticsGeneratedR967.java`，合计 **1,409/1,409** 都有至少一个相同包名和 SourceFile 的 DEX 定义。可据此排除“源码文件整体没装进 296”的猜测。某项方法是否会由面向用户的业务入口触发，需要按调用边和运行期结果另验。

|APK 范围|本次读取结果|
|---|---|
|两个 DEX|共 7,629 个类定义。classes.dex 内 6,750 个属于应用命名空间；classes2.dex 内 879 个分属 j$（841）与 java（38）。该版 Gradle 开启 coreLibraryDesugaring。|
|应用内定义细分|4,998 个由 DEX 明示的 SourceFile 与正式源码匹配。另有 1,739 个的 SourceFile 为 D8$$SyntheticClass，按类描述符名称族映射，不能当作精确方法来源。另有两个构建类 BuildConfig、BuildSourceIdentityCP12；11 个无 SourceFile 的资源类为 R 和 R 的内部类。此次没有不可分类的应用类定义。|
|打包资源|APK 共 105 项。所有成员都已生成 SHA-256、未压缩字节数和原路径清单。资源表内有 262 个不同的 type/name 键；通过实际 resources.arsc 的键和配置还原了 56 个 res/ 成员的唯一源 XML，包括平板布局和不同 API 的启动图标。剩余 values XML 以编译后资源表存储。|
|assets|37 项中 22 项与正式 assets 路径逐字节匹配，7 项在该提交的其他输入路径有完全相同的字节（含历史种子数据），8 项无同字节 Git 文件，包括构建身份和调用表等构建期材料。清单保留这 8 项的真实成品摘要。它们的生成位置已在下文逐类核对。|
|原生库|三份 libstarcore_report_cp4.so，arm64-v8a 为 ELF64/AArch64（1,601,704 字节），armeabi-v7a 为 ELF32/ARM（1,216,704），x86_64 为 ELF64/x86-64（1,772,616）。实际装载与调用需按设备 ABI 验证。|

W01/A01、W10/A30–A31 签收新 APK 时，从签名物提取实际 class_defs、资源表和原生库清单；对移除的业务类、资源 ID/配置、ABI 和意外出现的测试 fixture 登记获准变更或阻断。新编译器造成的合法合成类变化比较来源分类和必要属性，避免把优化器生成名固定为永久业务合同。W08/A23–A25 仍须从真实来源、数据点和消费回执验证 18 张图，入包数字不能签成主链业务运行。

逐类/逐文件/逐成员结果在 [star_dex_classes.tsv.gz](audit/star_dex_classes.tsv.gz)、[star_dex_sources.tsv.gz](audit/star_dex_sources.tsv.gz)、[star_dex_members.json](audit/star_dex_members.json)，汇总见 [star_dex_result.json](audit/star_dex_result.json)。执行 `python3 -B tools/star_dex_probe.py --app <应用仓> --signed-zip <field-296-signed.zip> --out <输出目录>` 可按固定提交重建。此读回程序按该制品实际采用的资源表格式解码，对未知偏移/配置格式会显式失败。[296 原始签名候选](https://nightly.link/gtt46461-star/starcore-public-build/actions/runs/47619764818/field-296-signed.zip)

## 8 项没有相同 Git 原件的资产如何生成

应用提交的 `app/build.gradle:357,401–407` 生成或装配 r31、r334、r342 身份；`scripts/r997_construction_assets.py:60` 生成施工身份，`scripts/r815_generate_provenance.py:22` 生成源代码来源信息，`tools/r27/build_identity.py:29` 生成 R27 身份。`gradle/r335_source_calls.gradle:41,66` 和 `scripts/r982_source_call_asset.py:124` 负责调用表和它的出处。固定版本检查源码输入、生成任务与成品 SHA 三层关联。另 7 项在其他 Git 路径有相同字节，也可能由构建任务复制。
