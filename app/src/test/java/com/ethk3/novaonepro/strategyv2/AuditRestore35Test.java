package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.r952.StrictCanonicalJson;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** An old control may resume only its own search, seed and held-out phase. */
public final class AuditRestore35Test {
    private static final String SOURCE=HashingSU1.text("ordered synthetic audit source");
    private static final CampaignControlsSU1.Variant CONTROL=CampaignControlsSU1.Variant.NO_DIRECTOR;
    private static int[][] history(){
        int[][] raw=new int[4840][10];
        for(int i=0;i<raw.length;i++)for(int p=0;p<10;p++)raw[i][p]=1+(i+3*p)%10;
        return raw;
    }
    private static void rejects(int[][] raw,Map<String,Object> record){
        String wire=StrictCanonicalJson.writeContext(record);
        assertThrows(IllegalArgumentException.class,()->{
            try(var wrong=CampaignAuditSessionSU1.restore(raw,SOURCE,wire)){fail("accepted a mismatched audit");}
        });
    }
    @Test public void duplicateIsRetainedButNeverChargedForAReplay(){
        var raw=history();
        try(var first=new CampaignAuditSessionSU1(raw,SOURCE,CONTROL,77);
            var duplicate=new CampaignAuditSessionSU1(raw,SOURCE,CONTROL,77)){
            first.advanceForCheckpointR35(new BudgetTokenSU1(60000,100000000,null));
            String key=first.attempt.genome.key();
            assertTrue(first.costUnits>0);
            duplicate.foundry.restoreSeen(List.of(key));
            duplicate.advanceForCheckpointR35(new BudgetTokenSU1(60000,100000000,null));
            assertEquals(key,duplicate.attempt.genome.key());
            assertEquals("REJECTED",duplicate.attempt.result);
            assertEquals("SEMANTIC_DUPLICATE",StrictCanonicalJson.readContextObject(duplicate.attempt.detail).get("code"));
            assertNull(duplicate.attempt.ranked);
            assertEquals(0,duplicate.attempt.scoutActions);
            assertEquals(0,duplicate.foundry.evaluated);
            assertEquals(1L,duplicate.attempts);
            assertEquals(0L,duplicate.costUnits);
            try(var reopened=CampaignAuditSessionSU1.restore(raw,SOURCE,duplicate.checkpoint())){
                assertEquals(1L,reopened.attempts);
                assertEquals(0L,reopened.costUnits);
            }
        }
    }
    @Test public void searchCannotReopenAsSealedOrAlreadyDone(){
        var raw=history();
        try(var original=new CampaignAuditSessionSU1(raw,SOURCE,CONTROL,77)){
            var wire=original.checkpoint();
            var row=new TreeMap<>(StrictCanonicalJson.readContextObject(wire));
            row.put("phase","SEALED");rejects(raw,row);
            row.put("phase","DONE");row.put("report","{}");rejects(raw,row);
            row.put("phase","SEARCH");rejects(raw,row);
            row.remove("report");row.put("attempts",-1L);rejects(raw,row);
            row.put("attempts",0L);row.put("sealedCursor","");rejects(raw,row);
            try(var correct=CampaignAuditSessionSU1.restore(raw,SOURCE,wire)){
                assertEquals(wire,correct.checkpoint());
                assertThrows(IllegalStateException.class,correct::result);
            }
        }
    }
    @Test public void aDifferentSearchSeedOrAReenabledDirectorCannotBecomeTheControl(){
        var raw=history();
        try(var original=new CampaignAuditSessionSU1(raw,SOURCE,CONTROL,77)){
            var row=new TreeMap<>(StrictCanonicalJson.readContextObject(original.checkpoint()));
            for(long seed:new long[]{78,77}){
                try(var other=new StrategyFoundrySU1(Arrays.copyOf(raw,3400),original.dataset,seed,24,3)){
                    other.startRefresh(List.of());
                    other.director.enabled=seed==77;
                    row.put("session",other.checkpoint());
                    rejects(raw,row);
                }
            }
        }
    }
    @Test public void aPartialPassSurvivesButAnInterruptedScoreCannotEarnAnotherReceipt(){
        var raw=history();
        String partial;
        try(var session=new CampaignAuditSessionSU1(raw,SOURCE,CONTROL,77)){
            assertThrows(BudgetTokenSU1.Yield.class,()->session.advanceForCheckpointR35(new BudgetTokenSU1(60000,1,null)));
            assertEquals(0L,session.foundry.replayPositionR35());
            session.advanceForCheckpointR35(new BudgetTokenSU1(60000,179,null));
            assertTrue(session.foundry.replayPositionR35()>0);
            assertEquals(0L,session.attempts);
            partial=session.checkpoint();
        }
        try(var loaded=CampaignAuditSessionSU1.restore(raw,SOURCE,partial);
            var control=new CampaignAuditSessionSU1(raw,SOURCE,CONTROL,77)){
            assertEquals(partial,loaded.checkpoint());
            long prior=loaded.foundry.replayPositionR35();
            assertThrows(BudgetTokenSU1.Yield.class,()->loaded.advanceForCheckpointR35(new BudgetTokenSU1(60000,1,null)));
            assertEquals(prior,loaded.foundry.replayPositionR35());
            loaded.advanceForCheckpointR35(new BudgetTokenSU1(60000,100000000,null));
            control.advanceForCheckpointR35(new BudgetTokenSU1(60000,100000000,null));
            assertEquals(1L,loaded.attempts);assertEquals(control.attempts,loaded.attempts);
            assertEquals(control.foundry.checkpoint(),loaded.foundry.checkpoint());
            assertEquals(control.attempt.genome.key(),loaded.attempt.genome.key());
            assertEquals(control.attempt.result,loaded.attempt.result);
            assertEquals(control.costUnits,loaded.costUnits);
        }
    }
}
