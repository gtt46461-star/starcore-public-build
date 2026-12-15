package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import org.junit.Test;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;
import static org.junit.Assert.*;

/** Fresh Critical database in the isolated test wrapper, never the app store. */
public final class EvidenceSealR24AndroidTest {
    private static String read(SQLiteDatabase db){
        try(var c=db.rawQuery("SELECT fingerprint FROM "+TABLE_DOMAIN+" WHERE domain='CRITICAL'",null)){
            assertTrue(c.moveToFirst());return c.getString(0);
        }
    }
    private static long steps(SQLiteDatabase db){
        return R30DecisionChainAndroidTest.count(db,"SELECT count(*) FROM "+TABLE_JOURNAL+
                " WHERE domain='CRITICAL' AND step_id='R24_PAIRED_CALIBRATION_ORIGINALS_V1' AND status='COMPLETED'"+
                " AND length(before_hash)=64 AND length(after_hash)=64 AND before_hash<>after_hash");
    }
    private static void negative(SQLiteDatabase db,String sabotage) throws Exception {
        String prior=read(db);
        db.beginTransaction();
        try{
            for(String ddl:SchemaR27.criticalEvidenceInputsR24())db.execSQL(ddl);
            for(String ddl:sabotage.split("\\|"))db.execSQL(ddl);
            try{
                migrateLegacyPredrawCriticalFromVerifiedStampR341(db);
                fail("accepted drift");
            }catch(IllegalStateException refused){
                assertTrue(refused.getMessage(),refused.getMessage().startsWith("R341_INTEGRITY_UNRECOGNIZED_CRITICAL_STAMP"));
            }
            assertEquals(prior,read(db));assertEquals(0,steps(db));
            assertEquals("FINGERPRINT_MISMATCH",matchReason(db,criticalContract()));
        }finally{db.endTransaction();}
    }
    private static void verify(SQLiteDatabase db) throws Exception {
        assertEquals("MATCH",matchReason(db,criticalContract()));
        db.execSQL("CREATE TABLE r27_calibration_epoch_r24(singleton INTEGER PRIMARY KEY CHECK(singleton=1),generation INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE r29_pair_revision_r24(id INTEGER PRIMARY KEY CHECK(id=1),revision INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE r29_freeze_verdict_r24(target_issue TEXT,reason TEXT)");
        String prior=read(db);
        negative(db,"DROP TRIGGER r29_pair_draw_update");
        negative(db,"DROP TRIGGER r24_calibration_retained|CREATE TRIGGER r24_calibration_retained AFTER UPDATE ON "+
                DrawDependencyInputCP12.TABLE+" BEGIN SELECT 1; END");
        negative(db,"CREATE TRIGGER unrelated_evidence_guard AFTER INSERT ON draws BEGIN SELECT 1; END");
        db.beginTransaction();
        String after;
        try{
            migrateEvidenceInputsR24(db);
            after=read(db);assertNotEquals(prior,after);assertEquals(1,steps(db));
            assertEquals("MATCH",matchReason(db,criticalContract()));
            migrateEvidenceInputsR24(db);
            assertEquals(after,read(db));assertEquals(1,steps(db));
        }finally{db.endTransaction();}
        assertEquals(prior,read(db));assertEquals(0,steps(db));
        for(String ddl:SchemaR27.criticalEvidenceInputsR24())db.execSQL(ddl);
        assertEquals("FINGERPRINT_MISMATCH",matchReason(db,criticalContract()));
        migrateLegacyPredrawCriticalFromVerifiedStampR341(db);
        assertEquals(after,read(db));assertEquals(1,steps(db));
        assertEquals("MATCH",matchReason(db,criticalContract()));
        migrateLegacyPredrawCriticalFromVerifiedStampR341(db);
        assertEquals(after,read(db));assertEquals(1,steps(db));
        db.execSQL("DROP TRIGGER r24_calibration_metadata");
        try{
            migrateLegacyPredrawCriticalFromVerifiedStampR341(db);
            fail("missing sealed guard");
        }catch(IllegalStateException refused){
            assertTrue(refused.getMessage(),refused.getMessage().contains("UNRECOGNIZED_CRITICAL_STAMP"));
        }
        assertEquals(after,read(db));
    }
    @Test public void exactOwnerOnlyAndRollback()throws Exception{
        var app=new R30DecisionChainAndroidTest.Sandbox(InstrumentationRegistry.getInstrumentation().getTargetContext());
        try{
            DbStore store=new DbStore(app);
            try{assertEquals("MATCH",matchReason(store.readable(),criticalContract()));}
            finally{store.close();}
            try(var db=SQLiteDatabase.openDatabase(app.getDatabasePath(AppConfig.DB_NAME).getPath(),null,SQLiteDatabase.OPEN_READWRITE)){
                verify(db);
            }
        }finally{R30DecisionChainAndroidTest.remove(app.root);}
    }
    @Test public void displayLaneCannotChangeFrozenSchema(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            long before=R30DecisionChainAndroidTest.count(db,"PRAGMA schema_version");
            db.beginTransaction();
            try{
                try{
                    ExplorationLaneR83.decideWithinTransaction(db,"202611220001",1,1,2,3,.3,.4,"SHADOW");
                    fail("missing display store");
                }catch(android.database.sqlite.SQLiteException unavailable){
                    assertTrue(unavailable.getMessage(),unavailable.getMessage().contains(ExplorationLaneR83.TABLE));
                }
                assertEquals(before,R30DecisionChainAndroidTest.count(db,"PRAGMA schema_version"));
            }finally{db.endTransaction();}
        }
    }
}
