package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** Real single-SELECT encoder. Exercise both late evidence and its denominator under pressure. */
public final class InlineShare35Test {
    private static void verify(boolean dense){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT NOT NULL,key TEXT NOT NULL,payload_json TEXT NOT NULL,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
            for(int i=0;i<80;i++)db.execSQL("INSERT INTO r27_chart_cache VALUES('health',?,?,?)",
                    new Object[]{"item-"+i,i==0?"visible":"a".repeat(400),i});
            var q=new ReportSnapshotR30.Query(ReportSnapshotR30.metadata(db),new ArrayList<>());
            q.beginRowsets();
            for(int i=0;i<(dense?99:1);i++)add(q,"ordinary"+i);
            add(q,"tasks");add(q,"typedTaskProgress");add(q,"runtimeCaches");
            add(q,"chartObjectIndex");add(q,"repairFrameIndex");
            add(q,"researchCurrentHeadsR342");add(q,"researchCurrentActionsR342");
            add(q,"legacy");
            q.finishRowsets();
            int total=0,ordinary=0,tail=0;
            try(var c=db.rawQuery(q.sql(),null)){
                assertTrue(c.moveToFirst());
                for(int i=0;i<q.cells.size();i++){
                    var cell=q.cells.get(i);
                    if(cell.key.startsWith("total:")){assertEquals(80,c.getLong(i));continue;}
                    int bytes=cell.inlineEncodedByteBudget;
                    String encoded=c.getString(i);
                    assertTrue(bytes>0);
                    assertTrue(encoded.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=bytes);
                    total+=bytes;
                    String key=cell.key.substring(5);
                    if("tasks".equals(key)||"typedTaskProgress".equals(key))assertEquals(128*1024,bytes);
                    if("runtimeCaches".equals(key))assertEquals(64*1024,bytes);
                    if("ordinary0".equals(key))ordinary=bytes;
                    if("legacy".equals(key)){
                        tail=bytes;
                        assertTrue(encoded.startsWith("CUT_V1:\n"));
                        var items=ReportSnapshotR30.decode(encoded,cell.table,cell.fields);
                        assertFalse(items.isEmpty());assertTrue(items.size()<80);
                        assertEquals("visible",((Map<?,?>)items.get(0)).get("payload_json"));
                    }
                }
                assertFalse(c.moveToNext());
            }
            assertTrue(total<=768*1024);
            if(dense){assertEquals(768*1024,total);assertTrue(Math.abs(ordinary-tail)<=1);}
            else assertEquals(16*1024,tail);
            System.out.println("R35_LEGACY_BUDGET dense="+dense+" bytes="+total+" first="+ordinary+" last="+tail);
        }
    }
    private static void add(ReportSnapshotR30.Query q,String key){
        q.rows(key,"r27_chart_cache",new String[]{"key","payload_json"},"updated_at",80,null,1024);
    }
    @Test public void lateRowsShareSpaceWithTheFirstRows(){verify(true);}
    @Test public void smallReportsKeepTheOriginalBudget(){verify(false);}
}
