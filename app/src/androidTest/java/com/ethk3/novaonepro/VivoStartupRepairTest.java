package com.ethk3.novaonepro;

import static org.junit.Assert.*;

import android.content.Context;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;

/** Run first against installed 293, then against its signed overlay, each method in a fresh process. */
public final class VivoStartupRepairTest {
    private static final String ARCHIVE="adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf";
    private static final String ORIGINAL="f67b54b7c1c7f0fa0e2ef987115797bdac16e6f0fc40e8bcbd21fd94b66b0a02";
    private static final String SEAL="SELECT fingerprint FROM v57_schema_domain_r926 WHERE domain='CRITICAL'";

    private static Context app() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
    }

    private static String scalar(SQLiteDatabase db,String sql) {
        return DatabaseUtils.stringForQuery(db,sql,null);
    }

    private static void checkHistory(SQLiteDatabase db) {
        assertEquals(ARCHIVE,scalar(db,"SELECT state_value FROM app_state WHERE state_key='field-upgrade-fixture-history'"));
    }

    @Test public void seedOnOriginal293() throws Exception {
        Context ctx=app();
        assertEquals(577311293,ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),0).getLongVersionCode());
        SQLiteDatabase db=new DbStore(ctx).writable();
        checkHistory(db);
        SchemaDomainCoordinatorR926.Contract domain=SchemaDomainCoordinatorR926.criticalContract();
        assertEquals(ORIGINAL,scalar(db,SEAL));
        assertEquals("MATCH",SchemaDomainCoordinatorR926.matchReason(db,domain));
        db.beginTransaction();
        try {
            for (String table:new String[]{"app_state","draw_dependency_input_cp12","draws"})
                RetentionRevisionSchemaCP12.installGrowthMeter(db,table);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        assertEquals(ORIGINAL,scalar(db,SEAL));
        assertEquals("FINGERPRINT_MISMATCH",SchemaDomainCoordinatorR926.matchReason(db,domain));
        assertEquals(3,DatabaseUtils.longForQuery(db,"SELECT COUNT(*) FROM r344_retention_growth",null));
    }

    @Test public void coldStartFailsOnOriginal293() {
        try {
            new DbStore(app());
            fail("293 unexpectedly opened the historical database after installing meters");
        } catch (IllegalStateException observed) {
            assertTrue(observed.toString(),observed.toString().contains(
                    "R341_INTEGRITY_UNRECOGNIZED_CRITICAL_STAMP:CONTRACT_MISMATCH|FINGERPRINT_MISMATCH"));
        }
    }

    @Test public void overlayOpensAndCountersStaySealed() {
        SQLiteDatabase db=new DbStore(app()).writable();
        SchemaDomainCoordinatorR926.Contract c=SchemaDomainCoordinatorR926.criticalContract();
        checkHistory(db);
        assertNotEquals(ORIGINAL,scalar(db,SEAL));
        assertEquals(SchemaDomainCoordinatorR926.fingerprint(db,c),scalar(db,SEAL));
        db.beginTransaction();
        try {
            RetentionRevisionSchemaCP12.installGrowthMeter(db,"r26_feedback");
            RetentionRevisionSchemaCP12.installGrowthMeter(db,"r26_feedback");
            long before=DatabaseUtils.longForQuery(db,"SELECT inserted_rows FROM r344_retention_growth WHERE source_table='app_state'",null);
            db.execSQL("INSERT INTO app_state(state_key,state_value) VALUES('field-repaired-first-write','observed')");
            assertEquals(before+1,DatabaseUtils.longForQuery(db,"SELECT inserted_rows FROM r344_retention_growth WHERE source_table='app_state'",null));
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        assertEquals("MATCH",SchemaDomainCoordinatorR926.matchReason(db,c));
    }

    @Test public void rejectsUnknownDriftAndRollsBackInterruptedInstall() throws Exception {
        SQLiteDatabase db=new DbStore(app()).writable();
        String stable=scalar(db,SEAL);
        for (String fault:new String[]{
                "CREATE INDEX field_unregistered_index ON draws(issue)",
                "DROP TRIGGER r344_meter_DELETE_draws",
                "UPDATE v57_schema_domain_r926 SET fingerprint=printf('%064d',0) WHERE domain='CRITICAL'",
                "DELETE FROM r344_retention_growth WHERE source_table='draws'",
                "REPLACE_INSERT"}) {
            db.beginTransaction();
            try {
                if ("REPLACE_INSERT".equals(fault)) {
                    db.execSQL("DROP TRIGGER r344_meter_INSERT_draws");
                    db.execSQL("CREATE TRIGGER r344_meter_INSERT_draws AFTER INSERT ON draws BEGIN SELECT 1; END");
                } else db.execSQL(fault);
                // The stale seal is the authentic field preimage in every case except the deliberately forged digest.
                if (!fault.startsWith("UPDATE v57_schema")) db.execSQL(
                        "UPDATE v57_schema_domain_r926 SET fingerprint=? WHERE domain='CRITICAL'",new Object[]{ORIGINAL});
                try {
                    SchemaDomainCoordinatorR926.migrateLegacyPredrawCriticalFromVerifiedStampR341(db);
                    fail("accepted fault: "+fault);
                } catch (IllegalStateException expected) {
                    assertTrue(expected.toString(),expected.toString().contains("UNRECOGNIZED_CRITICAL_STAMP"));
                }
            } finally { db.endTransaction(); }
        }
        db.beginTransaction();
        try { RetentionRevisionSchemaCP12.installGrowthMeter(db,"v57_fetch_ledger_r925"); }
        finally { db.endTransaction(); }
        assertEquals(stable,scalar(db,SEAL));
        assertEquals(0,DatabaseUtils.longForQuery(db,"SELECT COUNT(*) FROM sqlite_master WHERE name='r344_meter_INSERT_v57_fetch_ledger_r925'",null));
        assertEquals("observed",scalar(db,"SELECT state_value FROM app_state WHERE state_key='field-repaired-first-write'"));
        checkHistory(db);
    }

    @Test public void armNormalServiceAndVerifyBackoff() {
        AutoFetchService.PollCadenceR31 clock=new AutoFetchService.PollCadenceR31();
        clock.beginSession(1000); clock.wake(1000);
        assertEquals(12000,clock.nextDelay(1300,12000,"HTTP_FAILURE_OR_429_BACKOFF",1));
        assertEquals(11800,clock.remainingBackoff(1500));
        assertEquals(0,clock.remainingBackoff(13300));
        assertEquals("MATCH",SchemaDomainCoordinatorR926.matchReason(new DbStore(app()).readable(),
                SchemaDomainCoordinatorR926.criticalContract()));
        new ServiceHeartbeatStore(app()).setUserEnabled(true);
    }
}
