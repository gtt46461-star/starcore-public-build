package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.ResearchStoreR30R1;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

/** Exercise the same startup migration and SQLite file as the background owner. */
public final class ObservationTurn35AndroidTest {
    private static final String[] names={"r344_research_task_window","r344_research_object",
            "r344_research_object_owner"};

    private static int installed(SQLiteDatabase db){
        int count=0;
        String[] ddl=ResearchStoreR30R1.funnelDefinitionsR344();
        for(int i=0;i<names.length;i++){
            try(var row=db.rawQuery("SELECT sql FROM main.sqlite_master WHERE name=?",new String[]{names[i]})){
                if(!row.moveToFirst())continue;
                assertEquals(ddl[i],row.getString(0));
                assertFalse(row.moveToNext());
                count++;
            }
        }
        return count;
    }

    private static void defer(DatabaseCoordinator writer,SQLiteDatabase live,int expected){
        var error=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,()->
                SchemaDomainCoordinatorR926.prepareResearchFunnelR344(live,writer,()->false));
        assertEquals("R344_OBSERVATION_SCHEMA",error.operation);
        assertEquals("TEMP_TIMEOUT",error.category);
        assertEquals("WAIT",error.phase);
        assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,error.commitOutcome);
        assertEquals(expected,installed(live));
        int result=writer.runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.LIVE_FREEZE,"R932_DOMAIN_ROUTE"),db->{
            assertTrue(db.inTransaction());
            return installed(db);
        });
        assertEquals(expected,result);
    }

    @Test public void settlementAnalysisAndAnOpeningExcludeOnlyOutstandingDdl() throws Exception {
        var task=new FutureTask<Void>(()->{
            DbStore store=new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                assertNull("requires a disposable inspection database",store.getLatestDraw());
                var writer=store.coordinatorForResearchR952();
                SQLiteDatabase live=writer.writable();
                try(var turn=writer.startupRetentionTurnR343()){
                    assertTrue(turn.acquire());
                    assertEquals("use a fresh instrumentation directory",0,installed(live));
                    assertTrue(SettlementExecutionGateR819.tryEnter());
                    try { defer(writer,live,0); }
                    finally { SettlementExecutionGateR819.exit(); }

                    // On Android WAL, all pending objects use the same separate connection pool
                    // for this turn. One successful transaction never commits its failed successor.
                    assertTrue(live.isWriteAheadLoggingEnabled());
                    java.util.concurrent.atomic.AtomicReference<SQLiteDatabase> pool=
                            new java.util.concurrent.atomic.AtomicReference<>();
                    try(var unit=writer.new ObservationTurnR35()){
                        unit.write(db->{
                            assertNotSame(live,db);
                            assertEquals(live.getPath(),db.getPath());
                            assertTrue(db.inTransaction());
                            pool.set(db);
                            return 0;
                        });
                        var error=assertThrows(RuntimeException.class,()->unit.write(db->{
                            assertSame(pool.get(),db);
                            db.execSQL(ResearchStoreR30R1.funnelDefinitionsR344()[0]);
                            assertEquals(1,installed(db));
                            throw new IllegalStateException("R35_INJECT_OBSERVATION_UNIT_FAILURE");
                        }));
                        Throwable root=error;
                        while(root.getCause()!=null)root=root.getCause();
                        assertEquals("R35_INJECT_OBSERVATION_UNIT_FAILURE",root.getMessage());
                        assertEquals(0,installed(live));
                    }
                    assertFalse(pool.get().isOpen());
                    assertTrue(live.isOpen());

                    var cancel=new AtomicInteger();
                    var cancelled=assertThrows(IllegalStateException.class,()->
                            SchemaDomainCoordinatorR926.prepareResearchFunnelR344(live,writer,
                                    ()->cancel.incrementAndGet()==3));
                    assertEquals("R34_STARTUP_CANCELLED",cancelled.getMessage());
                    assertEquals(1,installed(live));
                    RealtimePressureGateR811.beginAnalysis();
                    try { defer(writer,live,1); }
                    finally { RealtimePressureGateR811.endAnalysis(); }

                    CountdownClock clock=new CountdownClock();
                    clock.syncIssueOnly("202612280390");
                    clock.forceNextOpenTime(System.currentTimeMillis()+500L);
                    clock.start();
                    try {
                        assertTrue(CountdownClock.nearLiveOpeningR24());
                        defer(writer,live,1);
                    } finally { clock.stop(); }
                    SchemaDomainCoordinatorR926.prepareResearchFunnelR344(live,writer,()->false);
                    assertEquals(3,installed(live));
                    assertTrue(SettlementExecutionGateR819.tryEnter());
                    try {
                        // Already committed objects are verified without a fresh write.
                        SchemaDomainCoordinatorR926.prepareResearchFunnelR344(live,writer,()->false);
                        assertEquals(3,installed(live));
                    } finally { SettlementExecutionGateR819.exit(); }
                    try(var probe=SQLiteDatabase.openDatabase(live.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                        assertEquals(3,installed(probe));
                        try(var row=probe.rawQuery("PRAGMA quick_check",null)){
                            assertTrue(row.moveToFirst());
                            assertEquals("ok",row.getString(0));
                        }
                    }
                    System.out.println("SYNTHETIC_OBSERVATION refused=3 afterCancel=1 reopened=3");
                }
            } finally { store.close(); }
            return null;
        });
        new Thread(task,"synthetic-r35-observation").start();
        task.get(360,TimeUnit.SECONDS);
    }
}
