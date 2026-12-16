package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.os.SystemClock;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Separately measures the real resumable migration in a disposable instrumentation store.
 * This is not the latency test. It must never replace timing results from a cold open. */
@RunWith(AndroidJUnit4.class)
public final class ResearchBootstrapR24AndroidTest {
    public static void requireOfflineInspection(){
        Context app=ApplicationProvider.getApplicationContext();
        assertTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
        assertEquals("com.starcore.research.r13.inspection",app.getPackageName());
        assertFalse(V51CandidateRealGateR915.releaseBoundary());
        assertEquals(0L,ApiClient.connectionAttemptsR24());
    }
    @Test public void resumeMigrationAndReopen(){
        Context app=ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
        long start=SystemClock.elapsedRealtime();
        DbStore store=new DbStore(app);
        int rounds=0,previous=-1,previousUnits=-1,stuck=0;
        try{
            DatabaseCoordinator owner=store.coordinatorForResearchR952();
            while(!ResearchSchemaCoordinatorR926.ensureToReady(owner,8)){
                int count;
                try(Cursor c=store.readable().rawQuery("SELECT COUNT(*) FROM "+SchemaDomainCoordinatorR926.TABLE_JOURNAL+
                        " WHERE status='COMPLETED'",null)){assertTrue(c.moveToFirst());count=c.getInt(0);}
                int units=0;
                try(Cursor has=store.readable().rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name='su1_migration_unit_v2'",null)){
                    assertTrue(has.moveToFirst());
                    if(has.getInt(0)==1)try(Cursor unit=store.readable().rawQuery("SELECT count(*) FROM su1_migration_unit_v2",null)){
                        assertTrue(unit.moveToFirst());units=unit.getInt(0);
                    }
                }
                if(count!=previous||units!=previousUnits||++rounds%4==0)android.util.Log.i("R24_BOOTSTRAP","elapsed="+
                    (SystemClock.elapsedRealtime()-start)+" steps="+count+" su1Units="+units+" "+ResearchSchemaCoordinatorR926.summary());
                stuck=count==previous&&units==previousUnits?stuck+1:0;
                if(stuck>100)fail("No migration journal progress: "+ResearchSchemaCoordinatorR926.summary());
                previous=count;previousUnits=units;
                if(SystemClock.elapsedRealtime()-start>7_200_000L)fail("Migration incomplete: "+ResearchSchemaCoordinatorR926.summary());
                SystemClock.sleep(15);
            }
            android.util.Log.i("R24_BOOTSTRAP","readyMs="+(SystemClock.elapsedRealtime()-start));
        }finally{store.close();}
        DbStore reopened=new DbStore(app);
        try{
            assertTrue(ResearchSchemaCoordinatorR926.ensureToReady(reopened.coordinatorForResearchR952(),8));
            try(Cursor c=reopened.readable().rawQuery("PRAGMA quick_check",null)){assertTrue(c.moveToFirst());assertEquals("ok",c.getString(0));}
        }finally{reopened.close();}
    }
}
