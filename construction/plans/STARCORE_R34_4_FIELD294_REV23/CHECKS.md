# 校验与现场采集

## 复核命令

从压缩包的修订 23 目录或仓库对应目录操作。需 Python 3.10+ 和 Git，复跑 Java 实验用 JDK 17。只读校验不要求申请签名、公开原报或交出设备。基础复核读取本版哈希、前版本验证链、十批工作单和反例。原始材料复跑时提供干净的基线应用目录和未解包的原报外层 ZIP。

```bash
python3 -B tools/verify23.py
python3 -B tools/wave23.py work W01
# APP296 和 REPORT294 分别指向基线检出目录及外层报告文件
python3 -B tools/verify23.py --source "$APP296" --report "$REPORT294"
# 若只具备基线源码，可单跑 AST 与交叉试验
python3 -B tools/verify23.py --source "$APP296"
```

|输入|锁定值或清单|
|---|---|
|应用 296|`3d1743718be7905fd700856f6a336e26afe9f7c9`，[原 114 个文件](../STARCORE_R34_4_FIELD294_REV22/audit/source.json) 加 [新 13 个](audit/additional.json)|
|手机 294|应用来源 `8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78`，外层原报 SHA-256 为 `48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264`|
|上版|方案提交 `03ff3683d182eaa1515d8e30787711e9ec241f24`，ZIP SHA-256 为 `b25e4c4b596474f4ddb42484b69d2f6120b25a61248424357e4f670ada431102`|

[复跑程序](lab/reproduce.py) 在临时目录内从干净 296 文件依次应用修订 21 的 `ResearchContextR30R1.java` 对应片段、修订 22 的四份差异，核对六个结果 blob，然后才叠加本版四文件差异。`AtomInputPlanR23.java`、`BranchR23.java` 是新辅助类。不要把整份旧补丁或测试适配器合入生产。复验基线与施工树分开。上版实验若也要重跑，请在修订 22 目录单独运行其带 `--source` 和 `--report` 的复核命令。

[时间和训练](lab/clock.py) 沿用主机特征适配和临时执行预算，读原会话数值核心。[交叉](lab/breeding.py) 用确定性排序替代生产故障画像优先级。[新组合](lab/discover.py) 抽取实际评分算子并用固定日历比较。Java 片段、受控驱动和隔离索引仅能证明本试验所测范围，不能证明后台时延、数据库事务、生产出生数或真实资格。

## 两端如何采集

保留 [修订 22 接口](../STARCORE_R34_4_FIELD294_REV22/CHECKS.md) 的三个 `R22.Axx.*` 字段和原负例。仅扩展 31 张母卡的两个正例。每个角色的 `R19_CASE_1` 原始 trace 在 `capture` 同级增加 `cases23` 列表，不能只把它放在 observations 值内。每条 trace 继续绑定同一构建、角色、任务、入口和原始证据摘要。`observations.jsonl` 的 `value.facts.capture` 必须等于原片 `capture`。其他原键、负例、报告、对象与最终复验规则继续有效。

1. `work` 的 `revision23[卡号]` 与 [场景原表](audit/scenarios.json) 一致。`ids` 为强制完整集合，每个角色逐项一次，其他扩展试验另存原片，不挤占这些键。`measure` 沿用原名，`GE.expected` 保持修订 22 原下限，`actual` 为本版真实覆盖场景数。通过时 `mismatches` 为 0。生产和独立读取各 1562 个投影，不新增原始合同键。
2. 每项恰有四个字段。`scenario` 取原表键，`input` 是预登记的业务输入对象，含来源版本、原件内容指纹、必要分区、故障条件及重放种子。`observed` 为实测对象，含该卡 `field` 指定的领域键及 `details` 对象。`details` 至少要有一个直接数值，另附可复核的业务实体、动作与状态差。`expected` 为预登记规则在独立原件上得到的同型预期。不可由实测拷贝。校验按规范 JSON 字节相等，布尔不能当整数，空值、非有限数和空容器不能作证。无样本用明确原因与实际零分母。
3. 每项摘要为 `sha256(g.canon([卡号, scenario, sha256(g.canon(input)), observed]))`，小写十六进制。`g.canon` 为按键排序、UTF-8、无 ASCII 强转、无额外空格的 JSON，禁 NaN。对预期独立生成同一投影，各自升序去重得到 `evidence.actual` 与 `evidence.expected`。输入的公共业务身份一致，两端不得共享预填输出、运行路径或角色特有编号。真实路径、原始毫秒值、只读 SQL 和写入前后原片另留于受控证据目录，交第三方复算。
4. `pinned` 中 892 项追加固定规则。其余 670 项依据事先登记的业务对照独立判定。A06 的 `HARD_FAILURE` 表示不得转成可重试基础设施分类，原 Java 空分类与真实异常原因一并保留。A17 的 45 格使用原事务及回执，不可只提交真值表。A28 的 `NONE` 仅表示受控单方法未报拒绝原因。A31 的 `isolatedReadback` 是候选阶段隔离传输副本，真实发布阶段仍要独立授权下载。
5. A20 差窗键为 `形态|位置|原短窗-原长窗|提示`。`direction` 为右窗减左窗的符号，`details.left / right` 为实测整数窗口。A21 的 `offspring` 取 `REJECT、CHANGED、NO_GAIN、GAIN、RETAIN` 中的实际结论。CHANGED 必须有 `details.sameWindow=0` 和 `details.unchanged=0`，结构改变仍须单独复核有效性与全库重复。A24 每类错误输入按种子 0 至 127 顺序记录 `details.seeds=128` 与 `details.errors` 长度 128 的逐种子错误计数，零错误才通过。`emptyRng` 检查无提示时调用方随机状态。九组补测和修订 22 的原 512 组都要执行。

## 反测结果和不能自动判断的事

[自测](tools/selftest.py) 31 个格式正例、316 个反例，另验证旧摘要检查单独调用时 31 组无绑定列表均可通过。[真实索引命令的临时回归](lab/indexcheck.py) 使用原报定义和临时工程夹具，十批各缺一项时均拒绝，且不生成正式索引文件。恢复后 4512 条模拟角色记录经同一 `index` 命令，在临时目录通过。见 [分批记录](audit/index.json)。

签收还要逐项查运行者、预登记输入、独立采集过程和原生业务结果。脚本可以发现列表无来源、漏项、重复、部分错误方向和结果改动，无法仅凭两份一致的 JSON 排除协同造假或判断所有业务含义。禁止拿本目录模拟数据作为施工证据。`binding` 需要实际 Git 方案检出和提交。`candidate`、`published` 继续核前驱、报告、真实源码、构建、签发和下载。计划通过与工程交付分开列示。
