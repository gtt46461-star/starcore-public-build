# 从 294 报告的判定追到实际责任卡

修订 9 对此部分的补正见[本版施工与核验](REV9_AUDIT.md)。

96 个检查都有两种职责。读不到原件先归 W01/A02 修报告读取；领域结果由相应卡处理。已执行、正文存在、条件不适用、证据不足、算法失败和业务未运行分别保留。此版直接重读 4 个 catalog 页面中的 96 对定义与结果，同 R31_SEMANTIC_RECEIPT 的执行、领域、健康及完成状态逐项比对。新增一份按原文摘要定位的清单，并将原覆盖表补上唯一领域牵头卡。[96 项与 51 条原始子判定](audit/diagnostic_routes.json) · [旧指标及对象覆盖](REPORT_COVERAGE.md)

| 294 原件 | 还原后的原因 | 责任与施工验收 |
|---|---|---|
| RSEC-070、071 及 074 的 B14-F130 | 070 和 071 以不同栏目复用同一份 17 子项审计，报告摘要及 17 个子哈希一致。10 PASS、5 WATCH、1 HARD_BLOCK、1 UNAVAILABLE。唯一硬阻断是 PRODUCTION_RUNTIME；OWNER_CONFLICT 单项 PASS、ownerConflict=0。074 仍把组合失败列到 CODE_OWNER，并给出重复写者的通用影响说明。 | A03 调整 collectOwner 与对应快照入口，分别记录组合状态、实际失败的子规则、引用摘要、显式 owner 冲突状态和首次失败的业务阶段。当前实例路由 A13，再按请求、冻结与结算原件分派 W03/W04；真正出现第二个权威写者才由 A30/A28 按冲突证据处理。保留原组合 FAIL 与两个旧版栏目。 |
| RSEC-052、061、066、078 | 052 的当前版本有界视图有 22 个 eligibleObserved，覆盖 0；最近 30 个实际开奖的视图是另一分母。066 标 BLOCKED_UPSTREAM 时 NUMBER=64/100、RANK=0/1200 绑定的是 202612020443 的冻结束。该期与此报告最新开奖 202612060327 不同。 | A03/A13 同时写“当前目标”“被读取的历史目标”“选择理由”“未满足何种前提”。A22、A26、A28、A29 各自核数值面、校准、排序和反事实，保留其固定输入。若当前缺冻结，显示该状态与历史对照；禁止只用这 64 行评价当前策略。 |
| RSEC-069、074 | 概率/算法审计内有 11 个分项；Finding 账内有 14 行，含 FAIL、NOT_PROVEN、RETEST_REQUIRED、WARN、OBSERVED 和 PASS。正文的 confidence 可以是诊断排序权重。 | 逐项保存原哈希、状态、主责卡与同一对象下的复测。固定 K3、1200 动作、泄漏、概率归一化、独立测量、消融各验其正式来源。原文标观察/待证的项目，不能因为表格完整就判实效成立。 |

**具体代码。** 在 296 的 CodeOwnershipCompletenessAuditEngine.java 的 Report 汇总与 PRODUCTION_RUNTIME、OWNER_CONFLICT 两个规则处保留原语义。LiveResearchDiagnosisOrchestrator.java 的 Stage.CODE_OWNER 组装有运行和报告快照两条（1782–1794、3174–3186），两处应共用同一结构化读法，下游由 Stage 生成 Finding 的地方保留 originRule、originHash、target 和 condition；业务停滞与真冲突可并存，分别输出。K3FailureDiagnosisEngine.java 的 frozenArtifactR342（183–220）使用最新已有 ISSUE 行，按 target、bundle、contract 查询子面；把所请求当前目标和历史参考的取值范围随结果传出，两者显式比较。阶段收据绑定原先可重开的 bundle；缺任何必要身份用 UNKNOWN 并保留原历史行。

**必须复演的四种状态。** ① 现有 294 真值只命中业务停滞；旧总章仍显示其 HARD_BLOCK。② 同源隔离工程场景制造明确的第二个 owner，业务仍健康，只出现权限冲突的整改项。③ 两者同时命中，两条原因及责任均保留。④ 新目标没有冻结而旧目标有部分概率面，当前算未冻结；旧面的实测 64/100 仍可追溯。在这四种状态下，运行端与报告端返回相同子键、原件哈希及作用域，出手权限继续由原 Gate 授予。下一份手机报告按新来源独立读；不得把 294 的实数硬编码成新数据预期。
