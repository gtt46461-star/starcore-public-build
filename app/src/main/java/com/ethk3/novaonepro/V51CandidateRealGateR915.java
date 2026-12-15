package com.ethk3.novaonepro;

/** R974 qualified-model gate. Historical raw-score thresholds are diagnostic constants only.
 * A quality certificate and exact immutable prediction proof are required; no raw-score fallback
 * may create REAL. DecisionGateEngine and the canonical DbStore transaction remain the owners.
 */
public final class V51CandidateRealGateR915 {
    public static final String VERSION = "R974_CERTIFIED_EXACT_ONLY_V1";
    public static final double MIN_RAW_ACTION_P = 0.320d;
    public static final double MIN_THIRD_MARGIN = 0.005d;
    public static final double MIN_ACTION_STABILITY = 0.480d;
    public static final double MAX_ENTROPY = 0.920d;
    public static final double MIN_ASSIGNMENT_SUPPORT = 0.450d;
    public static final double MAX_FALSIFIER = 0.750d;
    public static final double MIN_RANK_RETENTION = 0.500d;
    public static final double MIN_THIRD_ROBUSTNESS = 0.500d;
    public static final double MIN_MARGIN_ROBUSTNESS = 0.250d;

    public static final class Evaluation {
        public final boolean eligible;
        public final String code, detail, checksum;

        Evaluation(boolean eligible, String code, String detail) {
            this.eligible = eligible;
            this.code = safe(code);
            this.detail = safe(detail);
            this.checksum = V51ChecksumEngine.sha256(
                    VERSION + '|' + (eligible ? '1' : '0') + '|' + this.code + '|' + this.detail);
        }
    }

    private V51CandidateRealGateR915() {}

    public static Evaluation evaluate(
            DbStore store,
            V51Models.SelectedActionEnvelope selected,
            V51RankStabilityEngine.Result stability) {
        return fail("NO_QUALIFIED_MODEL_PROOF", "RAW_SCORE_OR_OLD_ENGINEERING_CANDIDATE_IS_NOT_INDEPENDENT_QUALITY_EVIDENCE");
    }

    public static Evaluation evaluate(DbStore store, V51CompiledActionContract compiled) {
        if (compiled == null) return fail("INPUT", "COMPILED_NULL");
        if (compiled.policy == null
                || compiled.policy.lane != V51Enums.Lane.CONTROLLED_PROBE
                || !compiled.policy.realEligible)
            return fail("POLICY", "CONTROLLED_PROBE_REAL_ELIGIBLE_REQUIRED");
        if(store==null)return fail("INPUT","ORIGINAL_STORE_REQUIRED");
        if (!compiled.completeR24()||compiled.selected.lane!=V51Enums.Lane.CONTROLLED_PROBE)
            return fail("COMPILED_HASH", "COMPILED_CHAIN_INCOMPLETE");
        if(compiled.certifiedPrediction!=null)return CertifiedPredictionR974.evaluate(store,compiled.selected,compiled.certifiedPrediction);
        return evaluate(store, compiled.selected, compiled.stability);
    }

    public static boolean verifyAuthorized(
            DbStore store,
            V51CompiledActionContract compiled,
            V51Models.AuthorizedDecision authorized) {
        return authorizationRefusalR24(store,compiled,authorized)==null;
    }

    /** The same single recheck returns a reason to the orchestrator. A new
     * evaluation after a failed read could observe different live state.
     * Never propagate the candidate payload, proof bytes or a user token. */
    static String authorizationRefusalR24(DbStore store,V51CompiledActionContract compiled,
                                           V51Models.AuthorizedDecision authorized){
        if(store==null)return "ORIGINAL_STORE_REQUIRED";
        String denied=envelopeRefusalR24(compiled,authorized);
        if(denied!=null)return denied;
        Evaluation result=evaluate(store,compiled);
        if(result.eligible)return null;
        return result.code!=null&&result.code.matches("[A-Z][A-Z_0-9]{0,95}")?
                result.code:"LIVE_AUTHORITY_REJECTED";
    }

    /** For the immutable envelope inside a transaction. This cannot grant authority.
     * The only writer also verifies the live issuer, choice and consent in beforeInsert. */
    static boolean verifyAuthorizedEnvelopeR24(V51CompiledActionContract compiled,V51Models.AuthorizedDecision authorized){
        return envelopeRefusalR24(compiled,authorized)==null;
    }

    /** Preserve the original short circuit order. Return only a bounded code.
     * The live authority read and the original transaction checks still follow. */
    static String envelopeRefusalR24(V51CompiledActionContract compiled,V51Models.AuthorizedDecision authorized){
        if(authorized==null||compiled==null)return "MISSING_AUTHORIZED_CONTRACT";
        if(!compiled.completeR24())return "INCOMPLETE_AUTHORIZED_CONTRACT";
        if(authorized.action!=V51Enums.DecisionAction.BET||authorized.rejectCode!=V51Enums.RejectCode.NONE)
            return "NOT_AUTHORIZED_BET";
        if(authorized.selected!=compiled.selected)return "SELECTION_REBOUND";
        if(!compiled.policy.realEligible)return "POLICY_INELIGIBLE";
        if(compiled.policy.lane!=V51Enums.Lane.CONTROLLED_PROBE
                ||compiled.selected.lane!=V51Enums.Lane.CONTROLLED_PROBE)return "WRONG_CONTROLLED_LANE";
        if(!releaseBoundary())return "RELEASE_AUTHORITY_REQUIRED";
        if(compiled.certifiedPrediction==null)return "MISSING_CERTIFIED_PREDICTION";
        if(!compiled.certifiedPrediction.matchesOriginal(compiled.selected))return "PREDICTION_BINDING";
        String deadline=compiled.certifiedPrediction.deadlineRefusalR24();
        if(deadline!=null)return deadline;
        return V51AuthorizationCore.verify(authorized,compiled)?null:"AUTHORIZATION_SIGNATURE";
    }

    public static boolean releaseBoundary() {
        // The isolated runtime can execute the ordinary shadow cycle. Matching its
        // own build identity can never confer the release package's authority.
        return "com.starcore.research.r13".equals(ReleaseIdentityR817.APPLICATION_ID)
                && ReleaseIdentityR817.APPLICATION_ID.equals(BuildConfig.APPLICATION_ID)
                && V51BuildManifest.CANDIDATE_REAL_AUTH_ENABLED
                && !V51BuildManifest.SHADOW_ONLY
                && !V51BuildManifest.REAL_BET_HARD_DISABLED
                && !V51BuildManifest.MODEL_PROVEN
                && !V51BuildManifest.REALTIME_PROVEN
                && !AppConfig.R815_SHADOW_ONLY
                && !AppConfig.R815_REAL_BET_HARD_DISABLED
                && !AppConfig.R815_MODEL_PROVEN
                && V51BuildManifest.mayAuthorizeRealBet();
    }

    private static Evaluation fail(String code, String detail) {
        return new Evaluation(false, code, detail);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
