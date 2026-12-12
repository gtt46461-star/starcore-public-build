# 验收程序的三处漏验和修正

影响 W01/A01 的采集、W07 与 W08 的对象、W10/A30 的跨期复验。复核使用 [wave17.py](wave17.py)、[regression17.py](regression17.py) 和 [主机测试记录](results17.json)。原来的 1,504 个验收编号和批次保持不变。新增的是既有验收项的核对规则。

## 1　末批复测会丢掉 165 个对象的业务步骤

修订16 的 tools/wave16.py 在 cases 函数只对 kind=object 调用 objectgate16.bind。W07 的 62 项和 W08 的 103 项会核对具体环节。到了 W10，同一对象的 FINAL/OBJECT/… 归类为 report_regression，无法进入上述分支。用 522 个键齐全的 W10 合成输入复现。只给这 165 项通用计数和普通片段，原版 cases 接受。这里验证的是验收程序，未证明已有 APK 或已发布记录使用了这类材料。

修订17 先逐项核对原对象、caseKey、A30 和末批编号的对应关系，在内存中让 165 项重新走原业务步骤校验。仍沿用修订16 的 COVERAGE.md 和 objectgate16.py，重复提取的原片在同一批的所有角色中查重。对 FINAL/OBJECT 使用 W10 当批运行的完整编号作为外层 id、facts.id、trace.id、首段 parent 的第一个元素和负例 rejected。owner 用 A30，caseKey 维持对象的原始值。主批和末批各自采集，不能把旧片段改名交给 W10。共 495 个错误角色逐个被拒绝。补齐步骤后，完整模拟批次通过，原件索引摘要不变。

## 2　负例指向别的验收项仍可能被接受

原 projection 对普通项只检查 rejected 非空，readback 不空，没有核对被拒对象的编号。对 W01 全批改成无关编号，重新构建索引，原程序仍接受。现要求所有负例的 value.rejected 严格等于外层 id。只要原始读回带 unauthorizedWrites 就必须为整数 0。对象项仍按既有合同强制要求该字段及对应 caseKey。用每个验收键分别做错键、写入次数冲突两种测试，3,008 次均被拒绝。

## 3　XR04 同时核对公布时点和独立期的排除字段

在统一时间基准下，首段、全部已计分独立期、后段每次开奖首见 firstSeenAt 不得早于对应权威开奖 openedAt。原件有时钟差时保留记录，查清时钟口径后再验，禁止改数补齐。独立期 EXCLUDED 投影只保留登记、期号、规则、排除原因与该期开出时点等字段。实施时将原始开奖值及动作留在原始记录，排除行不得夹带 drawNumbers、drawHash、position、actual、numbers、hit、settlement、freeze、deadline、frozenAt、firstSeenAt 或 settledAt。对三个首见时点和两种夹带情形逐一重算相关摘要，原校验放行的五个反例均被新程序拦下。

## 运行与交接

在修订17 根目录执行。要求修订 10 至 17 同级。也可用 --plan 指向原修订16目录。变量含义与修订16 的 EXECUTE.md 相同。work、binding、index、candidate、published 全部换为以下入口。其余编译、签发、Android 原件、版本、原件读回、前驱链及远端账要求继续执行。

~~~bash
set -euo pipefail
python3 -B audit/wave17.py selftest
W=W01
mkdir -p "$EVIDENCE/$W"
python3 -B audit/wave17.py work "$W" --source "$APP" > "$EVIDENCE/$W/work.json"
python3 -B audit/wave17.py binding "$W" --plan-repo "$PLAN_REPO" --plan-commit "$PLAN_COMMIT" --evidence "$EVIDENCE" > "$EVIDENCE/$W/binding.json"
# 原应用构建、运行、获取当批独立原片及 observations.jsonl 后
python3 -B audit/wave17.py index "$W" --evidence "$EVIDENCE"
# 取得真实候选收据及作业结果后
COMMON=(--evidence "$EVIDENCE" --source "$APP" --plan-repo "$PLAN_REPO" --plan-commit "$PLAN_COMMIT" --build-tools "$ANDROID_BUILD_TOOLS")
python3 -B audit/wave17.py candidate "$W" "${COMMON[@]}"
# 原签发端发布同一候选且独立下载读回，另存 receipt.json 后
python3 -B audit/wave17.py published "$W" "${COMMON[@]}"
~~~

绑定先对照原 10 至 16 版的 Git 内容，再对照修订17 清单、清单内文件与提交中的整个目录。planCommit 必须为包含修订17 的准确提交，planSha256 改取修订17 的 SHA256SUMS 文件摘要，contractSha256 保留修订16 的 contracts16.json 摘要。应用嵌入和签发端都读取同一个 binding.json。旧收据不允许改写。selftest 使用临时目录，只测校验器。没有实机、原始业务读回及签发证据时，禁止据此宣布应用通过或取得交易资格。
