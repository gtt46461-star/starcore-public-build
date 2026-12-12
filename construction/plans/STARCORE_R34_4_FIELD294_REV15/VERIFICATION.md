# 审核范围、结果与复跑方法

方案前驱 [8c26edd4](https://github.com/gtt46461-star/starcore-public-build/commit/8c26edd487370623672597dc316e2a8b353a2d60)。应用核查树为 3d1743718be7905fd700856f6a336e26afe9f7c9。报告源版本为 8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78，294 手机外包 SHA-256 为 48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264。方案不含原始报告、私钥、APK 或生产数据库。

本次在主机上重新读取旧报告内层的 90 份正文，检查 96 项原检查及相关明细。再次跑[前版复核](../STARCORE_R34_4_FIELD294_REV14/VERIFICATION.md)，包括全树基线 27,704 个文件、25,603 份文本的 7,521,362 行、4,259 个 Java 文件语法解析、8,644 个 SQL 表达式范围和 28 个宿主原生编译单元。294 到 296 的 app/src/main 变化为 7 个文件。全树自动扫描用于定位和确认版本，语义检查集中在列明的调用、数据与边界，未逐字人工证明所有文件正确。

## 本版结果

- [新增 30 项及源码范围](audit/findings15.json)和[合并清单](audit/contracts15.json)逐项对应 [10 个施工批次](BATCHES.md)。1,178 个旧键的内容和归属逐个比对，新总计 1,328。跨卡键由较后接入的一卡实际联合复测。末批重复测试不能抵早批签收。
- [合成检查记录](audit/selftest15.json)有 3,984 条角色观测，逐项删除 1,328 个键均被拒绝，另含 38 个跨期语义反例和 7 个附件关联反例。合成正例验证工具自身，不能送进手机业务表。
- [完整复核输出](audit/baseline15.json)记录本次 8 组和前版 8 组专项复算。baseline、report、compare294 为真，表示源码重扫、重开原件及前后树比较已运行。device=NOT_RUN，androidRepair=NOT_EVALUATED。原类直接执行、源码截段、SQL 样本、参考实现与历史记录在各专项中分别标注。编译时旧单飞类有弃用提示，不视作手机测试。
- 代码定位按相对路径、Git blob、行范围及范围内容 SHA-256 锁定。某文件有多个关注段时，机器索引记录首个可识别范围或全文件，其余在相应正文。施工分支前进后必须重新定位，不以新树覆盖基线输出。

| 核查 | 复算代码 | 返回原数 |
|---|---|---|
| [服务和时钟](CLOCK.md) | [clock15.py](tools/clock15.py) | [clock15.json](audit/clock15.json) |
| [数据释放、残差、快照和排名](RETENTION.md) | [retention15.py](tools/retention15.py) | [retention15.json](audit/retention15.json) |
| [逐期冻结和结算](LEDGER.md) | [ledger15.py](tools/ledger15.py) | [ledger15.json](audit/ledger15.json) |
| [训练工作量及饥饿](THROUGHPUT.md) | [throughput15.py](tools/throughput15.py) | [throughput15.json](audit/throughput15.json) |
| [开放创造及反馈归属](OPEN.md) | [open15.py](tools/open15.py) | [open15.json](audit/open15.json) |
| [研究图及消费](FRAMES.md) | [frames15.py](tools/frames15.py) | [frames15.json](audit/frames15.json) |
| [正式准入分支](ADMISSION.md) | [admission15.py](tools/admission15.py) | [admission15.json](audit/admission15.json) |
| [历史排序和独立评估](QUALITY.md) | [frontier15.py](tools/frontier15.py) | [frontier15.json](audit/frontier15.json) |
| [同一后代跨期应用](EVIDENCE.md) | [integration15.py](tools/integration15.py) · [selftest15.py](tools/selftest15.py) | [selftest15.json](audit/selftest15.json) |

## 复跑

在完整包的修订 15 目录执行。普通完整性检查使用 Python 3.11 以上及 Git。源码和原件复算使用未修改的 296 树、JDK 21、JNI 头、C++ 编译器及 294 原始外包。--git294 要求 Git 工作树内同时可读 294 提交。缺该对象时可省略该参数并注明未比较。没有原包时不加报告参数，基础自检不能代替重新读取手机原件。新版手机报告另行走[施工后的读回流程](EXECUTE.md)。

~~~bash
python3 -B tools/verify15.py
python3 -B tools/verify15.py --source "$BASE296" --report "$ORIGINAL294" --jni "$JNI_INCLUDE" --scan --git294
python3 -B tools/wave15.py work W01 --source "$APP"
~~~

要单独复核某一组，用该组脚本加 --source "$BASE296" --field "$FIELD294"，FIELD294 指向解压后的内层正文目录。所有结果按解析后的 JSON 比较，不以进程退出码或文件存在代替通过。检查之前禁止改动修订 10 至 15 中任何底稿。
