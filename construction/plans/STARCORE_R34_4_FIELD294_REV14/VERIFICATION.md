# 基线、结果和复跑

2026 年 12 月 12 日。方案前驱 01a9eca113079668662aa0441e8cc49eab07bf98，应用 3d1743718be7905fd700856f6a336e26afe9f7c9，手机源码 8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78。手机外包 SHA-256 为 48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264。报告和密钥不随方案分发。

## 实际复核

- 以 Git 对象比较 294→296 的 app/src/main。7 处文件变化分别为 AutoFetchService、LiveResearchDiagnosisOrchestrator、ReleaseManifestR926、ReportCatalogCP4、ReportCheckSliceR344、ReportReadContextCP4、SettlementTaskStoreR36。296 已把回放时的分析请求提前到部分投影前，修改了结算任务治理与导出读取。该差异不能证明 296 的现场结果，也不能据 294 直接否定更改效果。
- 重开旧修订和 294 的外包、内包及 90 份正文，核 96 项检查、51 条嵌套、17 条镜像。重跑 [前版全树复核](../STARCORE_R34_4_FIELD294_REV12/VERIFICATION.md)，27,704 个文件，25,603 份文本共 7,521,362 行，8,644 个 SQL 表达式范围，4,259 份 Java 语法解析和 28 个宿主原生编译单元。程序检查全文、摘要、语法和索引，语义审查集中在实际调用与断点。未逐字人工证明全部历史文件正确。
- 本次新增 34 项，126 个文件的 168 个完整文件或行段指纹。按主体脚本验证 1,058 个旧键全部保留，合并 1,178 键。3,534 条合成观测，逐键移除均被拒。另验 19 个跨段篡改、5 个格式反例和旧版可接受的单字符串反例。[自测记录](audit/selftest14.json) 和 [整体验证记录](audit/baseline14.json) 仅代表实际运行的方案级检查。
- 8 组专项重跑。原 Java 类、提取的方法、SQL 临时库和参考实现的证据强度有所区别。每份专项正文和对应脚本列出具体范围。原报告中已有的不足与宿主构造的潜在问题分别列示。尚无修后 Android 运行、屏显、自然独立未来、现场长期性能或新包验收承诺。

| 专项 | 程序 | 本次读回 |
|---|---|---|
| 旧程序、教师与数据保全 | [preserve14](tools/preserve14.py) | [133 个文件对照](audit/legacy133.tsv) · [实验结果](audit/preserve14.json) |
| 恢复与结算 | [runtime14](tools/runtime14.py) | [主机及手机](audit/runtime14.json) |
| 历史、增量与双头 | [train14](tools/train14.py) | [主机及手机](audit/train14.json) |
| 机制、算子和供体 | [creation14](tools/creation14.py) | [原图与对照](audit/creation14.json) |
| 图表生产、分页与点击 | [charts14](tools/charts14.py) | [边界与投影](audit/charts14.json) |
| 资格、开关与真实账 | [decision14](tools/decision14.py) | [四路证据](audit/decision14.json) |
| 历史开发回放 | [trial14](tools/trial14.py) | [八种对照](audit/trial14.json) |
| 旧开发反馈与滚动事件 | [links14](tools/links14.py) | [分域复核](audit/links14.json) |

## 如何复跑

保留五个同级目录，从修订 14 目录运行。基本核对只需 Python 3.11 或更高版本，不用 -O。完整复跑要有独立未修改的 296 全树、JDK 21、C++ 工具、JNI 头、294 原包。--git294 要求同时可读取 294 的 Git 树。仅缺这个 Git 对象时可省略该参数。若无手机原包，基础校验会核历史结果文件的完整性，不能代替重开原件。原件只在临时目录读取。

~~~bash
python3 -B tools/verify14.py
python3 -B tools/verify14.py --source "$BASE296" --report "$ORIGINAL294" --jni "$JNI_INCLUDE" --scan --git294
python3 -B tools/wave14.py work W01 --source "$APP"
~~~

返回 baseline、report、compare294 和 hostReplays 标识实跑范围。安装包的签名、线上交付和实机运行必须用 [施工命令](EXECUTE.md) 另验。
