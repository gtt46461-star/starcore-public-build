package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.lang.management.ManagementFactory;
import org.junit.Test;
import static org.junit.Assert.*;

/** Measure the actual two SQLite projections across the host JDBC cursor. */
public final class HotRead35Test {
    private static final int ROWS=1440;
    private static final String SQL_TAIL=",open_time,first_seen_at FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT "+ROWS;
    private static long measure(SQLiteDatabase db,boolean packed){
        String sql="SELECT issue,"+(packed?StoreR27.POSITIONS_SQL:"n1,n2,n3,n4,n5,n6,n7,n8,n9,n10")+SQL_TAIL;
        var meter=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        assertTrue(meter.isThreadAllocatedMemoryEnabled());
        int requests=0,rows=0;
        long id=Thread.currentThread().getId();
        long start=meter.getThreadAllocatedBytes(id);
        long clk=meter.getCurrentThreadCpuTime();
        for(int i=0;i<6;i++){
            try(Cursor r=db.rawQuery(sql,null)){
                assertEquals(packed?4:13,r.getColumnCount());
                while(r.moveToNext()){
                    if(packed){
                        assertEquals(Cursor.FIELD_TYPE_INTEGER,r.getType(1));
                        long bits=r.getLong(1);
                        requests+=2;
                        for(int j=1;j<=10;j++){assertEquals(j,bits&15);bits>>>=4;}
                        assertEquals(0,bits);
                    }else{
                        for(int j=1;j<=10;j++){
                            assertEquals(Cursor.FIELD_TYPE_INTEGER,r.getType(j));
                            assertEquals(j,r.getLong(j));
                            requests+=2;
                        }
                    }
                    rows++;
                }
            }
        }
        long cpu=meter.getCurrentThreadCpuTime()-clk;
        long bytes=meter.getThreadAllocatedBytes(id)-start;
        assertEquals(ROWS*6,rows);
        System.out.println("R35_WIRE packed="+packed+" rows="+rows+" positionReads="+requests
                +" heapBytesPerRow="+bytes/rows+" cpuNsPerRow="+cpu/rows);
        return bytes;
    }

    @Test public void noLossAndLessCursorMaterialization(){
        try(var db=SQLiteDatabase.create(null)){
            FoldStore35Test.populate(db,ROWS,2160000L);
            measure(db,false);measure(db,true);
            long old=measure(db,false);
            long after=measure(db,true);
            assertTrue("no reduction in materialized heap",after<old);
        }
    }
}
