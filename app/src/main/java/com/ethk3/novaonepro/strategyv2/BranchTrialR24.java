package com.ethk3.novaonepro.strategyv2;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/** A single pre-declared development comparison. Every arm uses the same original SELECT
 * endpoints. A missing issue or a zero-effect parent can never become an improvement. */
final class BranchTrialR24 {
    private BranchTrialR24() {}
    static final String VERSION = "R24_BRANCH_SELECT_1";
    static final class Trial {
        final PolicySpecR27 child;
        final Map<String,Object> comparisons = new LinkedHashMap<>();
        final Map<String,Object> receipt = new LinkedHashMap<>();
        String state;
        private Trial(PolicySpecR27 child, EvalContextR27 ctx) {
            this.child = child;
            receipt.put("version", VERSION);
            receipt.put("dataset", ctx.data.datasetHash);
            receipt.put("role", SplitR27.SELECT);
            receipt.put("parents", child.meta.parents);
            receipt.put("child", child.policyHash());
            receipt.put("position", child.position);
            receipt.put("graph", child.ast.toString());
            receipt.put("from", ctx.split.selectFrom);
            receipt.put("through", ctx.split.selectTo - 1);
            receipt.put("arms", comparisons);
            receipt.put("qualification", false);
        }
        Trial finish(String result) {
            state = result;
            receipt.put("state", result);
            return this;
        }
        boolean admitted() { return "REVIEW_AT_BIRTH_GATE".equals(state); }
    }

    private static final class Effect {
        final Map<String,Object> json = new LinkedHashMap<>();
        boolean positive, active, supported, duplicate;
    }

    static Trial compare(PolicySpecR27 child, PolicySpecR27 left, PolicySpecR27 right,
                         EvalContextR27 ctx) {
        if (ctx.labels != ctx.data.draws || child.position != left.position ||
                child.position != right.position || !child.meta.parents.equals(
                Arrays.asList(left.policyHash(),right.policyHash())) || !FailureProfileR30.legal(child))
            throw new IllegalArgumentException("R24_PAIR_IDENTITY_OR_ROLE");
        boolean adaptive = BranchUpdateR24.present(child.ast);
        double tauA = ctx.temperature(left), tauB = ctx.temperature(right);
        PolicySpecR27 expected = adaptive
                ? FusionOpsR27.pairedR24(left, right, tauA, tauB, child.ast.op, child.meta.seed, child.meta.generation)
                : CrossoverOpsR27.branchR24(left, right, child.ast.op, child.meta.seed, java.util.Collections.emptySet());
        if (expected == null || !expected.policyHash().equals(child.policyHash()) ||
                !expected.meta.parents.equals(child.meta.parents) || expected.meta.generation != child.meta.generation)
            throw new IllegalArgumentException("R24_PAIR_PROGRAM_MISMATCH");
        Trial out = new Trial(child, ctx);
        if (ctx.split.selectTo <= ctx.split.selectFrom) return out.finish("EMPTY_SELECTION");
        FusionStudyR30R1.Pair pair = FusionStudyR30R1.pair(left, right, ctx);
        out.receipt.put("complement", pair.json());
        out.receipt.put("temperatures", Arrays.asList(tauA, tauB));
        out.receipt.put("sourceFamilies", Arrays.asList(left.meta.idea, right.meta.idea));
        out.receipt.put("selectorOrigin", left.policyHash());
        Map<String, PolicySpecR27> arms = new LinkedHashMap<>();
        arms.put("parentA", left);
        arms.put("parentB", right);
        Node a = child.ast.kids[0], b = child.ast.kids[1];
        arms.put("dropA", child.withAst(b, child.meta));
        arms.put("dropB", child.withAst(a, child.meta));
        if (adaptive) {
            Node offA = BranchUpdateR24.branch(left, tauA, false);
            Node offB = BranchUpdateR24.branch(right, tauB, false);
            arms.put("noUpdateA", child.withAst(op(child.ast.op, offA, b), child.meta));
            arms.put("noUpdateB", child.withAst(op(child.ast.op, a, offB), child.meta));
            arms.put("noLearning", child.withAst(op(child.ast.op, offA, offB), child.meta));
        }
        arms.put("equalScores", child.withAst(op("add", op("zscore",a), op("zscore",b)), child.meta));
        arms.put("uniform", child.withAst(constant(0), child.meta));
        Trace full = FusionStudyR30R1.trace(child, ctx);
        boolean complete = true, duplicate = false, contributes = true, beatsParents = true;
        Trace first = null;
        boolean beatsAverage = false, beatsUniform = false;
        for (Map.Entry<String,PolicySpecR27> item : arms.entrySet()) {
            String role = item.getKey();
            PolicySpecR27 control = item.getValue();
            Trace other = ScoreCalendarR24.uses(child)&&role.startsWith("parent")
                    ? ReplayEvaluatorR27.controlScoresR24(control,ctx) : FusionStudyR30R1.trace(control, ctx);
            Effect effect = measure(full, other, control, ctx);
            out.comparisons.put(role, effect.json);
            complete &= effect.supported;
            if ("parentA".equals(role)) first = other;
            if ("parentB".equals(role)) {
                Effect fixed = measure(full, equal(first,other,child,ctx), child, ctx);
                first = null;
                fixed.json.remove("policy");
                fixed.json.put("control", "UNWEIGHTED_MEAN_PROBABILITY_FIRST_SELECTOR");
                out.comparisons.put("equalProbability", fixed.json);
                complete &= fixed.supported;
                beatsAverage = fixed.positive;
            }
            if (role.startsWith("parent")) {
                duplicate |= effect.duplicate;
                beatsParents &= effect.positive;
            } else if (role.equals("uniform")) {
                beatsUniform = effect.positive;
            } else if (!role.equals("equalScores")) {
                contributes &= effect.active;
                if (role.startsWith("no")) effect.json.put("evidenceOfLearningGain",effect.positive);
            }
        }
        if (!pair.complementary()) return out.finish("PARENTS_NOT_COMPLEMENTARY");
        if (!complete) return out.finish("INSUFFICIENT_COMMON_ISSUES");
        if (duplicate) return out.finish("SAME_PARENT_BEHAVIOR");
        if (!contributes) return out.finish("INACTIVE_BRANCH_OR_UPDATER");
        if (!beatsUniform) return out.finish("NO_GAIN_OVER_UNIFORM");
        if (!beatsParents) return out.finish("NO_GAIN_OVER_EACH_PARENT");
        if (!beatsAverage) return out.finish("NO_GAIN_OVER_FIXED_ENSEMBLE");
        // Also retain the existing unweighted probability-average control and its lower bound.
        Map<String,Object> gain = FusionStudyR30R1.comparison(Arrays.asList(left,right), child, ctx);
        if (gain == null) return out.finish("NO_GAIN_OVER_FIXED_ENSEMBLE");
        out.receipt.put("acceptedComparisons", gain);
        return out.finish("REVIEW_AT_BIRTH_GATE");
    }

    private static Effect measure(Trace full, Trace other, PolicySpecR27 control, EvalContextR27 ctx) {
        Effect result = new Effect();
        long start = ctx.data.ordinals[ctx.split.selectFrom], end = ctx.data.ordinals[ctx.split.selectTo - 1];
        ResearchGainR30R1 gain = new ResearchGainR30R1(start, end, 64, 4, 200);
        MessageDigest digest;
        try { digest = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
        ByteBuffer row = ByteBuffer.allocate(192);
        int paired = 0, numeric = 0, k3Changes = 0, decisions = 0;
        int bothHit = 0, onlyFull = 0, onlyControl = 0, bothMiss = 0;
        int fullAlone = 0, controlAlone = 0, abstained = 0;
        String firstChanged = null;
        for (int t = ctx.split.selectFrom; t < ctx.split.selectTo; t++) {
            if ((t & 31) == 0) CooperativeContinuationR26.poll();
            if (full.skipped[t] || other.skipped[t]) continue;
            double[] p = full.probabilityRows[t], q = other.probabilityRows[t];
            int y = ctx.labels[t][control.position - 1];
            double x = FusionStudyR30R1.loss(p,y), z = FusionStudyR30R1.loss(q,y);
            if (!Double.isFinite(x) || !Double.isFinite(z)) continue;
            long ordinal = ctx.data.ordinals[t];
            gain.add(ordinal,z,x);
            paired++;
            row.clear();
            row.putLong(ordinal).putInt(y).putInt(full.signature(t)).putInt(other.signature(t));
            double delta = 0;
            for (int i = 0; i < 10; i++) {
                row.putDouble(p[i]).putDouble(q[i]);
                delta = Math.max(delta,Math.abs(p[i] - q[i]));
            }
            digest.update(row.array(), 0, row.position());
            if (delta > 1e-12) numeric++;
            if (full.signature(t) != other.signature(t)) {
                if (firstChanged == null) firstChanged = ctx.data.issues[t];
                decisions++;
            }
            if (full.act[t] || other.act[t]) {
                for (int k = 0; k < 3; k++) if (full.k3[t*3+k] != other.k3[t*3+k]) {
                    k3Changes++;
                    break;
                }
            }
            if (full.act[t] && other.act[t]) {
                if (full.hit[t] == 1 && other.hit[t] == 1) bothHit++;
                else if (full.hit[t] == 1) onlyFull++;
                else if (other.hit[t] == 1) onlyControl++;
                else bothMiss++;
            } else if (full.act[t]) fullAlone++;
            else if (other.act[t]) controlAlone++;
            else abstained++;
        }
        ResearchGainR30R1.Estimate interval = gain.estimate();
        result.supported = interval.supported() && interval.incompleteFullBlocks == 0 &&
                paired == end - start + 1;
        result.positive = result.supported && interval.lower95 > 0;
        result.active = numeric > 0 && k3Changes > 0 && decisions > 0;
        result.duplicate = decisions == 0;
        Map<String,Object> m = result.json;
        m.put("policy", control.policyHash());
        m.put("paired", paired);
        m.put("missing", end - start + 1 - paired);
        m.put("numericChanges", numeric);
        m.put("selectionChanges", k3Changes);
        m.put("decisionChanges", decisions);
        m.put("firstDifference", firstChanged);
        m.put("bothHit", bothHit);
        m.put("onlyChildHit", onlyFull);
        m.put("onlyControlHit", onlyControl);
        m.put("bothMiss", bothMiss);
        m.put("onlyChildActs", fullAlone);
        m.put("onlyControlActs", controlAlone);
        m.put("bothSkip", abstained);
        m.put("meanGain", interval.meanBlockGain);
        m.put("lower95", interval.lower95);
        m.put("upper95", interval.upper95);
        m.put("completeBlocks", interval.completeBlocks);
        m.put("tail", interval.excludedTailIssues);
        m.put("contract", interval.analysisContractHash);
        m.put("trajectory", StatsR27.sha256(digest.digest()));
        return result;
    }

    /** Arithmetic probability average, before choosing the top three. Reuse our private
     * first trace after it has been measured. No calibration or optimization on SELECT. */
    private static Trace equal(Trace x, Trace y, PolicySpecR27 full, EvalContextR27 ctx) {
        ReplayEvaluatorR27.SelectorStateR31 selector = new ReplayEvaluatorR27.SelectorStateR31(full);
        int[] order = new int[10];
        for (int t = 0; t < ctx.split.selectTo; t++) {
            if ((t & 31) == 0) CooperativeContinuationR26.poll();
            selector.beginRow(ctx.data,t);
            boolean skipped=x.skipped[t]||y.skipped[t];
            if(skipped){
                x.skipped[t]=true;
                if(selector.calendar==null||ctx.data.causal.label(t)
                    ||x.probabilityRows[t]==null||y.probabilityRows[t]==null)continue;
            }
            double[] p = x.probabilityRows[t];
            for (int k = 0; k < 10; k++) p[k] = (p[k] + y.probabilityRows[t][k]) * .5;
            ReplayEvaluatorR27.top3(p,order);
            double mass = p[order[0]] + p[order[1]] + p[order[2]];
            boolean play=selector.step(ctx.data.ordinals[t],mass,p);
            if(skipped)continue;
            x.act[t]=play;
            int actual = ctx.labels[t][full.position - 1] - 1;
            x.hit[t] = (byte)(actual == order[0] || actual == order[1] || actual == order[2] ? 1 : 0);
            System.arraycopy(order,0,x.k3,t*3,3);
            Arrays.sort(x.k3,t*3,t*3+3);
        }
        return x;
    }
}
