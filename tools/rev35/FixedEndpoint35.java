package com.ethk3.novaonepro;
import static org.junit.Assert.*;
import android.database.sqlite.SQLiteDatabase;
import android.database.DatabaseUtils;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.*;
/** Destructive fault injection is confined to the copied test fixture.
 * Modes 0..5 cover nominal, delayed settlement, SQLite abort, missing pair,
 * champion mismatch and an illegally late capture. No production grants.
 */
public final class FixedEndpoint35 {
    private FixedEndpoint35(){}
    private static final String P=FixedResearchWindowR932.PAIR,W=FixedResearchWindowR932.WINDOW,
            STAT=FixedWindowStatisticsR932.TABLE,B=ResearchGatePlanR967.CP4_BINDING;
    static int n(SQLiteDatabase db,String table){
        return (int)DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+table,null);
    }
    static String endpoint(SQLiteDatabase db){
        String issue=FindingWorkR24.read(db,"SELECT DISTINCT last_issue FROM "+W+" LIMIT 1");
        assertTrue(TargetIssueResolver.isValid(issue));
        assertEquals(2,n(db,W+" WHERE window_no=1 AND planned_n=120 AND last_issue='"+issue+"'"));
        return issue;
    }
    static void verify(SQLiteDatabase db,int paid,int ok,int paused){
        System.out.println("EDGE "+n(db,P+" WHERE candidate_hit>=0")+" paid; "+n(db,W+" WHERE state='PASS'")+" complete");
        assertEquals(paid,n(db,P+" WHERE candidate_hit IN (0,1) AND champion_hit IN(0,1) AND settled_at>frozen_at"));
        assertEquals(ok,n(db,W+" WHERE state='PASS'"));
        assertEquals(2-ok-paused,n(db,W+" WHERE state='OPEN'"));
        assertEquals(paused,n(db,W+" WHERE state='PAUSED_CAPTURE'"));
        assertEquals(ok+paused,n(db,STAT));
        assertEquals(2,n(db,B));
        assertEquals(0,n(db,"trades"));
        assertEquals(0,n(db,ResearchPlatformStoreR929.TABLE_CERTIFICATE+" WHERE state='ACTIVE'"));
        try(var c=db.rawQuery("SELECT w.window_id,w.result_hash,s.result_hash,s.metrics_json FROM "+W+" w JOIN "+STAT+" s ON s.window_id=w.window_id",null)){
            while(c.moveToNext()){
                assertEquals(c.getString(1),c.getString(2));
                assertEquals(c.getString(2),V51ChecksumEngine.sha256(c.getString(3)));
                assertTrue(c.getString(3).contains("\"certificate_authority\":false"));
            }
        }
    }
    public static void execute(DbStore store,int mode){
        SQLiteDatabase db=store.readable();
        assertTrue(mode>=0&&mode<=5);
        String issue=endpoint(db),target=TargetIssueResolver.next(issue).targetIssue;
        assertEquals(240,n(db,P));
        verify(db,216,0,0);
        FixedResearchWindowR932.advanceBoundaryR35(store,issue,target);
        verify(db,216,0,0);
        Models.Draw draw=OriginalGateR24AndroidTest.outcome(issue,StageClock.due(issue));
        assertEquals(1,ClockedHistoryR35.save(store,List.of(draw)));

        FixedResearchWindowR932.advanceBoundaryR35(store,issue,TargetIssueResolver.next(target).targetIssue);
        verify(db,216,0,0);
        if(mode==1) {
            FixedResearchWindowR932.advanceBoundaryR35(store,issue,target);
            verify(db,238,0,0);
            return;
        }
        new SettlementEngine().settleFastByLatestDraw(store,store.getLatestDraw());
        var t=SettlementTaskStoreR36.terminal(store,issue);
        assertNotNull(t);assertEquals(SettlementTaskStoreR36.COMPLETED,t.status);
        if(mode==5){
            db.execSQL("UPDATE "+P+" SET frozen_at=? WHERE target_issue=?",new Object[]{draw.openTime,issue});
            try{FixedResearchWindowR932.advanceBoundaryR35(store,issue,target);fail("postdraw pair");}
            catch(IllegalStateException err){System.out.println("LATE "+err);}
            verify(db,238,0,0);
            return;
        }
        if(mode==2){
            db.execSQL("CREATE TEMP TRIGGER test_r35_tx BEFORE UPDATE OF candidate_hit ON "+P
                    +" WHEN NEW.target_issue='"+issue+"' BEGIN SELECT RAISE(ABORT,'TEST_ATOMIC_PAIR'); END");
            try{FixedResearchWindowR932.advanceBoundaryR35(store,issue,target);fail("expected abort");}
            catch(IllegalStateException err){System.out.println("ABORT "+err);}
            verify(db,238,0,0);
            return;
        }
        if(mode==3){
            db.execSQL("DELETE FROM "+P+" WHERE rowid=(SELECT rowid FROM "+P+" WHERE target_issue='"+issue+"' ORDER BY window_id LIMIT 1)");
        }
        if(mode==4){
            db.execSQL("UPDATE "+P+" SET champion_prediction_hash='missing' WHERE rowid=(SELECT rowid FROM "+P+" WHERE target_issue='"+issue+"' ORDER BY window_id LIMIT 1)");
        }
        long before=System.currentTimeMillis();
        FixedResearchWindowR932.advanceBoundaryR35(store,issue,target);
        System.out.println("EDGE_ADVANCE_MS "+(System.currentTimeMillis()-before));
        verify(db,mode>=3?239:240,mode>=3?1:2,mode==3?1:0);
    }
    public static void restart(DbStore store,int mode){
        SQLiteDatabase db=store.readable();String issue=endpoint(db),target=TargetIssueResolver.next(issue).targetIssue;
        if(mode==5){
            verify(db,238,0,0);
            try{FixedResearchWindowR932.advanceBoundaryR35(store,issue,target);fail("postdraw retry");}
            catch(IllegalStateException err){System.out.println("LATE_RETRY "+err);}
            verify(db,238,0,0);return;
        }
        if(mode==1||mode==2){
            verify(db,238,0,0);
            if(mode==1)new SettlementEngine().settleFastByLatestDraw(store,store.getLatestDraw());
        }
        FixedResearchWindowR932.advanceBoundaryR35(store,issue,target);
        verify(db,mode>=3?239:240,mode>=3?1:2,mode==3?1:0);
        try(var c=db.rawQuery("SELECT window_id,candidate_key FROM "+W+" WHERE state='PASS'",null)){
            while(c.moveToNext()){
                var first=ObservationGenerationR932.of(db,c.getString(1),c.getString(0),1);
                var next=ObservationGenerationR932.next(db,c.getString(1),2,target);
                assertEquals(first.generation,next.generation);
                assertEquals(first.claim,next.claim);assertEquals(2,next.stage);
                assertEquals(target,ResearchEvaluationRunR967.nextEvaluation(c.getString(1),issue));
            }
        }
        int count=n(db,FamilyHistoryR24.CUT);
        String signed=FindingWorkR24.read(db,"SELECT group_concat(result_hash,';') FROM "+STAT);
        FixedResearchWindowR932.advanceBoundaryR35(store,issue,target);
        assertEquals(signed,FindingWorkR24.read(db,"SELECT group_concat(result_hash,';') FROM "+STAT));
        assertEquals(count,n(db,FamilyHistoryR24.CUT));
        assertEquals(0,n(db,"draws WHERE issue='"+target+"'"));
    }
}
