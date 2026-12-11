# 数据库重建、旧备份交接与训练输入占用

源码固定在 3d1743718be7905fd700856f6a336e26afe9f7c9。路径前缀 J = `app/src/main/java/com/ethk3/novaonepro/`，C = `app/src/main/cpp/`。本页三个反例分别取得独立输出。它们说明当前实现存在故障窗口，294 报告没有记录这三个具体事件发生，不能据此将它们认定为该机磁盘数字的原因。

| 编号 | 主责 | 源码位置 | 在固定源码实测的结果 |
|---|---|---|---|
| STORE-01 | W02/A05，W10/A30 跨批复验 | J/StorageMaintenanceFileR82.java:80、101、107、110、115；J/StorageBudgetR31.java:290；J/DatabaseCoordinator.java:589；C/storage_maintenance_r82.inc:89 | 正常重建原生副本，预算复核时注入 IOException。原数据库哈希保持，20,480 B 的候选可读且仍占空间，首次 journal 尚不存在。恢复返回 NO_PENDING_SWAP，再次重建被 “unowned rebuilt file exists; preserved” 拒绝。 |
| STORE-02 | W02/A05，W10/A30 跨批复验 | J/StorageMaintenanceFileR82.java:66、100、140、147；J/StorageMaintenanceServiceR82.java:104、109、115 | 给定已满足授权与还原证明的临时替身，在删除备份后的目录同步点注入 IOException。此时备份已无、回执尚存，清理重试拒绝“original backup is missing or checksum differs”；再次直接重建拒绝“retained backup must be handled before another rebuild”。Service 重建分支见到回执还会跳过去验证已经缺失的备份。 |
| STORE-03 | W02/A05 统一字节口径，W05/A14、W06/A17 复验训练输入，W10/A30 | J/r952/DevelopmentProductionCP12.java:137；J/r952/HistoricalTrainingReceiptCP12.java:63；J/r952/TrainingCasCP12.java:15、46、52、53；C/report_native_cp4.c:370、376、382 | 在容器的临时文件系统放入 32 个哈希命名且可核实内容的 17 B 文件。真实 JNI 遍历回报 544 B；按每个文件 st_blocks × 512 求和得到 131,072 B。现行检查把文件逻辑长度和待写逻辑长度直接同 128 MiB “physical CAS” 上限比较。分配差额取决于实际文件系统、稀疏性与文件大小。此夹具只验证计量错误，没有跑业务训练或填满设备。 |

## 可以落地的修改与边界

**STORE-01**。保留现有独占离线所有者、SQLite 全部类型/ROWID 校验、两次交换与 fsync。原始库哈希核实且空间准入后，在创建候选文件以前先持久化 COPY_IN_PROGRESS 状态，含操作 ID、规范化原库路径及哈希、私有候选名、创建前候选不存在的检查。候选名由该 journal 与操作 ID 确定，禁止覆盖现存对象。生成成功后依次复核源、候选、预算，持久化 PREPARED 后复用既有交换。启动恢复遇见 COPY_IN_PROGRESS 时，在同一独占所有者下核对源状态；源未变且候选归本意图所有时才可按合同重新验证成品或清该次临时副本并重新执行。无法证明归属、源发生变化、活读锁、旧版遗留无意图的候选均保留，列路径/长度/摘要和具体阻塞原因，提供独立有证据的处置入口。分别在意图前、写入中、reconcile、写 PREPARED 前后以及两次 rename 前后断电/中止，验证恢复后原主库可打开、没有二次交换或无依据删除。原发布版无 journal 的同名文件不能自动套用新协议。

**STORE-02**。复用旧的显式清理授权和既有恢复证明。先在该回执或既有维护日志中原子记下 DELETE_INTENT（原有效授权、还原证明、源身份、拟删除备份 SHA/长度、数据库路径、操作 ID），持久化后在独占锁内重验原件，执行 unlink 和目录同步，再持久化对应操作的终态；再次调用按同操作恢复。已有意图且目标已无时核对原身份和可信证据后补终态，实际新增释放量记 0；尚存时按原证据重验再操作。旧回执缺原件且无已提交删除意图时只隔离并保全其他原件，禁止补称已释放、伪造旧授权或要求清除用户数据。验收覆盖 unlink 前后、目录同步与终态前、重复请求、新旧回执、主动取消、源或 SHA 被替换；重启后可创建下一次合法重建，恢复证明检查保持有效。

**STORE-03**。在原 JNI 目录遍历与同一 admission.lock 内同时输出逻辑字节、已分配块、条目数和不确定/异常状态。保留哈希、类型、独占发布、部分文件和大小校验。物理上限用可核实的分配块核算；用正确文件系统的分配粒度对预计写入估计保守预留，落盘同步前后复核候选实际块和剩余空间。预算不足或块数不可得明确等待，确保旧发布件和已有引用仍可重开、重试不重复收费。对支持稀疏/压缩的文件系统保留两者各自单位；全应用预算负责目录元数据等范围，避免两处重复计费。检验小文件、稀疏大文件、相同哈希重放、临时件、两个发布者、末块跨过限额和重启后重新入场；现有大文件读/写、旧数据库和报告导出仍通过。严禁用简单降低 128 MiB 掩盖。

## 工程核证

`python3 tools/star_storage_probe.py /path/to/application-checkout`。完整 Linux JDK、C 编译器和 Python 3 的环境中可运行；仅装 JRE 但提供 jdk.compiler 模块时可加 `--jni-include /path/to/JDK/include`。它从给定检出编译未经修改的 StorageMaintenanceFileR82 及全部 28 个生产 C 编译单元（report JNI、SQLite amalgamation、Zstd common 8/compress 14/decompress 4），两份自有 .inc 均随 JNI 进入主机共享库；数值由真实 JNI 产生。复核原生副本中的 UTF-16LE、中文 TEXT、PK/rowid、WITHOUT ROWID 和 BLOB 均得到原值。JVM 中权限/Android 空间观察外围采用替身，在授权条件已满足后模拟目录同步与预算中断，不是设备授权流程实测。该工具固定复现旧源码缺陷；施工方应在应用原有 Android/离线维护测试入口新增反向通过断言（恢复、准入、回执幂等），以当前改后提交和原签名覆盖安装测试签收，不得将旧版预期拒绝当作修复通过。签名设备的实际块数、逐 ABI JNI 以及写满、进程死亡和系统重启分别列待测项。

## STORE-04　损坏或缺失的一张归档请求挡住其他表（源码路径核证，尚未在设备上切断请求文件）

**W02/A05，W10/A30**。J/DataRetentionGovernorR900.java:49–58 优先读全局 INFLIGHT；对应 JSON 已缺而 SQLite 的 inflight 仍在时，第 56 行直接抛 RETENTION_REQUEST_MISSING，尚未检查 .receipt。第 157 行只写 r900_retention_truth，没有推进或隔离该项；下一次仍先走第 52 行，无法到达第 111 行延期历史重放或第 139 行下一张归档。J/AutoFetchService.java:5925–5930 按现有调度会继续尝试。这个结果以无其他恢复手段及时补回同一文件、已过 backoff 且本轮进入该维护任务为条件。一次干净提交按 148–150、691–695 的顺序先落文件再记 inflight，普通重启本身并不证明文件会丢。

施工时用既有事务所有者以原 requestId、源版本、页的成员和哈希身份检查 journal/独立已发布的回执、CAS、部分归档登记及 prune 游标。如果能从已验证的原件精确重建请求，先原子恢复再续做；没有可验证发布证据则禁止删除任何源行。已有部分 publish/prune 的必须保全对应 CAS、locator、尚活的原行、游标与身份；持久登记隔离并释放全局单槽时须 CAS 核对仍是同一请求，后续从不可替换的同一证据恢复该页；其他安全表可继续推进。明确每张隔离页 / 重试条件，不能丢弃整个 inflight 或直接把缺页标作已归档。对只有 DB 标记、仅有效回执、错身份回执、缺源文件且 prune 已部分提交，以及同时新增其他表数据分别验收；三次调度后应有可追溯的恢复/隔离状态、其他表可推进，旧页无新增无证删除。此项与 STORE-01 的离线重建文件协议有不同的所有者和文件，分开施工。
