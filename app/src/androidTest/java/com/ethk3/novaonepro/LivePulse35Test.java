package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;

/** Reproduce the live 25-row owner failure after certificate issuance at +2906 ms. */
public final class LivePulse35Test {
    @Test public void renewBeforeTheB05FenceWithoutChangingTheFixedDeadline(){
        long start=TimeSourceR811.monoNowMs(),wall=System.currentTimeMillis();
        var token=new AnalysisSingleFlightR36.CancellationToken(TARGET,start,start+2094);
        assertTrue(token.claimDurablePulse(wall,true));
        assertFalse(token.claimDurablePulse(wall,false));
        long until=R36AnalysisLeasePolicyR365.leaseUntil(wall,wall+2094);
        assertEquals(1047,until-wall);
        assertTrue("10s pulse cannot protect the +2906ms claim",token.claimDurablePulse(wall+700,false));
        assertFalse(token.claimDurablePulse(wall+700,false));
        assertTrue(token.claimDurablePulse(wall+701,true));
    }
    @Test public void theClaimTimeAlreadySpentInTheWriterIsNeverRegranted(){
        long mono=TimeSourceR811.monoNowMs(),wall=System.currentTimeMillis();
        var token=new AnalysisSingleFlightR36.CancellationToken(TARGET,mono,mono+5000);
        token.recordDurableClaimR35(wall,wall+620);
        assertTrue(token.claimDurablePulse(wall+310,false));
        token.recordDurableClaimR35(wall+400,wall+400);
        assertTrue(token.claimDurablePulse(wall+400,false));
    }
    @Test public void longLegacyLeaseStillCoalescesAndCommitCanForce(){
        long start=TimeSourceR811.monoNowMs(),wall=System.currentTimeMillis();
        var token=new AnalysisSingleFlightR36.CancellationToken(TARGET,start);
        assertTrue(token.claimDurablePulse(wall,true));
        assertFalse(token.claimDurablePulse(wall+9999,false));
        assertTrue(token.claimDurablePulse(wall+10000,false));
        assertTrue(token.claimDurablePulse(wall+10001,true));
    }
}
