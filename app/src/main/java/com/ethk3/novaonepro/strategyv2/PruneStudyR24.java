package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** An invocation is bound to exactly one selected parent. Its locked, H_TRAIN-fitted
 * temperature and H_SELECT trace are frozen for this structural comparison only. The
 * independent development replay of the submitted child later refits its temperature. */
final class PruneStudyR24 implements MutationOpsR27.Contribution {
    private static final double UNMEASURED = Double.POSITIVE_INFINITY;
    private final PolicySpecR27 parent;
    private final EvalContextR27 context;
    private final long modelVersion;
    private final Map<String,Double> measured = new LinkedHashMap<>();
    private final Map<String,Map<String,Object>> rows = new LinkedHashMap<>();
    private ReplayEvaluatorR27.Trace baseline;
    private double tau;
    private String selected, error;

    PruneStudyR24(PolicySpecR27 parent, EvalContextR27 context) {
        this.parent = parent;
        this.context = context;
        modelVersion = context == null ? -1 : context.cache.modelSourceVersion();
    }

    static int firstValue(Node n) {
        if (n.kids.length == 2 && Integer.valueOf(2).equals(PolicyAstR27.ARITY.get(n.op))) return 0;
        return n.kids.length == 4 && "if".equals(n.op) ? 2 : -1;
    }

    static boolean legal(PolicySpecR27 parent, PolicySpecR27 candidate) {
        return FailureProfileR30.legal(candidate) && !candidate.policyHash().equals(parent.policyHash()) &&
                !BranchUpdateR24.present(parent.ast) && !BranchUpdateR24.present(candidate.ast) &&
                StructureGeneratorRegistryR30.usableR23(candidate.ast) &&
                StructureGeneratorRegistryR30.orderedEditsR24(parent.ast,candidate.ast);
    }

    private double missing(String reason) { error = reason; return UNMEASURED; }

    @Override public double lossIncreaseWithout(PolicySpecR27 child, int index) {
        if (parent == null || context == null || !FailureProfileR30.legal(parent) ||
                !legal(parent,child))
            return missing("PARENT_OR_ORIGINAL_VIEW_UNAVAILABLE");
        if (!parent.policyHash().equals(child.withAst(parent.ast,parent.meta).policyHash()))
            return missing("READOUT_OR_UPDATER_CHANGED");
        List<Node> all = nodes(parent.ast);
        if (index < 0 || index >= all.size()) return missing("UNKNOWN_LOCATION");
        Node n = all.get(index);
        int start = firstValue(n), retained = -1;
        if (start >= 0) for (int k = start; k <= start+1; k++) {
            if (replace(parent.ast,index,n.kids[k]).equals(child.ast)) { retained = k; break; }
        }
        if (retained < 0) return missing("NOT_A_VALUE_ARM");
        if (parent.ast.modelPositions != 0 && modelVersion != context.cache.modelSourceVersion())
            return missing("MODEL_SOURCE_CHANGED");
        String key = index + ":" + retained + ":" + child.policyHash();
        if (measured.containsKey(key)) return measured.get(key);
        if (baseline == null) {
            tau = context.temperature(parent);
            baseline = context.selectTrace(parent,tau);
        }
        ReplayEvaluatorR27.Trace other = context.selectTrace(child,tau);
        if (parent.ast.modelPositions != 0 && modelVersion != context.cache.modelSourceVersion())
            return missing("MODEL_SOURCE_CHANGED");
        StatsR27.Moments delta = new StatsR27.Moments();
        double base = 0, after = 0;
        int skipped = 0, from = context.split.selectFrom, to = context.split.selectTo;
        for (int i=from;i<to;i++) {
            if ((i & 31) == 0) CooperativeContinuationR26.poll();
            if (baseline.skipped[i] != other.skipped[i]) return missing("UNEQUAL_SUPPORT");
            if (baseline.skipped[i]) { skipped++; continue; }
            double a = -Math.log(Math.max(1e-12,baseline.pActual[i]));
            double b = -Math.log(Math.max(1e-12,other.pActual[i]));
            if (!Double.isFinite(a) || !Double.isFinite(b)) return missing("NONFINITE_LOSS");
            base += a;
            after += b;
            delta.add(b-a);
        }
        if (delta.n == 0) return missing("NO_PAIRED_ROWS");
        base /= delta.n;
        after /= delta.n;
        double inc = (after-base)/Math.max(1e-9,Math.abs(base));
        Map<String,Object> row = new LinkedHashMap<>();
        row.put("view", context.labels == context.data.draws ? "ORIGINAL_SELECT" : "CONTROL_SELECT");
        row.put("node",index);
        row.put("removed",retained == start ? start + 1 : start);
        row.put("kept",retained);
        row.put("operator",n.op);
        row.put("child",child.policyHash());
        row.put("paired",delta.n);
        row.put("skipped",skipped);
        row.put("from",context.data.ordinals[from]);
        row.put("through",context.data.ordinals[to-1]);
        row.put("logLossParent",base);
        row.put("logLossChild",after);
        row.put("relativeIncrease",inc);
        row.put("pairedMeanError",delta.mean);
        row.put("descriptiveSE",delta.n < 2 ? null : delta.se());
        row.put("lockedTemperature",tau);
        measured.put(key,inc);
        rows.put(key,row);
        return inc;
    }

    PolicySpecR27 select(PolicySpecR27 chosen, int node) {
        for (Map.Entry<String,Map<String,Object>> entry : rows.entrySet()) {
            Map<String,Object> row = entry.getValue();
            if (Integer.valueOf(node).equals(row.get("node")) && chosen.policyHash().equals(row.get("child"))) {
                selected = entry.getKey();
                PolicySpecR27.Meta m = chosen.meta;
                return chosen.withMeta(new PolicySpecR27.Meta(m.idea,m.operator,m.parents,m.generation,m.seed,
                        m.reason+" PRUNE_R24="+JsonR27.write(row)));
            }
        }
        return null;
    }

    Map<String,Object> report() {
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("parent",parent == null ? null : parent.policyHash());
        out.put("dataset",context == null ? null : context.data.datasetHash);
        out.put("protocol","LOCK_PARENT_H_TRAIN_TEMPERATURE_SELECT_MATCHED_LOG_LOSS");
        out.put("modelSource",parent != null && parent.ast.modelPositions != 0 ? modelVersion : null);
        out.put("selected",selected);
        out.put("error",error);
        out.put("measurements",rows);
        out.put("state",selected != null ? "SUBMITTED" : rows.isEmpty() ? "NOT_MEASURED" : "NO_ELIGIBLE_REMOVAL");
        return out;
    }

    static boolean verified(Object payload, EvalContextR27 ctx, PolicySpecR27 parent, PolicySpecR27 child) {
        if (!(payload instanceof Map) || parent == null ||
                !child.meta.parents.equals(Collections.singletonList(parent.policyHash()))) return false;
        for (Map.Entry<?,?> entry : ((Map<?,?>)payload).entrySet()) {
            if (!(entry.getValue() instanceof Map)) continue;
            Map<?,?> study = (Map<?,?>)entry.getValue();
            if (!parent.policyHash().equals(study.get("parent")) || !ctx.data.datasetHash.equals(study.get("dataset")) ||
                    !(study.get("measurements") instanceof Map) || !(study.get("selected") instanceof String)) continue;
            Object data = ((Map<?,?>)study.get("measurements")).get(study.get("selected"));
            if (!(data instanceof Map)) continue;
            Map<?,?> row = (Map<?,?>)data;
            if (!child.policyHash().equals(row.get("child")) || !(row.get("node") instanceof Number) ||
                    !entry.getKey().equals(StatsR27.sha256(JsonR27.write(study)))) continue;
            int node = ((Number)row.get("node")).intValue();
            PruneStudyR24 repeated = new PruneStudyR24(parent,ctx);
            double inc = repeated.lossIncreaseWithout(child,node);
            if (Double.isFinite(inc) && inc < .01 &&
                    JsonR27.write(data).equals(JsonR27.write(repeated.rows.get(study.get("selected")))))
                return true;
        }
        return false;
    }

    static Map<String,Object> replay(PolicySpecR27 child, ReplayEvaluatorR27.Trace trace, EvalContextR27 ctx) {
        Map<String,Object> out=new LinkedHashMap<>();
        ReplayScoreR27 score=ReplayScoreR27.of(SplitR27.SELECT,trace,ctx.split.selectFrom,ctx.split.selectTo);
        out.put("child",child.policyHash());
        out.put("parents",child.meta.parents);
        out.put("dataset",ctx.data.datasetHash);
        out.put("refittedTemperature",trace.temperature);
        out.put("replayed",score.nSched-score.skippedGap);
        out.put("selectionLogLoss",Double.isFinite(score.logloss) ? score.logloss : null);
        return out;
    }
}
