# 独立复验与候选范围

## 身份与复跑

| 项目 | 固定值 |
|---|---|
| 原始报告外包 SHA-256 | 48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264 |
| 296 应用源码 | 3d1743718be7905fd700856f6a336e26afe9f7c9 |
| 修订 17 隔离树 | 71806cd11cac36ee3c658b02a0e88b0b5ef15bbc |
| 修订 19 隔离树 | 7288e1a928e6c871484246781e47e3017d5e4d42 |
| 相对 296 的整套候选补丁 SHA-256 | af9c73ad1b8afdd0f0187dd4795a0fd6423e9f3c8905b8207666c3b5e721147c |

使用正常模式的 Python 3.11 或更高版本、Git、完整 JDK 21。当前目录为修订 19，保留修订 10 至 19 十个同级目录。BASE296 应为可创建临时 worktree 的干净 296 仓库，具有已审提交，REPORT294 为原始外层压缩包。ANDROID_JAR 为 Android 36 的 android.jar。路径使用绝对路径。

~~~bash
# 默认校验清册、旧门回归、十批工作清单、跨批模拟与截止水位
python3 -B tools/verify19.py
# 重新读原报告，建两棵临时工作树并分别应用、对账、重跑各专项
python3 -B tools/verify19.py --source "$BASE296" --report "$REPORT294" --android "$ANDROID_JAR"
~~~

省略 --android 会跳过全工程 Java 类型检查及借助平台类的真实矩阵编译器重放。recomputed 为空表示没有读现场原件。本轮已完成带 --android 的检查。核对 294 与 296 的旧差异及其余旧门可另按 [修订 18 复核](../STARCORE_R34_4_FIELD294_REV18/VERIFICATION.md) 的完整命令重开。原始数据库、签名、SDK 和用户手机记录没有发布。

## 两条补丁应用路线

- 第一条在 296 原树使用 [candidate19.patch](patch/candidate19.patch)。总计 56 个差异文件，含旧版候选，不是本轮新改 56 个。不能先应用修订 17 再应用这份全量补丁。
- 第二条先在 296 应用修订 17 的 [候选](../STARCORE_R34_4_FIELD294_REV17/patch/candidate.patch)，再按验证程序依次应用 [反馈](loop/loop.patch)、[家族](family/family19.patch)、[图表](charts/research.patch)、[资格](quality/quality.patch) 与 [试验身份](patch/identity.patch)。本轮 10 份生产 Java 和 3 份依赖身份文件的前后摘要见 [identity.json](patch/identity.json)。两条路径要得到同一 Git 树。
- 对原 296 应用做实际分批施工时不能复制候选身份。隔离树保留原版本以便有控制的源码比较；本轮按原 R82 隔离旧数值语义、重建 R967，实际施工需要按每批真实改动和批准流程重建。禁止继承旧证书或把未签发试验包覆盖用户手机。
- [类型检查](audit/compile.json) 使用 1411 份生产 Java、2 份生成源和 4 个主机辅助类型，得到 4991 个类。编译器有旧 API 弃用、ThreadDeath、泛型和系统模块警告。[追踪辅助](audit/trace.json) 已检查。真实 Android 构建、D8、签名、安装与设备业务属于后续工序。

## 本轮复测如何解读

| 底稿 | 实测或边界 |
|---|---|
| [报告](audit/report.json) | 294 历史原件和变更后的合法模拟输入均纳入；验收时需要真实独立采集 |
| [十批索引](audit/sim.json) | 十批总计 4,512 角色。主机只查关联、类型、指定断言和重试，不能证明实际采集者独立 |
| [跨批与锁](audit/chain.json) | 模拟 10 次候选、10 次发布和失败恢复。外部签发、APK、源码等单元使用替代输入，不能宣称已发布 |
| [镜像](audit/loop.json) | 在旧模式及受限模式对照，使用原查询和真实 Java 选择条件，写侧为隔离模拟 |
| [家族目录](audit/family.json) · [编译器](family/host19.json) · [冻结水位](audit/asof.json) | 目录、窗口、图引用、后改状态分开试。水位修法是独立 SQL 参考，尚未接入生产事务 |
| [图表](audit/charts.json) | 真实方法、原成本和隔离游标。未测设备屏幕 |
| [证书](audit/quality.json) | 两端局部输入条件分别比较，YY 不等于正式授权。口径见质量专项 |
| [旧路径](audit/legacy.json) | 保留 144 份文件的逐文件证据。语法树不代表实际调用 |
| [历史](audit/history.json) · [生成队列](audit/frontier.json) | 历史计算与独立模拟，未用正式决策写者，不是现场模型准确率 |

没有改动任何旧版证据底稿。合并后还重跑修订 17 的图表、家族、确认队列、开关通道、分子、报告、运行、统计、追踪、训练十组既有主机对照。旧测试仍记录它们当初设计的边界，本轮补充测试才覆盖相应新问题。
