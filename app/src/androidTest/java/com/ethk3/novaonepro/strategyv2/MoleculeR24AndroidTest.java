package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;

@RunWith(AndroidJUnit4.class)
public class MoleculeR24AndroidTest {
    static PolicySpecR27 parent(int position){
        return new PolicySpecR27(op("zscore",leaf("cross",position,1)),1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                IdeaFamilyR27.meta("I04","CONTROL",1,1,"test prior position "+position));
    }
    static void record(SQLiteDatabase db,ReplayDatasetR27 data,PolicySpecR27 p){
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,1,"",data.datasetHash,"ACTIVE","CONTROL",1,1});
    }
    static ReplayDatasetR27 seed(SQLiteDatabase db,boolean dual,int n)throws Exception{
        return seed(db,dual,n,true);
    }
    static ReplayDatasetR27 seed(SQLiteDatabase db,boolean dual,int n,boolean pair)throws Exception{
        ReplayDatasetR27 d=PinColdR24AndroidTest.create(db,n,false,true,dual);
        FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL(BehaviorSignatureR30.DDL);FormulaCatalogR24.install(db);DiscoveryDutyR24.install(db);
        GrantR24.install(db);StudyOutcomeR24.install(db);
        if(pair)for(PolicySpecR27 p:Arrays.asList(parent(2),parent(3)))record(db,d,p);
        return d;
    }
    static List<PolicySpecR27> pair(){return Arrays.asList(parent(2),parent(3));}
    static Map<String,Object> publish(SQLiteDatabase db,EvalContextR27 ctx)throws Exception{
        long rev=ResearchInputPinR30R1.revision(db,ctx.data.datasetHash);
        Map<String,Object> f=ResearchObservatoryR30R1.compute("R07",ctx,pair(),rev);
        apply(db,ResearchObservatoryR30R1.product("R07","MOLECULE_SYNERGY",ctx,rev,f,12,System.currentTimeMillis()));
        return f;
    }
    static void deltas(Map<?,?> row,boolean dual){
        System.out.println("R07 CONTROL dual="+dual+" synergyLower="+row.get("lower")+
                " overALower="+((Map<?,?>)row.get("overA")).get("lower")+
                " overBLower="+((Map<?,?>)row.get("overB")).get("lower")+" measured="+row.get("measuredAdvantage")+
                " common="+row.get("n")+" target="+row.get("targetPosition"));
    }
    @Test public void synergyAloneCannotSpendTheWeakerPair()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=seed(db,false,2800);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                Map<?,?> f=publish(db,ctx),point=MoleculeProofR24.point(f);
                deltas(point,false);assertTrue(JsonR27.num(point.get("lower"))>0);
                assertFalse(MoleculeProofR24.supported(point));
                ResearchContextR30R1 research=ResearchContextR30R1.readForCandidates(db,ctx,null,pair(),System.currentTimeMillis(),true);
                assertEquals(f.get("runId"),research.moleculeOwnerR24());
                assertEquals(0,research.moleculeTargetR24(new String[]{"cross"}));
                StatsR27.SplitMix rng=new StatsR27.SplitMix(612);
                for(int i=0;i<24;i++)assertNull(research.molecule(1,rng));
                assertEquals("0",count(db,"r30r1_consume"));assertEquals("0",count(db,"r30r1_proposal"));
            }
        }
    }
    @Test public void twoSignalsGenerateARealFormulaThroughI09AndTheOrdinaryGate()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            String run,proposal;ReplayDatasetR27 d;PolicySpecR27 child;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                d=seed(db,true,2800);
                try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                    Map<String,Object> f=publish(db,ctx);run=(String)f.get("runId");Map<?,?> point=MoleculeProofR24.point(f);
                    deltas(point,true);assertTrue(MoleculeProofR24.supported(point));
                    for(String key:Arrays.asList("overA","overB","overOriginalA","overOriginalB")){
                        Map<?,?> arm=(Map<?,?>)point.get(key);
                        assertEquals(point.get("n"),arm.get("n"));assertTrue(JsonR27.num(arm.get("lower"))>0);
                    }
                    ResearchContextR30R1 research=ResearchContextR30R1.readForCandidates(db,ctx,null,pair(),System.currentTimeMillis(),true);
                    assertEquals(research.isolatedSourcesR341().toString(),run,research.moleculeOwnerR24());
                    assertEquals(1,research.moleculeTargetR24(new String[]{"cross"}));
                    assertEquals(0,research.moleculeTargetR24(new String[]{"trans1"}));
                    StatsR27.SplitMix rng=new StatsR27.SplitMix(1214);assertNull(research.molecule(2,rng));
                    IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();c.research=research;c.evaluation=ctx;
                    for(int i=0;i<24&&!research.moleculeUsedR24();i++)
                        DerivedAtomR27.molecule(new String[]{"cross","trans1"},1,rng,c);
                    assertTrue(research.moleculeUsedR24());
                }
            }
            child=trainOriginal35(file,d,run);
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                proposal=single(db,"SELECT proposal_id FROM r30r1_proposal WHERE run_id=?",run);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                Map<?,?> trained=StudyOutcomeR24.read(db,proposal,child.policyHash(),d.datasetHash,7);
                assertNotNull(trained);
                assertEquals(1L,((Map<?,?>)ActChangeR24AndroidTest.report(db).get("developmentTrainedByView")).get("R07"));
                assertTrue(StudyOutcomeR24.describe(db,run,"R07",child.policyHash()).contains("已训练"));
                db.execSQL("UPDATE r27_policy SET spec_json=? WHERE policy_hash=?",new Object[]{parent(3).fullJson(),parent(2).policyHash()});
                assertTrue(((Number)ReportResearchConsumptionR343.read(db,true).get("invalidOrUnvalidatedRows")).longValue()>0);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    static PolicySpecR27 trainOriginal35(File file,ReplayDatasetR27 d,String run)throws Exception{
        String proposal;PolicySpecR27 child;
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.births=4;cfg.minPerFamily=0;cfg.i00PerGeneration=0;cfg.expertShare=0;cfg.fusionShare=0;cfg.crossoverShare=0;
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
            loop.generation=7;loop.step();loop.step();EvalContextR27 ctx=loop.context();
            ResearchContextR30R1 research=ResearchContextR30R1.readForCandidates(db,ctx,null,pair(),System.currentTimeMillis());
            assertTrue(research.isolatedSourcesR341().toString(),research.sourceRunsR31().contains(run));
            IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();c.generation=7;c.archive=pair();c.research=research;c.evaluation=ctx;
            StatsR27.SplitMix rng=new StatsR27.SplitMix(875);PolicySpecR27 found=null;
            for(int i=0;i<32;i++){
                PolicySpecR27 next=research.proposeFamilyR31(new IdeaI09SymbolicFormulaR27(),rng,c);
                if(MoleculeProofR24.OP.equals(next.meta.operator)){found=next;break;}
            }
            assertNotNull(found);child=found;
            assertEquals(op("add",parent(3).ast,parent(2).ast),child.ast);
            assertEquals(Collections.singletonList(run),ResearchContextR30R1.references(child));
            loop.researchContext=research;loop.addPendingForTest(child);
            ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
            loop.stageResearchHypotheses(b,System.currentTimeMillis());apply(db,b);
            proposal=single(db,"SELECT proposal_id FROM r30r1_proposal WHERE run_id=?",run);
            assertNotNull(proposal);
            StoreR27.EvolutionSink stage=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
            loop.setSink(stage);loop.revalidateResearchAdmissions(db);loop.step();
            assertEquals("BORN",loop.pendingState(child.policyHash()));loop.commitResearchAdmissions(stage.batch,System.currentTimeMillis());
            apply(db,stage.preparedRowsR24(db));
            StoreR27.EvolutionSink replay=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");loop.setSink(replay);
            assertEquals(4,loop.step);loop.step();loop.commitActualTrainingR24(replay.batch,db);
            apply(db,replay.preparedRowsR24(db));
        }
        return child;
    }
}
