package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;
import static com.ethk3.novaonepro.strategyv2.ActionStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.INNOVATION;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.PARTITION;

/** Synthetic, isolated SQLite. No publication or real-account writers. */
@RunWith(AndroidJUnit4.class)
@SuppressWarnings("unchecked")
public final class TransportStudyR24AndroidTest {
    private static final String BUILD=StatsR27.sha256("isolated-transport-test").substring(0,40);
    private static Map<String,Object> map(Object o){return (Map<String,Object>)o;}
    private static EvolutionLoopR27.Pending evaluate(EvalContextR27 c,PolicySpecR27 p){
        var run=FormulaExecutionR24.evaluate(c,p);
        var x=new EvolutionLoopR27.Pending();
        x.spec=p;x.tau=run.tau;x.trace=run.trace;x.state="BORN";return x;
    }
    private static Map<String,Object> generation(EvalContextR27 c){
        var left=new PolicySpecR27(leaf("crosscond",2),1,PolicySpecR27.Rule.SCORE_QUANTILE,
                0,.32,1,true,.003,.015,IdeaFamilyR27.meta("I03","GENERATE",0,831,"matrix"));
        var right=new PolicySpecR27(leaf("knn",2,5),1,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,
                IdeaFamilyR27.meta("I03","GENERATE",0,314,"alternative"));
        var pair=new SuccessiveHalvingR27.Result();
        var parents=Arrays.asList(evaluate(c,left),evaluate(c,right));
        for(var row:parents)pair.survivors.add(new SuccessiveHalvingR27.Candidate(row.spec,row.trace,row.tau));
        var birth=new LinkedHashMap<String,Object>();
        birth.put("birthBuildR24",BUILD);birth.put("datasetHash",c.data.datasetHash);
        birth.put("birthPolicyHashes",Arrays.asList(left.policyHash(),right.policyHash()));
        BirthCohortR24.record(birth,BUILD,0,c.split.selectSize(),parents,pair);
        var paid=new CreationBudgetR31(19,1L<<40,1L<<32);
        nominate(birth,pair,c,0,6,paid);
        var stats=new LinkedHashMap<String,Object>();
        stats.put("generation",1);stats.put("datasetHash",c.data.datasetHash);
        stats.put(PREVIOUS,carry(map(JsonR27.parse(JsonR27.write(birth))),c,1,BUILD));
        assertNotNull(stats.get(PREVIOUS));
        var pending=new ArrayList<EvolutionLoopR27.Pending>();
        for(String role:new String[]{INNOVATION,PARTITION}){
            var learned=propose(c,1,6,role,paid,stats);
            assertNotNull(String.valueOf(map(stats.get(KEY+role)).get("state")),learned);
            pending.add(evaluate(c,learned));
        }
        measure(stats,pending,c);
        for(String role:new String[]{INNOVATION,PARTITION}){
            var verdict=map(stats.get(PAIR+role));
            assertEquals(Boolean.FALSE,verdict.get("formal"));
            assertEquals(11,((List<?>)verdict.get("controls")).size());
        }
        stats.put("births",pending.size());
        ResearchSheetR24.seal(stats);
        return stats;
    }
    private static void persist(SQLiteDatabase db,Map<String,Object> stats)throws Exception{
        var sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
        sink.generation(stats);
        apply(db,sink.batch);
    }
    @Test public void originalPagedReceiptSurvivesReopenAndRejectsWrongCredit()throws Exception{
        var d=ReplayDatasetR27.synthetic(2500,9191,null);
        Map<String,Object> record;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            record=generation(c);
        }
        String expected=ResearchSheetR24.read(map(JsonR27.parse(JsonR27.write(record))),1,d.datasetHash);
        assertTrue(expected.contains("十位置误差传递")&&expected.contains("共同与分歧号码的条件分解"));
        assertTrue(expected.contains("11 项对照")&&expected.contains("未计入正式结算"));
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("r24-transport-",".db",app.getCacheDir());
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String sql:SchemaR27.DDL)db.execSQL(sql);
                persist(db,record);
                assertEquals("第 1 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                char[] unused=new char[DiscoverySummaryR24.BYTE_CAP/3+1];
                Arrays.fill(unused,'列');record.put("unrelatedFixture",new String(unused));
                persist(db,record);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                int n=JsonR27.write(record).getBytes(StandardCharsets.UTF_8).length;
                assertTrue(n>DiscoverySummaryR24.BYTE_CAP&&n<DiscoveryPagesR24.LIMIT);
                String page=DiscoveryPagesR24.read(db,new CancellationSignal(),1,d.datasetHash,n);
                assertFalse(page.contains("unrelatedFixture"));
                assertEquals(expected,ResearchSheetR24.read(map(JsonR27.parse(page)),1,d.datasetHash));
                assertEquals("第 1 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                var forged=map(JsonR27.parse(JsonR27.write(record)));
                var audit=map(map(forged.get(KEY+PARTITION)).get("forward"));
                audit.put("partitionCommonHits",Arrays.asList(1,0,0,0));
                ResearchSheetR24.seal(forged);
                persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                map(record.get(PAIR+INNOVATION)).put("formal",true);
                ResearchSheetR24.seal(record);persist(db,record);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                try(var cursor=db.rawQuery("SELECT count(*),max(verified) FROM r27_generation",null)){
                    assertTrue(cursor.moveToFirst());assertEquals(1,cursor.getInt(0));assertEquals(0,cursor.getInt(1));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
