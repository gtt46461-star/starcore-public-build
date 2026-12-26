package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** R27-022 executable-birth gate (docs/04 4.1/4.5). Every rejection reason is one of {@link Reason}; nothing is
 * reported as "unknown". The behavior probe is a fixed 500-row window so signatures are comparable within a dataset. */
public final class BirthGateR27 {
    public enum Reason { TYPE, RANGE, CAUSAL, COST, OUTPUT, DUPLICATE, TOO_COMPLEX }
    public static final int MAX_DEPTH = 6, MAX_NODES = 40, MAX_CONSTANTS = 12, PROBE = 500;
    static boolean fitsR24(PolicyAstR27.Node tree,int depth){
        return tree!=null&&tree.depth()<=Math.min(MAX_DEPTH,depth)
                &&tree.size()<=MAX_NODES&&tree.constants()<=MAX_CONSTANTS;
    }
    static final double MAX_THRESHOLD_R24=0.5;
    public static final double DUPLICATE_JACCARD = 0.95, MAX_PREDICT_MS = 5.0;
    public static final long MAX_STATE_BYTES = 4L << 20;

    public static final class Verdict {
        public final boolean ok; public final Reason reason; public final String detail; public final int[] signature;
        public final FormulaIdentityR341.Behavior behavior;
        Verdict(boolean ok, Reason r, String detail, int[] sig) { this(ok,r,detail,sig,null); }
        Verdict(boolean ok, Reason r, String detail, int[] sig, FormulaIdentityR341.Behavior behavior) {
            this.ok = ok; this.reason = r; this.detail = detail; this.signature = sig; this.behavior = behavior;
        }
        public String code() { return ok ? "ACCEPTED" : "BIRTH_REJECTED(" + reason + ")"; }
    }

    private final FeatureCacheR27 cache; private final int probeFrom, probeTo; private int maxDepth = MAX_DEPTH; private double costLimitMs = MAX_PREDICT_MS;
    /** Per-period prediction cost limit (5 ms by default; tests lower it to exercise COST). */
    public void setCostLimitMs(double ms) { costLimitMs = ms; }
    private final Map<String, int[]> signatures = new HashMap<>();
    private final Map<String,Integer> positions=new HashMap<>();
    private final Map<Long, String> exact = new HashMap<>();
    /** R31-B07-C02#A3: the evidence scope of each registration (probe input hash, probe window, role). Behavior from a
     * different input or role is never the same evidence, even with an identical signature. */
    private final Map<String,String> scopes=new HashMap<>();
    private final Map<String,String> programs = new HashMap<>();
    private final String scopeR31;

    public BirthGateR27(FeatureCacheR27 cache, int probeEnd) {
        this.cache = cache; this.probeTo = Math.max(1, Math.min(probeEnd, cache.data.size())); this.probeFrom = Math.max(0, probeTo - PROBE);
        this.scopeR31 = cache.data.datasetHash + "|PROBE_ROWS_" + probeFrom + "_" + probeTo + "|ROLE_TRAIN_PROBE";
    }
    public String evidenceScopeR31() { return scopeR31; }
    public boolean sameEvidenceScopeR31(String hash) { return scopeR31.equals(scopes.get(hash)); }
    /** Stagnation response (docs/05 5.8): a temporary lower complexity cap. */
    public void setMaxDepth(int d) { maxDepth = Math.max(2, Math.min(MAX_DEPTH, d)); }
    public int maxDepth() { return maxDepth; }

    /** First gate for new main-line candidates; restored assets and explicit controls retain check(). */
    public static Verdict candidateContract(PolicySpecR27 spec) {
        List<String> violations;
        try { violations = PolicyContractR30.violations(spec); }
        catch (RuntimeException malformed) { propagateRuntimeDependencyR31(malformed);return reject(Reason.TYPE, "R30_CONTRACT:MALFORMED_PROGRAM:" + malformed.getClass().getSimpleName()); }
        if (!violations.isEmpty()) {
            StringBuilder codes = new StringBuilder("R30_CONTRACT:");
            for (String code : violations) { if (codes.length() > "R30_CONTRACT:".length()) codes.append(';'); codes.append(code); }
            return reject(Reason.TYPE, codes.toString());
        }
        if (PolicyContractR30.controlOnly(spec)) return reject(Reason.TYPE, "R30_CONTRACT:CONTROL_ONLY");
        return new Verdict(true, null, "R30_CONTRACT:COMPLETE", null);
    }

    public Verdict checkCandidate(PolicySpecR27 spec) {
        return checkCandidate(spec,null);
    }
    Verdict checkCandidate(PolicySpecR27 spec,EvolutionEvaluationR24 evaluations) {
        Verdict contract = candidateContract(spec);
        if (!contract.ok) return contract;
        String same = programs.get(FormulaIdentityR341.normalizedPolicy(spec));
        if (same != null && !same.equals(spec.policyHash())) return reject(Reason.DUPLICATE, "EXECUTABLE_EQUIVALENT:" + same);
        return evaluations==null?check(spec):evaluations.gate(spec,this,probeConfigurationR24());
    }
    String probeConfigurationR24(){return scopeR31+"|"+maxDepth+"|"+Double.toHexString(costLimitMs);}

    /** Always recheck structure, cost bounds and causality when restoring
     * pending work. A null problem here is not a behavior admission. */
    Verdict structuralProblemR24(PolicySpecR27 spec) {
        if(spec==null||spec.ast==null)return reject(Reason.TYPE,"MISSING_PROGRAM");
        PolicyAstR27.Node ast = spec.ast;
        if(RankTransportR24.present(ast)||SetIntersectionPolicyR30.exact(spec) || BranchUpdateR24.present(ast) || RankResponseR24.diagnostic(ast)){Verdict contract=candidateContract(spec);if(!contract.ok)return contract;}
        if (!fitsR24(ast,maxDepth))
            return reject(Reason.TOO_COMPLEX, "depth=" + ast.depth() + ",nodes=" + ast.size() + ",constants=" + ast.constants());
        try { PolicyAstR27.type(ast); } catch (IllegalArgumentException e) { return reject(Reason.TYPE, e.getMessage()); }
        String rc = PolicyAstR27.rangeAndCausality(ast);
        if (rc != null) return reject(rc.startsWith("CAUSAL") ? Reason.CAUSAL : Reason.RANGE, rc);
        if (!BoardProgramR24.contract(spec) || !(spec.threshold >= 0 && spec.threshold <= MAX_THRESHOLD_R24) || !(spec.rate >= 0 && spec.rate <= 1)
                || !(spec.temperature >= 0.05 && spec.temperature <= 20) || !(spec.lr >= 0 && spec.lr <= 0.5) || !(spec.forget >= 0 && spec.forget <= 0.5))
            return reject(Reason.RANGE, "selector/readout/updater");
        // These four evaluators finish and close their model lease
        // before evaluation of a sibling. Only the result vector remains
        // alive, separately charged to ScratchPoolR31. Charge the peak of
        // these transient models. All persistent state stays additive.
        long transientPeak=0L;
        long state = 160L+(RuleProgramR24.uses(spec)?8192:0);
        if(BoardFilterR24.uses(spec)){
            int depth=BoardProgramR24.need(ast);
            state+=BoardFilterR24.BYTES+BoardFilterR24.PER_RECORD*(3L+new BoardQueueR24(cache.data,probeTo).peak(depth));
        }
        for (PolicyAstR27.Node n : PolicyAstR27.nodes(ast)) if (RankTableR24.OP.equals(n.op)) state+=RankTableR24.BYTES;
            else if(SwitchTreeR24.OP.equals(n.op))state+=SwitchTreeR24.BYTES;
            else if(ReceiptMatrixR24.supports(n.op))state+=ReceiptMatrixR24.bytes(cache.data.size());
            else if(ReceiptStreamR24.kind(n.op))state+=ReceiptStreamR24.BYTES;
            else if(BoardProgramR24.kind(n.op))state+=BoardFieldR24.bytes(n,cache.data,probeTo);
            else if(RankPartitionR24.OP.equals(n.op))state+=RankPartitionR24.bytes(cache.data,n,probeTo);
            else if(SlateCreditR24.OP.equals(n.op))state+=SlateCreditR24.bytes(cache.data.size());
            else if(TrajectoryTreeR24.kind(n.op))state+=TrajectoryTreeR24.BYTES;
            else if(SubsetTransportR24.kind(n.op))state+=SubsetTransportR24.bytes(n,cache.data.size());
            else if(OrbitSpectrumR24.kind(n.op))state+=OrbitMemoryR24.bytes(n);
            else if(DrawAlgebraR24.kind(n.op))state+=BondForecastR24.BYTES;
            else if(RankSurfaceR24.kind(n.op))state+=FactorLawR24.bytes(n.op);
            else if(ArrivalPathR24.kind(n.op))state+=ArrivalPathR24.BYTES;
            else if(ActionSetR24.kind(n.op))state+=ActionSetR24.bytes(n.op);
            else if(FlowPolicyR24.kind(n.op))state+=FlowPolicyR24.BYTES;
            else if(RankTransportR24.kind(n.op))state+=RankTransportR24.BYTES;
            else if(LagWordR24.kind(n.op))transientPeak=Math.max(transientPeak,LagPolicyR24.BYTES);
            else if(MatrixProgramR24.head(n.op))transientPeak=Math.max(transientPeak,MatrixPolicyR24.BYTES);
            else if(TripleRuleR24.kind(n.op))transientPeak=Math.max(transientPeak,TriplePolicyR24.BYTES);
            else if(RelationCircuitR24.kind(n.op))transientPeak=Math.max(transientPeak,CircuitPolicyR24.BYTES);
            else if(OrthogonalPathR24.accepts(n.op))state+=PathMarketR24.storage(n);
            else if(MotionWordR24.kind(n.op))state+=RemapPolicyR24.BYTES;
            else if(RankResponseR24.kind(n.op))state+=RankResponseR24.BYTES;
            else if(ClockExchangeR24.joint(n.op))transientPeak=Math.max(transientPeak,RankDestinationR24.bytes(n));
            else if(EpisodeRankR24.kind(n.op))state+=EpisodeRankR24.BYTES+
                    (EpisodeRankR24.GUARDED.equals(n.op)?OpportunityClockR24.BYTES:0);
            else if(BoundaryRankR24.kind(n.op)){
                state+=BoundaryRankR24.BYTES;
                if(!BoundaryRankR24.OP.equals(n.op))state+=PairedClockR24.BYTES;
                if(OpportunityClockR24.OP.equals(n.op))state+=OpportunityClockR24.BYTES;
            }else if (n.op.equals("family")) state += 64L << 10; else if(PermutationWordR24.supports(n.op))state+=512; else if(RegimeSwitchR24.OP.equals(n.op))state+=RegimeSwitchR24.STATE_BYTES; else if(PermutationLearnerR24.supports(n.op))state+=32768; else if (n.op.equals("ema") || BranchUpdateR24.kind(n.op)) state += 80;
        state+=transientPeak;
        // The additional, fully reserved response ring is exclusive to
        // a stand-alone contest. No unrelated graph receives this space.
        long capacity=MAX_STATE_BYTES+(OrthogonalPathR24.contested(ast.op)?WindowContestR24.EXTRA+WindowAdmissionR24.EXTRA:0);
        if (state > capacity) return reject(Reason.COST, "stateBytes=" + state);
        return null;
    }

    public Verdict check(PolicySpecR27 spec) {
        Verdict issue=structuralProblemR24(spec);
        if(issue!=null)return issue;
        PolicyAstR27.Node ast=spec.ast;
        // Measure time spent evaluating the policy. The worker yields its permit entirely during a
        // scheduled pause. Real delays while the evaluation is running still count against the limit.
        PolicyAstR27.ScopedScoresR31 s;
        double perPeriodMs;
        try(BirthCostR24 probe=new BirthCostR24(cache.data.size(),costLimitMs)){
            s=PolicyAstR27.evalLabeledR24(ast, cache, spec.position, cache.data.draws, probeTo);
            perPeriodMs=probe.elapsedPerPeriodMs();
        } catch(BirthCostR24.Exceeded over){
            return reject(Reason.COST, "predictMsPerPeriodLowerBound="+over.measuredLowerBound);
        } catch(RuntimeException e){
            propagateRuntimeDependencyR31(e);
            return reject(Reason.RANGE, "EVAL:" + e.getClass().getSimpleName() + ":" + e.getMessage());
        }
        try(PolicyAstR27.ScopedScoresR31 scoped=s){
        if (perPeriodMs > costLimitMs) return reject(Reason.COST, "predictMsPerPeriod=" + perPeriodMs);
        ReplayEvaluatorR27.Trace tr = ReplayEvaluatorR27.runBirthProbeR341(spec, s, cache.data, probeFrom, probeTo);
        int available = SetIntersectionPolicyR30.exact(spec)
                ? SetIntersectionPolicyR30.abstentionsR24(spec,cache,probeFrom,probeTo,tr.skipped) : 0;
        double[] z = new double[10], p = new double[10];
        for (int t = probeFrom; t < probeTo; t++) {
            if((t&31)==0)CooperativeContinuationR26.poll();
            if (tr.skipped[t]) continue;
            available++;
            if (!ReplayEvaluatorR27.logitsR24(spec.ast,s,t,z)) return reject(Reason.OUTPUT, "NONFINITE_SCORE@" + t);
            if(SetIntersectionPolicyR30.exact(spec)||RankResponseR24.unit(spec.ast,spec.temperature,null))s.copyRow(t,p);else ReplayEvaluatorR27.softmax(z, spec.temperature, null, p);
            double sum = 0; for (double x : p) { if (!Double.isFinite(x) || x < 0) return reject(Reason.OUTPUT, "PROBABILITY@" + t); sum += x; }
            if (Math.abs(sum - 1) > 1e-9) return reject(Reason.OUTPUT, "SUM@" + t + "=" + sum);
            int a = tr.k3[t * 3], b = tr.k3[t * 3 + 1], c = tr.k3[t * 3 + 2];
            if (a == b || b == c || a == c || a < 0 || c > 9) return reject(Reason.OUTPUT, "K3_NOT_DISTINCT@" + t);
        }
        if (available == 0 || available < (probeTo - probeFrom) / 2) return reject(Reason.OUTPUT, "AVAILABLE_ROWS=" + available);
        int[] sig = signature(tr);
        return new Verdict(true, null, "predictMsPerPeriod=" + String.format(java.util.Locale.ROOT, "%.4f", perPeriodMs), sig,
                FormulaIdentityR341.fingerprint(tr, cache.data, probeFrom, probeTo));
        }
    }

    /** Duplicate test against registered behavior (exact hash first, then Jaccard ≥ 0.95 against registered set). */
    public String duplicateOf(int[] sig) {return duplicateOf(sig,0);}
    public boolean sameTarget(String hash,int position){int existing=positions.getOrDefault(hash,0);return sameEvidenceScopeR31(hash)&&(existing==0||position==0||existing==position);}
    public String duplicateOf(int[] sig,int position) {
        long h = Arrays.hashCode(sig) * 31L + sig.length;
        String same = exact.get(h);
        if (same != null && sameEvidenceScopeR31(same) && (sameTarget(same,position)||sig.length==0)&&Arrays.equals(signatures.get(same), sig)) return same;
        for (Map.Entry<String, int[]> e : signatures.entrySet()) if (sameEvidenceScopeR31(e.getKey()) && (sameTarget(e.getKey(),position)||sig.length==0&&e.getValue().length==0)&&jaccard(sig, e.getValue()) >= DUPLICATE_JACCARD) return e.getKey();
        return null;
    }
    public void register(String policyHash,int[] sig){register(policyHash,sig,0);}
    public void register(String policyHash,int[] sig,int position) { positions.put(policyHash,position);signatures.put(policyHash, sig.clone());scopes.put(policyHash,scopeR31); exact.put(Arrays.hashCode(sig) * 31L + sig.length, policyHash); }
    void register(PolicySpecR27 spec, int[] sig) {
        register(spec.policyHash(), sig, spec.position);
        programs.putIfAbsent(FormulaIdentityR341.normalizedPolicy(spec), spec.policyHash());
    }
    public void unregister(String policyHash) { signatures.remove(policyHash);positions.remove(policyHash);scopes.remove(policyHash);programs.values().removeIf(policyHash::equals); }
    public int registered() { return signatures.size(); }
    void copyValidatedRegistrationsR30(BirthGateR27 source){
        for(Map.Entry<String,int[]> entry:source.signatures.entrySet()){
            String hash=entry.getKey();
            register(hash,entry.getValue().clone(),source.positions.getOrDefault(hash,0));
            scopes.put(hash,source.scopes.getOrDefault(hash,source.scopeR31));
        }
        for(Map.Entry<String,String> entry:source.programs.entrySet())
            if(sameEvidenceScopeR31(entry.getValue()))programs.putIfAbsent(entry.getKey(),entry.getValue());
    }
    public int[] signatureOf(String policyHash) {
        int[] s=signatures.get(policyHash);
        return s==null?null:s.clone();
    }

    /** Sorted (row, K3) codes for acting rows in the probe. */
    int[] signature(ReplayEvaluatorR27.Trace tr) {
        List<Integer> out = new ArrayList<>();
        for (int t = probeFrom; t < probeTo; t++) { int s = tr.signature(t); if (s >= 0) out.add((tr.position==0?1000000:0)+(t - probeFrom) * (tr.position==0?10000:1000) + s); }
        int[] a = new int[out.size()]; for (int i = 0; i < a.length; i++) a[i] = out.get(i); return a;
    }

    public static double jaccard(int[] a, int[] b) {
        if (a.length == 0 && b.length == 0) return 1;
        int i = 0, j = 0, inter = 0;
        while (i < a.length && j < b.length) { if (a[i] == b[j]) { inter++; i++; j++; } else if (a[i] < b[j]) i++; else j++; }
        return inter / (double) (a.length + b.length - inter);
    }

    /** Scheduling/resource state says nothing about a candidate's validity or statistical quality. */
    private static void propagateRuntimeDependencyR31(RuntimeException failure){
        Error fatal=FailureDispositionR31.processFatalCause(failure);if(fatal!=null)throw fatal;
        if(FailureDispositionR31.classify(failure).disposition!=FailureDispositionR31.Disposition.FAULT)throw failure;
    }
    private static Verdict reject(Reason r, String d) { return new Verdict(false, r, d, null); }
}
