# 验收入口、错配和中断后重试

## 本轮实测

索引时，修订 18 先把 cases.jsonl 和 cards.json 写成不可更改文件，然后才检查是否缺项。每批删除最后一条，旧索引均留下残缺文件。补齐后原目录被旧摘要拒绝。新入口在临时目录先验证同一份输入、逐项引用和整批对应关系，预检通过才正式落索引，再比两次结果。试验十批均可在补齐后重新运行；首尾批同一输入重复生成的摘要一致。已写的正式材料不得篡改。预检至发布若外部还在写原片，按冲突终止，保全目录后另开新轮。预检不赋予多写者并发改证据的权限。

模拟十批全部 1,504 键，每键生产、消费、负例三角色，共 4,512 条。275 个报告键共 825 条，330 个对象键共 990 条，XR04 三条，其余 898 键共 2,694 条。报告部分利用原件作形状控制，其他使用显式合成数据。没有生成实际签名或交付。本组与 [链路试验](../chain/NOTES.md) 分别验证采证接口和状态转换。不能把两组试验拼成一次端到端真实发布。

## W01 落实输入接口，W02–W10 复用

保留 [原逐项收据](../../STARCORE_R34_4_FIELD294_REV15/EVIDENCE.md) 和 [对象阶段](../../STARCORE_R34_4_FIELD294_REV16/COVERAGE.md)。优先按 [新版入口](../tools/wave19.py) work 返回的 capture19 字段选择协议，每个键有 mode 和 binding。改接原应用与测试适配器，原始证据保留在受控目录。不得从计划或合成试验生成实机通过结果。每个角色独立抓取，消费者不得读取生产者填好的结论冒充独立计算。

- report 沿用修订 18 的原验收，并按 [报告专项](../report/NOTES.md) 附上可独立重读的完整对象。不能只给一段二进制空壳。
- integration 的 XR04 正例维持原阶段输入、时间条件与原件校验。
- object 保持既有顺序和 sourceCount。正例中每个阶段的 extract 是一个 JSON 原片，含 protocol=R19_STAGE_1、identity、id、owner、kind、entry、objectKey、run、caseKey、stage、parent 和 business。后三项与当前阶段一致。business 使用该阶段的实际投影，应含对象特定字段，例如帧的可用点数和水位、训练前后模型摘要、绘图点和单位、实际消费任务标识。不能只有成功状态、编号或总次数。对缺证的实际结果，原样保留失败原因，不能填入工程合格正例。
- case 模式的两个正例在 observations.jsonl 各保留 value.scope=ENGINEERING_ONLY，value.facts 中 mayAuthorizeReal 为 false，binding 完全采用该键 work 的 binding。capture 是非空列表，每项要有唯一 key、unit、actual、expected、operator。按原卡先固定预期值，EQ 按规范化 JSON 逐值比较，LE、GE 仅接受同类型有限数字。真实零和 false 按类型保留。举例，统计同一冻结正式提交的写入结果，键使用该期业务键和规则身份，单位为 rows，实际记录条数应等于 1。只有同一业务键生产、独立读回的值一致才成立。
- case 正例的 trace 引用 JSON 需含 protocol=R19_CASE_1、identity、id、owner、kind、entry、objectKey、run、binding 和 capture。capture 等于本角色受控环境独立采得的事实列表。binding 的 origin 为规定源键，producer 和 reviewer 是该键在原清单的责任标识，contract 是原键定义按规范化 JSON 计算的 SHA-256。相同契约仍须有不同角色、不同入口和独立原片。
- 除 report 外的负例，trace 同样使用 R19_CASE_1，capture 改为完整的负例 value，含 rejected、reason、noUnauthorizedEffect=true。readback 中 origin 为同一来源，invalidAccepted=false，unauthorizedWrites 为整数 0，fault 为实际故障，observation 为独立核验的具体状态字段。对象类仍须 caseKey。负例必须执行错误动作并查拒绝后的原状态。

## 验收边界

[guard.py](guard.py) 对绑定和同型断言做交叉核验。它拒绝错误契约和实际值不满足给定断言。它无法证明事先写的阈值合理，也不能证明采集程序诚实或真实设备已运行。门槛与业务含义由原方案、版本化测试代码和独立原件复核。脚本 [test.py](test.py) 只在临时目录运行带有 fixture 身份的反例，禁止拿它生成交付物。
