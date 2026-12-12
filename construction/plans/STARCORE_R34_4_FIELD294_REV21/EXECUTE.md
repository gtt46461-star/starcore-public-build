# 施工入口与可复制指令

## 交给 Codex

~~~text
在 gtt46461-star/starcore-public-build 完成 STARCORE R34.4 修订21 指定批次的真实 Android 工程施工。没有限定批次时自首个未完成批次依次推进。先取 main 的 CURRENT_FINAL_PLAN.md，锁定包含 construction/plans/STARCORE_R34_4_FIELD294_REV21 的方案提交。保留修订10至21十二个同级目录。应用走 construction/r344-repair-20261128，已审基线 3d1743718be7905fd700856f6a336e26afe9f7c9，现场原报告是577311294。区分应用、方案、签发环境，不在 main 的旧应用树乱改。若应用已前进，逐项重定位，保留他人改动。若原工作树有未提交工作，另开隔离工作树。

在修订21目录读 README.md、STATUS.md、VERIFICATION.md、controls/NOTES.md、audit/work21.json。先运行 python3 -B tools/verify21.py，再运行 python3 -B tools/wave21.py work 批号 --source 实际应用目录。读取每卡的 actions、revision18、revision19、revision20、revision21、capture19、anchors、reportRoleKeys、原验收键及正反例。对照 ../STARCORE_R34_4_FIELD294_REV18/audit/registry.json 的现场检查、指标、分项、诊断、需要的原始来源。按修订16的 BATCHES.md、batches/Wxx.md 和修订17的 STATUS.md、patch/files.json 逐项核实。修订21在原验收条件上增加要求，现状冲突按同版本原件和本轮更正裁决。修订21的 patch/candidate21.patch 只用于在296原树隔离重放，已含修订17、19与20。核对本版VERIFICATION.md和patch/identity.json，阅读本版 PROTOCOL.md、origin、legacy、compare、slice、replay、lab、gen、consumer、controls 各目录的 NOTES.md。另读修订20的 RESEARCH.md 和causes、signal、train、experiments、family、queue、quality、screen、gate九个专项，并阅读修订19的sim、chain、report、loop、family、history、charts、quality、legacy各目录的NOTES.md。原修订18卡和历史验收要求继承。按卡处理修订21仍待补齐的生产水位、开放调度、证书追平、实绘和后台恢复，按每卡选择正确改动，不得把整个候选塞入一个批次或移植旧的签名、构建身份、规则指纹。

对照后报状态处理退役冲突。评分依赖检查须贯通最终寄存器和结果回到下一次预测的路径。分别验证未加公共项、禁用更新、去支、公共项、原亲本、双亲和最终版本。冠军挑战与可追溯血缘分别登记。只命中三次对零次、删除旧样本造成的升率、缺失亲本与全程恒分均不能证明改进。

严格分开提案、结构、可执行程序、完整训练、消费、去重行为、独立注册、有效证书和唯一正式已结。先修归因缺失、恢复赛前到结算的时序和真实概率，再按原子、矩阵、结构和新机制做开放调度，窗口或参数变化只计变体。按原风险门和独立未来检查，不以候选数量、恒分校准、短窗赢家或局部反例通过来授证。

逐卡实改原生产入口、消费者、必要迁移及自动测试。提交前列出故障最短重现和修前输出，提交后用同一条件反证并读回原始结果。保留旧导出、签名覆盖、旧库、有效旧算法及追溯能力。不能把无数据填成零、把读取失败当业务失败、把服务启动当业务运行、把调参当新族、把旧成绩当新证书，不能删检查、削弱阈值或用旁路替代正式入口。必须维护单位置固定K3、PIT、影子和正式分账、正式唯一决策和幂等结算。无授权不得进行实际资金操作。

W01 先做报告、能力取证接口和真实生产采集，再做本批工程验收。其余各批先检查上一批发布锁，按卡号完成本批。原有共同接口在第一次需要时落地，后批联测不能用于提前签收前批。W07、W08 的结构创造和研究动作应留真实可复现的因果证据。W09 证书、独立未来和正式出手只能按原合法门判断。W10 用整包重跑，包含后台、旧库、图表、重复报告、恢复与旧逻辑回归。对真实未满足的条件输出阻断与缺件，继续完成可独立进行的工作。

只用修订21 tools/wave21.py 的 work、binding、index、candidate、published 入口，沿用原签发端、报告保全、发布和下载读回要求。报告类正例从真实 repeat_export 和原生产片段采集，不能复制生成两份回执。不得将测试夹具、历史294、旧APK或一份截图作为本批新原件。原件留在受控证据目录，不向公开仓库提交私密信息。逐批输出原问题和证据、文件和方法、实际变更、正反例结果、剩余阻断、对应提交、原签名 APK 或阻断原因、下载重验和下一批前置。工程主机、签发、安装后运行、现场报告和未来表现分列，无实证绝不签收。仅做指定批次时，完成该批并如实汇报。
~~~

## 源码定位

先读 [335 个变化引用的逐项定位](audit/anchors.json)。基准树 989 条应用引用匹配，另有 2 条属于独立签发仓。隔离候选树出现 REMAP_REQUIRED 时，查 work 输出中同条 review21 的 prior、suggested、review、oldHash 与 proposedHash。仅在该文件实际字节与审过的候选完全一致时提供建议位置。修改区间由本批原责任人逐个核对输入、调用者和下游回读。若真实后续版本继续更改，不得按此位置直接覆盖，也不能抹掉重定位标志。

## 两个容易遗漏的交接点

1. [逐项新格式](../STARCORE_R34_4_FIELD294_REV19/sim/NOTES.md)、[完整报告原片](controls/NOTES.md) 与 [修订 18 角色](../STARCORE_R34_4_FIELD294_REV18/gates/NOTES.md) 同时生效。先实现真实采集，再用 index。不得把历史目录、反例脚本和测试样本直接当作新验收包。
2. W02 至 W10 的 binding 默认复查前驱证据链。传入源码和构建工具时还会只读复验既有发布。执行每一批前先看 [断点和前驱要求](../STARCORE_R34_4_FIELD294_REV19/chain/NOTES.md)。如果没有历史发布原件，先按实际可核实的首批开始，不得用虚拟签名或虚拟上传填锁。

## 使用顺序

以下为 Bash。事先设置 APP、PLAN_REPO、PLAN_COMMIT、EVIDENCE、ANDROID_BUILD_TOOLS 的绝对路径或提交值。每轮从独立的空证据目录开始，在同一轮十批间保留前驱锁。若有较早轮次签收，按原物保全旧锁并在新目录重新采证，禁止伪造前驱。已有的构建与签发步骤见下方原交接。work 只读取定位，binding 只生成绑定信息。

~~~bash
set -euo pipefail
W=W01
mkdir -p "$EVIDENCE/$W"
python3 -B tools/verify21.py
python3 -B tools/wave21.py work "$W" --source "$APP" > "$EVIDENCE/$W/work.json"
python3 -B tools/wave21.py binding "$W" --source "$APP" --build-tools "$ANDROID_BUILD_TOOLS" --evidence "$EVIDENCE" --plan-repo "$PLAN_REPO" --plan-commit "$PLAN_COMMIT" > "$EVIDENCE/$W/binding.json"
# 完成原工程、构建和独立实测，留下逐项原件和 observations.jsonl 后再执行
python3 -B tools/wave21.py index "$W" --evidence "$EVIDENCE"
COMMON=(--evidence "$EVIDENCE" --source "$APP" --plan-repo "$PLAN_REPO" --plan-commit "$PLAN_COMMIT" --build-tools "$ANDROID_BUILD_TOOLS")
# 对接原候选作业并采集所需回执后执行
python3 -B tools/wave21.py candidate "$W" "${COMMON[@]}"
# 授权签发、下载重验并另写 receipt.json 后再执行
python3 -B tools/wave21.py published "$W" "${COMMON[@]}"
~~~

[早期收据](../STARCORE_R34_4_FIELD294_REV10/BATCH_RECEIPT.md) · [签发改造](../STARCORE_R34_4_FIELD294_REV13/gate_release.md) · [保全交接](../STARCORE_R34_4_FIELD294_REV13/gate_handoff.md) · [集成](../STARCORE_R34_4_FIELD294_REV14/INTEGRATION.md) · [逐项材料与 XR04](../STARCORE_R34_4_FIELD294_REV15/EVIDENCE.md) · [按对象采集](../STARCORE_R34_4_FIELD294_REV16/COVERAGE.md) · [末批对象](../STARCORE_R34_4_FIELD294_REV17/audit/NOTES.md) · [质量、对象与报告回读](controls/NOTES.md)

本轮没有提供实机新作业正例，不能跳过签发直接运行 published 并要求成功。授权、身份或设备缺件不阻碍独立代码检查与主机负例。不要把尚未取得的自然未来数据当作本批工程代码的前置条件。
