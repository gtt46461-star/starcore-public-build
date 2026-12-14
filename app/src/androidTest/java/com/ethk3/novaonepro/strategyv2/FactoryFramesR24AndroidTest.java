package com.ethk3.novaonepro.strategyv2;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class FactoryFramesR24AndroidTest {
    static String sample(){
        byte[] content=new byte[640*1024];new Random(411).nextBytes(content);
        return JsonR27.write(Collections.singletonMap("noise",Base64.getEncoder().encodeToString(content)));
    }
    static String store(SQLiteDatabase db,String raw)throws Exception{
        FactoryDesignR24AndroidTest.schema(db);
        var b=new ResearchWriteQueueR27.Batch();
        var header=FactoryFramesR24.checkpoint(b,"owner",raw,AT);apply(db,b,true);
        assertTrue(header.contains(FactoryFramesR24.FORMAT));
        assertEquals(3,FactoryDesignR24AndroidTest.size(db,FactoryFramesR24.PANEL));
        assertTrue(value(db,"SELECT max(length(payload_json)) FROM r27_chart_cache")<=FactoryFramesR24.FRAME);
        return header;
    }
    static void broken(SQLiteDatabase db,String id,String header){
        try{FactoryFramesR24.open(db,null,id,header,true);fail("accepted invalid data");}
        catch(IllegalArgumentException expected){assertTrue(expected.getMessage().startsWith("R24_FACTORY_"));}
    }
    @Test public void missingWrongOwnerOrChangedPageIsNotRecoverableAsAnOutcome()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var raw=sample();String header=store(db,raw);
            var b=new ResearchWriteQueueR27.Batch();
            assertEquals(raw,FactoryFramesR24.open(db,b,"owner",header,true));
            broken(db,"foreign",header);
            assertEquals(Integer.valueOf(0),b.before.call(db));
            db.execSQL("UPDATE r27_chart_cache SET payload_json='!'||substr(payload_json,2) WHERE key LIKE '%/1'");
            broken(db,"owner",header);assertTrue(b.before.call(db)<0);
            db.execSQL("DELETE FROM r27_chart_cache WHERE key LIKE '%/0'");
            broken(db,"owner",header);
        }
    }
    @Test public void rollbackPreservesPredecessorAndClearsOnlyReplacedCheckpoint()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var raw=sample();String header=store(db,raw);
            var immutable=new ResearchWriteQueueR27.Batch();
            String original=FactoryFramesR24.original(immutable,"owner",raw,AT);apply(db,immutable,true);
            var b=new ResearchWriteQueueR27.Batch();
            String compact=FactoryFramesR24.checkpoint(b,"owner","{}",AT+1);
            apply(db,b,false);
            assertEquals(raw,FactoryFramesR24.open(db,null,"owner",header,true));
            apply(db,b,true);
            assertEquals("{}",FactoryFramesR24.open(db,null,"owner",compact,true));
            broken(db,"owner",header);
            assertEquals(raw,FactoryFramesR24.open(db,null,"owner",original,false));
            assertEquals(3,FactoryDesignR24AndroidTest.size(db,FactoryFramesR24.PANEL));
        }
    }
}
