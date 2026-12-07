# B00—B11 施工记录与 294 现场逐卡对照

依据 Rev4 的 46 张原卡与 R344-043-S01 子问题，逐卡打开实际发布构建。B01—B11 的 DELIVERY 绑定有效执行政策提交 `7ae8bdc059bfc80d9abe71d00a57f677cdccf7b6`，区别于 main 上供阅读的 Rev4 入口。B00 继承 220。12 个工程证据 ZIP 均整包重算 SHA-256，并打开 field211-cases.json、核对其在 DELIVERY 中的摘要，再逐一读取卡内列名的原件并验证 SHA-256。284 个卡内引用对应该批原件，跨卡/批按哈希去重为 233 个；子问题的两份已包含在母卡计数内。

表中的 Java 数按前一发布提交至本批提交的**净差异**计算，只计 app/src/main/java 下的文件并排除 ReleaseManifestR926.java。B00 采用 211→220 区间。用例源码、配置、发布工具和二进制都另计。每卡文件交集只表示该批改过此原卡指定文件；未相交时，用原件核对保全或继承，不能把同批其他文件改动分摊给该卡。

| 施工批 | 职责 | 运输标签 | APK 尾号 | 应用提交 | 生产 Java 净变动 | 原件引用 | 发布 |
|---|---|---|---:|---|---:|---:|---|
| B00 | 继承底座与覆盖安装 | B01 | 220 | [fca1560f9419](https://github.com/gtt46461-star/starcore-public-build/commit/fca1560f941925e306a2a621e71edab0c353e1ea) | 25 | 8 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B01-fca1560f9419) |
| B01 | 报告检查、导出、恢复 | B02 | 230 | [a10c787ca9c0](https://github.com/gtt46461-star/starcore-public-build/commit/a10c787ca9c00131a24b27bf2ec02e89fcdbc80a) | 30 | 45 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B02-a10c787ca9c0) |
| B02 | 快照、保留、故障排空 | B03 | 238 | [2dee8485f564](https://github.com/gtt46461-star/starcore-public-build/commit/2dee8485f564198ce3e99e027ff2bc3949b91628) | 14 | 41 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B03-2dee8485f564) |
| B03 | 准备件与调度公平 | B04 | 245 | [3250913a6a89](https://github.com/gtt46461-star/starcore-public-build/commit/3250913a6a89e7e5481a3dcabc854cbb18501a09) | 9 | 21 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B04-3250913a6a89) |
| B04 | 抓取、冻结、结算、后台 | B05 | 251 | [1875ff47ff61](https://github.com/gtt46461-star/starcore-public-build/commit/1875ff47ff61c87ba2338dd2f19681077f15a752) | 17 | 38 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B05-1875ff47ff61) |
| B05 | 固定输入和旧模型恢复 | B06 | 255 | [9b42643780d0](https://github.com/gtt46461-star/starcore-public-build/commit/9b42643780d0b03c90306eda522be5fa26267037) | 7 | 28 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B06-9b42643780d0) |
| B06 | 现代快训及继任 | B07 | 262 | [26ce7a21062e](https://github.com/gtt46461-star/starcore-public-build/commit/26ce7a21062e3b5e2b7755317184db90d716713a) | 5 | 20 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B07-26ce7a21062e) |
| B07 | 持续学习和多机制创造 | B08 | 268 | [15c268b6f8a4](https://github.com/gtt46461-star/starcore-public-build/commit/15c268b6f8a4fbb2325d725c6c38e20440d928f2) | 10 | 29 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B08-15c268b6f8a4) |
| B08 | 矩阵、产消与图表 | B09 | 274 | [06c89558eae6](https://github.com/gtt46461-star/starcore-public-build/commit/06c89558eae6c310cde5d1dd393a923b60a2d898) | 18 | 42 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B09-06c89558eae6) |
| B09 | 独立资格与主链 | B10 | 287 | [66c21a05352e](https://github.com/gtt46461-star/starcore-public-build/commit/66c21a05352e9ccca5c89ee639aade7fd1926d22) | 5 | 6 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B10-66c21a05352e) |
| B10 | 检查和指标 | B11 | 292 | [4a6c4290d786](https://github.com/gtt46461-star/starcore-public-build/commit/4a6c4290d786b9e8f122982ba82d16ecdf4569b6) | 2 | 4 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B11-4a6c4290d786) |
| B11 | 最终打包与交付 | B12 | 293 | [80ed1895caee](https://github.com/gtt46461-star/starcore-public-build/commit/80ed1895caee6cfc0b10b8fc004788580e2a88eb) | 0 | 2 | [发布页](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B12-80ed1895caee) |

B06 的 5 个生产 Java 文件分别是 ResearchLearningContinuityR912、DevelopmentProductionCP12、ResearchDirectorR952、ResearchTrainingHookRegistryR952 和 RuntimeCoordinatorR26。恢复白名单现含 5 个精确身份；B05→B06 的 TrainingRecoveryR343.java 没有净变化，B06 原件覆盖第五条规则工程场景。B11 的生产 Java 净变动为 0，它的工作在发布及验证脚本。两者都不能仅凭 APK 版本推断本批改了哪些算法。

## 每张原卡的去向

完整批间提交、差异路径、每卡原件文件名及 SHA、APK SHA 和 CI 编号见 [施工证据清单](audit/batch_evidence.json)。下表为手机使用时的实际判断。

| 卡号和原要求 | 294 手机判定 | 新卡 |
|---|---|---|
| R344-001 · 施工应用底座必须锁定211，main旧应用树不能覆盖安装源码 | **保留｜安装身份**。294 的 source、APK 和签名均能和发布回执对上。构建身份正确，M01 全套同版测量仍缺。 | [A01](batches/W01.md#a01)、[A31](batches/W10.md#a31) |
| R344-002 · 旧修复与1832需求/299卡必须保全并逐项取证，不能按版本号宣告完成 | **保留｜继承工程**。220 工程原件可重开。旧静态账本还写 1832 条中 1770 未检、62 待验证，不能用它裁定当前批次。换版需对非空行复核。 | [A01](batches/W01.md#a01)、[A30](batches/W10.md#a30)、[A31](batches/W10.md#a31) |
| R344-003 · 报告覆盖率查询在全事件联表上超时 | **现场复发**。018、030 各超 20 秒。已能导出但慢查仍使分段证据缺失。 | [A02](batches/W01.md#a02) |
| R344-004 · 共享诊断依赖失败后被多个检查反复重新构建 | **现场复发**。九个检查命中 REPORT_MEMO_LIMIT。296 已修部分无类型共享键，仍需高基数验证。 | [A02](batches/W01.md#a02) |
| R344-005 · 报告共享180秒预算耗尽后压缩后续检查为1秒 | **部分运行**。单卷产物可校验，检查只有 85/96。294 多次取消再导出未在这个数据包完整观测。 | [A02](batches/W01.md#a02) |
| R344-006 · 业务scope JSON被300字符展示截断器截坏 | **保留及待复核**。进程 prefs 明示跨 PID 非原子，可读出当前业务原件；全窗口与 SQL 时点未统一。 | [A03](batches/W01.md#a03) |
| R344-007 · 报告是诊断包，不能独立重放全部SQLite/APK/训练原件 | **保留及待复核**。外层 evidenceComplete=true、checksComplete=false，排除项已列。source-manifest 的笼统 coverage 文案仍与 11 项读取失败冲突。 | [A02](batches/W01.md#a02)、[A31](batches/W10.md#a31) |
| R344-008 · 冻结快照缺主writer单调时钟锚，历史原件不能投影为当时状态 | **部分运行**。snapshot pin 有哈希，writer 的当时状态因过期为 UNKNOWN；保留历史原件只能解释已发生操作。 | [A03](batches/W01.md#a03) |
| R344-009 · 报告/保留快照占24.1GB，失败快照没有退役闭环 | **现场复发**。报告文件 25.77 GB，包含多个 GB 级快照。各 job 中哪些仍有分享或恢复引用须逐一查证。 | [A04](batches/W02.md#a04) |
| R344-010 · draws已限5000，但热库大表仍持续膨胀 | **部分运行**。draws=5000，增长计数已安装；修订表超 311 万行和 6.24 GB 主库表明只限开奖行不足。 | [A05](batches/W02.md#a05) |
| R344-011 · 写耗时故障队列被共享故障热配额卡住，反向抑制研究 | **现场复发**。历史 writer 9 次尝试、8 次失败、73 条待持久化，故障原件积压仍反馈至生产写队列。 | [A06](batches/W02.md#a06) |
| R344-012 · 故障观测队列已经丢弃41次超限证据 | **部分运行**。本次历史 drain 样本标记 spoolLossCount=0。故障索引 11685 条中 8471 条在紧凑报告未完成逐件复验。 | [A06](batches/W02.md#a06) |
| R344-013 · 启动观测日志自身容量被保护规则阻塞 | **保留及待复核**。启动故障原件 20/20、封存段 17/17 已附。只能证明这次快照的闭合范围。 | [A04](batches/W02.md#a04) |
| R344-014 · 研究启动经历约53.7秒和5次尝试才就绪 | **部分运行**。本轮 critical stamp=MATCH，研究 schema READY；heartbeat ready 与长期业务推进分开。 | [A05](batches/W02.md#a05)、[A13](batches/W04.md#a13)、[A18](batches/W06.md#a18) |
| R344-015 · writer backlog生产/消费category错配破坏prepared重试 | **现场复发**。研究登记仍见临时队列拒绝；实时 claim 有 TEMP_TIMEOUT。在旧任务/现租约混合库中重测 retry 分类与事务结果。 | [A06](batches/W02.md#a06)、[A17](batches/W06.md#a17) |
| R344-016 · 队列前置broad pressure可挡住已有公平dataset服务 | **现场复发**。foundry-su2 等 writer backlog，R27 回放消费者仍待 pin。需验证资源放开后准备好的任务确实获时隙。 | [A06](batches/W02.md#a06)、[A18](batches/W06.md#a18) |
| R344-017 · 大量task receipt没有绑定artifact，RUNNING不能视为算法推进 | **现场复发**。63 项活性统计有 55 项未知、2 个故障、1 个停滞；须按产物和业务期修，不能凭任务总量签收。 | [A12](batches/W04.md#a12)、[A18](batches/W06.md#a18) |
| R344-018 · 1秒抓取目标未实现，调度和入库阶段均有长尾 | **现场失败**。149 个计划时槽、23 次唤醒、126 漏槽；细分 107 上一轮调度延误、17 网络/限流退避、2 入库。 | [A07](batches/W03.md#a07)、[A08](batches/W03.md#a08) |
| R344-019 · 赛前冻结大量缺失且推理长尾 | **现场失败**。最近 30 个实际开奖号赛前输出 0；两个绑定历史的请求重算为 13、14 期，周期模块门槛为 24。 | [A08](batches/W03.md#a08)、[A09](batches/W03.md#a09)、[A10](batches/W03.md#a10) |
| R344-020 · 后台权限具备，业务连续性和长期运行仍未验收 | **现场失败**。后台 service RUNNING、businessAlive=0，最后有效分析和结算停在 12 月 2 日；24h/72h 未验。 | [A08](batches/W03.md#a08)、[A10](batches/W03.md#a10)、[A13](batches/W04.md#a13) |
| R344-021 · 崩溃与退出历史跨版本混合，当前稳定性缺长期证据 | **待真机连续窗**。最近索引里 64 个外域条目，当前匹配 0，当前致命次数未知；历史 8115 不可归给 294。 | [A03](batches/W01.md#a03)、[A13](batches/W04.md#a13) |
| R344-022 · 写锁指标与历史硬超限范围混用，需分别治理 | **现场失败**。历史 157242 个写窗口、52396 个硬超限；当次 claim 等待超时。历史总数不是当前版本的实时分位数。 | [A03](batches/W01.md#a03)、[A06](batches/W02.md#a06)、[A07](batches/W03.md#a07)、[A11](batches/W04.md#a11) |
| R344-023 · 精确结算待办与延后证据债未闭环 | **现场失败**。325—327 可重开无赛前冻结终态；M04 仅 1 个 45758 ms 样本，业务结算和欠账仍有缺口。 | [A11](batches/W04.md#a11)、[A12](batches/W04.md#a12) |
| R344-024 · 5000行滚动live cache前缀条件导致重复rebuild风险 | **待针对性复测**。5000 行滚动缓存已有工程样例；现场存在 303 后断档与短后缀，需按同输入比全重算。 | [A05](batches/W02.md#a05)、[A09](batches/W03.md#a09)、[A10](batches/W03.md#a10)、[A15](batches/W05.md#a15) |
| R344-025 · checkpoint引用缺556个对象，不能验证恢复闭包 | **现场缺件**。678 个对象中确认缺 556 个，19 个本页未验。原件能否找回需逐哈希对库、档案或备份。 | [A14](batches/W05.md#a14)、[A16](batches/W05.md#a16) |
| R344-026 · R27固定输入未进入进化cache，导致多消费者等待 | **现场阻塞**。r27-evolution 明确等待 r27-replay-dataset 的固定 pin；RUNNING 的回放任务未证明消费者可读。 | [A15](batches/W05.md#a15) |
| R344-027 · pin load原因被null合并，已存在投影仍重复写入 | **现场阻塞**。需分别定位原件不存在、pin 不匹配和可读未发布；同一生产投影的重复写要用实际回读复核。 | [A15](batches/W05.md#a15) |
| R344-028 · 50个旧ABI候选停训且冷重生未产出 | **现场阻塞**。存在被旧数值 ABI 阻断的父代，r34_cold_rebirth=0。schema 可用尚未形成新流。 | [A14](batches/W05.md#a14)、[A16](batches/W05.md#a16)、[A20](batches/W07.md#a20) |
| R344-029 · 长期摘要因真实期号gap变INVALID_SOURCE | **待针对性复测**。存在长期摘要历史与真实缺口，现役原件不证明跨缺口有效，需分段重放和新样本核验。 | [A09](batches/W03.md#a09)、[A15](batches/W05.md#a15) |
| R344-030 · 第五条现代TRAIN误终止不在现有恢复白名单 | **现场未收敛**。7 个训练任务保留 5 条原失败，只有 2 条继任；原失败应保留，其余 3 个逐一核查隔离、输入和恢复资格。 | [A17](batches/W06.md#a17) |
| R344-031 · 已恢复现代TRAIN新任务attempt0，现有轮转未形成完整训练 | **现场未收敛**。两条继任中 WAIT_INPUT 与 PENDING 各一。5 条协议未产出开发回执；快训无端到端证据。 | [A17](batches/W06.md#a17)、[A18](batches/W06.md#a18)、[A19](batches/W06.md#a19) |
| R344-032 · 多机制实现存在但不能把参数变体或family标签算新算法 | **部分运行**。有历史独立家族提案与尝试。6 个现代候选无父 ID，R26 的 10 个结构事件没有研究接纳。 | [A16](batches/W05.md#a16)、[A20](batches/W07.md#a20)、[A21](batches/W07.md#a21) |
| R344-033 · typed rule代码存在但无供体迁移验证闭环且供体次数未知 | **证据不足**。类型化规则有源码和工程例；现场未见规则→后续独立受体→消费回执的完整链。 | [A21](batches/W07.md#a21)、[A22](batches/W07.md#a22) |
| R344-034 · 旧在线更新44真实存在，现代rolling停在dev receipt前置 | **现场阻塞**。35 个滚动结算事件，开发回执、滚动版本、优化步骤和冻结发布均为 0。 | [A12](batches/W04.md#a12)、[A19](batches/W06.md#a19)、[A26](batches/W09.md#a26) |
| R344-035 · 静态82能力已实现不等于实训；F23原教师绑定真实缺失 | **现场缺依赖**。81/82 静态可执行，诊断进程未读到 F23 原教师绑定。生产进程须另核。模型调用与十位置概率面无本次证据。 | [A20](batches/W07.md#a20)、[A22](batches/W07.md#a22) |
| R344-036 · 18研究能力无当前产消闭环，publication不等于model publication | **现场无当前产消**。18图当前生产0；15张可行动图消费0，3张只读图单验，AtomNet 已发布、已消费的模型数均 0。 | [A19](batches/W06.md#a19)、[A22](batches/W07.md#a22)、[A23](batches/W08.md#a23)、[A24](batches/W08.md#a24) |
| R344-037 · 研究建议到真实动作回执断链，不能靠显示或计数补完成 | **现场无消费**。research_action_result_binding_cp12 为 0，缺处方实际改变下一步结构/预算的归因收据。 | [A12](batches/W04.md#a12)、[A21](batches/W07.md#a21)、[A24](batches/W08.md#a24) |
| R344-038 · 20注册矩阵未产出；既有R952与长档案不得被删或混计 | **现场无生产**。20 个注册类型静态可追踪，0 个有保留的生产快照。R952 的 50 个快照属于不同体系。 | [A23](batches/W08.md#a23) |
| R344-039 · 历史图“有缓存行”不等于有真实可用图；既有8图应保全 | **部分展示**。16 张逻辑表中 8 张有保留行，另 8 张为零。29 个旧面板与真机实际可画数分别核验。 | [A25](batches/W08.md#a25) |
| R344-040 · R18成功结算仍无条件显示REAL缺证的投影缺陷 | **待针对性复测**。R18 当前归属产消均 0；缺合法源行时无法判断手机正例显示，应以确定的影子与真实结算分别验证。 | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R344-041 · R10/R17每对象CPU原件缺失；不能以全池成本代替 | **证据不足**。R10、R17 无当前产消；必须有原对象 CPU 及后续实际预算分配。 | [A24](batches/W08.md#a24)、[A25](batches/W08.md#a25) |
| R344-042 · R11只画verified布尔值，原父子配对收益和区间未投影 | **证据不足**。当前独立确认/消融缺失，R11 无当前产消。需原始父子同一期的正负差与区间。 | [A21](batches/W07.md#a21)、[A24](batches/W08.md#a24)、[A25](batches/W08.md#a25)、[A29](batches/W09.md#a29) |
| R344-043 · 证书/主链0是上游证据未产出，不能降低门禁换通过 | **现场阻塞**。正式校准、冻结评估、合格证书和唯一主链消费均 0；不得以工程资格例当作自然证书。 | [A26](batches/W09.md#a26)、[A27](batches/W09.md#a27)、[A28](batches/W09.md#a28) |
| R344-044 · 自然质量无通过依据，旧源小合成不代表当前完整工厂检出力 | **独立质量未证**。Q01—Q07 未核验，Q08 是旧来源合成；同版本完整工厂要另跑，未来样本只随真实开奖积累。 | [A27](batches/W09.md#a27)、[A29](batches/W09.md#a29) |
| R344-043-S01 · 注册表拒绝的精确分型 | **分型生效，身份待修**。B09 正反原件可读。旧模糊错误现细分 REGISTRY_IDENTITY_MISMATCH，阶段 REGISTRATION，registeredSourceCommit=null，验证值仍为空。 | [A28](batches/W09.md#a28) |
| R344-045 · 44指标没有完整通过依据；0样本、静态覆盖与行动覆盖不得冒充验收 | **现场不通过**。96/44 个登记 ID 齐全。96 中 11 项读取失败，36 工程指标 0 核验，M04 失败、M23 阻断。 | [A03](batches/W01.md#a03)、[A10](batches/W03.md#a10)、[A30](batches/W10.md#a30) |
| R344-046 · 本轮还须完成APK、覆盖安装、原生证据与完整交付，方案自检不能代签 | **工程交付已证**。293 最终批和 294 启动专项公开构建存在。294 属同签名专项覆盖，真机报告已确认其安装；现场业务尚未签收。 | [A01](batches/W01.md#a01)、[A30](batches/W10.md#a30)、[A31](batches/W10.md#a31) |
