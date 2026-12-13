package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.ResearchEvolutionStoreR930;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.MatrixResearchR30R1.*;
import static com.ethk3.novaonepro.strategyv2.MatrixAuthorityR24AndroidTest.parent;

@RunWith(AndroidJUnit4.class)
public class MatrixUseR24AndroidTest {
    private static void save(SQLiteDatabase db,PolicySpecR27 p,ReplayDatasetR27 d,int generation){
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,generation,"",d.datasetHash,"BORN","DEVELOPMENT",1,2});
    }
    static PolicySpecR27 propose(ResearchContextR30R1 research,PolicySpecR27 base,EvalContextR27 ctx){
        IdeaFamilyR27.Context inputs=new IdeaFamilyR27.Context();inputs.research=research;inputs.evaluation=ctx;inputs.generation=7;
        StatsR27.SplitMix rng=new StatsR27.SplitMix(871);
        for(int i=0;i<32;i++){
            research.begin();
            long prior=rng.state;
            PolicySpecR27 proposal=research.calibrationHypothesis(base,inputs,rng);
            StatsR27.SplitMix once=new StatsR27.SplitMix(prior);once.chance(.25);
            assertEquals("Single exploration draw",once.state,rng.state);
            if(proposal!=null)return proposal;
        }
        fail("eligible response never used");return null;
    }
    private static long count(SQLiteDatabase db,String sql,String... args){
        try(Cursor q=db.rawQuery(sql,args)){assertTrue(q.moveToFirst());return q.getLong(0);}
    }
    private static MatrixTensorR30R1.Tensor publish(SQLiteDatabase db,EvalContextR27 ctx,PolicySpecR27 base,String kind,long rev)throws Exception{
        OutcomeR31 result=produceOrdinary(kind,ctx,Collections.singletonList(base),rev,db,null);
        assertEquals(result.reason,StatusR31.PRODUCED,result.status);
        MatrixTensorR30R1.Tensor t=result.tensor.scheduledR24(StatsR27.sha256("worker-"+kind));
        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        MatrixTensorR30R1.append(batch,t,System.currentTimeMillis());apply(db,batch);return t;
    }
    @Test public void threeAvailableTwoUsedAndNoCoOwnedSnapshotCanClaimBirth()throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 data;PolicySpecR27 base=parent();
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                data=PinColdR24AndroidTest.create(db,1400,false);
                ResearchEvolutionStoreR930.createSchema(db);
                for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_policy(")
                        ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_lineage("))db.execSQL(sql);
                save(db,base,data,0);
            }
            try(FeatureCacheR27 cache=new FeatureCacheR27(data);
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
                long rev;String chart;
                PolicySpecR27 viaChart;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    rev=ResearchInputPinR30R1.revision(db,data.datasetHash);
                    long start=System.nanoTime();
                    Map<String,Object> report=ResearchObservatoryR30R1.compute("R13",ctx,Collections.singletonList(base),rev);
                    assertTrue(ResearchObservatoryR30R1.calibrationR19(report).actionable());
                    apply(db,ResearchObservatoryR30R1.product("R13","CALIBRATION_SUPPORT",ctx,rev,report,
                            System.nanoTime()-start,System.currentTimeMillis()));
                    chart=(String)report.get("runId");
                    ResearchContextR30R1 onlyChart=ResearchContextR30R1.read(db,ctx);
                    assertTrue(onlyChart.isolatedSourcesR341().toString(),onlyChart.sourceRunsR31().contains(chart));
                    viaChart=propose(onlyChart,base,ctx);
                    assertEquals(Collections.singletonList(chart),ResearchContextR30R1.references(viaChart));
                    assertTrue(viaChart.temperature<base.temperature);
                }
                String a,b,unused,id;PolicySpecR27 viaMatrices;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    MatrixTensorR30R1.Tensor feedback=publish(db,ctx,base,"FEEDBACK",rev);
                    MatrixTensorR30R1.Tensor errors=publish(db,ctx,base,"STUDENT_ERROR",rev);
                    MatrixTensorR30R1.Tensor spare=publish(db,ctx,base,"RESIDUAL_MECHANISM",rev);
                    a=MatrixTensorR30R1.researchRun(feedback);b=MatrixTensorR30R1.researchRun(errors);
                    unused=spare.hash;
                    ResearchContextR30R1 research=ResearchContextR30R1.read(db,ctx);
                    assertTrue(research.isolatedSourcesR341().toString(),research.sourceRunsR31().containsAll(Arrays.asList(chart,a,b)));
                    viaMatrices=propose(research,base,ctx);
                    assertEquals(viaChart.policyHash(),viaMatrices.policyHash());
                    assertEquals(Arrays.asList(a,b),ResearchContextR30R1.references(viaMatrices));
                    assertEquals(Collections.singletonList(chart),ResearchContextR30R1.references(propose(research.withoutSourceRunR31(a),base,ctx)));
                    assertEquals(Collections.singletonList(chart),ResearchContextR30R1.references(propose(research.withoutSourceRunR31(b),base,ctx)));
                    ResearchWriteQueueR27.Batch prepared=new ResearchWriteQueueR27.Batch();
                    id=research.stageBoundR31(prepared,viaMatrices,ctx,100000000,System.currentTimeMillis());
                    apply(db,prepared);
                    assertEquals(0,count(db,"SELECT count(*) FROM r30r1_consume"));
                    // Deliberately give a spare snapshot the first run's analysis ID.
                    // The old scalar join both counted this and missed the second run.
                    db.execSQL("UPDATE research_matrix_snapshot_r930 SET analysis_run_id=? WHERE matrix_hash=?",new Object[]{a,unused});
                    save(db,viaMatrices,data,7);
                    ResearchWriteQueueR27.Batch born=new ResearchWriteQueueR27.Batch();
                    ResearchStoreR30R1.consume(born,id,viaMatrices.policyHash(),7,"ORIGINAL_BIRTH_GATE",System.currentTimeMillis());
                    apply(db,born);
                    assertEquals(1,count(db,"SELECT count(*) FROM r30r1_consume WHERE proposal_id=?",id));
                    assertEquals(2,count(db,"SELECT count(*) FROM r30r1_research_measure WHERE measure_key=?","CONSUMED_BY:"+id));
                }
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    Map<?,?> report=ReportResearchConsumptionR343.read(db,true);
                    assertEquals(report.toString(),"READ_OK",report.get("status"));
                    Map<?,?> exact=(Map<?,?>)report.get("matrixByKindR24");
                    assertEquals(new HashSet<>(Arrays.asList("FEEDBACK","STUDENT_ERROR")),exact.keySet());
                    assertEquals(2,((List<?>)report.get("verifiedMatrixReferencesR24")).size());
                    assertEquals(0,report.get("consumedProposalSourcesPendingR24"));
                    assertEquals(true,report.get("proposalScanCompleteR24"));
                    for(String kind:Arrays.asList("FEEDBACK","STUDENT_ERROR")){
                        assertEquals(1L,((Map<?,?>)exact.get(kind)).get("proposalReferenceCount"));
                        assertEquals(1L,((Map<?,?>)exact.get(kind)).get("exactChildReceipts"));
                    }
                    Map<?,?> registry=MatrixRegistryStoreR30.report(db);
                    for(Object row:(List<?>)registry.get("rows")){
                        Map<?,?> d=(Map<?,?>)row;
                        if(Arrays.asList("FEEDBACK","STUDENT_ERROR").contains(d.get("kind")))assertEquals(true,d.get("consumed"));
                        if("RESIDUAL_MECHANISM".equals(d.get("kind")))assertEquals(false,d.get("consumed"));
                    }
                    assertEquals(0,count(db,"SELECT count(*) FROM r30r1_research_measure WHERE run_id=? AND kind='RESEARCH_SOURCE_CONSUMPTION'",chart));
                    db.execSQL("UPDATE r30r1_research_measure SET payload_json='{}' WHERE run_id=? AND measure_key=?",new Object[]{b,"CONSUMED_BY:"+id});
                    Map<?,?> broken=ReportResearchConsumptionR343.read(db,true);
                    assertNotEquals("READ_OK",broken.get("status"));
                    assertEquals(1,broken.get("consumedProposalSourcesPendingR24"));
                    Map<?,?> pending=(Map<?,?>)((Map<?,?>)broken.get("matrixReferencesByKindR24")).get("STUDENT_ERROR");
                    assertEquals(1L,pending.get("proposalReferenceCount"));assertEquals(0L,pending.get("exactChildReceipts"));
                    assertEquals(Collections.singleton("FEEDBACK"),((Map<?,?>)broken.get("matrixByKindR24")).keySet());
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
