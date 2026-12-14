package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.strategyv2.ImprovementStoreR31.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;
import static org.junit.Assert.*;

/** Local control rows only. Exercise the real SQL, callbacks and evidence readout
 * without creating a qualifying process, a certificate or any formal action. */
@RunWith(AndroidJUnit4.class)
public final class ChampionPairR24AndroidTest {
    static final long BASE=1_788_000_000_000L;
    static Map<String,Object> map(Object... pairs){
        Map<String,Object> m=new LinkedHashMap<>();
        for(int i=0;i<pairs.length;i+=2)m.put((String)pairs[i],pairs[i+1]);
        return m;
    }
    static Map<String,Object> arm(int window){
        PolicySpecR27 policy=new PolicySpecR27(PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",1,window)),
                1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                new PolicySpecR27.Meta("I01","GENERATE",Collections.emptyList(),0,9,"fixture"));
        return map("spec",policy.fullJson(),"tau",1.0,"kind","MAIN","seed",0L);
    }
    static Map<String,Object> selection(){
        return map("protocol",ImprovementStoreR31.VERSION,"sourceCommit",BuildConfig.SOURCE_COMMIT_R26,
                "semanticAbi",FrozenConfirmationR30.currentSemantics(),"datasetHash",sha256("fixture"),
                "generation",3,"trainThrough",1600L,"selectedFrom",1601L,"selectedThrough",2700L,
                "confirmFrom",2880L,"confirmThrough",3599L,"snapshotThrough",3600L,"block",4L,
                "confirmBeginIndex",1440L,"confirmEndIndex",2160L,"selectionStateSha256",sha256("fixture snapshot"));
    }
    static FrozenConfirmationR30.Task task(int w,int previous){
        return FrozenConfirmationR30.Task.parse(JsonR27.write(map("dataset",sha256("fixture"),"sourceCommit",
                BuildConfig.SOURCE_COMMIT_R26,"generation",3,"block",4,"from",1440,"to",2160,"frozenAt",BASE,
                "champion",arm(w),"previous",previous==0?null:arm(previous),"selectionProcessR31",selection(),
                "researchSemanticHash",FrozenConfirmationR30.currentSemantics())));
    }
    static String scalar(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(sql,c.moveToFirst());return c.getString(0);}
    }
    static long count(SQLiteDatabase db,String table){
        return Long.parseLong(scalar(db,"SELECT count(*) FROM "+table));
    }
    static void tx(SQLiteDatabase db,Runnable work){
        db.beginTransaction();try{work.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static void execute(SQLiteDatabase db,String op,ResearchWriteQueueR27.Batch batch){
        tx(db,()->{
            try{ResearchWriteQueueR27.execute(db,batch,op);}
            catch(RuntimeException bad){throw bad;}
            catch(Exception e){throw new AssertionError(e);}
        });
    }
    static void draw(SQLiteDatabase db,String issue,long opened,long known){
        db.execSQL("INSERT INTO draws VALUES(?,?,?,0,1,2,3,4,5,6,7,8,9,10)",new Object[]{issue,opened,known});
    }
    static SQLiteDatabase open(){
        return createFixtureR24(SQLiteDatabase.create(null));
    }
    static SQLiteDatabase createFixtureR24(SQLiteDatabase db){
        ChampionPairR24.install(db);
        for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_live_shadow(")
                ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_live_frozen("))db.execSQL(sql);
        db.execSQL("CREATE TABLE r27_eprocess(policy_hash TEXT,global_index INTEGER,state TEXT)");
        db.execSQL("CREATE TABLE r30_live_source_revision(singleton INTEGER,generation INTEGER)");
        db.execSQL("INSERT INTO r30_live_source_revision VALUES(1,1)");
        db.execSQL(ResearchSchemaR30R1.DDL[0]);db.execSQL(ResearchSchemaR30R1.DDL[1]);
        db.execSQL("CREATE TABLE r27_history_import(issue TEXT,ordinal INTEGER,numbers TEXT,status TEXT)");
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,first_seen_at INTEGER,dirty INTEGER,"
                +"n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
        tx(db,()->ResearchSourceJournalR31.ensureSchemaR31(db));
        for(String sql:DDL)db.execSQL(sql);
        for(String sql:sourceGuardsR31(db))db.execSQL(sql);
        tx(db,()->seedWithinMigrationR31(db));
        assertTrue(ready(db));
        draw(db,"202609100410",BASE-1200,BASE-1100);
        return db;
    }
    static long setup(SQLiteDatabase db){
        tx(db,()->registerWithin(db,task(128,32),BASE));
        assertEquals(scalar(db,"SELECT group_concat(result) FROM "+ChampionPairR24.TABLE),1,count(db,"r31_improvement_registration"));
        return Long.parseLong(scalar(db,"SELECT window_from FROM r31_improvement_registration"));
    }
    @Test public void attemptsAreReadBackAndConflictsDoNotReplaceTheRegisteredPair(){
        try(SQLiteDatabase db=open()){
            tx(db,()->{registerWithin(db,task(128,0),BASE);registerWithin(db,task(128,128),BASE);});
            assertEquals(0,count(db,"r31_improvement_registration"));
            db.beginTransaction();
            try{registerWithin(db,task(128,32),BASE);}finally{db.endTransaction();}
            assertEquals(0,count(db,"r31_improvement_registration"));
            long from=setup(db);
            String hash=scalar(db,"SELECT registration_hash FROM r31_improvement_registration");
            tx(db,()->{
                registerWithin(db,task(128,32),BASE);
                registerWithin(db,task(128,32),BASE+1);
                registerWithin(db,task(512,32),BASE+2);
            });
            assertEquals(scalar(db,"SELECT group_concat(result) FROM "+ChampionPairR24.TABLE),1,count(db,"r31_improvement_registration"));
            assertEquals(hash,scalar(db,"SELECT registration_hash FROM r31_improvement_registration"));
            for(String status:Arrays.asList("NO_PREVIOUS_CHAMPION","IDENTICAL_POLICY","REGISTERED","EXACT_RETRY",
                    "PACKET_ALREADY_REGISTERED","SEGMENT_OCCUPIED"))
                assertEquals(status,1,count(db,ChampionPairR24.TABLE+" WHERE result='"+status+"'"));
            assertTrue(report(db).containsKey("recentChampionObservations"));
            assertEquals(Boolean.FALSE,report(db).get("eligibleForQ06"));
            assertEquals(0,from%WINDOW);
        }
    }
    static ResearchWriteQueueR27.Batch freeze(SQLiteDatabase db,List<LiveShadowsR27.Shadow> arms,long target,String hash){
        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        for(LiveShadowsR27.Shadow arm:arms){
            guardArm(batch,arm,hash,target);
            appendFreezeCost(db,batch,arm.id,target,400);
            double[] p=new double[10];Arrays.fill(p,.1);
            batch.add("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,-1,0)",arm.id,target,
                    TargetIssueResolver.fromSequenceOrdinalSU1(target),1,StoreR27.pack(p),1,2,3,1,BASE+1000,BASE+55000);
        }
        return batch;
    }
    @Test public void routeChecksBothArmsAndLateGuardRollsBackOriginalsAndCost(){
        try(SQLiteDatabase db=open()){
            long from=setup(db);
            draw(db,TargetIssueResolver.fromSequenceOrdinalSU1(from-1),BASE-100,BASE-99);
            assertEquals(2,reservedObserverSlots(db));
            assertTrue(routePair(db,(op,batch)->execute(db,op,batch)));
            assertFalse(routePair(db,(op,batch)->fail("duplicate roster")));
            List<LiveShadowsR27.Shadow> arms=LiveShadowsR27.shadows(db,LiveShadowsR27.PAIR_STATES);
            assertEquals(2,arms.size());
            assertEquals(0,count(db,"r27_eprocess"));
            String hash=pairSnapshot(db,arms,from);assertNotNull(hash);
            Collections.reverse(arms);assertEquals(hash,pairSnapshot(db,arms,from));
            assertNull(pairSnapshot(db,arms.subList(0,1),from));
            assertNull(pairSnapshot(db,Arrays.asList(arms.get(0),arms.get(0)),from));
            assertNull(pairSnapshot(db,arms,from-1));
            assertNotNull(pairSnapshot(db,arms,from+WINDOW-1));
            assertNull(pairSnapshot(db,arms,from+WINDOW));
            LiveShadowsR27.Shadow one=arms.get(0);String status=one.status,abi=one.semanticAbi;
            one.status="ACTIVE";assertNull(pairSnapshot(db,arms,from));one.status=status;
            one.semanticAbi="wrong";assertNull(pairSnapshot(db,arms,from));one.semanticAbi=abi;
            double prior=one.tau;one.tau=prior*.99;assertNull(pairSnapshot(db,arms,from));one.tau=prior;
            ResearchWriteQueueR27.Batch failed=freeze(db,arms,from,hash);
            failed.guardAfter(tx->{assertEquals(2,count(tx,"r31_improvement_cost"));return -1;});
            assertThrows(IllegalStateException.class,()->execute(db,"OBSERVE_PAIR_FREEZE",failed));
            assertEquals(0,count(db,"r31_improvement_cost"));assertEquals(0,count(db,"r27_live_frozen"));
            ResearchWriteQueueR27.Batch raced=freeze(db,arms,from,hash);
            db.execSQL("UPDATE r27_live_shadow SET status='EXPIRED' WHERE policy_hash=?",new Object[]{one.id});
            assertThrows(IllegalStateException.class,()->execute(db,"OBSERVE_PAIR_FREEZE",raced));
            db.execSQL("UPDATE r27_live_shadow SET status=? WHERE policy_hash=?",new Object[]{status,one.id});
            ResearchWriteQueueR27.Batch valid=freeze(db,arms,from,hash);
            execute(db,"OBSERVE_PAIR_FREEZE",valid);
            assertEquals(2,count(db,"r31_improvement_cost"));assertEquals(2,count(db,"r27_live_frozen"));
            assertThrows(IllegalStateException.class,()->execute(db,"OBSERVE_PAIR_FREEZE",valid));
            for(LiveShadowsR27.Shadow row:arms)assertEquals(freezeHash(db,row.id,from),
                    scalar(db,"SELECT freeze_hash FROM r31_improvement_cost WHERE policy_hash='"+row.id+"'"));
            draw(db,TargetIssueResolver.fromSequenceOrdinalSU1(from+WINDOW-1),BASE+55000,BASE+55555);
            assertEquals(0,reservedObserverSlots(db));
            assertTrue(routePair(db,(op,batch)->execute(db,op,batch)));
            assertEquals(2,count(db,"r27_live_shadow WHERE status='"+PAIR_RETIRED+"'"));
            assertEquals(0,count(db,"r27_eprocess"));
        }
    }
    @Test public void sourceCorrectionsAndUnavailableClocksCannotLookLikeNewEvidence(){
        assertNull(ChampionPairR24.observationTime(10,10,10,15,15));
        assertEquals("RESULT_KNOWN_BEFORE_OPEN",ChampionPairR24.observationTime(10,9,10,15,15));
        assertEquals("OUTCOME_CLOCK_AFTER_OBSERVATION",ChampionPairR24.observationTime(10,16,16,16,15));
        assertEquals("ORIGINAL_NOT_SETTLED",ChampionPairR24.observationTime(10,10,0,15,15));
        assertEquals("SETTLED_BEFORE_KNOWN",ChampionPairR24.observationTime(10,11,10,15,15));
        assertEquals("SETTLED_BEFORE_KNOWN",ChampionPairR24.observationTime(10,11,12,10,15));
        assertEquals("SETTLEMENT_AFTER_OBSERVATION",ChampionPairR24.observationTime(10,10,16,15,15));
        assertEquals("SETTLEMENT_AFTER_OBSERVATION",ChampionPairR24.observationTime(10,10,14,16,15));
        assertEquals(-1,LiveShadowsR27.measuredPairCpu(-1,10));
        assertEquals(-1,LiveShadowsR27.measuredPairCpu(20,10));
        assertEquals(5,LiveShadowsR27.measuredPairCpu(10,15));
        try(SQLiteDatabase db=open()){
            // The initial source row is journal entry one.
            assertEquals(1L,ChampionPairR24.fence(db));
            Map<String,Object> value=map("sourceFenceR24",1L,"windowFrom",1440L,"windowTo",2159L,
                    "comparisonScope",ChampionPairR24.SCOPE);
            String add="INSERT INTO r31_source_event(source_name,operation,old_ordinal,new_ordinal,member_set,recorded_at)"
                    +" VALUES('DRAWS',";
            db.execSQL(add+"'INSERT',NULL,2160,NULL,1)");
            db.execSQL(add+"'UPDATE',20,21,NULL,2)");
            assertEquals(0,ChampionPairR24.correction(db,1,1440,2159));
            db.execSQL(add+"'UPDATE',1440,2160,NULL,3)");
            db.execSQL("INSERT INTO r31_source_member VALUES('a','REPLACE',2159)");
            db.execSQL(add+"'IMPORT_REPLACE',NULL,NULL,'a',4)");
            assertEquals(4,ChampionPairR24.correction(db,1,1440,2159));
            assertEquals(5,ChampionPairR24.correction(db,4,1440,2159));
            assertEquals(-1,ChampionPairR24.correction(db,6,1440,2159));
            Map<String,Object> out=map("status","VERIFIED");ChampionPairR24.project(db,out,value);
            assertEquals("VERIFIED",out.get("recordedStatus"));
            assertEquals("INVALIDATED_SOURCE_EVENT",out.get("status"));
            assertEquals(Boolean.FALSE,out.get("eligibleForQ06"));assertEquals(4L,out.get("invalidatingEventSeq"));
            db.execSQL("DROP TRIGGER r31_pin_draw_known_at_update");
            assertEquals(-1,ChampionPairR24.fence(db));
            out=map("status","VERIFIED");ChampionPairR24.project(db,out,map("windowFrom",1440L,"windowTo",2159L));
            assertEquals("UNVERIFIED_SOURCE_HISTORY",out.get("status"));
        }
    }
    @Test public void ignoredSubscriptionOrSecondArmAndChangedHeadCannotReportSuccess(){
        try(SQLiteDatabase db=open()){
            long from=setup(db);
            draw(db,TargetIssueResolver.fromSequenceOrdinalSU1(from-2),BASE-500,BASE-499);
            assertThrows(IllegalStateException.class,()->routePair(db,(op,b)->{
                draw(db,TargetIssueResolver.fromSequenceOrdinalSU1(from-1),BASE-400,BASE-399);
                execute(db,op,b);
            }));
            String second=scalar(db,"SELECT child_runtime_id FROM r31_improvement_registration");
            db.execSQL("CREATE TRIGGER omit_one BEFORE INSERT ON r27_live_shadow WHEN NEW.policy_hash='"+
                    second+"' BEGIN SELECT RAISE(IGNORE); END");
            assertThrows(IllegalStateException.class,()->routePair(db,(op,b)->execute(db,op,b)));
            assertEquals(0,count(db,"r27_live_shadow"));
            db.execSQL("DROP TRIGGER omit_one");
            assertTrue(routePair(db,(op,b)->execute(db,op,b)));
            List<LiveShadowsR27.Shadow> rows=LiveShadowsR27.shadows(db,LiveShadowsR27.PAIR_STATES);
            String hash=pairSnapshot(db,rows,from);assertNotNull(hash);
            db.execSQL("CREATE TRIGGER omit_second BEFORE INSERT ON r27_live_frozen WHEN NEW.policy_hash='"+
                    second+"' BEGIN SELECT RAISE(IGNORE); END");
            assertThrows(IllegalStateException.class,()->execute(db,"OBSERVE_PAIR_FREEZE",freeze(db,rows,from,hash)));
            assertEquals(0,count(db,"r27_live_frozen"));assertEquals(0,count(db,"r31_improvement_cost"));
        }
    }
    static Prepared compute(SQLiteDatabase db,long at){
        return prepareAt(db,scalar(db,"SELECT segment_key FROM r31_improvement_registration"),
                scalar(db,"SELECT registration_json FROM r31_improvement_registration"),
                scalar(db,"SELECT registration_hash FROM r31_improvement_registration"),at);
    }
    @Test public void allCalendarRowsRecalculatedAndOneLateCorrectionWithdrawsClaim(){
        try(SQLiteDatabase db=open()){
            long from=setup(db);
            String p=scalar(db,"SELECT parent_runtime_id FROM r31_improvement_registration");
            String c=scalar(db,"SELECT child_runtime_id FROM r31_improvement_registration");
            long after=BASE+60_000L*(WINDOW+1);
            double[] vector=new double[10];Arrays.fill(vector,.1);
            byte[] probabilities=StoreR27.pack(vector);
            tx(db,()->{
                for(int k=0;k<WINDOW;k++){
                    long target=from+k,at=BASE+60_000L*(k+1);
                    String issue=TargetIssueResolver.fromSequenceOrdinalSU1(target);
                    draw(db,issue,at,at+25);
                    for(String id:Arrays.asList(p,c)){
                        db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,?,?)",
                                new Object[]{id,target,issue,1,probabilities,id.equals(p)?4:1,2,3,1,
                                        at-40_000,at,id.equals(p)?0:1,at+50});
                        db.execSQL("INSERT INTO r31_improvement_cost VALUES(?,?,?,?,?)",
                                new Object[]{id,target,id.equals(p)?200:100,freezeHash(db,id,target),at-39_990});
                    }
                }
            });
            Prepared complete=compute(db,after);
            assertTrue(complete.claim,complete.claim.contains("\"validPairedOpportunities\":720"));
            assertTrue(complete.claim.contains("\"parentCpuNanos\":144000"));
            assertTrue(complete.claim.contains("\"childCpuNanos\":72000"));
            assertTrue(complete.claim.contains("\"eligibleForQ06\":false"));
            assertTrue(complete.claim.contains("\"genealogicalImprovementVerified\":false"));
            assertTrue(complete.claim.contains("\"formalAuthorityChanged\":false"));
            db.beginTransaction();
            try{
                db.execSQL("UPDATE r27_live_frozen SET hit=1 WHERE target_ordinal=? AND policy_hash=?",new Object[]{from,p});
                db.execSQL("UPDATE r27_live_frozen SET settled_at=1 WHERE target_ordinal=? AND policy_hash=?",new Object[]{from+1,c});
                db.execSQL("UPDATE draws SET first_seen_at=open_time-1 WHERE issue=?",
                        new Object[]{TargetIssueResolver.fromSequenceOrdinalSU1(from+2)});
                db.execSQL("DELETE FROM r27_live_frozen WHERE target_ordinal=? AND policy_hash=?",new Object[]{from+3,c});
                Prepared invalid=compute(db,after);
                assertNotEquals(complete.evidence,invalid.evidence);
                assertTrue(invalid.claim,invalid.claim.contains("\"validPairedOpportunities\":716"));
                for(String failure:Arrays.asList("SETTLEMENT_ORIGINAL_CONFLICT","SETTLED_BEFORE_KNOWN",
                        "RESULT_KNOWN_BEFORE_OPEN","MISSING_DUAL_ARM_ORIGINAL"))
                    assertTrue(failure,invalid.claim.contains("\""+failure+"\":1"));
                assertFalse(invalid.claim.contains("\"status\":\"VERIFIED\""));
            }finally{db.endTransaction();}
            assertFalse(advance(db,(op,b)->fail("No later head")));
            draw(db,TargetIssueResolver.fromSequenceOrdinalSU1(from+WINDOW),after,after+1);
            assertTrue(advance(db,(op,b)->execute(db,op,b)));
            assertFalse(advance(db,(op,b)->fail("Duplicate claim")));
            assertEquals(complete.evidence,scalar(db,"SELECT evidence_hash FROM r31_improvement_claim"));
            db.execSQL("UPDATE draws SET first_seen_at=first_seen_at+500 WHERE issue=?",
                    new Object[]{TargetIssueResolver.fromSequenceOrdinalSU1(from)});
            assertTrue(report(db).toString(),report(db).toString().contains("INVALIDATED_SOURCE_EVENT"));
            assertEquals(1,count(db,"r31_improvement_claim"));
        }
    }
}
