package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;

public final class EvaluationRunR24Test {
    @Test public void registrationUsesTheOriginalUpdateCounter() {
        assertTrue(ResearchEvaluationRunR967.validEndpointR24(360,360,0));
        assertTrue(ResearchEvaluationRunR967.validEndpointR24(360,480,120));
        assertTrue(ResearchEvaluationRunR967.validEndpointR24(360,481,121));
        for(long[] c:new long[][]{{360,479,119},{360,480,0},{360,480,480},{360,359,-1},
                {0,120,121},{-1,119,120},{Long.MAX_VALUE,Long.MIN_VALUE,1}}){
            assertFalse(ResearchEvaluationRunR967.validEndpointR24(c[0],c[1],c[2]));
        }
    }

    @Test public void oldEvenEvaluationCalendarRemainsDistinctFromEveryIssueAcrossMidnight() {
        String previous="algorithm:"+ResearchEvaluationRunR967.LEGACY_PREFIX+"a";
        String current="algorithm:"+ResearchEvaluationRunR967.PREFIX+"b";
        assertEquals("202612130002",ResearchEvaluationRunR967.nextEvaluation(previous,"202612121440"));
        assertEquals("202612130001",ResearchEvaluationRunR967.nextEvaluation(current,"202612121440"));
        assertFalse(ResearchEvaluationRunR967.eligibleEvaluation(previous,"202612130001"));
        assertFalse(ResearchEvaluationRunR967.eligibleEvaluation(current,"202612130000"));
        assertEquals("202612130240",ResearchEvaluationRunR967.endpoint(current,"202612121440",241));
        assertEquals("202612130480",ResearchEvaluationRunR967.endpoint(previous,"202612121440",241));
    }
}
