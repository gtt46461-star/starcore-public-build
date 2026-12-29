package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** A killed live search must reopen the same immutable draw boundary before its first score. */
public final class CampaignStart35AndroidTest {
    private static String text(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){
            assertTrue(sql,c.moveToFirst());return c.getString(0);
        }
    }
    static void prepareHistory(DbStore store)throws Exception{
        long until=System.nanoTime()+1800000000000L;
        var owner=store.coordinatorForResearchR952();
        while(!ResearchSchemaCoordinatorR926.ensureToReady(owner,8)){
            assertTrue(ResearchSchemaCoordinatorR926.summary(),System.nanoTime()<until);
            android.os.SystemClock.sleep(15);
        }
        var migration=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                "R35_SYNTHETIC_AUDIT_SETUP");
        owner.runAtomicWriteOrThrowF01(migration,w->{
            RuntimeSchemaR26.ensure(w);SchemaR27.ensure(w);
            R31FixtureSchemaOwners.installSu1WithinWriterR31(w);return 0;
        });
        long base=TargetIssueResolver.sequenceOrdinalSU1("202610220001");
        var history=new ArrayList<Models.Draw>();
        for(int i=0;i<4840;i++){
            var draw=new Models.Draw();
            draw.issue=TargetIssueResolver.fromSequenceOrdinalSU1(base+i);
            draw.openTime=StageClock.due(draw.issue);draw.fetchTime=draw.openTime+200;draw.numbers=new int[10];
            for(int j=0;j<10;j++)draw.numbers[j]=1+(j*3+i%7+i*i)%10;
            history.add(draw);
            if(history.size()==64||i==4839){
                assertEquals(history.size(),store.saveDraws(history));history.clear();
            }
        }
    }
    private static String burst(SQLiteDatabase db){
        return text(db,"SELECT count(*)||'/'||coalesce(max(generation),-1)||'/'||"+
                "coalesce(max(state_hash),'-')||'/'||(SELECT count(*) FROM su1_search_attempt)||'/'||"+
                "(SELECT count(*) FROM su1_campaign WHERE kind='LIVE_REFRESH' AND status='RUNNING') FROM su1_burst_checkpoint");
    }
    @Test public void firstResearchCursorAndCampaignAreAtomicAcrossANewerDraw()throws Exception{
        var app=new R26RuntimeDeviceTest.Sandbox(ApplicationProvider.getApplicationContext());
        DbStore store=new DbStore(app);
        try{
            prepareHistory(store);
            var owner=store.coordinatorForResearchR952();
            var edit=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                    "R35_SYNTHETIC_FOUNDRY_FAULT");
            if(WriterHoldFaultsR31.deferResearch())R344B05CheckpointNativeTest.drainWriter(store);
            var claim=R343TypedRuleDonorAndroidTest.claim(store,"r35-test-start");
            RuntimeCoordinatorR26.bindBackgroundClaim(claim);
            String campaign,dataset,original,initial;
            long through;
            try{
                String empty=burst(store.readable());
                String blobs=text(store.readable(),"SELECT count(*) FROM su1_blob");
                owner.runAtomicWriteOrThrowF01(edit,w->{
                    w.execSQL("CREATE TRIGGER test_r35_interrupt BEFORE INSERT ON su1_burst_checkpoint "+
                            "BEGIN SELECT RAISE(ABORT,'R35_TEST_CURSOR_WRITE_LOST'); END");return 0;
                });
                boolean refused=false;
                try(var unused=CampaignStateSU1.open(store)){assertNotNull(unused);}
                catch(RuntimeException error){
                    Throwable cause=error;
                    while(cause!=null&&!String.valueOf(cause.getMessage()).contains("R35_TEST_CURSOR_WRITE_LOST"))
                        cause=cause.getCause();
                    if(cause==null)throw error;
                    refused=true;
                }finally{
                    owner.runAtomicWriteOrThrowF01(edit,w->{w.execSQL("DROP TRIGGER test_r35_interrupt");return 0;});
                }
                String after=burst(store.readable());
                System.out.println("R35_FOUNDRY_START_FAULT refused="+refused+" before="+empty+" after="+after);
                assertEquals("aborted initial checkpoint must leave no running campaign",empty,after);
                assertTrue(refused);
                assertEquals(blobs,text(store.readable(),"SELECT count(*) FROM su1_blob"));
                if(WriterHoldFaultsR31.deferResearch())R344B05CheckpointNativeTest.drainWriter(store);
                try(var first=CampaignStateSU1.open(store)){
                    assertNotNull(first);campaign=first.campaign;through=first.through;dataset=first.datasetBlob;
                    original=first.foundry.checkpoint();
                    initial=burst(store.readable());
                    assertTrue(initial,initial.startsWith("1/0/")&&initial.endsWith("/0/1"));
                    assertEquals(dataset,text(store.readable(),"SELECT dataset_hash FROM su1_burst_checkpoint"));
                    var preempt=new BudgetTokenSU1(60000,10000,()->true);
                    assertThrows(BudgetTokenSU1.Yield.class,()->first.foundry.next(preempt));
                    assertFalse(first.checkpoint(null));
                    assertEquals("preemption cannot take credit",initial,burst(store.readable()));
                }
            }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
            store.close();store=new DbStore(app);
            var newer=new Models.Draw();
            newer.issue=TargetIssueResolver.fromSequenceOrdinalSU1(
                    TargetIssueResolver.sequenceOrdinalSU1(store.getLatestDraw().issue)+1);
            newer.openTime=StageClock.due(newer.issue);newer.fetchTime=newer.openTime+200;
            newer.numbers=new int[]{1,2,3,4,5,6,7,8,9,10};
            assertEquals(1,store.saveDraws(List.of(newer)));
            if(WriterHoldFaultsR31.deferResearch())R344B05CheckpointNativeTest.drainWriter(store);
            RuntimeCoordinatorR26.bindBackgroundClaim(R343TypedRuleDonorAndroidTest.claim(store,"r35-test-resume"));
            try{
                String partial;
                long moved;
                try(var same=CampaignStateSU1.open(store)){
                    assertNotNull(same);
                    assertEquals(campaign,same.campaign);assertEquals(dataset,same.datasetBlob);
                    assertEquals(through,same.through);assertEquals(original,same.foundry.checkpoint());
                    assertEquals(initial,burst(store.readable()));
                    var budget=new BudgetTokenSU1(60000,179,null);
                    assertThrows(BudgetTokenSU1.Yield.class,()->same.foundry.next(budget));
                    moved=same.foundry.replayPositionR35();
                    assertTrue(moved>0L);
                    assertTrue(same.checkpoint(null));
                    partial=burst(store.readable());
                    assertTrue(partial,partial.startsWith("1/1/")&&partial.endsWith("/0/1"));
                    assertFalse(same.checkpoint(null));
                    assertEquals(partial,burst(store.readable()));
                }
                String completedCursor;
                int evaluated;
                try(var resumed=CampaignStateSU1.open(store);var stale=CampaignStateSU1.open(store)){
                    assertEquals(moved,resumed.foundry.replayPositionR35());
                    assertEquals(dataset,resumed.datasetBlob);
                    var a=resumed.foundry.next(new BudgetTokenSU1(60000,100000000,null));
                    assertNotNull(a);
                    assertTrue(resumed.checkpoint(a));
                    assertFalse(resumed.checkpoint(a));
                    String result=text(store.readable(),"SELECT result FROM su1_search_attempt");
                    String detail=text(store.readable(),"SELECT detail FROM su1_search_attempt");
                    assertEquals(a.result,result);
                    assertEquals(a.detail,detail);
                    assertEquals(a.genome.key(),text(store.readable(),"SELECT genome_key FROM su1_search_attempt"));
                    assertEquals(a.result,text(store.readable(),"SELECT result FROM su1_research_knowledge"));
                    System.out.println("R35_FOUNDRY_ATTEMPT result="+result+" detail="+detail);
                    if("REJECTED".equals(result)){
                        assertTrue(detail,detail.contains("SCOUT_UPPER_BELOW025"));
                        assertTrue(a.scoutActions>=32);
                        assertNull(a.ranked);
                        evaluated=0;
                    }else{
                        assertEquals("EVALUATED",result);
                        assertNotNull(a.ranked);
                        evaluated=1;
                    }
                    assertEquals(evaluated,resumed.foundry.evaluated);
                    completedCursor=resumed.foundry.checkpoint();
                    String committed=burst(store.readable());
                    assertTrue(committed,committed.startsWith("1/2/")&&committed.endsWith("/1/1"));
                    var budget=new BudgetTokenSU1(60000,179,null);
                    assertThrows(BudgetTokenSU1.Yield.class,()->stale.foundry.next(budget));
                    assertTrue(stale.foundry.replayPositionR35()>moved);
                    try{stale.checkpoint(null);fail("stale cursor replaced completed attempt");}
                    catch(RuntimeException rejected){
                        Throwable cause=rejected;
                        while(cause!=null&&!String.valueOf(cause.getMessage()).contains("SU1_CHECKPOINT_CAS"))
                            cause=cause.getCause();
                        if(cause==null)throw rejected;
                    }
                    assertEquals(committed,burst(store.readable()));
                    assertEquals("1",text(store.readable(),"SELECT count(*) FROM su1_research_knowledge"));
                    assertEquals("0",text(store.readable(),"SELECT count(*) FROM su1_certificate"));
                    assertEquals("0",text(store.readable(),"SELECT count(*) FROM trades"));
                    System.out.println("R35_FOUNDRY_START_RESUME same="+campaign+" through="+through+
                            " newer="+newer.issue+" rows="+moved+" initial="+initial+" partial="+partial+
                            " completed="+committed+" staleRefused=true");
                }
                String prior=burst(store.readable());
                var after=store.coordinatorForResearchR952();
                after.runAtomicWriteOrThrowF01(edit,w->{
                    w.execSQL("UPDATE su1_burst_checkpoint SET dataset_hash=? WHERE singleton=1",
                            new Object[]{HashingSU1.text("different synthetic history")});
                    return 0;
                });
                try(var unexpected=CampaignStateSU1.open(store)){fail("mixed cursor and dataset");}
                catch(IllegalStateException refused){assertEquals("SU1_CHECKPOINT_DATASET",refused.getMessage());}
                finally{
                    after.runAtomicWriteOrThrowF01(edit,w->{
                        w.execSQL("UPDATE su1_burst_checkpoint SET dataset_hash=? WHERE singleton=1",
                                new Object[]{dataset});
                        return 0;
                    });
                }
                assertEquals(prior,burst(store.readable()));
                try(var intact=CampaignStateSU1.open(store)){
                    assertEquals(campaign,intact.campaign);
                    assertEquals(evaluated,intact.foundry.evaluated);
                    assertEquals(completedCursor,intact.foundry.checkpoint());
                }
                System.out.println("R35_FOUNDRY_DATASET_REFUSED recovered="+prior);
            }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
        }finally{store.close();R26RuntimeDeviceTest.remove(app.root);}
    }
}
