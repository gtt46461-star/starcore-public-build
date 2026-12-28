package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PreservationCache35Test {
    static void record(SQLiteDatabase db,String panel,String key,String marker,long at){
        db.execSQL("INSERT INTO r27_chart_cache VALUES(?,?,?,?)",
                new Object[]{panel,key,JsonR27.write(Collections.singletonMap("marker",marker)),at});
    }
    static LegacyContinuityR27.InstalledPair put(File file,Map<String,Object> source,
             Map<String,Object> ledger,long at,boolean commit)throws Exception {
        var batch=new ResearchWriteQueueR27.Batch();
        var measured=LegacyContinuityR27.InstalledPair.append(batch,at,source,ledger);
        assertEquals(2,batch.ops.size());
        try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            db.beginTransaction();
            try{
                ResearchWriteQueueR27.execute(db,batch,"HEALTH");
                if(commit)db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        return measured;
    }
    static void verifyPair(File file,Map<String,Object> source,Map<String,Object> ledger)throws Exception{
        var stale=new LinkedHashMap<>(ledger);
        stale.put("byClosure",Collections.singletonMap("VERIFIED",1832L));
        var failed=new LinkedHashMap<>(source);
        failed.put("status","INCOMPLETE");failed.put("installedApkSha256",null);
        assertNull(put(file,failed,ledger,21,true));
        try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            assertEquals("INCOMPLETE",ReportR29.cached(db,"baseline-identity").get("status"));
        }
        assertNull(put(file,source,stale,22,true));
        var rolled=put(file,source,ledger,23,false);
        assertNotNull(rolled);
        try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            assertFalse(rolled.current(db));
            assertFalse(LegacyContinuityR27.preservedCache(ReportR29.cached(db,"legacy-preservation")));
        }
        String[] damage={"UPDATE r27_chart_cache SET updated_at=450 WHERE panel_id='r29' AND key='baseline-identity'",
                "UPDATE r27_chart_cache SET payload_json='{}' WHERE panel_id='r29' AND key='legacy-preservation'",
                "DELETE FROM r27_chart_cache WHERE panel_id='r29' AND key='baseline-identity'"};
        for(int n=0;n<=damage.length;n++){
            var accepted=put(file,source,ledger,30+n,true);
            assertNotNull(accepted);
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertTrue(accepted.current(db));
                assertTrue(BaselineIdentityR29.matchesInstallation(ReportR29.cached(db,"baseline-identity")));
                var input=ReportSnapshotR30.capture(db,null,null,t->null);
                var measured=new LinkedHashMap<String,Object>();
                MetricEvaluatorR29.currentMeasurement(input,"M02",measured);
                assertEquals("PARTIAL",measured.get("status"));assertEquals(1832L,measured.get("denominator"));
            }
            if(n==damage.length)break;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){db.execSQL(damage[n]);}
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertFalse(accepted.current(db));
            }
        }
    }
    private static void verify(int newer,boolean legitimate)throws Exception{
        File file=File.createTempFile("legacy-cache-r35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,"
                        +"PRIMARY KEY(panel_id,key))");
                if(legitimate){
                    record(db,"r29","baseline-identity","installed",10);
                    record(db,"r29","legacy-preservation","inherited",11);
                }
                record(db,"health","baseline-identity","foreign",1);
                record(db,"asset","legacy-preservation","foreign",2);
                for(int i=0;i<newer;i++)record(db,"r30-charts","test-"+i,"panel",12L+i);
            }
            for(int round=0;round<2;round++){
                try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    var in=ReportSnapshotR30.capture(db,null,null,table->null);
                    assertTrue(in.errors.toString(),in.errors.isEmpty());
                    assertTrue(in.data.get("runtimeCaches") instanceof List);
                    if(legitimate){
                        assertEquals(Collections.singletonMap("marker","installed"),in.data.get("baselineIdentity"));
                        assertEquals(Collections.singletonMap("marker","inherited"),in.data.get("legacyPreservation"));
                    }else{
                        assertNull(in.data.get("baselineIdentity"));assertNull(in.data.get("legacyPreservation"));
                    }
                    assertEquals(legitimate?4+newer:2+newer,
                            android.database.DatabaseUtils.longForQuery(db,"SELECT count(*) FROM r27_chart_cache",null));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void bulkReportsDoNotEvictOlderIdentityOrPreservation()throws Exception{verify(78,true);}
    @Test public void foreignCacheKeysCannotReplaceTheOriginalPair()throws Exception{verify(1,true);}
    @Test public void foreignCacheKeysCannotInventMissingEvidence()throws Exception{verify(0,false);}
}
