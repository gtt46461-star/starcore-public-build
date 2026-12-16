package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public class StartupPoolR24AndroidTest {
    private static long count(SQLiteDatabase db,String name) {
        try (Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE name=?",new String[]{name})) {
            assertTrue(c.moveToFirst());
            return c.getLong(0);
        }
    }

    @Test public void runtimePoolClosesOnRollbackReopensOnRetryAndNeverReplacesTheLiveHandle() throws Exception {
        FutureTask<Void> work=new FutureTask<>(()->{
            var owner=DatabaseCoordinator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());
            SQLiteDatabase live=owner.writable();
            String name="r24_prepare_"+Long.toHexString(System.nanoTime());
            String create="CREATE TABLE "+name+"(id INTEGER PRIMARY KEY)";
            SQLiteDatabase[] handles=new SQLiteDatabase[2];
            try (var turn=owner.startupRetentionTurnR343()) {
                assertTrue(turn.acquire());
                assertEquals(0,count(live,name));
                DatabaseCoordinator.WriteRejectedR31 failure=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,
                        ()->owner.runRuntimeBaseMigrationR344(db->{
                            assertNotSame(live,db);
                            assertEquals(live.getPath(),db.getPath());
                            assertTrue(db.inTransaction());
                            handles[0]=db;
                            db.execSQL(create);
                            throw new IllegalStateException("R24_POOL_ROLLBACK");
                        }));
                assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,failure.commitOutcome);
                assertNotNull(handles[0]);
                assertFalse(handles[0].isOpen());
                assertEquals(0,count(live,name));
                assertEquals(5,(int)owner.runRuntimeBaseMigrationR344(db->{
                    assertTrue(db.inTransaction());
                    assertNotSame(live,db);
                    assertNotSame(handles[0],db);
                    handles[1]=db;
                    db.execSQL(create);
                    return 5;
                }));
                assertFalse(handles[1].isOpen());
                assertSame(live,owner.writable());
                assertEquals(1,count(live,name));
                owner.runRuntimeBaseMigrationR344(db->{db.execSQL("DROP TABLE "+name);return null;});
                assertEquals(0,count(live,name));
            }
            return null;
        });
        new Thread(work,"r24-runtime-connection-reentry").start();
        work.get(240L,TimeUnit.SECONDS);
    }

    @Test public void originalDeadlineAndUserPressureVetoPreparationWithoutCallingMigration() throws Exception {
        FutureTask<Void> work=new FutureTask<>(()->{
            var owner=DatabaseCoordinator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());
            SQLiteDatabase live=owner.writable();
            AtomicInteger entered=new AtomicInteger();
            try (var turn=owner.startupRetentionTurnR343()) {
                assertTrue(turn.acquire());
                try (var scope=DatabaseCoordinator.withWriterDeadlineCP3(TimeSourceR811.monoNowMs())) {
                    var expired=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,
                            ()->owner.runRuntimeBaseMigrationR344(db->entered.incrementAndGet()));
                    assertEquals("R34_RUNTIME_BASE",expired.operation);
                    assertEquals("TEMP_TIMEOUT",expired.category);
                    assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,expired.commitOutcome);
                }
                assertEquals(0,entered.get());
            }
            RealtimePressureGateR811.beginAnalysis();
            try {
                var refused=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,
                        ()->owner.tryStrategySchemaSU2R24(db->entered.incrementAndGet()));
                assertEquals("R26_SU2_SCHEMA",refused.operation);
                assertEquals("WAIT",refused.phase);
                assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,refused.commitOutcome);
            } finally {
                RealtimePressureGateR811.endAnalysis();
            }
            assertEquals(0,entered.get());
            assertTrue(owner.tryStrategySchemaSU2R24(db->{
                assertNotSame(live,db);
                assertTrue(db.inTransaction());
                assertEquals(live.getPath(),db.getPath());
                entered.incrementAndGet();
            }));
            assertEquals(1,entered.get());
            assertTrue(live.isOpen());
            return null;
        });
        new Thread(work,"r24-setup-pressure").start();
        work.get(240L,TimeUnit.SECONDS);
    }
}
