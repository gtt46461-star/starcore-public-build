package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ArchivePointsR24AndroidTest {
    private static final String SOURCE="5237b265a27fe5ad27fd842901c445d5f8c27749";
    @Test public void largeExpertArchiveMaintainsVisibleProjectionAndDigestOfUnseenPrograms(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r30r1_analysis_run(run_id TEXT PRIMARY KEY,source_commit TEXT,status TEXT,summary_json TEXT)");
            StringBuilder program=new StringBuilder();
            for(int i=0;i<3600;i++)program.append("knowledge");
            Map<String,Object> original=new LinkedHashMap<>();
            original.put("viewId","R09");
            List<Object> points=new ArrayList<>();
            for(int i=0;i<80;i++){
                Map<String,Object> row=new LinkedHashMap<>();
                row.put("actualAst",program.toString());row.put("details",program.substring(0,800));
                row.put("label","expert "+i);row.put("value",(long)i);
                row.put("n",100L);points.add(row);
            }
            original.put("points",points);
            Map<String,Object> summary=new LinkedHashMap<>();summary.put("frame",original);
            summary.put("sourceContract",Collections.singletonMap("source",SOURCE));
            String document=JsonR27.write(summary);
            assertTrue(document.length()>2*1024*1024);
            db.execSQL("INSERT INTO r30r1_analysis_run VALUES('old',?,'COMMITTED',?)",new Object[]{SOURCE,document});
            var result=ResearchOriginalR335.readForDisplay(db,"old",SOURCE,null);
            assertEquals(StatsR27.sha256(document),result.originalHash);
            String full=StatsR27.sha256(JsonR27.write(original));
            assertEquals(full,result.frameHash);
            original.put("originalMachineFrameSha256",full);
            result.displayR24.put("originalMachineFrameSha256",full);
            assertEquals(JsonR27.write(ResearchFrameBoundR30R1.project(original,true)),
                    JsonR27.write(ResearchFrameBoundR30R1.project(result.displayR24,true)));
            assertFalse(JsonR27.write(result.displayR24).contains("actualAst"));
            String second=document.replaceFirst("knowledge","Knowledge");
            db.execSQL("UPDATE r30r1_analysis_run SET summary_json=?",new Object[]{second});
            assertNotEquals(full,ResearchOriginalR335.readForDisplay(db,"old",SOURCE,null).frameHash);
            try{ResearchOriginalR335.readForDisplay(db,"old",SOURCE+"0",null);fail();}
            catch(IllegalStateException stopped){assertEquals("RESEARCH_ORIGINAL_COMMIT",stopped.getMessage());}
        }
    }
}
