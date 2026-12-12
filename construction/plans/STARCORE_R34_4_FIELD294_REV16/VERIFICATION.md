# 修订 16 复核记录与重跑方法

**已核实的范围是修前证据、主机实验、施工映射和验收程序。** [本轮完整输出](audit/baseline16.json)中 verified 仅适用于 PLAN_AND_HOST_ONLY。device=NOT_RUN，androidRepair=NOT_EVALUATED。未发布新 APK，未在用户手机上截取新画面或验证修后服务，没有新自然未来样本。受控 Android 记录来自已归档作业，版本和时间分别绑定，避免将 294 现场、296 归档和本次主机实验拼在一起。

## 逐层核验

1. 本轮重新打开 294 原手机压缩包内层的 90 份正文，按原件 SHA-256 校验。对 296 原树重跑[前轮程序](../STARCORE_R34_4_FIELD294_REV15/VERIFICATION.md)，包括 294 与 296 的版本差异、全树 27,704 个文件、25,603 份文本 7,521,362 行、4,259 个 Java 文件语法解析、8,644 个 SQL 表达式范围与 28 个原生编译单元。自动扫描可定位差异和覆盖边界。不能由此推断每个分支都经人工检查或在运行时被触发。
2. 解包原签名 APK，核对两个 DEX，按 [1,409 个文件归属](audit/dex16.tsv)比对旧扫描，并区分直接调用、虚分派、回调与缺少路径。重开历史 Android 作业原件，保留失败终态及其余回归结果。
3. [本轮 34 项检查](audit/findings16.json)涉及 111 个文件的 156 处源码定位。按路径、行段摘要和源树核对。每项注明责任卡、共同复测者及未决条件。核对[合并清单](audit/contracts16.json)中原有 1,328 项内容和归属不变，逐批验 1,504 项的唯一编号及所在卡。代码若已前进，须以已审树保留对照，重新定位新实现并复算。
4. [合成反例](audit/selftest16.json)有 4,512 条角色观测，逐次移除任一验收项共 1,504 次均被拒绝。另核 1,650 个对象角色反例、38 个跨期语义反例及 7 个绑定反例。这些实验验证验收程序拦截缺失和错配的能力。严禁用合成数据填充手机、证书或图表。施工仍须验日志来源、同一批次三角色与真实业务数据。
5. [离线查询](INDEX.html)可按编号、批次、文件名和图表标识搜索。已在主机验证四区切换、筛选和分页逻辑。该索引仅检索方案，不提供应用图表的真机实绘证据。

## 本次十组复跑

| 问题 | 复算方法 | 结果 |
|---|---|---|
| 后台调度、配额与短时恢复 | [service16.py](tools/service16.py) | [时间序列](audit/service16.json) |
| 正式与影子、反馈与旧开关 | [owners16.py](tools/owners16.py) | [对照](audit/owners16.json) |
| 历史窗口和训练验证隔离 | [engine16.py](tools/engine16.py) | [原计算与控制组](audit/engine16.json) |
| 分子来源、矩阵和学习读出 | [matrix16.py](tools/matrix16.py) | [覆盖与身份](audit/matrix16.json) |
| 研究图、统计及单位 | [render16.py](tools/render16.py) | [逐项记录](audit/render16.json) |
| 能力缺口与报告归因 | [diagnosis16.py](tools/diagnosis16.py) | [归因检验](audit/diagnosis16.json) |
| 旧方法重跑、恢复与选择 | [legacy16.py](tools/legacy16.py) | [差异](audit/legacy16.json) |
| 开放结构组合、恢复和时序比较 | [growth16.py](tools/growth16.py) | [五轮研究对照](audit/growth16.json) |
| 报告 165 对象跨表对应 | [objects16.py](tools/objects16.py) | [对账表](audit/objects16.tsv) |
| 原签名物与受控作业 | [dex16.py](tools/dex16.py) | [直接调用证据](audit/dex16.json) |

## 复跑方法

保持修订 10 至 16 在同级目录，进入修订 16。第一条使用 Python 3.11 以上与 Git，仅检查包内材料和合成反例。第二条额外使用 JDK 21、C++ 编译器与 JNI 头、未改动的 296 工作树、原报告外包及三份作业归档。第三条读取施工树，列出 W01 的实际工作范围。

~~~bash
python3 -B tools/verify16.py
python3 -B tools/verify16.py --source "$BASE296" --report "$ORIGINAL294" --scan --jni "$JNI_INCLUDE" --git294 --artifacts "$ARCHIVES296"
python3 -B tools/wave16.py work W01 --source "$APP"
~~~

- BASE296 是含 294 和 296 提交的原工作树，HEAD 为 3d1743718be7905fd700856f6a336e26afe9f7c9。ORIGINAL294 的 SHA-256 为 48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264。原包与可签发材料均不随方案公开。
- ARCHIVES296 内文件名为 15974799928.zip、15974544759.zip 和 15976077851.zip。编号、内容与摘要由[基线读取程序](../STARCORE_R34_4_FIELD294_REV10/tools/reopen_candidate_296.py)核对。归档失效时可省去 --artifacts，必须按输出注明未重验签名物。不能用重压包或新报告替换旧原件。
- 复核程序比较代码返回值和归档结果，前九组需要源码和报告同时提供，最后一组需要源码和作业归档。完整复核结果须同时确认 baseline、report、compare294、artifactRecheck 以及十项 hostReplays。输出缺项应列为未检。施工后证据单独按[批次执行指令](EXECUTE.md)采集，保留修前数据和失败结果。
