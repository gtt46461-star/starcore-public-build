# 施工与重放

## 先重放候选改动

致施工人员。使用 Git、Python 3.11 以上、完整 JDK 21（java 和 javac）并在修订 17 目录操作。保留同级修订 10 至 16。不要使用 Python 的优化模式。BASE296 为包含已审提交的本地 Git 应用仓。ANDROID_JAR 指向 Android 36 平台 android.jar。FIELD294 指向原报告内层的 DIAGNOSTIC_SCOPE.json 所在目录。原手机报告、API 密钥、签名和 SDK 均不放入公开包。

~~~bash
# 仅核底稿及验收程序
python3 -B tools/replay17.py
# 实际从 296 原提交另开工作树，先验修前，再应用、测试和核对树
python3 -B tools/replay17.py --source "$BASE296" --android "$ANDROID_JAR" --field "$FIELD294"
# 需要保留候选源码时，使用尚不存在的全新绝对目录
python3 -B tools/replay17.py --source "$BASE296" --keep "$NEW_CANDIDATE_PATH"
~~~

缺原件时可省略 --field 并说明未复算 294。省略 --android 时跳过全 Java 类型检查。默认重放在临时工作树进行，结束后移除该临时树；--keep 只保留新建树和暂存改动，不提交，不自动改分支。补丁包含生成身份文件，不同源码树严禁生套。修订 16 另有完整原始归档复核程序，参阅[原件重开](../STARCORE_R34_4_FIELD294_REV16/VERIFICATION.md)。

## 可交给 Codex 的指令

~~~text
在 gtt46461-star/starcore-public-build 中真实施工 STARCORE Android 指定批次。先读 main 的 CURRENT_FINAL_PLAN.md，锁定包含 construction/plans/STARCORE_R34_4_FIELD294_REV17 的完整方案提交。保留修订 10 至 17 八个同级目录。应用分支 construction/r344-repair-20261128，已审基线 3d1743718be7905fd700856f6a336e26afe9f7c9，原手机报告是 294。核实签发分支、应用分支和方案分支各自身份。若应用已前进，按最新合法后代重定位，保留其他人的修改，不要取 main 的旧应用当作施工树。

先看本版 patch/files.json、STATUS.md 与各组 NOTES.md。candidate.patch 仅供独立原树重放和按批移植。不得把整套候选一次塞入某一批冒充签收，不得原样移植身份文件，使用实际批次提交及原批准流程重建规则和构建身份。现场余项逐条实改，既有测试补充为设备测试。不得使用旧版验收工具单独签收。

从修订 17 目录运行 python3 -B tools/replay17.py 和 python3 -B audit/wave17.py work 本批编号 --source 应用目录。沿本版 README、STATUS 与修订 16 的 BATCHES 和 batches/Wxx.md 逐卡看证据和代码，打开关联专项及底稿。保留修订 16 的合并清单和专项，修订 17 的补强校验器优先，保留 15 的专项、EV01 及 14 的四项交接和各专题原始要求，保留 13 原交接、12 现场复现、11 全树定位、10 文件和回退要求。将每个 REMAP_REQUIRED 旧定位映射到现行方法，附 git diff 与通过的实际回归。修前反例在独立、干净的 296 目录运行。

批内按母卡编号依次改原工程入口、原数据表迁移、原生产者、实际消费者与自动化测试。每批可独立编译验收，前置只取已存在的原件与以前卡的成果。后批接入新消费者时重测联验键。遇到会阻断当前必测功能的交叉问题，将必要最小修复和测试列回原责任卡，保留后批复测。W01 依照 CV01 建立按对象采证的接口，W07、W08 分别按对象交付并验证。W10 做整链复验。同步测试旧研究开关不再误关闭新调度器，旧反馈队列必须获得有限时间内的推进。W01 先打通签发、应用身份与证据适配器，保护原菜单、同库和旧归档，修复普通读取。不得以新增假服务、清库、改状态、改版本、写演示数据或生成自测 PASS 代替实改。

按本版 README 的关联故障场景从源到终点复测。执行 EN01–04、MX01–05、OS01，覆盖短历史和绑定缺件、首轮权重的验证隔离、新分子来源遍历。复验 OW01–05、UI01–05、SV01–05 和 DG01–05。复测 DX01–03，旧程序只经已验证适配接回。

后台每期独立执行，开奖 T 仅提交一次，T 的结算和 T+1 的赛前请求分别调度。区分实时、历史、影子、开发、封存实验和正式交易。记录每秒轮询、开奖后 1 秒内提交结算、5 秒内下一期决策及赛前保护线的实际分母和超时。禁止事后补签，单位置 K3，原权限和唯一正式门不变，热库不超过 5000 期。关闭界面、断网恢复、旧回调、重复和乱序、重启、低空间、数据库忙和连续导出都走真实入口。

真正实现从原子、分子、因子、矩阵、失败样本与反事实对照产生可执行新结构，开放思考、思路、策略族和版本登记，保护历史协议。改系数、位置、名字、窗口或复制代数不算新家族。先做可复算的历史快速分拣，固定图评分与深度模型数值更新分账。每期沿真实冻结、开奖、结算、训练、分析、动作、子代、消融、回训及淘汰追踪。新机制和学习型任务须由原工厂和普通后台实际生成并能在重启后继续。报告全部尝试、吞吐、有效率和最早停点，不能只给最优曲线。18 张研究图逐项验生产、绘制、动作、消费与效果，只读项单独验。29 个统计对象和 16 张逻辑表逐项核来源、图标、分页与空值。

资格从预登记、未曝光的独立未来取得。合格者应按时参加主链，用户授权并由原门正式采用后只能产生一笔真实交易和一次结算。不满足则保留拒因。历史成绩不能借给新子代，用户关闭必须拦截。工程正例使用隔离环境驱动原鉴权，不得直接写证书或替用户执行交易。回放 QF01、QF02，坚持原门校验。W10 按 EV01 实跑 XR04 跨期同源轨迹，不能拼接不同模型、日期或设备的计数。检查失败回到最早责任点修复再测，拒绝以宿主脚本替代 Android 运行。

每批以原分配器提升版本，保留原包名签名和可覆盖升级。用 audit/wave17.py 生成 work 和 binding，将完整绑定嵌入真实应用构建。按 XR01 与原交接文档从原件导出 observations、changes 和导出保全证据。依次跑 index、原签发候选作业和 candidate。通过后由原签发流程发布同一包、重新下载并验证 APK 和安装 ZIP，执行 published 并核远端账。连续执行时前一批的发布锁是后一批的前置。不得改写旧签收、跳过前驱或发布私人手机原件和密钥。缺签名、设备或新现场时完成可做的实改与工程测试，分别记待签发、待运行、待现场，不得伪报已完成。

交付指定批次的真实提交、文件和方法、每项修前修后证据、测试命令与日志、未通过项、版本和下载校验结果。合并多个批次执行仍逐批签收。按下方本次范围开始实际改代码。
~~~

## 命令与输入

在修订 17 目录使用 Bash。APP 是实际开发树，PLAN_REPO 指向方案 Git 仓，PLAN_COMMIT 是本次固定的 40 位提交，EVIDENCE 指向保留各批证据的独立目录。每个批次单独设置 W。下列命令分阶段执行，中间必须运行原构建和测试。

~~~bash
set -euo pipefail
W=W01
mkdir -p "$EVIDENCE/$W"
python3 -B tools/replay17.py
python3 -B audit/wave17.py work "$W" --source "$APP" > "$EVIDENCE/$W/work.json"
python3 -B audit/wave17.py binding "$W" --evidence "$EVIDENCE" --plan-repo "$PLAN_REPO" --plan-commit "$PLAN_COMMIT" > "$EVIDENCE/$W/binding.json"
# 使用已改的原构建与测试入口，取得独立原片及 observations.jsonl
python3 -B audit/wave17.py index "$W" --evidence "$EVIDENCE"
# 写入候选收据并完成原候选作业
COMMON=(--evidence "$EVIDENCE" --source "$APP" --plan-repo "$PLAN_REPO" --plan-commit "$PLAN_COMMIT" --build-tools "$ANDROID_BUILD_TOOLS")
python3 -B audit/wave17.py candidate "$W" "${COMMON[@]}"
# 原签发端发布同包并完成下载读回后，另写 receipt.json
python3 -B audit/wave17.py published "$W" "${COMMON[@]}"
~~~

[逐项格式与 XR04](../STARCORE_R34_4_FIELD294_REV15/EVIDENCE.md) · [材料基本格式](../STARCORE_R34_4_FIELD294_REV14/INTEGRATION.md) · [原收据字段](../STARCORE_R34_4_FIELD294_REV10/BATCH_RECEIPT.md) · [原保全和签发阶段](../STARCORE_R34_4_FIELD294_REV13/gate_handoff.md) · [签发端修改](../STARCORE_R34_4_FIELD294_REV13/gate_release.md)。[按原对象采证](../STARCORE_R34_4_FIELD294_REV16/COVERAGE.md)。本版复用 preservation13.json 名称，value 沿用 XR01 的结构，XR04 新增 EV01 的原片与日历字段。候选锁或原片改变时，保留失败目录并在新证据目录按真实前驱重跑，禁止手改锁。
