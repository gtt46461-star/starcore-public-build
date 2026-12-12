# W01 和 W03　保留退至桌面测试第一次失败时的两期证据

只改 androidTest 的 R344B04RealtimeNativeTest.java。原受控用例 normalServiceFreezesAndSettlesWhileActivityIsStopped 在第一次任务未完成时可能直接退出循环。此次保留原等待期限、COMPLETED 断言、可见性和成功路径，失败前增加两次独立只读取证。新代码不写业务表，不启动服务补跑，不把第二期快照当作该期通过，也不将失败结果写成成功。

- 在原测试日志查找两条 r344PredrawFailureV17。assertedIssue 标明哪期触发断言，另一期只反映取证时的状态。activityReopened 取自原生命周期回调。两期分别注明预定开奖墙钟、页面停止和读取的单调时钟。不同时间基准不能直接相减。
- periodRows 给出上一期开奖是否存在、请求归属与代次、起止与截止、最后阶段、受限错误分类、历史绑定、影子冻结、开奖、结算及 OOS 记录。状态表和影子表是本次测试库的当前投影。没有冻结行时保留 null，不能推断成合法未出手。
- eventsAfterStop 只读取该游戏、期号、版本、源码、库、系统启动和进程对应的事件。时间限制为页面停止至本次取样，各阶段列记录数、可区分尝试数及首末单调时间。身份不全及查询失败另行标注。范围摘要用于两次取证关联。各段为独立读取，不能冒充同一事务或一次尝试的严格因果链，混合尝试必须复核原件。
- 新回执只允许已知状态枚举、数字、布尔值和范围摘要，不输出请求体、凭据、原始错误或身份串。原 r344BackgroundStages 的抓取错误改为有无标记。诊断异常不遮蔽原任务断言。

## 怎样复查

在本目录执行 `python3 -B test.py --source "$APP"`。APP 为应用源码根目录。原 296 因缺少双目标取证返回失败。新版本直接从 Java 取两条查询，在主机 SQLite 的受控表投影打开 query_only，核对五次期号查询、七种错误范围以及时间上下界、阶段和隐私过滤。该实验并未重现手机漏冻结。

增加 `--android "$ANDROID_HOME/platforms/android-36/android.jar"` 后，使用带编译器的 JDK 21 按 Java 17 编译提取的新增辅助方法，Android API 来自指定平台，项目依赖用窄接口替身。完整设备用例仍须走原构建、AndroidX Test Runner 1.6.2、AndroidX JUnit 1.2.1 和 b04_realtime_cases.py 的受控测试环境。此次未在 Android 设备执行该用例，原 296 失败依然保留，不能补写当时未记录的分段时间。
