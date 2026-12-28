package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import static org.junit.Assert.*;

/** One real background migration call per checkpoint. Automatic scheduling is intentionally
 * excluded here to inspect the exact journal before allowing a second unit. */
public final class LegacyUnit35AndroidTest {
    private static final String FIRST="R31UF_RUNTIME_REALTIME_REPORT", SECOND="R31UF_RUNTIME_TEACHER_SNAPSHOT";
    private static final String JOURNAL=SchemaDomainCoordinatorR926.TABLE_JOURNAL;

    private static String scalar(SQLiteDatabase db,String sql,String...args){
        try(var row=db.rawQuery(sql,args)){
            assertTrue(row.moveToFirst());
            String value=row.getString(0);
            assertFalse(row.moveToNext());
            return value;
        }
    }
    private static String status(SQLiteDatabase db,String step){
        return scalar(db,"SELECT status||':'||attempt FROM "+JOURNAL+" WHERE domain='LEGACY' AND step_id=?",step);
    }

    private static Throwable unit(DbStore store,DatabaseCoordinator owner) throws Exception {
        var invoke=DbStore.class.getDeclaredMethod("advanceMigrationOwnedR31",SQLiteDatabase.class);
        invoke.setAccessible(true);
        var failure=new AtomicReference<Throwable>();
        var used=new AtomicReference<SQLiteDatabase>();
        SQLiteDatabase live=owner.writable();
        owner.submitBackgroundWrite("R31_LEGACY_SCHEMA_PREPARE",db->{
            used.set(db);
            try {
                assertFalse(owner.outsideWriterR24());
                assertNotSame(live,db);
                assertEquals(live.getPath(),db.getPath());
                invoke.invoke(store,db);
            }catch(InvocationTargetException error){failure.set(error.getCause());}
            catch(Throwable error){failure.set(error);}
        }).get(180,TimeUnit.SECONDS);
        assertNotNull("unit must actually execute",used.get());
        assertFalse("dedicated pool was not released",used.get().isOpen());
        assertTrue(live.isOpen());
        return failure.get();
    }

    private static Throwable advance(DbStore store,DatabaseCoordinator owner,String step,String expected)
            throws Exception {
        for(int n=0;n<24;n++){
            Throwable failure=unit(store,owner);
            String saved=status(owner.readable(),step);
            System.out.println("SYNTHETIC_LEGACY phase="+step+" saved="+saved+" result="
                    +(failure==null?"RETURNED":failure.getClass().getSimpleName()));
            if(saved.startsWith(expected+":"))return failure;
            assertTrue("unexpected migration state "+saved,saved.startsWith("PENDING:"));
            assertTrue("pending is not completed",failure instanceof DatabaseCoordinator.SchemaPendingR31);
            assertFalse(owner.isLegacyRuntimeSchemaReady());
        }
        throw new AssertionError("no checkpoint: "+step);
    }

    @Test public void committedUnitIsNotARollbackAndCannotAuthorizeTheWholeDomain() throws Exception {
        var work=new FutureTask<Void>(()->{
            DbStore store=new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                DatabaseCoordinator owner=store.coordinatorForResearchR952();
                SQLiteDatabase live=owner.writable();
                assertEquals("0",scalar(live,"SELECT count(*) FROM "+JOURNAL+" WHERE domain='LEGACY'"));
                Throwable first=advance(store,owner,FIRST,"COMPLETED");
                String savedFirst=status(live,FIRST);
                assertTrue(savedFirst.startsWith("COMPLETED:"));
                assertEquals("INITIALIZING",scalar(live,"SELECT state FROM "+
                        SchemaDomainCoordinatorR926.TABLE_DOMAIN+" WHERE domain='LEGACY'"));
                assertTrue(owner.legacySliceCanContinueR31());
                assertFalse(owner.isLegacyRuntimeSchemaReady());
                System.out.println("SYNTHETIC_LEGACY first="+status(live,FIRST)+" result="
                        +(first==null?"RETURNED":first.getClass().getSimpleName()));
                assertNull("a committed migration unit is not a failed callback",first);

                int failedAttempt;
                SchemaDomainCoordinatorR926.installCutPointsR31((domain,step,phase)->{
                    if("LEGACY".equals(domain)&&SECOND.equals(step)&&"STEP_BODY_DONE".equals(phase))
                        throw new IllegalStateException("SYNTHETIC_SECOND_UNIT_FAILURE");
                });
                try {
                    assertTrue(advance(store,owner,SECOND,"FAILED") instanceof DatabaseCoordinator.SchemaPendingR31);
                    assertEquals(savedFirst,status(live,FIRST));
                    failedAttempt=Integer.parseInt(status(live,SECOND).split(":")[1]);
                    assertTrue(failedAttempt>=1);
                    assertFalse(owner.isLegacyRuntimeSchemaReady());
                    assertFalse(owner.legacySliceCanContinueR31());
                } finally {SchemaDomainCoordinatorR926.installCutPointsR31(null);}

                assertNull(advance(store,owner,SECOND,"COMPLETED"));
                assertFalse(owner.isLegacyRuntimeSchemaReady());
                try(var reader=SQLiteDatabase.openDatabase(live.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    assertEquals(savedFirst,status(reader,FIRST));
                    assertEquals("COMPLETED:"+(failedAttempt+1),status(reader,SECOND));
                    assertEquals("2",scalar(reader,"SELECT count(*) FROM "+JOURNAL+" WHERE domain='LEGACY' "
                            +"AND cursor='DONE' AND status='COMPLETED' AND length(after_hash)=64"));
                    assertEquals("ok",scalar(reader,"PRAGMA quick_check"));
                    System.out.println("SYNTHETIC_LEGACY reopened="+status(reader,FIRST)+" second="+status(reader,SECOND));
                }
            } finally {store.close();}
            return null;
        });
        new Thread(work,"synthetic-r35-legacy-unit").start();
        work.get(550,TimeUnit.SECONDS);
    }
}
