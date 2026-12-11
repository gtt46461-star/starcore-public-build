# 当前应用树中的空文件、零填充文件与旧验收记录

本页按固定应用提交 `3d1743718be7905fd700856f6a336e26afe9f7c9` 的 Git 原件清点路径数。历史测试目录中相同内容可以有三个副本。将 XML、JSON、JSONL 分别重读后，本组空文件、全零文件及无法按声明格式解析的对象中 XML 为 0。

|分类|路径数|原件给出的含义|
|---|---:|---|
|配额用的空 JSON 文件|6,147|P2、P3、P4 三份归档各存 2,049 个空条目，检验文件数限制。|
|配额用的全零 JSON 文件|99|每份有 1 个 4,096 字节文件及 32 个 65,536 字节文件，分别检验原子文件版本与目录字节上限。|
|请求内容直接写成 `{BROKEN`|3|同一负例三份。请求无法读回时，测试要求报告任务留下未读请求并告知准确个数。|
|其他空 JSONL|3|两份旧 R31 归档观察流、一份 R30 解析诊断流。空流自身不支持任何成功观测。|
|有效 JSON 记录后混入 JVM 标准错误|35|结构化文件不能原样按 JSON 接收。原文件保留；若引用数据，重新分离 stdout/stderr、单独记录来源与摘要并校验字段。|
|旧内存试验 JSONL 混入其他运行日志|8|逐行可读与不可读行混合，经典 JSONL 读者不能原样消费。不得计作本次完整的结构化通过回执。|
|旧 HOST 黄金样本失败日志|1|`verification/r31/p02/ba35-host-integration/isolated-artifacts/verification/r31/memory/baseline-golden.json` 有 5 行，无可解析 JSON，实际记录 NoSuchMethodError。该目录 README 指出旧 PolicyAst 与当时 OperatorGolden 的 ABI 混用。它证明那次旧 host 用例失败；它不能裁定 296 安装包成功或失败。|

**触发来源与当版签收**　`tools/r31/storage_host/R31ReportSinkHostTest.java:113–121,193–198` 有对应数据生成和拒绝断言。`tools/r31/storage_host/run_storage_report_host.sh:74` 把新执行的 fixture 放入该次 host 输出目录。当前 `app/build.gradle:344–366` 调用 `tools/r31/verify_baseline.py:244,284`，计算产品输入摘要时明确排除 verification 下的测试证据。测试源码本身可以作为工具输入。签发树 `.github/workflows/field-296.yml:63–68,92–104,127–135` 则从指定报告原件、当次构建、覆盖安装、Android 导出和服务用例取证。逐字节重算公开签名候选 e2afdd0b…，打开 APK 的 105 个成员，上表 fixture 路径、旧 golden、hard-quota、entry-bound 进入该 APK 的成员是 0 个。这些 P2/P3/P4 存档文件不应成为当前通过签收的凭据，也无需为修复应用而删除或填入虚拟数据。

W10/A30 在前序版本退化检查中使用当批重新生成的报告、JSON/JSONL 与测试日志；守住生成器拒绝脏输入的原行为。若旧失败作为历史基线，按原 Git blob、实际类路径、版本、标准错误和失败状态明确列出。后续有复验时单独登记新结果，不能改写旧文件冒充通过；以上统计无需新增 Android 功能批次。

复验可执行 `python3 star_historical_probe.py --app <应用仓> --index <source_file_analysis.tsv.gz> --signed-zip <field-296-signed.zip>`，由程序逐个归类路径并验证 Git 字节和 APK 身份。[原签名候选](https://nightly.link/gtt46461-star/starcore-public-build/actions/runs/47619764818/field-296-signed.zip) · [配额负例源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/tools/r31/storage_host/R31ReportSinkHostTest.java#L113) · [旧 HOST 说明](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/verification/r31/p02/ba35-host-integration/README_ZH.md)
