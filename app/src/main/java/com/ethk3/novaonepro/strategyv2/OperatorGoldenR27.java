package com.ethk3.novaonepro.strategyv2;

import java.util.Map;
import java.util.TreeMap;

/** R27-010 per-operator golden tests (docs/08 8.3-4). Each operator/leaf/family/readout/selector is exercised by a
 * fixed tiny program on the golden set; the operator fingerprint is the SHA-256 of its outputs' IEEE-754 bits.
 * The semantic ABI = this map. Code that does not change these computations (UI, report, scheduling) cannot change
 * any entry; intentionally changing one operator changes exactly that entry and the policies that use it. */
public final class OperatorGoldenR27 {
    private OperatorGoldenR27() {}

    public static Map<String, String> fingerprints(FeatureCacheR27 golden) {
        Map<String, String> out = new TreeMap<>(); int tp = 3;
        PolicyAstR27.Node f = PolicyAstR27.leaf("freq", 3, 32), g = PolicyAstR27.leaf("gap", 3);
        for (String kind : PolicyAstR27.LEAVES.keySet()) {
            if(kind.equals("model_surface")){out.put(kind,ModelSurfaceProviderR30.goldenHash());continue;}
            if (kind.equals("family")) { for (int fam : PolicyAstR27.FAMILY_LEAVES) out.put("family:" + fam, hash(PolicyAstR27.leaf("family", fam), golden, tp)); continue; }
            out.put(kind, hash(sample(kind), golden, BoardProgramR24.kind(kind)?BoardProgramR24.DOMAIN:tp));
        }
        for(String name:MatrixProgramR24.OPS)out.put(name,hash(sample(name),golden,tp));
        for(String name:MatrixProgramR24.LAWS)out.put(name,hash(sample(name),golden,tp));
        out.put("c", hash(PolicyAstR27.constant(0.125), golden, tp));
        for (String u : new String[] {"neg", "abs", "log1p", "sqrt", "sigmoid", "tanh", "rank", "zscore", "lagdiff"}) out.put(u, hash(PolicyAstR27.op(u, f), golden, tp));
        for (String b : new String[] {"add", "sub", "mul", "div", "max", "min"}) out.put(b, hash(PolicyAstR27.op(b, f, g), golden, tp));
        out.put("softmax", hash(PolicyAstR27.op("softmax", 2.0, f), golden, tp));
        out.put("ema", hash(PolicyAstR27.op("ema", 0.3, f), golden, tp));
        out.put("mix", hash(PolicyAstR27.op("mix", 0.25, f, g), golden, tp));
        out.put("if", hash(PolicyAstR27.op("if", f, g, f, g), golden, tp));
        for(String arm:new String[]{ActionSetR24.COVER,ActionSetR24.EXCHANGE,ActionSetR24.INNOVATION,ActionSetR24.RESPONSE,ActionSetR24.PARTITION,ActionSetR24.ASSIGN,ActionSetR24.RELATION,ActionSetR24.PAIRED})
            out.put(arm,hash(ActionSetR24.compose(arm,PolicyAstR27.leaf("crosscond",3),PolicyAstR27.leaf("knn",2,5),
                    OrbitFitR24.key(OrbitSpectrumR24.pair(1,2),PermutationWordR24.append(1,3))),golden,tp));
        out.put(RankPartitionR24.OP,hash(RankPartitionR24.make(new PolicyAstR27.Node[]{
                PolicyAstR27.op("zscore",PolicyAstR27.leaf(ReceiptMatrixR24.TRANSITION,1)),
                PolicyAstR27.op("zscore",PolicyAstR27.leaf(ReceiptMatrixR24.ORBIT,2)),
                PolicyAstR27.op("zscore",PolicyAstR27.leaf(ReceiptStreamR24.PATH,4))},
                new double[]{.1,-.2,.3},0L),golden,tp));
        out.put(SlateCreditR24.OP,hash(SlateCreditR24.make(new PolicyAstR27.Node[]{
                PolicyAstR27.op("zscore",PolicyAstR27.leaf(ReceiptMatrixR24.TRANSITION,1)),
                PolicyAstR27.op("zscore",PolicyAstR27.leaf(ReceiptMatrixR24.ORBIT,2)),
                PolicyAstR27.op("zscore",PolicyAstR27.leaf(ReceiptStreamR24.PATH,4))},
                new double[]{.1,-.2,.3},0L),golden,tp));
        out.put(RankTableR24.OP,hash(PolicyAstR27.op(RankTableR24.OP,f,g),golden,tp));
        for(String role:new String[]{TrajectoryTreeR24.OFFSET,TrajectoryTreeR24.ENCOUNTER})
            out.put(role,hash(PolicyAstR27.op(role,PolicyAstR27.leaf("slot_word",3,PermutationWordR24.append(1,3))),golden,tp));
        for(String role:new String[]{DrawAlgebraR24.EVEN,DrawAlgebraR24.ODD})
            out.put(role,hash(PolicyAstR27.op(role,PolicyAstR27.leaf("slot_word",3,PermutationWordR24.append(1,3))),golden,tp));
        out.put(FactorLawR24.TRIPLE,hash(PolicyAstR27.op(FactorLawR24.TRIPLE,
                PolicyAstR27.leaf("crosscond",3),sample("fdecay"),sample("gap")),golden,tp));
        for(String role:new String[]{FactorLawR24.RANK,FactorLawR24.PATH,AllocationPolicyR24.PAIR,AllocationPolicyR24.CYCLE,
                HankelScreenR24.POINT,HankelScreenR24.PATH})
            out.put(role,hash(PolicyAstR27.op(role,PolicyAstR27.leaf("crosscond",3),sample("fdecay")),golden,tp));
        out.put(RankSurfaceR24.TENSOR,hash(PolicyAstR27.op(RankSurfaceR24.TENSOR,
                PolicyAstR27.leaf("crosscond",3),sample("fdecay"),sample("gap")),golden,tp));
        for(String role:new String[]{RankSurfaceR24.JOINT,RankSurfaceR24.AREA})
            out.put(role,hash(PolicyAstR27.op(role,PolicyAstR27.leaf("crosscond",3),sample("fdecay")),golden,tp));
        out.put(ArrivalPathR24.PATH,hash(PolicyAstR27.op(ArrivalPathR24.PATH,PolicyAstR27.leaf("crosscond",3)),golden,tp));
        out.put(ArrivalPathR24.WINDOW,hash(PolicyAstR27.op(ArrivalPathR24.WINDOW,sample("regime")),golden,tp));
        for(String law:new String[]{RankTransportR24.TENSOR,RankTransportR24.WALK})
            out.put(law,hash(new PolicyAstR27.Node(law,new int[]{OrderClockR24.SCORE},0.,PolicyAstR27.leaf("trans2"),g,
                    PolicyAstR27.constant(.3),PolicyAstR27.constant(.02),PolicyAstR27.constant(.01),
                    PolicyAstR27.constant(.45),PolicyAstR27.constant(.2),PolicyAstR27.constant(.01),
                    PolicyAstR27.constant(1./3)),golden,tp));
        for(String arm:new String[]{FlowPolicyR24.TREE,FlowPolicyR24.PROJECTION})
            out.put(arm,hash(PolicyAstR27.op(arm,f,PolicyAstR27.constant(.3),PolicyAstR27.constant(.02),
                    PolicyAstR27.constant(.01),PolicyAstR27.constant(1.),PolicyAstR27.constant(.30)),golden,tp));
        for(String arm:new String[]{RankResponseR24.OP,RankResponseR24.TIME,RankResponseR24.ORDER})
            out.put(arm,hash(PolicyAstR27.op(arm,f,PolicyAstR27.constant(.3),
                    PolicyAstR27.constant(.02),PolicyAstR27.constant(.01)),golden,tp));
        out.put(ClockExchangeR24.NAME,hash(PolicyAstR27.op(ClockExchangeR24.NAME,.27,f,
                PolicyAstR27.constant(.3),PolicyAstR27.constant(.02),PolicyAstR27.constant(.01)),golden,tp));
        out.put(RankDestinationR24.OP,hash(PolicyAstR27.op(RankDestinationR24.OP,f),golden,tp));
        out.put(EpisodeRankR24.GUARDED,hash(PolicyAstR27.op(EpisodeRankR24.GUARDED,f),golden,tp));
        out.put(EpisodeRankR24.OP,hash(PolicyAstR27.op(EpisodeRankR24.OP,f),golden,tp));
        out.put(OpportunityClockR24.OP,hash(PolicyAstR27.op(OpportunityClockR24.OP,f,g),golden,tp));
        out.put(PairedClockR24.OP,hash(PolicyAstR27.op(PairedClockR24.OP,f,g),golden,tp));
        out.put(BoundaryRankR24.OP,hash(PolicyAstR27.op(BoundaryRankR24.OP,f,g),golden,tp));
        out.put(SwitchTreeR24.OP,hash(PolicyAstR27.op(SwitchTreeR24.OP,f,g),golden,tp));
        out.put(BranchUpdateR24.STATE,hash(PolicyAstR27.op(BranchUpdateR24.STATE,
                PolicyAstR27.leaf("receipt_transition",3),PolicyAstR27.constant(1),PolicyAstR27.constant(0),
                PolicyAstR27.constant(0)),golden,tp));
        out.put("adapt",hash(PolicyAstR27.op("adapt",f,PolicyAstR27.constant(1),
                PolicyAstR27.constant(.02),PolicyAstR27.constant(.01)),golden,tp));
        // Readout, selectors and updater through the evaluator on a fixed program.
        for (PolicySpecR27.Rule r : PolicySpecR27.Rule.values()) {
            PolicySpecR27 s = new PolicySpecR27(PolicyAstR27.op("zscore", f), tp, r, r==PolicySpecR27.Rule.CONDITIONAL?RuleProgramR24.golden():null, r==PolicySpecR27.Rule.CONDITIONAL?0:0.02, 0.2, 1.0, false, 0.01, 0.01, null);
            ReplayEvaluatorR27.Trace t = ReplayEvaluatorR27.run(s, golden, golden.data.draws, 1.0, 0, golden.data.size());
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < golden.data.size(); i++) b.append(t.signature(i)).append(',').append(Long.toHexString(Double.doubleToLongBits(t.pHit[i]))).append(';');
            out.put("selector:" + r, StatsR27.sha256(b.toString()));
            if (r == PolicySpecR27.Rule.ALWAYS) { out.put("readout:softmax", StatsR27.sha256(b.toString())); StringBuilder u = new StringBuilder(); for (double x : t.bias) u.append(Long.toHexString(Double.doubleToLongBits(x))); out.put("updater:bias_sgd", StatsR27.sha256(u.toString())); }
        }
        return out;
    }

    static PolicyAstR27.Node sample(String kind) {
        if(BoardBlendR24.OP.equals(kind))return BoardBlendR24.join(
                PolicyAstR27.leaf(BoardProgramR24.TRANSPORT,0,0),
                PolicyAstR27.leaf(BoardSequenceR24.PATH,1,3),true);
        if(BoardPreferenceR24.OP.equals(kind))return PolicyAstR27.leaf(kind,1,3,BoardPreferenceR24.code(0,1,5,3));
        // Both learned split operators require two distinct, calendar-aware
        // paths. Keep the established, untagged probes of every earlier law.
        if(BoardSpectrumR24.kind(kind)||BoardMotionTreeR24.kind(kind))return PolicyAstR27.leaf(kind,
                BoardJourneyR24.TAG|1,BoardJourneyR24.TAG|3);
        if(BoardProgramR24.kind(kind))return PolicyAstR27.leaf(kind,1,3);
        if(MatrixProgramR24.kind(kind))return MatrixProgramR24.sample(kind);
        // Use a legal source distinct from the fingerprint target (3).
        // A missing position used to reach the learner as position zero.
        if(TripleRuleR24.kind(kind))return TripleRuleR24.ast(kind,TripleRuleR24.compose(
                TripleRuleR24.atom(0,0,0,1),TripleRuleR24.atom(3,41,1,3),TripleRuleR24.atom(1,108,0,4)));
        if(LagWordR24.kind(kind))return LagWordR24.ast(kind,LagWordR24.compose(LagWordR24.edge(0,1),LagWordR24.edge(2,0)));
        if(RelationCircuitR24.kind(kind))return RelationCircuitR24.ast(kind,RelationCircuitR24.push(1,3));
        if(OrthogonalPathR24.accepts(kind))return PolicyAstR27.leaf(kind,1,2);
        if(MotionWordR24.kind(kind))return PolicyAstR27.leaf(kind,1,2);
        if(SubsetTransportR24.PAIR.equals(kind))return PolicyAstR27.leaf(kind,5,18);
        if(SubsetTransportR24.TRIPLE.equals(kind))return PolicyAstR27.leaf(kind,37,26);
        if(OrbitSpectrumR24.kind(kind))return PolicyAstR27.leaf(kind,OrbitSpectrumR24.pair(1,2),25);
        if(PermutationWordR24.supports(kind))return PolicyAstR27.leaf(kind,2,PermutationWordR24.append(3,1));
        if(PermutationLearnerR24.scoped(kind))return PolicyAstR27.leaf(kind,2);
        switch (kind) {
            case "freq": case "freqnb": case "meangap": case "oddeven": case "bigsmall": return PolicyAstR27.leaf(kind, 2, 32);
            case "fdecay": return PolicyAstR27.leaf(kind, 2, 32);
            case "model_surface": case "gap": case "gaprank": case "crosscond": case "neighbor": return PolicyAstR27.leaf(kind, 2);
            case "cross": return PolicyAstR27.leaf(kind, 2, 1);
            case "set_intersection": case "set_intersection_when_repeat": return PolicyAstR27.leaf(kind,32,128);
            case "regime": return PolicyAstR27.leaf(kind, 32);
            case "knn": return PolicyAstR27.leaf(kind, 3, 20);
            case "randu": return PolicyAstR27.leaf(kind, 12345);
            default: return PolicyAstR27.leaf(kind);
        }
    }

    static String hash(double[] v) {
        java.nio.ByteBuffer bb = java.nio.ByteBuffer.allocate(v.length * 8);
        for (double x : v) bb.putLong(Double.doubleToLongBits(x));
        return StatsR27.sha256(bb.array());
    }

    // Validate the exact expression going into the evaluator. A range
    // error in a nested atom must be attributed before starting a scan,
    // even if this golden input would leave that branch inactive.
    static void verifySampleRanges(PolicyAstR27.Node node) {
        // Raw operator probes include legacy vector pairs. Keep their
        // numeric ABI unchanged. Every nested atom still needs a legal range.
        String invalid = PolicyAstR27.rangeAndCausality(node);
        if (invalid != null)
            throw new IllegalArgumentException("R27_GOLDEN_SAMPLE:" + node.op + ":" + invalid);
    }

    /** Internal read-only consumer: keep the score backing inside its actual reader lifetime. */
    private static String hash(PolicyAstR27.Node node, FeatureCacheR27 golden, int position) {
        verifySampleRanges(node);
        try (PolicyAstR27.ScopedScoresR31 scores = PolicyAstR27.evalScopedR31(node, golden, position)) {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            java.nio.ByteBuffer word = java.nio.ByteBuffer.allocate(8);
            for (int i = 0; i < golden.data.size() * 10; i++) {
                word.clear(); word.putLong(Double.doubleToLongBits(scores.at(i))); digest.update(word.array());
            }
            if(BoardProgramR24.kind(node.op)){
                if(scores.board==null)throw new IllegalStateException("R24_BOARD_GOLDEN_MISSING");
                digest.update(scores.board.position);
            }
            StringBuilder out = new StringBuilder();
            for (byte x : digest.digest()) out.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
            return out.toString();
        } catch (java.security.NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("R27_SHA256", unavailable);
        }
    }
}
