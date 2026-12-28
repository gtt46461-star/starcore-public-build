package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;

/** Writer comparisons on a populated file, with the same +2906 ms claim as the live probe. */
public final class PulseFence35Test {
    static final String Q=DbHelper.TABLE_R36_ANALYSIS_REQUEST, WHO="owner35";
    static final AnalysisSingleFlightR36.Request R=request(TARGET,P+2800,P+60000);

    private static boolean pulse(SQLiteDatabase db,String owner,long offset) {
        return AnalysisRequestStoreR36.renewWithinR35(db,R,"FEATURES_DONE",owner,P+offset);
    }
    private static String receipt(SQLiteDatabase db) {
        return text(db,"SELECT lease_owner||'|'||lease_until||'|'||last_transition_at||'|'||last_stage FROM "+Q);
    }
    private static void prepare(SQLiteDatabase db) {
        SourceHistory35Test.seed(db,25);
        tx(db,()->{
            DbHelper.ensureR35Schema(db);
            DbHelper.ensureR36Schema(db);
            db.execSQL("INSERT INTO "+Q+"(target_issue,base_issue,status,generation,request_at,deadline_at,"
                    +"request_hash,lease_owner,lease_until,last_transition_at,last_stage)"
                    +" VALUES(?,?,'RUNNING',1,?,?,?,?,?,?,'ANALYSIS_RUNNING')",
                    new Object[]{TARGET,BASE,R.requestAt,R.deadlineAt,R.requestHash,WHO,P+3953,P+2906});
        });
    }
    @Test public void livePulseSurvivesRestartAndCannotReviveAnExpiredOwner()throws Exception{
        File f=File.createTempFile("pulse35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db);
                String original=receipt(db);
                assertThrows(IllegalStateException.class,()->pulse(db,WHO,3606));
                db.beginTransaction();
                try{
                    assertTrue(pulse(db,WHO,3606));
                    assertNotEquals(original,receipt(db));
                }finally{db.endTransaction();}
                assertEquals(original,receipt(db));
                tx(db,()->assertTrue(pulse(db,WHO,3606)));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                String committed=receipt(db);
                assertEquals(WHO+"|"+(P+4303)+"|"+(P+3606)+"|FEATURES_DONE",committed);
                assertEquals("25",text(db,"SELECT count(*) FROM draws"));
                tx(db,()->{
                    assertFalse(pulse(db,WHO,3605));
                    assertFalse(pulse(db,"replacement",4001));
                    assertFalse(pulse(db,WHO,4303));
                    assertFalse(pulse(db,WHO,5000));
                    assertEquals(committed,receipt(db));
                    assertEquals(R36AnalysisLeasePolicyR365.Decision.CLAIM_STALE_TAKEOVER,
                            R36AnalysisLeasePolicyR365.decide("RUNNING",1,R.requestHash,1,R.requestHash,
                                    WHO,"replacement",P+4303,0,P+4303,false,false));
                    db.execSQL("UPDATE "+Q+" SET lease_owner='replacement',lease_until=?,last_transition_at=?",
                            new Object[]{P+4652,P+4304});
                    assertFalse(pulse(db,WHO,4400));
                    assertTrue(pulse(db,"replacement",4400));
                });
                assertEquals("replacement|"+(P+4700)+"|"+(P+4400)+"|FEATURES_DONE",receipt(db));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void checkpointDuringSnapshotBridgesTheMeasured362And288msTail() throws Exception {
        File f=File.createTempFile("snapshot-span35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db);
                tx(db,()->{
                    // Controlled offsets. A short but valid lease after ranking has 530 ms left.
                    assertTrue(pulse(db,WHO,3940));
                    assertEquals(WHO+"|"+(P+4470)+"|"+(P+3940)+"|FEATURES_DONE",receipt(db));
                });
                db.beginTransaction();
                try{
                    // Previous path: 100 ms validation, 362 ms encode, 288 ms save, no renewals.
                    assertFalse(pulse(db,WHO,4690));
                }finally{db.endTransaction();}
                tx(db,()->{
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"SNAPSHOT_ACTIONS",WHO,P+4205));
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"BEFORE_PREPARED_RESULT_R34",WHO,P+4402));
                });
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertEquals(WHO+"|"+(P+4701)+"|"+(P+4402)+"|BEFORE_PREPARED_RESULT_R34",receipt(db));
                tx(db,()->{
                    assertFalse(pulse(db,"replacement",4689));
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"BEFORE_CANONICAL_COMMIT",WHO,P+4690));
                    assertFalse(pulse(db,WHO,4845));
                    assertFalse(pulse(db,WHO,5000));
                    assertEquals(WHO+"|"+(P+4845)+"|"+(P+4690)+"|BEFORE_CANONICAL_COMMIT",receipt(db));
                });
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void theRankSpanMustReachTheWriterBeforeTheShortLeaseExpires()throws Exception{
        File f=File.createTempFile("rank-span35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db);
                tx(db,()->{
                    // The owner previously made only an in-memory checkpoint while ranking.
                    assertFalse(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_1200_DONE",WHO,P+4310));
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_CHOICE_FROZEN",WHO,P+3650));
                });
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertEquals(WHO+"|"+(P+4325)+"|"+(P+3650)+"|ACTION_CHOICE_FROZEN",receipt(db));
                tx(db,()->{
                    assertFalse(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_1200_DONE","other",P+4310));
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_1200_DONE",WHO,P+4310));
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_GATE_DECIDED",WHO,P+4510));
                    assertFalse(AnalysisRequestStoreR36.renewWithinR35(db,R,"BEFORE_CANONICAL_COMMIT",WHO,P+4755));
                    assertFalse(AnalysisRequestStoreR36.renewWithinR35(db,R,"BEFORE_CANONICAL_COMMIT",WHO,P+5000));
                });
                assertEquals(WHO+"|"+(P+4755)+"|"+(P+4510)+"|ACTION_GATE_DECIDED",receipt(db));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void certificatePreparationAndChoiceWritesRespectTheShortGrant()throws Exception{
        File f=File.createTempFile("choice-midway35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db);
                tx(db,()->{
                    // Observed preflight and publication span in paired-12, about 666 ms.
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"PREDRAW_SUBSTEP_CERTIFICATE",WHO,P+3750));
                    assertEquals(WHO+"|"+(P+4375)+"|"+(P+3750)+"|PREDRAW_SUBSTEP_CERTIFICATE",receipt(db));
                });
                String original=receipt(db);
                tx(db,()->assertFalse(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_CHOICE_FROZEN",WHO,P+4416)));
                db.beginTransaction();
                try{
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_CHOICE_WRITE",WHO,P+4219));
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_CHOICE_WRITTEN",WHO,P+4415));
                }finally{db.endTransaction();}
                assertEquals(original,receipt(db));
                tx(db,()->{
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_CHOICE_WRITE",WHO,P+4219));
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_CHOICE_WRITTEN",WHO,P+4415));
                });
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                String persisted=receipt(db);
                assertEquals(WHO+"|"+(P+4707)+"|"+(P+4415)+"|ACTION_CHOICE_WRITTEN",persisted);
                tx(db,()->{
                    assertFalse(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_CHOICE_WRITE","new",P+4500));
                    assertFalse(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_CHOICE_WRITTEN",WHO,P+4707));
                    db.execSQL("INSERT INTO draws(issue,open_time) VALUES(?,?)",new Object[]{TARGET,P+60000});
                    assertFalse(AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_CHOICE_WRITE",WHO,P+4500));
                    assertEquals(persisted,receipt(db));
                });
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void aBoundOrDrawnTargetAndMixedOwnerIdentitiesRefuseRenewal()throws Exception{
        File f=File.createTempFile("pulse35-negative",".db");
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            prepare(db);
            for(String change:new String[]{"generation=2","request_hash='other'","status='RETRY_WAIT'",
                    "lease_owner='new'","base_issue='other'","request_at=request_at+1","deadline_at=deadline_at+1",
                    "lease_until=lease_until+0.5","lease_until="+(P+5001)}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+Q+" SET "+change);
                    String before=receipt(db);
                    assertFalse(change,pulse(db,WHO,3606));
                    assertEquals(before,receipt(db));
                }finally{db.endTransaction();}
            }
            db.beginTransaction();
            try{
                db.execSQL("INSERT INTO draws(issue,open_time) VALUES(?,?)",new Object[]{TARGET,P+60000});
                assertFalse(pulse(db,WHO,3606));
            }finally{db.endTransaction();}
            tx(db,()->{
                db.execSQL("INSERT INTO "+DbHelper.TABLE_R35_SHADOW_OBSERVATION
                        +"(target_issue,game_code,base_issue,position,n1,n2,n3,lane,decision_action,reject_code,"
                        +"bundle_hash,contract_hash,authorization_hash,record_hash,created_at) VALUES(?,"
                        +"'Binance1-PK10',?,1,1,2,3,'test','SHADOW','','b','c','a','r',?)",new Object[]{TARGET,BASE,P+3333});
                assertFalse(pulse(db,WHO,3606));
            });
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @SuppressWarnings("unchecked")
    private static DatabaseCoordinator.WriteCallable<Integer> ownerStep(String who,long offset,String step)throws Exception{
        var m=com.ethk3.novaonepro.strategyv2.Su1PreflightR24.class.getDeclaredMethod(
                "guardedR35",java.util.function.BiConsumer.class,String.class,DatabaseCoordinator.WriteCallable.class);
        m.setAccessible(true);
        java.util.function.BiConsumer<SQLiteDatabase,String> fence=(db,stage)->{
            if(!AnalysisRequestStoreR36.renewWithinR35(db,R,stage,who,P+offset))
                throw new IllegalStateException("LOST:"+stage);
        };
        DatabaseCoordinator.WriteCallable<Integer> write=db->{
            db.execSQL("INSERT INTO test_preflight VALUES(?)",new Object[]{step});
            return 1;
        };
        return (DatabaseCoordinator.WriteCallable<Integer>)m.invoke(null,fence,step,write);
    }

    private static void perform(SQLiteDatabase db,String who,long offset,String step)throws Exception{
        var writer=ownerStep(who,offset,step);
        db.beginTransaction();
        try{
            assertEquals(1,(int)writer.call(db));
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }

    @Test public void staleSu1WriterCannotLeaveARegistrationOrRefreshItsLease()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            prepare(db);
            db.execSQL("CREATE TABLE test_preflight(step TEXT PRIMARY KEY)");
            String initial=receipt(db);
            var rejected=ownerStep(WHO,3315,"SU1_REGISTERED");
            assertThrows(IllegalStateException.class,()->rejected.call(db));
            for(String who:new String[]{WHO,"different"}){
                long at=WHO.equals(who)?3953:3315;
                var error=assertThrows(IllegalStateException.class,()->perform(db,who,at,"SU1_REGISTERED"));
                assertEquals("LOST:SU1_REGISTERED",error.getMessage());
                assertEquals(initial,receipt(db));
                assertEquals("0",text(db,"SELECT count(*) FROM test_preflight"));
            }
            perform(db,WHO,3315,"SU1_REGISTERED");
            String registered=receipt(db);
            db.execSQL("INSERT INTO draws(issue,open_time) VALUES(?,?)",new Object[]{TARGET,P+60000});
            var stopped=assertThrows(IllegalStateException.class,()->perform(db,WHO,3930,"SU1_ORIGINAL_FROZEN"));
            assertEquals("LOST:SU1_ORIGINAL_FROZEN",stopped.getMessage());
            assertEquals(registered,receipt(db));
            assertEquals("SU1_REGISTERED",text(db,"SELECT step FROM test_preflight"));
        }
    }
    @Test public void originalSu1ChoiceBetweenRegistrationAndCapture()throws Exception{
        File f=File.createTempFile("pulse35-su1",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db);
                db.execSQL("CREATE TABLE test_preflight(step TEXT PRIMARY KEY)");
                // The two earlier SU1 transactions precede the R932 choice writer.
                // The final writer previously arrived after its grant expired.
                tx(db,()->assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"PREDRAW_SUBSTEP_CERTIFICATE",WHO,P+2960)));
                perform(db,WHO,3315,"SU1_REGISTERED");
                assertEquals(WHO+"|"+(P+4157)+"|"+(P+3315)+"|SU1_REGISTERED",receipt(db));
                perform(db,WHO,3930,"SU1_ORIGINAL_FROZEN");
                assertEquals(WHO+"|"+(P+4465)+"|"+(P+3930)+"|SU1_ORIGINAL_FROZEN",receipt(db));
            }
            try(var db=SQLiteDatabase.openDatabase(f.getPath(),null,0)){
                System.out.println("SYNTHETIC_SU1_GRANT last="+receipt(db)+" choiceAt="+(P+4280));
                assertEquals("2",text(db,"SELECT count(*) FROM test_preflight"));
                tx(db,()->assertTrue("choice could not consume the preceding owner grant",
                        AnalysisRequestStoreR36.renewWithinR35(db,R,"ACTION_CHOICE_WRITE",WHO,P+4280)));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
