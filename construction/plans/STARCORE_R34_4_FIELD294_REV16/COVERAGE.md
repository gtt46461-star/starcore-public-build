# 检测到的每个对象怎样跟到代码和业务证据

<a id="cv01"></a>

## CV01　按原件逐项验收 165 个对象，防止一个通用计数代替全部结果

**W10/A30，A03、A20、A23、A24、A25 联验。** 在 W01 先建立原件读取与适配，W07 和 W08 按当批对象逐项执行，下述要求从所属批次开始生效。W10 重新对照整条应用链。原诊断入口见 RepairDiagnosisR32.java:219–266 和 CapabilityNeedDiagnosticsR335.java。与 [DG03、DG04](DIAGNOSIS.md) 同时施工。

[165 项逐行索引](audit/objects16.tsv)从 294 原件关联旧案例、合并批次与 296 源码文件，caseKey 逐项相等。82 个能力对象、20 个矩阵、18 个研究图、29 个统计对象、16 张逻辑表，原报告只有 12 种来源文件与方法组合。149 项 ran 为 UNKNOWN，16 项无该字段。原八类需求的 15 条观察关系只直接覆盖 12 个对象。另 153 项均给出拟查方向与反例，不把新分配当成手机原来的归因。

**如何读表。** originalNeedEdges 是实际关联，NONE 表示原表没有。其右三列为本版测试类型、建议复核方向和一条代表性用例。firstGap294 与 causeEvidence294 保留报告原值。fileTriage296 从 [DEX 清单](LEGACY.md#dx01) 读取，文件有路径也不能证明具体对象执行。矩阵的能力入口和数据入口可能描述同一矩阵，两个入口都测，业务计数去重。新增开放对象另用版本化分页目录和稳定身份，165 项是历史兼容基线。

**修复工程侧漏验。** 旧通用校验能比较 producer 和 consumer 的 facts，但同样不具体的计数也可能一致。现在 [objectgate16.py](tools/objectgate16.py) 从清册指定不同业务步骤，未到终点不能用正例签收。正例来自隔离工程运行，手机自然结果另填，不能为通过工具伪造图或实际成绩。

- 每个 OBJECT/… 原索引及三种观测保留，正例 value.scope 固定 ENGINEERING_ONLY。facts 必备 id、caseKey、run、objectKey、type、sourceCount、mayAuthorizeReal=false 和 links。工程正例要有合法输入且 sourceCount 为正整数。不能产出时提交明确拒因和无副作用读回，修后还须另跑合法正例。负例 value.rejected 等于该键，readback 包含对应 caseKey 与 unauthorizedWrites=0。
- 每个阶段记录 stage、parent、businessHash。首个 parent 为规范 JSON 数组 [id,caseKey,objectKey,run,sourceCount] 的 SHA-256。后续为前一项完整对象摘要。businessHash 为该阶段业务原件对象的摘要。规范编码为 UTF-8、键排序、无多余空格、禁止 NaN。每段的实际业务对象至少含本对象独有的可复算字段，如原矩阵轴和数值、原始目标和可见截止、图页数列和选中点。摘要一致仍需业务专用测试。
- 两个正角色各有独立 trace JSON，含 identity、id、kind、run、entry、objectKey、caseKey 与 records。对应每一步给 stage、parent、business 及该角色独立导出的 extract 文件引用，按本批相对 path 和 sha256 逐个核。共享大文件时从固定原件导出可核定位的独立小片，不能单纯改名或加随机数。报告状态、截图及哈希不得代替真实交易与消费者读回。

| 对象类型 | 必须读回的阶段 |
|---|---|
| FAMILY / EXPERT / IDEA | 来源至编译、提议或程序，再到评估和实际消费者 |
| MODEL | 来源、训练、权重、重放、推理 |
| CONTROL | 来源、种子、比较、拒绝正式应用 |
| MATRIX | 来源、坐标轴、张量、读取、消融 |
| RESEARCH_ACT | 来源、图帧、图标、绘制、点击、动作、消费、后续效果 |
| RESEARCH_READ | 来源、图帧、图标、绘制、点击。R11、R14、R18 保持只读 |
| PANEL / TABLE | 图页查来源、查询、图标、实绘和点选。逻辑表查来源、分页、绘制、单位和追溯 |

实际字段枚举及顺序以工具 STAGES 为准。每项有独立的 UI 或数值业务反例。使用真实工程采集器检查故障前后原件来源。通用脚本检查结构、归属、链和文件一致性，无法单独鉴别伪造业务或替代设备运行。业务未验不得签为完工。
