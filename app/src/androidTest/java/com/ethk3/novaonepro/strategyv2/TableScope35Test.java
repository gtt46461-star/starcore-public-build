package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TableWindowR24AndroidTest.*;

public final class TableScope35Test {
    static Map<String,Object> capture(SQLiteDatabase db,Map<String,String> filter,long offset){
        return ResearchTableAdaptersR30R1.readPageR31(db,"T01",filter,offset,2,new CancellationSignal());
    }
    @Test public void receiptRemainsTheQueryThatRan()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema(db);for(int i=0;i<5;i++)insert(db,i);
            var bound=new HashMap<>(Map.of("role","SELECT"));
            var out=capture(db,bound,0);
            String digest=(String)out.get("receiptSha256");
            assertEquals(5L,out.get("totalRetained"));assertEquals(3L,out.get("totalMatchingRows"));
            assertEquals(3L,out.get("currentSourceRows"));assertEquals(2,rows(out).size());
            assertEquals("SELECT",row(out,0).get("role"));
            bound.put("role","TRAIN");
            assertEquals(Map.of("role","SELECT"),out.get("filters"));
            var original=new LinkedHashMap<>(out);
            original.remove("receiptSha256");
            assertEquals(digest,StatsR27.sha256(JsonR27.write(original)));
            assertThrows(UnsupportedOperationException.class,()->((Map<?,?>)out.get("filters")).clear());
            assertThrows(UnsupportedOperationException.class,()->row(out,0).clear());
            assertThrows(UnsupportedOperationException.class,()->rows(out).clear());
            assertEquals(2L,capture(db,bound,0).get("totalMatchingRows"));
        }
    }
    @Test public void noRowsNoMatchEndReadFailureAndCancelStaySeparate(){
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            assertEquals("SOURCE_EMPTY",capture(db,null,0).get("reason"));
            insert(db,0);
            var miss=capture(db,Map.of("role","TRAIN"),0);
            assertEquals("FILTER_NO_MATCH",miss.get("reason"));assertEquals(1L,miss.get("totalRetained"));
            assertEquals(0L,miss.get("totalMatchingRows"));
            var end=capture(db,Map.of("role","SELECT"),1);
            assertEquals("PAGE_EXHAUSTED",end.get("reason"));assertEquals(1L,end.get("totalMatchingRows"));
            assertEquals("EMPTY_NO_ROWS",end.get("status"));
            assertEquals(false,end.get("hasMore"));assertTrue(rows(end).isEmpty());
            db.execSQL("DROP TABLE r30r1_analysis_run");
            var failure=capture(db,null,0);
            assertEquals("READ_ERROR",failure.get("status"));
            assertFalse((boolean)failure.get("totalKnown"));
            assertNull(failure.get("totalMatchingRows"));assertNotNull(failure.get("reason"));
            var signal=new CancellationSignal();signal.cancel();
            assertThrows(OperationCanceledException.class,()->ResearchTableAdaptersR30R1.readPageR31(db,"T01",null,0,1,signal));
        }
    }
}
