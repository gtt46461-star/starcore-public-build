# 修订 10 · 全源检查与可施工问题表

2026-12-11。公开发布仍为 577311294，应用施工分支为 577311296。复查当时的 main、施工和签发三条分支及发布回执，未发现修订 9 后的新应用提交、W 批次发布或比 294 更新的手机原始报告。296 构建和签名已有证据；主运行的退后台赛前冻结用例失败，另一个跨批作业通过 23 项方法。既有 B00—B11 批次是到 293 的历史施工，不能据此给 W01—W10 签收。

**这次补入 26 项可定位的工程缺口。** 下表逐项列出主责。每一行的专项文件含源码、触发、后果、具体修改、正反用例及证据范围。修订 9 的原始回执、31 张施工卡、18 张逐图合同、96 项报告检查、44 个指标和 165 个对象继续适用。现场失败、隔离样例、控制流风险分别取证。相同现场现象可能涉及多个责任卡，下面的数字不能直接与以前各版的问题数相加。

| 编号 | 问题 | 先负责的卡 | 本次证据 | 源码与返修 |
|---|---|---|---|---|
| RT10-1 | 同期开奖按返回顺序选择不同号码 | [W03/A07](batches/W03.md#a07) | 组件实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/ApiParser.java#L1054) · [修法与验收](star_runtime.md) |
| RT10-2 | 多余非法字段被吞掉 | [W03/A07](batches/W03.md#a07) | 组件实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/BinanceGameContract.java#L286) · [修法与验收](star_runtime.md) |
| RT10-3 | 文本包装兼容分支不可达 | [W03/A07](batches/W03.md#a07) | 组件实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/ApiParser.java#L209) · [修法与验收](star_runtime.md) |
| RT10-4 | 系统校时后持续隔离 | [W03/A08](batches/W03.md#a08) | 组件实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/TimeSourceR811.java#L31) · [修法与验收](star_runtime.md) |
| RT10-5 | 已落库重启后缺 S0 冻结补投 | [W03/A10](batches/W03.md#a10) | 源码及条件实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java#L3409) · [修法与验收](star_runtime.md) |
| STORE-01 | 重建候选先于恢复意图落盘 | [W02/A05](batches/W02.md#a05) | Java/JNI 实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/StorageMaintenanceFileR82.java#L107) · [修法与验收](star_storage.md) |
| STORE-02 | 删除备份中断后无法继续 | [W02/A05](batches/W02.md#a05) | Java/JNI 实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/StorageMaintenanceFileR82.java#L147) · [修法与验收](star_storage.md) |
| STORE-03 | 训练容量误用逻辑字节 | [W02/A05](batches/W02.md#a05) | 原生实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/cpp/report_native_cp4.c#L382) · [修法与验收](star_storage.md) |
| STORE-04 | 失踪的归档请求堵住其他表 | [W02/A05](batches/W02.md#a05) | 源码条件 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/DataRetentionGovernorR900.java#L56) · [修法与验收](star_storage.md) |
| RS1 | 最新见证无效后找不到较早合法教师 | [W07/A21](batches/W07.md#a21) | 原 SQL 实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/r952/EvolutionTeachersCP12.java#L39) · [修法与验收](star_research.md) |
| RS2 | 两个权重快照被视为不同融合机制 | [W07/A20](batches/W07.md#a20) | 原 SQL 实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/r952/EvolutionTeachersCP12.java#L43) · [修法与验收](star_research.md) |
| RS3 | 迟到结算使父子比较长期停在临时结论 | [W09/A26](batches/W09.md#a26) | 原 SQL 实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ImprovementStoreR31.java#L229) · [修法与验收](star_research.md) |
| RS4 | 慢读时每个训练切片可能重读全窗 | [W06/A17](batches/W06.md#a17) | 源码条件 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentProductionCP12.java#L243) · [修法与验收](star_research.md) |
| CH1 | 两个真实策略在 R14 合为一条链 | [W08/A24](batches/W08.md#a24) | 原组件实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchProvenanceGraphR30R1.java#L62) · [修法与验收](star_charts.md) |
| CH2 | 旧图头等待原因被归到当前版本 | [W08/A23](batches/W08.md#a23) | 原查询及源码 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ReportObjectIndexR30.java#L129) · [修法与验收](star_charts.md) |
| CH3 | 4097 个目录条目阻断交互导出 | [W01/A02](batches/W01.md#a02) | 原组件实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/DirectoryCursorR31.java#L20) · [修法与验收](star_charts.md) |
| CH4 | 失败任务可推进 R27 比较基线 | [W01/A03](batches/W01.md#a03) | 原函数及顺序 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/ReportExportServiceCP4.java#L531) · [修法与验收](star_charts.md) |
| CH5 | R03 有 100 个标签却无任何关系边 | [W08/A24](batches/W08.md#a24) | 原几何及源码 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/ResearchObservatoryR30R1.java#L29) · [修法与验收](star_charts.md) |
| QA1 | 报告验收只对数量会误收错项 | [W01/A02](batches/W01.md#a02) | 读回器实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/tools/r342/report_ui_driver.py#L248) · [修法与验收](star_release.md) |
| QA2 | 空偏好记录能通过心跳采样 | [W04/A13](batches/W04.md#a13) | 签发采样段实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/34a22825b42d84c842495313d0a7985f1c6f70f1/.github/vivo-295-regression.py#L95) · [修法与验收](star_release.md) |
| QA3 | 发布未等待同包跨批验收 | [W01/A01](batches/W01.md#a01) | 签发图核证 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/34a22825b42d84c842495313d0a7985f1c6f70f1/.github/workflows/field-296.yml#L149) · [修法与验收](star_release.md) |
| QA4 | 多来源提案误归矩阵贡献 | [W08/A23](batches/W08.md#a23) | 原 SQL 实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/strategyv2/MatrixRegistryStoreR30.java#L56) · [修法与验收](star_release.md) |
| LP1 | 旧深度特征可能用到未来或重复开奖 | [W05/A15](batches/W05.md#a15) | 原 Java 实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/DeepFeatureEngine.java#L52) · [修法与验收](LEGACY_ROUTES.md) |
| UI1 | 连续开奖会让历史翻页重复或错位 | [W08/A25](batches/W08.md#a25) | 原 SQL 实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/HistoryActivity.java#L79) · [修法与验收](LEGACY_ROUTES.md) |
| REF1 | 一次反射请求可执行两次副作用 | [W04/A12](batches/W04.md#a12) | 原 helper JVM 实测 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java#L15388) · [修法与验收](star_reflection.md) |
| REF2 | 旧学习桥尝试的五个签名全部不匹配 | [W06/A17](batches/W06.md#a17) | 签名核对 | [源码](https://github.com/gtt46461-star/starcore-public-build/blob/3d1743718be7905fd700856f6a336e26afe9f7c9/app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java#L15309) · [修法与验收](star_reflection.md) |

## 问题如何交给施工

1. W01 先修报告与签收，恢复/清理须能与正在进行的交互导出共存，R27 只能与上一份正式成功报告比较。本批发布使用同一 APK 的必需验证结果。按原本批边界记录已有 296 后台失败，保留真正通过的 SAF 保存与 23 项跨批用例。
2. W02 按落盘顺序处理重建候选、旧备份删除、物理占用和归档意图；W03 在权威入库前处理冲突、错包、时钟隔离，在正式冻结截止前补入仍合法的 S0。W04 验结算、幂等、进程恢复及有效心跳。归档、报告与界面不得成为后台出号或结算的新前置条件。
3. W05 在恢复、历史和特征接入处固定数据可见时点；W06 将历史快训物化纳入可续切片，由真实输入触发学习接口；W07 对教师、双亲、机制、结构和证据逐项去重。留存初训、滚动开发、冻结挑战及相应淘汰与失败原因。各批只签本批已有输入对应的原件。
4. W08 的 18 张研究图逐张核“原始输入→样本和可复算量→可见图元→真实取用→新策略/消融/淘汰回执”。R03、R14 和多源矩阵在本版另有反例。图表若确无机会/无数据，须定位到第一个缺失的输入或消费者。W09 用开奖前已分别冻结的父子/基线，在独立机会内做成对比较，迟到结算回到固定窗口复评；有证、部署有效且本期合规则由既有唯一门裁决并记录真实结算。
5. W10 在同一 APK 上走普通入口，再核后台、连续导出、升级数据库和故障恢复。先发前批、再以其发布身份取得下一批基线；跨批合同只回读已提交产物。详见 [原批次和输入依赖](CONSTRUCTION_ORDER.md)、[旧施工实情](BATCH_AUDIT.md) 和 [本次复算](VERIFICATION_10.md)。

## 仍待工程或现场证明

294 现场原件对最后 30 期没有给出有效的本域赛前覆盖；报告保有 5,000 期历史、32 条研究运行、538 条研究测量、28 条图缓存，但本域 18 张图当版产出为 0；17 张只找到旧帧引用。策略提案和研究消费各 0 条，R27 策略和父子血缘表也各 0 条。这将问题定位在“有研究记录”到“形成并实际使用新资产”之间；各图的首个缺失输入须独立定位。296 的独立构建/回归收据不能证明手机现场这些问题已消失。历史训练记录、宿主训练计算、逐期滚动、研究处方转为实际子代、独立前瞻和真实结算分别核对。工程门接受真实且可归因的空状态；能力签收须有正常入口的正例。每个修改写明首次失败点与前后原件，保留上版有用功能的成功路径。长期自然样本的稳定性与胜率以预先冻结的独立机会、覆盖率、区间、重复筛选与相对基线实绩判定。父代优于子代时保留父代，证据不足时继续观察。

关于全量源码范围、内外边界与异常原件，详见 [全源清册](SOURCE_COVERAGE.md)、[方法调用与逐文件待证清单](JAVA_INTEGRATION_10.md) 和 [包内历史原件](HISTORICAL_EVIDENCE.md)。源码审计和受控重放无法排除所有未触发故障。
