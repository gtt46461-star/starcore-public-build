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

    @Test public void finalWriterRevalidatesAllTablesAndTriggersEvenInAnOpenTransaction(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            assertFalse(exactSchemaR24(db));
            db.beginTransaction();
            try{ensureSchemaR31(db);db.setTransactionSuccessful();}finally{db.endTransaction();}
            assertTrue(exactSchemaR24(db));
            for(String[] object:schemaObjectsR31()){
                if("index".equals(object[0]))continue;
                db.beginTransaction();
                try{
                    requireSchemaR31(db);
                    db.execSQL("DROP "+object[0]+" "+object[1]);
                    if("trigger".equals(object[0]))db.execSQL("CREATE TRIGGER "+object[1]+
                            " AFTER DELETE ON r31_evolution_publication BEGIN SELECT 1; END");
                    assertFalse(object[1],exactSchemaR24(db));
                    try{requireSchemaR31(db);fail("unverified "+object[1]);}
                    catch(RuntimeException changed){
                        assertTrue(changed.toString(),changed.toString().contains("SCHEMA")
                                ||changed.toString().contains("IMMUTABILITY_TRIGGER_MISMATCH"));
                    }
                }finally{db.endTransaction();}
                assertTrue(object[1],exactSchemaR24(db));
            }
            db.execSQL("ALTER TABLE r31_evolution_value ADD COLUMN legacy INTEGER DEFAULT 0");
            assertFalse(exactSchemaR24(db));
            requireSchemaR31(db); // preserved compatible migrated layout
        }
    }
    @Test public void sameTriggerNameNewBodyDoesNotReuseTheCheckedDefinition(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_policy(policy_hash TEXT PRIMARY KEY,spec_json TEXT,state TEXT)");
            db.execSQL("CREATE TABLE mirror(value TEXT)");
            db.execSQL("CREATE TRIGGER a AFTER DELETE ON r27_policy BEGIN INSERT INTO mirror VALUES(OLD.state); END");
            var b=new ResearchWriteQueueR27.Batch();
            b.add("UPDATE r27_policy SET state=? WHERE policy_hash=?","BORN","p");
            var plan=new EvolutionPublicationSqlR31.Plan(db,b.ops);
            db.beginTransaction();
            try{
                plan.requireCurrentTriggers(db);
                db.execSQL("DROP TRIGGER a");
                db.execSQL("CREATE TRIGGER a AFTER UPDATE ON r27_policy BEGIN INSERT INTO mirror VALUES(NEW.state); END");
                try{plan.requireCurrentTriggers(db);fail("name-only trigger cache");}
                catch(IllegalStateException changed){
                    assertTrue(changed.toString(),changed.toString().contains("CANONICAL_TRIGGER_REQUIRES_EXPLICIT_OWNER_PLAN"));
                }
            }finally{db.endTransaction();}
            plan.requireCurrentTriggers(db);
        }
    }

    @Test public void yieldWhileGroupingAndNeverSuspendInTransaction() throws Exception {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_policy(policy_hash TEXT PRIMARY KEY,state TEXT)");
            java.util.concurrent.atomic.AtomicInteger reads=new java.util.concurrent.atomic.AtomicInteger();
            List<ResearchWriteQueueR27.Op> ops=new AbstractList<ResearchWriteQueueR27.Op>(){
                public int size(){return 219;}
                public ResearchWriteQueueR27.Op get(int i){
                    reads.incrementAndGet();
                    return new ResearchWriteQueueR27.Op("INSERT INTO r27_policy VALUES(?,?)","key"+i,"initial");
                }
            };
            java.util.concurrent.atomic.AtomicBoolean release=new java.util.concurrent.atomic.AtomicBoolean();
            try(CooperativeContinuationR26<Integer> task=new CooperativeContinuationR26<>("R24_PLAN_GROUP",()->{
                EvolutionPublicationSqlR31.Plan plan=new EvolutionPublicationSqlR31.Plan(db,ops);
                assertEquals(Collections.singletonList(0),plan.ordered);
                db.beginTransaction();
                try{
                    release.set(false);
                    assertEquals(plan.kinds,new EvolutionPublicationSqlR31.Plan(db,ops).kinds);
                    release.set(true);
                }finally{db.endTransaction();}
                return plan.kinds.size();
            },()->!release.get()&&reads.get()>0,()->{},System::nanoTime)){
                boolean seen=false;
                for(int i=0;i<50;i++){
                    var slice=task.slice(200);
                    if(slice.error!=null)throw new AssertionError(slice.error);
                    if(slice.done){assertTrue(seen);assertEquals(Integer.valueOf(219),slice.result);return;}
                    if(reads.get()>0&&!release.get()){
                        assertFalse(seen);
                        assertTrue("grouped before yielding="+reads.get(),reads.get()<=8);
                        release.set(true);
                        seen=true;
                    }
                }
                fail("publication plan did not resume");
            }
        }
    }
}
