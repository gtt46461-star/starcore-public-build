package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.OperatorBudgetR24Test.*;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public final class SourceOverlap35Test {
    @Test public void matrixAndLocalReceiptCannotVoteTwiceForTheSameExperiment()throws Exception{
        String parent=StatsR27.sha256("p"),child=StatsR27.sha256("c");
        for(boolean matrix:new boolean[]{false,true}){
            var local=costs();
            var source=evidence(matrix,256);
            var baseline=build(null,local,ORIGINAL,0);
            var stale=build(evidence(matrix,256,"stale-source"),local,ORIGINAL,0);
            assertArrayEquals(baseline.probabilities,stale.probabilities,0);
            assertNull(stale.record.get("sourceRun"));
            var active=build(source,local,ORIGINAL,0);
            assertFalse(Arrays.equals(baseline.probabilities,active.probabilities));
            String key=DevelopmentPairsR35.parentKey(List.of(parent));
            assertTrue(local.creditOperator("M_LEAF",key,child,DevelopmentPairsR35.WINDOW,.015,.001));
            for(int i=0;i<3;i++){
                var reopened=CreationBudgetR31.restore(JsonR27.parse(JsonR27.write(local.json())));
                assertFalse(reopened.creditOperator("M_LEAF",key,child,DevelopmentPairsR35.WINDOW,.015,.001));
                assertEquals(1,reopened.operatorSupport("M_LEAF"));
                assertArrayEquals(baseline.probabilities,build(source,reopened,ORIGINAL,0).probabilities,0);
            }
            for(int i=0;i<2;i++)local.creditOperator("M_LEAF",key,StatsR27.sha256("x"+i),DevelopmentPairsR35.WINDOW,.015,.001);
            double[] measured=build(null,local,ORIGINAL,0).probabilities;
            assertFalse(Arrays.equals(baseline.probabilities,measured));
            assertArrayEquals(measured,build(source,local,ORIGINAL,0).probabilities,0);
        }
    }
}
