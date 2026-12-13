package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.BuildConfig;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;

@RunWith(AndroidJUnit4.class)
public class MemoryR24AndroidTest {
    static final String PATH="root/1";
    static long cpu(){
        try{return android.os.Debug.threadCpuTimeNanos();}catch(LinkageError|RuntimeException unsupported){return -1;}
    }
    static PairedReplayRunnerR30R1 experiment(SQLiteDatabase db,EvalContextR27 ctx,PolicySpecR27 parent,int gen,boolean publish)throws Exception{
        String ds=ctx.data.datasetHash;
        long rev=ResearchInputPinR30R1.revision(db,ds);
        String input=MemoryDutyR24.input(ds,parent.policyHash(),PATH,rev);
        ResearchContractR30R1 contract=new ResearchContractR30R1(ds,parent.policyHash(),FrozenConfirmationR30.currentSemantics(),
                BuildConfig.SOURCE_COMMIT_R26,input,ResearchContractR30R1.Role.SELECT,
                ctx.data.ordinals[ctx.split.selectFrom],ctx.data.ordinals[ctx.split.selectTo-1],System.currentTimeMillis(),rev);
        PairedReplayRunnerR30R1 r=new PairedReplayRunnerR30R1(contract,parent,PATH,ctx,ctx.temperature(parent),gen,64,
                PairedReplayRunnerR30R1.Protocol.RETRAIN_REMOVED);
        while(!r.complete())r.advance(ctx,256);
        if(publish){
            long now=System.currentTimeMillis();ResearchWriteQueueR27.Batch b=ResearchStoreR30R1.paired(r,now);
            MemoryDutyR24.complete(db,b,r,gen,now);apply(db,b);
        }
        return r;
    }
    static ReplayDatasetR27 seed(SQLiteDatabase db)throws Exception{
        PolicySpecR27 p=PruneLinkR24AndroidTest.parent();
        ReplayDatasetR27 d=GrantR24AndroidTest.schema(db,true,3200);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL(BehaviorSignatureR30.DDL);FormulaCatalogR24.install(db);DiscoveryDutyR24.install(db);
        StudyOutcomeR24.install(db);MemoryDutyR24.install(db);MemoryDutyR24.install(db);
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,1,"",d.datasetHash,"ACTIVE","CONTROL",1,1});
        return d;
    }
    static String from(SQLiteDatabase db,String column,String input){
        return single(db,"SELECT "+column+" FROM "+MemoryDutyR24.TABLE+" WHERE input=?",input);
    }
    static String repeat(SQLiteDatabase db,EvalContextR27 ctx,PolicySpecR27 p,PairedReplayRunnerR30R1 r)throws Exception{
        long rev=r.contract.sourceRevision;
        assertTrue(r.gain().estimate().upper95<0);
        String key=r.contract.inputHash,run=from(db,"run",key);
        Map<String,Object> done=new LinkedHashMap<>();done.put("status","DONE");
        done.put("protocol",r.protocol.name());done.put("checkpoint",r.snapshot());
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        assertFalse(MemoryDutyR24.offer(db,b,ctx,p,PATH,rev,2,key,done));
        assertFalse(MemoryDutyR24.offer(db,b,ctx,p,PATH,rev+1,3,key,done));
        assertFalse(MemoryDutyR24.offer(db,b,ctx,p,"root/0",rev,3,key,done));
        done.put("protocol","MASK_FROZEN");
        assertFalse(MemoryDutyR24.offer(db,b,ctx,p,PATH,rev,3,key,done));done.put("protocol",r.protocol.name());
        db.execSQL("UPDATE r27_policy SET state='LIVE' WHERE policy_hash=?",new Object[]{p.policyHash()});
        assertFalse(MemoryDutyR24.offer(db,b,ctx,p,PATH,rev,3,key,done));
        assertEquals("LIVE",single(db,"SELECT state FROM r27_policy WHERE policy_hash=?",p.policyHash()));
        db.execSQL("UPDATE r27_policy SET state='ACTIVE' WHERE policy_hash=?",new Object[]{p.policyHash()});
        long enabled=0,ignored=0;Set<String> children=new HashSet<>();int opportunities=0;
        for(int gen=3;gen<=5;gen++){
            long t=cpu();PairedReplayRunnerR30R1 other=experiment(db,ctx,p,gen,false);long u=cpu();
            assertEquals(r.gain().estimate().upper95,other.gain().estimate().upper95);
            assertEquals(r.without.policyHash(),other.without.policyHash());children.add(other.without.policyHash());
            b=new ResearchWriteQueueR27.Batch();long start=cpu();
            assertTrue(MemoryDutyR24.offer(db,b,ctx,p,PATH,rev,gen,key,done));apply(db,b);long end=cpu();
            if(t>=0&&start>=0&&u>t&&end>start){enabled+=end-start;ignored+=u-t;opportunities++;}
            apply(db,b);
            assertFalse(MemoryDutyR24.offer(db,b,ctx,p,PATH,rev,gen,key,done));
        }
        assertEquals("3",from(db,"reoffers",key));
        System.out.println("R17 SAME_SELECT CONTROL 3 requests per arm. equivalent replays with=0 without=3 novel removals=0 unique="+
                children.size()+" CPU pairs="+opportunities+" withNs="+(opportunities==3?enabled:null)+" withoutNs="+
                (opportunities==3?ignored:null)+" future=UNOBSERVED");
        return run;
    }
    @Test public void newInputCanChallengeAndFaultsNeverExcludeAWholeFamily()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=seed(db);PolicySpecR27 parent=PruneLinkR24AndroidTest.parent();
            String run,first;long originalRevision;
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                PairedReplayRunnerR30R1 r=experiment(db,ctx,parent,2,true);first=r.contract.inputHash;originalRevision=r.contract.sourceRevision;
                run=from(db,"run",first);
                String sql="SELECT payload_json FROM r30r1_research_measure WHERE kind='FAILURE_MEMORY' AND run_id=?";
                String before=single(db,sql,run);
                Map<String,Object> replacements=new LinkedHashMap<>();
                replacements.put("upper95",0);replacements.put("mean",1);replacements.put("evaluatedIssues",199);
                replacements.put("completeBlocks",3);replacements.put("missingIssues",1);replacements.put("incompleteFullBlocks",1);
                replacements.put("sourceAbi","OLD");replacements.put("role","TRAIN");replacements.put("componentPath","root/0");
                replacements.put("counterfactualHash",parent.policyHash());replacements.put("mechanismHash",first);
                replacements.put("retestAllowedForNewInputs",false);replacements.put("familyPermanentlyDisabled",true);
                replacements.put("inputHash",run);
                for(Map.Entry<String,Object> entry:replacements.entrySet()){
                    Map<String,Object> n=PruneLinkR24.decode(before);n.put(entry.getKey(),entry.getValue());
                    db.beginTransaction();
                    try{
                        db.execSQL("UPDATE r30r1_research_measure SET payload_json=? WHERE kind='FAILURE_MEMORY' AND run_id=?",
                                new Object[]{JsonR27.write(n),run});
                        assertTrue(entry.getKey(),ResearchObservatoryR30R1.points(page(db,ctx)).isEmpty());
                    }finally{db.endTransaction();}
                }
                assertEquals(1,ResearchObservatoryR30R1.points(page(db,ctx)).size());
                assertEquals("0",from(db,"reoffers",first));
            }
            // A new sealed history omits the earliest block. It keeps exactly
            // the same parent + removal but the input identity must change.
            List<ReplayDatasetR27.Row> rows=new ArrayList<>();
            for(int i=64;i<d.size();i++)rows.add(d.rowR31(i));
            ReplayDatasetR27 next=ReplayDatasetR27.of(rows);
            long rev=SchemaR27.liveSourceRevision(db),now=System.currentTimeMillis();
            ResearchWriteQueueR27.Batch pin=new ResearchWriteQueueR27.Batch();
            ResearchInputPinR30R1.append(pin,next,rev,now);ReplayKnowledgeStoreR31.appendR31(pin,next,rev,"NEW_INPUT_PINNED",now);
            pin.add("INSERT INTO r27_replay_dataset VALUES(?,?,?,?,?,?,?,?)",next.datasetHash,next.issues[0],
                    next.issues[next.size()-1],next.size(),next.segments(),SplitR27.of(next,null).describe(),now,1);
            apply(db,pin);
            try(FeatureCacheR27 cache=new FeatureCacheR27(next);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(next,null),null)){
                assertTrue(ResearchObservatoryR30R1.points(page(db,ctx)).isEmpty());
                PairedReplayRunnerR30R1 test=experiment(db,ctx,parent,4,true);
                assertNotEquals(first,test.contract.inputHash);
                assertEquals(first,from(db,"prior_input",test.contract.inputHash));
                try{MemoryProofR24.read(db,run,next.datasetHash,rev);fail();}catch(IllegalArgumentException expected){}
                MemoryProofR24 ref=MemoryProofR24.read(db,run,d.datasetHash,originalRevision);
                Map<String,Object> outcome=new LinkedHashMap<>();
                MemoryDutyR24.numbers(db,outcome,ref.c,run);
                assertEquals(1L,outcome.get("completedRetests"));
                assertEquals("0",from(db,"reoffers",first));
            }
        }
    }
    public static void displayFixture(SQLiteDatabase db,String view)throws Exception{
        if("R09".equals(view)){ExpertPageR24AndroidTest.displayFixture(db);return;}
        if("R16".equals(view)){GrantPairR24AndroidTest.seed(db);return;}
        PolicySpecR27 p="R13".equals(view)?ActChangeR24AndroidTest.original(true):PruneLinkR24AndroidTest.parent();
        ReplayDatasetR27 d="R13".equals(view)?ActChangeR24AndroidTest.setup(db,p,false):seed(db);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            if("R13".equals(view)){ActChangeR24AndroidTest.publish(db,p,ctx,false);return;}
            PairedReplayRunnerR30R1 r=experiment(db,ctx,p,2,true);
            apply(db,ResearchObservatoryR30R1.product("R17",MemoryProofR24.KIND,ctx,r.contract.sourceRevision,page(db,ctx),
                    20,System.currentTimeMillis()));
        }
    }
    static Map<String,Object> page(SQLiteDatabase db,EvalContextR27 ctx){
        return ResearchObservatoryR30R1.stored("R17",ctx,db,null);
    }
    @Test public void exactRemovalOnNewbornIsRecoveredTrainedAndConsumedOnce()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 d;String arm,chart,proposal;PolicySpecR27 p=PruneLinkR24AndroidTest.parent(),child;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                d=seed(db);
                try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                    PairedReplayRunnerR30R1 r=experiment(db,ctx,p,2,true);arm=repeat(db,ctx,p,r);
                    Map<String,Object> f=page(db,ctx);assertEquals(f.toString(),1,ResearchObservatoryR30R1.points(f).size());
                    Map<?,?> point=(Map<?,?>)ResearchObservatoryR30R1.points(f).get(0);
                    assertEquals(3L,point.get("skippedDuplicateStudies"));assertNull(point.get("actualCpuSavingsNs"));
                    apply(db,ResearchObservatoryR30R1.product("R17",MemoryProofR24.KIND,ctx,r.contract.sourceRevision,f,20,System.currentTimeMillis()));
                    chart=(String)f.get("runId");
                }
            }
            EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
            cfg.births=4;cfg.minPerFamily=0;cfg.i00PerGeneration=0;cfg.expertShare=0;cfg.fusionShare=0;cfg.crossoverShare=0;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);
                FeatureCacheR27 cache=new FeatureCacheR27(d);
                EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
                loop.generation=7;loop.step();loop.step();EvalContextR27 ctx=loop.context();
                ResearchContextR30R1 research=ResearchContextR30R1.readForCandidates(db,ctx,null,Collections.singletonList(p),System.currentTimeMillis());
                assertTrue(research.isolatedSourcesR341().toString(),research.sourceRunsR31().contains(chart));
                IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();c.archive=Collections.singletonList(p);
                c.generation=7;c.research=research;c.evaluation=ctx;
                child=MutationOpsR27.mutate(p,"M_PRUNE",new StatsR27.SplitMix(1234),c,null);
                assertNotNull(child);assertEquals(DirectedResearchPolicyR30R1.counterfactualR31(p,PATH,7).canonical(),child.canonical());
                assertEquals(Collections.singletonList(chart),ResearchContextR30R1.references(child));
                loop.researchContext=research;loop.addPendingForTest(child);
                ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();loop.stageResearchHypotheses(b,System.currentTimeMillis());apply(db,b);
                proposal=single(db,"SELECT proposal_id FROM r30r1_proposal WHERE run_id=?",chart);
                assertNotNull(proposal);
                StoreR27.EvolutionSink stage=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                loop.setSink(stage);loop.revalidateResearchAdmissions(db);loop.step();
                assertEquals("BORN",loop.pendingState(child.policyHash()));
                loop.commitResearchAdmissions(stage.batch,System.currentTimeMillis());
                ResearchWriteQueueR27.Batch gate=stage.preparedRowsR24(db);apply(db,gate);
                try{apply(db,gate);fail();}catch(RuntimeException expected){}
                assertEquals("1",count(db,"r30r1_consume"));
                StoreR27.EvolutionSink replay=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");loop.setSink(replay);
                assertEquals(4,loop.step);loop.step();loop.commitActualTrainingR24(replay.batch,db);
                apply(db,replay.preparedRowsR24(db));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals("ACTIVE",single(db,"SELECT state FROM r27_policy WHERE policy_hash=?",p.policyHash()));
                assertEquals(p.fullJson(),single(db,"SELECT spec_json FROM r27_policy WHERE policy_hash=?",p.policyHash()));
                Map<?,?> result=StudyOutcomeR24.read(db,proposal,child.policyHash(),d.datasetHash,7);
                assertNotNull(result);assertEquals(false,result.get("independentFuture"));
                Map<?,?> counts=(Map<?,?>)ActChangeR24AndroidTest.report(db).get("developmentTrainedByView");
                assertEquals(1L,counts.get("R17"));
                String text=StudyOutcomeR24.describe(db,chart,"R17",child.policyHash());
                assertTrue(text,text.contains("已训练"));
                Map<String,Object> page=new LinkedHashMap<>();
                StudyOutcomeR24.memoryGraph(db,chart,single(db,"SELECT contract_hash FROM r30r1_analysis_run WHERE run_id=?",chart),page);
                assertEquals(2,ResearchObservatoryR30R1.points(page).size());
                assertEquals(1,((List<?>)page.get("edges")).size());
                db.execSQL("UPDATE r30r1_research_measure SET upper95=0 WHERE run_id=? AND kind='FAILURE_MEMORY'",new Object[]{arm});
                assertTrue(((Number)ReportResearchConsumptionR343.read(db,true).get("invalidOrUnvalidatedRows")).longValue()>0);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
