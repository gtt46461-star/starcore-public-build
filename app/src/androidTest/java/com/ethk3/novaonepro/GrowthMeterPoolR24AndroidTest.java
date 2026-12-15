package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public class GrowthMeterPoolR24AndroidTest {
    private static final String TABLE="app_state";
    private static final String KEY="r24_probe_"+Long.toHexString(System.nanoTime());
    private static final String METER=RetentionRevisionSchemaCP12.GROWTH;
    private static DatabaseCoordinator owner() {
        return DatabaseCoordinator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());
    }
    private static long one(SQLiteDatabase db,String sql) {
        try (Cursor row=db.rawQuery(sql,null)) {
            assertTrue(row.moveToFirst());
            return row.getLong(0);
        }
    }

    @Test public void startupHasPriorityAndNestedOrUnregisteredMeterIsDenied() throws Exception {
        DatabaseCoordinator owner=owner();
        assertThrows(IllegalArgumentException.class,()->owner.tryInstallGrowthMeterR24("sqlite_master"));
        try (DatabaseCoordinator.StartupRetentionTurnR343 other=owner.startupRetentionTurnR343()) {
            assertTrue(other.acquire());
            assertThrows(IllegalStateException.class,()->owner.tryInstallGrowthMeterR24(TABLE));
            FutureTask<Boolean> pending=new FutureTask<>(()->owner.tryInstallGrowthMeterR24(TABLE));
            new Thread(pending,"r24-deferred-growth-meter").start();
            assertFalse(pending.get(2,TimeUnit.SECONDS));
        }
    }

    @Test public void receiptInvalidatedAfterInsertRollsBackBothTriggers() {
        try (SQLiteDatabase db=SQLiteDatabase.create(null)) {
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            db.execSQL(RetentionRevisionSchemaCP12.GROWTH_SCHEMA);
            db.execSQL("CREATE TRIGGER r24_bad_meter AFTER INSERT ON "+METER+
                    " BEGIN UPDATE "+METER+" SET started_at=0 WHERE source_table=NEW.source_table; END");
            db.beginTransaction();
            try {
                IllegalStateException failure=assertThrows(IllegalStateException.class,
                        ()->RetentionRevisionSchemaCP12.installGrowthMeter(db,TABLE));
                assertEquals("R344_GROWTH_DDL_READBACK:"+TABLE,failure.getMessage());
            } finally {
                db.endTransaction();
            }
            assertEquals(0,one(db,"SELECT count(*) FROM "+METER));
            assertNull(RetentionRevisionSchemaCP12.definition(db,"r344_meter_INSERT_"+TABLE));
            assertNull(RetentionRevisionSchemaCP12.definition(db,"r344_meter_DELETE_"+TABLE));
        }
    }

    @Test public void pairCountersAndInvalidReceiptUseTheProductionWriter() throws Exception {
        DatabaseCoordinator owner=owner();
        SQLiteDatabase live=owner.writable();
        FutureTask<Void> exercise=new FutureTask<>(()->{check(owner,live);return null;});
        new Thread(exercise,"r24-meter-maintenance").start();
        exercise.get(45,TimeUnit.SECONDS);
    }

    private static void check(DatabaseCoordinator owner,SQLiteDatabase live) {
        assertTrue(owner.tryInstallGrowthMeterR24(TABLE));
        assertTrue(owner.tryInstallGrowthMeterR24(TABLE));
        String where=" FROM "+METER+" WHERE source_table='app_state'";
        assertEquals(1,one(live,"SELECT count(*)"+where));
        long start=one(live,"SELECT started_at"+where);
        assertTrue(start>0);
        assertEquals(RetentionRevisionSchemaCP12.meterSql(TABLE,true,true),
                RetentionRevisionSchemaCP12.definition(live,"r344_meter_INSERT_"+TABLE));
        assertEquals(RetentionRevisionSchemaCP12.meterSql(TABLE,false,false),
                RetentionRevisionSchemaCP12.definition(live,"r344_meter_DELETE_"+TABLE));
        DatabaseCoordinator.WriteContext maintenance=DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.MIGRATION,"R344_RETENTION_METER_INSTALL");
        owner.runAtomicWriteOrThrowF01(maintenance,db->{
            long inserts=one(db,"SELECT inserted_rows"+where);
            long deletes=one(db,"SELECT deleted_rows"+where);
            db.execSQL("INSERT INTO app_state(state_key,state_value,updated_at) VALUES(?,'ok',1)",new Object[]{KEY});
            assertEquals(inserts+1,one(db,"SELECT inserted_rows"+where));
            assertEquals(1,db.delete(TABLE,"state_key=?",new String[]{KEY}));
            assertEquals(deletes+1,one(db,"SELECT deleted_rows"+where));
            return null;
        });
        DatabaseCoordinator.WriteRejectedR31 rejected=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,
                ()->owner.runAtomicWriteOrThrowF01(maintenance,db->{
                    db.execSQL("UPDATE "+METER+" SET started_at=0 WHERE source_table='app_state'");
                    RetentionRevisionSchemaCP12.installGrowthMeter(db,TABLE);
                    return null;
                }));
        assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,rejected.commitOutcome);
        assertEquals(start,one(live,"SELECT started_at"+where));
        assertTrue(owner.tryInstallGrowthMeterR24(TABLE));
        assertEquals(start,one(live,"SELECT started_at"+where));
        assertTrue(live.isOpen());
    }
}
