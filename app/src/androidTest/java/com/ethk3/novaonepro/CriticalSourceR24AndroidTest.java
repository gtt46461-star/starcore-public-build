package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;

/** Old startup stamp plus a contended R34 original. Only the feedback
 * schema is needed here. The full App database is a separate fixture. */
public final class CriticalSourceR24AndroidTest {
    static final String WATCH="r24_retention_read_epoch";
    static final String PREFIX="r24_source_r26_feedback_";
    static final String[] EVENTS={"INSERT","UPDATE","DELETE"};
    static String ddl(int i){
        return "CREATE TRIGGER "+PREFIX+i+" AFTER "+EVENTS[i-1]+" ON r26_feedback BEGIN UPDATE "+
                WATCH+" SET token=NULL WHERE source='r26_feedback' AND token IS NOT NULL; END";
    }
    static void legacy(SQLiteDatabase db,int count){
        db.execSQL("CREATE TABLE "+WATCH+"(source TEXT PRIMARY KEY NOT NULL,token TEXT)");
        for(int i=1;i<=count;i++)db.execSQL(ddl(i));
        if(count==3)db.execSQL("INSERT INTO "+WATCH+" VALUES('r26_feedback','pending')");
    }
    static String seal(SQLiteDatabase db){
        try(var c=db.rawQuery("SELECT fingerprint FROM "+TABLE_DOMAIN+" WHERE domain='CRITICAL'",null)){
            assertTrue(c.moveToFirst());return c.getString(0);
        }
    }
    public static void seed(SQLiteDatabase db){
        Contract c=criticalContract();
        ensureInfrastructure(db);
        for(String name:c.objects){
            if(name.equals("r26_feedback"))db.execSQL(RuntimeSchemaR26.FEEDBACK);
            else db.execSQL("CREATE TABLE IF NOT EXISTS \""+name+"\"(data TEXT)");
        }
        db.execSQL(RuntimeSchemaR26.FEEDBACK_ORDER_R31);
        db.execSQL("INSERT INTO r26_feedback VALUES('old',34,'source','original',9)");
        for(String key:new String[]{"F02_SETTLEMENT_RECOVERY_AUDIT_V1","CP12_CRITICAL_CANONICAL_REASON_V1",
                "R815_CRITICAL_SCHEMA","R906_CRITICAL_SCHEMA","R925_CRITICAL_SCHEMA","R926_EVENT_LEDGER_SCHEMA",
                "R35_SCHEMA","R36_SCHEMA","R811_CRITICAL_SCHEMA","V51_RUNTIME_SCHEMA","B03_RUNTIME_SCHEMA",
                "R26_FEEDBACK_SCHEMA",LEGACY_PREDRAW_CRITICAL_STEP_R341})
            db.execSQL("INSERT INTO "+TABLE_JOURNAL+"(domain,revision,step_id,status) VALUES(?,?,?,'COMPLETED')",
                    new Object[]{c.domain,c.revision,key});
        verifyAndStamp(db,c);
        assertEquals("MATCH",matchReason(db,c));
    }
    public static void opens(SQLiteDatabase db)throws Exception{
        migrateLegacyPredrawCriticalFromVerifiedStampR341(db);
        assertEquals("MATCH",matchReason(db,criticalContract()));
        try(var c=db.rawQuery("SELECT * FROM r26_feedback",null)){
            assertTrue(c.moveToFirst());assertEquals("old",c.getString(0));assertEquals(34,c.getInt(1));
            assertEquals("source",c.getString(2));assertEquals("original",c.getString(3));assertEquals(9,c.getInt(4));
            assertFalse(c.moveToNext());
        }
    }

    static void refuses(SQLiteDatabase db)throws Exception{
        String prior=seal(db);
        try{migrateLegacyPredrawCriticalFromVerifiedStampR341(db);fail("accepted unknown drift");}
        catch(IllegalStateException expected){
            assertTrue(expected.getMessage(),expected.getMessage().startsWith("R341_INTEGRITY_UNRECOGNIZED_CRITICAL_STAMP:"));
        }
        assertEquals(prior,seal(db));
        assertEquals("FINGERPRINT_MISMATCH",matchReason(db,criticalContract()));
    }
    @Test public void committedPrefixesReopenAndResumeWithoutDataLoss()throws Exception{
        for(int n=1;n<=3;n++)try(var db=SQLiteDatabase.create(null)){
            seed(db);String prior=seal(db);legacy(db,n);
            assertEquals("FINGERPRINT_MISMATCH",matchReason(db,criticalContract()));
            opens(db);
            String recovered=seal(db);assertNotEquals(prior,recovered);
            opens(db);
            assertEquals(recovered,seal(db));
            try(var rows=db.rawQuery("SELECT before_hash,after_hash,cursor FROM "+TABLE_JOURNAL+
                    " WHERE step_id=? AND status='COMPLETED'",new String[]{FEEDBACK_WITNESS_STEP+"RECOVER"})){
                assertTrue(rows.moveToFirst());
                assertEquals(prior,rows.getString(0));assertEquals(recovered,rows.getString(1));
                assertEquals("EXACT_PREFIX_"+n,rows.getString(2));assertFalse(rows.moveToNext());
            }
            for(int i=n+1;i<=3;i++){
                db.beginTransaction();
                try{migrateFeedbackWitnessR24(db,i);db.setTransactionSuccessful();}finally{db.endTransaction();}
                opens(db);
            }
            db.execSQL("UPDATE "+TABLE_DOMAIN+" SET fingerprint=? WHERE domain='CRITICAL'",new Object[]{prior});
            refuses(db);
        }
    }

    @Test public void definitionGapUnknownObjectOrIncompleteHistoryCannotBeSealed()throws Exception{
        for(String fault:new String[]{"DROP TRIGGER "+PREFIX+1,"DROP TRIGGER "+PREFIX+2,
                "DROP TRIGGER "+PREFIX+3+"|CREATE TRIGGER "+PREFIX+3+" AFTER DELETE ON r26_feedback BEGIN SELECT 1; END",
                "CREATE TRIGGER foreign_guard AFTER INSERT ON r26_feedback BEGIN SELECT 1; END",
                "CREATE INDEX unexpected ON r26_feedback(source_hash)",
                "CREATE INDEX unrelated ON draws(data)","DROP TABLE "+WATCH,
                "ALTER TABLE "+WATCH+" ADD COLUMN surprise INTEGER",
                "CREATE TRIGGER foreign_epoch_guard AFTER INSERT ON "+WATCH+" BEGIN SELECT 1; END",
                "DELETE FROM "+TABLE_JOURNAL+" WHERE step_id='R26_FEEDBACK_SCHEMA'",
                "DELETE FROM "+TABLE_JOURNAL+" WHERE step_id='"+LEGACY_PREDRAW_CRITICAL_STEP_R341+"'",
                "UPDATE "+TABLE_JOURNAL+" SET status='FAILED' WHERE step_id='R36_SCHEMA'"}){
            try(var db=SQLiteDatabase.create(null)){
                seed(db);legacy(db,3);
                for(String sql:fault.split("\\|"))db.execSQL(sql);
                refuses(db);
                assertFalse(stepComplete(db,criticalContract(),FEEDBACK_WITNESS_STEP+"RECOVER"));
            }
        }
    }

    @Test public void originalTransactionOwnsTriggerAndBothReceipts()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            seed(db);legacy(db,0);String original=seal(db);
            assertThrows(IllegalStateException.class,()->migrateFeedbackWitnessR24(db,1));
            db.beginTransaction();
            try{
                assertThrows(IllegalStateException.class,()->migrateFeedbackWitnessR24(db,2));
                migrateFeedbackWitnessR24(db,1);opens(db);assertNotEquals(original,seal(db));
            }finally{db.endTransaction();}
            assertEquals(original,seal(db));opens(db);
            assertFalse(stepComplete(db,criticalContract(),FEEDBACK_WITNESS_STEP+"INSTALL_1"));
            db.execSQL(ddl(1));
            db.beginTransaction();
            try{opens(db);assertNotEquals(original,seal(db));}finally{db.endTransaction();}
            assertEquals(original,seal(db));assertFalse(stepComplete(db,criticalContract(),FEEDBACK_WITNESS_STEP+"RECOVER"));
            opens(db);
            db.execSQL("DROP TRIGGER "+PREFIX+1);
            refuses(db);
        }
    }

    @Test public void writerRefusesPriorDriftAndCannotCommitHalfASeal()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            seed(db);legacy(db,0);String before=seal(db);
            db.execSQL("CREATE INDEX extra ON r26_feedback(payload)");
            db.beginTransaction();
            try{
                assertThrows(IllegalStateException.class,()->migrateFeedbackWitnessR24(db,1));
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            db.execSQL("DROP INDEX extra");opens(db);assertEquals(before,seal(db));
            db.execSQL("CREATE TRIGGER deny_seal BEFORE UPDATE ON "+TABLE_DOMAIN+" BEGIN SELECT RAISE(IGNORE); END");
            db.beginTransaction();
            try{assertThrows(IllegalStateException.class,()->migrateFeedbackWitnessR24(db,1));}
            finally{db.endTransaction();}
            assertEquals(before,seal(db));opens(db);
            assertFalse(stepComplete(db,criticalContract(),FEEDBACK_WITNESS_STEP+"INSTALL_1"));
        }
    }
}
