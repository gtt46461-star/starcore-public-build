package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;

public final class BirthCostR24Test {
    private static PolicySpecR27 fixture(){
        return new PolicySpecR27(PolicyAstR27.op("zscore",PolicyAstR27.leaf("family",12)),
                1,PolicySpecR27.Rule.ALWAYS,0,1,1,true,.03,.01,
                IdeaFamilyR27.meta("I08","TEST",1,3,"cost fixture"));
    }

    @Test public void overBudgetDoesNotPublishAPartialScoreAndNextOwnerReadsFullResult(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(241,300,null);
        try(FeatureCacheR27 c=new FeatureCacheR27(d);FeatureCacheR27 fresh=new FeatureCacheR27(d)){
            BirthGateR27 gate=new BirthGateR27(c,300);
            gate.setCostLimitMs(0);
            BirthGateR27.Verdict v=gate.check(fixture());
            assertFalse(v.ok);
            assertEquals(v.detail,BirthGateR27.Reason.COST,v.reason);
            assertTrue(v.detail,v.detail.startsWith("predictMsPerPeriodLowerBound="));
            assertNull(v.signature);
            assertNull(v.behavior);
            // The cheap check runs before row zero for a strict zero budget.
            // A later unrestricted reader must be able to finish the very same private stream.
            assertArrayEquals(fresh.family(1,12),c.family(1,12),0.0);
            BirthCostR24.beforeFamilyRow();
            gate.setCostLimitMs(5000);
            BirthGateR27.Verdict complete=gate.check(fixture());
            assertTrue(complete.detail,complete.ok);
            assertNotNull(complete.signature);
            assertEquals(5.0,BirthGateR27.MAX_PREDICT_MS,0.0);
        }
    }

    @Test public void nestedCostsRestoreThePrecedingTokenAndDoNotLeakToReplay(){
        BudgetTokenSU1 token=new BudgetTokenSU1(60000,1000000,null);
        ExecutionBudgetR26.enter(token);
        try(BirthCostR24 outer=new BirthCostR24(300,0)){
            try(BirthCostR24 inner=new BirthCostR24(300,5000)){
                BirthCostR24.beforeFamilyRow();
                assertSame(token,ExecutionBudgetR26.current());
            }
            try{BirthCostR24.beforeFamilyRow();fail();}
            catch(BirthCostR24.Exceeded correct){assertTrue(correct.measuredLowerBound>0);}
        }finally{ExecutionBudgetR26.leave();}
        BirthCostR24.beforeFamilyRow();
    }
}
