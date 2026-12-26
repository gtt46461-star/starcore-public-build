package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;

public final class SourceCapacity35Test {
    @Test public void allWindowsAreActualContiguousCommittedRows()throws Exception{
        File f=File.createTempFile("capacity35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){seed(db,5000);}
            try(var db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                long before=System.nanoTime();
                var h=capture(db,5000);
                long after=System.nanoTime();
                assertEquals(h.reason,5000,h.depth);
                assertTrue(h.body().length<640*1024);
                assertEquals(Arrays.asList(3,5,10,20,24,30,50,64,100,120,200,300,500,1000,2000,3400,5000),
                        new java.util.ArrayList<>(h.supports().values()));
                var decoded=VisibleHistoryR35.decode(h.body(),h.id,h.database,TARGET);
                assertEquals(h.id,decoded.id);
                assertEquals(h.history().get(0).issue,decoded.history().get(0).issue);
                assertEquals(BASE,h.history().get(h.depth-1).issue);
                assertThrows(IllegalStateException.class,()->capture(db,5001));
                String hash=V51RuntimeInputR36.freeze(h.history(),request(TARGET,P+304,P+60000)).historyHash;
                assertEquals(hash,V51RuntimeInputR36.freeze(capture(db,240).history(),request(TARGET,P+304,P+60000)).historyHash);
                System.out.println("SYNTHETIC PIT depth="+h.depth+" bytes="+h.body().length+" fullReadMs="+(after-before)/1e6+" freeze240="+hash+" windows="+h.supports());
                long[] ns=new long[50];
                for(int k=0;k<ns.length;k++){
                    long start=System.nanoTime();
                    assertEquals(240,capture(db,240).depth);
                    ns[k]=System.nanoTime()-start;
                }
                Arrays.sort(ns);
                System.out.println("SYNTHETIC JDBC visible240 n="+ns.length+" p50="+ns[24]/1e6+" p95="+ns[47]/1e6+" max="+ns[49]/1e6+" ms");
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
