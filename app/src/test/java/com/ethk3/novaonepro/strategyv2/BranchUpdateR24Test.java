package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static org.junit.Assert.*;

public class BranchUpdateR24Test {
    @Test public void cooperativeDraftRetainsOriginalBytesAndCancellation(){
        PolicySpecR27 p=child(parent(1),parent(2));
        String full=p.fullJson();
        assertEquals(full,p.draftJsonR24());
        assertEquals(p.policyHash(),PolicySpecR27.parse(p.draftJsonR24()).policyHash());
        try{
            Thread.currentThread().interrupt();
            assertThrows(java.util.concurrent.CancellationException.class,p::draftJsonR24);
            assertEquals(full,p.fullJson());
        }finally{Thread.interrupted();}
        assertEquals(full,p.draftJsonR24());
    }
    static PolicySpecR27 parent(int index) {
        return new PolicySpecR27(op("zscore", leaf("freq", index, index == 1 ? 8 : 32)), 1,
                PolicySpecR27.Rule.ALWAYS, 0, 1, index == 1 ? .76 : 1.23, false,
                index == 1 ? .16 : .35, index == 1 ? .08 : .01,
                new PolicySpecR27.Meta("I0" + index, "SEED", Collections.emptyList(), 1, 19, "test"));
    }

    static PolicySpecR27 child(PolicySpecR27 a, PolicySpecR27 b) {
        Node pair = op("mul", BranchUpdateR24.branch(a, a.temperature, true),
                BranchUpdateR24.branch(b, b.temperature, true));
        return new PolicySpecR27(pair, 1, a.rule, 0, 1, 1, false, 0, 0,
                new PolicySpecR27.Meta("I11","F_STACK", Arrays.asList(a.policyHash(), b.policyHash()), 2, 12, "test"));
    }

    @Test public void parentsRetainTheirWholePrequentialTrajectoriesAndTakeSeparateGradients() {
        ReplayDatasetR27 data = CausalRowsR24Test.dataset(650, 174, 384, 624);
        PolicySpecR27 a = parent(1), b = parent(2), both = child(a, b);
        assertTrue(PolicyContractR30.violations(both).isEmpty());
        PolicySpecR27 decoded = PolicySpecR27.parse(both.fullJson());
        assertEquals(both.policyHash(), decoded.policyHash());
        assertEquals(both.fullJson(), decoded.fullJson());
        try (FeatureCacheR27 features = new FeatureCacheR27(data);
             EvalContextR27 context = new EvalContextR27(features, SplitR27.of(data, null), null)) {
            int active = 0;
            ReplayEvaluatorR27.Trace x = ReplayEvaluatorR27.selectTraceWithProbabilities(a, context, a.temperature);
            ReplayEvaluatorR27.Trace y = ReplayEvaluatorR27.selectTraceWithProbabilities(b, context, b.temperature);
            double[] score = context.scores(decoded);
            for (int t = 0; t < context.split.selectTo; t++) {
                if (x.skipped[t] || y.skipped[t]) continue;
                active++;
                for (int k = 0; k < 10; k++) assertEquals(x.probabilityRows[t][k] *
                        y.probabilityRows[t][k], score[t * 10 + k], 0);
            }
            assertTrue(active > 400);
            assertFalse(context.holdsScoresR31(decoded));
        }
    }

    @Test public void permutedLabelsAreUsedOnlyAfterTheTargetAndOnlyInsideTheAuthorizedPrefix() {
        ReplayDatasetR27 data = ReplayDatasetR27.synthetic(2600, 181L, null);
        SplitR27 split = SplitR27.of(data, null);
        assertTrue(split.holdoutAvailable);
        PolicySpecR27 spec = child(parent(1), parent(2));
        int changed = split.trainTo + 12;
        int[][] labels = Arrays.copyOf(data.draws, split.selectTo);
        labels[changed] = data.draws[changed].clone();
        labels[changed][0] = labels[changed][0] % 10 + 1;
        try (FeatureCacheR27 features = new FeatureCacheR27(data);
             EvalContextR27 actual = new EvalContextR27(features, split, null);
             EvalContextR27 shuffled = new EvalContextR27(features, split, labels)) {
            double[] x = actual.scores(spec), y = shuffled.scores(spec);
            int first = (changed + 1) * 10;
            assertArrayEquals(Arrays.copyOf(x, first), Arrays.copyOf(y, first), 0);
            assertFalse(Arrays.equals(Arrays.copyOfRange(x, first, first + 10), Arrays.copyOfRange(y, first, first + 10)));
            for (int i = split.selectTo * 10; i < y.length; i++) assertTrue(Double.isNaN(y[i]));
            ReplayEvaluatorR27.Trace control = shuffled.selectTrace(spec, 1);
            ReplayEvaluatorR27.Trace original = actual.selectTrace(spec, 1);
            ReplayEvaluatorR27.Trace fromArray = ReplayEvaluatorR27.run(spec, x, data, labels, 1, 0, split.selectTo);
            assertArrayEquals(control.pActual, fromArray.pActual, 0);
            assertNotEquals(control.pActual[changed + 1], original.pActual[changed + 1], 0);
            assertThrows(IllegalStateException.class, () -> shuffled.holdoutTrace(spec, 1));
            Integer prev = ReplayEvaluatorR27.enterEvolutionR30(split.trainTo);
            try {
                double[] bounded = PolicyAstR27.eval(spec.ast, features, 1);
                assertTrue(Double.isFinite(bounded[split.trainTo * 10 - 1]));
                assertTrue(Double.isNaN(bounded[split.trainTo * 10]));
                assertThrows(IllegalStateException.class, () -> actual.selectTrace(spec, 1));
            } finally {
                ReplayEvaluatorR27.leaveEvolutionR30(prev);
            }
        }
    }

    @Test public void resetAndRealtimeIgnoreLabelsThatWereNotAvailable() {
        ReplayDatasetR27 data = CausalRowsR24Test.dataset(260, 80, 142, 256);
        PolicySpecR27 both = child(parent(1), parent(2));
        int[][] labels = data.draws.clone();
        labels[95] = data.draws[95].clone();
        labels[95][0] = labels[95][0] % 10 + 1;
        assertTrue(data.causal.reset(143));
        double[] clean;
        try (FeatureCacheR27 f = new FeatureCacheR27(data);
             ScopedScoresR31 v = evalLabeledR24(both.ast, f, 1, labels, 260)) {
            clean = eval(both.ast, f, 1);
            double[] altered = v.copyForPublicCaller();
            assertFalse(Arrays.equals(Arrays.copyOf(clean, 1430), Arrays.copyOf(altered, 1430)));
            assertArrayEquals(Arrays.copyOfRange(clean,1430,2600), Arrays.copyOfRange(altered,1430,2600), 0);
        }
        ReplayDatasetR27 slot = data.append(new ReplayDatasetR27.Row("PLACEHOLDER",
                data.ordinals[259]+1, new int[]{1,2,3,4,5,6,7,8,9,10}));
        try (FeatureCacheR27 f = new FeatureCacheR27(slot);
             ScopedScoresR31 v = evalLabeledR24(both.ast, f, 1, data.draws, slot.size())) {
            double[] z = new double[10], expected = new double[10];
            assertTrue(ReplayEvaluatorR27.standardizeScopedR31(v, 260, z));
            ReplayEvaluatorR27.softmax(z,1,null,expected);
            double[] p = ReplayEvaluatorR27.predictNext(both,f,1);
            assertArrayEquals(expected, Arrays.copyOf(p,10), 0);
            assertArrayEquals(p, ReplayEvaluatorR27.predictNext(PolicySpecR27.parse(both.fullJson()), f,1),0);
        }
    }

    @Test public void controlsAndInvalidStateNeverPassAsTwoLearningParents() {
        PolicySpecR27 a = parent(1), b = parent(2), both = child(a, b);
        Node left = both.ast.kids[0], right = both.ast.kids[1];
        for (Node illegal : Arrays.asList(left, op("mul", left, left),
                op("mul", BranchUpdateR24.branch(a,1,false),right),
                op("mul", op("adapt",left,constant(1),constant(.1),constant(.1)),right),
                op("mul", op("adapt",leaf("randu",7),constant(1),constant(.1),constant(.1)),right),
                op("mul", op("adapt",a.ast,a.ast,constant(.1),constant(.1)),right),
                op("mul", op("adapt",a.ast,constant(1),constant(.6),constant(.1)),right))) {
            assertFalse(BirthGateR27.candidateContract(both.withAst(illegal, both.meta)).ok);
        }
        assertFalse(BirthGateR27.candidateContract(both.withUpdater(.1,0,both.meta)).ok);
        assertFalse(BirthGateR27.candidateContract(child(a,a)).ok);
    }
}
