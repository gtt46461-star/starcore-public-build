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
