package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.r952.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ResearchFeedbackCP12.*;
import static com.ethk3.novaonepro.FindingWorkR24.*;

/** CP12 owner transactions on a disposable research store, not natural data. */
@RunWith(AndroidJUnit4.class)
public final class FindingWorkR24AndroidTest {
    static final String LIFE=h("v3-life-r24"),FIRST="202608110001",END="202608140001";
    static long count(SQLiteDatabase db,String from){return Long.parseLong(read(db,"SELECT count(*) FROM "+from));}
    static String issue(int n){
        return TargetIssueResolver.fromSequenceOrdinalSU1(TargetIssueResolver.sequenceOrdinalSU1(FIRST)+n-1L);
    }
    static void tx(SQLiteDatabase db,Runnable changes){
        db.beginTransaction();try{changes.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static void schema(SQLiteDatabase db){
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
        db.execSQL("CREATE TABLE research_cp4_frozen_lifetime(lifetime_id TEXT PRIMARY KEY,last_issue TEXT)");
        db.execSQL("INSERT INTO research_cp4_frozen_lifetime VALUES(?,?)",new Object[]{LIFE,END});
        db.execSQL("CREATE TABLE research_cp4_window_binding(window_id TEXT PRIMARY KEY,lifetime_id)");
        db.execSQL("CREATE TABLE research_fixed_pair_r932(window_id TEXT,target_issue TEXT,candidate_hash TEXT,position INTEGER)");
        db.execSQL("CREATE TABLE research_fixed_window_r932(window_id TEXT PRIMARY KEY,structural_hash TEXT)");
        actionSchema(db);
    }
    static void actionSchema(SQLiteDatabase db){
        db.execSQL("CREATE TABLE r952_knowledge(knowledge_hash TEXT PRIMARY KEY,target_issue,candidate_id,kind,"
                +"payload_hash,created_at,payload,payload_format)");
        try{
            // Reuse the shipped SQL, including unique keys and the real work queue.
            java.lang.reflect.Field ddl=ResearchMigrationRegistryR952.class.getDeclaredField("CP4_DDL");
            ddl.setAccessible(true);
            for(String sql:(String[])ddl.get(null)){
                if(sql.matches("(?s)\\s*CREATE TABLE IF NOT EXISTS research_(projection_ack|finding|finding_evidence|action)_v2.*"))
                    db.execSQL(sql);
            }
            java.lang.reflect.Field cp8=ResearchMigrationRegistryR952.class.getDeclaredField("CP8_DDL");
            cp8.setAccessible(true);
            for(String sql:(String[])cp8.get(null))if(sql.contains("CREATE TABLE IF NOT EXISTS research_row_revision_v2("))db.execSQL(sql);
            java.lang.reflect.Method matrix=CanonicalSchemaCP12.class.getDeclaredMethod("installMatrix",SQLiteDatabase.class);
            matrix.setAccessible(true);matrix.invoke(null,db);
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
        ResearchTaskQueueR967.schema(db);ResearchFeedbackCP12.schemaCP12(db);FindingWorkR24.install(db);
    }
    static Source source(int n,int hit){
        Source x=new Source();x.issue=issue(n);x.hash=h("observation"+n);x.life=LIFE;x.key="algorithm:"+h("freeze");
        x.parent="learner";x.parentHash=h("structure");x.modelHash=h("model");x.alpha=h("alpha");
        x.window="test";x.fingerprint=h("receipt"+n);x.actual=hit==1?1:4;x.mask=7;x.p=.3;
        x.position=1;x.hit=hit;x.settlement=h("settlement"+n);x.label=h("R958_EVAL_LABEL|"+x.hash+'|'+x.settlement+'|'+x.actual);
        x.frozenAt=1_780_000_000_000L+n*60000L;
        return x;
    }
    static Finding finding(Source s,String kind,String episode,int n){
        Finding f=new Finding();f.kind=kind;f.episode=episode;
        f.id=h(ReleaseManifestR926.GAME_CODE+'|'+s.life+'|'+kind+'|'+episode+"|CP12");
        f.type=n>=20?"MUTATE":"HOLD";
        f.operator=primaryMutationOperatorCP12(kind,n,.18,.0,.2,null,false);
        f.reason=n>=20?"ENGINEERING_PROBE":"WAIT_SUPPORT";
        f.json="{\"n\":"+n+",\"kind\":\""+kind+"\",\"source\":\""+s.hash+"\"}";
        f.evidence=h(f.json);return finishProposal(s,f,"","","",Collections.emptyList());
    }
    static void commit(SQLiteDatabase db,Source s,Finding f){
        String result=h(s.fingerprint+f.evidence);
        tx(db,()->commitProjectionRowsCP12(db,s,Collections.singletonList(f),result));
    }
    static SQLiteDatabase open(){
        SQLiteDatabase db=SQLiteDatabase.create(null);tx(db,()->schema(db));return db;
    }
    @Test public void oneHundredTwentyTwiceAndFourLowSupportEpisodesDoNotStarveLaterEvents(){
        try(SQLiteDatabase db=open()){
            List<Observation> rows=new ArrayList<>();
            for(int n=1;n<=120;n++){
                Source s=source(n,n<=12?(n%3==0?1:0):1-n%2);
                rows.add(s.observation());
                Metrics m=Metrics.of(rows,s.key);
                List<Finding> findings=new ArrayList<>();
                for(Map.Entry<String,String> e:triggers(m,s.issue).entrySet())findings.add(finding(s,e.getKey(),e.getValue(),n));
                if(n==120){
                    assertEquals(.20,m.residualMean,1e-12);assertEquals(22./120,m.ece,1e-12);
                    assertEquals(2,findings.size());
                }
                String result=projectionResultHash(s,rows,m,findings);
                tx(db,()->commitProjectionRowsCP12(db,s,findings,result));
                tx(db,()->commitProjectionRowsCP12(db,s,findings,result));
                String ack=read(db,"SELECT result_hash FROM research_projection_ack_v2 WHERE source_hash=?",s.hash);
                assertEquals("ACK_AND_DISPOSITIONS_VERIFIED",verify(db,s.hash,s.issue,result,ack));
            }
            assertEquals(120,count(db,"research_formal_observation_cp12"));
            assertEquals(120,count(db,"research_projection_ack_v2"));assertEquals(120,count(db,ACK));
            assertEquals(4,count(db,EVENTS+" WHERE problem='LOSS_STREAK' AND reason='WAIT_SUPPORT'"));
            assertEquals(2,count(db,EVENTS+" WHERE issue='"+issue(120)+"'"));
            assertEquals(2,count(db,CHARGE));assertEquals(2,count(db,"research_action_v2 WHERE action_type='MUTATE'"));
            assertEquals(2,count(db,ResearchTaskQueueR967.TABLE+" WHERE kind='RESEARCH_ACTION'"));
            assertEquals(2,used(db,LIFE,"20260811"));
            assertEquals(0,count(db,"research_action_v2 WHERE child_id IS NOT NULL"));
        }
    }
    static class Scheduled{
        Source s;Finding f;
        Scheduled(int n){s=source(n,0);f=finding(s,"LOSS_STREAK",issue(n-1),n);}
        void commitTo(SQLiteDatabase db){commit(db,s,f);}
    }
    @Test public void waitsCrossMidnightWithoutBorrowingLabelsOrPermittingADuplicate()throws Exception{
        assertEquals("20260812",after(day(FIRST)));
        File file=File.createTempFile("r24-detections-",".db");
        Scheduled a=new Scheduled(32),b=new Scheduled(36),c=new Scheduled(40);
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                tx(db,()->schema(db));
                for(int n=20;n<=29;n+=3)new Scheduled(n).commitTo(db);
                a.commitTo(db);b.commitTo(db);c.commitTo(db);
                assertEquals(4,count(db,CHARGE));assertEquals(3,count(db,DEBT+" WHERE state='WAIT'"));
                assertNull(due(db,issue(1440)));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                String head=issue(1441);
                assertEquals(a.f.actionId,due(db,head));
                db.beginTransaction();
                try{assertTrue(resume(db,a.f.actionId,head,a.s,"",100));}finally{db.endTransaction();}
                assertEquals(4,count(db,CHARGE));
                assertEquals(a.f.actionId,due(db,head));
                tx(db,()->{
                    assertTrue(resume(db,a.f.actionId,head,a.s,"",101));
                    assertFalse(resume(db,a.f.actionId,head,a.s,"",102));
                    assertEquals(b.f.actionId,due(db,head));
                    b.s.fingerprint=h("changed");
                    assertTrue(resume(db,b.f.actionId,head,b.s,"",103));
                    assertTrue(resume(db,c.f.actionId,TargetIssueResolver.next(END).targetIssue,null,"",104));
                });
                for(String state:Arrays.asList("EXPIRED","QUARANTINE","RELEASED"))
                    assertEquals(1,count(db,DEBT+" WHERE state='"+state+"'"));
                assertEquals(1,used(db,LIFE,day(head)));assertEquals(4,used(db,LIFE,day(FIRST)));
                assertEquals(5,count(db,ResearchTaskQueueR967.TABLE));
                assertEquals(a.f.proposal,read(db,"SELECT proposal_json FROM research_action_v2 WHERE action_id=?",a.f.actionId));
                assertEquals(a.s.issue,read(db,"SELECT source_issue FROM research_action_input_boundary_cp12 WHERE action_id=?",
                        a.f.actionId));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void maturityLateObservationAndCrashBeforeAckLeaveNoOrphan(){
        try(SQLiteDatabase db=open()){
            Source low=source(11,0),mature=source(25,0),late=source(22,0);
            String episode=issue(10);
            commit(db,low,finding(low,"LOSS_STREAK",episode,11));
            Finding f=finding(mature,"LOSS_STREAK",episode,25);
            assertEquals(0,count(db,CHARGE));
            db.execSQL("CREATE TRIGGER fault_before_ack BEFORE INSERT ON research_projection_ack_v2"
                    +" BEGIN SELECT RAISE(IGNORE); END");
            assertThrows(IllegalStateException.class,()->commit(db,mature,f));
            for(String table:Arrays.asList("research_formal_observation_cp12",ACK,EVENTS,"research_finding_evidence_v2"))
                assertEquals(table,1,count(db,table));
            for(String table:Arrays.asList(CHARGE,"research_action_v2",ResearchTaskQueueR967.TABLE))assertEquals(0,count(db,table));
            db.execSQL("DROP TRIGGER fault_before_ack");
            db.execSQL("CREATE TRIGGER fault_disposition BEFORE INSERT ON "+EVENTS+" BEGIN SELECT RAISE(IGNORE); END");
            assertThrows(IllegalStateException.class,()->commit(db,mature,f));
            assertEquals(1,count(db,ACK));assertEquals(0,count(db,CHARGE));
            db.execSQL("DROP TRIGGER fault_disposition");
            commit(db,mature,f);commit(db,mature,f);
            commit(db,late,finding(late,"LOSS_STREAK",episode,22));
            assertEquals(1,count(db,CHARGE));assertEquals(3,count(db,EVENTS));
            assertEquals(1,count(db,EVENTS+" WHERE reason='LATE_EVIDENCE_ALREADY_ACTIVE' AND target=finding"));
            assertEquals(1,count(db,"research_finding_v2"));
            assertEquals(3,count(db,"research_finding_evidence_v2"));
            assertEquals("LEGACY_DISPOSITIONS_UNKNOWN",verify(db,h("no-proof"),issue(22),null,h("legacy")));
            assertThrows(IllegalStateException.class,()->verify(db,mature.hash,mature.issue,null,h("wrong")));
        }
    }
}
