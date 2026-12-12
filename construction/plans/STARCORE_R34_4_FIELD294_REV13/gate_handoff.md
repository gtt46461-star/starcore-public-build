# 从施工到签收的可执行交接

适用于十批。W01/A01 先把这些读取器接入原工程测试与签发流程，H03、H04 在 W10 用整条已交付历史终验。工具只读指定 Git 对象与工程证据，在独立取证目录写索引及本地摘要。没有在线签发、上传、自动交易或对用户库的操作。不能把离线摘要当作远程账本签名。

<a id="h01"></a>

## H01　逐项索引，禁止母卡代签专项

修订 10 的 [check_batch_receipt.py](../STARCORE_R34_4_FIELD294_REV10/tools/check_batch_receipt.py) 核本批母卡及各卡内三方原件。将 A02 生产事件改指 A01 原始字节，并同步更新文件摘要，原检查仍可通过。两个事件写相同的 valueHash 也不能证明原值一致。原工具保留用于兼容校验。新工具从修订 8 至 13 的原表重建首责、前置与复核编号，读取每条观测的原值重算摘要，再与母卡原件对齐。[合成反例及结果](audit/selftest13.json)

**开工。** 在计划目录执行下列命令。PLAN_REPO 是独立的 main 检出，PLAN_COMMIT 为包含本版本的完整提交。APP 是应用分支，保留 296 至施工版本的 Git 历史。EVIDENCE 在仓库外，仅供工程取证。先取得原签发线和历史账，沿用 [原签发入口](../STARCORE_R34_4_FIELD294_REV10/RELEASE_HANDOFF.md) 和 [WG1–WG3](gate_release.md)。本地工具不会替代原审批、原签名和原构建测试。

```bash
W=W01
mkdir -p "$EVIDENCE/$W"
python3 -B tools/wave13.py work "$W" --source "$APP" > "$EVIDENCE/$W/work.json"
python3 -B tools/wave13.py binding "$W" --evidence "$EVIDENCE" --plan-repo "$PLAN_REPO" --plan-commit "$PLAN_COMMIT" > "$EVIDENCE/$W/binding.json"
```

work 列出每卡原修改、原文件、方法或范围、签发端单独定位、首责及交接。REMAP_REQUIRED 表示旧文件有变化。用 git diff 和新方法重新定位，保存旧定位到现行方法的对照及验证结果，不能直接按 296 行号覆盖。签发引用不在应用分支读。binding 输出 W 绑定，W01 的 parentReceipt 为 null，后续取前一批 published.lock.json 的 SHA-256。构建前由受信流程对照已签 B11 或前 W 在线账的真实摘要。仅生成绑定没有签收效力。

**接入生产构建。** 在 296 的 tools/r344/build_identity.py 的 attach_execution 复用现有判别，把本次校验后的绑定原样放在 build-identity-r334.json 顶层 repairWaveR344。仍由 app/build.gradle 原两个生成与再验任务产出。绑定含 planCommit、planSha256、contractSha256、repairWave、transportStage 与 parentReceipt。运输码沿用 B12。执行 tools/r33/run_release_build.py、package_ci_candidate.py 与 tools/r342/release_delivery.py 时均重开该对象，缺字段拒绝。不可将当前 APK 哈希或当前签收哈希写入产生它们的包。验包时从 APK 重开 r31 和 r334 两份身份，核 source_commit、source_tree、source_dirty，再独立核原签名、版本、包名和受测哈希。

**每卡改动。** Wxx/changes.json 为以当前卡号为键的 JSON 对象。每个值的 implementation 和 tests 是应用 Git 树中的真实路径数组，methods 是类和方法清单，command 是运行命令，before 和 after 是真实触发条件与观察结果。原功能已对时保留实现，在 alreadyImplementedEvidence 中引用本批独立回归原件。单列授权签发分支的变更提交与实际运行地址到签发账。应用树只核应用路径。至少一项必须有实质实现或测试变动，单改版本不能通过。工具比对 Git 文件集合与身份，方法是否真的执行由测试原件和代码复核确认。

**批量取证。** 沿用原 AndroidTest、tools/r344 的逐阶段运行器及真实 UI 驱动。逐测试调用适配器，自动迭代 work.json 的 cases。相同 APK 可在一次用例里观察多项，无需人工创建上千个独立任务。每项输出三条 JSON 到 Wxx/observations.jsonl。每行至少含下列字段。

| 字段 | 原件及判定 |
|---|---|
| identity | 与本批 [原母卡收据](../STARCORE_R34_4_FIELD294_REV10/BATCH_RECEIPT.md) 一致的 wave、source、apk、signer、version |
| id、owner | work.json 中的 key 和 owner。对象另附 caseKey，区分原子、矩阵、图表、表项与同名专项 |
| kind 和 outcome | producer 对应 ACCEPTED，consumer 对应 READ_BACK，negative 对应 REJECTED。拒绝例还需有实际 reason |
| run、objectKey、entry | 读写同一 run 和业务键，写者与独立读者记录各自实际方法。反例记录真实错源、错期、拒绝或回滚入口 |
| value | 两端各自提取的同一业务投影，必须能比较。保留非空对象中的显式零、未知、缺失原因和分母。负例记录被拒对象、拒因和未发生写入的读回。不能仅填 PASS |
| trace | 相对本批目录的 path 与完整 SHA-256，指向此次观测的非空独立原始片段。不同观测不可复用相同字节。共享日志按真实断言截取带业务键、方法、样本和原日志定位的片段，保留原日志。禁止仅换编号制造新观测 |

原生测试断言通过后才可输出相应结果。对 CHECK 比原检查的状态、来源和读取结果，对 METRIC 比分子、分母、角色、窗口、单位与缺失原因，对 OBJECT 比实际来源、实例、输入、消费、效果和初个缺口，按 [逐对象原要求](../STARCORE_R34_4_FIELD294_REV10/OBJECTS.md) 操作。缺表、超时和未穷尽不能伪装正常空集。跨卡 JOIN 在较晚卡已实装后以当期真实入口重跑，较早卡不等较晚卡。只读项以原查询、独立重算、故意错位的拒绝作三方。新生对象按 [GC03](gate_charts.md#gc03) 证明前态不存在，不填假父代。正例两端比较的是同一出生后的对象。候选内涉及公开发布的条目只测发布准备、拒绝及已有历史下载回放，正式交付另受批末实际下载约束。

```bash
python3 -B tools/wave13.py index "$W" --evidence "$EVIDENCE"
```

index 不填造观测。它以 Python JSON 规范化值，UTF-8、键排序、无空格、禁止非有限数，涉及精度时用固定精度字符串。生成 fragments、cases.jsonl 和 cards.json。将 cards.json 的数组直接作为原 candidate.json 的 cards。索引再次核对观测行与原件，拒绝重用、漏项、错卡、错包、错键、数值不匹配。适配器应将观测、原始导出与测试报告保存在同一个不可变运行目录。失败保留原件，修后用新目录。没有通过的批次不写最终收据。索引无法证明原始记录没有人为编造，受信执行环境须另验日志来源、实际断言和采集身份。

<a id="h02"></a>

## H02　验证同库导出、取消、重启及独立分享

[原保全规程](../STARCORE_R34_4_FIELD294_REV10/PRESERVATION.md) 的三个常规 job 是前版、当前 A、当前 B。取消不算新成功，恢复原 job 也不增加计数。前版可保留 294 真实读取错误。本批工程正对照的三个阶段中，当前 A 和 B 要能执行 96 项读取。故障注入另跑，业务为零或资格不足仍如实记录。原表所列 11 处错误为 RSEC-018、030、305、306、307、309、310、312、313、314、315，读取恢复归 A02，各自业务达标回原卡。W01、W02、W10 和涉及保全范围的批次，单独再跑五个连续新任务，原始备份、空间及中断相关全套测试。这五个任务用正常 DIAGNOSTIC 对照，完整原始备份另验。

保留原 preservation 的五个引用，再写 Wxx/preservation13.json。各文件引用均为本批目录相对路径 path 与 sha256。

| 字段 | 取证要求 |
|---|---|
| oldExternal、savedB、sharedB | 由外部读取器取得的前版、重启后另存 B、独立 UID 分享 B 三个文件。原 user_saved_zip 仍对应 A。若有外层分卷，先验外层再以同一内卷比较 |
| cancel、restartB、independentUid | 三份事件 JSON 引用。每份含 identity、operation 取对应字段名、result 为 PASS、original 指向真实操作记录。取消的 jobId 独立，后两项 jobId 同 B。分享记录 sender、reader 两个不同的 UID 整数 |
| fullRequired、scopeReason | 布尔值及判定依据。除三个强制批次，修改 UI、目录、快照、存储、身份或相关依赖时同样取 true，审批人照 Git diff 核实 |
| fiveJobs、fullSuite | 需要全套时给出五份归档引用，逐份核同库、身份、递增采样和独立 job。fullSuite 以同格式事件引用附全套原始结果和命令。其它批次 fiveJobs 为空数组 |

不能把满盘失败案例混进正常五连测，也不能删掉故障原件。恢复测试核对旧指针、等待任务与独立另存的先后顺序。现场不同来源的原始报告单放，保持 AWAITING_NEW_REPORT 不阻塞工程测试。

<a id="h03"></a>

## H03　末批重走真实业务而非汇总历史通过数

W10/A30 在同一签名 APK 重做 A01–A29 的关键读回和当前 305 个报告对象。300 个以 FINAL/ 再验，其余 5 个本来归 W10。历批详细专项继续沿前序原件逐批重开。不能把 294 的真实零值换成工程正例。重点联测按 [唯一主链与停机点](MAINLINE.md) 顺序，重放低空间、恢复、无前台、乱序、写者忙、大库、漏采、策略无资格和有资格两端。旧审核输入和故障原件用单独场景，不能计入新成绩。

<a id="h04"></a>

## H04　从 W01 重开，分清验包、发布与设备证据

复现方式为先破坏 W02 对 W01 的摘要，随后从损坏后的 W02 正确计算 W03 的前驱摘要。原工具只给 W03 和 W02 时可过，给 W02 和 W01 则拒绝。现在逐批重新打开，候选和公开收据不得改变工程内容。W01 首次绑定没有上一 W 摘要，previous.source 仍为已核 296。W02 起 previous.receiptSha256 取前批最终 receipt.json 文件摘要，包内 parentReceipt 指前批 published.lock.json 摘要，二者不可互换。

```bash
COMMON=(--evidence "$EVIDENCE" --source "$APP" --plan-repo "$PLAN_REPO" --plan-commit "$PLAN_COMMIT" --build-tools "$ANDROID_BUILD_TOOLS")
python3 -B tools/wave13.py candidate "$W" "${COMMON[@]}"
# 仅在签发端完成同包真实发布和重下载后执行下一步
python3 -B tools/wave13.py published "$W" "${COMMON[@]}"
```

1. 使用 [原收据所有字段](../STARCORE_R34_4_FIELD294_REV10/BATCH_RECEIPT.md)，文件名 candidate.json，状态 CANDIDATE_ONLY，不含 publishedReadback。前面已签各批目录原样保留。工具重开计划 Git 清单、源码树、SHA、版本、包内绑定、apksigner、aapt、原卡及新增索引，输出 candidate.lock.json。A31 在此时仅表示本次具备送签工程条件。
2. 真正发布后另存 receipt.json。仅把 deliveryState 变更为 PUBLISHED_READBACK 并附真实 publishedReadback。重开实际公开 APK、安装 ZIP 和测试原件，产生 published.lock.json。受信签发端仍须核下载 URL、发布资产与运行 ID，依前一笔摘要原子追加远程 W 账。只有本地摘要时不得开始下一批。发布重试只续传缺件，相同名称不同字节要拒绝。
3. 若在提交前已取得独立原始报告，可在两阶段均加 --field-dir 指向工程目录之外的目录，Wxx.zip 对应声明独立现场原件的批。后到手机报告另立追加记录，关联 published.lock.json，不回写封存的工程包。无现场证据不填通过，手机运行时长、时延、自然未来样本和真实成绩分别实测。

命令失败时按最早失败的真实入口归属原卡，保留失败施工树和日志。前序未正式签发可以继续本批受控开发、复现和测试，不能通过修改旧签收跳过原失败。
