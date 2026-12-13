package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class GenerationEvidenceR24AndroidTest {
    static Map<String,Object> map(Object... pairs){
        Map<String,Object> out=new LinkedHashMap<>();
        for(int i=0;i<pairs.length;i+=2)out.put((String)pairs[i],pairs[i+1]);
        return out;
    }
    static Map<String,Object> policy(int p){
        PolicySpecR27 spec=new PolicySpecR27(PolicyAstR27.leaf("freq",p,32),p,PolicySpecR27.Rule.MARGIN,
                0,0,1,false,0,0,IdeaFamilyR27.meta("I09","TEST",0,0,"controlled comparison"));
        return map("spec",spec.fullJson(),"tau",1.0,"kind","MAIN","seed",0L,"evaluationDatasetHash","data");
    }
    static void schema(SQLiteDatabase db){
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:FrozenConfirmationStoreR30.DDL)db.execSQL(sql);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER)");
        db.execSQL("INSERT INTO draws VALUES('202611240101',0)");
    }
    static void generation(SQLiteDatabase db,int number,String loop,String dataset,String policy){
        db.execSQL("INSERT INTO r27_generation(generation,loop,dataset_hash,births,rejected,no_op,duplicates,survivors,retired,champion_hash,verified,detail_json,started_at,finished_at) "+
                "VALUES(?,?,?,1,0,0,0,1,0,?,0,?,1,11)",new Object[]{number,loop,dataset,policy,"{\"counters\":{}}"});
    }
    static FrozenConfirmationR30.Task record(SQLiteDatabase db,int n,boolean verified,double paired,boolean repeat)throws Exception{
        return record(db,n,verified,paired,repeat,false);
    }
    static Map<String,Object> score(int hits){
        return map("split",SplitR27.HOLDOUT,"nSched",16L,"nAct",8L,"hits",(long)hits,"skippedGap",1L,"hitRate",hits/8d);
    }
    static FrozenConfirmationR30.Task record(SQLiteDatabase db,int n,boolean verified,double paired,boolean repeat,boolean arms)throws Exception{
        Map<String,Object> shuffled=policy(3),random=policy(4);
        shuffled.put("kind","NULL");random.put("kind","I00");
        FrozenConfirmationR30.Task task=FrozenConfirmationR30.Task.parse(JsonR27.write(map("dataset","data","sourceCommit","fixture",
                "generation",(long)n,"block",5L+n,"from",16L,"to",32L,"frozenAt",12L,"nullRequired",false,
                "champion",policy(1),"previous",policy(2),"null",arms?shuffled:null,"i00",arms?random:null)));
        FrozenConfirmationR30.Result report=new FrozenConfirmationR30.Result(map("taskKey",task.key,"datasetHash",task.datasetHash,
                "confirmationOutsideEvolution",true,"holdoutBlock",task.block,"frozenAt",task.frozenAt,
                "pairedLcbVsPrevious",paired,"verified",verified,"status","COMPLETED",
                "championHoldout",arms?score(4):null,"nullHoldout",arms?score(2):null,"i00Holdout",arms?score(1):null));
        generation(db,n,RuntimeR27.LOOP,task.datasetHash,task.champion.policyHash);
        db.execSQL("INSERT INTO r30_frozen_confirm(task_key,policy_hash,dataset_hash,block_id,generation,packet_json,created_at) VALUES(?,?,?,?,?,?,?)",
                new Object[]{task.key,task.champion.policyHash,task.datasetHash,task.block,n,task.json(),12});
        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        FrozenConfirmationStoreR30.complete(batch,task,report);
        FrozenConfirmationStoreR30.generationReport(batch,db,n,task,report);
        AtomLedgerR24AndroidTest.apply(db,batch);
        if(repeat){
            generation(db,n+1,RuntimeR27.LOOP,task.datasetHash,task.champion.policyHash);
            batch=new ResearchWriteQueueR27.Batch();
            FrozenConfirmationStoreR30.generationReport(batch,db,n+1,task,report);
            AtomLedgerR24AndroidTest.apply(db,batch);
        }
        return task;
    }

    @Test public void exactCurvesSuccessionAndHistoricalPages()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            FrozenConfirmationR30.Task t=record(db,4,true,.01,true,true);
            generation(db,7,"MAIN","old","before");
            for(int i=6;i<=11;i++)generation(db,i,RuntimeR27.LOOP,"data","empty");
            Map<?,?> curves=ChartCacheR27.generationHoldout(db);
            List<?> points=(List<?>)curves.get("points");
            assertEquals(8,points.size());
            Map<?,?> first=(Map<?,?>)points.get(0);
            assertEquals(first.toString(),.5,first.get("value"));assertEquals(.25,first.get("open"));
            assertEquals(.125,first.get("expected"));
            assertNull(((Map<?,?>)points.get(1)).get("value"));
            Map<?,?> events=ChartCacheR27.evolutionEvents(db);
            assertEquals("LINES",events.get("kind"));
            List<?> line=(List<?>)events.get("points");
            assertEquals(1L,((List<?>)((Map<?,?>)line.get(0)).get("stack")).get(6));
            assertEquals(0L,((List<?>)((Map<?,?>)line.get(1)).get("stack")).get(6));
            GenerationWindowR24.Page page=GenerationWindowR24.page(db,false,"",0,null,null);
            assertEquals(2,page.count);
            String body=GenerationWindowR24.page(db,false,"",1,page.anchor,null).body;
            assertTrue(body,body.contains(t.key)&&body.contains("复用 G4")&&body.contains("命中 4 / 8"));
            assertFalse(body.contains("before"));
            assertTrue(GenerationWindowR24.page(db,true,"G7",0,null,null).body.contains("before"));
            assertTrue(GenerationWindowR24.page(db,false,t.champion.policyHash,0,null,null).body.contains(t.key));
            generation(db,12,RuntimeR27.LOOP,"next","new");
            assertThrows(IllegalStateException.class,()->GenerationWindowR24.page(db,false,"",1,page.anchor,null));
            assertEquals(1,((List<?>)ChartCacheR27.generationHoldout(db).get("points")).size());
            db.execSQL("UPDATE r27_generation SET null_champion_holdout_hr=0.75 WHERE generation=4");
            body=GenerationWindowR24.page(db,false,"G4",0,null,null).body;
            assertTrue(body,body.contains("原件冲突")&&body.contains("SCORE_GAPS_1"));
        }
    }
    static ReportR27.R30Input report(SQLiteDatabase db){
        ReportSnapshotR30.Query q=new ReportSnapshotR30.Query(ReportSnapshotR30.metadata(db),new ArrayList<>());
        ReportSnapshotR30.rowsets(q);
        Map<String,Object> data=new LinkedHashMap<>(),facts=new LinkedHashMap<>();
        for(ReportSnapshotR30.Cell cell:q.cells)if("data:evolution".equals(cell.key)){
            assertNotNull(cell.fields);
            try(Cursor c=db.rawQuery("SELECT "+cell.sql,null)){
                assertTrue(c.moveToFirst());
                String encoded=c.getString(0);
                GenerationEvidenceR24.scope(facts,encoded);
                data.put("evolution",ReportSnapshotR30.decode(encoded,cell.table,cell.fields));
            }
        }
        assertTrue(data.containsKey("evolution"));
        return new ReportR27.R30Input(facts,map("latestIssue","202611240101"),data,Collections.emptyList());
    }
    static Map<String,Object> compare(SQLiteDatabase db){
        ReportR27.R30Input chart=ReportSnapshotR30.captureChartsR31(db),chapter=report(db);
        assertTrue(chart.errors.toString(),chart.errors.isEmpty());
        assertEquals("202611240101",chart.watermark.get("latestIssue"));
        assertEquals(chapter.data.get("evolution"),chart.data.get("evolution"));
        Map<String,Object> a=ReportChartsR30.evolution(chart),b=ReportChartsR30.evolution(chapter);
        for(String k:new String[]{"points","status","plottedGenerations","verifiedIndependentImprovements","reusedEvidenceNotCounted",
                "sourceConflicts","unknownRecords","unplottedRecords","loop","datasetHash","evidenceWindow"})assertEquals(k,a.get(k),b.get(k));
        return a;
    }
    @Test public void originalWriterSupportsVerifiedFailedAndReusedWithoutHidingNegativeValues()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);record(db,1,true,.012,true);record(db,3,false,-.02,false);
            generation(db,10,"MAIN","other","x");
            generation(db,0,RuntimeR27.LOOP,"different","y");
            Map<String,Object> panel=compare(db);
            assertEquals("READY",panel.get("status"));assertEquals(RuntimeR27.LOOP,panel.get("loop"));
            assertEquals(2,panel.get("excludedOtherScopeRows"));
            assertEquals(2,panel.get("plottedGenerations"));assertEquals(1,panel.get("verifiedIndependentImprovements"));
            assertEquals(1,panel.get("reusedEvidenceNotCounted"));assertEquals(0,panel.get("sourceConflicts"));
            List<?> points=(List<?>)panel.get("points");
            assertEquals(.012,((Map<?,?>)points.get(0)).get("value"));assertNull(((Map<?,?>)points.get(1)).get("value"));
            assertEquals(-.02,((Map<?,?>)points.get(2)).get("value"));
            assertEquals(false,panel.get("independentFutureEvidence"));
            System.out.println("P15_SOURCE_REOPEN controlled MAIN_REPAIR1 +0.012 reused=null -0.02 legacy=1 differentDataset=1");
        }
    }

    @Test public void outerAndFrozenSourcesCannotBeSubstituted()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);record(db,4,true,.03,false);
            for(String edit:new String[]{"r27_generation SET verified=0","r27_generation SET paired_lcb=0.02",
                    "r27_generation SET champion_hash='other'","r30_frozen_confirm SET generation=8",
                    "r30_frozen_confirm SET dataset_hash='other'","r30_frozen_confirm SET policy_hash='other'",
                    "r30_frozen_confirm SET task_key='other'","r30_frozen_confirm SET state='PENDING'",
                    "r30_frozen_confirm SET verified=0","r30_frozen_confirm SET result_json='{}'",
                    "r30_frozen_confirm SET packet_json='{}'","r30_frozen_confirm SET completed_at=1",
                    "r30_frozen_confirm SET block_id=block_id+1"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+edit);
                    Map<String,Object> p=compare(db);
                    assertEquals(edit,"DATA_CONFLICT",p.get("status"));assertEquals(0,p.get("plottedGenerations"));
                    assertTrue(((List<?>)p.get("points")).isEmpty());
                }finally{db.endTransaction();}
            }
            db.beginTransaction();
            try{
                db.execSQL("INSERT INTO r30_frozen_confirm(task_key,policy_hash,dataset_hash,block_id,generation,packet_json,created_at) "+
                        "SELECT 'copy',policy_hash,dataset_hash,block_id,generation,packet_json,created_at FROM r30_frozen_confirm");
                assertEquals("DATA_CONFLICT",compare(db).get("status"));
            }finally{db.endTransaction();}
            for(String field:new String[]{"packet_json","result_json","detail_json"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+(field.equals("detail_json")?"r27_generation":"r30_frozen_confirm")+
                            " SET "+field+"=?",new Object[]{new String(new char[66000]).replace('\0','z')});
                    Map<String,Object> p=compare(db);
                    assertEquals("UNKNOWN_ORIGINAL",p.get("status"));assertEquals(1,p.get("unknownRecords"));
                }finally{db.endTransaction();}
            }
            db.execSQL("ALTER TABLE r27_generation RENAME TO original_generation");
            db.execSQL("CREATE TABLE r27_generation AS SELECT generation,loop,dataset_hash,champion_hash,paired_lcb,detail_json,finished_at FROM original_generation");
            Map<String,Object> old=compare(db);
            assertEquals("UNKNOWN_ORIGINAL",old.get("status"));
            Map<?,?> missing=(Map<?,?>)((List<?>)old.get("unplottedRecords")).get(0);
            assertEquals("UNKNOWN_VERIFICATION_FIELD",missing.get("confirmationState"));
        }
    }
}
