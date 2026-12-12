package com.ethk3.novaonepro;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.HistoricalGenomeImportR967.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class LegacyAgendaR24AndroidTest {
    static final String NOW="202612010001",AGENDA=LegacyAgendaR24.TABLE,LIVE=DbHelper.TABLE_R908_ALGORITHM_GENOME;
    static int count(SQLiteDatabase db,String query){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM "+query,null)){assertTrue(c.moveToFirst());return c.getInt(0);}
    }
    static void tx(SQLiteDatabase db,Runnable work){
        db.beginTransaction();
        try{work.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static Archive read(Context app)throws Exception{
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        try(InputStream in=app.getAssets().open(ASSET)){
            byte[] b=new byte[8192];int n;
            while((n=in.read(b))>0)data.write(b,0,n);
        }
        byte[] bytes=data.toByteArray();
        Archive a=decode(bytes,SOURCE_SHA,125);bytes[0]^=1;
        assertThrows(IllegalArgumentException.class,()->decode(bytes,SOURCE_SHA,125));
        return a;
    }
    @Test public void sealedSourceAndReopenBeforeEachTurn()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        Archive a=read(app);
        File file=File.createTempFile("agenda-",".sqlite",app.getCacheDir());
        int probes;
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            tx(db,()->{
                schema(db);
                db.execSQL("CREATE TABLE "+LIVE+"(genome_id TEXT PRIMARY KEY,genome_spec,status,state_updates,future_n,future_hit,may_authorize_real,dev_n)");
                db.execSQL("CREATE TABLE "+DirectedResearchCreationR932.ATTEMPT+"(kind,lane,created_issue,attempt_id,state)");
            });
            for(int first=0;first<125;first+=4){
                final int n=Math.min(4,125-first);
                tx(db,()->assertEquals(n,importBatch(db,a,NOW,100)));
            }
            tx(db,()->assertEquals(0,importBatch(db,a,NOW,BATCH)));
            assertEquals(125,count(db,ARCHIVE));assertEquals(125,count(db,AGENDA));
            assertEquals(1,count(db,AGENDA+" WHERE cohort='F23_ORIGINAL' AND old_samples=0"));
            assertEquals(114,count(db,AGENDA+" WHERE cohort='LEGACY_WITH_SAMPLES'"));
            assertEquals(10,count(db,AGENDA+" WHERE cohort='LEGACY_NO_SAMPLES'"));
            assertEquals(0,count(db,AGENDA+" WHERE verdict='PROBE' AND reason<>''"));
            probes=count(db,AGENDA+" WHERE verdict='PROBE'");
            Log.i("R24_AGENDA","read=125 probe="+probes+" expectedPreliminary=12");
            assertTrue(probes>1&&probes<=12);
            assertTrue(LegacyAgendaR24.candidates(db,SOURCE_SHA,NOW,1).isEmpty());
            assertTrue(LegacyAgendaR24.candidates(db,SOURCE_SHA,"201801010001",Long.MAX_VALUE).isEmpty());
            assertThrows(android.database.SQLException.class,()->db.execSQL("UPDATE "+AGENDA+" SET verdict='PROBE'"));
            assertThrows(android.database.SQLException.class,()->db.execSQL("DELETE FROM "+ARCHIVE));
        }
        Set<String> selected=new HashSet<>();
        for(int turn=0;turn<probes;turn++){
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                tx(db,()->{
                    Seed s=choose(db,NOW);assertNotNull(s);
                    assertTrue(selected.add(s.recordId));
                    assertEquals(0,AlgorithmGenomeVmR908.State.decodeStrict(s.genome.initialParameters).updates);
                });
                assertEquals(turn+1,count(db,AGENDA+" WHERE visits=1 AND waiting_count="+probes+" AND oldest_at>0"));
                assertEquals(0,count(db,AGENDA+" WHERE verdict='READ_ONLY' AND visits>0"));
                assertEquals(0,count(db,USE));assertEquals(0,count(db,LIVE));
            }
        }
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            tx(db,()->{
                db.execSQL("INSERT INTO "+DirectedResearchCreationR932.ATTEMPT+" VALUES(?,'algorithm',?,'0','done')",new Object[]{KIND,NOW});
                for(int i=1;i<=3;i++){
                    assertNull(choose(db,NOW));
                    db.execSQL("INSERT INTO "+DirectedResearchCreationR932.ATTEMPT+" VALUES('OTHER','algorithm',?,?,'done')",new Object[]{NOW,Integer.toString(i)});
                }
                Seed s=choose(db,NOW);assertNotNull(s);
                rejected(db,s,"test",NOW,"TEST_ONLY_REJECT");
                assertNotEquals(s.recordId,choose(db,NOW).recordId);
                assertEquals(1,count(db,USE+" WHERE state='REJECTED'"));
                assertEquals(125,count(db,ARCHIVE));assertEquals(0,count(db,LIVE));
            });
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
