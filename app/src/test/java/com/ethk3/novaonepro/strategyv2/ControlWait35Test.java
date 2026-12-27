package com.ethk3.novaonepro.strategyv2;

import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ControlWait35Test {
    @Test public void noIncompleteChallengerCanConsumeTheOnlyBlock(){
        var loop=R30EvolutionConfirmIntegrationTest.evolution();
        try(var cache=loop.context().cache;var owned=loop){
            loop.cfg.nullControl=true;
            loop.i00Champion=loop.champion;loop.i00Tau=1;
            loop.stepHoldout();
            assertNull("premature freeze with missing shuffled control",loop.pendingConfirmation);
            loop.stepRecord();
            assertEquals("WAIT_SHUFFLED_CONTROL",((Map<?,?>)loop.lastRecord.get("holdout")).get("reason"));
            loop.nullEvolution.champion=loop.champion;loop.nullEvolution.lastSeed=14;loop.nullEvolution.championTau=1;
            loop.i00Champion=null;
            loop.stepHoldout();
            assertNull("premature freeze with missing naive control",loop.pendingConfirmation);
            loop.stepRecord();
            assertEquals("WAIT_I00_CONTROL",((Map<?,?>)loop.lastRecord.get("holdout")).get("reason"));
            loop.i00Champion=loop.champion;
            loop.stepHoldout();assertNotNull(loop.pendingConfirmation);
            var task=loop.pendingConfirmation;
            assertEquals(0,loop.ledger().exposures(task.block));
            assertNotNull(task.nullPolicy);assertNotNull(task.i00);
            var result=FrozenConfirmationR30.evaluate(task,loop.context(),loop.ledger(),
                    new R30EvolutionConfirmIntegrationTest.MemoryEvidence());
            assertEquals(1,loop.ledger().exposures(task.block));
            assertEquals(Boolean.FALSE,result.report.get("verified"));
            assertEquals(0.,((Number)result.report.get("pairedLcbVsI00")).doubleValue(),0.);
        }
    }
}
