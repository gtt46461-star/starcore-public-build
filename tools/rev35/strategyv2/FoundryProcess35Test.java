package com.ethk3.novaonepro.strategyv2;

import android.content.ContextWrapper;
import androidx.test.core.app.ApplicationProvider;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Four independent SDK 34 host processes share an isolated, real SQLite directory.
 * No database or journal file is copied over a newer generation.
 */
public final class FoundryProcess35Test {
    private static String scalar(DbStore store,String query){
        try(var c=store.readable().rawQuery(query,null)){
            assertTrue(query,c.moveToFirst());String result=c.getString(0);assertFalse(c.moveToNext());return result;
        }
    }
    private static void verify(DbStore store,int generation,int attempts){
        assertEquals("ok",scalar(store,"PRAGMA integrity_check"));
        try(var c=store.readable().rawQuery("PRAGMA foreign_key_check",null)){assertFalse(c.moveToFirst());}
        assertEquals(""+generation,scalar(store,"SELECT generation FROM su1_burst_checkpoint"));
        assertEquals("1",scalar(store,"SELECT count(*) FROM su1_campaign WHERE status='RUNNING' AND kind='LIVE_REFRESH'"));
        assertEquals(""+attempts,scalar(store,"SELECT count(*) FROM su1_search_attempt"));
        assertEquals(""+attempts,scalar(store,"SELECT count(*) FROM su1_research_knowledge"));
        assertEquals("0",scalar(store,"SELECT count(*) FROM su1_certificate"));
        assertEquals("0",scalar(store,"SELECT count(*) FROM trades"));
        assertEquals(scalar(store,"SELECT state_hash FROM su1_burst_checkpoint"),
                HashingSU1.text(scalar(store,"SELECT cursor_json FROM su1_burst_checkpoint")));
    }
    @Test public void oneStepInNewProcess()throws Exception{
        File parent=new File(System.getenv("R35_FOUNDRY_DIRECTORY")).getCanonicalFile();
        assertTrue(parent.isDirectory()&&parent.getPath().matches("/tmp/r35-foundry-[A-Za-z0-9]{8}"));
        // This directory survives the per-process Robolectric data root. Give StatFs
        // the bytes reported by its own filesystem so the real backup guard runs.
        var space=Files.getFileStore(parent.toPath());
        int block=org.robolectric.shadows.ShadowStatFs.BLOCK_SIZE;
        org.robolectric.shadows.ShadowStatFs.registerStats(parent,
                Math.toIntExact(Math.min(Integer.MAX_VALUE,space.getTotalSpace()/block)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,space.getUnallocatedSpace()/block)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,space.getUsableSpace()/block)));
        long available=new android.os.StatFs(parent.getPath()).getAvailableBytes();
        System.out.println("R35_FOUNDRY_STORAGE parentAvailable="+available);
        assertTrue(available>0);
        int step=Integer.parseInt(System.getenv("R35_FOUNDRY_STEP"));
        assertTrue(step>=0&&step<=3);assertNull(DatabaseCoordinator.peek());
        var target=new ContextWrapper(ApplicationProvider.getApplicationContext()){
            @Override public File getCacheDir(){return parent;}
        };
        var app=new R26RuntimeDeviceTest.Sandbox(target,"r26-synthetic-process");
        var dbFile=app.getDatabasePath(AppConfig.DB_NAME).getCanonicalFile();
        assertEquals(step>0,dbFile.isFile());
        var token=parent.toPath().resolve("frozen.txt");
        DbStore store=new DbStore(app);
        try{
            assertEquals(dbFile,new File(store.readable().getPath()).getCanonicalFile());
            if(step==0)CampaignStart35AndroidTest.prepareHistory(store);
            else verify(store,Math.min(2,step-1),step==3?1:0);
            if(step==1){
                var newer=new Models.Draw();
                newer.issue=TargetIssueResolver.fromSequenceOrdinalSU1(
                        TargetIssueResolver.sequenceOrdinalSU1(store.getLatestDraw().issue)+1);
                newer.openTime=StageClock.due(newer.issue);newer.fetchTime=newer.openTime+200;
                newer.numbers=new int[]{1,2,3,4,5,6,7,8,9,10};
                assertEquals(1,store.saveDraws(List.of(newer)));
            }
            if(WriterHoldFaultsR31.deferResearch())R344B05CheckpointNativeTest.drainWriter(store);
            RuntimeCoordinatorR26.bindBackgroundClaim(R343TypedRuleDonorAndroidTest.claim(store,"r35-process-"+step));
            try(var state=CampaignStateSU1.open(store)){
                assertNotNull(state);
                String binding=state.campaign+" "+state.datasetBlob+" "+state.through;
                assertEquals(4840,state.foundry.valEnd);
                if(step==0){
                    assertFalse(Files.exists(token));
                    Files.writeString(token,binding,java.nio.file.StandardOpenOption.CREATE_NEW);
                    assertEquals(0L,state.foundry.replayPositionR35());
                }else{
                    assertEquals(Files.readString(token),binding);
                    assertEquals(state.through+1,TargetIssueResolver.sequenceOrdinalSU1(store.getLatestDraw().issue));
                }
                String before=scalar(store,"SELECT state_hash FROM su1_burst_checkpoint");
                long from=state.foundry.replayPositionR35();
                if(step==1){
                    assertEquals(0L,from);
                    assertThrows(BudgetTokenSU1.Yield.class,()->state.foundry.next(new BudgetTokenSU1(60000,179,null)));
                    assertTrue(state.foundry.replayPositionR35()>0);
                    assertTrue(state.checkpoint(null));
                }else if(step==2){
                    assertTrue(from>0);
                    var a=state.foundry.next(new BudgetTokenSU1(60000,100000000,null));
                    assertNotNull(a);assertTrue(state.checkpoint(a));
                    assertEquals(a.detail,scalar(store,"SELECT detail FROM su1_search_attempt"));
                    assertEquals(a.result,scalar(store,"SELECT result FROM su1_research_knowledge"));
                    assertFalse(state.checkpoint(a));
                }else if(step==3){
                    assertEquals(0L,from);assertEquals(1,state.foundry.index);
                    assertEquals("REJECTED",scalar(store,"SELECT result FROM su1_search_attempt"));
                    assertTrue(scalar(store,"SELECT detail FROM su1_search_attempt").contains("SCOUT_UPPER_BELOW025"));
                    assertEquals(0,state.foundry.evaluated);
                    assertFalse(state.checkpoint(null));
                }
                String after=scalar(store,"SELECT state_hash FROM su1_burst_checkpoint");
                assertEquals(step==0||step==3,before.equals(after));
                verify(store,Math.min(2,step),step>=2?1:0);
                System.out.println("R35_FOUNDRY_NEW_PROCESS step="+step+" pid="+ProcessHandle.current().pid()+
                        " binding="+binding+" before="+before+" after="+after+
                        " from="+from+" to="+state.foundry.replayPositionR35()+" integrity=ok");
            }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
        }finally{store.close();}
    }
}
