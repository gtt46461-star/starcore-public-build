package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31.*;

@RunWith(AndroidJUnit4.class)
public class SnapshotChunkR24AndroidTest {
    @Test public void unicodeAcrossPageBoundariesReopensAndCorruptionNeverRebinds() {
        String id=StatsR27.sha256("engineering-only");
        String value=String.join("",Collections.nCopies(8191,"a"))+String.join("",Collections.nCopies(42000,"测📈"));
        byte[] bytes=value.getBytes(StandardCharsets.UTF_8);
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r31_evolution_publication(publication_id TEXT PRIMARY KEY,snapshot_bytes INTEGER,snapshot_hash TEXT,state TEXT)");
            db.execSQL("CREATE TABLE r31_evolution_value(publication_id TEXT,op_seq INTEGER,arg_index INTEGER,chunk_seq INTEGER,payload BLOB,"+
                    "chunk_hash TEXT,PRIMARY KEY(publication_id,op_seq,arg_index,chunk_seq))");
            db.execSQL("INSERT INTO r31_evolution_publication VALUES(?,?,?,'COMPLETE')",new Object[]{id,bytes.length,StatsR27.sha256(bytes)});
            for(int i=0;i<bytes.length;i+=CHUNK_BYTES){
                byte[] raw=Arrays.copyOfRange(bytes,i,Math.min(i+CHUNK_BYTES,bytes.length));
                db.execSQL("INSERT INTO r31_evolution_value VALUES(?,-1,0,?,?,?)",
                        new Object[]{id,i/CHUNK_BYTES,raw,StatsR27.sha256(raw)});
            }
            int[] n={0};
            assertEquals(value,readChunksR24(db,id,()->n[0]++));
            assertTrue(n[0]>=8);
            try{readChunksR24(db,id,()->{if(++n[0]==13)throw new java.util.concurrent.CancellationException();});fail();}
            catch(java.util.concurrent.CancellationException expected){}
            assertEquals(value,resolveSnapshot(db,SNAPSHOT_PREFIX+id));
            String[] faults={"UPDATE r31_evolution_publication SET state='PREPARING'",
                    "UPDATE r31_evolution_publication SET snapshot_bytes=4294967296+snapshot_bytes",
                    "UPDATE r31_evolution_publication SET snapshot_hash='bad'",
                    "DELETE FROM r31_evolution_value WHERE chunk_seq=8",
                    "UPDATE r31_evolution_value SET chunk_seq=-2 WHERE chunk_seq=20",
                    "UPDATE r31_evolution_value SET payload=zeroblob(8193) WHERE chunk_seq=1",
                    "UPDATE r31_evolution_value SET chunk_hash='stale' WHERE chunk_seq=17"};
            for(String sql:faults){
                db.beginTransaction();
                try{
                    db.execSQL(sql);
                    try{resolveSnapshot(db,SNAPSHOT_PREFIX+id);fail(sql);}
                    catch(IllegalStateException e){assertTrue(e.getMessage(),e.getMessage().contains("R31_EVOLUTION_SNAPSHOT"));}
                }finally{db.endTransaction();}
            }
            int[] page={0};
            try{readChunksR24(db,id,()->{if(++page[0]==4)db.execSQL("UPDATE r31_evolution_publication SET state='PREPARING'");});fail();}
            catch(IllegalStateException e){assertTrue(e.getMessage().contains("SNAPSHOT_CORRUPT"));}
        }
    }
}
