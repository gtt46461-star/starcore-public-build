package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.SourceHistory35Test.*;

public final class AnalysisSeal35Test {
    static final AnalysisSingleFlightR36.Request R=request(TARGET,P+501,P+60000);
    static final String OWNER="owner35",Q=DbHelper.TABLE_R36_ANALYSIS_REQUEST;
    static final long MONO=123400000L;
    static void prepare(SQLiteDatabase db,int depth){
        seed(db,depth);
        tx(db,()->{
            DbHelper.ensureR35Schema(db);DbHelper.ensureR36Schema(db);
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            db.execSQL("INSERT INTO app_state VALUES('r932_bundle_capture_issue',?,?)",new Object[]{TARGET,P+1000});
            db.execSQL("INSERT INTO app_state VALUES('r932_bundle_capture_hash','',?)",new Object[]{P+1000});
            db.execSQL("INSERT INTO app_state VALUES(?, '',?)",new Object[]{ModelBundleManagerR929.STATE_ACTIVE,P+1000});
            DrawDependencyInputCP12.schemaWithinMigration(db);
            AnalysisInputEnvelopeR341.ensureSchema(db);
            db.execSQL("INSERT INTO "+Q+"(target_issue,base_issue,status,generation,request_at,deadline_at,request_hash,lease_owner,lease_until)"
                    +" VALUES(?,?,'RUNNING',1,?,?,?,?,?)",new Object[]{TARGET,BASE,R.requestAt,R.deadlineAt,R.requestHash,OWNER,P+4999});
        });
        AnalysisSealR35.DOMAIN.ensure(db);
    }
    static AnalysisInputEnvelopeR341 create(SQLiteDatabase db){
        var source=capture(db,240);
        var input=V51RuntimeInputR36.freeze(source.history(),R);
        var model=ModelBundleRuntimeR932.current();
        String features=AnalysisSealR35.feature(input,R,model.hash);
        var seal=AnalysisSealR35.make(source,model,features,P+3701,MONO+1,P+3800,MONO+100);
        return AnalysisInputEnvelopeR341.sealed(R,OWNER,input,seal);
    }
    static boolean bind(SQLiteDatabase db,AnalysisInputEnvelopeR341 envelope,String owner,long at){
        byte[] body=envelope.encode();
        return AnalysisRequestStoreR36.bindWithinR35(db,R,envelope,owner,body,
                DeferredEvidenceSnapshotR36.sha256(body),P+at,MONO+at-3700);
    }
    @Test public void originalByteAndFeatureProofSurviveRestartAndAlreadyBoundReplay()throws Exception{
        File f=File.createTempFile("bind35",".db");
        byte[] first;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db,241);
                var a=create(db);
                first=a.encode();
                a.requireSeal(R);
                assertEquals(240,a.input.history.size());assertTrue(first.length<49152);
                tx(db,()->assertTrue(bind(db,a,OWNER,4000)));
                assertEquals(a.input.historyHash,text(db,"SELECT history_hash FROM "+Q));
                assertEquals(a.seal.feature,text(db,"SELECT feature_hash FROM r35_analysis_binding"));
                System.out.println("SYNTHETIC R35 input bytes="+first.length+" oldT="+R.deadlineAt+
                        " end="+R.earlyEndR35()+" cutoff="+R.cutoffR35()+" sealed="+a.seal.frozen+" features="+a.seal.feature);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                AnalysisSealR35.DOMAIN.ensure(db);
                byte[] actual;
                try(Cursor c=db.rawQuery("SELECT body FROM r341_analysis_input",null)){
                    assertTrue(c.moveToFirst());actual=c.getBlob(0);assertFalse(c.moveToNext());
                }
                assertArrayEquals(first,actual);
                var a=AnalysisInputEnvelopeR341.decode(actual,R,RuntimeObservationScopeR341.databaseIdentity(db));
                a.requireSeal(R);
                assertEquals("1",text(db,"SELECT COUNT(*) FROM "+E+" WHERE event_type='HISTORY_BOUND'"));
                assertArrayEquals(actual,a.encode());
                tx(db,()->assertTrue(bind(db,a,OWNER,4500)));
                db.execSQL("UPDATE "+Q+" SET lease_owner='new-owner'");
                tx(db,()->{
                    assertFalse(bind(db,a,OWNER,4600));assertTrue(bind(db,a,"new-owner",4600));
                });
                assertEquals("1",text(db,"SELECT COUNT(*) FROM r35_analysis_binding"));
                tx(db,()->assertFalse(bind(db,a,"new-owner",5001)));
                db.execSQL("UPDATE "+Q+" SET lease_until="+(P+6000));
                tx(db,()->assertThrows(IllegalStateException.class,()->bind(db,a,"new-owner",5001)));
                assertEquals("1",text(db,"SELECT COUNT(*) FROM "+E+" WHERE event_type='HISTORY_BOUND'"));
                var wrong=request("202612250529",P+500,P+120000);
                assertThrows(IllegalStateException.class,()->AnalysisInputEnvelopeR341.decode(actual,wrong,a.seal.source.database));
                actual[actual.length-1]^=4;
                assertThrows(IllegalStateException.class,()->AnalysisInputEnvelopeR341.decode(actual,R,a.seal.source.database));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void recipeRecoveryOnlyReadsTheOriginalSourceAndNeverTransfersItsLease()throws Exception{
        File file=File.createTempFile("pit35",".db");
        String expected;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                prepare(db,241);
                var original=create(db);
                expected=com.ethk3.novaonepro.r952.PITSnapshotContractR952.liveHistoryR35(
                        TARGET,original.seal.source.history(),240).snapshotHash;
                tx(db,()->assertTrue(bind(db,original,OWNER,3850)));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null);
                    var foreign=SQLiteDatabase.create(null)){
                schema(foreign);
                byte[] bytes;
                try(Cursor c=db.rawQuery("SELECT body FROM r341_analysis_input",null)){
                    assertTrue(c.moveToFirst());bytes=c.getBlob(0);
                }
                var r=R.withHistoryHash(text(db,"SELECT history_hash FROM "+Q));
                var source=AnalysisInputEnvelopeR341.decode(bytes,r,RuntimeObservationScopeR341.databaseIdentity(db));
                source.requireSeal(r);
                try(var scope=RecipeBudgetScopeCP12.open()){
                    assertThrows(IllegalStateException.class,()->RecipeBudgetScopeCP12.liveHistoryR35(db,TARGET,24));
                    assertThrows(IllegalStateException.class,()->scope.bindLiveR35(db,R,source));
                    scope.bindLiveR35(db,r,source);
                    assertThrows(IllegalStateException.class,()->scope.bindLiveR35(db,r,source));
                    assertThrows(IllegalStateException.class,()->RecipeBudgetScopeCP12.liveHistoryR35(db,BASE,24));
                    assertThrows(IllegalStateException.class,()->RecipeBudgetScopeCP12.liveHistoryR35(foreign,TARGET,24));
                    var checked=RecipeBudgetScopeCP12.liveHistoryR35(db,TARGET,100);
                    assertEquals(expected,checked.snapshotHash);
                    // Simulate a correction between preflight and execution. The final writer
                    // separately rejects changed dependencies, even if scoring is unchanged.
                    db.execSQL("UPDATE draws SET n1=n2,n2=n1 WHERE issue=?",new Object[]{BASE});
                    assertThrows(IllegalArgumentException.class,()->RecipeBudgetScopeCP12.liveHistoryR35(db,TARGET,241));
                    assertEquals(expected,RecipeBudgetScopeCP12.liveHistoryR35(db,TARGET,240).snapshotHash);
                    tx(db,()->assertThrows(IllegalStateException.class,()->source.seal.source.recheck(db)));
                }
                assertThrows(IllegalStateException.class,()->RecipeBudgetScopeCP12.liveHistoryR35(db,TARGET,100));
                try(var blank=RecipeBudgetScopeCP12.open()){
                    assertThrows(IllegalStateException.class,()->RecipeBudgetScopeCP12.liveHistoryR35(db,TARGET,24));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void rejectActualModelOrSourceChangeAndInjectedAbort(){
        try(var db=SQLiteDatabase.create(null)){
            prepare(db,24);
            var a=create(db);
            for(String sql:new String[]{
                "UPDATE app_state SET state_value='bad' WHERE state_key='r932_bundle_capture_hash'",
                "UPDATE "+C+" SET conflict_count=1 WHERE target_issue='"+BASE+"'",
                "UPDATE "+F+" SET received_at=received_at+1 WHERE latest_issue='"+BASE+"'",
                "UPDATE draws SET n1=55 WHERE issue='"+BASE+"'",
                "INSERT INTO draws(_id,issue,dirty) VALUES(25,'"+TARGET+"',1)",
                "INSERT INTO draw_dependency_input_cp12 VALUES(25,'"+TARGET+"',1,1,'x',1,2,3,4,5,6,7,8,9,10,0,'',1,2,'sha','proof',12)"}){
                db.beginTransaction();
                try{
                    db.execSQL(sql);assertThrows(sql,IllegalStateException.class,()->bind(db,a,OWNER,3980));
                }finally{db.endTransaction();}
            }
            tx(db,()->assertThrows(IllegalStateException.class,()->bind(db,a,OWNER,4001)));
            tx(db,()->assertFalse(bind(db,a,"impostor",3850)));
            db.execSQL("UPDATE "+Q+" SET generation=2");
            tx(db,()->assertFalse(bind(db,a,OWNER,3850)));
            db.execSQL("UPDATE "+Q+" SET generation=1");
            db.execSQL("CREATE TRIGGER kill_before_commit BEFORE UPDATE ON "+Q+" BEGIN SELECT RAISE(ABORT,'injected'); END");
            assertThrows(RuntimeException.class,()->tx(db,()->bind(db,a,OWNER,3900)));
            for(String name:new String[]{"r341_analysis_input","r35_analysis_binding"})
                assertEquals("0",text(db,"SELECT count(*) FROM "+name));
            assertEquals("",text(db,"SELECT history_hash FROM "+Q));
            assertEquals("0",text(db,"SELECT count(*) FROM "+E+" WHERE event_type='HISTORY_BOUND'"));
        }
    }
    @Test public void rejectSameMillisecondLateModelAndUnprovenOrCorruptFeatures(){
        try(var db=SQLiteDatabase.create(null)){
            prepare(db,24);
            var a=create(db);var source=a.seal.source;
            for(int[] pair:new int[][]{{3700,3700},{3800,3800},{4000,4000},{4000,4001},{3800,4001}}){
                var wrong=AnalysisSealR35.make(source,ModelBundleRuntimeR932.current(),a.seal.feature,
                    P+pair[0],MONO+pair[0]-3700,P+pair[1],MONO+pair[1]-3700);
                assertThrows(IllegalStateException.class,()->AnalysisInputEnvelopeR341.sealed(R,OWNER,a.input,wrong));
            }
            var badHash=AnalysisSealR35.make(source,ModelBundleRuntimeR932.current(),sha("changed"),
                    P+3701,MONO+1,P+3800,MONO+100);
            var changed=AnalysisInputEnvelopeR341.sealed(R,OWNER,a.input,badHash);
            assertThrows(IllegalStateException.class,()->changed.requireSeal(R));
            var unsealed=AnalysisInputEnvelopeR341.create(a.input.history,R,OWNER,source.database);
            assertThrows(IllegalStateException.class,()->unsealed.requireSeal(R));
            tx(db,()->assertThrows(IllegalStateException.class,()->bind(db,unsealed,OWNER,3999)));
            assertEquals(P+5000,R.earlyEndR35());assertEquals(P+4000,R.cutoffR35());
            assertEquals(P+4500,request(TARGET,P+500,P+59500).earlyEndR35());
            assertEquals(P+5000,request(TARGET,P+500,P+60500).earlyEndR35());
            assertEquals(0,request(TARGET,P+500,P+62000).earlyEndR35());
        }
    }
    @Test public void bindingKeepsTheLiveWriterDuringTheMeasured535msSpan() throws Exception {
        File f=File.createTempFile("binding-span35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db,241);
                var input=create(db);
                db.execSQL("UPDATE "+Q+" SET lease_until=?,last_transition_at=?,last_stage='ANALYSIS_RUNNING'",
                        new Object[]{P+3900,P+2800});
                // Without a durable renewal before checking the 240 source rows,
                // this still-current owner expires during the measured binding span.
                tx(db,()->{
                    assertTrue(bind(db,input,OWNER,3801));
                    assertEquals(Long.toString(P+4400),text(db,"SELECT lease_until FROM "+Q));
                    AnalysisRequestStoreR36.finishBindingWithinR35(db,R,OWNER,P+4336);
                });
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertEquals(Long.toString(P+4668),text(db,"SELECT lease_until FROM "+Q));
                assertEquals(Long.toString(P+4336),text(db,"SELECT last_transition_at FROM "+Q));
                assertEquals("HISTORY_FROZEN",text(db,"SELECT last_stage FROM "+Q));
                assertEquals("1",text(db,"SELECT count(*) FROM r35_analysis_binding"));
                assertEquals("1",text(db,"SELECT count(*) FROM "+E+" WHERE event_type='HISTORY_BOUND'"));
                tx(db,()->{
                    assertFalse(AnalysisRequestStoreR36.renewWithinR35(db,R,"RUNTIME_ENTER","different",P+4450));
                    assertTrue(AnalysisRequestStoreR36.renewWithinR35(db,R,"RUNTIME_ENTER",OWNER,P+4450));
                });
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void expiredBindingRollsBackTheLeaseProofAndEventAsOneWrite()throws Exception{
        File f=File.createTempFile("binding-expired35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db,241);
                var input=create(db);
                db.execSQL("UPDATE "+Q+" SET lease_until=?,last_transition_at=?,last_stage='ANALYSIS_RUNNING'",
                        new Object[]{P+3900,P+2800});
                tx(db,()->assertFalse(bind(db,input,OWNER,3900)));
                for(int mode=0;mode<3;mode++){
                    String owner=mode==0?"other":OWNER;
                    long at=mode==0?4120:mode==1?4400:5000;
                    var error=assertThrows(IllegalStateException.class,()->tx(db,()->{
                        assertTrue(bind(db,input,OWNER,3801));
                        AnalysisRequestStoreR36.finishBindingWithinR35(db,R,owner,P+at);
                    }));
                    assertEquals("R366_DURABLE_LEASE_FENCE_LOST:HISTORY_FROZEN",error.getMessage());
                    assertEquals(Long.toString(P+3900),text(db,"SELECT lease_until FROM "+Q));
                    assertEquals("ANALYSIS_RUNNING",text(db,"SELECT last_stage FROM "+Q));
                    assertEquals("",text(db,"SELECT history_hash FROM "+Q));
                    assertEquals("0",text(db,"SELECT count(*) FROM r341_analysis_input"));
                    assertEquals("0",text(db,"SELECT count(*) FROM r35_analysis_binding"));
                    assertEquals("0",text(db,"SELECT count(*) FROM "+E+" WHERE event_type='HISTORY_BOUND'"));
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertEquals("0",text(db,"SELECT count(*) FROM r35_analysis_binding"));
                assertEquals(Long.toString(P+2800),text(db,"SELECT last_transition_at FROM "+Q));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
