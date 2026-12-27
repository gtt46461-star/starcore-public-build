package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public final class ControlSeats35Test {
    @Test public void samePipelinePublishesControlOnlyAfterActualReplay(){
        var d=ReplayDatasetR27.synthetic(5000,11,new int[]{700,1900}).planted(.4,5);
        try(var c=new FeatureCacheR27(d)){
            var s=SplitR27.of(d,null);
            var sequence=new NullEvolutionR27();
            var seed=18263541;
            String recorded=sequence.prepareR24(c,s,6,seed,26);
            assertNull(sequence.champion);
            sequence.resumeR24(c,s,6,seed,26,recorded);
            var data=sequence.json();
            var row=(Map<?,?>)data.get("lastGeneration");
            System.out.println("R35_NULL_PIPELINE "+JsonR27.write(data.get("receipts"))+" rejected="+row.get("rejectReasons")
                    +" candidates="+row.get("births")+" survivors="+sequence.survivors
                    +" boards="+JsonR27.write(row.get(BoardNominationR24.KEY)));
            Object growth=row.get(BoardGrowthR24.KEY);
            if(growth instanceof List)for(Object trial:(List<?>)growth){
                var t=(Map<?,?>)trial;
                System.out.println("R35_NULL_TRIAL "+t.get("domain")+" "+t.get("state")+" "+JsonR27.write(t.get("laws")));
            }
            assertEquals(false,data.get("canGrantREAL"));
            assertTrue(sequence.survivors>0);
            assertNotNull(sequence.champion);
            assertTrue(sequence.population.stream().anyMatch(p->p.spec.policyHash().equals(sequence.champion.policyHash())));
            assertFalse(PolicyContractR30.controlOnly(sequence.champion));
        }
    }
}
