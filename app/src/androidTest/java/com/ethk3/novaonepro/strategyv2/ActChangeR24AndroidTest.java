package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.database.Cursor;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.BuildConfig;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

@RunWith(AndroidJUnit4.class)
public class ActChangeR24AndroidTest {
    static PolicySpecR27 original(boolean confident){
        return new PolicySpecR27(op("zscore",leaf("cross",2,1)),1,PolicySpecR27.Rule.ALWAYS,0,1,confident?2:.35,false,0,0,
                IdeaFamilyR27.meta("I09","TEST",1,1,"Controlled calibration parent"));
    }
    static ReplayDatasetR27 setup(SQLiteDatabase db,PolicySpecR27 p,boolean planted)throws Exception{
        ReplayDatasetR27 d=GrantR24AndroidTest.schema(db,planted,2130);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL(BehaviorSignatureR30.DDL);FormulaCatalogR24.install(db);DiscoveryDutyR24.install(db);
        StudyOutcomeR24.install(db);
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,1,"",d.datasetHash,"ACTIVE","CONTROL",1,1});
        return d;
    }
    static Map<String,Object> report(SQLiteDatabase db){
        Map<String,Object> report=ReportResearchConsumptionR343.read(db,true);
        assertEquals(report.toString(),"READ_OK",report.get("status"));return report;
    }
    static String publish(SQLiteDatabase db,PolicySpecR27 p,EvalContextR27 ctx,boolean tensor)throws Exception{
        long rev=ResearchInputPinR30R1.revision(db,ctx.data.datasetHash);
        Map<String,Object> frame=ResearchObservatoryR30R1.compute("R13",ctx,Collections.singletonList(p),rev);
        apply(db,ResearchObservatoryR30R1.product("R13","CALIBRATION_SUPPORT",ctx,rev,frame,17,System.currentTimeMillis()));
        assertTrue(frame.toString().substring(0,100),ResearchObservatoryR30R1.calibrationR19(frame).actionable());
        if(tensor)for(String kind:new String[]{"FEEDBACK","STUDENT_ERROR"}){
            MatrixTensorR30R1.Tensor m=MatrixResearchR30R1.build(kind,ctx,p,rev).scheduledR24(StatsR27.sha256("CONTROLLED:"+kind));
            ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
            MatrixTensorR30R1.append(b,m,System.currentTimeMillis());apply(db,b);
        }
        return (String)frame.get("runId");
    }
    static void checkDirection(boolean confident,boolean tensor)throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            PolicySpecR27 p=original(confident),child;
            ReplayDatasetR27 d;String run,proposal;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                d=setup(db,p,!confident);
                try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                    run=publish(db,p,ctx,tensor);
                }
            }
            EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
            cfg.births=4;cfg.minPerFamily=0;cfg.i00PerGeneration=0;cfg.expertShare=0;cfg.fusionShare=0;cfg.crossoverShare=0;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);
                FeatureCacheR27 cache=new FeatureCacheR27(d);
                EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
                loop.generation=7;loop.step();loop.step();
                EvalContextR27 ctx=loop.context();
                ResearchContextR30R1 research=ResearchContextR30R1.readForCandidates(db,ctx,null,Collections.singletonList(p),System.currentTimeMillis());
                assertTrue(research.isolatedSourcesR341().toString(),research.sourceRunsR31().contains(run));
                IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();c.archive=Collections.singletonList(p);
                c.generation=7;c.research=research;c.evaluation=ctx;
                StatsR27.SplitMix rnd=new StatsR27.SplitMix(7107);
                PolicySpecR27 found=null;
                for(int i=0;i<32;i++){
                    PolicySpecR27 next=research.proposeFamilyR31(new IdeaI13SelectorOnlyR27(),rnd,c);
                    if(next!=null&&ActChangeR24.OP.equals(next.meta.operator)){found=next;break;}
                }
                assertNotNull(found);child=found;
                assertEquals(p.temperature/(confident?1.5:2.0/3),child.temperature,1e-12);
                assertFalse(child.fitTemperature);assertEquals(p.ast,child.ast);
                List<String> refs=ResearchContextR30R1.references(child);
                assertEquals(research.isolatedSourcesR341().toString(),tensor?2:1,refs.size());
                assertEquals(!tensor,refs.contains(run));
                loop.researchContext=research;loop.addPendingForTest(child);
                ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
                loop.stageResearchHypotheses(b,System.currentTimeMillis());apply(db,b);
                proposal=single(db,"SELECT proposal_id FROM r30r1_proposal WHERE parent_hash=? AND state='READY'",p.policyHash());
                assertNotNull(proposal);
                StoreR27.EvolutionSink stage=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                loop.setSink(stage);loop.revalidateResearchAdmissions(db);loop.step();
                assertEquals("BORN",loop.pendingState(child.policyHash()));
                loop.commitResearchAdmissions(stage.batch,System.currentTimeMillis());
                apply(db,stage.preparedRowsR24(db));
                assertEquals(p.fullJson(),single(db,"SELECT spec_json FROM r27_policy WHERE policy_hash=?",p.policyHash()));
                assertNull(StudyOutcomeR24.read(db,proposal,child.policyHash(),d.datasetHash,7));
                assertEquals(0L,((Map<?,?>)report(db).get("developmentTrainedByView")).get("R13"));
                Map<?,?> counts=(Map<?,?>)report(db).get("exactValidatedReceiptsByView");
                assertEquals(tensor?0L:1L,counts.get("R13"));assertEquals(tensor?1L:0L,counts.get(ActChangeR24.FEEDBACK));
                assertEquals(tensor?1L:0L,counts.get(ActChangeR24.ERROR));
                StoreR27.EvolutionSink replay=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");loop.setSink(replay);
                assertEquals(4,loop.step);loop.step();loop.commitActualTrainingR24(replay.batch,db);
                apply(db,replay.preparedRowsR24(db));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                Map<?,?> training=StudyOutcomeR24.read(db,proposal,child.policyHash(),d.datasetHash,7);
                assertNotNull(training);
                assertTrue(((Number)training.get("commonActs")).longValue()>=200);
                assertEquals(child.temperature,((Number)training.get("temperature")).doubleValue(),1e-12);
                assertEquals(Boolean.FALSE,training.get("independentFuture"));
                Map<?,?> trained=(Map<?,?>)report(db).get("developmentTrainedByView");
                assertEquals(tensor?0L:1L,trained.get("R13"));
                assertEquals(tensor?1L:0L,trained.get(ActChangeR24.FEEDBACK));
                assertEquals(tensor?1L:0L,trained.get(ActChangeR24.ERROR));
                db.execSQL("UPDATE r24_study_development SET checksum='' WHERE proposal=?",new Object[]{proposal});
                assertNull(report(db).get("developmentTrainedByView"));
                System.out.println("R13 TRAINED CONTROL tensor="+tensor+" over="+confident+" "+JsonR27.write(training));
                db.execSQL("UPDATE r27_policy SET spec_json=? WHERE policy_hash=?",new Object[]{child.fullJson(),p.policyHash()});
                assertTrue(((Number)ReportResearchConsumptionR343.read(db,true).get("invalidOrUnvalidatedRows")).longValue()>0);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void overConfidenceAndUnderConfidenceMoveOnlyTheDescendant()throws Exception{
        checkDirection(true,false);checkDirection(false,false);
    }
    @SuppressWarnings("unchecked")
    @Test public void refusalCoversBothExactProgramsAndRollsBackMutation()throws Exception{
        PolicySpecR27 p=original(true);
        PolicySpecR27 q=new PolicySpecR27(p.ast,p.position,p.rule,p.threshold,p.rate,1.5,false,0,0,
                IdeaFamilyR27.meta("I13",ActChangeR24.OP,2,2,"Rejected probe",p.policyHash()));
        Map<String,Object> before=ActChangeR24.snapshot(q),after=ActChangeR24.snapshot(q);
        after.put("observedAt",1000);
        ActChangeR24.unchanged(before,after,q);
        for(Object value:new Object[]{null,"1.5",1.,true}){
            after=ActChangeR24.snapshot(q);
            Map<String,Object> b=(Map<String,Object>)after.get("businessFields");
            if(value==null)b.remove("temperature");else b.put("temperature",value);
            try{ActChangeR24.unchanged(before,after,q);fail();}catch(RuntimeException expected){}
        }
        after=ActChangeR24.snapshot(q);
        ((Map<String,Object>)after.get("businessFields")).put("unknown",true);
        try{ActChangeR24.unchanged(after,after,q);fail();}catch(RuntimeException expected){}
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_policy(policy_hash TEXT PRIMARY KEY,spec_json TEXT,observed INTEGER)");
            for(PolicySpecR27 item:Arrays.asList(p,q))db.execSQL("INSERT INTO r27_policy VALUES(?,?,0)",
                    new Object[]{item.policyHash(),item.fullJson()});
            for(PolicySpecR27 victim:Arrays.asList(p,q)){
                ResearchWriteQueueR27.Batch bad=new ResearchWriteQueueR27.Batch();ActChangeR24.refusal(bad,q);
                bad.add("UPDATE r27_policy SET spec_json=? WHERE policy_hash=?",
                        (victim==p?q:p).fullJson(),victim.policyHash());
                try{apply(db,bad);fail();}catch(RuntimeException expected){
                    assertTrue(expected.toString(),expected.toString().contains("POLICY_KEY"));
                }
                assertEquals(victim.fullJson(),single(db,"SELECT spec_json FROM r27_policy WHERE policy_hash=?",victim.policyHash()));
            }
            ResearchWriteQueueR27.Batch safe=new ResearchWriteQueueR27.Batch();ActChangeR24.refusal(safe,q);
            safe.add("UPDATE r27_policy SET observed=observed+1");apply(db,safe);
            assertEquals("1",single(db,"SELECT observed FROM r27_policy WHERE policy_hash=?",p.policyHash()));
        }
    }
    @Test public void pairedTensorsOwnTheirUsesAndNoChartCredit()throws Exception{checkDirection(false,true);}
}
