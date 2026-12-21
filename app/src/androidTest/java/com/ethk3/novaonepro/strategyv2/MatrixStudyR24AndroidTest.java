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
import static com.ethk3.novaonepro.strategyv2.MatrixLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixStudyR24.*;

/** Synthetic, isolated SQLite. No publication or real-account writers. */
@RunWith(AndroidJUnit4.class)
@SuppressWarnings("unchecked")
public final class MatrixStudyR24AndroidTest {
    private static final String BUILD=StatsR27.sha256("isolated-matrix-test").substring(0,40);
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
    @Test public void committedStudyRestoresItsExactProgramAndRejectsARehashedCalendar()throws Exception{
        var d=ReplayDatasetR27.synthetic(1280,7246,null);
        var record=new LinkedHashMap<String,Object>();
        record.put("generation",0);
        record.put("birthBuildR24",BUILD);
        record.put("datasetHash",d.datasetHash);
        record.put("births",1);
        String id;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var paid=new CreationBudgetR31(19,1L<<40,1L<<32);
            var all=propose(c,0,6,1,paid,record,BUILD);
            assertEquals(1,all.size());
            var spec=all.get(0);
            assertNotNull(spec);id=spec.policyHash();
            assertNotNull(admitted(map(JsonR27.parse(JsonR27.write(record))),spec,c,0,6,paid,BUILD));
            var evaluated=evaluate(c,spec);
            var pending=Collections.singletonList(evaluated);
            record.put("birthPolicyHashes",Collections.singletonList(id));
            var group=new SuccessiveHalvingR27.Result();
            var entry=new SuccessiveHalvingR27.Candidate(spec,evaluated.trace,evaluated.tau);
            entry.retiredRound="R0";entry.retiredReason="BELOW_HALF_BY_PAIRED_U";group.retired.add(entry);
            measure(record,pending,c,BUILD);
            assertNotNull(inspect(record,evaluated,c,0,6,paid,BUILD));
            BirthCohortR24.record(record,BUILD,0,c.split.selectSize(),pending,group);
            nominate(record,c,0,BUILD);
            assertNotNull(record.get(NEXT));
            ResearchSheetR24.seal(record);
        }
        String expected=ResearchSheetR24.read(map(JsonR27.parse(JsonR27.write(record))),0,d.datasetHash);
        assertTrue(expected.contains("多窗口矩阵")&&expected.contains("观望")&&expected.contains(id.substring(0,12))
                &&expected.contains("未计入正式结算")&&expected.contains("新增命中")
                &&expected.contains("历史补训")&&expected.contains("超长期 1000 期")
                &&expected.contains("分开比较相邻历史区间")&&expected.contains("模型内变更")&&expected.contains("换号复核")
                &&expected.contains("分段转移学习")&&expected.contains("原记录行距")
                &&expected.contains("分窗口换号学习")&&expected.contains("近期反转"));
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("r24-matrix-",".db",app.getCacheDir());
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String sql:SchemaR27.DDL)db.execSQL(sql);
                persist(db,record);
                assertEquals("第 0 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                char[] unused=new char[DiscoverySummaryR24.BYTE_CAP/3+1];
                Arrays.fill(unused,'列');record.put("unrelatedFixture",new String(unused));
                persist(db,record);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);
                var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                int n=JsonR27.write(record).getBytes(StandardCharsets.UTF_8).length;
                assertTrue(n>DiscoverySummaryR24.BYTE_CAP&&n<DiscoveryPagesR24.LIMIT);
                String page=DiscoveryPagesR24.read(db,new CancellationSignal(),0,d.datasetHash,n);
                assertFalse(page.contains("unrelatedFixture"));
                assertEquals(expected,ResearchSheetR24.read(map(JsonR27.parse(page)),0,d.datasetHash));
                assertEquals("第 0 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                try(var cursor=db.rawQuery("SELECT detail_json,verified FROM r27_generation",null)){
                    assertTrue(cursor.moveToFirst());assertEquals(0,cursor.getInt(1));
                    var opened=map(JsonR27.parse(cursor.getString(0)));
                    var origin=map(carry(opened,c,1,BUILD));
                    assertEquals(id,map(map(origin.get("directions")).get(MatrixLineageR24.identity(0,0))).get("policy"));
                    assertNull(carry(opened,c,1,"different-build"));
                    assertFalse(cursor.moveToNext());
                }
                var forged=map(JsonR27.parse(JsonR27.write(record)));
                var arm=map(((List<?>)map(map(forged.get(REVIEW)).get("0")).get("controls")).get(0));
                map(arm.get("paid")).put("retimed",10000);
                ResearchSheetR24.seal(forged);
                persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                forged=map(JsonR27.parse(JsonR27.write(record)));
                map(map(map(forged.get(REVIEW)).get("0")).get("process")).put("calendar",Arrays.asList(0,0,0,0,0,0));
                ResearchSheetR24.seal(forged);persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                forged=map(JsonR27.parse(JsonR27.write(record)));
                var process=map(map(map(forged.get(REVIEW)).get("0")).get("process"));
                var recall=map(map(process.get("windows")).get("recall"));
                var a=(List<Object>)((List<?>)recall.get("arms")).get(0);
                a.set(6,10000L);  // impossible rescued hits, with a new outer digest
                ResearchSheetR24.seal(forged);persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                forged=map(JsonR27.parse(JsonR27.write(record)));
                process=map(map(map(forged.get(REVIEW)).get("0")).get("process"));
                var products=map(map(process.get("windows")).get("products"));
                var band=(List<Object>)((List<?>)products.get("bands")).get(0);
                band.set(3,100000L);
                ResearchSheetR24.seal(forged);persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                forged=map(JsonR27.parse(JsonR27.write(record)));
                process=map(map(map(forged.get(REVIEW)).get("0")).get("process"));
                products=map(map(process.get("windows")).get("products"));
                map(products.get("exchange")).put("missed",100001L);
                ResearchSheetR24.seal(forged);persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                forged=map(JsonR27.parse(JsonR27.write(record)));
                process=map(map(map(forged.get(REVIEW)).get("0")).get("process"));
                var fragments=map(map(process.get("windows")).get("fragments"));
                var block=(List<Object>)((List<?>)fragments.get("blocks")).get(0);
                block.set(6,89L); // only 88 complete triples can fit into the first band
                ResearchSheetR24.seal(forged);persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                forged=map(JsonR27.parse(JsonR27.write(record)));
                process=map(map(map(forged.get(REVIEW)).get("0")).get("process"));
                products=map(map(process.get("windows")).get("products"));
                map(products.get("exchange")).remove("local");
                ResearchSheetR24.seal(forged);persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                forged=map(JsonR27.parse(JsonR27.write(record)));
                var p=map(((List<?>)forged.get(PLAN)).get(0));var report=map(map(forged.get(REVIEW)).get("0"));
                map(map(p.get("tail")).get("lesson")).put("scope","EXPOSED_SELECT");
                report.put("plan",MotionLineageR24.digest(p));
                ResearchSheetR24.seal(forged);persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                var invalidLesson=forged;
                assertThrows(RuntimeException.class,()->carry(invalidLesson,c,1,BUILD));
                map(map(record.get(REVIEW)).get("0")).put("formal",true);
                ResearchSheetR24.seal(record);persist(db,record);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
