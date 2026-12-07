# 修订 7 已执行的核验与交付边界

本轮固定手机版本 577311294 和应用分支 construction/r344-repair-20261128 的 577311296 提交 3d1743718be7905fd700856f6a336e26afe9f7c9。修订 6 在仓库 main 的提交为 dfcb5c673c5fde93ce2ab319fb697ce36fe0263f。旧 B 批工程原件与真机问题继续见 [12批旧账](BATCH_AUDIT.md)。

| 验证内容 | 本轮实际检查 | 尚须由施工产出的证据 |
|---|---|---|
| 最新应用源码范围 | 实际读取 Git 中 app/ 全部 1970 个路径、74,102,711 字节，重算 1963 个不同 blob；含生产、资源、原生代码、已跟踪生成物、测试及配置。4,259 个仓库 Java 的范围和 1,409 个生产文件的职责台账继承并复验。 | 逐方法正确和设备调用要分别测试。源码较基线前移时，逐卡复核差异、生成源、当前权威调用与兼容性。 |
| 18 张研究图 | 每张图有输入、研究干预、合法消费者、正反例，逐行核对所列源码。R06 的真实生产者与 294 报告归属分开保留。三张正式只读图验无研究写入。 | 生产源码落地后，受控输入走正常服务、消费者独立重读、三个页组实画并导出；自然状态另判。 |
| 现场实数 | 逐读原 294 报告的 18 图，以原始快照复算 48 个开发标签哈希及命中位，再核对 5000 期原始开奖与 R04 输入规则。报告原 ZIP 不随公开方案再发。 | 后续新报告要区别相同定义的自然运行、工程夹具、历史留存和字段未知。 |
| 分批与回归 | 31 张母卡逐句对机器清单，原卡类、批/文件索引、96 检查、44 指标、165 个对象及其责任卡保全。检查新版逐图证据索引的正反例和原有批次验收工具。 | 源码/索引完整性及夹具均不能代替 Android 运行。检查工具输出只作证据完整性；最终结论须由原件和普通使用场景交叉复现。 |

在解压后的方案根目录执行：

```sh
python3 -B tools/verify_revision7.py --source /path/to/app-repo --report /path/to/294.zip
python3 -B tools/check_research_receipts.py --self-test
python3 -B tools/test_batch_receipt.py
python3 -B tools/java_inventory.py --source /path/to/app-repo
```

逐文件索引可用 `python3 -B tools/app_tree_integrity.py --source /path/to/app-repo --check audit/app_tree_integrity.json --entries /tmp/starcore-app-entries.jsonl` 独立导出。完整自检需要能够读取指定提交全部 app/ 源文件的 Git clone。报告型任务和实时业务分别取其正常进程原件。当前没有施工后版本的手机覆盖安装、逐图有效决策、未来胜率或 24/72 小时连续运行结果，本轮状态为设计已复核、W01—W10 待施工。
