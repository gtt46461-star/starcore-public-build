package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TableWindowR24AndroidTest.*;

/** Five disjoint source records per view. Deliberately mixes current and old
 * source commits. This is a rendering/origin fixture, never a quality run. */
public final class TableSources35Test {
    private static String cost(){
        Map<String,Object> p=new LinkedHashMap<>();
        p.put("label","M_LEAF/nodes=7");p.put("value",0.0125);p.put("n",256L);
        p.put("lower",-0.002);p.put("upper",0.027);
        p.put("parentHash",StatsR27.sha256("parent"));p.put("childHash",StatsR27.sha256("child"));
        p.put("operator","M_LEAF");p.put("nodeCost",7L);p.put("perObjectCpuNs",null);
        p.put("costScope",ResearchMeasureProjectionR31.NODE_COST_SCOPE);
        Map<String,Object> f=new LinkedHashMap<>();f.put("role","SELECT");f.put("mean_gain",null);
        f.put("points",Collections.singletonList(p));
        Map<String,Object> s=new LinkedHashMap<>();s.put("viewId","R10");
        s.put("inputHash",StatsR27.sha256("frame"));s.put("frame",f);
        return JsonR27.write(s);
    }
    public static void fill(SQLiteDatabase db)throws Exception{
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        schema(db);db.execSQL(BehaviorSignatureR30.DDL);
        for(String[] batch:new String[][]{AtomPublicationStoreR31.DDL,ModelSurfaceStoreR30.DDL,
                DecisionExplanationStoreR30.DDL,FrozenConfirmationStoreR30.DDL,RuntimeSchemaR26.DDL})
            for(String sql:batch)if(sql.startsWith("CREATE TABLE IF NOT EXISTS ")||
                    sql.startsWith("CREATE VIEW IF NOT EXISTS "))db.execSQL(sql);
        for(int i=0;i<5;i++){
            insert(db,i);TableProbability35Test.freeze(db,i,true);
            String key=id(i);
            db.execSQL("INSERT INTO r27_atom_score VALUES(?,?,'data',1,NULL,NULL,NULL,0,NULL,NULL,0,'LIVE',1,'{}',?)",
                    new Object[]{key,i,i});
            for(String kind:new String[]{"FAILURE_PRESCRIPTION","ATOM_PAIRED_GAIN","MOLECULE_SYNERGY",
                    "OPERATOR_GAIN_COST","FUSION_COMPLEMENTARITY"}){
                db.execSQL("INSERT INTO r30r1_research_measure VALUES(?,?,?,'parent','block',0,1,1,NULL,NULL,NULL,?)",
                        new Object[]{key,kind+"-"+key,kind,"OPERATOR_GAIN_COST".equals(kind)?cost():"{}"});
            }
            db.execSQL("INSERT INTO r30_behavior_dup VALUES('data','probes','sig',?,'dropped','lab',?)",new Object[]{key,i});
            db.execSQL("INSERT INTO r27_expert_proposal VALUES(?,?,'{}','policy',?)",new Object[]{i,key,i});
            db.execSQL("INSERT INTO r27_chart_cache VALUES('calibration-r30',?,'{}',?)",new Object[]{key,i});
            db.execSQL("INSERT INTO r30_frozen_confirm(task_key,policy_hash,dataset_hash,block_id,generation,packet_json,created_at)"+
                    " VALUES(?,'policy','data',?,1,'{}',?)",new Object[]{key,i,i});
            db.execSQL("INSERT INTO r30r1_task_progress VALUES(?,'35','UNIT',3,4,1,3,2,2,1,'session',?,'artifact')",
                    new Object[]{key,i});
            db.execSQL("INSERT INTO r30r1_proposal VALUES(?,?,'parent','kind','{}',?,'REJECTED','fixture',?)",
                    new Object[]{key,key,StatsR27.sha256("{}"),i});
            db.execSQL("INSERT INTO r30_decision_explain VALUES(?,'key','entry',0,0,'DENIED',0,'FIRST','[]','{}',?)",
                    new Object[]{key,i});
        }
        db.execSQL("INSERT INTO r27_chart_cache VALUES('other-panel','wrong','{}',0)");
        db.execSQL("INSERT INTO r30r1_research_measure VALUES(?,'other','OTHER','parent','block',0,1,1,NULL,NULL,NULL,'{}')",
                new Object[]{id(0)});
    }
    static final String[] KEY={"","run_id","atom_id","target_ordinal","run_id","run_id","run_id","kept_policy","expert",
            "run_id","run_id","target_ordinal","policy_hash","task_key","task_id","proposal_id","issue"};
    static List<String> check(SQLiteDatabase db){
        List<String> receipts=new ArrayList<>();
        for(int n=1;n<KEY.length;n++){
            String id=String.format(Locale.ROOT,"T%02d",n);
            var report=ResearchTableAdaptersR30R1.readPageR31(db,id,null,0,8,null);
            assertEquals(id+" "+report.get("reason"),"READ_OK",report.get("status"));
            assertEquals(id,5L,report.get("totalMatchingRows"));assertEquals(id,5L,report.get("totalRetained"));
            assertEquals(id,5,rows(report).size());
            if(Arrays.asList(1,4,5,6,9,10,15).contains(n))assertEquals(id,3L,report.get("currentSourceRows"));
            else assertNull(id,report.get("currentSourceRows"));
            String prior=null;List<Object> seen=new ArrayList<>();
            for(int offset=0;offset<5;offset+=2){
                var part=TableWindowR24.read(db,id,null,offset,2,prior,new CancellationSignal());
                assertEquals(id,"READ_OK",part.get("status"));
                assertEquals(id,report.get("totalMatchingRows"),part.get("totalMatchingRows"));
                assertEquals(id,report.get("currentSourceRows"),part.get("currentSourceRows"));
                assertEquals(id,offset<4,part.get("hasMore"));
                assertEquals(id,Math.min(2,5-offset),rows(part).size());
                seen.addAll(rows(part));prior=(String)part.get("nextBrowseVersion");
                // Recompute the complete receipt on each opening. Only its time
                // and connection-local version fields may differ after reopening.
                var body=new TreeMap<>(part);
                Object receipt=body.remove("receiptSha256");
                assertEquals(id,receipt,StatsR27.sha256(JsonR27.write(body)));
                for(String field:List.of("readStartedAt","totalCountObservedAt","readFinishedAt","readSourceVersion"))
                    body.remove(field);
                receipts.add(StatsR27.sha256(JsonR27.write(body)));
            }
            assertEquals(id,rows(report),seen);
            boolean desc=Arrays.asList(3,7,8,11,13,15,16).contains(n);
            for(int j=0;j<seen.size();j++){
                int index=desc?4-j:j;
                String want=(n==3||n==11)?Long.toString(3501120L+index):id(index);
                assertEquals(id,want,String.valueOf(((Map<?,?>)seen.get(j)).get(KEY[n])));
            }
            assertThrows(id,TableWindowR24.Changed.class,()->TableWindowR24.read(db,id,null,2,2,"foreign",new CancellationSignal()));
            var cancelled=new CancellationSignal();cancelled.cancel();
            assertThrows(id,OperationCanceledException.class,()->TableWindowR24.read(db,id,null,0,2,null,cancelled));
            System.out.println("R35_TABLE "+id+" pages=3 rows=5 ordered="+StatsR27.sha256(JsonR27.write(seen)));
        }
        return receipts;
    }
    @Test public void persistedPagesAgreeWithTheOriginalOrderingAndReport()throws Exception{
        File path=File.createTempFile("tables35-",".db",androidx.test.platform.app.InstrumentationRegistry
                .getInstrumentation().getTargetContext().getCacheDir());
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){fill(db);}
            byte[] before=Files.readAllBytes(path.toPath());
            List<String> expected;
            try(var db=SQLiteDatabase.openDatabase(path.getPath(),null,SQLiteDatabase.OPEN_READONLY)){expected=check(db);}
            try(var db=SQLiteDatabase.openDatabase(path.getPath(),null,SQLiteDatabase.OPEN_READONLY)){assertEquals(expected,check(db));}
            assertEquals(48,expected.size());assertEquals(48,new HashSet<>(expected).size());
            assertArrayEquals(before,Files.readAllBytes(path.toPath()));
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
}
