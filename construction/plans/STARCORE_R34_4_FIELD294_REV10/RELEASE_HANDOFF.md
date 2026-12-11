# W01 怎样从 296 源码交付可以覆盖安装的新 W 包

W01/A01 负责接好一次，W02—W10 沿用同一发行合同，A30/A31 在最后一次发布下载后再验。手机原报告为 577311294；施工源码基线为 577311296。12 批 B 工程记账至 B11 / 577311293。三者分别入账。

## 已核实的三个入口

| 固定读取对象 | 现有行为 | 对 W 批的影响 |
|---|---|---|
| 方案主分支的 build-apk.yml，9711438 | 只有 debug 构建并上传 debug artifact | 修改 main 上同名 YAML 无法让已授权签名流程接受 W。 |
| 应用 3d17437 的 tools/r344/prepare_field_batch.py、build_identity.py 与 tools/r33/advance_release_version.py | B00—B11 对应 B01—B12 运输码。已有 vivo293_repair 文件时继续旧政策须指定 B11 和已签历史账。版本锁维护四份同时生成的身份文件。 | 直接传 W01 失败。把 W01 改名 B11 会继承 B11 的案例和验收政策。 |
| 签发引用 construction/r27-20261028 的 34a22825，.github/workflows/build-apk.yml 第 503、540、556、580、1233、1356、1359 行 | 运行限制到指定分支，入口只收 B 列表，candidate 与 publish 两边独立按 B 校验，发布下载后调用修订4账本 accept。 | 只改应用、只改输入正则或只改候选构建，均无法签出正确的 W 回执。296 专项另有 field-296.yml、field-296-cross.yml；后者固定下载 run 47619764818 的 APK。复用测试时必须从当批独立构建清单取得输入。 |

[签发工作流固定版本](https://github.com/gtt46461-star/starcore-public-build/blob/34a22825b42d84c842495313d0a7985f1c6f70f1/.github/workflows/build-apk.yml#L503) · [296 主工作流](https://github.com/gtt46461-star/starcore-public-build/blob/34a22825b42d84c842495313d0a7985f1c6f70f1/.github/workflows/field-296.yml#L145) · [296 跨批工件输入](https://github.com/gtt46461-star/starcore-public-build/blob/34a22825b42d84c842495313d0a7985f1c6f70f1/.github/workflows/field-296-cross.yml#L115)

## A01 的修改顺序与唯一签收

1. 应用分支沿用已固定的 R34.2/B12 APK 运输格式和 existing signer。W01 在原工具旁实现 W 模式，将当前 policy 版本、W01—W10、所属卡、应用 source/tree、固定方案提交和清单哈希、上一批接受摘要写入独立 W 绑定。保留原 B 映射和原签过的 B 账。工作流参数明确区分 repairWave 与 transportStage。既有四文件版本事务与外部 journal 原子重开；新号取已签候选、源码、用户已装和已发布四项可核最高号再加一；重试同一未改动工件可重读，不重新消耗版本，改代码或重新分配构建身份后再签更高号。source commit 只在生成后的构建身份写入，不把自身 Git 哈希写进被它哈希的提交。
2. 在签发分支 build-apk.yml 的触发、候选、构建身份、测试、重开下载和最终 accept 全程识别同一 W。签发入口验证固定仓库/授权 ref 与应用分支合法后代，固定 plan、W、parentReceipt 和 APK 身份。W 路径读取独立 W 账和对应 W 卡清单，旧 B 账作为祖先只读。W 申请若缺 W 绑定、W01 前版身份、上一 W 已签回执，直接拒绝并保留原因。原 B 修复及历史签收按原规则分别验证。任何输入不得凭 W/B 数字相同转换证书。
3. 新 W 路径在 tools/r342/release_delivery.py 的 inspect_candidate、tools/r344/build_identity.py 的 identity/bound/signed_originals 的既有调用边接入。包内 build-identity、发行清单、原签名、包名、source/tree/version、当批实际测试/工程回执及发布下载字节交叉核对。每个运行从 GitHub 工件/构建收据取得受测 APK 的实际 source/tree/hash，再同包内身份相对；禁止把当前 HEAD 和另一次构建的 APK 临时拼成身份。继承测试须逐个验证本次实际安装和执行对象。
4. W01 的治理祖先是 B11，覆盖安装起点由实际可取的上一签发包和本机证据确定。另设手机 294 非空库升级场景。W02 起以前一 W 经签名和重下载确认的 APK 为升级基线。各批原岗位执行 W 卡、三次导出及正常业务保护，旧签收只能证明当时做过。读回器的 Android 签名检查须用 SDK 实跑；在生产发布路径确认为 VERIFIED，纯主机默认跳过不得签成签名已验。
5. 运行关闭或发布超时，按 W + source + buildRun + APK SHA 和预期上一签收摘要恢复，读取原 draft/公开文件和远端 W 账。未上传完只补缺失的相同内容；同名不同字节拒绝。公开后重下载 APK 和安装 ZIP 并对比，两者与本次 APK、包名/证书、字节大小和版本相符，才能以期望的上一个账本提交原子推进 W 状态。并发签同一个 W 只接受一条；竞争失败者重新读同一结果或留待人工核查冲突。保存来源；应用仓库的 W 收据和签发分支 dispatch 两个提交须分别记账。

| W01 原位回归 | 可复验结论 |
|---|---|
| 合法从 296 源码加实际签发旧 APK 与 294 非空库出 W01，三份 B 继承文件逐字节校验 | 当前方案的卡都经历正常消费者、重复导出、覆盖回读，发布重下载后签 W01。旧 B11 回执仍可用原工具读取。 |
| candidate 已支持 W，发布端仍把它送去 B11 accept；或以旧跨批 job 的 APK 配新 HEAD | 前者在发布前检查失败，后者在包内 source/tree 核对时失败；保持 W 未签。 |
| W02 从没有 W01 签收的 commit 开始；改 source 却重用 W01 原包；同一成功上传后断线重试 | 前两例拒绝并列出实际冲突键，后一例重开原包只签一次。 |
| W10 同一包的工程场景通过但用户设备新报告尚缺 | W10 可发布工程包并登记现场待证。应用效果、策略胜率、后台时长继续从该包的新报告验证。 |

旧版流程及上述核对有离线读回程序。clone 需含签发引用的固定提交；浅克隆先获取应用线和签发线的相应历史。程序只核旧入口及其排斥 W 的事实和版本绑定，W 的 Android/发布行为须施工后验证。

```sh
git fetch --no-tags origin construction/r27-20261028
python3 -B tools/inspect_release_routes.py --source /path/to/app-repo
```
