package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;

/** Pinned 240-row SQLite fixture. CPU cost only, never a device deadline claim. */
public final class HistoryTiming35 {
    @Test public void captureThenCompareDecodedRowsBeforeCommit() {
        var timer=ManagementFactory.getThreadMXBean();
        assertTrue(timer.isCurrentThreadCpuTimeSupported());
        try(var db=SQLiteDatabase.create(null)){
            seed(db,240);
            var original=capture(db,240);
            assertEquals(240,original.depth);
            long[] refreeze=new long[30],check=new long[30];
            for(int i=0;i<refreeze.length;i++){
                long t=timer.getCurrentThreadCpuTime();
                var repeat=capture(db,240);
                refreeze[i]=(timer.getCurrentThreadCpuTime()-t)/1000;
                assertArrayEquals(original.body(),repeat.body());
                var decoded=VisibleHistoryR35.decode(repeat.body(),repeat.id,repeat.database,repeat.target);
                db.beginTransaction();
                try{
                    t=timer.getCurrentThreadCpuTime();
                    decoded.recheck(db);
                    check[i]=(timer.getCurrentThreadCpuTime()-t)/1000;
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
            }
            System.out.println("R35_240_CPU_US capture="+Arrays.toString(refreeze)+" recheck="+Arrays.toString(check));
        }
    }
}
