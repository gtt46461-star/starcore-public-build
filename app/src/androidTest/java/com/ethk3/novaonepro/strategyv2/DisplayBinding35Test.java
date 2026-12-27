package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import com.ethk3.novaonepro.ChartReadbackR24;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class DisplayBinding35Test {
    private static Map<?,?> inspect(SQLiteDatabase db,Map<String,Object> proof,String id){
        var input=Map.of("value",Map.of(id,Map.of("displayR24",proof)));
        var output=ChartReadbackR24.capture(db,null,true,input,null);
        assertEquals(47,output.size());
        return (Map<?,?>)output.get(id);
    }
    @Test public void replayActualDisplayAndRejectAReceiptFromAnotherRun()throws Exception{
        File path=ResearchDutyR24AndroidTest.file();
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                ResearchHeadR24AndroidTest.publish(db,ResearchHeadR24AndroidTest.create(db));
            }
            try(var db=SQLiteDatabase.openDatabase(path.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                var spec=ResearchHeadR24AndroidTest.spec;
                var head=new ResearchHeadR24.Reader(db).read(spec,null);
                var valid=VisualProofR24.audit(db,spec,head);
                assertEquals(valid.toString(),true,valid.get("verified"));
                var actual=inspect(db,valid,spec.id);
                assertEquals(actual.toString(),true,actual.get("verifiedSource"));
                assertNull(actual.get("shown"));
                for(String k:List.of("run_id","frame_id","dataset_hash","payload_hash","originalSha256","inputHash","source_commit")){
                    var changed=new LinkedHashMap<>(valid);changed.put(k,StatsR27.sha256("other"));
                    var wrong=inspect(db,changed,spec.id);
                    assertEquals(k,false,wrong.get("verifiedSource"));assertNull(wrong.get("produced"));
                    assertNull(wrong.get("validatedRun"));
                }
                var stop=new CancellationSignal();stop.cancel();
                try{ChartReadbackR24.capture(db,stop,true,null,null);fail("ignored cancel");}
                catch(OperationCanceledException expected){}
            }
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
}
