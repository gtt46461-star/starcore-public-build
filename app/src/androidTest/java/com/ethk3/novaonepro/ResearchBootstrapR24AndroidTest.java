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
    @Test public void resumeMigrationAndReopen(){
        Context app=ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
        long start=SystemClock.elapsedRealtime();
        DbStore store=new DbStore(app);
        int rounds=0,previous=-1,stuck=0;
        try{
            DatabaseCoordinator owner=store.coordinatorForResearchR952();
            while(!ResearchSchemaCoordinatorR926.ensureToReady(owner,8)){
                int count;
                try(Cursor c=store.readable().rawQuery("SELECT COUNT(*) FROM "+SchemaDomainCoordinatorR926.TABLE_JOURNAL+
                        " WHERE status='COMPLETED'",null)){assertTrue(c.moveToFirst());count=c.getInt(0);}
                if(count!=previous||++rounds%4==0)android.util.Log.i("R24_BOOTSTRAP","elapsed="+
                    (SystemClock.elapsedRealtime()-start)+" steps="+count+" "+ResearchSchemaCoordinatorR926.summary());
                stuck=count==previous?stuck+1:0;
                if(stuck>100)fail("No migration journal progress: "+ResearchSchemaCoordinatorR926.summary());
                previous=count;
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
