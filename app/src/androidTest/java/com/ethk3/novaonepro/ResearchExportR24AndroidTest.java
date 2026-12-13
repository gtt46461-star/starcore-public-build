package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** The two presentation paths must assign the same source, or neither may
 * attribute a reason to a new version/window. Private rotating fixture only. */
@RunWith(AndroidJUnit4.class)
public final class ResearchExportR24AndroidTest {
    private static Map<?,?> chart(File file,String label,String expected)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            ReportR27.R30Input snapshot=ReportSnapshotR30.capture(db);
            assertEquals(BuildConfig.SOURCE_COMMIT_R26,snapshot.watermark.get("sourceCommit"));
            Map<String,Object> doc=ReportR29.document(ReportR29.fromSnapshotR30(snapshot));
            Map<?,?> category=(Map<?,?>)((Map<?,?>)doc.get("objectIndex")).get("researchCharts");
            ResearchVisualDataR82.Panel panel=new ResearchWorkbenchRepositoryR30R1.Page(db,0)
                    .read(ResearchGraphSpecsR30R1.ALL.get(4),null);
            assertTrue(panel.note,panel.note.contains(expected));
            for(Object item:(List<?>)category.get("objects")){
                Map<?,?> view=(Map<?,?>)item;
                if("R05".equals(view.get("objectId"))){
                    Map<?,?> evidence=(Map<?,?>)view.get("researchEvidenceR342");
                    assertEquals(evidence.toString(),label,evidence.get("currentReasonScope"));
                    if("CURRENT_REASON_UNKNOWN".equals(label)){
                        assertNull(evidence.get("latestDependencyHead"));
                        assertNotNull(evidence.get("historicalDependencyHead"));
                        assertNotEquals("ORIGINAL_SELECT_FAILURE_PARENT_REQUIRED",view.get("notProducedReason"));
                        assertNotEquals("OLD_PARENT_MISSING",view.get("notProducedReason"));
                    }else{
                        Map<?,?> verified=(Map<?,?>)evidence.get("latestDependencyHead");
                        assertEquals(expected.startsWith("RESEARCH_PROJECTION_")?
                                "ORIGINAL_SELECT_FAILURE_PARENT_REQUIRED":expected,verified.get("reason"));
                        assertEquals(BuildConfig.SOURCE_COMMIT_R26,verified.get("source_commit"));
                    }
                    assertFalse(db.inTransaction());
                    return view;
                }
            }
            throw new AssertionError("Missing R05");
        }
    }
    @Test public void realExportAndWorkbenchReadThroughUpgrade()throws Exception{
        android.content.Context context=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("r24research",".db",context.getCacheDir());
        try{
            ReplayDatasetR27 data;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                data=ResearchHeadR24AndroidTest.create(db);
                db.beginTransaction();
                try{RuntimeObservationScopeR341.installWithinTransaction(db);db.setTransactionSuccessful();}
                finally{db.endTransaction();}
                db.execSQL("INSERT INTO r33_research_input_head VALUES('R05',?,'WAITING_SOURCE','OLD_PARENT_MISSING',NULL,'legacy',NULL,NULL,1)",
                        new Object[]{StatsR27.sha256("old")});
            }
            assertEquals("CURRENT_REASON_UNKNOWN",chart(file,"CURRENT_REASON_UNKNOWN","待观察").get("notProducedReason"));
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){ResearchHeadR24AndroidTest.waitForStudents(db,data);}
            assertEquals("WAITING_STUDENT_DATASET",chart(file,"SCHEDULER_OBSERVATION_R24","WAITING_STUDENT_DATASET").get("notProducedReason"));
            String run;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){run=ResearchHeadR24AndroidTest.publish(db,data);}
            Map<?,?> intact=chart(file,"COMMITTED_RUN_R24","ORIGINAL_SELECT_FAILURE_PARENT_REQUIRED");
            assertEquals(String.valueOf(intact.get("displayProofR24")),true,intact.get("verifiedCurrentDisplay"));
            assertEquals("DISPLAY_RECOMPUTED_FROM_ORIGINAL",((Map<?,?>)intact.get("displayProofR24")).get("status"));
            String[] before;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                before=ProjectionGuardR24AndroidTest.load(db,"R05");
                ProjectionGuardR24AndroidTest.replace(db,"R05",before,"reason","FORGED",true);
            }
            Map<?,?> rejected=chart(file,"COMMITTED_RUN_R24","RESEARCH_PROJECTION_RECOMPUTED_VALUE");
            assertEquals(false,rejected.get("verifiedCurrentDisplay"));
            assertEquals("DISPLAY_REJECTED",((Map<?,?>)rejected.get("displayProofR24")).get("status"));
            assertNull(rejected.get("runtimeReference"));
            assertNotNull(rejected.get("displayRejection"));
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("UPDATE r30r1_chart_cache SET payload_json=?,frame_id=?,payload_hash=? WHERE view_id='R05' AND run_id=?",
                        new Object[]{before[1],before[2],before[3],before[0]});
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("UPDATE r27_evolution_cursor SET dataset_hash=?",new Object[]{StatsR27.sha256("dataset2")});
            }
            chart(file,"CURRENT_REASON_UNKNOWN","历史帧");
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("UPDATE r27_evolution_cursor SET dataset_hash=?",new Object[]{data.datasetHash});
                db.execSQL("UPDATE r30r1_analysis_run SET role='TRAIN' WHERE run_id=?",new Object[]{run});
            }
            Map<?,?> unowned=chart(file,"CURRENT_REASON_UNKNOWN","RESEARCH_PROJECTION_OWNER");
            assertNotEquals(true,unowned.get("verifiedCurrentDisplay"));
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("UPDATE r30r1_analysis_run SET role='SELECT',source_commit=? WHERE run_id=?",
                        new Object[]{StatsR27.sha256("old").substring(0,40),run});
                db.execSQL("DELETE FROM r30r1_chart_cache");
            }
            chart(file,"CURRENT_REASON_UNKNOWN","待观察");
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
