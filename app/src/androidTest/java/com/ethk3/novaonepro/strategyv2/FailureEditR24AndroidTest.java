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
    static Map<String,Object> graph(SQLiteDatabase db,String run){
        String hash=LagBirthR24AndroidTest.single(db,"SELECT contract_hash FROM r30r1_analysis_run WHERE run_id=?",run);
        Map<String,Object> displayed=new LinkedHashMap<>();
        FailureReceiptR24.graph(db,run,hash,displayed);
        System.out.println("R05 GRAPH "+displayed.get("trainingNoteR24"));
        return displayed;
    }
    public static String displayFixture(SQLiteDatabase db)throws Exception{
        return displayFixture(db,false);
    }
    static String displayFixture(SQLiteDatabase db,boolean duplicate)throws Exception{
        ReplayDatasetR27 d=MoleculeR24AndroidTest.seed(db,false,3300,duplicate);PolicySpecR27 p=parent();
        MoleculeR24AndroidTest.record(db,d,p);
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.births=4;cfg.minPerFamily=0;cfg.i00PerGeneration=0;cfg.expertShare=0;cfg.fusionShare=0;cfg.crossoverShare=0;
        String run;
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,
                new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
                loop.generation=7;loop.step();loop.step();EvalContextR27 ctx=loop.context();
                long stamp=System.currentTimeMillis()-500;
                store(db,ctx,p,0,stamp);run=store(db,ctx,p,1,stamp+1);
                List<PolicySpecR27> parents=Collections.singletonList(p);
                ResearchContextR30R1 research=ResearchContextR30R1.readForCandidates(db,ctx,null,parents,System.currentTimeMillis());
                IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();c.generation=7;c.archive=parents;c.research=research;c.evaluation=ctx;
                c.champion=p;
                StatsR27.SplitMix rng=new StatsR27.SplitMix(875);PolicySpecR27 child=null;
                for(int i=0;i<32;i++){
                    PolicySpecR27 next=ExpertProposalsR27.propose("E09",c,rng).get(0).spec;
                    if(next!=null&&"RESEARCH_FAILURE_ARM".equals(next.meta.operator)){child=next;break;}
                }
                assertNotNull(child);assertEquals(Collections.singletonList(run),ResearchContextR30R1.references(child));
                FailureEditR24 edit=new FailureEditR24(ctx,p);edit.slot=1;
                Map<String,Object> frame=ResearchObservatoryR30R1.compute("R05",ctx,parents,ResearchInputPinR30R1.revision(db,d.datasetHash),edit);
                Map<String,Object> before=FailureReceiptR24.bind(child,frame);
                assertEquals("$",before.get("path"));
                @SuppressWarnings("unchecked") Map<String,Object> point=(Map<String,Object>)ResearchObservatoryR30R1.points(frame).get(0);
                point.put("path","$/9");
                try{FailureReceiptR24.bind(child,frame);fail();}catch(IllegalArgumentException rejected){}
                assertTrue(graph(db,run).get("trainingNoteR24").toString().contains("核实出生 0"));
                loop.researchContext=research;loop.addPendingForTest(child);
                ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
                loop.stageResearchHypotheses(b,System.currentTimeMillis());apply(db,b);
                String proposal=LagBirthR24AndroidTest.single(db,"SELECT proposal_id FROM r30r1_proposal WHERE run_id=?",run);
                assertNotNull(proposal);
                StoreR27.EvolutionSink stage=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                loop.setSink(stage);loop.revalidateResearchAdmissions(db);loop.step();
                if(duplicate){
                    String outcome=loop.pendingState(child.policyHash());assertTrue(outcome,outcome.startsWith("DUPLICATE"));
                    loop.commitResearchAdmissions(stage.batch,System.currentTimeMillis());apply(db,stage.preparedRowsR24(db));
                    assertEquals("0",AtomLedgerR24AndroidTest.count(db,"r30r1_consume"));
                    System.out.println("R05 PREEXISTING "+outcome);
                    assertTrue(graph(db,run).get("trainingNoteR24").toString().contains("核实出生 0"));return run;
                }
                assertEquals("BORN",loop.pendingState(child.policyHash()));loop.commitResearchAdmissions(stage.batch,System.currentTimeMillis());
                apply(db,stage.preparedRowsR24(db));
                StoreR27.EvolutionSink replay=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");loop.setSink(replay);
                assertEquals(4,loop.step);loop.step();loop.commitActualTrainingR24(replay.batch,db);
                apply(db,replay.preparedRowsR24(db));

                assertTrue(StudyOutcomeR24.describe(db,run,"R05",child.policyHash()).contains("已训练"));
                assertTrue(graph(db,run).get("trainingNoteR24").toString().contains("核实训练 1"));
        }
        return run;
    }
    @Test public void removingTheHarmfulComponentCannotReclaimAnExistingProgramAsANewStrategy()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){displayFixture(db,true);}
    }
    @Test public void graphShowsOnlyAnActualConsumptionAndTrainingWithTheRightEdit()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String run=displayFixture(db);
            db.execSQL("UPDATE r27_policy SET spec_json=? WHERE policy_hash=?",
                    new Object[]{MoleculeR24AndroidTest.parent(3).fullJson(),parent().policyHash()});
            assertTrue(graph(db,run).get("trainingNoteR24").toString().contains("核实出生 0"));
            assertTrue(((Number)ReportResearchConsumptionR343.read(db,true).get("invalidOrUnvalidatedRows")).longValue()>0);
        }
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
