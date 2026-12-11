# 全源代码范围、方法与未决事项

本次同时锁定 3 份 Git 树。应用取 `construction/r344-repair-20261128@3d1743718be7905fd700856f6a336e26afe9f7c9`，施工方案取 `main@9b04f262e8bdac2dcf8c0b7e0e32c21bc7a61b36`，签发取 `construction/r27-20261028@34a22825b42d84c842495313d0a7985f1c6f70f1`。方案发布自会令 main 前移，此处 SHA 专指审查输入。单独从 main 根部编出旧程序会使用不同源码。

| Git 树 | 全部跟踪路径 | 逐内容分析的源码、配置、结构化数据及文本签名 |
|---|---:|---:|
| 当前应用 | 27,704 | 20,033 |
| 方案 | 15,637 | 12,353 |
| 签发 | 8,077 | 6,406 |

三树共有 37,412 个不同路径。分析了去掉相同路径相同版本后 28,627 个路径版本，读取并验证了 14,317 个不同 Git 内容对象。读取时重新计算每个 blob 的 Git 带头 SHA-1。三个树中没有 Git 子模块或符号链接。全部无后缀项、可执行项、脚本、构建配置、应用资源、文本签名和 jfc 配置均检查适用的文件类型。三树均无 Dockerfile 或 Makefile。当前应用树还含 14 个 ZIP 和 121 个命名分片；旧库/压缩交付件、二进制、构建输出、收据日志、文档正文分别保留 Git 路径/对象，不把逐个解压所有历史包、审计其第三方依赖字节或运行已发布 APK 计入本次源码覆盖。由工具链按变体即时生成且没有跟踪的 Java/资源，在本项覆盖中检查其生成器和注册位置，最终内容需用对应 APK 的变体构建验明。

**应用 app 目录 1,970 个跟踪文件全部读取。** 包括 1,408 份生产 Java，1 份跟踪的生成 Java，另有 378 份 Java 主机/设备测试。应用正式 Java 连同跟踪生成 Java 建立逐个 AST 回执，共识别 25,861 个方法声明、3,375 个构造声明、272,713 处方法调用、4,303 个 catch 子句，其中 1,260 个 catch 块没有命名语句节点。空块、rawQuery 和异常路径频度为人工定位线索，不能以数量判定业务缺陷；带注释的空块可能按语法树计为非空。其余按 AST/格式解析 Java、Python、XML、JSON/JSONL、YAML，sh 使用 bash -n。SQL 的结果仅为 SQLite 语句边界，Gradle、CMake 项为结构/标记审查，这些检查不替代构建、迁移或真机重放。CSV/TSV、压缩种子及运行配置按各自类型审查。

**原生覆盖。** 当前 70 个 C、头文件和 include 片段按原始内容检查。独立语法树有 43 份包含待解析 C 预处理宏、头环境或条件编译分支。再按照实际 CMake 文件选择 28 个编译单元，读取生产宏和选项，使用 Linux x86_64 GCC、JDK JNI 头执行 `-std=gnu11 -fsyntax-only -MMD`，28/28 通过，依赖清单覆盖 68/70。其余 `vendor/sqlite3ext.h` 和 `vendor/zstd/lib/zdict.h` 没有进入这套主机预处理配置。NDK arm64/其他实际发行 ABI 的编译链接和设备执行仍以对应签发任务为准。

**主链归属。** AndroidManifest 中 27 个组件类均找到确切源文件。从这些入口按类型标记、公有/私有方法体内类型使用、成员访问与静态调用向前追踪，在 1,409 个 Java 中另有 1,239 个源文件存在类级静态路径，11 个需借助字面量按名装载入口或其下游关系，余 132 个未在这两类搜索中找到通路。工具把同一类的所有方法合并，因此可把两个实际互不调用的方法串成表面可通的路径；反过来也可能漏掉接口动态分派、JNI、配置、反射拼接或离线训练任务。逐文件都在 `mainline_source_disposition.tsv.gz`，方法是否执行须看调用者、守卫条件、持久结果和对应事件。比如 AutoFetchService 源中可找到 TeacherMatrixEngine 的名字，但还要核对初始化开关和该期输入。132 个待复核项不能直接等同于 132 个故障。

**132 项已逐文件再查。** 在当前配置的 3,116 份应用、测试、资源、构建与 CI 文件中检索了这 132 份源码的顶层类型，逐项给出最多五个真实定位。按每文件最直接的源码证据分组，1 个类自带主机命令行入口，6 个类有测试调用形式的引用，38 个只获得入口关联生产源码中的名字或描述，11 个由其他未接通的生产文件提及，33 个当前最强证据为构建/工具等引用，另 43 个仅见保留清单或资源索引。单元测试、清单、注释和 GUI 说明均不能直接当作业务已执行。完整表为 `unresolved_java_uses.tsv.gz`，按类可查测试、CI、生产、其他未接通文件及登记位置，汇总为 `unresolved_java_uses.json`。

**施工时如何完成 132 项归属。** W01 在工作账本固定每个文件实际能力、上游/消费者、所属批次、旧基线输入，分别标为“生产定时/按需”“报告/UI”“离线训练/验证”“版本兼容或历史保留”“替代实现”或“未核实”。能力所属 W04–W09 在正常上游入口补齐事件期号或报告导出样本，拿到前后输入输出和副作用记录，确认重复消费、过期数据与回滚边界。替代实现附可定位方法和旧新同输入比较；离线工具附实际调用入口，历史保留附版本/读取路径或保留理由。W10 检查没有把未核实项写成已运行，不为追求覆盖数字增设第二个冻结、结算、训练或 BET 写者。观察期间未触发的分支分别写明触发条件与待验指标。

**解析异常归因。** 三树去重的 185 条语法/数据异常记录在 `parser_exceptions.tsv.gz`。其中 138 条为未经宏展开的 C 路径版本；其余 47 条均为历史回执或故障数据，其中文字结构失配 35 条来自 JVM 环境说明进入 JSON，8 条来自 R27 主机日志与 JSONL 混写，1 条混有 JVM 说明与异常栈，3 条为故意写入的 `{BROKEN` 回归夹具。应用树另有 6,150 个空 JSON/JSONL 路径（6,147 个测试/验证路径、3 个历史方案路径）及 99 个全零 JSON 夹具。已逐项标记，没有把空文件计为成功解析或当前手机缺失数据。不得以这些历史夹具替代新 APK 的运行回执。当前 app 的 Java、XML、JSON/JSONL均未见格式解析失败。

## 文件及复核

- `pinned_tree_paths.tsv.gz` 为路径、三树对应模式与 Git blob 映射。
- `source_file_analysis.tsv.gz` 为每个已读路径的角色、字节数、行数、语法或保留状态、方法/调用或结构统计。适配器对 `.sh` 使用 bash 语法检查；Gradle 统计关键字不等同于运行 Gradle 任务。
- `production_java_references.tsv.gz`、`mainline_source_disposition.tsv.gz` 与 `entrypoint_review.json` 区分静态关系、字面量装载、入口、进程和使用待核实项。
- `native_compile_coverage.json` 含 28 个翻译单元与实际项目依赖；`reflective_adapter_probe.json` 为真实反射 helper 主机复现。
- `coverage_summary.json` 保留树 SHA、所有作用域及状态汇总；`parser_exceptions.tsv.gz` 只列真正解析有异的路径。空/零内容可在逐文件指标按状态直接提取。

在装有 Python 3.12、Git、Bash、JDK 21、Linux GCC 的主机，准备包含上述三个提交及当前应用 `app/src/main/cpp` 的检出。将 `repo`、`jni`、`audit` 分别设为检出绝对路径、含 `jni.h` 及 `linux/jni_md.h` 的 JDK include 路径和方案内 tools/fullscan 目录的绝对路径。首次在独立 Python 环境安装 `tree-sitter==0.25.2 tree-sitter-java==0.23.5 tree-sitter-c==0.24.1 tree-sitter-bash==0.25.1 PyYAML==6.0.3`。以下命令写入一个新的结果目录，不修改 APK 或运行数据库。

```bash
out="$(mktemp -d)"
python3 -B "$audit/source_scan.py" "$repo" "$out" &&
python3 -B "$audit/component_reference_review.py" "$repo" "$out" &&
python3 -B "$audit/review_unresolved_java.py" "$repo" "$out" &&
python3 -B "$audit/native_compile_coverage.py" "$repo" "$out" --jni "$jni" &&
python3 -B "$audit/reflective_adapter_probe.py" "$repo" "$out"
```

缺失 Git blob 时扫描器只读请求 origin；已有全部 blob 可传 `--offline`。复核固定输入时比较 gzip/JSON 的内容，原生回执中 GCC 版本、目标架构随宿主而变。下一候选 APK 需要用其确切源码、签发脚本、生成输出和设备报告另行取证。

扫描脚本在 `tools/fullscan/`，逐文件回执在 `audit/fullscan/`。历史原件的 47 条解析失败详见 [历史证据复核](HISTORICAL_EVIDENCE.md)。独立空目录运行全部流程，两次产生的 11 份 JSON/GZ 逐字节相同。
