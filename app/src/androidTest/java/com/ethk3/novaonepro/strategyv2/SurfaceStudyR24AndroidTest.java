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
import static com.ethk3.novaonepro.strategyv2.SurfaceStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.SurfaceDesignR24.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.TENSOR;

/** Synthetic, isolated SQLite. No publication or real-account writers. */
@RunWith(AndroidJUnit4.class)
@SuppressWarnings("unchecked")
public final class SurfaceStudyR24AndroidTest {
    private static final String BUILD=StatsR27.sha256("isolated-surface-test").substring(0,40);
    private static Map<String,Object> map(Object o){return (Map<String,Object>)o;}
    private static EvolutionLoopR27.Pending evaluate(EvalContextR27 c,PolicySpecR27 p){
        var run=FormulaExecutionR24.evaluate(c,p);
        var x=new EvolutionLoopR27.Pending();
        x.spec=p;x.tau=run.tau;x.trace=run.trace;x.state="BORN";return x;
    }
    private static PolicySpecR27 donor(PolicyAstR27.Node atom,int seed){
        return new PolicySpecR27(atom,1,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,
                IdeaFamilyR27.meta("I03","GENERATE",0,seed,"ledger fixture"));
    }
    private static Map<String,Object> generation(EvalContextR27 c,Collection<String> laws){
        var group=new SuccessiveHalvingR27.Result();
        var parents=Arrays.asList(evaluate(c,donor(leaf("crosscond",2),35)),
                evaluate(c,donor(leaf("fdecay",6,128),37)),evaluate(c,donor(leaf("meangap",8,32),41)));
        var ids=new ArrayList<String>();
        for(var row:parents){
            var entry=new SuccessiveHalvingR27.Candidate(row.spec,row.trace,row.tau);
            if(ids.isEmpty()){
                entry.retiredRound="R0";entry.retiredReason="BELOW_HALF_BY_PAIRED_U";group.retired.add(entry);
            }else group.survivors.add(entry);
            ids.add(row.spec.policyHash());
        }
        var birth=new LinkedHashMap<String,Object>();
        birth.put("birthBuildR24",BUILD);birth.put("datasetHash",c.data.datasetHash);birth.put("birthPolicyHashes",ids);
        BirthCohortR24.record(birth,BUILD,0,c.split.selectSize(),parents,group);
        var paid=new CreationBudgetR31(19,1L<<40,1L<<32);
        SurfaceDesignR24.nominate(birth,group,c,0,6,paid);
        var stats=new LinkedHashMap<String,Object>();
        stats.put("generation",1);stats.put("datasetHash",c.data.datasetHash);
        stats.put(PREVIOUS,carry(map(JsonR27.parse(JsonR27.write(birth))),c,1,BUILD));
        var pending=new ArrayList<EvolutionLoopR27.Pending>();
        checkAdmitted(c,stats,paid,pending,laws);
        SurfaceStudyR24.measure(stats,pending,c);
        for(var p:pending){
            var verdict=map(stats.get(PAIR+p.spec.ast.op));
            assertEquals(false,verdict.get("formal"));
            assertEquals(false,verdict.get("passed"));
            assertEquals(controls(p.spec.ast.op).size()+p.spec.meta.parents.size(),
                    ((List<?>)verdict.get("controls")).size());
            assertNotNull(SurfaceStudyR24.inspect(stats,p,c,1,6,paid));
        }
        stats.put("births",pending.size());
        ResearchSheetR24.seal(stats);return stats;
    }
    private static void checkAdmitted(EvalContextR27 c,Map<String,Object> stats,CreationBudgetR31 paid,
                                      List<EvolutionLoopR27.Pending> pending,Collection<String> laws){
        assertNotNull(stats.get(PREVIOUS));
        for(String k:laws){
            var proposal=propose(c,1,6,k,paid,stats);
            assertNotNull(proposal);
            assertNotNull(admitted(map(JsonR27.parse(JsonR27.write(stats))),proposal,c,1,6,paid));
            pending.add(evaluate(c,proposal));
        }
    }
    private static void persist(SQLiteDatabase db,Map<String,Object> stats)throws Exception{
        var sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
        sink.generation(stats);
        apply(db,sink.batch);
    }
    @Test public void pagedSurfaceReadbackRejectsReassignedControlsAndFakeQualification()throws Exception{
        var d=ReplayDatasetR27.synthetic(3200,9191,null);
        Map<String,Object> record;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            record=generation(c,LAWS);
        }
        String expected=ResearchSheetR24.read(map(JsonR27.parse(JsonR27.write(record))),1,d.datasetHash);
        assertTrue(expected.contains("三元作用")&&expected.contains("有向面积")&&expected.contains("交互曲面"));
        assertTrue(expected.contains("换号采纳")&&expected.contains("未计入正式结算"));
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("r24-surface-",".db",app.getCacheDir());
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
                var audit=map(map(map(forged.get(PAIR+TENSOR)).get("learning")).get("routing"));
                audit.put("choices",Arrays.asList(0,1,0,0,0,0,0));
                ResearchSheetR24.seal(forged);
                persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                map(record.get(PAIR+TENSOR)).put("formal",true);
                ResearchSheetR24.seal(record);persist(db,record);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                try(var cursor=db.rawQuery("SELECT count(*),max(verified) FROM r27_generation",null)){
                    assertTrue(cursor.moveToFirst());assertEquals(1,cursor.getInt(0));assertEquals(0,cursor.getInt(1));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    @Test public void wholeAssignmentAndTreeControlsSurviveSqliteAndRejectForgedDeductions()throws Exception{
        var d=ReplayDatasetR27.synthetic(3500,45,null);
        Map<String,Object> record;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            record=generation(c,FactorLawR24.CATALOG);
        }
        var expected=ResearchSheetR24.read(map(JsonR27.parse(JsonR27.write(record))),1,d.datasetHash);
        for(var token:Arrays.asList("双位互换条件模型","三位有向轮换条件模型","条件树","整期反馈",
                "去条件树","去排列约束","全排列约束","未计入正式结算"))assertTrue(token,expected.contains(token));
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("r24-assignment-",".db",app.getCacheDir());
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String sql:SchemaR27.DDL)db.execSQL(sql);
                persist(db,record);
                assertEquals("第 1 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                char[] unused=new char[DiscoverySummaryR24.BYTE_CAP/3+1];
                Arrays.fill(unused,'行');record.put("padding",new String(unused));
                persist(db,record);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                int n=JsonR27.write(record).getBytes(StandardCharsets.UTF_8).length;
                assertTrue(n>DiscoverySummaryR24.BYTE_CAP&&n<DiscoveryPagesR24.LIMIT);
                String page=DiscoveryPagesR24.read(db,new CancellationSignal(),1,d.datasetHash,n);
                assertFalse(page.contains("padding"));
                assertEquals(expected,ResearchSheetR24.read(map(JsonR27.parse(page)),1,d.datasetHash));
                assertEquals("第 1 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                for(String law:FactorLawR24.CATALOG){
                    if(!FactorLawR24.program(law)&&!AllocationPolicyR24.kind(law))continue;
                    var copy=map(JsonR27.parse(page));
                    var learning=map(map(copy.get(PAIR+law)).get("learning"));
                    if(FactorLawR24.program(law))map(learning.get("factors")).put("program","(0/0+..)");
                    else map(learning.get("assignment")).put("exposures",Arrays.asList(1,1,1,1));
                    ResearchSheetR24.seal(copy);persist(db,copy);
                    assertTrue(law,DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                }
                var forged=map(JsonR27.parse(page));
                map(forged.get(PAIR+AllocationPolicyR24.PAIR)).put("formal",true);
                ResearchSheetR24.seal(forged);persist(db,forged);
                assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                persist(db,record);
                assertEquals("第 1 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                try(var cursor=db.rawQuery("SELECT count(*),max(verified) FROM r27_generation",null)){
                    assertTrue(cursor.moveToFirst());assertEquals(1,cursor.getInt(0));assertEquals(0,cursor.getInt(1));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    // Synthetic alternating full permutations with phase memory. The
    // first-order transition alone is ambiguous at the repeated offsets.
    private static ReplayDatasetR27 cycle(int n){
        int[] offsets={0,1,4,1,0,4,8,0,2,8,4,2,0,8,2,4,0,1,2,8,1,2,4};
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int t=0;t<n;t++){
            int[] label=new int[10];
            int offset=offsets[t%offsets.length];
            for(int k=0;k<10;k++)label[k]=1+(offset+k)%10;
            rows.add(new ReplayDatasetR27.Row("S"+(10000000000L+t),1000000L+t,label));
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void delayedMomentReceiptsSurviveSqliteAndRejectBorrowedEvidence()throws Exception{
        var data=cycle(3500);
        Map<String,Object> record;
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            record=generation(c,HankelScreenR24.LAWS);
        }
        String expected=ResearchSheetR24.read(map(JsonR27.parse(JsonR27.write(record))),1,data.datasetHash);
        for(String needle:Arrays.asList("多尺度独立拟合","前三名边界","目标位条件分解","续评实际反馈","未计入正式结算"))
            assertTrue(needle,expected.contains(needle));
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("r24-moments-",".db",app.getCacheDir());
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String sql:SchemaR27.DDL)db.execSQL(sql);
                persist(db,record);
                assertEquals("第 1 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                char[] unused=new char[DiscoverySummaryR24.BYTE_CAP/3+1];
                Arrays.fill(unused,'行');record.put("testPadding",new String(unused));
                persist(db,record);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                int n=JsonR27.write(record).getBytes(StandardCharsets.UTF_8).length;
                assertTrue(n>DiscoverySummaryR24.BYTE_CAP&&n<DiscoveryPagesR24.LIMIT);
                String page=DiscoveryPagesR24.read(db,new CancellationSignal(),1,data.datasetHash,n);
                assertFalse(page.contains("testPadding"));
                assertEquals(expected,ResearchSheetR24.read(map(JsonR27.parse(page)),1,data.datasetHash));
                for(String op:HankelScreenR24.LAWS){
                    var alias=map(JsonR27.parse(page));
                    var audit=map(map(map(alias.get(PAIR+op)).get("learning")).get("temporal"));
                    var held=new ArrayList<>((List<Object>)audit.get("extension"));
                    held.set(9,2);audit.put("extension",held);
                    ResearchSheetR24.seal(alias);persist(db,alias);
                    assertTrue(op,DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                    var forged=map(JsonR27.parse(page));
                    map(forged.get(PAIR+op)).put("formal",true);
                    ResearchSheetR24.seal(forged);persist(db,forged);
                    assertTrue(op,DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("未通过核对"));
                }
                persist(db,record);
                assertEquals("第 1 代\n"+expected,DiscoverySummaryR24.recent(db,new CancellationSignal()));
                try(var cursor=db.rawQuery("SELECT count(*),max(verified) FROM r27_generation",null)){
                    assertTrue(cursor.moveToFirst());assertEquals(1,cursor.getInt(0));assertEquals(0,cursor.getInt(1));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
