# 逐个 Java 文件怎样在施工后验收

W01 给现有 Gradle 发布和原生验收流程补证据索引，沿用签名、APK 和正常消费者。W02–W09 为本批修改、新接线和可能受影响的类保存原件，W10 用最终提交、最终 APK 再做全量核对。各批可以用索引初稿看进展，只有最终构建能签最终文件全集。一个用例能覆盖多个类，每个类都要定位到自己承担的职责及其独立观察。原生库、Kotlin、资源及测试文件仍按各领域卡验，以下分母专用于 Java。

最终分母取以下集合的并集，并按路径只计一次。

1. 固定提交 296 的 [源码台账](audit/java_inventory_app.tsv.gz) 内全部 1,409 个在编基线 Java，包括 1 个已跟踪的生成源。
2. 最终源码提交相应目录下的 Java，包括新建和改名后的路径。移出编译但仍保留源码、源码已删除分别记 EXCLUDED 和 REMOVED。原行为、兼容迁移和失效路径都要有去向。
3. 最终 release 变体 JavaCompile 实际收到的 Java。额外源码目录、release 专用源、Gradle 生成且不入 Git 的源均按实际编译输入收录。依赖 JAR、资源类二进制不冒充本工程 Java 源。计算 Git blob 时连同 Git blob 头部计算，APK、原件和观测片段另外取 SHA-256。

工具入口为 [verify_role_evidence.py](tools/verify_role_evidence.py)，仅用 Python 标准库和 Git。参数 `--commit` 传 40 位实际候选源码提交；应用 clone 中须有该提交与 296 的完整祖先关系。W10 通过工程原有工具核签名、APK 内构建身份、版本、发布下载物和非空旧库覆盖安装。此处再用同一 APK 的字节摘要联接逐类证据。

## 先确认发行与时间顺序

1. 在同一次候选构建读取 `:app:compileReleaseJavaWithJavac` 的实际 `task.source.files`；取已存在的 Java 源，标准化成项目相对路径，每个文件从原始字节实算 Git blob。由实际生成任务的输出边界认定生成件，记录任务名。编译原件格式为 `{source,task,buildRun,sources:[{path,blob,kind,generator?}]}`；buildRun 是这一轮编译的独立运行号。开启正式编译任务的原始观察或重放相同输入，本次运行的任务和生成件来源应可追。
2. APK 生成后，在独立编译索引中填写 `{source,variant:"release",buildRun,apk,raw,sources}`；raw 指向上条已产生的原件，apk 是实际 APK 的 SHA-256。两份编译清单的所有 path/blob/kind/generator 必须相等。工具打开 APK 中本项目已有 `assets/diagnostics/build-identity-r31.json` 核对格式、clean 标志、source_commit 及候选 Git tree。签名和证书、版本号、包名、下载后安装由原发行验收完成；任何人都能自行构造外观合法的 ZIP，内部 JSON 校验不代替签名。
3. 常规 app/src/main/java、app/src/release/java 内在 Git 跟踪的文件按 TRACKED 核实际 blob，承担实际应用职责。如果此类文件同时由生成工具维护，可附生成记录。构建生成目录中的 Java 按 GENERATED。若其字节与已提交的生成件相同，可以用 Git 复核。未跟踪或重新生成后改变的真实输入，要在构建主机或受控复现工作区用 `--generated-root` 指向原路径树重算 blob；默认读取应用 clone。不要把含构建私密常量的 BuildConfig 源或签名输入随公开原件上传；允许在原编译机就地核实，导出路径和摘要。不具备这些原字节时，该生成件列待验。
4. 角色收据索引 roles.json 含 `base, source, apk, compilerInputs, roles`。文件引用统一为 `{path,sha256}`，相对本收据目录；不得越界。真实旧版与新版做迁移对比时，另加 `priorBuilds:[{source,apk}]`；每个历史 APK 使用实物，工具同样核内部 Git 身份与候选祖先关系。APK 摘要在原始运行观测中应用工程采集器从实际安装物读出，不能从当前计划字段抄填。

## 逐文件合同

每条 `roles` 行必有 `path,baseBlob,gitBlob,compiledBlob,change,role,produced,observed`。各 blob 无对应文件时填 null。清单模式输出完整目标集及 disposition。每个观察引用为 `{path,sha256,eventId}`，指向 JSONL 事件索引的具体行。事件索引每行含 `eventId,source,apk,subject,kind,run,key,entry,valueHash,raw,offset,length,sliceSha256`。subject 是本文件的应用逻辑路径，key 是领域稳定键。raw 是真实原始文件引用，字节偏移从 0 起计，不用文本行号代替。

| role | produced.kind | observed.kind | 能复核的实际产物 |
|---|---|---|---|
| BUSINESS | COMMITTED | CONSUMER_READBACK | 固定目标的冻结、结算或领域写入及下游重开 |
| RESEARCH | ARTIFACT_EMITTED | RESEARCH_CONSUMED | 因子、模型、矩阵、研究处方或子代被下一步消费 |
| UI | QUERY_RETURNED | UI_OBSERVED | 实际查询值或缺失原因与对应的手机画面 |
| DIAGNOSTICS | SECTION_EMITTED | EXPORTED_REOPENED | 报告检查输入与共享/导出文件中的同对象 |
| READ_ONLY | READ_RESULT | READ_RESULT_OBSERVED | 一次只读查询或固定输入→实际查询值/消费者；0、false、null 均可被合法观察。禁止为了登记而增加业务写入 |
| COMPAT | LEGACY_LOADED | COMPAT_REPLAY_READBACK | 候选构建内仍有的旧接口，使用继承数据实际载入与回放 |
| PROTECTION | GUARD_TRIGGERED | EFFECT_OBSERVED | 保护条件触发、原拒绝原因、越权效果未发生。仍在编译的退役兼容壳走原保护或兼容路径 |
| SUPPORT | CALL_RESULT | CALLER_USED_RESULT | 纯函数、值类型、数值基础设施及真实消费者；内联时用原输入、产物、候选源码/符号和对照证明对应关系 |
| GENERATED | GENERATED_BYTES | PACKAGED_SEMANTICS_READBACK | 生成内容与打包后的同项语义。生成时 APK 尚未存在，原始产生记录可以省 apk，但必须有 source、同一 compiler buildRun 及本文件准确 compiledBlob。事后索引和安装读回必须指向最终 APK；两端使用不同 run 时均明确同一个 buildRun |
| RETIRED | PRIOR_CONTRACT_PROBED | SUCCESSOR_OR_REJECTION_OBSERVED | 仅用于已移除或退出编译的旧路径；向旧入口提交原合同输入，再从新版本核同输入的保全、替代或有理由的拒绝。不得强迫已删除的类在新设备中执行 |

**原始观察须能核对事件索引。** 两种形式均保留域、源提交、实测安装物、原始输入/输出及观察端点。

- 直接模式：raw 指到 UTF-8 JSON/JSONL 原始采集的一个对象片段。对象含 `id,domain,source,apk,subject,kind,run,key,entry,value`。其中 domain=ENGINEERING，id 必须匹配索引 eventId。value 是两端实际共同观察的业务值，例如带固定 schema 的 action/row digest 和原始数值，不要只写 PASS。对 value 按 Python `json.dumps(value,ensure_ascii=False,sort_keys=True,separators=(',',':'),allow_nan=False)` 的 UTF-8 字节计算 valueHash，浮点原值若需跨语言逐位一致，应编码成双方约定的十六进制字符串并标单位。图表、读口、模型和写入各自用其真实值和消费者。源记录中的 source/subject/kind/run/key/entry 与索引逐字段核对；合法生成前置采用上表例外。
- 分离模式：若原件为 SQLite/截图/ZIP、旧格式原生测试日志，则 raw 仍指原件的精确片段，事件加 `observation:{path,sha256,offset,length,sliceSha256}` 指向独立采集器的上述结构化观测。观测内另含 `capture:{sha256,offset,length,sliceSha256}` 绑定原件。文件和片段都重新计算 SHA。不同类可以合理观察同一次最终画面/同份数据库查询，不同职责须各有独立的实测观测和入口归因。同一观测不得复制给多个职责。超过 1 MiB 的正文留在 raw，observation 只放有界业务值和原件定位。不要在应用交易/研究路径为全类覆盖做空调用。
- 通常两端属于同一候选构建、同 run、同 key、两个不同 entry、同一规范值。改名、替代或退役时旧 APK 允许执行第一端，新版执行第二端。该逐文件行另含 `reason,transition,successorOrGuard,retirementContract`。retirementContract 引用预先固定的 `{subject,inputHash,transition,successorOrGuard,expectedValue?}`；两次实测都写合同的 contractSha256、同一 caseId、实际 input 及其 canonical inputHash，第二端写实际 transition 和 successorOrGuard。PRESERVED 必须两端结果相同；REPLACED 或 REJECTED 按预定 expectedValue 比较。REJECTED 的 value 形如 `{"status":"REJECTED","reason":"原协议拒因"}`。两端各有自己的真实运行号。旧业务键和合同输入保持对应。若在同一候选 APK 上通过旧协议入口重放，仍须实际触发原协议输入和承接/保护路径。

例如一处 getter 在空集上正常读回 0，原生用例提交 `value={"rows":0,"state":"EMPTY_READ_OK"}`，读方另一次对同目标验证相同值。若超时，只能提交实际超时状态及下一步处置；当批成功场景还需要可完成的正例。既有单元测试的“方法存在”信息、原件名、两端重复贴一串 SHA 都达不到这些要求。

## 命令、证据边界与复核结果

```sh
python3 tools/verify_role_evidence.py --source /work/app --commit "$SOURCE_COMMIT" --receipt /work/W10/roles.json --generated-root /work/verified-build --inventory-only > /work/W10/expected-role-paths.json
python3 tools/verify_role_evidence.py --source /work/app --commit "$SOURCE_COMMIT" --receipt /work/W10/roles.json --generated-root /work/verified-build
python3 tools/test_role_evidence.py
```

第一条只核编译、源和 APK 身份，列出待验路径；第二条输出 FILE_ROLE_EVIDENCE_INTEGRITY_ONLY，只证明可重开、合同一致和相互引用正确。另用既有工程发行链验证签名/包身份并在受控测试设备重放真正调用和失败场景，逐卡检查真实输入、摄取时间、生产者、改变的状态及下游消费。任意个人伪造整套 APK、源声明、原始日志和事件的情形，不能靠本地索引自己认证；应交有可信来源的构建与重跑记录。

工程受控用例可以在真机或模拟器运行。用户设备正常使用的真实报告、长时后台和自然未来结果诚实归入现场后验，只可证明其实际观测到的行为；它不能补齐未发生的旧库迁移、断电、撤销、重复投递、错误身份或坏输入反例。反过来，全数工程文件通过也不能表示手机 24/72 小时连续运行、独立胜率或代际改善已达标。在受控真机上复跑指定工程正反例时，此次运行仍标 ENGINEERING，原 APK、实测输入和现场自然结果保持分域。

回归使用临时 Git 祖先/候选与最小模拟 ZIP，两版合计 1,411 个路径，覆盖 1,409 项基线，含新增、修改、删除、移出编译及新生成；没有启动 Android 或取得自然样本。已实测旧实现的清单模式会接受旧 APK 配新索引，以及已提交源被自报成 GENERATED 后换成不同 blob；新版均拒绝。新用例另包含两类共享原件的独立观察、错误采集片段、只读 0/null、生成时尚无 APK、合法跨版本拒绝、错源、错值、错运行号及现场域误填工程验收。对照旧版本时可给测试脚本加 `--previous-tool /path/to/rev7/tools/verify_role_evidence.py`。
