# W01 开工前先打通发布通路

三项均归 **W01/A01**。A02 提供导出原件，A30/A31 在同一发行包上再验。先做 A01 的构建和回读适配，再做 A02/A03，三卡合格后才在批末签 W01。沿用 296 的原签名流程与 R34.2-B12 运输格式。以下行号固定到 `3d1743718be7905fd700856f6a336e26afe9f7c9`。不改 211、293、294、296 的历史身份。

<a id="wg1"></a>

## WG1　构建写入的继承身份无法通过已有通用验包器

**触发。** `tools/r344/prepare_field_batch.py:23–26,39–46,89–103` 只收 B00—B11。即使把 W 输入先行分流，`tools/r33/verify_plan_binding.py:251–256` 见到旧 211 绑定仍会生成 fieldRepair211。Gradle 在 `app/build.gradle:394–435` 调用 `tools/r344/build_identity.py:348–362`，构建包装器在 `tools/r33/run_release_build.py:40–44,59,77,101–106` 调用同一个 attach_execution。296 保留 vivo293_repair.json，execution_binding 在旧账通过时返回 293 后继依据，attach_execution 将其放在 postDeliveryRepair。见 `tools/r344/build_identity.py:91–143`。

**第一个冲突。** `tools/r343/field_delivery_contract.py:33–37` 按旧绑定文件是否存在分派，直接调用 `tools/r344/build_identity.py:180–198` 的 bound。这里用保留的 REV4 政策文件与 293 后继依据作相等比较，又要求文档含 fieldExecutionR344。两份结构不同，即使历史输入全对也会拒绝。该入口分别被 `tools/r342/ci_candidate_tests.py:908–914`、`tools/r33/package_ci_candidate.py:262–266,323–327` 和 `tools/r342/release_delivery.py:30–43` 调用。原函数对照实测旧政策形状可过，后继形状报 FIELD_EXECUTION_RECEIPT_BINDING。直接传 W01—W10 给旧 transport 全拒，case_originals(W01) 同样拒绝。未据此推断当时的 296 专项流程采用了通用交付脚本。

**最小修改。** 在原身份模块统一解码 B、已签 B11 后继、W 三类输入。历史 B 继续严格比政策与 fieldExecutionR344。后继复用 execution_binding 对原历史政策和已签 B11 的检查，随后单独比 postDeliveryRepair。W 在原版本事务旁原子记录不可变的 W 绑定，独立文件，禁止让原 prepare 脚本第 93 行覆盖历史政策。保留后继为只读祖先，当前 W 身份只允许一个。受信调度、Gradle、构建、设备、打包、复验均调用同一判别。明确要求 W 却缺 W 绑定时拒绝降级。不要通过删除历史文件来改变路由。

<a id="wg2"></a>

## WG2　套用 B11 会同时要求旧账已签与仍在施工，覆盖包也会选错

**冲突一。** `tools/r344/build_identity.py:106–122` 要求旧 B11 已签且无在建批。`tools/r344/b11_delivery_cases.py:65–79,240–244,352` 则先校验 B00—B10，再要求 B11 当前 ACTIVE。用同一套本地自洽的 B00—B10 前序摘要测试，ACTIVE 被旧末批工具接受，已签状态报 B11_ACTIVE_PREDECESSOR。两套工具适用阶段不同。W 只能只读旧签收，再独立推进 W 账。

**冲突二。** `tools/r33/package_ci_candidate.py:200–223,249–251,269–286` 分开核验 033 祖先与当前已装。旧分支将当前已装锁到 211。`tools/r344/build_identity.py:175,201–202,227–251` 又对 211 覆盖与历史报告集复验。原 validate_pair 以 296 作候选元数据、294 作已装时，在旧期望下报 EXACT_BOUND_BASELINE_REQUIRED。把 294 填到 033 的参数则报 EXACT_033_BASELINE_REQUIRED。保留 033 且用 294 的独立预期身份核 294，只返回 APK 兼容，仍需真做覆盖。

**落实。** W 保留原工具的 033 祖先参数。当前已装从 W 前驱回执取得，不能从待验文件自填预期。W01 的源码审查起点用 296，历史治理祖先用已签 B11，已装基线用经签名及发布记录核准的 294 或更新正式包。294 的非空覆盖仍单独验。W02 起重开上一 W 的 PUBLISHED_READBACK。把这些选择同步给 ci_candidate_tests、package_ci_candidate、release_delivery 和覆盖读回器。单独保留 211 等历史回归。用本批卡和专项收据集合分派 W 测试，不以历史 B11 的运行器或 B11 的七份报告作为 W 证据。

**导出次数和对象。** 按修订 10 的 PRESERVATION 与 BATCH_RECEIPT 同时满足。前版一次，覆盖后新建 A，经系统另存 A 并独立重开，供旧 check_batch_receipt.py:199–232 的 user_saved_zip 对齐 after_export。另起任务取消，再成功创建不同 job 的 B，重启取回 B、系统另存和独立 UID 分享 B。三份报告用前版、A、B，在同一非空库串行获取，每个 job 内独立比快照和字节。取消不占这三份。W01、W02、W10 及触及保全范围的批次另跑五个连续新 job、原始备份、分卷、空间、恢复与并发，复用 `tools/r344/b01_report_cases.py:350–376` 的检查逻辑，旧 220 身份留在旧用例。三份、五份、历史 B 的七份分别注明归属。

<a id="wg3"></a>

## WG3　下载状态无法独立证明 W 签收

**实测边界。** `tools/r341/publish_delivery_manifest.py:15–81` 的 collect 单独收到合法形状的 B12 索引加 W 元数据时，空资产列表及仅一个文本资产的输入均能返回 DOWNLOAD_BYTES_VERIFIED，返回值还丢失 repairWave、parentReceipt 和 sourceTree。改错文本摘要则拒绝。把运输码直接改为 W01 也被拒绝。现有 `tools/r342/release_delivery.py:152–158` 还会重开完整目录并比较索引，不能据此声称旧整条发布链接受了空包。W 必须完整保留第二次复验。

**修改。** `tools/r342/release_delivery.py:95–140` 的资产清单已有 APK、源码和工程总包，但未单列便于安装的 ZIP。给 W 显式产生独立安装 ZIP 并登记唯一 APK 成员、大小和摘要。用经过核准的签发分支校验候选清单，按同一 W、source/tree、方案提交及摘要、前驱摘要、构建 run/attempt、版本、签名和实际 APK SHA 生成发布索引。下载入口核必需资产集合和重名，完整保存 W 身份。重开公开 APK 和 ZIP 内 APK，逐字节对比实测候选，重新验证签名、版本与包内身份，保留下载完成时间、资产 ID 和日志。缺包、同名异字节、错批、旧 run、只有 collect 成功均不得推进 W 账。公开资产中禁止包含用户原始报告、私人数据库或密钥。

## 落地顺序和防止批次互相等待

1. 在独立工作树分别固定发布方案提交、应用提交及授权签发引用。先核历史 Git 对象与旧账可用性，再验其签收摘要和祖先关系。浅克隆缺对象先取相应历史。按旧 RELEASE_HANDOFF 选取真实签发入口，同时修改输入、候选和发布三处。应用树中不写本提交自身 SHA。W 绑定存方案提交及清单摘要、repairWave、transportStage、前驱和测试合同摘要。提交后才绑定 source/tree，打包后才绑定 APK 摘要。
2. 先在断网夹具验证身份往返、错批和缺件拒绝，再用签发入口做不公开发布的完整候选。保留版本锁和外部日志，重新分配版本时取已核应用、在用安装、已签候选及已发布四者最高值加一。当前已知最高为 577311296 时下一候选为 577311297。禁止重签同号不同内容。
3. W01 以同包的 A01—A03 与应保全回归验收。把 296 已失败的首期后台场景作为独立已知失败基线保留并重跑。未触及其业务的早批用已验证可运转的固定输入另验报告并发与原有能力，无回归方可签相应工程范围。基线失败未变须保留实际失败结果和 W03/W04 的首责，不能记后台已通过。若已有签发规则将此场景列为每批硬门，则先修通过该最小依赖并把改动、原卡、连带复验纳入当前批，禁止跳过失败、篡改测试或让 W01 等一个无法开工的 W04。
4. 形成 CANDIDATE_ONLY，合并同包必需作业。全部通过后仅由唯一发布入口上传，重下载、独立重验，再形成 PUBLISHED_READBACK。用预期前驱和账本提交做条件追加。重试先查同身份回执，已存在只复用相同字节。W02—W10 依次核上批已签项，前批候选、旧 B 收据或缺失原件不能授权下一批。每批保留正例、反例、原始命令、变更文件和拒因。

### 复算范围

运行 `python3 -B tools/gate_release.py /path/to/296`。脚本核定 13 个基线文件的 SHA-256，执行原 Python 函数。WG1 以实际政策与后继 JSON 作为历史校验成功后的返回值，固定 Git 引用和既有绑定以隔离写读差异。WG2 用合成历史链和 APK 元数据。WG3 在临时目录用内存响应复核原收集器。未改应用、未联网、未执行签发。脚本用于复现原缺口，施工后另在真实 W 入口运行相反断言。
