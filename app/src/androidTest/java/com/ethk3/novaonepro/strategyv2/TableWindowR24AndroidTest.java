package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class TableWindowR24AndroidTest {
    static void schema(SQLiteDatabase db){
        for(String sql:ResearchSchemaR30R1.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r30r1_"))db.execSQL(sql);
    }
    static String id(int i){return "run-"+(100+i);}
    static void insert(SQLiteDatabase db,int i){
        db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,2,0,350,'input','COMMITTED','{}',?)",
                new Object[]{id(i),"d"+i,"p"+i,i%2==0?"SELECT":"TRAIN",
                        i%3==0?"old":BuildConfig.SOURCE_COMMIT_R26,i/5});
    }
    static Map<String,Object> page(SQLiteDatabase db,String id,Map<String,String> filters,long offset,String previous){
        return TableWindowR24.read(db,id,filters,offset,20,previous,new CancellationSignal());
    }
    static List<?> rows(Map<?,?> page){return (List<?>)page.get("rows");}
    static Map<?,?> row(Map<?,?> page,int i){return (Map<?,?>)rows(page).get(i);}
    @Test public void originalViewsKeepMissingAndEmptySeparateAndUseTheSameReadAsReport(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            for(String sql:SchemaR27.DDL)db.execSQL(sql);
            schema(db);db.execSQL(BehaviorSignatureR30.DDL);
            for(String[] definitions:new String[][]{AtomPublicationStoreR31.DDL,ModelSurfaceStoreR30.DDL,
                    DecisionExplanationStoreR30.DDL,FrozenConfirmationStoreR30.DDL,RuntimeSchemaR26.DDL})
                for(String sql:definitions)if(sql.startsWith("CREATE TABLE IF NOT EXISTS ")||sql.startsWith("CREATE VIEW IF NOT EXISTS "))db.execSQL(sql);
            int checked=0;
            for(String id:ResearchTableAdaptersR30R1.ids()){
                Map<String,Object> p=page(db,id,null,0,null);
                assertEquals(id+" "+p.get("reason"),"EMPTY_NO_ROWS",p.get("status"));
                assertEquals(0L,p.get("totalMatchingRows"));assertEquals(false,p.get("hasMore"));
                assertEquals(64,((String)p.get("browseVersion")).length());
                assertEquals(ResearchTableAdaptersR30R1.readPageR31(db,id,null,0,8,null).get("rows"),p.get("rows"));
                checked++;
            }
            assertEquals(16,checked);
            db.execSQL("DROP TABLE r27_expert_proposal");
            assertEquals("READ_ERROR",ResearchTableAdaptersR30R1.readPageR31(db,"T08",null,0,8,null).get("status"));
            try{page(db,"T08",null,0,null);fail();}catch(RuntimeException expected){assertNotNull(expected.getMessage());}
            CancellationSignal signal=new CancellationSignal();signal.cancel();
            try{TableWindowR24.read(db,"T01",null,0,20,null,signal);fail();}catch(OperationCanceledException expected){}
            System.out.println("R24_TABLE_VIEWS EMPTY="+checked+" missing rejected canceled rejected");
        }
    }
    @Test public void pinnedRunOrderAndFilterAndSameSizeRewrites(){
        Map<String,String> selection=Collections.singletonMap("role","SELECT");
        for(int mutation=0;mutation<5;mutation++)try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);for(int i=0;i<40;i++)insert(db,i);
            Map<String,Object> first=page(db,"T01",null,0,null);
            String version=(String)first.get("browseVersion");
            assertEquals(40L,first.get("totalRetained"));
            assertEquals(26L,first.get("currentSourceRows"));
            assertEquals(20L,first.get("nextOffset"));assertEquals(true,first.get("hasMore"));
            Map<String,Object> second=page(db,"T01",null,20,version);
            assertEquals(false,second.get("hasMore"));
            List<String> keys=new ArrayList<>(),original=new ArrayList<>();
            for(Map<?,?> p:Arrays.asList(first,second))for(Object row:rows(p))keys.add((String)((Map<?,?>)row).get("run_id"));
            try(Cursor c=db.rawQuery("SELECT run_id FROM r30r1_analysis_run ORDER BY recorded_at DESC,run_id",null)){
                while(c.moveToNext())original.add(c.getString(0));
            }
            assertEquals(40,new HashSet<>(keys).size());assertEquals(original,keys);
            assertEquals(first.get("rows"),page(db,"T01",null,0,version).get("rows"));
            assertEquals(20L,page(db,"T01",selection,0,null).get("totalMatchingRows"));
            try{page(db,"T01",selection,20,version);fail();}catch(TableWindowR24.Changed expected){}
            switch(mutation){
                case 0:insert(db,40);break;
                case 1:db.execSQL("DELETE FROM r30r1_analysis_run WHERE run_id='run-103'");break;
                case 2:db.execSQL("UPDATE r30r1_analysis_run SET recorded_at=99 WHERE run_id='run-102'");break;
                case 3:db.execSQL("UPDATE r30r1_analysis_run SET summary_json='[]' WHERE run_id='run-106'");break;
                default:db.execSQL("DELETE FROM r30r1_analysis_run WHERE run_id='run-102'");insert(db,40);
            }
            try{page(db,"T01",null,20,version);fail("mutation "+mutation);}catch(TableWindowR24.Changed expected){}
            assertNotEquals(version,page(db,"T01",null,0,null).get("browseVersion"));
        }
    }
    @Test public void originalCapacityFailureIsAddressableAndNotAnEmptyPage(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);insert(db,1);insert(db,2);
            db.execSQL("UPDATE r30r1_analysis_run SET summary_json=? WHERE run_id=?",new Object[]{new String(new char[270000]).replace('\0','a'),id(1)});
            Map<String,Object> p=page(db,"T01",null,0,null);
            assertEquals("READ_ERROR",p.get("status"));assertEquals(true,p.get("hasMore"));
            assertEquals(1L,p.get("nextOffset"));assertEquals(0L,p.get("blockedOffset"));
            assertEquals(id(2),row(page(db,"T01",null,1,(String)p.get("browseVersion")),0).get("run_id"));
        }
    }

    @Test public void largeLivePagesMustMatchThePriorPreviewAndExposeScope(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_expert_proposal(generation INTEGER,expert TEXT,proposal_json TEXT,policy_hash TEXT,recorded_at INTEGER)");
            db.execSQL("WITH RECURSIVE c(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM c WHERE n<"+
                    (TableWindowR24.MAX_MANIFEST_ROWS+1)+") INSERT INTO r27_expert_proposal SELECT n,'e','{}','p',n FROM c");
            Map<String,Object> first=page(db,"T08",null,0,null);
            assertTrue(first.get("paginationConsistency").toString().contains("NO_GLOBAL_SNAPSHOT"));
            String preview=(String)first.get("nextBrowseVersion");
            Map<String,Object> second=page(db,"T08",null,20,preview);
            assertEquals(preview,second.get("browseVersion"));
            assertEquals((long)TableWindowR24.MAX_MANIFEST_ROWS-19,row(second,0).get("generation"));
            db.execSQL("UPDATE r27_expert_proposal SET proposal_json='[]' WHERE generation=?",
                    new Object[]{TableWindowR24.MAX_MANIFEST_ROWS-25});
            try{page(db,"T08",null,20,preview);fail("same-count replacement accepted");}catch(TableWindowR24.Changed expected){}
        }
    }
    @Test public void cpuClockIntervalsGrantsAndUnknownDenominatorsStaySeparate(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);insert(db,0);
            ResearchPoolR27.TaskCostsR24 probe=new ResearchPoolR27.TaskCostsR24();
            probe.recordWindow("grow",12500000L,15,45);probe.recordWindow("grow",0,60,92);
            List<Map<String,Object>> tasks=probe.snapshot("session");
            Map<String,Object> point=new LinkedHashMap<>();
            point.put("label","grow");point.put("n",3);point.put("value",12.5);point.put("progressSession","session");
            Map<String,Object> grant=new LinkedHashMap<>();
            grant.put("session","session");grant.put("task","grow");grant.put("requestedMs",200);
            grant.put("status","OPEN");grant.put("grants100",1);grant.put("grants200",1);grant.put("unknownCpu",0);
            grant.put("grantedMs",300);grant.put("observedCpuNs",12500000);grant.put("read",2);
            Map<String,Object> frame=new LinkedHashMap<>();
            frame.put("actualTaskCpu",tasks);frame.put("points",Collections.singletonList(point));
            frame.put("series",Collections.singletonList("本会话计算CPU毫秒"));
            frame.put("resourceWindowsR24",Collections.singletonMap("windows",Collections.singletonList(grant)));
            Map<String,Object> source=new LinkedHashMap<>();source.put("viewId","R16");source.put("frame",frame);
            String payload=JsonR27.write(source);
            db.execSQL("INSERT INTO r30r1_research_measure VALUES(?,'R16','RESEARCH_BUDGET','parent','block',0,1,1,NULL,NULL,NULL,?)",new Object[]{id(0),payload});
            Map<String,Object> p=page(db,"T09",null,0,null);
            assertEquals(String.valueOf(p.get("reason")),"READ_OK",p.get("status"));
            Map<?,?> row=row(p,0);
            assertEquals("CURRENT",row.get("tier"));assertEquals("OTHER_SOURCE_COMMIT",row.get("buildAttribution"));
            assertEquals(0L,p.get("currentSourceRows"));
            assertEquals("SESSION_TASK_CPU_MS",row.get("unit"));assertEquals("SHARE_OF_RESEARCH_BUDGET",row.get("legacyUnit"));
            Map<?,?> obj=(Map<?,?>)((List<?>)row.get("objects")).get(0);
            assertNull(obj.get("n"));assertEquals(3L,obj.get("pendingWork"));assertEquals(12.5,obj.get("value"));
            Map<?,?> evidence=(Map<?,?>)row.get("budgetEvidence");
            assertNull(evidence.get("shareOfBudget"));
            Map<?,?> task=(Map<?,?>)((List<?>)evidence.get("taskMeasurements")).get(0);
            assertEquals(2L,task.get("quanta"));assertEquals(15L,task.get("observedFromElapsedMs"));assertEquals(92L,task.get("observedThroughElapsedMs"));
            Map<?,?> applied=(Map<?,?>)((List<?>)evidence.get("recentExecutionWindows")).get(0);
            assertEquals(200L,applied.get("requestMsPerQuantum"));assertEquals(300L,applied.get("sumGrantedMs"));
            for(String changed:new String[]{payload.replace("12500000","12500001"),payload.replace("12.5","12.6"),
                    payload.replace("\"grantedMs\":300","\"grantedMs\":301"),
                    payload.replace("\"progressSession\":\"session\"","\"progressSession\":\"wrong\""),
                    payload.replace("\"observedThroughElapsedMs\":92","\"observedThroughElapsedMs\":5")}){
                assertNotEquals(payload,changed);
                db.execSQL("UPDATE r30r1_research_measure SET payload_json=?",new Object[]{changed});
                try{page(db,"T09",null,0,(String)p.get("browseVersion"));fail();}catch(TableWindowR24.Changed expected){}
                assertEquals("READ_ERROR",page(db,"T09",null,0,null).get("status"));
            }
            db.execSQL("UPDATE r30r1_research_measure SET payload_json=?",new Object[]{payload});
            db.execSQL("UPDATE r30r1_analysis_run SET source_commit=?",new Object[]{BuildConfig.SOURCE_COMMIT_R26});
            try{page(db,"T09",null,0,(String)p.get("browseVersion"));fail();}catch(TableWindowR24.Changed expected){}
            assertEquals("SAME_SOURCE_COMMIT",row(page(db,"T09",null,0,null),0).get("buildAttribution"));
        }
    }
}
