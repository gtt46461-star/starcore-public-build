package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.StrategySchemaSU2;
import com.ethk3.novaonepro.strategyv2.IncumbentLoopSU2;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;

public class StrategyPoolR24AndroidTest {
    private static DatabaseCoordinator owner() {
        return DatabaseCoordinator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());
    }
    @Test public void waitDoesNotExecuteOrMarkTheBootstrapDone()throws Exception{
        DatabaseCoordinator owner=owner();
        assertThrows(IllegalArgumentException.class,()->owner.tryStrategySchemaSU2R24(null));
        AtomicBoolean ran=new AtomicBoolean();
        try(DatabaseCoordinator.StartupRetentionTurnR343 first=owner.startupRetentionTurnR343()){
            assertTrue(first.acquire());
            assertThrows(IllegalStateException.class,()->owner.tryStrategySchemaSU2R24(db->ran.set(true)));
            FutureTask<Boolean> other=new FutureTask<>(()->owner.tryStrategySchemaSU2R24(db->ran.set(true)));
            new Thread(other,"r24-strategy-wait").start();
            assertFalse(other.get(2,TimeUnit.SECONDS));
            assertFalse(ran.get());
        }
    }

    @Test public void schemaAndIncumbentShareTheOriginalTransactionAndCanResume()throws Exception{
        DatabaseCoordinator owner=owner();
        SQLiteDatabase main=owner.writable();
        FutureTask<Void> run=new FutureTask<>(()->{exercise(owner,main);return null;});
        new Thread(run,"r24-fenced-strategy").start();
        run.get(45,TimeUnit.SECONDS);
    }

    private static void exercise(DatabaseCoordinator owner,SQLiteDatabase main) {
        String probe="r24_ddl_probe_"+Long.toHexString(System.nanoTime());
        SQLiteDatabase[] secondary=new SQLiteDatabase[1];
        AtomicBoolean seedReached=new AtomicBoolean();
        DatabaseCoordinator.WriteRejectedR31 rolled=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,
                ()->owner.tryStrategySchemaSU2R24(db->{
                    secondary[0]=db;
                    assertNotSame(main,db);
                    assertTrue(db.inTransaction());
                    assertEquals(main.getPath(),db.getPath());
                    db.execSQL("CREATE TABLE "+probe+"(id INTEGER PRIMARY KEY)");
                    StrategySchemaSU2.ensure(db);
                    IncumbentLoopSU2.seedWithin(db,1);
                    seedReached.set(true);
                    throw new IllegalStateException("R26_STALE_FENCE_OR_LEASE_OR_SESSION");
                }));
        assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,rolled.commitOutcome);
        assertTrue(seedReached.get());
        assertNotNull(secondary[0]);
        assertFalse(secondary[0].isOpen());
        assertNull(RetentionRevisionSchemaCP12.definition(main,probe));
        for(int i=0;i<2;i++){
            assertTrue(owner.tryStrategySchemaSU2R24(db->{
                assertNotSame(secondary[0],db);
                secondary[0]=db;
                StrategySchemaSU2.ensure(db);
                IncumbentLoopSU2.seedWithin(db,1);
            }));
            assertTrue(StrategySchemaSU2.ready(main));
            assertFalse(secondary[0].isOpen());
            try(Cursor c=main.rawQuery("SELECT count(*) FROM su2_league WHERE kind='XI_INCUMBENT'"
                    +" AND member_id=?",new String[]{IncumbentLoopSU2.MEMBER})){
                assertTrue(c.moveToFirst());
                assertEquals(1,c.getInt(0));
            }
        }
    }
}
