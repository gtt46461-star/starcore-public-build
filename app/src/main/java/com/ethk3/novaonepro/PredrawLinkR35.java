package com.ethk3.novaonepro;

/**
 * Move first-use class verification away from the first live minute. Only class literals
 * and member class metadata are resolved. Never run a static initializer, call an owner
 * or cache a result here. A preempted pass just leaves the rest to normal lazy loading.
 */
final class PredrawLinkR35 {
    interface Pressure { boolean busy(); }
    private PredrawLinkR35() {}

    static int prepare() {
        return link(() -> RealtimePressureGateR811.isUnderPressure()
                || CountdownClock.nearLiveOpeningR24());
    }

    static int link(Pressure pressure) {
        int i = 0;
        while (!Thread.currentThread().isInterrupted() && !pressure.busy()) {
            Class<?> owner = owner(i);
            if (owner == null) break;
            resolve(owner);
            i++;
        }
        return i;
    }

    static void resolve(Class<?> owner) {
        owner.getDeclaredClasses();
    }

    // Keep each class behind its own cancellation point. No reflective name lookups.
    private static Class<?> owner(int index) {
        switch (index) {
            case 0: return V51RuntimeOrchestrator.class;
            case 1: return V51PermutationNumberModelEngine.class;
            case 2: return V51PermutationFeatureEngine.class;
            case 3: return PatternStateEngine.class;
            case 4: return NumberBehaviorEngine.class;
            case 5: return SimilarShapeEngine.class;
            case 6: return ShapeMemoryEngine.class;
            case 7: return ShapeStateEngine.class;
            case 8: return ShapeMath.class;
            case 9: return TransitionRelationEngine.class;
            case 10: return AttributionEngine.class;
            case 11: return StarcoreEvidenceKernel.class;
            case 12: return DynamicFreezeRealtimeSnapshotR923.class;
            case 13: return DomainRouterR929.class;
            case 14: return StrategyEvidenceContract.class;
            case 15: return WindowFeatureEngine.class;
            case 16: return BreakRecoveryEngine.class;
            case 17: return V51StatePrototypeEngine.class;
            case 18: return V51ActionRankerEngine.class;
            case 19: return V51TianshuEvidenceBridge.class;
            case 20: return V51TianshuEvidenceBridgeR923.class;
            case 21: return FrozenDriftPolicyR82.class;
            case 22: return PreparedCanonicalStoreR335.class;
            case 23: return PreparedCanonicalCodecR335.class;
            case 24: return DeferredEvidenceSnapshotR36.class;
            case 25: return V51Repository.class;
            case 26: return V51OwnerReceiptR24.class;
            case 27: return CertifiedPredictionR974.class;
            case 28: return SelectionDispatchR24.class;
            case 29: return AnalysisInputEnvelopeR341.class;
            case 30: return V51AutoFetchBridge.class;
            case 31: return DecisionGateEngine.class;
            case 32: return com.ethk3.novaonepro.strategyv2.MainlineAdapterSU1.class;
            case 33: return com.ethk3.novaonepro.strategyv2.MainlineAdapterSU2.class;
            case 34: return com.ethk3.novaonepro.strategyv2.MainlineAdapterR31.class;
            case 35: return UnifiedResearchChoiceR932.class;
            case 36: return RuntimeTraceR36.class;
            case 37: return AnalysisRequestStoreR36.class;
            case 38: return V51StateTrajectoryEngine.class;
            case 39: return EngineEvidenceR35.class;
            case 40: return V51DomainCertificateEngine.class;
            case 41: return V51FalsifierExpert.class;
            case 42: return V51UncertaintyEngine.class;
            case 43: return V51PredictabilityEngine.class;
            case 44: return V51SelectedActionCalibrationEngine.class;
            case 45: return V51SelectiveRiskController.class;
            case 46: return V51CompiledActionContract.class;
            case 47: return V51RuntimeResult.class;
            case 48: return V51RankStabilityEngine.class;
            case 49: return V51EffectiveConsensusEngine.class;
            case 50: return V51ExpertRegretEngine.class;
            case 51: return V51PositionActionBuilder.class;
            case 52: return K3FunnelOrchestrator.class;
            case 53: return V51ActionMetaFeatureEngine.class;
            case 54: return K3ActionSpaceEngine.class;
            case 55: return V51HierarchicalPriorNumberExpert.class;
            case 56: return V51MultiScaleTrendNumberExpert.class;
            case 57: return V51ContextTreeNumberExpert.class;
            case 58: return V51StateDurationNumberExpert.class;
            case 59: return V51MotifNumberExpert.class;
            case 60: return V51RelationGraphNumberExpert.class;
            case 61: return V51TeacherPosteriorNumberExpert.class;
            case 62: return V51OfflineResidualNumberExpert.class;
            case 63: return V51OnlineResidualNumberExpert.class;
            case 64: return V51ExpertGateEngine.class;
            case 65: return V51RawScoreModelEngine.class;
            case 66: return V51SinkhornEngine.class;
            case 67: return NumberSurfaceTensorEngine.class;
            case 68: return V51ObservableStateVectorEngine.class;
            case 69: return V51StateModelArtifact.class;
            case 70: return V51ChangePointEngine.class;
            case 71: return V51LifecycleEngine.class;
            case 72: return TrendStateMachine.class;
            case 73: return CycleRhythmEngine.class;
            case 74: return DistributionDriftEngine.class;
            case 75: return RollingWindowCache.class;
            case 76: return FullInformationFeatureGraphEngine.class;
            case 77: return PointInTimeSnapshotEngine.class;
            case 78: return VisibleHistoryR35.class;
            case 79: return CertifiedResearchMixerR915.class;
            case 80: return AlgorithmProductionGovernorR915.class;
            case 81: return com.ethk3.novaonepro.strategyv2.MainlineFreezeProofR31.class;
            default: return null;
        }
    }
}
