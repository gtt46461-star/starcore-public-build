package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.BuildConfig;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

@RunWith(AndroidJUnit4.class)
public class ResearchHeadR24AndroidTest {
    static final String VIEW="R05",MISSING="ORIGINAL_SELECT_FAILURE_PARENT_REQUIRED";
    static final ResearchGraphSpecsR30R1.Spec spec=ResearchGraphSpecsR30R1.ALL.get(4);
    public static ReplayDatasetR27 create(SQLiteDatabase db)throws Exception{
        return create(db,1400);
    }
    public static ReplayDatasetR27 create(SQLiteDatabase db,int length)throws Exception{
        ReplayDatasetR27 data=PinColdR24AndroidTest.create(db,length,false);
        for(String sql:ResearchActionSchemaR33.DDL)db.execSQL(sql);
        for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_evolution_cursor("))db.execSQL(sql);
        return data;
    }
    public static void waitForStudents(SQLiteDatabase db,ReplayDatasetR27 data)throws Exception{
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        ResearchHeadR24.appendWait(b,db,VIEW,data,System.currentTimeMillis());
        apply(db,b);
    }
    public static String publish(SQLiteDatabase db,ReplayDatasetR27 data)throws Exception{
        long revision=ResearchInputPinR30R1.admittedRevisionR341(db,data.datasetHash),at=System.currentTimeMillis();
        db.execSQL("INSERT OR REPLACE INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",
                new Object[]{RuntimeR27.LOOP,0,0,data.datasetHash,"1","{}",at});
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);
            EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            String students=StatsR27.sha256(""),receipt=StatsR27.sha256(ResearchObservatoryR30R1.sourceWatermarkR335(db,VIEW));
            String key=ResearchHeadR24.key(VIEW,data.datasetHash,revision,students,receipt);
            assertEquals(VIEW,spec.id);
            Map<String,Object> frame=ResearchObservatoryR30R1.compute(VIEW,ctx,Collections.emptyList(),revision);
            frame.put("dependencyR24",key);frame.put("studentHashR24",students);frame.put("receiptHashR24",receipt);
            assertEquals(MISSING,frame.get("reason"));
            ResearchWriteQueueR27.Batch b=ResearchObservatoryR30R1.productR335(db,VIEW,spec.measure,ctx,revision,frame,932,at);
            ResearchObservatoryR30R1.appendHeadR335(b,VIEW,key,frame,at);apply(db,b);
            assertTrue(ResearchHeadR24.current(db,spec,data,revision,key));
            assertFalse(ResearchHeadR24.current(db,spec,data,revision,StatsR27.sha256("different page")));
            return (String)frame.get("runId");
        }
    }
    private static Map<String,Object> head(SQLiteDatabase db){return new ResearchHeadR24.Reader(db).read(spec,null);}
    private static void unknown(SQLiteDatabase db){
        Map<?,?> value=head(db);
        assertEquals(false,value.get("verified"));assertNull(value.get("reason"));
        assertEquals("CURRENT_REASON_UNKNOWN",value.get("authority"));
    }
    @Test public void oldTablesNewSchedulerWaitThenActiveContext()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 data;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                data=create(db);
                db.execSQL("INSERT INTO r33_research_input_head VALUES('R05',?,'WAITING_SOURCE','OLD_PARENT_MISSING',NULL,'legacy',NULL,NULL,1)",
                        new Object[]{StatsR27.sha256("legacy")});
                unknown(db);waitForStudents(db,data);waitForStudents(db,data);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals("1",AtomLedgerR24AndroidTest.count(db,"r30r1_analysis_run WHERE status='HEAD_OBSERVATION_R24'"));
                assertEquals("0",AtomLedgerR24AndroidTest.count(db,"r30r1_analysis_run WHERE status='COMMITTED'"));
                Map<?,?> observation=head(db);
                assertEquals("SCHEDULER_OBSERVATION_R24",observation.get("authority"));assertNull(observation.get("source_run"));
                assertEquals("WAITING_STUDENT_DATASET",observation.get("reason"));
                String run=publish(db,data);
                assertEquals(run,head(db).get("source_run"));
                assertEquals(MISSING,head(db).get("reason"));
                db.execSQL("UPDATE r27_evolution_cursor SET dataset_hash=?",new Object[]{StatsR27.sha256("changed")});
                unknown(db);
                db.execSQL("UPDATE r27_evolution_cursor SET dataset_hash=?",new Object[]{data.datasetHash});
                assertEquals(run,head(db).get("source_run"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void immutableRunAndInputsMustReopenBeforeAttribution()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            ReplayDatasetR27 data=create(db);
            String run=publish(db,data);
            String clause=" WHERE run_id='"+run+"'";
            assertEquals(BuildConfig.SOURCE_COMMIT_R26,head(db).get("source_commit"));
            for(String change:new String[]{"source_commit='"+StatsR27.sha256("old").substring(0,40)+"'",
                    "role='TRAIN'","source_revision=source_revision+1","through_ordinal=through_ordinal+1",
                    "summary_json=replace(summary_json,'SELECT','FUTURE')","status='ARCHIVED'"}){
                db.beginTransaction();
                try{db.execSQL("UPDATE r30r1_analysis_run SET "+change+clause);unknown(db);}finally{db.endTransaction();}
                assertEquals(MISSING,head(db).get("reason"));
            }
            for(String change:new String[]{"reason='OLD_PARENT_MISSING'","input_hash=NULL","source_run=NULL",
                    "producer_method='x'","dependency_key='"+StatsR27.sha256("wrong")+"'","state='PRODUCED'","observed_at=1"}){
                db.beginTransaction();
                try{db.execSQL("UPDATE r33_research_input_head SET "+change);unknown(db);}finally{db.endTransaction();}
            }
            db.execSQL("DELETE FROM r30r1_research_measure"+clause);
            unknown(db);
            assertEquals("SEPARATE_PAIRED_PRODUCER",new ResearchHeadR24.Reader(db)
                    .read(ResearchGraphSpecsR30R1.ALL.get(5),null).get("authority"));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
