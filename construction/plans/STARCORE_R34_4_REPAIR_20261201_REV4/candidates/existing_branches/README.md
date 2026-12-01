# B02–B09 最小候选源码切片

所有切片取明确 commit 的 parent→commit **单文件diff**，没有整工程分支merge。原始before/after为Git blob SHA-1，patch/目标当前文件另附SHA-256。测试diff与生产片分开；测试分支后续fixture修正尚须纳入，不声称已编译。

生产片29个；测试参考片15个。`application_checked=true`仅表示已对0913044单文件临时副本实际执行git apply --check；结果看passed。顺序检查仅是scratch上下文模拟，不是批次施工/运行通过。共享源码与主计划仓库未改。

B07来源DevelopmentProductionCP12 helper片归B06先行整合。B04 cache片的源parent含B05 pin改动，所导出仅cache自身diff；B04施工必须确认不引用未来B05方法。B09只导出FrozenCandidateAdapter自己的方法diff，未夹带该分支祖先B06代码。

## 生产片检查结果

| 所属批次 | 切片 | 问题卡 | 独立0913044检查 | 顺序上下文检查 |
|---|---|---|---|---|
| B02 | `B02/01_B02_REPORT_ReportExportServiceCP4.candidate.patch` | R344-009,R344-013 | PASS | PASS |
| B02 | `B02/02_B02_SEAL_ReportAttachmentClosureCP12.candidate.patch` | R344-013 | PASS | PASS |
| B02 | `B02/02_B02_SEAL_StartupStageJournalR341.candidate.patch` | R344-013 | PASS | PASS |
| B02 | `B02/03_B02_DRAIN_DatabaseCoordinator.candidate.patch` | R344-011,R344-012 | PASS | PASS |
| B02 | `B02/03_B02_DRAIN_RuntimeFaultOriginalStoreR335.candidate.patch` | R344-011,R344-012 | PASS | PASS |
| B02 | `B02/03_B02_DRAIN_WriterHoldFaultsR31.candidate.patch` | R344-011,R344-012 | PASS | PASS |
| B02 | `B02/04_B02_REUSE_ReportExportServiceCP4.candidate.patch` | R344-009 | NEEDS_ADAPTATION | PASS |
| B02 | `B02/04_B02_REUSE_ReportJobJournalCP12.candidate.patch` | R344-009 | PASS | PASS |
| B02 | `B02/05_B02_SIDECAR_ReportExportServiceCP4.candidate.patch` | R344-009 | NEEDS_ADAPTATION | PASS |
| B02 | `B02/06_B02_CUSTODY_ReportExportServiceCP4.candidate.patch` | R344-009 | PASS | PASS |
| B02 | `B02/06_B02_CUSTODY_ReportPublicationCP12.candidate.patch` | R344-009 | PASS | PASS |
| B03 | `B03/07_B03_FAIR_DatabaseCoordinator.candidate.patch` | R344-014,R344-015,R344-016 | PASS | PASS |
| B03 | `B03/07_B03_FAIR_WriteBudgetR341.candidate.patch` | R344-014,R344-015,R344-016 | PASS | PASS |
| B03 | `B03/07_B03_FAIR_ResearchWriteQueueR27.candidate.patch` | R344-014,R344-015,R344-016 | PASS | PASS |
| B03 | `B03/07_B03_FAIR_RuntimeR27.candidate.patch` | R344-014,R344-015,R344-016 | PASS | PASS |
| B04 | `B04/08_B04_SETTLE_SettlementCoordinatorR815.candidate.patch` | R344-023 | PASS | PASS |
| B04 | `B04/08_B04_SETTLE_SettlementRecoverySupervisorR906.candidate.patch` | R344-023 | PASS | PASS |
| B04 | `B04/08_B04_SETTLE_SettlementTaskStoreR36.candidate.patch` | R344-023 | PASS | PASS |
| B04 | `B04/09_B04_CACHE_LiveShadowsR27.candidate.patch` | R344-024 | PASS | PASS |
| B04 | `B04/09_B04_CACHE_RuntimeR27.candidate.patch` | R344-024 | PASS | PASS |
| B05 | `B05/10_B05_PIN_ResearchInputPinR30R1.candidate.patch` | R344-026,R344-027 | PASS | PASS |
| B05 | `B05/10_B05_PIN_RuntimeR27.candidate.patch` | R344-026,R344-027 | NEEDS_ADAPTATION | PASS |
| B06 | `B06/11_B06_RUNWAY_DevelopmentProductionCP12.candidate.patch` | R344-031 | PASS | PASS |
| B06 | `B06/12_B07_ROLLING_HELPER_DevelopmentProductionCP12.candidate.patch` | R344-031 | NEEDS_ADAPTATION | PASS |
| B07 | `B07/13_B07_REGISTRY_EvolutionControllerR952.candidate.patch` | R344-032 | PASS | PASS |
| B07 | `B07/14_B07_ROLLING_RollingLearnerR343.candidate.patch` | R344-034 | PASS | PASS |
| B08 | `B08/15_B08_R18_ResearchProvenanceGraphR30R1.candidate.patch` | R344-040 | PASS | PASS |
| B08 | `B08/16_B08_R11_ResearchObservatoryR30R1.candidate.patch` | R344-042 | PASS | PASS |
| B09 | `B09/17_B09_RAWCAL_FrozenCandidateAdapterR958.candidate.patch` | R344-043 | PASS | PASS |

## 必须继续的工作

每个逻辑修改的相关生产文件要作为本批接口单元编译/回归；单文件apply成功不代表缺依赖不存在。冲突片禁止force/整文件覆盖，应按manifest里的source commit、before/after blob和目标hash逐方法适配，保护前批成熟代码。工程分支上的测试用隔离fixture，不能加入自然ledger或宣称真实胜率。

R344-010/017/018/019/020/021/022/025/028/029/033/035/036/037/038/039/041/044等仍有具体新增实现或独立证据责任；这些切片不是36卡、更不是全部旧46卡的完成证明。详细代码动作与正反验收见B02_B09_CODE_INTEGRATION。
