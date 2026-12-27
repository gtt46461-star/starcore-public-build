package com.ethk3.novaonepro;

import java.util.List;

/** Sole R3.6 compute/commit orchestrator. Runtime duration never selects a model branch. */
public final class V51RuntimeOrchestrator {
    public static final String B13_SOLE_RUNTIME_ORCHESTRATOR = "V51RuntimeOrchestrator";
    public static final String V57_PRODUCTION_RUNTIME_OWNER = "V51RuntimeOrchestrator";
    public static final String V57_PRODUCTION_CHAIN =
            "FROZEN_PIT->FEATURES->EVIDENCE->NUMBER_100->ACTION_1200->RANK1->DECISION_GATE->ATOMIC_CANONICAL";

    public OutcomeR36 runR36(
            DbStore store,
            V51RuntimeInputR36 input,
            AnalysisSingleFlightR36.Request request,
            AnalysisSingleFlightR36.Lease lease) {
        return runR36(store, input, request, lease, null);
    }

    OutcomeR36 runR36(
            DbStore store,
            V51RuntimeInputR36 input,
            AnalysisSingleFlightR36.Request request,
            AnalysisSingleFlightR36.Lease lease, PredrawWakeLeaseR81 predrawWakeR81) {
        if (store == null
                || input == null
                || request == null
                || lease == null
                || !request.valid()
                || !request.targetIssue.equals(input.targetIssue)
                || !request.baseIssue.equals(input.baseIssue)
                || !request.historyHash.equals(input.historyHash)
                || !lease.targetIssue.equals(request.targetIssue)
                || !lease.request.requestHash.equals(request.requestHash))
            throw new IllegalArgumentException("R36_ORCHESTRATOR_INPUT_INVALID");
        RuntimeTraceR36 trace =
                new RuntimeTraceR36(request.attemptId(), request.targetIssue, request.requestAt);
        RuntimeTraceR36.Mark root = trace.begin("R36_COMPUTE");
        long computeStarted = TimeSourceR811.monoNowMs();
        final long runtimeEnteredMonoR927 = TimeSourceR811.monoNowMs();
        final long runtimeEnteredR925 = System.currentTimeMillis();
        AnalysisRequestStoreR36 requests = new AnalysisRequestStoreR36(store);
        try (RecipeBudgetScopeCP12 recipeScope=RecipeBudgetScopeCP12.open()) {
            // An exact already-committed fact is resolved before any new bundle/lease/deadline check.
            PreparedCanonicalStoreR335.Prepared preparedR335=PreparedCanonicalStoreR335.load(store,request);
            if(preparedR335!=null) {
                DeferredEvidenceSnapshotR36.Header oldHeader=DeferredEvidenceSnapshotR36.decode(preparedR335.snapshot).header();
                V51Repository.CanonicalCommitResult confirmed=readCommittedR335(store,request,preparedR335.result,oldHeader,preparedR335.snapshotHash);
                if(confirmed!=null)return finishPreparedR335(store,request,lease,predrawWakeR81,preparedR335.result,confirmed,trace,root);
                preparedR335.requireReusable(request);
            }
            if(!R36AnalysisHistoryPolicyR364.LIVE.allows(input.history.size()))
                throw new IllegalStateException("R35_BOUND_HISTORY_INAPPLICABLE|depth="+input.history.size());
            try(ModelBundleRuntimeR932.Scope modelScope=openBundleTracedCP3(store,request,trace)) {
            AnalysisInputEnvelopeR341 original=requests.readBoundInput(request);
            if(original==null||original.seal==null||!original.input.historyHash.equals(input.historyHash))
                throw new IllegalStateException("R35_RUNTIME_UNSEALED");
            original.seal.current(ModelBundleRuntimeR932.current(),TimeSourceR811.wallNowMs());
            checkpoint(requests, lease, "RUNTIME_ENTER");
            if(preparedR335!=null) return resumePreparedR335(store,input,request,lease,predrawWakeR81,preparedR335,trace,root);

            V51Models.DrawFrame[] history = original.input.frozenFramesR36();
            if (history.length < R36AnalysisHistoryPolicyR364.MIN_LIVE_HISTORY) throw new IllegalStateException("V51_HISTORY_LT_24");
            if (!request.baseIssue.equals(history[history.length - 1].issue))
                throw new IllegalStateException("R36_HISTORY_MAX_MISMATCH");
            V51Models.PredictionContext context =
                    new V51Models.PredictionContext(
                            request.baseIssue,
                            request.targetIssue,
                            request.baseIssue,
                            input.historyHash,
                            V51BuildManifest.COHORT_ID,
                            ModelBundleRuntimeR932.current().hash,
                            request.requestAt,
                            history.length);

            RuntimeTraceR36.Mark mark = trace.begin("FEATURES_SUB");
            V51PermutationFeatureEngine featureEngine = new V51PermutationFeatureEngine();
            V51Models.PermutationFeatureSnapshot features = featureEngine.build(context, history);
            if(!features.checksum.equals(original.seal.feature))throw new IllegalStateException("R35_RUNTIME_FEATURE_DIFFERENCE");
            recipeScope.bindLiveR35(store.readable(),request,original);
            V51Models.PermutationFeatureSnapshot previous =
                    previousFeatures(featureEngine, history, context.createdAt);
            RollingWindowCache.SnapshotSet windows =
                    RollingWindowCache.shared().getOrBuild(history);
            RollingWindowCache.Validation rollingValidation = windows.validate();
            if (!rollingValidation.ok)
                throw new IllegalStateException(
                        "B04_ROLLING_WINDOW_INVALID:" + rollingValidation.detail);
            FullInformationFeatureGraphEngine.FrozenFeatureGraph graph =
                    FullInformationFeatureGraphEngine.shared()
                            .build(
                                    context,
                                    history,
                                    features.globalFeatures,
                                    features.numberFeatures,
                                    windows);
            if (!graph.valid() || !graph.featureHash.equals(graph.replayHash()))
                throw new IllegalStateException("B04_FEATURE_GRAPH_INVALID");
            String featureContractHash =
                    V51ChecksumEngine.sha256(
                            features.checksum + '|' + graph.featureHash + '|' + windows.checksum);
            trace.end(mark, true, RuntimeMemoryGuardR811.snapshot("FEATURES_DONE").canonical());
            checkpoint(requests, lease, "FEATURES_DONE");

            mark = trace.begin("STATE_SUB");
            V51StateTrajectoryEngine.TrajectoryBundle stateBundle =
                    new V51StateTrajectoryEngine().buildAudited(features, previous);
            if (!stateBundle.valid)
                throw new IllegalStateException(
                        "B05_STATE_TRAJECTORY_INVALID:" + stateBundle.detail);
            V51Models.StateTrajectorySnapshot[] states = stateBundle.states;
            EngineEvidenceR35 evidence=new EngineEvidenceR35(history,states,stateBundle.checksum,featureContractHash);
            evidence.commit(store,request,lease.ownerId);
            featureContractHash=evidence.contract;
            trace.end(
                    mark,
                    true,
                    RuntimeMemoryGuardR811.snapshot("STATE_EVIDENCE_DONE").canonical());
            checkpoint(requests, lease, "STATE_EVIDENCE_DONE");

            mark = trace.begin("NUMBER_MODEL");
            V51PermutationNumberModelEngine.Result numberModel =
                    new V51PermutationNumberModelEngine().predict(
                            features, states, history, lease.token);
            if (numberModel.matrix == null || numberModel.matrix.probability.length != 10)
                throw new IllegalStateException("V51_NUMBER_MATRIX_INVALID");
            trace.end(
                    mark,
                    true,
                    RuntimeMemoryGuardR811.snapshot("NUMBER_MODEL_DONE").canonical());
            checkpoint(requests, lease, "NUMBER_MODEL_DONE");

            mark = trace.begin("ACTION_BUILD_FUNNEL_META_RANK");
            ActionStage actionStage;
            try {
                actionStage = buildRankedActionStage(
                            store, requests,
                            context.targetIssue,
                            features,
                            states,
                            numberModel,
                            request.requestAt,
                            lease, trace);
            } catch (RuntimeException | Error failure) {
                trace.end(mark, false, failure.toString());
                throw failure;
            }
            V51EffectiveConsensusEngine.Consensus[] consensus = actionStage.consensus;
            K3FunnelOrchestrator.Audit funnel = actionStage.funnel;
            V51Models.PositionAction[] actions = actionStage.actions;
            V51Models.PositionAction rankOne = actionStage.rankOne;
            V51RankStabilityEngine.Result stability = actionStage.stability;
            trace.end(
                    mark,
                    true,
                    RuntimeMemoryGuardR811.snapshot("ACTION_1200_DONE").canonical());
            checkpoint(requests, lease, "ACTION_1200_DONE");

            mark = trace.begin("SELECTION_POLICY");
            V51Models.StateTrajectorySnapshot state = states[rankOne.position - 1];
            V51Models.DomainCertificate domain =
                    new V51DomainCertificateEngine().certify(store, state, input.history, context.baseIssue);
            /* Deterministic active call: no elapsed-time skip branch. */
            V51TianshuEvidenceBridge.Result tianshu =
                    new V51TianshuEvidenceBridgeR923()
                            .evaluate(
                                    store,
                                    input.history,
                                    context,
                                    rankOne,
                                    state,
                                    numberModel.matrix.probability[rankOne.position - 1]);
            double bridgeCounter = Math.max(tianshu.risk, 1.0d - tianshu.confidence);
            double falsifier =
                    new V51FalsifierExpert()
                            .score(
                                    state,
                                    1.0d - consensus[rankOne.position - 1].effective,
                                    1.0d - stability.retention,
                                    1.0d - stability.thirdRobustness,
                                    bridgeCounter,
                                    tianshu.hardRisk == 1
                                            ? 1.0d
                                            : Math.max(0.0d, 0.50d - tianshu.support));
            V51UncertaintyEngine.Breakdown uncertainty =
                    new V51UncertaintyEngine()
                            .evaluate(
                                    numberModel.matrix.probability[rankOne.position - 1],
                                    consensus[rankOne.position - 1],
                                    state,
                                    domain,
                                    numberModel.matrix);
            V51Models.PredictabilityEvidence predictability =
                    new V51PredictabilityEngine()
                            .evaluate(
                                    rankOne,
                                    consensus[rankOne.position - 1],
                                    state,
                                    stability,
                                    V51PredictabilityEngine.expertReliability(numberModel.experts,"LAGGED_RELATION_TENSOR",rankOne.position),
                                    V51PredictabilityEngine.expertReliability(numberModel.experts,"MULTILENGTH_MATRIX_PROFILE",rankOne.position),
                                    V51PredictabilityEngine.expertReliability(numberModel.experts,"TEACHER_POSTERIOR",rankOne.position),
                                    falsifier,
                                    SelectionEvidenceContractR929.actualPolicy(actionStage.governanceLane,actionStage.governanceCandidate,actionStage.governanceWeight,actionStage.governanceApplied));
            V51SelectedActionCalibrationEngine.CalibrationResult calibration =
                    new V51SelectedActionCalibrationEngine()
                            .calibrateDetailed(
                                    rankOne,
                                    consensus[rankOne.position - 1],
                                    state,
                                    domain,
                                    uncertainty,
                                    falsifier,
                                    predictability.probability,
                                    SelectionEvidenceContractR929.actualPolicy(actionStage.governanceLane,actionStage.governanceCandidate,actionStage.governanceWeight,actionStage.governanceApplied));
            double selectedHitP = actionStage.certifiedPrediction==null?calibration.selectedHitP:
                    actionStage.certifiedPrediction.selectedHitP;
            String selectedPolicyHash=actionStage.certifiedPrediction==null?calibration.selectionPolicyHash:
                    actionStage.certifiedPrediction.selectionHash;
            String contractHash =
                    V51ChecksumEngine.sha256(
                            context.targetIssue
                                    + '|'
                                    + rankOne.checksum
                                    + '|'
                                    + selectedHitP
                                    + '|'
                                    + calibration.status.name()
                                    + '|'
                                    + predictability.checksum
                                    + '|'
                                    + domain.checksum
                                    + '|'
                                    + ModelBundleRuntimeR932.current().hash);
            V51Models.SelectedActionEnvelope selected =
                    new V51Models.SelectedActionEnvelope(
                            context,
                            rankOne,
                            selectedHitP,
                            predictability,
                            domain,
                            V51Enums.Lane.SHADOW,
                            uncertainty.total,
                            falsifier,
                            contractHash,selectedPolicyHash);
            V51SelectiveRiskController.Result policy =
                    new V51SelectiveRiskController()
                            .decide(selected, consensus[rankOne.position - 1], stability);
            checkpoint(requests, lease, "ACTION_POLICY_EVALUATED");
            V51CandidateRealGateR915.Evaluation candidateEvaluation;
            // R947: Selection Policy is latency critical. Preserve the exact fail-closed decision
            // semantics, but defer transient rollback cleanup writes until after canonical commit.
            if (V51ArtifactRollbackEngine.effectiveForcedShadowR947(store)) {
                candidateEvaluation =
                        new V51CandidateRealGateR915.Evaluation(
                                false,
                                "ARTIFACT_ROLLBACK_FORCED_SHADOW",
                                "TRANSIENT_ROLLBACK_OR_REVOCATION_ACTIVE");
                policy =
                        new V51SelectiveRiskController.Result(
                                V51Enums.Lane.SHADOW, V51Enums.RejectCode.MODEL_NOT_PROVEN, null);
            } else {
                candidateEvaluation =
                        actionStage.certifiedPrediction==null?V51CandidateRealGateR915.evaluate(store, selected, stability):
                                CertifiedPredictionR974.evaluate(store,selected,actionStage.certifiedPrediction);
                if (candidateEvaluation.eligible
                        && (!actionStage.governanceApplied
                                || actionStage.controlledInfluenceEligible))
                    policy =
                            new V51SelectiveRiskController.Result(
                                    V51Enums.Lane.CONTROLLED_PROBE,
                                    V51Enums.RejectCode.NONE,
                                    null,
                                    true,
                                    candidateEvaluation.code + '|' + candidateEvaluation.checksum);
                // The governed-shadow diagnostic is persisted post-canonical with the rest of
                // the non-authoritative telemetry; it must never acquire the write lock here.
            }
            selected =
                    new V51Models.SelectedActionEnvelope(
                            context,
                            rankOne,
                            selectedHitP,
                            predictability,
                            domain,
                            policy.lane,
                            uncertainty.total,
                            falsifier,
                            contractHash,selectedPolicyHash);
            trace.end(
                    mark,
                    true,
                    RuntimeMemoryGuardR811.snapshot("SELECTION_DONE").canonical());
            lease.token.enterFinalization();
            checkpoint(requests, lease, "SELECTION_DONE");

            mark = trace.begin("DECISION_GATE");
            V51CompiledActionContract compiled =
                    new V51CompiledActionContract(
                            selected,
                            policy,
                            stability,
                            featureContractHash,
                            stateHash(states),
                            expertHash(numberModel.experts),
                            numberModel.matrix.checksum,
                            actionHash(actions),actionStage.certifiedPrediction);
            checkpoint(requests, lease, "ACTION_CONTRACT_COMPILED");
            V51Models.AuthorizedDecision authorized =
                    new DecisionGateEngine().decideV51B12(store, compiled);
            if (authorized == null)
                throw new IllegalStateException("R915_AUTHORIZATION_NULL");
            if (authorized.action == V51Enums.DecisionAction.BET) {
                checkpoint(requests, lease, "ACTION_GATE_DECIDED");
                String refusal = V51CandidateRealGateR915.authorizationRefusalR24(store, compiled, authorized);
                if (refusal != null)
                    throw new IllegalStateException("R915_CONTROLLED_BET_CONTRACT_INVALID",
                            new IllegalStateException("R24_RECHECK_" + refusal));
            }
            trace.end(
                    mark,
                    true,
                    RuntimeMemoryGuardR811.snapshot("DECISION_GATE_DONE").canonical());
            checkpoint(requests, lease, "BEFORE_CANONICAL_COMMIT");
            String status =
                    authorized.action.name()
                            + '|'
                            + authorized.rejectCode.name()
                            + '|'
                            + V51BuildManifest.releaseState()
                            + "|R903_MAINLINE="
                            + actionStage.governanceStatus;
            long computeMs = Math.max(0L, TimeSourceR811.monoNowMs() - computeStarted);
            ControlledCandidateOpportunityAuditR922.Opportunity opportunityAudit =
                    ControlledCandidateOpportunityAuditR922.from(
                            context.baseIssue,
                            context.targetIssue,
                            selected,
                            stability,
                            candidateEvaluation,
                            authorized,
                            actionStage.governanceLane,
                            actionStage.governanceCandidate,
                            actionStage.governanceStatus,
                            actionStage.governanceWeight,
                            actionStage.governanceApplied,
                            actionStage.controlledInfluenceEligible,
                            request.requestAt);
            ResearchMainlineContributionAuditR922.Contribution contributionAudit =
                    actionStage.contribution(context.targetIssue, request.requestAt);
            String resultChecksum =
                    V51ChecksumEngine.sha256(
                            compiled.checksum
                                    + '|'
                                    + status
                                    + '|'
                                    + opportunityAudit.recordHash
                                    + '|'
                                    + contributionAudit.recordHash);
            V51RuntimeResult result =
                    new V51RuntimeResult(
                            true,
                            context,
                            features,
                            states,
                            numberModel,
                            consensus,
                            funnel,
                            actions,
                            selected,
                            authorized,
                            compiled,
                            status,
                            computeMs,
                            resultChecksum,
                            opportunityAudit,
                            contributionAudit,
                            actionStage.frozenConsumerRecipe);
            PredictionOutputContractR815.requireCanonicalReady(
                    PredictionOutputContractR815.validate(
                            request.targetIssue, result, input.history));
            endComputeR335(trace,root, true, "");
            RuntimeTraceR36.Mark snapshotMark = trace.begin("SNAPSHOT_STREAM");
            DeferredEvidenceSnapshotR36.EncodedSnapshot snapshot =
                    DeferredEvidenceSnapshotR36.encodeRuntimeResult(
                            result, trace, actionStage.actionSpaceHash);
            trace.end(
                    snapshotMark,
                    true,
                    RuntimeMemoryGuardR811.snapshot("SNAPSHOT_STREAM_DONE").canonical());
            // R30-B02-04 boundary: every model/feature/ranking computation and the snapshot encoding above finish
            // before the canonical transaction; its body (V51Repository.commitCanonicalBundleVerifiedR368) only
            // re-checks the target issue and writes the prepared rows plus timeline NEXT_PREPARED/NEXT_FROZEN.
            // Do not call model/feature code inside it (construction/r30/B02_04_TX_AUDIT.md).
            lease.token.checkpoint("BEFORE_PREPARED_RESULT_R34");
            // Publish the complete restart input before entering the sole canonical transaction.
            RuntimeTraceR36.Mark preparedSaveMark = trace.begin("PREPARED_RESULT_SAVE");
            try {
                PreparedCanonicalStoreR335.save(store,request,result,snapshot);
            } catch (java.io.IOException | RuntimeException | Error failure) {
                trace.end(preparedSaveMark,false,failure.getClass().getSimpleName());
                throw failure;
            }
            trace.end(preparedSaveMark,true,"VERIFIED_ORIGINAL_RETRY_INPUT");
            lease.token.beginPhaseR31(AnalysisSingleFlightR36.PhaseR31.COMMIT,1000L);
            checkpoint(requests,lease,"BEFORE_CANONICAL_COMMIT");
            RuntimeTraceR36.Mark commitMark = trace.begin("DB_CANONICAL_WAIT");
            V51Repository.CanonicalCommitResult commit;
            try {
                commit=V51Repository.commitCanonicalBundleR36(store,request,lease.ownerId,result,snapshot,trace);
            } catch(RuntimeException commitFailure) {
                // Resolve an ambiguous transaction immediately using the canonical receipt.
                V51Repository.CanonicalCommitResult confirmed=null;
                try{confirmed=readCommittedR335(store,request,result,snapshot.header,snapshot.sha256);}
                catch(RuntimeException readbackFailure) {
                    commitFailure.addSuppressed(readbackFailure);
                    com.ethk3.novaonepro.strategyv2.FailureDispositionR31.Decision readbackDisposition=
                            com.ethk3.novaonepro.strategyv2.FailureDispositionR31.classify(readbackFailure);
                    if(readbackDisposition.disposition!=com.ethk3.novaonepro.strategyv2.FailureDispositionR31.Disposition.RETRY_LATER
                            &&readbackDisposition.disposition!=com.ethk3.novaonepro.strategyv2.FailureDispositionR31.Disposition.DEPENDENCY)throw commitFailure;
                    // This is UNKNOWN, not confirmed absence. Persist only a retry cache;
                    // the next attempt must still query the sole canonical fact first.
                }
                if(confirmed!=null){trace.end(commitMark,true,"R335_CANONICAL_READBACK");return finishPreparedR335(store,request,lease,predrawWakeR81,result,confirmed,trace,root);}
                throw commitFailure;
            }
            if (commit != null && commit.success) {
                lease.token.markCanonicalCommitted();
                if (predrawWakeR81 != null) predrawWakeR81.canonicalCommitted();
            }
            trace.end(commitMark, true, "CANONICAL_COMMITTED");
            final long durableReturnedAt = System.currentTimeMillis();
            final long durableReturnedMonoR927 = TimeSourceR811.monoNowMs();
            final long requestedMonoR927 = RuntimeObservabilityR925.requestOrigin(request);
            final long requestElapsedR927 = requestedMonoR927 < 0L ? -1L : Math.max(0L, durableReturnedMonoR927-requestedMonoR927);
            final long commitCostR925 = Math.max(0L, (System.nanoTime() - commitMark.nanoStartedAt)/1000000L);
            lease.token.markCanonicalCommitted();
            try {
                final java.util.LinkedHashMap<String,String> telemetry = new java.util.LinkedHashMap<String,String>();
                final String candidateGateStatusR947 =
                        candidateEvaluation.eligible
                                && actionStage.governanceApplied
                                && !actionStage.controlledInfluenceEligible
                                ? "RESEARCH_GOVERNED_ACTION_SHADOW_ONLY"
                                : candidateEvaluation.code;
                telemetry.put("r915_candidate_gate_issue", context.targetIssue);
                telemetry.put("r915_candidate_gate_status", candidateGateStatusR947);
                telemetry.put("r915_candidate_gate_detail", candidateEvaluation.detail);
                telemetry.put("r915_candidate_gate_hash", candidateEvaluation.checksum);
                telemetry.put("r903_mainline_governor_status", actionStage.governanceStatus);
                telemetry.put("r903_mainline_governor_candidate", actionStage.governanceCandidate);
                telemetry.put("r903_mainline_governor_target", request.targetIssue);
                telemetry.put("r903_mainline_governor_applied", actionStage.governanceApplied ? "1" : "0");
                telemetry.put("r923_request_to_durable_return_ms",
                        String.valueOf(requestElapsedR927));
                final String observedTargetR33=request.targetIssue,observedAttemptR33=request.attemptId();
                final long observedRequestWallR33=request.requestAt;
                final int observedActiveR33=AnalysisSingleFlightR36.shared().activeCount(),observedMaximumR33=AnalysisSingleFlightR36.shared().maximumObserved();
                PostCanonicalObservationR33.offer(()->store.coordinatorR36().runAtomicWrite("R923_POST_COMMIT_TELEMETRY",
                        new DatabaseCoordinator.WriteRunnable() {
                            @Override public void run(android.database.sqlite.SQLiteDatabase db) {
                                RuntimeHealthLedgerR36.recordWithinTransaction(db, "R335_CANONICAL_RETURN_BOUND",
                                        observedAttemptR33, observedTargetR33, "OBSERVED", observedRequestWallR33,
                                        durableReturnedAt, 0L, 0, 1, true,
                                        canonicalReturnDetailR335(commit.canonicalHash, durableReturnedAt));
                                DbStore.putStatesR36(db, telemetry);
                                RuntimeObservabilityR925.timing(db, observedTargetR33, observedRequestWallR33, runtimeEnteredR925, durableReturnedAt, computeMs, commitCostR925, observedAttemptR33, requestedMonoR927, runtimeEnteredMonoR927, durableReturnedMonoR927);
                                RuntimeHealthLedgerR36.recordWithinTransaction(db,
                                        RuntimeHealthLedgerR36.DURABLE_RETURN_EVENT_R923,
                                        observedAttemptR33,observedTargetR33,CanonicalAckR35.usable(commit.status)?"SUCCESS":commit.status,
                                        observedRequestWallR33,durableReturnedAt,
                                        requestElapsedR927,
                                        observedActiveR33,observedMaximumR33,true,
                                        requestedMonoR927 < 0L ? "REHYDRATED_ORIGIN_UNAVAILABLE" : "MONOTONIC_REQUEST_TO_TRANSACTION_RETURN|TELEMETRY_IO_EXCLUDED");
                            }
                        }));
            } catch (Throwable ignoredGovernanceTelemetry) {
                // The canonical commit is already durable; telemetry cannot invalidate it.
            }
            try {
                PostCanonicalObservationR33.offer(()->V51ArtifactRollbackEngine.reconcileTransientRollbackR915(store));
            } catch (Throwable ignoredRollbackCleanup) {
                // The read-only hot-path decision already preserved the same fail-closed contract.
                // Cleanup is diagnostic state only after canonical durability.
            }
            // R907 P0 latency rule: after canonical commit, return immediately to the service so
            // Decision broadcast is not held behind Research/diagnostic work. Research capture is
            // scheduled on the dedicated background-serial HandlerThread by AutoFetchService.
            PreparedCanonicalStoreR335.clearAfterCommit(store,request);
            return new OutcomeR36(result.publishedViewCP12(), commit, snapshot.sha256, trace);
            }
        } catch (OutOfMemoryError oom) {
            endComputeR335(trace,root, false, "OOM");
            RuntimeMemoryGuardR811.recoverAfterFailure();
            throw oom;
        } catch (RuntimeException e) {
            endComputeR335(trace,root, false, e.getClass().getSimpleName());
            throw e;
        } catch (Throwable e) {
            endComputeR335(trace,root, false, e.getClass().getSimpleName());
            throw new IllegalStateException("R36_RUNTIME_FAILED", e);
        }
    }

    private static void endComputeR335(RuntimeTraceR36 trace,RuntimeTraceR36.Mark mark,boolean success,String detail) {
        for(RuntimeTraceR36.Span span:trace.spans())if(span.stage.equals(mark.stage)&&span.startedAt==mark.wallStartedAt)return;
        trace.end(mark,success,detail);
    }

    /** Reconcile a previously published fact. Only a missing observation of END can be appended. */
    private static V51Repository.CanonicalCommitResult readCommittedR335(DbStore store,
            AnalysisSingleFlightR36.Request request,V51RuntimeResult result,
            DeferredEvidenceSnapshotR36.Header header,String snapshotHash) {
        CanonicalObservationWriterR36.CanonicalView existing=CanonicalObservationWriterR36.readView(store,request.targetIssue);
        if(existing==null)return null;
        String expected=CanonicalObservationWriterR36.digestR24(request.targetIssue,request.baseIssue,header.historyHash,
                header.actionSpaceHash,snapshotHash,result.selected.action.checksum,result.authorized.authorizationHash,
                result.authorized.action==V51Enums.DecisionAction.BET);
        if(!snapshotHash.equals(existing.snapshotHash)||!header.actionSpaceHash.equals(existing.actionSpaceHash)
                ||!expected.equals(existing.recordHash)||!request.targetIssue.equals(existing.targetIssue)||!request.baseIssue.equals(existing.baseIssue))
            throw new IllegalStateException("R335_PREPARED_CANONICAL_CONFLICT");
        return CanonicalAckR35.confirm(store,request,result,header,snapshotHash,expected,null,0L,0L);
    }
    private static String canonicalReturnDetailR335(String canonicalHash, long observedAt) {
        return "R335_CANONICAL_OBSERVED|canonicalHash=" + canonicalHash + "|observedAt=" + observedAt;
    }
    private static OutcomeR36 finishPreparedR335(DbStore store,AnalysisSingleFlightR36.Request request,
            AnalysisSingleFlightR36.Lease lease,PredrawWakeLeaseR81 wake,V51RuntimeResult result,
            V51Repository.CanonicalCommitResult commit,RuntimeTraceR36 trace,RuntimeTraceR36.Mark root) {
        // This is an upper bound observed after the exact commit or its verified readback.
        final long observedAt = System.currentTimeMillis();
        final String detail = canonicalReturnDetailR335(commit.canonicalHash, observedAt);
        PostCanonicalObservationR33.offer(() -> RuntimeHealthLedgerR36.record(store,
                "R335_CANONICAL_RETURN_BOUND", request.attemptId(), request.targetIssue, "OBSERVED",
                request.requestAt, observedAt, 0L, 0, 1, true, detail));

        lease.token.markCanonicalCommitted();if(wake!=null)wake.canonicalCommitted();
        endComputeR335(trace,root,true,"R335_EXACT_CANONICAL_CONFIRMED");
        PreparedCanonicalStoreR335.clearAfterCommit(store,request);
        return new OutcomeR36(result.publishedViewCP12(),commit,commit.snapshotHash,trace);
    }
    private static OutcomeR36 resumePreparedR335(DbStore store,V51RuntimeInputR36 input,
            AnalysisSingleFlightR36.Request request,AnalysisSingleFlightR36.Lease lease,
            PredrawWakeLeaseR81 wake,PreparedCanonicalStoreR335.Prepared prepared,
            RuntimeTraceR36 trace,RuntimeTraceR36.Mark root)throws java.io.IOException {
        V51RuntimeResult result=prepared.result;prepared.requireReusable(request);
        if(!result.context.artifactBundleHash.equals(ModelBundleRuntimeR932.current().hash))throw new IllegalStateException("R335_PREPARED_BUNDLE_CHANGED");
        PredictionOutputContractR815.requireCanonicalReady(PredictionOutputContractR815.validate(request.targetIssue,result,input.history));
        lease.token.beginPhaseR31(AnalysisSingleFlightR36.PhaseR31.COMMIT,1000L);
        checkpoint(new AnalysisRequestStoreR36(store),lease,"BEFORE_CANONICAL_COMMIT");
        prepared.requireReusable(request);
        // Original owner rechecks certificate/revocation, lease generation, fixed deadline and draw absence.
        V51Repository.CanonicalCommitResult commit=V51Repository.commitCanonicalBundleR36(store,request,lease.ownerId,result,prepared.snapshot,prepared.snapshotHash,trace);
        if(commit==null||!commit.success)throw new IllegalStateException("R335_PREPARED_COMMIT_NOT_CONFIRMED");
        return finishPreparedR335(store,request,lease,wake,result,commit,trace,root);
    }

    private static void checkpoint(
            AnalysisRequestStoreR36 requests, AnalysisSingleFlightR36.Lease lease, String stage) {
        lease.token.checkpoint(stage);
        pulseIfDue(requests, lease, stage);
    }

    private static void pulseIfDue(
            AnalysisRequestStoreR36 requests, AnalysisSingleFlightR36.Lease lease, String stage) {
        long now = System.currentTimeMillis();
        boolean force = "BEFORE_CANONICAL_COMMIT".equals(stage)
                || "PREDRAW_SUBSTEP_CERTIFICATE".equals(stage) || "ACTION_CHOICE_ABORTED".equals(stage);
        if (!lease.token.claimDurablePulse(now, force)) return;
        if (!requests.pulse(lease.request, stage, lease.ownerId, now))
            throw new IllegalStateException("R366_DURABLE_LEASE_FENCE_LOST:" + stage);
    }

    /** Keep n4 as excluded-number diagnostics while the strict rank owner receives exactly K=3. */
    static V51ActionRankerEngine.RankResult rankK3DiagnosticActionsF06(
            V51Models.PositionAction[] source, double[][] meta) {
        K3ActionSpaceEngine.validateOrThrow(source);
        V51Models.PositionAction[] strict = new V51Models.PositionAction[source.length];
        for (int i = 0; i < source.length; i++) {
            V51Models.PositionAction a = source[i];
            strict[i] = new V51Models.PositionAction(a.position, a.n1, a.n2, a.n3, 0,
                    a.rawActionP, a.rankScore, a.rankMargin, a.thirdMargin, a.entropy,
                    a.stability, a.metaFeatures, a.fingerprint, a.rank, a.checksum);
        }
        V51ActionRankerEngine.RankResult ranked = new V51ActionRankerEngine().rankDetailed(strict, meta);
        V51Models.PositionAction[] restored = new V51Models.PositionAction[source.length];
        for (int i = 0; i < restored.length; i++) {
            V51Models.PositionAction a = ranked.ranked[i];
            restored[i] = new V51Models.PositionAction(a.position, a.n1, a.n2, a.n3, source[i].n4,
                    a.rawActionP, a.rankScore, a.rankMargin, a.thirdMargin, a.entropy,
                    a.stability, a.metaFeatures, a.fingerprint, a.rank, a.checksum);
        }
        V51Models.PositionAction one = new V51ActionRankerEngine().rankOne(restored);
        if (one == null) throw new IllegalStateException("F06_K3_RANK_ONE_MISSING");
        return new V51ActionRankerEngine.RankResult(restored, one, ranked.status,
                ranked.artifactProven, ranked.topMargin);
    }

    // The enclosing ACTION span already counts this compute time. These inclusive substeps
    // keep the exact operation and cancellation point without adding to the compute total.
    private static <T> T rankedSubstep(RuntimeTraceR36 trace, AnalysisRequestStoreR36 requests,
            AnalysisSingleFlightR36.Lease lease, String stage, String checkpoint, java.util.function.Supplier<T> operation) {
        // A whole rank or certificate check can outlast a short live grant.
        // Each completed unit may renew only its own still-live SQLite row.
        return rankedSubstep(trace, lease, stage, checkpoint, () -> {
            pulseIfDue(requests, lease, stage);
            T result = operation.get();
            lease.token.checkpoint(checkpoint);
            pulseIfDue(requests, lease, checkpoint);
            return result;
        });
    }

    private static <T> T rankedSubstep(RuntimeTraceR36 trace, AnalysisSingleFlightR36.Lease lease,
            String stage, String checkpoint, java.util.function.Supplier<T> operation) {
        RuntimeTraceR36.Mark mark = trace.begin(stage);
        T value;
        try {
            lease.token.checkpoint(stage);
            value = operation.get();
            lease.token.checkpoint(checkpoint);
        } catch (RuntimeException | Error failure) {
            trace.end(mark, false, failure.toString());
            throw failure;
        }
        trace.end(mark, true, checkpoint);
        return value;
    }

    private static V51RankStabilityEngine.Result rankedStability(RuntimeTraceR36 trace, AnalysisRequestStoreR36 requests,
            AnalysisSingleFlightR36.Lease lease, V51Models.PositionAction rankOne,
            V51Models.PositionAction[] actions, String stage) {
        return rankedSubstep(trace, requests, lease, stage, "ACTION_STABILITY_DONE",
                () -> new V51RankStabilityEngine().evaluate(rankOne, actions));
    }

    private static ActionStage buildRankedActionStage(
            DbStore store, AnalysisRequestStoreR36 requests,
            String targetIssue,
            V51Models.PermutationFeatureSnapshot features,
            V51Models.StateTrajectorySnapshot[] states,
            V51PermutationNumberModelEngine.Result numberModel,
            long frozenAt,
            AnalysisSingleFlightR36.Lease lease, RuntimeTraceR36 trace) {
        V51EffectiveConsensusEngine.Consensus[] consensus =
                new V51EffectiveConsensusEngine()
                        .evaluate(numberModel.experts, states, new V51ExpertRegretEngine());
        checkpoint(requests, lease, "ACTION_CONSENSUS_DONE");
        V51Models.PositionAction[] baseActions =
                new V51PositionActionBuilder().build(numberModel.matrix, states, consensus);
        K3ActionSpaceEngine.validateOrThrow(baseActions);
        checkpoint(requests, lease, "ACTION_1200_ENUM_DONE");
        K3FunnelOrchestrator.Audit funnel =
                new K3FunnelOrchestrator().evaluate(numberModel.matrix, baseActions);
        if (!funnel.neverDeleteFormalAction || funnel.formalActionCount != 1200)
            throw new IllegalStateException("B10_FUNNEL_DELETED_FORMAL_ACTION");
        checkpoint(requests, lease, "ACTION_FUNNEL_DONE");
        double[][] meta = rankedSubstep(trace, requests, lease, "PREDRAW_SUBSTEP_MODEL_INPUT", "ACTION_META_DONE",
                () -> new V51ActionMetaFeatureEngine().build(baseActions, features, states,
                        numberModel.experts, numberModel.gateWeight, consensus));
        V51ActionRankerEngine.RankResult ranked = rankedSubstep(trace, requests, lease, "PREDRAW_SUBSTEP_ORDER_1200",
                "ACTION_RANK_DONE", () -> rankK3DiagnosticActionsF06(baseActions, meta));
        V51Models.PositionAction[] actions = ranked.ranked;
        V51Models.PositionAction rankOne = ranked.rankOne;
        CertifiedPredictionR974.Prepared exact = rankedSubstep(trace, requests, lease, "PREDRAW_SUBSTEP_CERTIFICATE",
                "ACTION_CERTIFICATE_DONE", () -> {
                    // The original certificate and asset readers may consume most of
                    // a short grant. Recheck the live owner on the existing writer,
                    // never open a nested transaction or extend a lapsed lease.
                    boolean frozen = UnifiedResearchChoiceR932.freeze(store,targetIssue,(db,step) -> {
                        long wall = TimeSourceR811.wallNowMs();
                        if (!targetIssue.equals(lease.targetIssue)
                                || !lease.request.eligibleR35(wall,TimeSourceR811.monoNowMs(),1)
                                || !AnalysisRequestStoreR36.renewWithinR35(db,lease.request,step,lease.ownerId,wall))
                            throw new IllegalStateException("R366_DURABLE_LEASE_FENCE_LOST:" + step);
                    });
                    if (!frozen) {
                        // A research failure is optional. Ownership is mandatory
                        // even when the transaction aborted and rolled back.
                        checkpoint(requests, lease, "ACTION_CHOICE_ABORTED");
                        return null;
                    }
                    checkpoint(requests, lease, "ACTION_CHOICE_FROZEN");
                    return CertifiedPredictionR974.prepare(store, features.context, ranked.ranked, lease.request);
                });
        if(exact!=null){
            K3ActionSpaceEngine.FrozenChampion champion=new K3ActionSpaceEngine().freeze(exact.rankOne,exact.actions,frozenAt);
            UnifiedResearchChoiceR932.Evidence ev=exact.evidence;
            return new ActionStage(consensus,funnel,exact.actions,exact.rankOne,
                    rankedStability(trace, requests, lease, exact.rankOne, exact.actions, "PREDRAW_SUBSTEP_STABILITY_CERTIFIED"),
                    champion.actionSpaceHash,
                    true,"R974_EXACT_FROZEN_MODEL|certificate="+ev.certificate,ev.id,true,
                    CertifiedPredictionR974.LANE,"独立证据合格的冻结模型",ev.evidence,1.0,
                    ev.count("FUTURE_N"),ev.metric("HIT_RATE"),ev.metric("WILSON_LOWER"),ev.metric("BRIER"),ev.metric("ECE"),
                    ev.metric("COVERAGE"),ev.count("PAIRED_N"),ev.metric("PAIRED_DELTA"),ev.metric("FWER_ADJUSTED_P"),
                    exact.proof.recipe,exact.proof);
        }
        // Research overlay failure is fail-closed to Research but cannot delete the base 1200
        // Production action space. The downstream governors return zero influence when no choice
        // row exists; final authority remains DecisionGateEngine.
        // The certified new-asset lane is the only GENESIS_NEW consumer. It receives a complete
        // immutable predraw view, evaluates at most Production top-64 with weight capped by the frozen unified certificate. It has no BET writer; final authority remains DecisionGateEngine.
        V51RuntimeResult assetContext = new V51RuntimeResult(
                true,
                features == null ? null : features.context,
                features,
                states,
                numberModel,
                consensus,
                funnel,
                actions,
                null,
                null,
                null,
                "R915_CERTIFIED_ASSET_CONTEXT",
                0L,
                actionHash(actions));
        CertifiedResearchMixerR915.Result assetGovernance =
                CertifiedResearchMixerR915.mix(
                        store,
                        features == null || features.context == null
                                ? "" : features.context.baseIssue,
                        targetIssue,
                        assetContext,
                        actions);
        if (assetGovernance.applied) {
            actions = assetGovernance.actions;
            rankOne = assetGovernance.rankOne;
        }
        // R915 gives a genuinely invented, stateful algorithm one bounded production influence
        // path only after its own chronological Future OOS lifecycle reaches CHALLENGER.  The
        // algorithm still cannot authorize REAL; the final action remains subject to the exact
        // Production candidate gate and DecisionGateEngine.  Formula/DSL Research certificates
        // retain their historical SHADOW-only governor and are consulted only when no qualifying
        // algorithm genome exists.
        AlgorithmProductionGovernorR915.Result algorithmGovernance =
                assetGovernance.applied ? AlgorithmProductionGovernorR915.skippedForAsset(actions) : AlgorithmProductionGovernorR915.govern(
                        store,
                        features == null || features.context == null
                                ? ""
                                : features.context.baseIssue,
                        targetIssue,
                        actions);
        ResearchMainlineGovernorR903.Result governance;
        if (algorithmGovernance.applied) {
            actions = algorithmGovernance.actions;
            rankOne = algorithmGovernance.rankOne;
            governance = ResearchMainlineGovernorR903.Result.fallback(
                    actions, "SKIP_DSL_CERTIFIED_ALGORITHM_PRIORITY");
        } else if (assetGovernance.applied) {
            governance = ResearchMainlineGovernorR903.Result.fallback(
                    actions, "SKIP_DSL_CERTIFIED_NEW_ASSET_PRIORITY");
        } else {
            governance = ResearchMainlineGovernorR903.govern(store, features.context.baseIssue, targetIssue, actions);
            if (governance.applied) {
                actions = governance.actions;
                rankOne = governance.rankOne;
            }
        }
        if (rankOne == null || actions == null || actions.length != 1200)
            throw new IllegalStateException("R36_RANK_CARDINALITY_INVALID");
        K3ActionSpaceEngine.FrozenChampion champion =
                new K3ActionSpaceEngine().freeze(rankOne, actions, frozenAt);
        if (!champion.unchanged(rankOne))
            throw new IllegalStateException("B10_CHAMPION_MUTATED_AFTER_FREEZE");
        V51RankStabilityEngine.Result stability =
                rankedStability(trace, requests, lease, rankOne, actions, "PREDRAW_SUBSTEP_STABILITY_BASE");
        String governanceLane = "PRODUCTION_FALLBACK";
        String governanceCandidate = "";
        String governanceName = "";
        String governanceEvidence = "";
        double governanceWeight = 0.0d;
        int futureN = 0, pairedN = 0;
        double hitRate = -1.0d, wilson = -1.0d, brier = -1.0d, ece = -1.0d;
        double coverage = -1.0d, pairedDelta = -1.0d, fdrQ = -1.0d;
        if (assetGovernance.applied) {
            governanceLane = "GENESIS_NEW_CERTIFIED";
            governanceCandidate = assetGovernance.assetId;
            governanceName = assetGovernance.nameZh;
            governanceEvidence = assetGovernance.evidenceHash;
            governanceWeight = assetGovernance.influenceWeight;
            futureN = assetGovernance.futureN;
            pairedN = assetGovernance.pairedN;
            hitRate = assetGovernance.futureRate;
            wilson = assetGovernance.wilson;
            brier = assetGovernance.brier;
            ece = assetGovernance.ece;
            coverage = assetGovernance.coverage;
            pairedDelta = assetGovernance.pairedDelta;
            fdrQ = assetGovernance.fdrQ;
        } else if (algorithmGovernance.applied) {
            governanceLane = "INVENTED_ALGORITHM_CERTIFIED";
            governanceCandidate = algorithmGovernance.genomeId;
            governanceName = algorithmGovernance.nameZh;
            governanceEvidence = algorithmGovernance.evidenceHash;
            governanceWeight = algorithmGovernance.influenceWeight;
            futureN = algorithmGovernance.futureN;
            pairedN = algorithmGovernance.pairedN;
            hitRate = algorithmGovernance.futureRate;
            wilson = algorithmGovernance.wilson;
            brier = algorithmGovernance.brier;
            ece = algorithmGovernance.ece;
            coverage = algorithmGovernance.coverage;
            pairedDelta = algorithmGovernance.pairedDelta;
            fdrQ = algorithmGovernance.fdrQ;
        } else if (governance.applied) {
            governanceLane = "FORMULA_DSL_ACTIVE_SHADOW";
            governanceCandidate = governance.candidateId;
            governanceWeight = governance.influenceWeight;
            futureN = governance.futureN;
            hitRate = governance.hitRate;
            wilson = governance.wilsonLower;
            brier = governance.brier;
        }
        /* baseActions and meta become unreachable at this method boundary. */
        return new ActionStage(
                consensus,
                funnel,
                actions,
                rankOne,
                stability,
                champion.actionSpaceHash,
                assetGovernance.applied || algorithmGovernance.applied || governance.applied,
                (assetGovernance.applied ? assetGovernance.proof() + "|" : "")
                        + (algorithmGovernance.applied
                                ? algorithmGovernance.proof()
                                : governance.status)+"|choice_reason="+UnifiedResearchChoiceR932.currentChoiceReasonCP12(store,targetIssue),
                governanceCandidate,
                !governance.applied
                        && (assetGovernance.applied
                                || algorithmGovernance.controlledInfluenceEligible()),
                governanceLane,
                governanceName,
                governanceEvidence,
                governanceWeight,
                futureN,
                hitRate,
                wilson,
                brier,
                ece,
                coverage,
                pairedN,
                pairedDelta,
                fdrQ,
                assetGovernance.applied?assetGovernance.frozenRecipe:algorithmGovernance.applied?algorithmGovernance.frozenRecipe:governance.frozenRecipe);
    }

    private static final class ActionStage {
        final V51EffectiveConsensusEngine.Consensus[] consensus;
        final K3FunnelOrchestrator.Audit funnel;
        final V51Models.PositionAction[] actions;
        final V51Models.PositionAction rankOne;
        final V51RankStabilityEngine.Result stability;
        final String actionSpaceHash, frozenConsumerRecipe;
        final CertifiedPredictionR974.Proof certifiedPrediction;
        final boolean governanceApplied;
        final boolean controlledInfluenceEligible;
        final String governanceStatus, governanceCandidate, governanceLane;
        final String governanceName, governanceEvidence;
        final double governanceWeight, hitRate, wilson, brier, ece, coverage;
        final double pairedDelta, fdrQ;
        final int futureN, pairedN;

        ActionStage(
                V51EffectiveConsensusEngine.Consensus[] consensus,
                K3FunnelOrchestrator.Audit funnel,
                V51Models.PositionAction[] actions,
                V51Models.PositionAction rankOne,
                V51RankStabilityEngine.Result stability,
                String actionSpaceHash,
                boolean governanceApplied,
                String governanceStatus,
                String governanceCandidate,
                boolean controlledInfluenceEligible,
                String governanceLane,
                String governanceName,
                String governanceEvidence,
                double governanceWeight,
                int futureN,
                double hitRate,
                double wilson,
                double brier,
                double ece,
                double coverage,
                int pairedN,
                double pairedDelta,
                double fdrQ, String frozenConsumerRecipe) {
            this(consensus,funnel,actions,rankOne,stability,actionSpaceHash,governanceApplied,governanceStatus,
                governanceCandidate,controlledInfluenceEligible,governanceLane,governanceName,governanceEvidence,
                governanceWeight,futureN,hitRate,wilson,brier,ece,coverage,pairedN,pairedDelta,fdrQ,frozenConsumerRecipe,null);
        }
        ActionStage(V51EffectiveConsensusEngine.Consensus[] consensus,K3FunnelOrchestrator.Audit funnel,
                V51Models.PositionAction[] actions,V51Models.PositionAction rankOne,V51RankStabilityEngine.Result stability,
                String actionSpaceHash,boolean governanceApplied,String governanceStatus,String governanceCandidate,
                boolean controlledInfluenceEligible,String governanceLane,String governanceName,String governanceEvidence,
                double governanceWeight,int futureN,double hitRate,double wilson,double brier,double ece,double coverage,
                int pairedN,double pairedDelta,double fdrQ,String frozenConsumerRecipe,CertifiedPredictionR974.Proof proof){
            this.certifiedPrediction=proof;
            this.frozenConsumerRecipe=frozenConsumerRecipe;
            this.consensus = consensus;
            this.funnel = funnel;
            this.actions = actions;
            this.rankOne = rankOne;
            this.stability = stability;
            this.actionSpaceHash = actionSpaceHash;
            this.governanceApplied = governanceApplied;
            this.governanceStatus = governanceStatus == null ? "" : governanceStatus;
            this.governanceCandidate = governanceCandidate == null ? "" : governanceCandidate;
            this.controlledInfluenceEligible = controlledInfluenceEligible;
            this.governanceLane = governanceLane == null ? "PRODUCTION_FALLBACK" : governanceLane;
            this.governanceName = governanceName == null ? "" : governanceName;
            this.governanceEvidence = governanceEvidence == null ? "" : governanceEvidence;
            this.governanceWeight = governanceWeight;
            this.futureN = Math.max(0, futureN);
            this.hitRate = hitRate;
            this.wilson = wilson;
            this.brier = brier;
            this.ece = ece;
            this.coverage = coverage;
            this.pairedN = Math.max(0, pairedN);
            this.pairedDelta = pairedDelta;
            this.fdrQ = fdrQ;
        }

        ResearchMainlineContributionAuditR922.Contribution contribution(
                String targetIssue, long createdAt) {
            return new ResearchMainlineContributionAuditR922.Contribution(
                    targetIssue,
                    governanceLane,
                    governanceCandidate,
                    governanceName,
                    governanceStatus,
                    governanceApplied,
                    governanceWeight,
                    futureN,
                    hitRate,
                    wilson,
                    brier,
                    ece,
                    coverage,
                    pairedN,
                    pairedDelta,
                    fdrQ,
                    governanceEvidence,
                    rankOne == null ? "" : rankOne.checksum,
                    controlledInfluenceEligible,
                    createdAt);
        }
    }

    static V51Models.PermutationFeatureSnapshot previousFeatures(
            V51PermutationFeatureEngine engine, V51Models.DrawFrame[] history, long createdAt) {
        if (history.length <= 12) return null;
        V51Models.DrawFrame[] prior = new V51Models.DrawFrame[history.length - 1];
        System.arraycopy(history, 0, prior, 0, prior.length);
        V51Models.PredictionContext c =
                new V51Models.PredictionContext(
                        prior[prior.length - 1].issue,
                        history[history.length - 1].issue,
                        prior[prior.length - 1].issue,
                        V51PermutationFeatureEngine.historyHash(prior),
                        V51BuildManifest.COHORT_ID,
                        ModelBundleRuntimeR932.current().hash,
                        createdAt,
                        prior.length);
        return engine.build(c, prior);
    }

    private static String stateHash(V51Models.StateTrajectorySnapshot[] x) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < x.length; i++) b.append(x[i].checksum);
        return V51ChecksumEngine.sha256(b.toString());
    }

    private static String expertHash(V51Models.ExpertEvidence[] x) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < x.length; i++) b.append(x[i].checksum);
        return V51ChecksumEngine.sha256(b.toString());
    }

    private static String actionHash(V51Models.PositionAction[] x) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < x.length; i++) b.append(x[i].checksum);
        return V51ChecksumEngine.sha256(b.toString());
    }

    public static final class OutcomeR36 {
        public final V51RuntimeResult runtime;
        public final V51Repository.CanonicalCommitResult commit;
        public final String snapshotHash;
        public final RuntimeTraceR36 trace;

        OutcomeR36(
                V51RuntimeResult r,
                V51Repository.CanonicalCommitResult c,
                String h,
                RuntimeTraceR36 t) {
            runtime = r;
            commit = c;
            snapshotHash = h;
            trace = t;
        }
    }

    private static ModelBundleRuntimeR932.Scope openBundleTracedCP3(
            DbStore store, AnalysisSingleFlightR36.Request request, RuntimeTraceR36 trace) {
        RuntimeTraceR36.Mark mark = trace.begin("MODEL_BUNDLE_OPEN_CP3");
        boolean ok = false;
        try {
            ModelBundleRuntimeR932.Scope scope = ModelBundleRuntimeR932.open(
                    store, request.targetIssue, request.requestAt);
            ok = true;
            return scope;
        } finally {
            trace.end(mark, ok, ok ? "BUNDLE_FROZEN" : "BUNDLE_OPEN_FAILED");
        }
    }
}
