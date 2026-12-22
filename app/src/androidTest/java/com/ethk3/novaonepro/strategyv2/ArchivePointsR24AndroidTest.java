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

    private static SQLiteDatabase splitRecord() {
        SQLiteDatabase db=SQLiteDatabase.create(null);
        db.execSQL("CREATE TABLE r30r1_analysis_run(run_id TEXT PRIMARY KEY,source_commit TEXT,status TEXT,summary_json TEXT)");
        StringBuilder source=new StringBuilder();
        for(int i=0;i<ArchiveStreamR24.PAGE-1;i++)source.append('x');
        source.append("中🙂").append("结算");
        db.execSQL("INSERT INTO r30r1_analysis_run VALUES('multi',?,'COMMITTED',?)",new Object[]{SOURCE,source.toString()});
        return db;
    }

    @Test public void byteOffsetsPreserveMultibyteBoundaryAndHonorCancellation() throws Exception {
        android.os.CancellationSignal signal=new android.os.CancellationSignal();
        try(SQLiteDatabase db=splitRecord();
            ArchiveStreamR24 stream=new ArchiveStreamR24(db,"multi",SOURCE,signal);
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
            byte[] chunk=new byte[4099];
            for(int n;(n=stream.read(chunk,1,4098))!=-1;)out.write(chunk,1,n);
            String full=out.toString("UTF-8");
            assertEquals("中🙂结算",full.substring(ArchiveStreamR24.PAGE-1));
            assertEquals(-1,stream.read());
            try(ArchiveStreamR24 other=new ArchiveStreamR24(db,"multi",SOURCE,signal)){
                assertEquals('x',other.read());
                signal.cancel();
                try{other.read();fail("cancelled read");}
                catch(android.os.OperationCanceledException expected){}
            }
        }
    }

    @Test public void revisionSwitchEvenAtSameLengthCannotJoinPages() throws Exception {
        try(SQLiteDatabase db=splitRecord();
            ArchiveStreamR24 stream=new ArchiveStreamR24(db,"multi",SOURCE,null)){
            assertEquals(ArchiveStreamR24.PAGE,stream.read(new byte[ArchiveStreamR24.PAGE]));
            db.execSQL("UPDATE r30r1_analysis_run SET summary_json=replace(summary_json,'结算','过期')");
            try{stream.read();fail("replaced row");}
            catch(java.io.IOException changed){assertEquals("RESEARCH_RECORD_CHANGED",changed.getMessage());}
            db.execSQL("UPDATE r30r1_analysis_run SET status='PENDING'");
            try(ArchiveStreamR24 other=new ArchiveStreamR24(db,"multi",SOURCE,null)){fail("uncommitted");}
            catch(java.io.IOException missing){assertEquals("MISSING_ORIGINAL_RESEARCH_SUMMARY",missing.getMessage());}
        }
    }
}
