package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public class PruneStudyR24Test {
    private static PolicySpecR27 spec(Node n) {
        return new PolicySpecR27(n,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                IdeaFamilyR27.meta("I04","PROBE",1,1,"controlled SELECT ablation"));
    }
    private static Node condition(Node a,Node b) {
        return op("if",leaf("regime",128),constant(.1),a,b);
    }

    @Test public void exactN06UsesTheChosenParentWithoutChampionAndAfterAChampionSwitch() {
        Node cross = leaf("cross",2,1), other = leaf("repeat");
        PolicySpecR27 parent = spec(op("add",cross,other)), child = spec(other);
        ReplayDatasetR27 data = ReplayDatasetR27.synthetic(1400,956,null).planted(.95,482);
        try (FeatureCacheR27 f = new FeatureCacheR27(data);
             EvolutionLoopR27 loop = new EvolutionLoopR27(new EvolutionLoopR27.Config(),f,null,()->0L)) {
            double expected = 2.327525036053808;
            assertNull(loop.champion);
            assertEquals(expected,loop.pruneContribution(parent,child,0),1e-12);
            assertEquals(Double.POSITIVE_INFINITY,loop.pruneContribution(child,0),0);
            for (Node unrelated : Arrays.asList(leaf("gap",2),leaf("trans1"))) {
                EvolutionLoopR27.Member champion = new EvolutionLoopR27.Member();
                champion.spec = spec(unrelated);
                champion.trace = loop.context().selectTrace(champion.spec,1);
                loop.population.add(champion);
                loop.champion = champion.spec;
                assertEquals(expected,loop.pruneContribution(parent,child,0),1e-12);
            }
            PruneStudyR24 study = new PruneStudyR24(parent,loop.context());
            assertEquals(expected,study.lossIncreaseWithout(child,0),1e-12);
            assertEquals(expected,study.lossIncreaseWithout(child,0),1e-12);
            assertEquals(1,((Map<?,?>)study.report().get("measurements")).size());
            PolicySpecR27 chosen = MutationOpsR27.mutate(parent,"M_PRUNE",new StatsR27.SplitMix(6),null,study);
            assertNotNull(chosen);
            assertEquals(cross,chosen.ast);
            assertTrue(chosen.meta.reason.contains("lockedTemperature"));
            assertEquals("SUBMITTED",study.report().get("state"));
            assertEquals(2,((Map<?,?>)study.report().get("measurements")).size());
            assertEquals(Double.POSITIVE_INFINITY,study.lossIncreaseWithout(child,1),0);
            assertEquals(Double.POSITIVE_INFINITY,study.lossIncreaseWithout(child.withUpdater(.1,.1,child.meta),0),0);
            System.out.println("R24_N06 "+JsonR27.write(study.report()));
        }
    }

    @Test public void conditionalValuesAndNestedContextAreExactlyTheProgramsThatWereCompared() {
        Node left=leaf("freq",1,32),right=leaf("freq",1,128);
        for (Node ast : Arrays.asList(condition(left,right),condition(right,left),
                op("mix",.5,left,right),op("neg",condition(left,right)))) {
            boolean nested = ast.op.equals("neg");
            Node want = nested ? op("neg",right) : right;
            Set<Node> compared = new LinkedHashSet<>();
            PolicySpecR27 chosen = MutationOpsR27.mutate(spec(ast),"M_PRUNE",new StatsR27.SplitMix(6),
                    null,(c,i)->{compared.add(c.ast);return c.ast.equals(want) ? -.17 : .34;});
            assertNotNull(chosen);
            assertEquals(new HashSet<>(Arrays.asList(nested ? op("neg",left) : left,want)),compared);
            assertEquals(want,chosen.ast);
        }
        assertNull(MutationOpsR27.mutate(spec(left),"M_PRUNE",new StatsR27.SplitMix(6),null,(c,i)->0));
        PolicySpecR27 p = spec(condition(left,right));
        assertNull(MutationOpsR27.mutate(p,"M_PRUNE",new StatsR27.SplitMix(6),null,null));
        for (double invalid : new double[]{.01,Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY})
            assertNull(MutationOpsR27.mutate(p,"M_PRUNE",new StatsR27.SplitMix(6),null,(c,i)->invalid));
    }

    @SuppressWarnings("unchecked")
    @Test public void exactMeasuredRemovalReachesTheDevelopmentReplayAfterRestart() {
        ReplayDatasetR27 d = ReplayDatasetR27.synthetic(1400,956,null).planted(.95,482);
        Node armA = leaf("cross",2,1), armB = leaf("repeat");
        PolicySpecR27 parent = spec(op("if",leaf("repeat"),constant(.1),armB,armA));
        EvolutionLoopR27.Config cfg = new EvolutionLoopR27.Config();
        cfg.births=1; cfg.minPerFamily=0; cfg.mutationShare=1;
        cfg.expertShare=cfg.crossoverShare=cfg.fusionShare=0;
        R27BirthGateTest.Recorder sink = new R27BirthGateTest.Recorder();
        try (FeatureCacheR27 cache = new FeatureCacheR27(d)) {
            EvolutionLoopR27 loop = new EvolutionLoopR27(cfg,cache,sink,()->0L);
            try {
                loop.generation=2;
                Arrays.fill(loop.opWeights,0);
                loop.opWeights[Arrays.asList(MutationOpsR27.OPS).indexOf("M_PRUNE")]=1;
                EvolutionLoopR27.Member source = new EvolutionLoopR27.Member();
                source.spec=parent; source.tau=1; source.island="PRUNE_CONTROL";
                loop.population.add(source);
                loop.step();
                loop.step();
                String persisted=loop.snapshot();
                Map<?,?> checkpoint=(Map<?,?>)JsonR27.parse(persisted);
                Map<String,Object> stats=(Map<String,Object>)checkpoint.get("genStats");
                Map<?,?> studies=(Map<?,?>)stats.get("pairedPruningR24");
                assertNotNull(studies);
                Map<?,?> result=(Map<?,?>)studies.values().iterator().next();
                assertEquals("SUBMITTED",result.get("state"));
                Map<?,?> chosen=(Map<?,?>)((Map<?,?>)result.get("measurements")).get(result.get("selected"));
                assertEquals(3L,chosen.get("kept"));
                String hash=(String)chosen.get("child");
                assertEquals(spec(armA).policyHash(),hash);
                loop.close();
                loop=EvolutionLoopR27.restore(persisted,cfg,cache,sink,()->0L);
                loop.step();
                assertTrue(sink.events.contains("P|"+hash+"|BORN"));
                loop.step();
                Map<?,?> replayed=(Map<?,?>)((Map<?,?>)JsonR27.parse(loop.snapshot())).get("genStats");
                List<?> rows=(List<?>)replayed.get("pairedPruneReplayR24");
                assertNotNull(rows);
                assertEquals(1,rows.size());
                Map<?,?> consumed=(Map<?,?>)rows.get(0);
                assertEquals(hash,consumed.get("child"));
                assertEquals(chosen.get("paired"),consumed.get("replayed"));
                assertEquals(chosen.get("logLossChild"),consumed.get("selectionLogLoss"));
                stats.remove("pairedPruningR24");
                try (EvolutionLoopR27 corrupt=EvolutionLoopR27.restore(JsonR27.write(checkpoint),cfg,cache,sink,()->0L)) {
                    corrupt.step();
                    assertTrue(sink.events.contains("P|"+hash+"|REJECTED"));
                }
                System.out.println("R24_N07 "+JsonR27.write(consumed));
            } finally { loop.close(); }
        }
    }

    @Test public void zeroStepLearnerChangesLaterProbabilitiesButIsNeverANewStructure() {
        PolicySpecR27 parent=spec(leaf("freq",1,32));
        PolicySpecR27 child=MutationOpsR27.mutate(parent,"M_UPDATER",new StatsR27.SplitMix(23),null,null);
        assertNotNull(child);
        assertTrue(child.lr>0 && child.forget>0);
        assertEquals(parent.ast,child.ast);
        assertFalse(MutationOpsR27.structural(child.meta.operator));
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(640,113,null);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d)) {
            ReplayEvaluatorR27.Trace p=ReplayEvaluatorR27.run(parent,cache,d.draws,1,0,d.size());
            ReplayEvaluatorR27.Trace q=ReplayEvaluatorR27.run(child,cache,d.draws,1,0,d.size());
            assertEquals(p.pActual[1],q.pActual[1],0);
            assertNotEquals(p.pActual[2],q.pActual[2],0);
        }
    }
}
