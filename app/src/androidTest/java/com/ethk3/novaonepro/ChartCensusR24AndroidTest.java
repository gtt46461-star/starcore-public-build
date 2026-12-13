package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ChartCensusR24AndroidTest {
    private static final String ID="p04_seven_counters",ISSUE="202601010001";
    private static void put(SQLiteDatabase db,long at,String object,boolean corrupt){
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("title","unit");row.put("kind","LINE");row.put("status","READY");
        row.put("window","source");row.put("source","test");row.put("note","test");
        row.put("objectId",object);
        Map<String,Object> p=new LinkedHashMap<>();
        p.put("label","group zero");p.put("value",0L);p.put("n",0L);p.put("details","observed");
        row.put("points",Collections.singletonList(p));
        ChartCacheR27.sealR31(row,ISSUE,at);
        if(corrupt)p.put("value",1);
        db.execSQL("INSERT OR REPLACE INTO r27_chart_cache VALUES(?,'panel',?,?)",new Object[]{ID,JsonR27.write(row),at});
    }
    static Map<String,Object> find(Map<String,Object> input,String group,String id){
        for(Object raw:(List<?>)((Map<?,?>)input.get(group)).get("objects")){
            @SuppressWarnings("unchecked") Map<String,Object> item=(Map<String,Object>)raw;
            if(id.equals(item.get("objectId")))return item;
        }
        throw new AssertionError(id);
    }
    @Test public void originalAndIndexAndVisitBoundIndependently()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE draws(issue,dirty)");
            db.execSQL("INSERT INTO draws VALUES('"+ISSUE+"',0)");
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id,key,payload_json,updated_at,PRIMARY KEY(panel_id,key))");
            Map<String,Object> data=new LinkedHashMap<>();
            data.put("chartObjectIndex",Collections.singletonList(Collections.singletonMap("panel_id",ID)));
            Map<String,Object> mark=Collections.singletonMap("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
            long t=System.currentTimeMillis();
            for(int mode=0;mode<5;mode++){
                put(db,mode==1?t-110000:t,mode==3?"p11_eprocess":ID,mode==2);
                Map<String,Object> obs=ChartReadbackR24.capture(db,null,mode!=4,null,null);
                data.put("chartReadbackR24",obs);
                Map<String,Object> row=find(ReportObjectIndexR30.build(Collections.emptyMap(),mark,data),"legacyCharts",ID);
                assertTrue(Boolean.TRUE.equals(row.get("historicalProducedByIndex")));
                if(mode==0){
                    assertEquals(47,obs.size());
                    assertEquals(row.toString(),true,row.get("produced"));
                }else assertNull("old, invalid or unpinned "+mode,row.get("produced"));
                assertNull(row.get("shown"));
            }
            CancellationSignal stop=new CancellationSignal();stop.cancel();
            try{ChartReadbackR24.capture(db,stop,true,null,null);fail("ignored cancellation");}
            catch(OperationCanceledException expected){}
        }
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ResearchGraphSpecsR30R1.Spec spec=ResearchGraphSpecsR30R1.ALL.get(4);
            ReplayDatasetR27 d=ResearchHeadR24AndroidTest.create(db);
            ResearchHeadR24AndroidTest.publish(db,d);
            String[] before=ProjectionGuardR24AndroidTest.load(db,spec.id);
            for(String hash:new String[]{StatsR27.sha256("{}"),StatsR27.sha256("bad").substring(1),
                    String.format(Locale.ROOT,"%064d",0).replace('0','Z')}){
                db.execSQL("INSERT INTO r30r1_chart_cache VALUES(?,?,?,'{}',?,?)",new Object[]{spec.id,hash,before[0],hash,0});
            }
            Map<String,Object> counts=ChartReadbackR24.census(db,spec,null);
            assertEquals(counts.toString(),1,counts.get("verifiedRuns"));
            assertEquals(1,counts.get("verifiedFrames"));assertEquals(4,counts.get("checked"));
            assertEquals(3,counts.get("rejected"));assertEquals(1L,counts.get("distinctRuns"));
            System.out.println("R24_CENSUS "+JsonR27.write(counts));
        }
    }
}
