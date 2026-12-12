# 可重复验证与交付检查

## 一　复核工具

使用 Python 3.10+、Git、JDK 17，保持同级目录结构。在修订 24 目录运行。提供源码时必须是复验树，不能使用施工树的变更文件。

```bash
python3 -B tools/verify24.py
python3 -B tools/wave24.py work W01
python3 -B tools/verify24.py --source "$APP296" --report "$REPORT294"
```

- 无参数执行方案清单、旧版验证链、十批工作单和四路反例。仅提供 `--source` 时复核 218 份输入和两个版本的关键对象差异，在临时目录复跑前版源码试验，以及认领、调度和发布函数。再提供 `--report` 复跑原始报告聚合、前版数值实验和隔离索引。不提供的部分保持未运行。
- 294 源提交 `8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78`，外层原报 SHA-256 为 `48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264`。修订 23 归档提交 `a7dd26a9a321c2fefa1dfa38464a4910d04723f3`。原始报告、签名和设备数据不随包分发。
- [17 例认领决策](audit/claims.json) 提取部分 Java 类，省略 Android 依赖。[调度实验](audit/post.json) 使用隔离最小 SQLite 库。[旧身份实验](audit/bound.json) 取实际函数并替代外部验证提供方。[W 批身份实验](audit/release.json) 检查十批及 90 个错误头。[四路反例](audit/negative.json) 覆盖 136 个单字段破坏。[全索引实验](audit/index.json) 逐批删除场景，另在 W09、W10 同时篡改两方交易数并重新算摘要，必须阻断且不发表索引。所有实验均不能代替产品数据。

## 二　补齐真正发布身份

1. 296 中 `tools/r344/prepare_field_batch.py` 只接受旧 B00 至 B11，不能传 Wxx。保留 `release/field211_plan_binding.json`、原 B11 及 B12 运输身份、原历史签收账本。版本名按 `R34.2-B12-YYYY-MM-DD-<versionCode>`，版本号严格递增。核 `tools/r344/build_identity.py` 所需的 `STARCORE_FIELD211_PLAN_ROOT`（c7fd5e8d 的 211 原方案）、`R344_PLAN`（7ae8bdc0 的 REV4 策略）和 `R344_LEDGER`（c8d17980 的签收原件，放在两个工作树外）。它们与本轮的 PLAN_REPO、EVIDENCE 独立。历史对象不齐时先取原件，不能重造签收。
2. 在 W01 先复现 `lab/bound24.py`。核实调用者后合并 `patch/W01-bound.patch`。在旧版本上验证正常执行身份，在 293 后验证返修身份和继承策略。`tools/r342/release_delivery.py.inspect_candidate` 及写 CI_BUILD_RECEIPT、DELIVERY 的调用者均加 `postDeliveryRepair` 同值检查和交付回读。保留旧基线、策略、原始用例、签发与验证。
3. 把 [身份适配器](patch/wave_identity24.py) 接入应用 `tools/r344/`。在原 `doc = attach_execution(root,json.loads(result))` 后、输出文件和标准输出两分支之前，对明确登记的 W 构建执行 `from wave_identity24 import from_environment` 及 `doc = from_environment(doc)`。批号在源码中受版本管理，CI 强制与外部 W 相等，缺参数必须失败，不能靠移除环境变量回退。历史重放仍走旧入口。`app/build.gradle` 两次生成和复核必须传递相同外部输入并声明任务输入以防缓存，禁止构建中修改仓内文件。工作流依旧从受控检出推导源码和树哈希。不得把绑定文档自身作为独立核对依据。
4. `tools/wave24.py binding` 必须使用干净 Git 方案检出。W01 的 parentReceipt 为 null，W02 起使用上一批 published.lock.json 的 SHA-256。命令生成的是待嵌入信息，前驱的完整凭证还须在 candidate 和 published 验证。预先写入应用仓内再求自身提交哈希会形成循环，绑定文件须保存在外部。核 `assets/diagnostics/build-identity-r31.json` 和 `build-identity-r334.json` 的干净源码提交与树，在后者核 `repairWaveR344`。同步要求构建回执、交付清单、发布结果逐字段核对 W 信息并重读已下载 APK。证书不符、版本倒退、缺父锁、工作树脏或摘要不同都不能签收。

## 三　四路联合检查

沿用 [修订 23 场景和采集约束](../STARCORE_R34_4_FIELD294_REV23/CHECKS.md)。在 W09 的 A28 / integratedOnce、W10 的 A30 / W09，两个正向角色的 `cases23` 都要补 `observed.details.journeys24` 与独立计算的 `expected.details.journeys24`。保留原量测及 details 中的数值。按 [校验器](tools/journey24.py) 规定的字段和顺序放 R958、SU1、R31_R27、SU2 四个对象。每路一个不同目标。采集来自同一隔离应用运行的写侧和独立读侧，双方按同一个冻结清单归一化，不能抄对方 JSON。程序核结构、时间和摘要，签收仍要查独立原始证据、真实数据来源和调用链。

|字段组|取值与核查|
|---|---|
|source / route / mode / externalCalls|应用提交、来源、ISOLATED_APP、零外部调用。不允许把隔离样本混入正式指标|
|base / target / usedFor|12 位日期与期次，单日 1–1440，前两者相邻。usedFor 是该更新后首次使用的后续目标|
|baseOpen / requestAt / canonicalAt / commitObservedAt / openAt|同一可信时基的毫秒。末项为目标开奖，倒数第二项为持久化后独立观察。隔离成功例固定 60 秒周期|
|knownAt / settledAt / postedAt / updatedAt / usedAt / nextOpenAt|实号首次已知、落库结算、研究投递、模型更新、首次消费、消费目标开奖。正常例要求开奖后一秒内已结。网络迟到和时钟异常另做失败例|
|authority / atCommit / enabled / certificate / commitCertificate|用户授权版本和事务内复核、开关、证书摘要。再核证书载荷、实际有效期及撤销记录|
|action / gate / writer / tradeId / canonicalRows / tradeRows / terminalRows / learningUpdates|唯一决策、原事务调用者、记录 ID。各计数指单一业务键的净效果。重放和撤销另计|
|draw / position / numbers / ledgerPosition / ledgerNumbers / actual / hit|完整十位排列、单位置 K3、写后回读的同一动作及标签。命中与未命中均可作为正向流程例|
|history / space / snapshot / actionHash / auth / ledgerAuth / model / predictionModel|保留原始上下文和各摘要生成输入。预测时模型与冻结模型一致，授权对应交易|
|canonical / drawHash / oos / real / terminal / feedbackTerminal|按生产算法从原行复算新写入路径。首结与既有 REAL_REPLAY 分开，重放不得增加净行数|
|learningBase / nextModel / consumedModel|独立学习分支更新前后及首次消费的模型摘要。升级不修改原持证冻结资产。来源和父链仍需核原件|

`lab/negative24.py` 是字段格式和越界反例演示，严禁作为交付数据。分别关闭各路授权、让候选过期、模拟同目标竞争、落盘前撤权、提交后崩溃、重复回调、旧库迁移、更正和无反馈。对每个失败先找最早不一致的业务键，再回读是否错误记账。不满足独立资格时，合法无动作是业务正确行为，不能因此填造正向样本。测试条件只能在隔离环境建立。

## 四　完成定义

每批施工交付源差异、回归、Android 编译、原签名与交付回读。工程和现场独立列账。真机至少区分前台、退后台、熄屏、受限、进程重建、冷启动和权限撤销。逐期列计划机会、漏期原因、持久决策、截止余量、结算时延及积压年龄。无设备时保持待测，继续可做的静态、主机与构建工作。最终 W10 必须从合并后的同一版本重新采集。新策略的独立未来确认与正式已结仍需后续真实时间。
