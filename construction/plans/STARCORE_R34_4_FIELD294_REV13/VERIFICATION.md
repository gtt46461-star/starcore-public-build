# 修订 13 的复核记录

2026-12-12。基于方案前驱 4f0549be2ef02a4c41191e1becda1fffbd3fe0ff、应用 296 提交 3d1743718be7905fd700856f6a336e26afe9f7c9、签发线参考 34a22825b42d84c842495313d0a7985f1c6f70f1。原手机外包 SHA-256 为 48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264。以下是方案核对、主机实验和合成测试。未实际签发 W 包。

| 核对 | 结果与证据 |
|---|---|
| 原源码与报告 | 重跑 [修订 12 全树检查](../STARCORE_R34_4_FIELD294_REV12/VERIFICATION.md)。27,704 个 Git 文件，25,603 份 UTF-8 文本共 7,521,362 行，4,259 份 Java 解析，28 个宿主原生编译单元。重开 294 的 90 份正文、96 检测、51 条嵌套与 17 条镜像。语义复核集中于实际调用、错误与方案交接，不能声称全库人工逐字符证明 |
| 新增定位 | 18 组，39 个应用树文件中 50 段正文的 Git blob 与行范围摘要。每个编号只在一张母卡首责。[定位表](audit/findings13.json) |
| 调度与读取 | [暂停与旧印](audit/gate_storage.json)、[双来源](audit/gate_runtime.json)、[签发分流](audit/gate_release.json) 分别使用生产代码片段、原 SQL、临时数据库或元数据样例 |
| 学习与主链 | [目录、切分与优化器](audit/gate_learning.json)、[注册和证明时点](audit/gate_decision.json)。采用仓内目录、原数值片段和受控状态。只证明这些输入下的差异 |
| 18 图 | [校验对照](audit/gate_charts.json) 对相同合成归档运行原校验器与局部修改。原 19 例保持，9 个补例含 4 个误接收改为拒绝，1 个空集改为待补，1 个误拒改为接受，3 个继续拒绝。尚未验证实际 UI |
| 清单和顺序 | 从修订 8–13 数据重建 1,058 项。10 张批次表、31 卡、47 个历史标识、80 条严格前置、262 条实装后交接。96、44、165 三组在末批按同包再验 |
| 反向测试 | [原始结果](audit/selftest13.json)。3,174 条合成观测按 10 批构造。逐个删除所有 1,058 个编号均拒绝。60 次字段改动、10 次消费者改值后重新计算全套摘要、10 次跨项复用原片、20 次重复或缺角色均拒绝。另验五连测复用、版本空改、错源码树、错批和候选替代终态 |

## 复跑方法

在任意路径解压后保持四个目录相邻。从 REV13 目录执行。基础核对只需 Python 3.11 以上，不要求现场原件。禁止使用 -O。全量复跑使用独立、未修改、包含全部路径的 296 Git 检出，JDK 21 及 Linux C++ 编译工具。JNI 目录须含 jni.h 和 linux/jni_md.h。没有私人原包时省略 --report，程序会跳过必须依赖该文件的部分。

```bash
python3 -B tools/verify13.py
python3 -B tools/selftest13.py
python3 -B tools/verify13.py --source "$BASE296" --report "$ORIGINAL294" --scan --jni "$JNI_INCLUDE"
python3 -B tools/wave13.py work W01 --source "$APP"
```

脚本以方案原件为基线。verify13 的 verified 只表示所选核对通过，probes、rescanned、phone_original_reopened 指明实际范围。不要在已修改的应用树上断言旧故障必须继续复现。修后从原应用做反向测试。真实签发和逐批命令见 [H01–H04](gate_handoff.md)。检查器不独立判断日志真伪、UI 可用性、所有数值业务规则、在线资产存在、远程账签字及用户设备长期表现。任何一项不能核实就标待证。
