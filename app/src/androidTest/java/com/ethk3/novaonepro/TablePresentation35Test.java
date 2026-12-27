package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class TablePresentation35Test {
    @Test public void humanAndJsonRenderingsComeFromTheVerifiedPage()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            TableSources35Test.fill(db);
            for(String id:ResearchTableAdaptersR30R1.ids()){
                var page=TableWindowR24.read(db,id,null,0,5,null,new CancellationSignal());
                var presentation=new TablePresentationR24(page,ResearchTablesActivityR31.describe(page));
                assertEquals(id,page.get("receiptSha256"),presentation.receipt);
                assertEquals(id,JsonR27.write(page),String.join("",presentation.original));
                String detail=String.join("",presentation.detail);
                assertTrue(id,detail.contains("本页 5 行 · 匹配 5 · 库中保留 5"));
                if("T03".equals(id)||"T11".equals(id)){
                    assertTrue(id,detail.contains("6号 21.00%"));
                    assertTrue(id,detail.contains("10号 12.00%"));
                    assertTrue(id,detail.contains("已从原始概率读回"));
                }
                var changed=new TreeMap<>(page);changed.put("totalRetained",7L);
                assertThrows(IllegalArgumentException.class,()->new TablePresentationR24(changed,""));
            }
            var miss=TableWindowR24.read(db,"T01",Collections.singletonMap("dataset_hash","absent"),0,5,null,new CancellationSignal());
            assertTrue(ResearchTablesActivityR31.describe(miss).contains("当前筛选未匹配"));
            db.execSQL("DELETE FROM r27_expert_proposal");
            var empty=TableWindowR24.read(db,"T08",null,0,5,null,new CancellationSignal());
            assertTrue(ResearchTablesActivityR31.describe(empty).contains("尚无保留记录"));
        }
    }
}
