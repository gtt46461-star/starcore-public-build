package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.ChampionPairR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.ImprovementStoreR31.*;
import static org.junit.Assert.*;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.File;
import java.util.Arrays;
import java.util.Map;
import org.junit.Test;

/** Head is beyond the whole 720 calendar. The child is missing only its final outcome. */
public final class ImprovementDebtR24AndroidTest {
    private static String child(SQLiteDatabase db){
        return scalar(db,"SELECT child_runtime_id FROM r31_improvement_registration");
    }
    private static long pending(SQLiteDatabase db,boolean omit) {
        long start=setup(db);
        String parent=scalar(db,"SELECT parent_runtime_id FROM r31_improvement_registration"),child=child(db);
        double[] vector=new double[10];Arrays.fill(vector,.1);
        byte[] p=StoreR27.pack(vector);
        tx(db,()->{
            for(int i=0;i<WINDOW;i++){
                long target=start+i,opened=BASE+60_000L*(i+1);
                String issue=TargetIssueResolver.fromSequenceOrdinalSU1(target);
                draw(db,issue,opened,opened+20);
                for(String id:Arrays.asList(parent,child)){
                    boolean last=i==WINDOW-1&&id.equals(child);
                    if(last&&omit)continue;
                    db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,?,?)",
                            new Object[]{id,target,issue,1,p,id.equals(parent)?4:1,2,3,1,
                                    opened-40000,opened,last?-1:id.equals(parent)?0:1,last?0L:opened+60});
                    db.execSQL("INSERT INTO r31_improvement_cost VALUES(?,?,?,?,?)",new Object[]{
                            id,target,id.equals(parent)?200:100,freezeHash(db,id,target),opened-39999});
                }
            }
            long after=BASE+60_000L*(WINDOW+1);
            draw(db,TargetIssueResolver.fromSequenceOrdinalSU1(start+WINDOW),after,after+40);
        });
        return start+WINDOW-1;
    }

    private static void deliver(SQLiteDatabase db,long target){
        db.execSQL("UPDATE r27_live_frozen SET hit=1,settled_at=? WHERE policy_hash=? AND target_ordinal=? AND hit=-1",
                new Object[]{BASE+WINDOW*60_000L+100,child(db),target});
    }

    private static boolean step(SQLiteDatabase db) {
        return advance(db,(op,b)->execute(db,op,b));
    }

    @Test public void restartAndLateLastSettlementCloseExactlyOneCalendar() throws Exception {
        File file=File.createTempFile("rs3-","test.db");
        try {
            long last;String id;
            try(SQLiteDatabase db=createFixtureR24(SQLiteDatabase.openOrCreateDatabase(file,null))){
                last=pending(db,false);id=scalar(db,"SELECT experiment_id FROM r31_improvement_registration");
                assertTrue(step(db));assertFalse(step(db));
                assertEquals(0,count(db,ImprovementDebtR24.CLAIM));
                assertEquals("1",scalar(db,"SELECT unsettled FROM "+ImprovementDebtR24.WAIT));
                assertTrue(Long.parseLong(scalar(db,"SELECT next_check FROM "+ImprovementDebtR24.WAIT))>0);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertFalse(step(db));
                tx(db,()->{deliver(db,last);deliver(db,last);});
                assertEquals("0",scalar(db,"SELECT next_check FROM "+ImprovementDebtR24.WAIT));
                assertTrue(step(db));assertFalse(step(db));
                assertEquals(0,count(db,ImprovementDebtR24.WAIT));assertEquals(1,count(db,ImprovementDebtR24.CLAIM));
                assertEquals(0,count(db,ImprovementDebtR24.LATE));
                assertEquals(1,count(db,"r31_improvement_registration"));assertEquals(0,count(db,"r27_eprocess"));
                assertEquals(id,scalar(db,"SELECT experiment_id FROM r31_improvement_registration"));
                String claim=scalar(db,"SELECT claim_json FROM "+ImprovementDebtR24.CLAIM);
                assertTrue(claim,claim.contains("\"validPairedOpportunities\":720"));
                assertTrue(claim.contains("\"eligibleForQ06\":false"));
                System.out.println("R24_RS3 fixture=true opportunities=720 dual=1440 wait=1 delivered=2 terminal=1 alpha=0");
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    @Test public void legacyProvisionalSurvivesAndAppendixCountsNoAdditionalSample() {
        try(SQLiteDatabase db=open()){
            long last=pending(db,false);
            Prepared before=compute(db,System.currentTimeMillis());
            String key=StatsR27.sha256(before.claim);
            db.execSQL("INSERT INTO "+ImprovementDebtR24.CLAIM+" VALUES(?,?,?,?,?,?,?)",
                    new Object[]{before.segment,before.claim,key,before.evidence,before.revision,before.frozenRevision,System.currentTimeMillis()});
            assertTrue(step(db));assertEquals(1,count(db,ImprovementDebtR24.WAIT));
            deliver(db,last);
            assertTrue(step(db));assertFalse(step(db));
            assertEquals(before.claim,scalar(db,"SELECT claim_json FROM "+ImprovementDebtR24.CLAIM));
            assertEquals(key,scalar(db,"SELECT prior_hash FROM "+ImprovementDebtR24.LATE));
            assertEquals(1,count(db,ImprovementDebtR24.LATE));assertEquals(0,count(db,ImprovementDebtR24.WAIT));
            String appendix=scalar(db,"SELECT claim_json FROM "+ImprovementDebtR24.LATE);
            assertTrue(appendix.contains("\"validPairedOpportunities\":720"));
            assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM "+ImprovementDebtR24.LATE));
            Map<String,Object> read=report(db);
            assertEquals(1L,read.get("sameSegmentAppendices"));
        }
    }

    @Test public void permanentlyMissingFreezeCannotBeAddedLater(){
        try(SQLiteDatabase db=open()){
            pending(db,true);
            assertTrue(step(db));assertFalse(step(db));
            assertEquals(0,count(db,ImprovementDebtR24.WAIT));
            String claim=scalar(db,"SELECT claim_json FROM "+ImprovementDebtR24.CLAIM);
            assertTrue(claim,claim.contains("\"MISSING_DUAL_ARM_ORIGINAL\":1"));
            assertTrue(claim,claim.contains("\"status\":\"PROVISIONAL\""));
        }
    }

    @Test public void waitingVersionRejectsAReplacedButStillWinningArm(){
        try(SQLiteDatabase db=open()){
            long last=pending(db,false);
            assertTrue(step(db));
            db.execSQL("UPDATE r27_live_frozen SET n3=10 WHERE policy_hash=? AND target_ordinal=?",
                    new Object[]{child(db),last});
            deliver(db,last);assertTrue(step(db));assertFalse(step(db));
            String claim=scalar(db,"SELECT claim_json FROM "+ImprovementDebtR24.CLAIM);
            assertTrue(claim,claim.contains("PAIRED_ORIGINAL_CHANGED_WHILE_WAITING"));
            assertTrue(claim.contains("\"status\":\"PROVISIONAL\""));
        }
    }
}
