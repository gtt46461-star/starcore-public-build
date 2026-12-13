package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

@RunWith(AndroidJUnit4.class)
public class FailureEditR24AndroidTest {
    static PolicySpecR27 parent(){
        Node n=op("sub",op("zscore",leaf("freq",7,32)),op("zscore",leaf("cross",2,1)));
        return new PolicySpecR27(n,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                IdeaFamilyR27.meta("I04","PROBE",1,1,"controlled SELECT ablation"));
    }
    static String store(SQLiteDatabase db,EvalContextR27 c,PolicySpecR27 p,int slot,long stamp)throws Exception{
        long rev=ResearchInputPinR30R1.revision(db,c.data.datasetHash);
        FailureEditR24 e=new FailureEditR24(c,p);e.restore(db);assertEquals(slot,e.slot);
        Map<String,Object> frame=ResearchObservatoryR30R1.compute("R05",c,Collections.singletonList(p),rev,e);
        if(slot==1)assertEquals(frame.toString(),FailureEditR24.TYPE,((Map<?,?>)ResearchObservatoryR30R1.points(frame).get(0)).get("kindR24"));
        String students=StatsR27.sha256(p.policyHash()+"|"+e.address()),receipt=StatsR27.sha256("DATASET_AND_POLICIES");
        String id=ResearchHeadR24.key("R05",c.data.datasetHash,rev,students,receipt);
        frame.put("dependencyR24",id);frame.put("studentHashR24",students);frame.put("receiptHashR24",receipt);
        ResearchWriteQueueR27.Batch b=ResearchObservatoryR30R1.product("R05","FAILURE_PRESCRIPTION",c,rev,frame,19,stamp);
        ResearchObservatoryR30R1.appendHeadR335(b,"R05",id,frame,stamp);
        e.advance(b,stamp);apply(db,b);
        return (String)frame.get("runId");
    }
    @Test public void persistentInterventionSelectsOriginalProgramFromArchiveAndOversizeCannotReviveOlderOne()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();PolicySpecR27 p=parent();
        try{
            ReplayDatasetR27 d;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                d=PinColdR24AndroidTest.create(db,3300,false,true);ResearchEvolutionStoreFixture.schema(db);
            }
            try(FeatureCacheR27 f=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(f,SplitR27.of(d,null),null)){
                long stamp=System.currentTimeMillis()-2;
                String earlier,owner;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){earlier=store(db,ctx,p,0,stamp);}
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){owner=store(db,ctx,p,1,stamp+1);}
                assertNotEquals(owner,earlier);
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    ResearchContextR30R1 research=ResearchContextR30R1.read(db,ctx);
                    assertTrue(research.isolatedSourcesR341().toString(),research.sourceRunsR31().contains(owner));
                    assertFalse(research.sourceRunsR31().contains(earlier));
                    IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();
                    c.generation=8;c.research=research;c.evaluation=ctx;c.archive=Collections.singletonList(p);
                    c.champion=MatrixAuthorityR24AndroidTest.parent();
                    StatsR27.SplitMix rng=new StatsR27.SplitMix(39);ExpertProposalsR27.Proposal selected=null;
                    for(int i=0;i<16;i++){
                        ExpertProposalsR27.Proposal x=ExpertProposalsR27.propose("E09",c,rng).get(0);
                        if(x.spec!=null&&ResearchContextR30R1.references(x.spec).contains(owner)){selected=x;break;}
                    }
                    assertNotNull(selected);assertEquals("RESEARCH_FAILURE_ARM",selected.spec.meta.operator);
                    assertEquals(p.ast.kids[1],selected.spec.ast);assertEquals(Collections.singletonList(p.policyHash()),selected.spec.meta.parents);
                    assertEquals(new FailureEditR24(ctx,p).cluster,selected.failureCluster);
                    assertTrue(selected.json().contains(owner));
                    db.execSQL("UPDATE r30r1_research_measure SET payload_json=zeroblob(2456789) WHERE run_id=?",new Object[]{owner});
                    ResearchContextR30R1 isolated=ResearchContextR30R1.read(db,ctx);
                    assertFalse(isolated.sourceRunsR31().contains(owner));assertFalse(isolated.sourceRunsR31().contains(earlier));
                    assertTrue(isolated.isolatedSourcesR341().toString().contains("ORIGINAL_MEASURE_LENGTH"));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    static class ResearchEvolutionStoreFixture {
        static void schema(SQLiteDatabase db){
            com.ethk3.novaonepro.ResearchEvolutionStoreR930.createSchema(db);
            for(String sql:ResearchActionSchemaR33.DDL)db.execSQL(sql);
            for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_policy(")||
                    sql.startsWith("CREATE TABLE IF NOT EXISTS r27_lineage(")||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_chart_cache("))db.execSQL(sql);
        }
    }
}
