# 复核范围与复现办法

| 范围 | 实际检查 | 能支持的判断 |
|---|---|---|
| 296 应用提交的整棵 Git 树 | 27,704 个跟踪文件，1,179,292,874 字节，逐个按 Git blob 重算并单列 SHA-256。25,603 个可解码 UTF-8 文件（含 6,702 个空文件）共有 7,521,362 个物理行、820,044,120 个 Unicode 码点。2,099 个含零字节文件及 2 个其他编码文件逐字节验摘要 | 可证明检查了哪一份数据；归档、历史回执、测试、厂商源码和生产源码分别有路径和职责。嵌套归档内部只有专项需要的部分另行打开 |
| app/ 全部内容 | 1,970 个文件、74,102,711 字节，其中 1,966 个可解码文本共 998,044 行 | [全路径逐文件清册](audit/all_paths.tsv.gz) 含模式、长度、Git 对象、行、字符、控制字符及换行统计 |
| Java 物理源码 | 对 app 内 1,787 个 Java 文件解析，无语法树错误标志。定位 32,188 项源码方法/构造器声明。记录每项的起止行、字节区间和完整声明摘要 | [物理源码声明](audit/source_declarations.tsv.gz) 含生产、工程测试、生成源。编译器合成方法以及匿名构造器另见字节码 |
| Java 生产编译 | 普通生产 1,408 份加 1 份跟踪的生成源，用 JDK 21 和 API 36 重编，4,967 个产品类、34,081 个声明方法。宿主对资源及构建身份采用编译替身，未用作 Android 发行身份。第二次干净编译复算得到相同图与组件结果 | [逐方法](audit/methods.tsv.gz)、[按方法签名严格匹配的 138,788 个产品调用点](audit/call_sites.tsv.gz)、[179,415 条产品类字段指令](audit/field_sites.tsv.gz)。两次宿主编译不能代替原签发 APK 和设备证明 |
| Manifest 与代码可达性 | 27 个声明组件，选取 91 个生命周期方法作为根。573 份 Java 能找到直接方法路径；另 614 份只有加入可能的动态分派/回调后才有路径。余下 222 份中，61 在该模型只有跨文件字段引用，161 未取得此类见证 | [全部 1,409 份的角色与待验接口](audit/file_review.tsv.gz) 逐文件关联现有卡、旧接口和候选 DEX。候选图对接口实现、Runnable/Callable 属于保守近似；动态注册、JNI、反射、UI、迁移和恢复仍须专项取证。单个方法被触达不等于整份文件中所有能力已执行 |
| SQL 与数据库入口 | Java 源码中提取 8,644 处候选数据库 API/带 SQL 的批处理调用和 16,228 个含 SQL 动词的字符串片段。附所在函数行、物理区间、API、可见表标记和表达式哈希 | [SQL 调用点](audit/sql_call_sites.tsv.gz)。动态拼接、包装方法、迁移、通用命名可能造成漏报或误报；是否为实际写者按调用方、事务、原表和消费读回来判定。两项机会反例另外执行了原 SQL |
| C、头文件与 JNI | 共 70 份 .c/.h/.inc 的语法索引，取 6,081 个函数定义。43 个文件的未展开语法树含错误标志；另按实际 CMake 源集和宏，用 Linux JNI 头完成全部 28 个翻译单元的预处理、语法编译及动态库链接，读得 15 个 Java JNI 导出 | [原生编译回执](audit/native_compile.json) 和 [逐文件解析状态](audit/syntax_files.tsv.gz)。Android 设备 ABI 的链接和载入仍以对应 APK 测试为准 |
| 294 手机报告与 296 组件 | 原手机压缩包重新验证全部正文及域身份，对照现场、研究、诊断路由三份旧摘要逐值一致。另从手机时钟重新计算两组窗口。使用 296 原 Java 方法和原 SQL 复现十个边界情形 | [时间窗口](audit/field_window.json)、[组件输出](audit/jvm_cases.json)、[机会原 SQL 输出](audit/opportunity_cases.json)。这些结果不推断设备上未记录的处理，也不能断言软件再无潜在错误 |

## 本地重跑

解压后保留 REV10 和 REV11 两目录相邻。在 REV11 内运行。第一组仅需 Python 3.11 或更新版本。--source 指向未改动的 296 完整源码目录；--git 指向含相应提交的仓库，可与 --source 相同。--report 接用户自己的 294 原报告。所有输入均使用只读副本，原件摘要见清单。

```sh
python3 -B tools/verify.py
python3 -B tools/verify.py --source /path/to/296 --report /path/to/294.zip
python3 -B tools/scan_source.py --git /path/to/git --source /path/to/296 --out /tmp/r11-audit
python3 -B tools/scan_source.py --source /path/to/296 --locate app/src/main/java/com/ethk3/novaonepro/BaselineShadowR34.java 103
python3 -B tools/opportunity_cases.py /path/to/296 --out /tmp/r11-audit/opportunity_cases.json
python3 -B tools/field_window.py /path/to/294.zip --out /tmp/r11-audit/field_window.json
```

第二组使用 JDK 21、官方 Android 36 平台 android.jar、Xerial SQLite JDBC 3.46.1.3、Linux C 编译器与 JDK 的 JNI 头。Java 使用仓库自带 Android/SQLite 测试适配器。rebuild.py 会检查两个 JAR 的 SHA-256。语法索引用 tree-sitter 0.25.2、tree-sitter-java 0.23.5、tree-sitter-c 0.24.1。

```sh
python3 -B tools/rebuild.py --source /path/to/296 --android-jar /path/to/android.jar --jdbc /path/to/sqlite-jdbc.jar --out /tmp/r11-audit --graph
python3 -B tools/route_review.py --out /tmp/r11-audit
python3 -B tools/source_spans.py /path/to/296 --out /tmp/r11-audit
python3 -B tools/native_compile.py /path/to/296 --jni-include /path/to/jdk/include --out /tmp/r11-audit/native_compile.json
```

编译器或 SQLite 版本不同可能改变调试行、原始指令摘要或引擎版本字段。核对编译输入、算子、实际结果及期望范围。压缩表是 UTF-8、Tab 分隔、首行列名。方法 ID 和文件 ID 可在同版表内关联，物理字节区间为左闭右开。对于新源码，先对 Git blob 和方法签名重新定位，不按旧行号盲改。
