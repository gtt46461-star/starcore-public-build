# 检测报告、矩阵消费和签发验收

应用对象为 `3d1743718be7905fd700856f6a336e26afe9f7c9`，签发引用为 `34a22825b42d84c842495313d0a7985f1c6f70f1`。12 月 11 日查询公开 Actions 与 Releases 时，末次可见运行时间仍为 12 月 6 日 06:51:49 UTC。已发布最高现场包为 294；296 主运行 47619764818 失败并跳过发布，独立跨批运行 47619816632 成功。B 账本固定提交 `c8d179800de9de678ed52ef229d32fbc160cdc6b` 有 B00–B11 共 12 项，B00 为 220，B11 为 293。该账本没有 W 签收，旧批签收不能覆盖新代码。这些是公开工程记录，现场效果仍以对应设备报告复核。

## W01/A02　SAF 验收能接受错位的检查和重复的矩阵

`tools/r342/report_ui_driver.py:248–268` 的 `verify_report` 检查 96 行、19 项、12 章、44 指标和完整归档摘要。296 的真实调用点 `tools/r344/vivo294_report_device.py:139–153` 额外收集 `completes_contract` 状态，却没有核对检查名或矩阵 ID 集合。工程探针实际调用该版本的 `verify_report`；用具有完整有效成员摘要的同规模本地工程 ZIP，正常 96+19 通过，删除 1 个 RSEC 触发 CHECK_CATALOG_COUNT，换掉 1 个正式 RSEC 并补 1 个未知 ID 通过，19 个矩阵以单一真实 ID 重复 19 次也通过。该对照定位签收误判条件，不主张已发布报告发生过这些置换。

在原读回器中复用 `tools/r344/b01_report_cases.py:52–80` 的冻结名册、重复键拒绝和逐项状态验证；调用方传入已有冻结清单及版本。按 `MatrixRegistryR30.java:11,33` 的 R930 原件精确校验 19 个唯一 ID，验证每条状态和该状态必要的字段。SU2 独立合同、18 张图的 ID/可用状态各自比对，不相互补位。矩阵明确 OBSERVED_EMPTY 可以如实导出；业务是否已有数据另列。对正常、缺失、未知替代、同名重复、无内容、旧来源以及同设备三个新 job 的连续导出分别保留结果，重新打开公共路径实际保存的文件。沿用已有报告格式和 SAF UI，改动集中于原校验入口。

## W04/A13　空的服务偏好记录也会被签发器当成已经采到心跳

签发树 `.github/vivo-295-regression.py:95–116` 实际被 296 的 `.github/workflows/field-296-cross.yml:137` 调用。其 90 秒循环只要读到有效 XML 就写 live-provider.json；结束只检查文件是否存在。主机运行该循环原代码，仅用可解析的空 `<map/>` 作读数，18 次后得到 null 的 init/stage/counts/outcomes 和空 transport，函数仍成功退出。该现象解释了为什么跨批作业成功不能单独证明手机连续运转；不能据此推翻那次其他 23 项方法的结果。

保留原服务启动和采样，记录本次 APK/进程令牌、采样起点单调时钟和起始计数；连续两次可解析有效采样且计数/完成时钟越过启动基线才给心跳通过。采样缺失、旧进程值、计数不前进分别成因编码。无外部网络可记录真实失败/重试的传输活动，业务验收另由受控 provider 的目标期结算证明，避免把外部不可用直接误报为采样成功或应用无响应。验空 XML、仅初始不变、仅旧进程、实际传输失败后重新请求、受控目标冻结与结算五种情形。W01 接收对应证据的状态和来源，W04 对这项业务受控验证负责。

## W01/A01、W10/A30　发布前没有等待独立跨批结果

签发树 `.github/workflows/field-296.yml:149–175` 的 publish 仅依赖 build-and-test；跨批另由 `field-296-cross.yml:112–148` 执行。DAG 没有从跨批结果到发布的边。因此在主运行成功而跨批失败/取消/尚在运行的组合下，这个专项模板仍有条件进入发布。本次 296 恰好是主运行已失败，故实际跳过发布。W 的唯一正式发布 owner 应将本批工程、跨批回归、后台与报告结果汇入同一 candidate digest 再发布。允许改成调用同一可复用工作流后 needs 汇合，或独立流程提供经校验的完成收据；两种架构中只保留一个正式签发路径。回执绑定运行 ID、attempt、源提交/树、证书、APK 哈希、环境、每项结果和必需原件。缺失、取消、失败、同包旧运行、另一包、同名不同字节均拒绝；验全通过且同一候选物时只发布一次。W01 建立等待/汇合，W10 用公开下载后的同包复验。

## W08/A23　多来源提案的矩阵消费会漏记或误记

`app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchContextR30R1.java:294–298` 把多来源完整列表写入 proposal.payload_json.sourceRuns，标量 run_id 只记第一项。`MatrixRegistryStoreR30.java:55–56,71` 用标量 run_id 连接同运行全部矩阵，以提案/子代记录给每种矩阵贴上 ACTUAL_SOURCE_LINKED_ALGORITHM_RECEIPT。该 SQL 未比对被使用的矩阵哈希或运行中的实际贡献。探针对当前 Java 中的 SQL 原样建 SQLite 工程样本；两条引用 runA/runB 以及同 runA 的另一矩阵，实际只列为 STUDENT_ERROR、INVARIANCE；runB 的 FEEDBACK 漏记，同 runA 的两个种类同时获得消费标记。该结果说明统计不能单凭该连接证明精确消费，不据此推算手机当前是否已有子代。

W08 在实际来源读取与子代提交的既有写事务保留 (proposal_id, child_policy_hash, source_run, matrix_hash, matrix_kind, dataset/revision, cutoff, consumer_version) 的精确引用。生产处复用已校验的 sourceRuns、来源哈希和原始 tensor；只在确有矩阵输入且校验通过时留下矩阵边，建立逐键幂等约束。旧记录从原件能唯一验证才重建；只有共用 run 或缺图、哈希、子代时另列已消费提案、矩阵精确来源待证。清点所有来源，不把同运行其余快照自动列入。让报告与研究图查询同一精确关系，区分产生快照、提案引用、子代采用、未来效果。验两来源一子代、同运行两矩阵仅用其一、独立两子代、重试无重复、旧证据不足、异版本/时点拒绝；负例不能给策略晋级加分。

## 复验

`star_release_probe.py --app <含上述应用提交的克隆> --sign <含上述签发提交的克隆> --plan <含 audit/report_coverage.json 与 audit/object_actions.json 的方案目录>`。脚本使用 Python 标准库，从固定 Git 对象加载报告验证函数、签发采样段与真实矩阵 SQL。工程 ZIP 和 SQLite 仅在临时目录生成。公开发行、Actions 和工程账的独立来源可分别查看 [294 发布](https://github.com/gtt46461-star/starcore-public-build/releases/tag/field-startup-577311294-8999f58fab1e)、[296 主运行](https://github.com/gtt46461-star/starcore-public-build/actions/runs/47619764818)、[296 跨批](https://github.com/gtt46461-star/starcore-public-build/actions/runs/47619816632)、[B 批账本](https://github.com/gtt46461-star/starcore-public-build/blob/c8d179800de9de678ed52ef229d32fbc160cdc6b/construction/execution/R344_REV4/EXECUTION_LEDGER.json)。
