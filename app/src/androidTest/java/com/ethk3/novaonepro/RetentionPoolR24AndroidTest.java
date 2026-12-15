package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

/** Tests the production writer, two SQLite pools, rollback and re-entry after a yield. */
public class RetentionPoolR24AndroidTest {
    private static DatabaseCoordinator.WriteContext unit() {
        return DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                "R34_RETENTION_UNIT").withDeadlineMonoMs(SystemClock.elapsedRealtime()+250);
    }
    private static long one(SQLiteDatabase db,String sql) {
        try (Cursor result=db.rawQuery(sql,null)) {
            assertTrue(result.moveToFirst());
            return result.getLong(0);
        }
    }
    private static DatabaseCoordinator owner() {
        return DatabaseCoordinator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());
    }

    @Test public void useNeedsTheHeldStartupTurnAndTheExactMigrationContext() throws Exception {
        DatabaseCoordinator owner=owner();
        try (DatabaseCoordinator.StartupRetentionTurnR343 turn=owner.startupRetentionTurnR343()) {
            assertThrows(IllegalStateException.class,turn::prepareRetentionPoolR24);
            assertThrows(IllegalStateException.class,()->turn.runRetentionUnitR24(unit(),db->null));
            assertTrue(turn.acquire());
            assertThrows(IllegalStateException.class,()->turn.runRetentionUnitR24(unit(),db->null));
            assertThrows(IllegalArgumentException.class,()->turn.runRetentionUnitR24(
                    DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                            "R34_RETENTION_UNIT"),db->null));
            assertThrows(IllegalArgumentException.class,()->turn.runRetentionUnitR24(
                    DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.LIVE_FREEZE,
                            "R34_RETENTION_UNIT"),db->null));
            assertThrows(IllegalArgumentException.class,()->turn.runRetentionUnitR24(
                    DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                            "R34_RUNTIME_BASE"),db->null));
            FutureTask<Void> crossThread=new FutureTask<>(()-> {
                assertThrows(IllegalStateException.class,turn::prepareRetentionPoolR24);
                assertThrows(IllegalStateException.class,turn::close);
                return null;
            });
            new Thread(crossThread,"r24-denied-retention-owner").start();
            crossThread.get(10,TimeUnit.SECONDS);
        }
    }

    @Test public void rollbackAndReceiptRemainAtomicAcrossConnectionsAndReacquisition() throws Exception {
        java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor(
                work->new Thread(work,"r24-retention-migration"));
        try {
            // Count a first-ever SQLiteOpenHelper install independently of the
            // same 45s DDL rollback, reread, reentry and cross-pool assertions.
            long began=SystemClock.elapsedRealtime();
            SQLiteDatabase live=worker.submit(()->owner().writable()).get(900,TimeUnit.SECONDS);
            long ready=SystemClock.elapsedRealtime();
            System.out.println("R24_COLD_WRITER_OPEN_MS "+(ready-began));
            worker.submit(()->realWriter(live)).get(45,TimeUnit.SECONDS);
            System.out.println("R24_POOL_REENTRY_MS "+(SystemClock.elapsedRealtime()-ready));
        } finally {
            worker.shutdownNow();
        }
    }

    private static void realWriter(SQLiteDatabase live) {
        DatabaseCoordinator owner=owner();
        assertSame(live,owner.writable());
        String name="r24_pool_probe_"+Long.toHexString(System.nanoTime());
        String check="SELECT count(*) FROM sqlite_master WHERE name='"+name+"'";
        String create="CREATE TABLE "+name+"(id INTEGER PRIMARY KEY, payload TEXT NOT NULL)";
        assertEquals(0,one(live,check));
        SQLiteDatabase[] first={null};
        DatabaseCoordinator.StartupRetentionTurnR343 turn=owner.startupRetentionTurnR343();
        try {
            assertTrue(turn.acquire());
            turn.prepareRetentionPoolR24();
            DatabaseCoordinator.WriteRejectedR31 failure=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,
                    ()->turn.runRetentionUnitR24(unit(),db->{
                        first[0]=db;
                        assertNotSame(live,db);
                        assertEquals(live.getPath(),db.getPath());
                        assertTrue(db.inTransaction());
                        db.execSQL(create);
                        db.execSQL("INSERT INTO "+name+" VALUES(1,'uncommitted')");
                        throw new IllegalStateException("R24_INJECT_BEFORE_RECEIPT");
                    }));
            assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,failure.commitOutcome);
            assertNotNull(first[0]);
            assertEquals(0,one(live,check));
            turn.prepareRetentionPoolR24();
            turn.runRetentionUnitR24(unit(),db->{
                assertSame(first[0],db);
                db.execSQL(create);
                db.execSQL("INSERT INTO "+name+" VALUES(1,'original')");
                return null;
            });
            assertEquals(1,one(live,"SELECT count(*) FROM "+name+" WHERE payload='original'"));
            turn.close();
            assertFalse(first[0].isOpen());
            assertTrue(live.isOpen());
            assertThrows(IllegalStateException.class,()->turn.runRetentionUnitR24(unit(),db->null));
            assertTrue(turn.acquire());
            turn.prepareRetentionPoolR24();
            turn.runRetentionUnitR24(unit(),db->{
                assertNotSame(first[0],db);
                assertEquals(1,one(db,"SELECT count(*) FROM "+name+" WHERE payload='original'"));
                db.execSQL("DROP TABLE "+name);
                return null;
            });
            assertEquals(0,one(live,check));
        } finally {
            turn.close();
        }
    }
}
