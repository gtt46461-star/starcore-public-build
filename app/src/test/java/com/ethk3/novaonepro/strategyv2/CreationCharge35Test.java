package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public final class CreationCharge35Test {
    private static CreationBudgetR31 spent(){
        var b=new CreationBudgetR31(44,100,60);
        b.allocate(4,Arrays.asList("I01","I09"),null,null,4,1,0,true);
        assertTrue(b.reserveComparisonR24("I01",45));
        assertTrue(b.admit("I09",35));
        return b;
    }
    @Test public void coldGenerationCannotSpendTheSameUnitsAgain(){
        var b=CreationBudgetR31.restore(JsonR27.parse(JsonR27.write(spent().json())));
        b.allocate(4,Arrays.asList("I01","I09"),null,null,4,1,0,true);
        assertFalse("reopened generation received another full allowance",b.admit("I09",21));
        assertEquals(80,b.spentThisGeneration());
        assertTrue(b.admit("I09",20));assertEquals(100,b.spentThisGeneration());
        b.allocate(5,Arrays.asList("I01","I09"),null,null,4,1,0,true);
        assertEquals(0,b.spentThisGeneration());assertTrue(b.reserveComparisonR24("I01",45));
        assertEquals(145,b.total("costUnits"));
    }
    @Test public void standaloneResetAndOlderGenerationAreRejected(){
        var b=spent();assertThrows(IllegalStateException.class,b::beginGeneration);
        assertThrows(IllegalArgumentException.class,()->b.allocate(3,Arrays.asList("I01","I09"),null,null,4,1,0,true));
        assertEquals(80,b.spentThisGeneration());assertEquals(2,b.total("rounds"));
        b.allocate(4,Arrays.asList("I01","I09"),null,null,4,1,0,true);
        assertEquals(2,b.total("rounds"));assertEquals(45,b.studyCostR35());assertEquals(35,b.replayCostR35());
    }
    @Test public void legacyDebitCountsButCannotBeClaimedAsReplayed(){
        var state=spent().json();state.remove("chargesR35");
        assertThrows(IllegalArgumentException.class,()->CreationBudgetR31.restore(state));
        state.put("version","R31_CREATION_BUDGET_V1");
        var b=CreationBudgetR31.restore(state);assertEquals(80,b.legacyCostR35());
        assertFalse(b.admit("I09",21));assertTrue(b.admit("I09",12));
        assertEquals(12,b.replayCostR35());assertEquals(92,b.spentThisGeneration());
        b=CreationBudgetR31.restore(JsonR27.parse(JsonR27.write(b.json())));
        assertEquals(80,b.legacyCostR35());assertEquals(12,b.replayCostR35());
    }
    @Test public void exchangedStudyAndReplayTotalsDoNotAuthenticate(){
        var state=spent().json();Collections.swap((List<?>)state.get("chargesR35"),1,2);
        assertThrows(IllegalArgumentException.class,()->CreationBudgetR31.restore(state));
    }
    @Test public void damagedSpentValueCannotReleaseReservations(){
        var state=spent().json();state.put("spentThisGeneration",35L);
        assertThrows(IllegalArgumentException.class,()->CreationBudgetR31.restore(state));
    }
    @Test public void negativeAndOverCapacitySnapshotsAreInvalid(){
        for(long units:new long[]{-1,101}){
            var state=spent().json();state.put("spentThisGeneration",units);
            assertThrows(IllegalArgumentException.class,()->CreationBudgetR31.restore(state));
        }
    }
}
