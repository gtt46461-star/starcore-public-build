package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.IOException;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ObjectReadback35Test {
    static final String C=BuildConfig.SOURCE_COMMIT_R26,S=StatsR27.sha256("snapshot"),R=StatsR27.sha256("report");
    static Map<String,Object> capture(SQLiteDatabase db){
        Map<String,Object> mark=new LinkedHashMap<>();
        mark.put("sourceCommit",C);mark.put("factsReadAt",System.currentTimeMillis());
        Map<String,Object> data=new LinkedHashMap<>();
        data.put("chartReadbackR24",ChartReadbackR24.capture(db,null,true,null,null));
        var tables=new ArrayList<Map<String,Object>>();
        for(String id:ResearchTableAdaptersR30R1.ids())
            tables.add(ResearchTableAdaptersR30R1.readPageR31(db,id,null,0,8,null));
        data.put("researchTablesR31",tables);
        var doc=new LinkedHashMap<String,Object>();
        doc.put("objectIndex",ReportObjectIndexR30.buildProductionR31(new HashMap<>(),mark,data));
        doc.put("researchTables",tables);doc.put("snapshotWatermark",mark);
        return doc;
    }
    static JSONObject read(Map<?,?> doc)throws Exception{
        return new JSONObject(JsonR27.write(ObjectReadbackR35.capture(doc,C,S,R)));
    }
    @Test public void originalCountsCannotHideMissingTablesOrChangedVisit()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var doc=capture(db);
            JSONObject full=read(doc);
            String text=ObjectReadbackR35.render(full,C,S,R);
            assertTrue(text,text.contains("逻辑表 16 项 · 读取失败 16"));
            assertTrue(text,text.contains("首项异常  T01 读取失败"));
            System.out.println("R35_MISSING "+text);
            assertThrows(IOException.class,()->ObjectReadbackR35.render(full,C,S,S));
            assertThrows(IOException.class,()->ObjectReadbackR35.render(full,C,R,R));
            var other=full.getJSONObject("logicalTables");other.put("T01","EMPTY");
            assertThrows(IOException.class,()->ObjectReadbackR35.render(full,C,S,R));
        }
    }
    @SuppressWarnings("unchecked") @Test public void everyTablePageMustStillMatchBothOriginalReceipts()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            TableSources35Test.fill(db);
            var doc=capture(db);
            var full=read(doc);
            String text=ObjectReadbackR35.render(full,C,S,R);
            assertTrue(text,text.contains("逻辑表 16 项 · 已核实数据 16"));
            var copy=(Map<String,Object>)JsonR27.parse(JsonR27.write(doc));
            assertEquals(text,ObjectReadbackR35.render(read(copy),C,S,R));
            var t=(Map<String,Object>)((List<?>)copy.get("researchTables")).get(2);
            t.put("currentSourceRows",1L);
            assertThrows(IOException.class,()->read(copy));
            var index=(Map<String,Object>)copy.get("objectIndex");
            var group=(Map<String,Object>)index.get("logicalTables");
            for(var row:(List<Map<String,Object>>)group.get("objects"))
                if("T03".equals(row.get("id")))row.put("currentSourceRows",1L);
            assertThrows(IOException.class,()->read(copy));
            var other=(Map<String,Object>)JsonR27.parse(JsonR27.write(doc));
            var chart=ChartCensusR24AndroidTest.find((Map<String,Object>)other.get("objectIndex"),"researchCharts","R01");
            chart.put("shown",true);
            ((Map<String,Object>)chart.get("chartObservationR24")).put("shown",true);
            assertThrows(IOException.class,()->read(other));
        }
    }
}
