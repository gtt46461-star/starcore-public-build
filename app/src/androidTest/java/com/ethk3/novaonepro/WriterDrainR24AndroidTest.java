package com.ethk3.novaonepro;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Exercise a copied, otherwise empty instrumentation database after an actual
 * migration. Every old observation must be independently readable on reopen. */
@RunWith(AndroidJUnit4.class)
public final class WriterDrainR24AndroidTest {
    private static long count(Map<String,Object> status,String name){return ((Number)status.get(name)).longValue();}
    @Test public void receiptsBeforeOriginalRelease(){
        Context app=ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
        File original=new File(app.getNoBackupFilesDir(),"r344-writer-fault-spool");
        String[] files=original.list((d,name)->name.endsWith(".evt"));
        org.junit.Assume.assumeTrue(files!=null&&files.length>0);
        Set<String> inputs=new HashSet<>();
        for(String name:files){
            assertTrue(name.matches("[0-9]{19}-[a-f0-9]{64}\\.evt"));
            assertTrue(inputs.add(name.substring(20,84)));
        }
        long started=SystemClock.elapsedRealtime(),deadline=started+7200000L;
        // The schema coordinator may acknowledge originals between migration steps.
        // Take the original inventory before allowing the first control slice.
        DatabaseCoordinator coordinator=DatabaseCoordinator.get(app);
        Map<String,Object> initial=WriterHoldFaultsR31.snapshot();
        long initialPending=count(initial,"totalPendingOriginals");
        long initialAcks=count(initial,"persistedFaultReceipts");
        Log.i("R24_DRAIN","before="+initialPending+" originalInput="+inputs.size());
        assertTrue(initialPending>=inputs.size());
        DbStore store=new DbStore(app);
        assertSame(coordinator,store.coordinatorForResearchR952());
        try{
            while(!ResearchSchemaCoordinatorR926.ensureToReady(store.coordinatorForResearchR952(),8)){
                assertTrue(ResearchSchemaCoordinatorR926.summary(),SystemClock.elapsedRealtime()<deadline);
                SystemClock.sleep(40);
            }
            Map<String,Object> status=WriterHoldFaultsR31.snapshot();
            long previous=count(status,"totalPendingOriginals"),lastProgress=SystemClock.elapsedRealtime();
            // New observations cannot replace a lost input. An original already
            // retired from the directory must have a readable row and a receipt.
            Set<String> outstanding=new HashSet<>(inputs);
            for(String name:Objects.requireNonNull(original.list((d,n)->n.endsWith(".evt")))){
                assertTrue(name.matches("[0-9]{19}-[a-f0-9]{64}\\.evt"));
                outstanding.remove(name.substring(20,84));
            }
            int retired=outstanding.size();
            assertTrue(previous>=inputs.size()-retired);
            assertTrue(count(status,"persistedFaultReceipts")-initialAcks>=retired);
            try(Cursor c=store.readable().rawQuery("SELECT event_id FROM r31_runtime_fault",null)){
                while(c.moveToNext())outstanding.remove(c.getString(0));
            }
            assertTrue("Unaccounted originals after migration: "+outstanding.size(),outstanding.isEmpty());
            Log.i("R24_DRAIN","afterSchema="+previous+" originalRetired="+retired);
            while(previous>0){
                WriterHoldFaultsR31.drainControlSliceR32(store);
                status=WriterHoldFaultsR31.snapshot();
                long pending=count(status,"totalPendingOriginals"),now=SystemClock.elapsedRealtime();
                if(pending!=previous||now-lastProgress>=10000L)
                    Log.i("R24_DRAIN","remaining="+pending+" ack="+status.get("persistedFaultReceipts")
                            +" duration="+(now-started)+" state="+status.get("drainStatus")+" error="+status.get("lastDrainFailure"));
                if(pending<previous)lastProgress=now;
                assertTrue(String.valueOf(status.get("lastDrainFailure")),now<deadline&&now-lastProgress<120000);
                if(previous==pending)SystemClock.sleep(250);
                previous=pending;
            }
            assertFalse(WriterHoldFaultsR31.deferResearch());
            assertEquals(0,count(status,"durableInFlightRows"));
            assertTrue(count(status,"persistedFaultReceipts")-initialAcks>=inputs.size());
        }finally{store.close();}
        DbStore next=new DbStore(app);
        try{
            SQLiteDatabase db=next.readable();
            Set<String> remaining=new HashSet<>(inputs);
            try(Cursor c=db.rawQuery("SELECT event_id FROM r31_runtime_fault",null)){while(c.moveToNext())remaining.remove(c.getString(0));}
            assertEquals(0,remaining.size());
            assertEquals(0,Objects.requireNonNull(original.list((d,name)->name.endsWith(".evt"))).length);
            assertFalse(WriterHoldFaultsR31.deferResearch());
            Log.i("R24_DRAIN","readback="+inputs.size()+" missing="+remaining.size()+" elapsed="+(SystemClock.elapsedRealtime()-started));
        }finally{next.close();}
    }
}
