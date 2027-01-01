# S07.2 隔离联调的原件回读

在原 S07.1 图表账和 S07.2 联调账中各留一组可独立读取的成功夹具。S07.3 用冻结候选重跑。本页只细化隔离回归，配合原 close_check.py、应用端读回和各专项测试。主工单数量、正式门、现场诊断口径、ZIP 成员均保持不变。全部原件保存在仓外私域。

```bash
python3 -B flow_test.py
python3 -B flow_check.py "$PRIVATE_OUT"
```

**实证范围。** 第一条命令生成临时合成数据，核 2190 条原件格式和 28 个拒绝分支。它复现了 chart_grid_test 的四字节日志在旧结构检查中可覆盖 940 次操作，也复现 join_test 中训练记录为空时仍可同时出现 15 项消费声明和 FIRST_USE 一项成功。把实际引用的训练标为 REJECTED、把出生改为 DUPLICATE 并重新封包后，原联检仍通过，本检查拒绝。这只说明旧检查不能单独用于签收，现场是否发生须核对同版数据。第二条读取真实测试产物。退出 0 仅指所列约束一致，1 表示未核实，2 表示参数有误。缺件先补原件，不得手填成功。旧包沿原读路径照常可用。

## S07.1 的逐行来源

沿用 charts.json 的 chartGridRef 与 evidence。每个引用文件是专用 UTF-8 JSONL，允许合并，单行含末尾 LF 至多 4 MiB。逐行 key 与 evidence 键一一对应。每行附 appCommit、appTree、view、case、step、scopeId、processSession、recheckId。下列键分开采集，不得从图表汇总反向生成。

|kind 与数量|取证点及附列|
|---|---|
|VISIT 940|实际页面生命周期，附 stateVisible、triggeredLearning、reasonCode|
|QUERY 940|同水位独立查询，附 reasonCode、values。故障三类 values=null，DATA 按登记单位顺序给有限数值数组|
|DRAW 235|实际绘制读回，附 values、displaySha256、drawnMarks、visibleMarks|
|BACKGROUND_READBACK 75|每次复验只读查同帧后台结果。附 origin=BACKGROUND、status=CONSUMED、runId、receiptKey、receiptJson、receiptSha256。receiptJson 为从后台原件独立投影的 JSON 原文，含 runId、receiptKey、status 和下述同帧字段。用 UTF-8 原文字节核摘要。五次查阅可引用同一业务结果，不能按五次学习计|

DATA 的后三种记录各自提供 buildId、scopeId、view、role、sourceFrameKey、originalSha256R35，按 joint.md 重算帧摘要。数值数组用同款紧凑编码单独取 SHA-256。布局可变，点值不可串档。独立复查屏幕可见区域和无页面时后台执行，原始后台回执仍按各视图专项契约查。

## S07.2 的两条见证链

在 restart.json 顶层增加 flowReportRef 指向同候选完整隔离报告，flowRef 指向独立取证 JSON。路径和模型文件均纳入该单 _execution.files。ZIP 上限 2 GiB，单件旁证上限 64 MiB。具体字段样例见 flow_test.py 的 budget 和 fixture。合成样例仅演示格式。执行时由测试端从原数据库、文件和独立采集器生成，禁止调用样例生成器为应用作证。

1. flowRef 根记录 mode=ISOLATED_AUTOMATION、externalDispatches=0、reportHash、buildId、jobId、scopeId、snapshotSha256、cutoffMs。decisions 从权威日历、原受理和结算账逐格投成与 EVENTS 相同的行，对照导出逐列核实。固定夹具含已结、未结、GATE_REJECTED 三种情况。隔离授权和输出适配器只在测试变体启用，走原 DecisionGateEngine，禁外部行为。
2. budget 从 R08 的 TRAIN 帧追踪原 FAMILY_ALLOCATION。按 strategyv2/ResearchContextR30R1.java 564–611、BudgetUseR35.java 的 Action、stage、finish，从 r33_research_applied 和 r30r1_research_measure 原样取 appliedJson、nextUseJson、drawJson、fitJson，不重排或重编码。复算消费键、g+1、输入和产物、实际分配及调用、OUTPUT、FIT 所列 fitChild 和训练授予。只写预算、换代、空产出和无匹配授予都拒绝。NO_COMMON_WINDOW 保留为无共同窗口，不能计收益。
3. model 另选已出生且实际训练的 G6，不能把 R08 的预算子代冒认成 G6。主轨隔离夹具要求 BORN、APPLIED，同一 creationRef、trainingRef，父子 programRef 与 parentProgramRef 指向包含 policyHash、structureHash 的独立解码记录。对照同输入行为摘要和冷读结构。batch 固定 16 个不同原点，每原点在本次取一个成熟标签，训练截止取最晚标签目标。查样本键、封存与成熟时间，另按 learning.md 验跨头续训。
4. 本例用双精度大端 G6 在线测试工件，按登记布局给出非零更新坐标的前后偏移、裁剪后梯度、上步 m、v 和当前步号。核 beforeRef、publishedRef、coldReadRef 三份独立文件，按 Adam 在线学习率 0.0001 复算该坐标，变化须超过 1e−10，绝对误差不超过 1e−12。选发布时间就是最晚工件就绪时间、首次使用恰为受理的夹具。跨进程重载后同输入复演，禁用该模型后前向摘要应改变。生产精度、完整图梯度、全部原模型与真实授权另验。
5. stageRows 以六个阶段名为键，逐项给 key、state、evidenceRef。状态用 ok、failed、pending、unknown、excluded。独立复算各计数，sourceUnitRef 指向同包 spanId。此夹具 INPUT_CLOCK 按 eventId，ENGINE_GROUP 每格按 eventId/组名五行，POST_DELIVERY 每笔有效结算按 settlementRef/ROLLING 和 settlementRef/BRIDGE 两行，TRAIN_PROGRESS 和 FIRST_USE 的成功键分别包含 trainingRef 与 actionRef。QUALITY_GAP 按观察域登记，observed.gaps 的 needIssues、needHits、unclosed 按 acceptance.md 第 4 节复算。

该工具无法单凭一套自洽文件验证其来源、完整算法、独立增益、实际绘制或权限。验收人必须回查外部固定的 CI 构建与原始采集，按学习附录复跑结构与行为，核实际参数坐标和全量首用轨迹。现场合法拒绝、无数据、零梯度和无新代须照实保留，不能强求现场出现本夹具设定的正例。
