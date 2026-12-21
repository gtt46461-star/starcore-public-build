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
import static com.ethk3.novaonepro.strategyv2.OrderDiscoveryR24.*;
import static com.ethk3.novaonepro.strategyv2.OrderStudyR24.*;

/** Synthetic, isolated SQLite. No publication or real-account writers. */
@RunWith(AndroidJUnit4.class)
@SuppressWarnings("unchecked")
public final class OrderStudyR24AndroidTest {
    private static final String BUILD=StatsR27.sha256("isolated-order-test").substring(0,40);
    private static Map<String,Object> map(Object o){return (Map<String,Object>)o;}
    private static EvolutionLoopR27.Pending evaluate(EvalContextR27 c,PolicySpecR27 p){
        var run=FormulaExecutionR24.evaluate(c,p);
        var x=new EvolutionLoopR27.Pending();
        x.spec=p;x.tau=run.tau;x.trace=run.trace;x.state="BORN";return x;
    }
    private static void persist(SQLiteDatabase db,Map<String,Object> stats)throws Exception{
        var sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
        sink.generation(stats);
        apply(db,sink.batch);
    }
    private static PolicySpecR27 source(PolicyAstR27.Node n,double rate){
        return new PolicySpecR27(n,2,PolicySpecR27.Rule.SCORE_QUANTILE,0,rate,1.,false,.03,.01,
                new PolicySpecR27.Meta("I06","SYNTHETIC_SOURCE",null,0,377,"isolated source"));
    }
    private static Map<String,Object> prior(EvalContextR27 c){
        var m=new LinkedHashMap<String,Object>();
        var all=new ArrayList<EvolutionLoopR27.Pending>();
        var keys=new ArrayList<String>();
        var candidates=new ArrayList<SuccessiveHalvingR27.Candidate>();
        for(var s:Arrays.asList(source(PolicyAstR27.leaf("trans1"),.42),
                source(PolicyAstR27.leaf("slot_match",4),.41),
                source(PolicyAstR27.leaf("receipt_transition",5),.45),
                source(PolicyAstR27.leaf("regime_transport",7),.34))){
            var x=evaluate(c,s);all.add(x);keys.add(s.policyHash());
            candidates.add(new SuccessiveHalvingR27.Candidate(s,x.trace,x.tau));
        }
        var pool=SuccessiveHalvingR27.run(candidates,c.split);
        m.put("birthBuildR24",BUILD);m.put("birthPolicyHashes",keys);m.put("datasetHash",c.data.datasetHash);
        BirthCohortR24.record(m,BUILD,0,c.split.selectSize(),all,pool);
        nominate(m,pool,c,0,6,new CreationBudgetR31(19,1L<<40,1L<<32),BUILD);
        assertNotNull(m.get(NEXT));return m;
    }
    @Test public void twoDonorsAndCounterfactualOutcomesReopenFromTheStoredGeneration()throws Exception{
        var d=ReplayDatasetR27.synthetic(1380,7246,null);
        var record=new LinkedHashMap<String,Object>();
        record.put("generation",1);record.put("birthBuildR24",BUILD);
        record.put("datasetHash",d.datasetHash);record.put("births",1);
        var paid=new CreationBudgetR31(19,1L<<40,1L<<32);
        String id;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            record.put(PREVIOUS,carry(map(JsonR27.parse(JsonR27.write(prior(c)))),c,1,BUILD));
            var spec=propose(c,1,6,paid,record,BUILD);
            assertNotNull(spec);id=spec.policyHash();
            var evaluated=evaluate(c,spec);
            var pending=Collections.singletonList(evaluated);
            record.put("birthPolicyHashes",Collections.singletonList(id));
            var entry=new SuccessiveHalvingR27.Candidate(spec,evaluated.trace,evaluated.tau);
            var group=SuccessiveHalvingR27.run(Collections.singletonList(entry),c.split);
            measure(record,pending,c,BUILD);
            assertNotNull(inspect(record,evaluated,c,1,6,paid,BUILD));
            BirthCohortR24.record(record,BUILD,1,c.split.selectSize(),pending,group);
            nominate(record,group,c,1,6,paid,BUILD);
            ResearchSheetR24.seal(record);
        }
        String expected=ResearchSheetR24.read(map(JsonR27.parse(JsonR27.write(record))),1,d.datasetHash);
        assertTrue(expected.contains("排序来源")&&expected.contains("已结")&&expected.contains(id.substring(0,12))
                &&expected.contains("未计入正式结算")&&expected.contains("选时来源"));
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("r24-order-",".db",app.getCacheDir());
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String sql:SchemaR27.DDL)db.execSQL(sql);
                persist(db,record);
                assertEquals("第 1 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                char[] unused=new char[DiscoverySummaryR24.BYTE_CAP/3+1];
                Arrays.fill(unused,'列');record.put("unrelatedFixture",new String(unused));
                persist(db,record);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);
                var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                int n=JsonR27.write(record).getBytes(StandardCharsets.UTF_8).length;
                assertTrue(n>DiscoverySummaryR24.BYTE_CAP&&n<DiscoveryPagesR24.LIMIT);
                String page=DiscoveryPagesR24.read(db,new CancellationSignal(),1,d.datasetHash,n);
                assertFalse(page.contains("unrelatedFixture"));
                assertEquals(expected,ResearchSheetR24.read(map(JsonR27.parse(page)),1,d.datasetHash));
                assertEquals("第 1 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                try(var cursor=db.rawQuery("SELECT detail_json,verified FROM r27_generation",null)){
                    assertTrue(cursor.moveToFirst());assertEquals(0,cursor.getInt(1));
                    var opened=map(JsonR27.parse(cursor.getString(0)));
                    var s=PolicySpecR27.parse((String)map(opened.get(PLAN)).get("formula"));
                    assertEquals(id,s.policyHash());
                    var donors=admitted(opened,s,c,1,6,paid,BUILD);
                    assertEquals(new LinkedHashSet<>(s.meta.parents),donors.keySet());
                    assertEquals(3+ARMS.size(),((List<?>)map(opened.get(REVIEW)).get("controls")).size());
                    assertNull(carry(opened,c,2,"different-build"));
                    assertFalse(cursor.moveToNext());
                }
                var forged=map(JsonR27.parse(JsonR27.write(record)));
                map(map(forged.get(REVIEW)).get("factorial")).put("interaction",3010000);
                ResearchSheetR24.seal(forged);
                persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                map(record.get(REVIEW)).put("formal",true);
                ResearchSheetR24.seal(record);persist(db,record);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
