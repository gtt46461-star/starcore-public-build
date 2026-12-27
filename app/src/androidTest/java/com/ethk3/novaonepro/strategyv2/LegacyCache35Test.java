package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class LegacyCache35Test {
    public static void prepare(SQLiteDatabase db){
        db.beginTransaction();
        try{
            RuntimeSchemaR26.ensure(db);
            SchemaR27.ensure(db);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    public static void commit(SQLiteDatabase db)throws Exception{
        var original=ChartCacheR27.build(db,null);
        assertTrue(original.ops.size()>=16);
        publish(db,original);
    }
    private static void publish(SQLiteDatabase db,ResearchWriteQueueR27.Batch work)throws Exception{
        db.beginTransaction();
        try{
            ResearchWriteQueueR27.execute(db,work,"CHART_CACHE");
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    private static void stale(SQLiteDatabase db,ResearchWriteQueueR27.Batch work){
        var rejected=assertThrows(IllegalStateException.class,()->publish(db,work));
        assertEquals("R27_WRITE_PRECONDITION:CHART_CACHE",rejected.getMessage());
    }
    @Test public void chartBatchCannotBeRelabelledDuringPublication()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE draws(issue TEXT,dirty INTEGER,_id INTEGER,open_time INTEGER,first_seen_at INTEGER,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
            prepare(db);
            db.execSQL("INSERT INTO draws(issue,dirty) VALUES('202611270001',0)");
            commit(db);
            var delayed=ChartCacheR27.build(db,null);
            db.execSQL("INSERT INTO draws(issue,dirty) VALUES('202611270002',0)");
            commit(db);
            stale(db,delayed);
            try(var c=db.rawQuery("SELECT payload_json FROM r27_chart_cache WHERE key='panel'",null)){
                assertEquals(14,c.getCount());
                while(c.moveToNext())assertEquals("202611270002",((Map<?,?>)JsonR27.parse(c.getString(0))).get("sourceIssue"));
            }
            var sameCalendar=ChartCacheR27.build(db,null);
            commit(db);
            stale(db,sameCalendar);
            var abort=ChartCacheR27.build(db,null);
            abort.guardAfter(writer->-1);
            var beforeRetry=ChartCacheR27.build(db,null);
            stale(db,abort);
            publish(db,beforeRetry); // proves rollback of the snapshot, including its row id
            stale(db,beforeRetry);
        }
    }
}
