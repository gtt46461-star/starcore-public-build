# 质量、产量和图表回读

## 边界与接入

保留修订 19 的原检查、计划绑定、分波顺序和临时索引。新入口 cases 在原 cases 返回之后调用 `enforce_cases(base,job,spec,v,gate)`，reports 在原 reports 返回之后调用 `enforce_reports(base,job,spec,v,gate)`，均返回原摘要。这里 v 与 gate 来自 wave19，沿用它已载入的 report19 数字序列化器。after_export、repeat_export 及 fiveJobs 分别读取，任何一份不一致都不签收。只完成工程一致性检查。无权发证、证明自然优势或授权出手。

在本版目录执行以下本机回归。所有改动只在临时目录或内存中。

~~~bash
python3 -B gate/test.py --source "$BASE296" --candidate "$CANDIDATE19" --field "$FIELD294" --plan "$REV19"
~~~

## 逐项对照

| 原实现位置 | 复核契约 | 为什么仍需独立验证 |
|---|---|---|
| ReportSnapshotR30.java 第 172、254 至 261 行 | 以原生数字格式重算事实及写入摘要前的水印。拒绝负数、布尔计数、命中超出动作、动作超出实验期行、独立期超出实验期行、有效证书超过合格实验或原表总量 | 本摘要仅覆盖分离的事实与水印，不能独立证明数据库真实或同名对象不同源 |
| MetricEvaluatorR29.java 第 56 至 90、186 至 199 行 | Q01 仅在有动作和命中时计算 hits/acts。主动实验重叠期统计只能是 DESCRIPTIVE_ONLY。Q02 在正式行和 ACTIVE 证书同为 0 时为 NOT_DEPLOYED。Q03 至 Q06 在现行导出端只记录来源。Q07 计数保留 0 和非零，均为 RECORDED_UNVALIDATED | 不能据此计算已验证且互补的独立资产数量。改进导出端时应分版本增加逐资产原件合同及对应验证，不能直接把现有状态改为 PASS |
| Q08ReportProjectionR325.java、ReportAssessmentR33.java 第 13 至 87 行 | Q08 保持合成角色，与注册和试验源核对。按 36 项工程、7 项自然、5 项设备子集、1 项合成分别重算失败、待证和总评。当前报告的 SNAPSHOT_PROJECTION_ONLY 不进入 verifiedMetricIds | 合成结果不能计入自然资产。此处未独立重算合成检验的全部置信区间 |
| ReportR27.java 第 194 至 221 行及 ReportR29.java | 逐章核对 commonMetrics、metrics 的数值、首章全套胜率统计和摘要，核对总评与各章自然、设备结论 | 章节数据与报告采集事实不一致时拒收 |
| ReportObjectIndexR30.java 第 19 至 39、85 至 114、169 至 178 行及 ReportResearchConsumptionR343.java 第 150 至 166 行 | 核对 29 个旧图、18 个研究图、20 个矩阵的运行引用和状态，核对能力生命周期副本。当前产生量和历史缓存分开，BORN、非 BORN 回执分开，保留 R11、R14、R18 只读语义。复核内联帧字节、对象身份和展示点数 | 缓存引用、产出次数、消费次数均无法替代可见数据点或配对效果。截断展示不能外推全库。统计表在对象测试单独验证 |

回归保留旧版的结构夹具。临时对照样本先由修订 18 的 field_projection 及修订 19 的 verify_document 读取，再由本版拒绝矛盾投影。测试会同步修补分离报告摘要和相关对象索引引用，未改原始报告或真实档案。该结果只证明这两个局部读取器的覆盖缺口，不能推断旧版整个设备流程已经接受伪造档案。

## 对象证据的新增字段

沿用 R19_STAGE_1、原链接和角色独立提取。每个 OBJECT 和 FINAL/OBJECT 的正向受控业务对象均增加 `business.projection20`。样例生成见 test.py 的 projection 和 wrapped。字段如下。

- 每阶段有 stage。source 提供 rows，每行有唯一字符串 id 和非空对象 payload。行数与 sourceCount 相同。
- 后续各阶段保留 inputHash 和 previousHash。前者为 [id,caseKey,objectKey,run,rows] 的规范摘要，后者为上一阶段 projection20 的规范摘要。使用 guard.sha 的 UTF-8、键排序、无空格编码。
- frame、page、query 的 points 至少有一个有限数值，点有 id、value 和去重的 sources 原行 ID 列表，另存 unit。icon 提供 resource、正整数 visiblePixels。draw 提供每个点的 marks，含 id、原值 value 和正整数 visiblePixels。unit 阶段复核单位。drill 选择 point，并回读其完整 sources 行、value 和 unit。零值合法。
- RESEARCH_ACT 的 action 有 actionId、point、proposal。consumption 有同一 actionId、consumer、receiptId。followup 有相同 actionId、consumptionId 指向消费回执、独立 receiptId、有限 observed 和 unit。允许负结果。只读对象不要求触发研究动作。
- 非图表对象后续每步保留 measure、unit、有限 observed、非空 artifact 及其 artifactHash，下一步必须回指上一投影。检查覆盖对象链的证据存在与一致性，具体算法正确性仍由专项反例与原始执行记录验收。

实际业务为空时仍如实报告空因。工程正例使用独立的受控输入验证非空绘制和钻取，不能将受控输入写进用户数据库。像素数的真实性、完整机器帧、算法因果关系、设备表现需要实际采集和独立复核。本工具不解码屏幕图像，也不会从普通 case 自报的相等断言推导业务成功。
