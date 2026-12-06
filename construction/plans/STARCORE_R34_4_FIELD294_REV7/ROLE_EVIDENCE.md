# 逐个 Java 文件怎样在施工后验收

W01 给现有 Gradle 发布和原生验收流程补证据索引，沿用签名、APK 和正常消费者。W02–W09 为本批修改、新接线和可能受影响的类保存原件，W10 用最终提交、最终 APK 再做全量核对。各批可以用索引初稿看进展，只有最终构建能签最终文件全集。一个用例能覆盖多个类，每个类都要定位到自己承担的职责及其独立观察。原生库、Kotlin、资源及测试文件仍按各领域卡验，以下分母专用于 Java。

最终分母取以下集合的并集，并按路径只计一次。

1. 固定提交 296 的 [源码台账](audit/java_inventory_app.tsv.gz) 内全部 1,409 个在编基线 Java，包括 1 个已跟踪的生成源。
2. 最终源码提交相应目录下的 Java，包括新建和改名后的路径。移出编译但仍保留源码、源码已删除分别记 EXCLUDED 和 REMOVED。原行为、兼容迁移和失效路径都要有去向。
3. 最终 release 变体 JavaCompile 实际收到的 Java。额外源码目录、release 专用源、Gradle 生成且不入 Git 的源均按实际编译输入收录。依赖 JAR、资源类二进制不冒充本工程 Java 源。计算 Git blob 时连同 Git blob 头部计算，APK、原件和观测片段另外取 SHA-256。

工具入口为 [verify_role_evidence.py](tools/verify_role_evidence.py)，仅用 Python 标准库和 Git。参数 `--commit` 传 40 位实际候选源码提交；应用 clone 中须有该提交与 296 的完整祖先关系。W10 通过工程原有工具核签名、APK 内构建身份、版本、发布下载物和非空旧库覆盖安装。此处再用同一 APK 的字节摘要联接逐类证据。

## 从真实编译输入取得范围

W01 在**同一次最终发布构建**的 `:app:compileReleaseJavaWithJavac` 开始编译时读取 `task.source.files` 中存在且扩展名为 .java 的文件。按项目相对路径排序，逐文件取 `SHA1("blob " + 十进制字节长度 + NUL + 原字节)`。记录读取时的源码提交和任务路径。从项目外部引入的生成件先制定稳定的逻辑相对路径并在编译原日志保留真实来源。取得最终 APK 后才产生带 APK SHA 的索引。不要在打包后用 git ls-files 倒推编译器输入。

已有 Gradle 发布流程可在工程配置或只读观察用 init.gradle 的 task.doFirst 动作内采集。核心计算如下，obsFile 为由发布者传入的工程原件目标，appSource 为该构建已核源码提交。

```groovy
def observed = task.source.files.findAll { it.isFile() && it.name.endsWith('.java') }.collect { source ->
    byte[] payload = source.bytes
    def md = java.security.MessageDigest.getInstance('SHA-1')
    md.update(("blob " + payload.length).getBytes('US-ASCII'))
    md.update((byte) 0)
    md.update(payload)
    [path: task.project.rootProject.relativePath(source).replace(File.separatorChar, '/' as char),
     blob: md.digest().encodeHex().toString()]
}.sort { a, b -> a.path <=> b.path }
obsFile.setText(groovy.json.JsonOutput.toJson([source:appSource, task:task.path, sources:observed]), 'UTF-8')
```

使用实际执行该任务的发行构建，若编译任务命中缓存、未执行 doFirst 且无法取得同一次可校验的原件，应对该签名构建重新执行发布任务并附编译日志。相对路径须稳定且无 `..`；如工程迁移改用新编译任务或改变主源码目录，应先核正式 release 的变体任务图，再同步更新工具和范围，保留旧基线。

## 文件和记录的格式

收据目录内所有文件引用使用 `{"path":"相对路径","sha256":"实算的64位小写摘要"}`。原件可共用，引用必须独立可定位。符号链接解析不得越出收据目录。以下是数据合同，各键为实际值。

| 文件 | 内容 |
|---|---|
| 逐类总索引 roles.json | base（296 SHA）、source（本批/最终完整候选 SHA）、apk（实际 APK 文件引用）、compilerInputs（编译来源索引引用）、roles（逐文件记录）。 |
| 编译来源索引 | source、apk（APK SHA-256）、variant=release、raw（上述编译器采集 JSON 文件引用）、sources 数组。每行 path、blob、kind=TRACKED 或 GENERATED。生成件加 generator，含实际生成任务名或工具版本，原目录中已跟踪的生成件仍标为 GENERATED。raw 含 source、task、sources；各行 path、blob 必须与索引完全一致。 |
| roles 中的一行 | path、change、baseBlob、gitBlob、compiledBlob、role、produced、observed。后三种 blob 的不存在值用 JSON null。change 取下列清单模式导出的 UNCHANGED、MODIFIED、NEW、NEW_GENERATED、EXCLUDED 或 REMOVED。前三种身份分别指基线、候选 Git、实编输入。EXCLUDED/REMOVED 填 role=RETIRED 及 reason，给出处置与接替者或预期拒因；以原输入执行旧协议兼容/替代/拒绝用例。 |
| 观测索引 JSONL | produced、observed 都是带 eventId 的文件引用。被引用 JSONL 内每行 eventId 唯一，另有 source、apk（摘要）、subject（被核的文件路径）、kind、run、key、entry、valueHash、raw（实际观测文件引用）、offset、length、sliceSha256。offset 和 length 为原始字节偏移和非零长度，可引用原始运行日志、SQL 读回、用户导出的报告、画面或等效原件的具体片段。 |
| 两端如何联接 | 同一源、APK、文件、run、key、规范化业务对象 valueHash，经两处不同真实 entry、两份不同的原始观测范围得到。entry 记录实际生产/消费或采集入口；生成与打包、UI 查询与实际界面等按自身职责配对。每条证据标识、原件片段唯一；一个共享用例保留各个类自己的观测位置。拒绝直接引用源码、Markdown、类/DEX 字节、同一 APK 或索引自身当运行结果。 |

| role | produced.kind | observed.kind | 重新打开的证据 |
|---|---|---|---|
| BUSINESS | COMMITTED | CONSUMER_READBACK | 当前期冻结、结算或领域写入持久对象被正常下游读到 |
| RESEARCH | ARTIFACT_EMITTED | RESEARCH_CONSUMED | 因子、模型、研究处方、矩阵、训练或子代被下一步消费 |
| UI | QUERY_RETURNED | UI_OBSERVED | 结果来源/分页查询值与该模型对应的真实画面或无数据理由 |
| DIAGNOSTICS | SECTION_EMITTED | EXPORTED_REOPENED | 检查来源行与用户导出文件中同名条目和实际结果 |
| COMPAT | LEGACY_LOADED | COMPAT_REPLAY_READBACK | 保留的兼容类经旧数据/旧协议真实装载并回放等价结果 |
| PROTECTION | GUARD_TRIGGERED | EFFECT_OBSERVED | 已知异常触发该保护，外部读回拒因且不产生越权结果 |
| SUPPORT | CALL_RESULT | CALLER_USED_RESULT | 纯函数、数值类、序列化或基础设施的返回值或影响被实际调用者消费 |
| GENERATED | GENERATED_BYTES | PACKAGED_SEMANTICS_READBACK | 生成任务真实输出与从最终打包构建重开的一致语义值 |
| RETIRED | PRIOR_CONTRACT_PROBED | SUCCESSOR_OR_REJECTION_OBSERVED | 原调用/原数据仍能通过替代实现，或按退役合约明确拒绝；在库待用的旧保护仍按 COMPAT/PROTECTION 验 |

加载存在、函数触达和行为被采用应由不同证据说明。如纯数学函数经编译内联，保留实际生产输入、源码/调试映射、产物和消费者，必要时用同输入消融/故障对照认定贡献。不得为凑逐类覆盖向正常交易或导出路径插入多余调用。若某类仍没有实际角色，登记未验，接到合法消费者并复测；确属历史归档的按前述兼容或退役用例保全。

```sh
python3 tools/verify_role_evidence.py --source /work/app --commit "$SOURCE_COMMIT" --receipt /work/W10/roles.json --inventory-only > /work/W10/expected-role-paths.json
python3 tools/verify_role_evidence.py --source /work/app --commit "$SOURCE_COMMIT" --receipt /work/W10/roles.json
```

第一条需要 source、base、真实 APK 和编译来源索引，返回 INVENTORY_ONLY 并给出初稿所需的路径与三种 blob。第二条逐文件逐事件打开原件，校验签名流程提交的 APK 字节、编译输入、业务键、数据与片段摘要，返回 FILE_ROLE_EVIDENCE_INTEGRITY_ONLY。另按 [批次收据](BATCH_RECEIPT.md) 逐卡复跑原生通过与拒绝用例，独立观察生产调用链。手填两份外观一致的日志可以伪造描述，须用候选 APK 真实重跑并重开相应数据核实；程序本身无法判断现场表现或自然胜率。

修订时在独立临时目录用合成记录跑过工具的格式回归。基线 1,409 行，另增 1 个临时生成输入、排除 1 个原输入，所得范围 1,410、编译 1,409。完整正例通过；重复文件行、对端业务键不一致、篡改原观察片段的摘要均被拒绝。该试验没有产生任何真实应用逐类运行收据。
