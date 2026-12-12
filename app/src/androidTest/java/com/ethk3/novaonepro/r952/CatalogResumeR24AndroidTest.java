package com.ethk3.novaonepro.r952;
import android.content.Context;
import android.database.Cursor;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class CatalogResumeR24AndroidTest {
    @Test public void pinnedImportSurvivesProcessRestart(){
        Context app=ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
        long started=SystemClock.elapsedRealtime(),end=started+7_200_000L;
        DbStore store=new DbStore(app);
        int before=-1;
        try{
            while(!ResearchSchemaCoordinatorR926.ensureToReady(store.coordinatorForResearchR952(),8)){
                assertTrue(ResearchSchemaCoordinatorR926.summary(),SystemClock.elapsedRealtime()<end);SystemClock.sleep(10);
            }
            AtomCatalogImportCP12.ImportCursor current=AtomCatalogImportCP12.readCursorCP12(store.readable());
            before=current.row;
            Log.i("R24_CATALOG","reopen="+current.row+" offset="+current.offset+" generation="+current.generation);
            long progress=SystemClock.elapsedRealtime();
            while(!current.state.equals("COMPLETE")){
                if(WriterHoldFaultsR31.deferResearch())WriterHoldFaultsR31.drainControlSliceR32(store);
                if(!WriterHoldFaultsR31.deferResearch())AtomCatalogImportCP12.drainOneCP12(store,System.nanoTime()+850000000L);
                AtomCatalogImportCP12.ImportCursor next=AtomCatalogImportCP12.readCursorCP12(store.readable());
                long now=SystemClock.elapsedRealtime();
                assertTrue(now<end&&now-progress<120000);
                assertTrue(next.row>=current.row);
                if(next.row>current.row){
                    assertTrue(next.row<=current.row+AtomCatalogImportCP12.PAGE_ROWS);
                    assertEquals(current.generation+1,next.generation);assertTrue(next.offset>current.offset);
                    if(next.row/250!=current.row/250||next.generation%100==0)
                        Log.i("R24_CATALOG","rows="+next.row+" offset="+next.offset+" generation="+next.generation+" elapsed="+(now-started));
                    progress=now;
                }
                current=next;
            }
            while(((Number)WriterHoldFaultsR31.snapshot().get("totalPendingOriginals")).longValue()>0){
                WriterHoldFaultsR31.drainControlSliceR32(store);
                assertTrue(SystemClock.elapsedRealtime()<end);
            }
        }finally{store.close();}
        DbStore next=new DbStore(app);
        try{
            AtomCatalogImportCP12.ImportCursor cursor=AtomCatalogImportCP12.readCursorCP12(next.readable());
            assertEquals(AtomCatalogPinnedCP12.ROWS,cursor.row);assertEquals(AtomCatalogPinnedCP12.BYTES,cursor.offset);
            assertEquals(AtomCatalogPinnedCP12.SHA256,cursor.prefixHash);assertEquals("COMPLETE",cursor.state);
            try(Cursor c=next.readable().rawQuery("SELECT count(*),count(DISTINCT spec_hash) FROM research_atom_spec_v2 WHERE spec_version='CP2'",null)){
                assertTrue(c.moveToFirst());assertEquals(cursor.row,c.getInt(0));assertEquals(cursor.row,c.getInt(1));
            }
            Log.i("R24_CATALOG","initial="+before+" final="+cursor.row+" hash="+cursor.prefixHash+" elapsed="+(SystemClock.elapsedRealtime()-started));
        }finally{next.close();}
    }
}
