# 96 项检查、44 个指标及其施工归属

修订 9 将读取失败的报告责任与领域牵头卡分别写入[逐项路由](audit/diagnostic_routes.json)，合并故障须继续读子判定。[子项说明](DIAGNOSTIC_ROUTING.md)

每行分别展示真实检查执行、领域结论，或测量与 R31 评价。可检出失败与没有测量是不同状态。检查的原负责文件/方法、与指标和整修卡的多对多关系在 [机器清单](audit/report_coverage.json)。

## 96 项检查

| 检查 | 含义 | 执行 | 领域结果 | 本轮主要复核卡 |
|---|---|---|---|---|
| RSEC-001 | 【R975故障定位：先看阻断，再看原始表】 | EXECUTED | OBSERVED | A03,A11,A12,A17,A18,A19,A21,A22,A23,A24,A26,A27,A28,A29 |
| RSEC-002 | 【逐文件、方法、直接调用索引：编译字节码静态索引，不是真机覆盖率】 | EXECUTED | N/A | A30,A03,A12,A18,A21,A24 |
| RSEC-003 | 【R967同一语句快照：研究登记、训练、校准与队列】 | EXECUTED | READ_OK | A17,A12,A16,A18,A20,A21,A22,A26,A27,A28,A29 |
| RSEC-004 | 【R974逐段执行收据：只读、各查询独立时点、不是整库事务快照】 | EXECUTED | OBSERVED | A03,A12,A14,A15,A16,A17,A18,A19,A20,A21,A26,A27,A28,A29 |
| RSEC-005 | 【R970历史算法原始档案与新种子去向】 | EXECUTED | OBSERVED | A16,A01,A05,A13,A18,A30,A31 |
| RSEC-006 | 【手机储存与5000期清理】 | EXECUTED | OBSERVED | A04,A05 |
| RSEC-007 | 【原子世界资产工具与神经学习】 | EXECUTED | OBSERVED | A22,A12,A16,A19,A20,A21,A23,A24,A26,A27,A29 |
| RSEC-009 | 【0.当前总判定】 | EXECUTED | DEPLOYMENT_PROOF_INSUFFICIENT_RESEARCH_TRAINING_REPORTED_SEPARATELY | A03,A01,A30,A31 |
| RSEC-010 | 【0A.R923全软件情况统一总览（先看这里）】 | EXECUTED | OBSERVED | A02 |
| RSEC-011 | 【分时读取的详细视图；不作为上方统一漏斗分母】 | EXECUTED | OBSERVED | A02 |
| RSEC-012 | 【挑战者、证书与主链实际应用｜统一账本】 | EXECUTED | OBSERVED | A28,A11,A12,A26,A27,A29 |
| RSEC-013 | 【GENESIS_NEW创生资产榜】 | EXECUTED | OBSERVED | A20,A12,A16,A18,A21,A26,A27,A28,A29 |
| RSEC-014 | 【活跃算法家族Future OOS榜】 | EXECUTED | OBSERVED | A26,A12,A16,A18,A20,A21,A22,A27,A28,A29 |
| RSEC-015 | 【算法证据归档榜（淘汰不删除）】 | EXECUTED | OBSERVED | A16,A20,A21,A22 |
| RSEC-016 | 【240项底层因子/原子完整登记】 | EXECUTED | OBSERVED | A22,A03,A10,A30 |
| RSEC-017 | 【失败驱动的新原子提案】 | EXECUTED | OBSERVED | A20,A16,A21,A22 |
| RSEC-018 | 【0B.5.4.1新增检查与运行证据】 | READ_ERROR | READ_ERROR | A02 |
| RSEC-019 | 【E05-A.模型准确率卡】 | EXECUTED | ENGINEERING_IMPLEMENTED_REAL_DATA_AND_FUTURE_EVIDENCE_PENDING | A27,A26,A28,A29 |
| RSEC-020 | 【E05-B.策略效果卡】 | EXECUTED | ENGINEERING_IMPLEMENTED_REAL_DATA_AND_FUTURE_EVIDENCE_PENDING | A27,A08,A09,A10,A26,A28,A29 |
| RSEC-021 | 【E05-C.期级链路卡】 | EXECUTED | ENGINEERING_IMPLEMENTED_REAL_DATA_AND_FUTURE_EVIDENCE_PENDING | A30,A05,A08,A09,A10,A11,A12,A15,A26,A27,A28 |
| RSEC-022 | 【E05-D.资源效率卡】 | EXECUTED | ENGINEERING_IMPLEMENTED_REAL_DATA_AND_FUTURE_EVIDENCE_PENDING | A06,A03,A10,A30 |
| RSEC-023 | 【旧算法观察桥接（独立历史口径）】 | EXECUTED | OBSERVED | A29,A11,A12,A26,A27,A28 |
| RSEC-024 | 【0D.真实训练与逐期执行证据：fullblood】 | EXECUTED | OBSERVED | A19,A16,A20,A21,A22 |
| RSEC-025 | 【0D.真实训练与逐期执行证据：capability_trace】 | EXECUTED | OBSERVED | A19,A01,A30,A31 |
| RSEC-026 | 【0C.R940界面卡顿与闪退取证】 | EXECUTED | OBSERVED | A13,A03,A19,A21,A22,A23,A24,A25,A29 |
| RSEC-027 | 【1.身份与不可变红线】 | EXECUTED | N/A | A01,A30,A31 |
| RSEC-028 | 【2.B01–B15工程状态】 | EXECUTED | N/A | A01,A30,A31 |
| RSEC-029 | 【3.唯一运行状态机】 | EXECUTED | N/A | A08,A07,A11,A12 |
| RSEC-030 | 【4.R3.6硬门】 | READ_ERROR | READ_ERROR | A02,A05,A08,A09,A10,A11,A12,A15 |
| RSEC-031 | 【5.实际开奖分母预测覆盖与最近10期业务闭环】 | EXECUTED | OBSERVED | A10,A05,A07,A08,A09,A11,A12,A15 |
| RSEC-032 | 【6.进程/Service/业务心跳】 | EXECUTED | OBSERVED | A13,A06,A12,A15,A18 |
| RSEC-033 | 【7.R3.6运行健康账本】 | EXECUTED | NO_MEASURED_DATA | A13,A03,A06,A07,A11,A17 |
| RSEC-034 | 【8.严格OOS/Wilson/ECE/Brier/Coverage】 | EXECUTED | DEPLOYMENT_PROOF_INSUFFICIENT_RESEARCH_TRAINING_REPORTED_SEPARATELY | A26,A27,A28,A29 |
| RSEC-035 | 【9.模型有效性与根因优先级】 | EXECUTED | DEPLOYMENT_PROOF_INSUFFICIENT_RESEARCH_TRAINING_REPORTED_SEPARATELY | A27,A11,A12,A26,A28 |
| RSEC-036 | 【10.唯一Owner】 | EXECUTED | N/A | A28,A03,A06,A08,A10,A12,A13,A15,A18 |
| RSEC-037 | 【11.1200正式动作与实时/延后写分离】 | EXECUTED | DEPLOYMENT_PROOF_INSUFFICIENT_RESEARCH_TRAINING_REPORTED_SEPARATELY | A28,A01,A26,A27,A31 |
| RSEC-038 | 【12.精确结算与OOS标签】 | EXECUTED | OBSERVED | A11,A12 |
| RSEC-039 | 【13.REAL与SHADOW分账】 | EXECUTED | DEPLOYMENT_PROOF_INSUFFICIENT_RESEARCH_TRAINING_REPORTED_SEPARATELY | A11,A12,A26,A27,A28,A29 |
| RSEC-040 | 【14.真实出手机会漏斗（15%仅观察目标）】 | EXECUTED | OBSERVED | A28,A08,A09,A10,A26,A27 |
| RSEC-041 | 【15.后台恢复】 | EXECUTED | OBSERVED | A13,A03,A08,A10 |
| RSEC-042 | 【16.物理设备验证矩阵】 | EXECUTED | N/A | A30,A03,A05,A08,A10,A13 |
| RSEC-043 | 【17.历史链只读隔离】 | EXECUTED | OBSERVED | A05,A01,A30,A31 |
| RSEC-044 | 【18A.B14–B15原始取证附录】 | EXECUTED | N/A | A03,A10,A30 |
| RSEC-048 | 【第1章 数据与期号】 | EXECUTED | PASS | A07,A05,A08,A09,A10,A15 |
| RSEC-052 | 【第2章 Service与业务运行】 | EXECUTED | FAIL | A13,A06,A12,A15,A18 |
| RSEC-053 | 【第3章 账本与首写冻结】 | EXECUTED | RETEST_REQUIRED | A10,A11,A12,A26,A27,A28 |
| RSEC-054 | 【第4章 100号码概率面】 | EXECUTED | NOT_PROVEN | A22,A12,A19,A21,A23,A24,A26 |
| RSEC-055 | 【第5章 跨位置结构】 | EXECUTED | RETEST_REQUIRED | A22,A12,A19,A21,A23,A24,A26 |
| RSEC-056 | 【第6章 固定K3漏斗】 | EXECUTED | RETEST_REQUIRED | A28,A12,A19,A21,A22,A23,A24,A26 |
| RSEC-057 | 【第7章 1200正式动作空间】 | EXECUTED | RETEST_REQUIRED | A28,A12,A15,A17,A18,A19,A26,A27 |
| RSEC-058 | 【第8章 动作Ranker】 | EXECUTED | NOT_PROVEN | A28,A12,A19,A21,A22,A23,A24,A26 |
| RSEC-059 | 【第9章 选择后校准与严格OOS】 | EXECUTED | WAIT_CALIBRATION_INPUT | A26,A11,A12,A27,A28 |
| RSEC-060 | 【第10章 频率与REAL硬门】 | EXECUTED | NOT_PROVEN | A28,A11,A12,A26,A27 |
| RSEC-061 | 【第11章 失败树与反证】 | EXECUTED | WARN | A03,A12,A18,A21,A24 |
| RSEC-062 | 【B14动态故障诊断】 | EXECUTED | ENGINEERING_DIAGNOSIS_ACTIVE_REAL_REMAINS_GATED | A03,A12,A18,A21,A24 |
| RSEC-063 | 【确认事实/假设分离】 | EXECUTED | ENGINEERING_DIAGNOSIS_ACTIVE_REAL_REMAINS_GATED | A03,A12,A18,A21,A24 |
| RSEC-064 | 【因果故障图】 | EXECUTED | ENGINEERING_DIAGNOSIS_ACTIVE_REAL_REMAINS_GATED | A03,A12,A18,A21,A24 |
| RSEC-065 | 【修复优先级】 | EXECUTED | ENGINEERING_DIAGNOSIS_ACTIVE_REAL_REMAINS_GATED | A03,A12,A18,A21,A24 |
| RSEC-066 | 【K3失败九类拆解】 | EXECUTED | BLOCKED_UPSTREAM | A29,A26,A27,A28 |
| RSEC-067 | 【第12章 消融与冲突】 | EXECUTED | OBSERVED | A21,A22,A27,A29 |
| RSEC-068 | 【策略贡献/冲突/冗余/消融】 | EXECUTED | NO_MEASURED_ABLATION | A21,A22,A27,A29 |
| RSEC-069 | 【公式/算法/概率审计】 | EXECUTED | WATCH | A29,A16,A20,A21,A22 |
| RSEC-070 | 【第13章 代码Owner完整性】 | EXECUTED | FAIL | A03,A01,A30,A31 |
| RSEC-071 | 【代码Owner与完整性审计】 | EXECUTED | HARD_BLOCK | A03,A01,A30,A31 |
| RSEC-072 | 【第14章 Challenger施工与验证】 | EXECUTED | OBSERVED | A27,A11,A12,A14,A16,A26,A28 |
| RSEC-073 | 【改进Challenger计划】 | EXECUTED | REAL_LOCKED_SHADOW_ONLY | A27,A11,A12,A14,A16,A26,A28 |
| RSEC-074 | 【第15章 Finding完整施工账本】 | EXECUTED | FAIL | A03,A06,A12,A15,A18,A21,A24 |
| RSEC-075 | 【第16章 根因依赖DAG】 | EXECUTED | PASS | A03,A12,A18,A21,A24 |
| RSEC-076 | 【第17章 身份、玩法与REAL不可变红线】 | EXECUTED | PASS | A01,A30,A31 |
| RSEC-077 | 【第18章 诊断编排确定性与完整性校验】 | EXECUTED | PASS | A03,A12,A18,A21,A24 |
| RSEC-078 | 【第19章 R811结算、证据、SHADOW与Research统一真值】 | EXECUTED | FAIL | A11,A01,A05,A13,A18,A30,A31 |
| RSEC-079 | 【自主策略发现/深度学习/动态进化】 | EXECUTED | OBSERVED | A20,A16,A21,A22,A27,A29 |
| RSEC-301 | 【真实性边界】 | EXECUTED | N/A | A03,A12,A18,A21,A24 |
| RSEC-302 | 【报告哈希与完整结束标志】 | EXECUTED | N/A | A02,A03,A10,A30 |
| RSEC-303 | 【END_OF_LIVE_DIAGNOSTIC_REPORT】 | EXECUTED | N/A | A02,A03,A10,A30 |
| RSEC-304 | 【18B.R922运行闭环/影子结算/Research/REAL硬门唯一真值】 | EXECUTED | N/A | A03,A10,A30 |
| RSEC-305 | 【R923运行闭环唯一真值】 | READ_ERROR | READ_ERROR | A02,A12,A07,A08,A11 |
| RSEC-306 | 【R923严格Future OOS统计】 | READ_ERROR | READ_ERROR | A02,A26,A07,A08,A11,A12,A27,A28,A29 |
| RSEC-307 | 【R923深度学习・动态迭代・算法创造唯一真值】 | READ_ERROR | READ_ERROR | A02,A22,A12,A16,A17,A18,A19,A20,A21,A23,A24,A26,A27,A28,A29 |
| RSEC-308 | 【证书化主链贡献】 | EXECUTED | OBSERVED | A28,A11,A12,A16,A18,A20,A21,A26,A27,A29 |
| RSEC-309 | 【R923逐期预测主链贡献审计】 | READ_ERROR | READ_ERROR | A02,A28,A12,A19,A26,A27,A29 |
| RSEC-310 | 【R923真实出手统计与硬门唯一真值】 | READ_ERROR | READ_ERROR | A02,A28,A11,A12,A26,A27,A29 |
| RSEC-311 | 【R922为什么中/不中/不出手真值】 | EXECUTED | N/A | A03,A10,A30 |
| RSEC-312 | 【为什么中】 | READ_ERROR | READ_ERROR | A02,A29,A05,A07,A08,A09,A10,A11,A12,A15 |
| RSEC-313 | 【为什么不中】 | READ_ERROR | READ_ERROR | A02,A29,A05,A07,A08,A09,A10,A11,A12,A15 |
| RSEC-314 | 【为什么不出手】 | READ_ERROR | READ_ERROR | A02,A28,A11,A12,A26,A27 |
| RSEC-315 | 【逐期结算统计】 | READ_ERROR | READ_ERROR | A02,A11,A07,A08,A12 |
| RSEC-316 | 【18C.创造候选接入预测主链审计】 | EXECUTED | OBSERVED | A28,A01,A26,A27,A31 |
| RSEC-317 | 【18C2.算法数量、归档原因、晋升淘汰与完整清单】 | EXECUTED | OBSERVED | A20,A16,A21,A22 |
| RSEC-318 | 【18.报告完整性】 | EXECUTED | N/A | A02,A03,A10,A30 |
| RSEC-319 | 【19.完整报告SHA256】 | EXECUTED | N/A | A02,A03,A10,A30 |
| RSEC-320 | 【END_OF_COMPLETE_REPORT】 | EXECUTED | N/A | A02,A03,A10,A30 |
| RSEC-321 | 【20.全部创造算法与研究方法，含归档】 | EXECUTED | OBSERVED | A20,A16,A21,A22 |
| RSEC-322 | 【全部创造算法中文清单｜全状态｜无数量截断】 | EXECUTED | OBSERVED | A20,A16,A21,A22 |
| RSEC-323 | 【全部研究方法｜含归档｜无数量截断】 | EXECUTED | OBSERVED | A20,A16,A21,A22 |
| RSEC-324 | 【21.全部资产、晋升、淘汰证据原始表】 | EXECUTED | N/A | A03,A10,A30 |

## 44 个指标

| ID | 定义 | 测量状态 | R31 评价 | 观测值 | 样本数 | 主责卡 |
|---|---|---|---|---:|---:|---|
| M01 | 源码与安装身份 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A01](batches/W01.md#a01) |
| M02 | 功能保全覆盖 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A30](batches/W10.md#a30) |
| M03 | 准时预测持久化 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A08](batches/W03.md#a08) |
| M04 | 抓到后正式结算 | FAIL | FAIL | 45758.0 | 1 | [A11](batches/W04.md#a11) |
| M05 | 赛前有效覆盖 | UNKNOWN_DURABLE_OBSERVATION_MISSING | UNKNOWN_SOURCE_MISSING | 未知 | 2 | [A10](batches/W03.md#a10) |
| M06 | 唯一正式结算 | RECORDED_UNVALIDATED | INSUFFICIENT_ZERO_SAMPLES | 0 | 0 | [A11](batches/W04.md#a11) |
| M07 | 实时写事务 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A06](batches/W02.md#a06) |
| M08 | 分库隔离 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A05](batches/W02.md#a05) |
| M09 | 迁移一致性 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A05](batches/W02.md#a05) |
| M10 | 每期训练投递 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A12](batches/W04.md#a12) |
| M11 | 训练完成新鲜度 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A19](batches/W06.md#a19) |
| M12 | 任务活性 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A18](batches/W06.md#a18) |
| M13 | 前后台连续性 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A13](batches/W04.md#a13) |
| M14 | 进程稳定性 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A13](batches/W04.md#a13) |
| M15 | 热库与总磁盘 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A04](batches/W02.md#a04) |
| M16 | 报告取消 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A02](batches/W01.md#a02) |
| M17 | 报告完整性 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A02](batches/W01.md#a02) |
| M18 | PIT泄漏反证 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A09](batches/W03.md#a09) |
| M19 | 训练分割污染 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A19](batches/W06.md#a19) |
| M20 | 全状态续训恢复 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A14](batches/W05.md#a14) |
| M21 | 策略完整合同 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A20](batches/W07.md#a20) |
| M22 | 结构与行为去重 | RECORDED_UNVALIDATED | INSUFFICIENT_ZERO_SAMPLES | 0 | 0 | [A20](batches/W07.md#a20) |
| M23 | 族专家覆盖 | BLOCKED | MEASURED_REQUIRES_VALIDATION | 81 | 82 | [A22](batches/W07.md#a22) |
| M24 | 模型实际消费 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A22](batches/W07.md#a22) |
| M25 | 矩阵接线 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A23](batches/W08.md#a23) |
| M26 | 校准时间隔离 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A26](batches/W09.md#a26) |
| M27 | 资格预算连续 | RECORDED_UNVALIDATED | INSUFFICIENT_ZERO_SAMPLES | 0 | 0 | [A27](batches/W09.md#a27) |
| M28 | 主链闭环 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A28](batches/W09.md#a28) |
| M29 | 确认队列连续 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A27](batches/W09.md#a27) |
| M30 | 主链选择器身份 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A28](batches/W09.md#a28) |
| M31 | 诊断可追溯 | RECORDED_UNVALIDATED | MEASURED_REQUIRES_VALIDATION | 1.0 | 16 | [A03](batches/W01.md#a03) |
| M32 | 报告口径一致 | UNKNOWN_SOURCE_MISSING | UNKNOWN_SOURCE_MISSING | 未知 | 0 | [A03](batches/W01.md#a03) |
| M33 | 图表回归 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A25](batches/W08.md#a25) |
| M34 | 签名覆盖安装 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A31](batches/W10.md#a31) |
| M35 | 失效模型撤销 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A28](batches/W09.md#a28) |
| M36 | 同池对照 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A29](batches/W09.md#a29) |
| Q01 | 自然ACT命中 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A27](batches/W09.md#a27) |
| Q02 | 真实频率 | NOT_DEPLOYED | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A28](batches/W09.md#a28) |
| Q03 | 真实统计优势 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A27](batches/W09.md#a27) |
| Q04 | 跨块稳定 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A27](batches/W09.md#a27) |
| Q05 | 校准与BSS | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A26](batches/W09.md#a26) |
| Q06 | 进化提升 | INSUFFICIENT | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A21](batches/W07.md#a21) |
| Q07 | 有效资产产量 | RECORDED_UNVALIDATED | NOT_PROVEN_NOT_NATURAL_ROLE | 0 | 0 | [A20](batches/W07.md#a20) |
| Q08 | 空信号与优势检出力 | UNKNOWN_STALE_SYNTHETIC_SOURCE | UNKNOWN_SOURCE_MISSING | 未知 | 未知 | [A29](batches/W09.md#a29) |

## 报告自身的 16 条诊断规则

| 规则 | 现场 | 报告判断 | 主责卡 |
|---|---|---|---|
| WRITER_HARD | DETECTED | 写锁窗口存在硬超限；按窗口的 operation 定位实际写者 | [A06](batches/W02.md#a06) |
| TASK_STALLED | UNKNOWN | UNKNOWN：缺少可判定的同快照证据 | [A18](batches/W06.md#a18) |
| RECEIPT_STATE | CLEAR_IN_CAPTURED_SCOPE | 本次采集范围未记录该问题；不外推为自然质量或真机通过 | [A12](batches/W04.md#a12) |
| QUAL_CONFLICT | CLEAR_IN_CAPTURED_SCOPE | 本次采集范围未记录该问题；不外推为自然质量或真机通过 | [A27](batches/W09.md#a27) |
| UNSAFE_DECISION | CLEAR_IN_CAPTURED_SCOPE | 本次采集范围未记录该问题；不外推为自然质量或真机通过 | [A28](batches/W09.md#a28) |
| PIT_REJECTIONS | CLEAR_IN_CAPTURED_SCOPE | 本次采集范围未记录该问题；不外推为自然质量或真机通过 | [A09](batches/W03.md#a09) |
| CONFIRM_EVIDENCE | INSUFFICIENT | 独立确认没有已完成且已验证的数据包；已有数据包也不代表自然优势 | [A27](batches/W09.md#a27) |
| MODEL_STATE | RECORDED_UNVALIDATED | 已有来源记录，尚不能据行数判定有效；当前 NN checkpoint 不足以证明可恢复全状态训练 | [A14](batches/W05.md#a14) |
| MODEL_CONSUMER | INSUFFICIENT | 模型消费尚无可追溯调用；调用行存在仍需匹配实际冻结 | [A22](batches/W07.md#a22) |
| CALIBRATION | INSUFFICIENT | 校准存在性不证明满足 Q05；缺样本时不得报告有效校准 | [A26](batches/W09.md#a26) |
| NATIVE_MATRIX | INSUFFICIENT | 原生矩阵缺少已存快照；有快照也不能称有效资产 | [A23](batches/W08.md#a23) |
| SU2_MATRIX | INSUFFICIENT | SU2矩阵/教师对象缺少已存快照；checkpoint序列不得当作日历期号 | [A23](batches/W08.md#a23) |
| ABI_CONTINUITY | INSUFFICIENT | ABI连续性缺少回执；已有行必须逐项核验结果，不能仅数行判通过 | [A16](batches/W05.md#a16) |
| ABLATION | INSUFFICIENT | 消融没有已存同源对照；有行也不能代替父子同一期配对区间 | [A21](batches/W07.md#a21) |
| NATURAL_SAMPLE | INSUFFICIENT | 独立未来期数只能说明已存样本，不能宣称自然命中达标 | [A27](batches/W09.md#a27) |
| SNAPSHOT_CAPTURE | CLEAR_IN_CAPTURED_SCOPE | 本次采集范围未记录该问题；不外推为自然质量或真机通过 | [A02](batches/W01.md#a02) |

## 现场指出的 8 个能力方向

| 能力 | 最新状态 | 必须打通的交付 | 主责卡 |
|---|---|---|---|
| TRAINING_FAMILY_EXECUTION | EXISTING_CAPABILITY_BLOCKED | 沿原candidate和owner/fence查训练输入；缺绑定补接口，数值ABI不匹配保全旧父代并生成独立子代。 | [A17](batches/W06.md#a17) |
| TEN_POSITION_TRAINING_SURFACE | EXISTING_CAPABILITY_DECLARED_RUNTIME_UNVERIFIED | 按publicationId采集样本、梯度、optimizer、模型哈希、发布与消费；归档失败独立隔离。 | [A22](batches/W07.md#a22) |
| RESEARCH_ACTION_CONSUMPTION | EXISTING_CAPABILITY_DECLARED_RUNTIME_UNVERIFIED | 由frame/run查实际consumer，缺消费边先接线；不得以建议或图形代替执行。 | [A24](batches/W08.md#a24) |
| INDEPENDENT_QUALIFICATION | EXISTING_CAPABILITY_DECLARED_RUNTIME_UNVERIFIED | 独立未来为0时沿冻结/开奖/资格缺口原键定位；工程连通不提升自然资格。 | [A27](batches/W09.md#a27) |
| DECISION_SETTLEMENT | EXISTING_CAPABILITY_DECLARED_RUNTIME_UNVERIFIED | 按同decisionId/目标期追冻结、trades和结算；错过赛前保留原因，不补造冻结。 | [A11](batches/W04.md#a11) |
| TABLE_SOURCE_AUDIT | EXISTING_CAPABILITY_DECLARED_RUNTIME_UNVERIFIED | 空首页分别核真空集、来源缺失、过滤和分页；完整分母不从展示条数推算。 | [A25](batches/W08.md#a25) |
| PERSISTED_FAULT_TRACE | EXISTING_CAPABILITY_DECLARED_RUNTIME_UNVERIFIED | 从同水位event_id/owner/fence取得真正输入与独立复演；共享owner只作定位。 | [A06](batches/W02.md#a06) |
| CAPABILITY_NEED_DISCOVERY | EXISTING_CAPABILITY_DECLARED_RUNTIME_UNVERIFIED | 所有约定owner均可核且入口全缺才提新增；部分缺失补绑定；读取失败保持未知。 | [A30](batches/W10.md#a30) |
