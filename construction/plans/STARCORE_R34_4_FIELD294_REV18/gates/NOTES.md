# W01/A02、A03 与 W10/A30　让报告检查和验收记录指向同一份原件

## 复核结论

修订 16 的 1,504 项里，96 个 CHECK 和 44 个 METRIC 各有一个首责。W10 的 300 个 report_regression 是 165 个 OBJECT、93 个 CHECK 与 42 个 METRIC 的复验。另有 3 个 CHECK 和 2 个 METRIC 首责就在 W10。W10 因此有 96 个检查和 44 个指标各一次，不能把 300 当作 96 项下的 300 个独立异常，也不能再给这 5 个首责重复追加末批编号。

修订 17 的 audit/wave17.py 已补 FINAL/OBJECT。其余 275 个报告键（140 个首责加 135 个复测）沿用修订 16 的 tools/wave16.py 第 90–149 行。原程序已验证明细、摘要、角色、指标键集合等部分约束，但普通正例只需结构化 facts、不同入口和相同值，能以任意计数和不对应的片段通过。原 verify_reports 第 213–248 行检查受控正例执行状态，修订 10 的 check_batch_receipt.py 第 67–130 行检查原件清单、注册检查和摘要等，仍未把每个报告投影逐项绑定到当批复导出。

**主机反例。** 在修订 17 原 cases 中实际运行 10 批合成索引，为已受约束的对象和 XR04 提供原有合成结构，其余上述 275 键只给通用投影。10 批均通过原 cases。修订 18 拒绝 825 个通用角色及 825 个错对象角色。在补足类型、嵌套原件和来源关联后，10 批通过新增索引检查。把被认可的复导出摘要换成另一份，10 批均拒绝。原件标识与角色测试用合成输入，未在设备上完成 10 批验收。

独立检验旧 verify_catalog，在 294 语义回执内存副本上逐次改动注册分母、报告摘要、影响指标集合、单项健康、目录摘要、业务接受标记和来源观测摘要。7 次均通过该旧函数，均被新交叉核查拒绝。未改原 ZIP，未声称这些改动能通过原 ZIP 全部成员校验或 Android 签发程序。

## 原报告核对及修改位置

- 294 原件的 4 页目录含 96 个检查定义和 96 个结果，8 个大文本引用按长度和实际字节摘要回读。12 章、44 个实测及评价分层和分母均可对齐。按实际规则重算受影响项为 43 个，各自影响指标集合一致。代次、健康或证据不足不能被写成一次测量成功。
- 以 app/src/main/java/com/ethk3/novaonepro 为包根。296 和本轮候选中 ReportSemanticVerifierR31.java、ReportCatalogCP4.java 与 strategyv2/CheckMetricCrosswalkR31.java 逐文件比对相同。ReportSemanticVerifierR31.writeReceipt 第 81–118 行绑定正文和目录，assessChecksR342 第 159–184 行重算影响，归档核对见第 271–280 行。ReportCatalogCP4.hasCompleteResult 区分断言、诊断及参考类。保留原契约生成和原导出路径，补在主机收据校验、独立读取及应用证据适配器，禁止再建一套手机检查台账。
- 用第十二章的现场补查、逻辑表、目录读取失败、运行故障观测重建来源顺序及字段，并核对来源摘要和计数。额外采集异常只核身份及不可用状态。按原 zip 协议重算正文 SHA-256、目录每页 SHA-256 和组合摘要、分项契约及来源方法、目录结果和回执四字段、状态统计、受影响指标集合、文档与安装/库/快照/任务关系。按原编写规则重算 completes_contract。对齐 44 个指标原定义、实测状态、评价状态、分母及两套分层计数。保留无分母、分母零、阻塞、未部署、无证据和真实零的原始差别。
- 本次受控成功导出应完整读取全部条目，业务结论可为失败、警告或未知。正常捕获 FAIL 的断言可以是完整的检测；其业务仍失败。原 294 现场 11 个 READ_ERROR 原样保留，不适用新版本工程正例的全执行要求。不得把旧状态照抄成修后数值。业务合格仍需独立指标、实测、原门资格和现场原件。新增契约或方法搬迁须先更新有审查记录的注册映射并双版重跑。

## 施工端输入与调用

沿用原 observations.jsonl、身份、卡、原件引用、正反角色和三份导出。新增检查只施加在 CHECK/、METRIC/、FINAL/CHECK/、FINAL/METRIC/。原有修订 17 校验必须先通过。

1. 每个观测使用当批完整 id。objectKey 为去掉一次 FINAL/ 的原键，producer 和 consumer 的 run 都是本批 repeat_export 所指 ZIP 的 jobId。两个入口从同一份受控复导出的生产原记录和独立重开读取中分别取证。两者的值必须相等，trace 和原始片段均分别留存。
2. 正例 value 由 test.py 的 proof(row,facts,archive_hash) 确定。可用 field_projection(z.namelist(),z.read,*registry(v)) 的第一个返回值独立复算 facts，z 为复导出的 ZipFile，v 为修订 17 模块，archive_hash 是实际 ZIP 的 SHA-256。每项含 origin、job、snapshot、report、catalog、archive、location、rawHash 和 projection。检查记录再含 contractHash 和 affected；位置为目录文件与从 1 开始的行号。指标另含 measured；位置为 R30_REPORT.json 和 metricResults 从 0 开始的索引。rawHash 为原对象经 canonical 编码后的摘要，不能替代整包字节摘要。生产者与独立消费者均须保留各自实际取证，不能用一个脚本复制出两份宣称独立的记录。
3. 负例保留原拒绝条件。value.readback 另含 origin、unauthorizedWrites 整数 0、invalidAccepted 布尔 false 和 fault。fault 对应 FOREIGN_JOB、STALE_SNAPSHOT、WRONG_ITEM、MISSING_BODY、WRONG_VALUE、REUSED_RECEIPT 或 SOURCE_READ_ERROR 中实际注入的一项，证明错项未当作有效原件接收。原始读取失败如实留痕，不伪装成数据。
4. 每个 trace 仍是 path 和 sha256 引用，所指 JSON 必须包含本行 identity、id、kind、entry、objectKey、run、valueHash 和 native。valueHash 为 canonical(value) 的 SHA-256。native 再按 path 和 sha256 引用本角色的独立原始片段。禁止复用同一片段或用任一 trace 代替 native。重新生索引后保持文件不可变。索引校验能发现错链、改值和复用，但单靠哈希不能证明采集者诚实或业务实际运行，仍须对照受控作业录制和原始设备日志。
5. 在原 v.cases(base,job,spec) 成功后调用 enforce_cases(base,job,spec,v)，返回原摘要。在原 v.g.verify_reports(base,job,spec) 成功后调用 enforce_reports(base,job,spec,v)，返回原摘要。绑定候选与已发布读回都走同一检查。索引阶段只验形状和独立引用，后两阶段重开当版 after_export、repeat_export 及启用时的五份附加正例，再把每个正例同 repeat_export 的精确内容比较。旧版本 before_export 继续使用原先的保全合同。不可把验收数据或未脱敏设备原件提交公有仓库。

重跑 `python3 -B gates/test.py --field "$FIELD294" --source "$BASE296" --candidate "$CANDIDATE17" --plan "$REV17"`。需完整同级旧版目录。仅输出聚合结果。
