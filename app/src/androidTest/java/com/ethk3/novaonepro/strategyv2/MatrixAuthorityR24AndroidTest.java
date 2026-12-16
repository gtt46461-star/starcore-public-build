package com.ethk3.novaonepro.strategyv2;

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

@RunWith(AndroidJUnit4.class)
public class MatrixAuthorityR24AndroidTest {
    static final String KIND="NUMBER_POSITION_COMPATIBILITY",FLOW="CROSS_POSITION_FLOW";
    static final String SOURCE=BuildConfig.SOURCE_COMMIT_R26;
    static final String INPUT=StatsR27.sha256("R24 dependency");
    static PolicySpecR27 parent(){
        PolicyAstR27.Node node=PolicyAstR27.op("add",PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",1,32)),
                PolicyAstR27.op("zscore",PolicyAstR27.leaf("cross",2,1)));
        return new PolicySpecR27(node,1,PolicySpecR27.Rule.ALWAYS,0,1,10,false,0,0,
                IdeaFamilyR27.meta("I09","TEST",0,70,"CONTROLLED_OVERCONFIDENCE"));
    }
    @Test public void realPairedRunnerAndItsCounterEvidenceHaveOneTraceableOriginal()throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 data;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                data=PinColdR24AndroidTest.create(db,1400,false);
                ResearchEvolutionStoreR930.createSchema(db);
            }
            try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null);
                long rev;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    rev=ResearchInputPinR30R1.revision(db,data.datasetHash);
                    PolicySpecR27 p=parent();
                    ResearchContractR30R1 proof=new ResearchContractR30R1(data.datasetHash,p.policyHash(),
                            FrozenConfirmationR30.currentSemantics(),SOURCE,INPUT,ResearchContractR30R1.Role.SELECT,
                            data.ordinals[ctx.split.selectFrom],data.ordinals[ctx.split.selectTo-1],2,rev);
                    PairedReplayRunnerR30R1 runner=new PairedReplayRunnerR30R1(proof,p,"readout",ctx,p.temperature,0,64);
                    while(!runner.complete())runner.advance(ctx,53);
                    assertTrue("Intentional high confidence on noise",runner.gain().estimate().upper95<0);
                    apply(db,ResearchStoreR30R1.paired(runner,System.currentTimeMillis()));
                }
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    Map<String,String> artifacts=new LinkedHashMap<>();
                    try(android.database.Cursor q=db.rawQuery("SELECT matrix_hash FROM research_matrix_snapshot_r930 WHERE kind='COUNTERFACTUAL'",null)){
                        assertTrue(q.moveToFirst());
                        artifacts.put("COUNTERFACTUAL",q.getString(0));
                    }
                    for(String kind:new String[]{"CAUSAL_SUPPORT","COUNTER_EVIDENCE"}){
                        MatrixTensorR30R1.Tensor t=persist(db,ctx,kind,rev);
                        artifacts.put(kind,t.hash);
                    }
                    for(Map.Entry<String,String> e:artifacts.entrySet())
                        assertNotNull(MatrixAuthorityR24.reopen(db,e.getKey(),e.getValue(),SOURCE,null));
                    db.execSQL("UPDATE r30r1_research_measure SET mean_gain=mean_gain+.01 WHERE kind='ATOM_PAIRED_GAIN'");
                    for(Map.Entry<String,String> e:artifacts.entrySet()){
                        try{MatrixAuthorityR24.reopen(db,e.getKey(),e.getValue(),SOURCE,null);fail("forged effect");}
                        catch(IllegalArgumentException expected){assertTrue(expected.getMessage(),expected.getMessage().contains("PAIR_GAIN"));}
                    }
                    db.execSQL("DELETE FROM r30r1_research_measure WHERE kind='ATOM_PAIRED_GAIN'");
                    for(Map.Entry<String,String> e:artifacts.entrySet()){
                        try{MatrixAuthorityR24.reopen(db,e.getKey(),e.getValue(),SOURCE,null);fail("deleted source");}
                        catch(IllegalArgumentException expected){assertTrue(expected.getMessage(),expected.getMessage().contains("MISSING_PAIR"));}
                    }
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void pairedFusionParentsStayDistinctButControlOnlyOneChild()throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 data;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                data=PinColdR24AndroidTest.create(db,1400,false);
                ResearchEvolutionStoreR930.createSchema(db);
                for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_policy(")
                        ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_lineage("))db.execSQL(sql);
            }
            try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null);
                PolicySpecR27 a=parent(),b=a.withAst(PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",1,64)),a.meta);
                PolicySpecR27 child=a.withAst(PolicyAstR27.op("sub",a.ast,b.ast),
                        new PolicySpecR27.Meta("I09","M_SUBTREE",Arrays.asList(a.policyHash(),b.policyHash()),2,5,"TEST"));
                long rev;String run;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    rev=ResearchInputPinR30R1.revision(db,data.datasetHash);
                    for(PolicySpecR27 p:Arrays.asList(a,b,child))
                        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                            new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,2,"",data.datasetHash,"CANDIDATE","TEST",1,2});
                    for(PolicySpecR27 p:Arrays.asList(a,b))
                        db.execSQL("INSERT INTO r27_lineage(child_hash,parent_hash,role,operator,generation,created_at) VALUES(?,?,?,?,?,?)",
                            new Object[]{child.policyHash(),p.policyHash(),"PARENT",child.meta.operator,2,2});
                    long start=System.nanoTime();
                    Map<String,Object> frame=ResearchObservatoryR30R1.stored("R10",ctx,db,null);
                    assertEquals(2,ResearchObservatoryR30R1.points(frame).size());
                    apply(db,ResearchObservatoryR30R1.product("R10","OPERATOR_GAIN_COST",ctx,rev,frame,
                            System.nanoTime()-start,System.currentTimeMillis()));
                    run=(String)frame.get("runId");assertTrue(ResearchContextR30R1.read(db,ctx).sourceRunsR31().contains(run));
                }
                String kind="EVOLUTION_CREDIT";
                MatrixTensorR30R1.Tensor t;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    t=persist(db,ctx,kind,rev);
                }
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    Map<?,?> measured=MatrixAuthorityR24.reopen(db,kind,t.hash,SOURCE,null);
                    Map<?,?> d=(Map<?,?>)measured.get("details");
                    assertEquals(2,((List<?>)d.get("parentComparisonsR24")).size());
                    List<?> rows=(List<?>)d.get("pairedChildren");
                    assertEquals(1,rows.size());
                    Map<?,?> winner=(Map<?,?>)rows.get(0);
                    assertEquals("MINIMUM_PARENT_LOWER95",winner.get("basis"));
                    assertEquals(384L,winner.get("n"));
                    for(Object row:(List<?>)d.get("parentComparisonsR24"))
                        assertTrue(((Number)((Map<?,?>)row).get("lower")).doubleValue()>=((Number)winner.get("lower")).doubleValue());
                    assertTrue(ResearchContextR30R1.read(db,ctx).sourceRunsR31().contains(MatrixTensorR30R1.researchRun(t)));
                    db.execSQL("DELETE FROM r27_lineage WHERE parent_hash=?",new Object[]{a.policyHash()});
                    try{MatrixAuthorityR24.reopen(db,kind,t.hash,SOURCE,null);fail("missing parent accepted");}
                    catch(IllegalArgumentException expected){assertTrue(expected.getMessage(),expected.getMessage().contains("CREDIT_MISSING_LINEAGE"));}
                    ResearchContextR30R1 rejected=ResearchContextR30R1.read(db,ctx);
                    assertFalse(rejected.sourceRunsR31().contains(run));
                    assertFalse(rejected.sourceRunsR31().contains(MatrixTensorR30R1.researchRun(t)));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void sameVectorAndRegisteredWindowAreRequiredBeforeComparingLearnedWeights()throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 data;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                data=PinColdR24AndroidTest.create(db,800,false);
                ResearchEvolutionStoreR930.createSchema(db);
            }
            String kind="TEMPORAL_PRECEDENCE";
            try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null);
                long target=data.ordinals[data.size()-1]+2,rev;
                String json=OnlineResearchWindowR30R1.registrationR24(target);
                String hash=HashingSU1.text(json),window=HashingSU1.fields(OnlineResearchWindowR30R1.VERSION,data.datasetHash,hash,SOURCE);
                String history=ModelSurfaceProviderR30.historyHash(data,data.size());
                MatrixTensorR30R1.Tensor t;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    rev=ResearchInputPinR30R1.revision(db,data.datasetHash);
                    for(String sql:ResearchActionSchemaR33.DDL)db.execSQL(sql);
                    db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                            window,data.datasetHash,HashingSU1.text(AtomNetSessionR30.OWNER),"ONLINE_RESEARCH",SOURCE,
                            rev,target,target+1439,hash,OnlineResearchWindowR30R1.STATUS,json,1000});
                    OnlineResearchWindowR30R1.Window w=OnlineResearchWindowR30R1.find(db,data.datasetHash,target);
                    assertNotNull(w);
                    ModelSurfaceProviderR30.Pit pit=new ModelSurfaceProviderR30.Pit(target,target-2,1,history,
                            AtomNetR27.positionedInput(new double[]{.2,.8},1),19000,20000,20000,30000);
                    ModelSurfaceProviderR30.Pit other=new ModelSurfaceProviderR30.Pit(target,target-2,1,history,
                            AtomNetR27.positionedInput(new double[]{.4,.8},1),19000,20000,20000,30000);
                    ModelSurfaceProviderR30.FrozenModelRef current=new ModelSurfaceProviderR30.FrozenModelRef(
                            new AtomNetR27(12,7).encode(),target-2,11000);
                    ModelSurfaceProviderR30.FrozenModelRef prior=new ModelSurfaceProviderR30.FrozenModelRef(
                            new AtomNetR27(12,6).encode(),target-3,10000);
                    try{ModelReplayStudyR30R1.freeze(w,pit,ModelSurfaceProviderR30.predict(other,current),prior);fail("different features");}
                    catch(IllegalStateException expected){assertEquals("MODEL_PAIR_NOT_SAME_PREDRAW",expected.getMessage());}
                    ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
                    ModelReplayStudyR30R1.appendRequestedR335(db,batch,w,pit,ModelSurfaceProviderR30.predict(pit,current),prior);
                    apply(db,batch);
                    assertNull(MatrixTemporalR24.tensor(db,StatsR27.sha256("other"),rev));
                    assertNull(MatrixTemporalR24.tensor(db,data.datasetHash,rev+1));
                    t=persist(db,ctx,kind,rev);
                }
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    Map<?,?> actual=MatrixAuthorityR24.reopen(db,kind,t.hash,SOURCE,null);
                    Map<?,?> d=(Map<?,?>)actual.get("details");
                    assertEquals(window,d.get("sourceRun"));
                    assertEquals(target,((Map<?,?>)d.get("originalReceipt")).get("targetOrdinal"));
                    assertFalse(ResearchContextR30R1.read(db,ctx).sourceRunsR31().contains(MatrixTensorR30R1.researchRun(t)));
                    db.execSQL("DELETE FROM r30r1_research_measure WHERE run_id=?",new Object[]{window});
                    try{MatrixAuthorityR24.reopen(db,kind,t.hash,SOURCE,null);fail("no original receipt");}
                    catch(IllegalArgumentException expected){assertTrue(expected.getMessage(),expected.getMessage().contains("REGISTRATION_RECEIPT_MISSING"));}
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void measuredResourceCellsControlThisSessionOnlyAndDoNotInventMemoryOrQueueTime()throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 data;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                data=PinColdR24AndroidTest.create(db,800,false);
                ResearchEvolutionStoreR930.createSchema(db);
            }
            String kind="RESOURCE_EFFICIENCY",session=UUID.randomUUID().toString();
            try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null);
                ResearchPoolR27.TaskCostsR24 meter=new ResearchPoolR27.TaskCostsR24();
                MatrixTensorR30R1.Tensor t;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    long rev=ResearchInputPinR30R1.revision(db,data.datasetHash);
                    assertNull(MatrixEvidenceR30R1.efficiencyR24(ctx,rev,meter.snapshot(session)));
                    long start=android.os.SystemClock.currentThreadTimeMillis();
                    String signature=INPUT;
                    do{
                        for(int i=0;i<16;i++)signature=StatsR27.sha256(signature);
                    }while(android.os.SystemClock.currentThreadTimeMillis()-start<120);
                    long split=android.os.SystemClock.currentThreadTimeMillis();
                    meter.record("digest",1000000L*(split-start));
                    assertNotEquals(INPUT,signature);
                    assertEquals(64,StatsR27.sha256(signature).length());
                    meter.record("proof",1000000L*(android.os.SystemClock.currentThreadTimeMillis()-split));
                    List<Map<String,Object>> costs=meter.snapshot(session);
                    OutcomeR31 produced=produceR31(kind,false,data.datasetHash,rev,
                            ()->MatrixEvidenceR30R1.efficiencyR24(ctx,rev,costs));
                    assertEquals(produced.reason,StatusR31.PRODUCED,produced.status);
                    t=produced.tensor.scheduledR24(INPUT);
                    assertEquals(4,t.presentCells);
                    ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
                    MatrixTensorR30R1.append(batch,t,System.currentTimeMillis());
                    apply(db,batch);
                    costs.get(1).put("session","foreign");
                    assertEquals(StatusR31.INVALID,produceR31(kind,false,data.datasetHash,rev,
                            ()->MatrixEvidenceR30R1.efficiencyR24(ctx,rev,costs)).status);
                }
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    ResearchPoolR27.ResourceBudget budget=ResearchPoolR27.readResourceBudgetR24(db,session);
                    assertEquals(MatrixTensorR30R1.researchRun(t),budget.run);
                    assertEquals(Integer.valueOf(100),budget.quantums.get("digest"));
                    assertEquals(Integer.valueOf(200),budget.quantums.get("proof"));
                    assertTrue(ResearchPoolR27.readResourceBudgetR24(db,"foreign").quantums.isEmpty());
                    eraseMeasure(db,t);
                    assertTrue(ResearchPoolR27.readResourceBudgetR24(db,session).quantums.isEmpty());
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    private static int pick(ResearchContextR30R1 learner){
        for(int seed=0;seed<64;seed++){
            int value=learner.position(new StatsR27.SplitMix(seed),-1);
            if(value>0)return value;
        }
        return -1;
    }
    private static MatrixTensorR30R1.Tensor persist(SQLiteDatabase db,EvalContextR27 ctx,String kind,long revision)
            throws Exception{
        OutcomeR31 computed=produceOrdinary(kind,ctx,Collections.emptyList(),revision,db,null);
        assertEquals(computed.reason,StatusR31.PRODUCED,computed.status);
        MatrixTensorR30R1.Tensor t=computed.tensor.scheduledR24(INPUT);
        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        MatrixTensorR30R1.append(batch,t,System.currentTimeMillis());
        apply(db,batch);
        return t;
    }
    static void eraseMeasure(SQLiteDatabase db,MatrixTensorR30R1.Tensor t){
        db.execSQL("DELETE FROM r30r1_research_measure WHERE run_id=? AND measure_key=?",
                new Object[]{MatrixTensorR30R1.researchRun(t),"MATRIX:"+t.kind});
    }
    @Test public void coldOriginalDrivesPositionCacheCannotSubstituteAndFailureIsLocal()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 dataset;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                dataset=PinColdR24AndroidTest.create(db,800,false);
                ResearchEvolutionStoreR930.createSchema(db);
            }
            try(FeatureCacheR27 cache=new FeatureCacheR27(dataset)){
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(dataset,null),null);
                MatrixTensorR30R1.Tensor t,flow;long revision;
                Map<String,Object> hint;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    revision=ResearchInputPinR30R1.revision(db,dataset.datasetHash);
                    t=persist(db,ctx,KIND,revision);flow=persist(db,ctx,FLOW,revision);
                    hint=receiptR31("R930:"+KIND,INPUT,dataset.datasetHash,revision,
                            new OutcomeR31(StatusR31.PRODUCED,t,""),null,1);
                    db.execSQL("INSERT OR REPLACE INTO r27_chart_cache VALUES(?,?,?,?)",
                            new Object[]{PANEL,KIND,JsonR27.write(hint),1});
                    assertTrue(MatrixAuthorityR24.canSkip(db,KIND,INPUT,hint,dataset.datasetHash,revision));
                    assertFalse(MatrixAuthorityR24.canSkip(db,KIND,INPUT,hint,dataset.datasetHash,revision+1));
                    Map<String,Object> reversed=new LinkedHashMap<>(hint);
                    assertNotEquals(INPUT,t.hash);
                    reversed.put("matrixHash",hint.get("inputIdentity"));
                    reversed.put("inputIdentity",hint.get("matrixHash"));
                    assertFalse(MatrixAuthorityR24.canSkip(db,KIND,INPUT,reversed,dataset.datasetHash,revision));
                    assertFalse(MatrixAuthorityR24.canSkip(db,KIND,t.hash,reversed,dataset.datasetHash,revision));
                    reversed.put("matrixHash",t.hash);
                    assertFalse(MatrixAuthorityR24.canSkip(db,KIND,t.hash,reversed,dataset.datasetHash,revision));
                    // Even a consistent pointer to a real output for a sibling is rejected.
                    reversed.put("matrixHash",flow.hash);reversed.put("inputIdentity",INPUT);
                    reversed.put("originalResearchRun",MatrixTensorR30R1.researchRun(flow));
                    assertFalse(MatrixAuthorityR24.canSkip(db,KIND,INPUT,reversed,dataset.datasetHash,revision));
                    assertTrue(MatrixAuthorityR24.canSkip(db,KIND,INPUT,hint,dataset.datasetHash,revision));
                }
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    assertEquals(JsonR27.parse(t.payload),MatrixAuthorityR24.reopen(db,KIND,t.hash,SOURCE,null));
                    ResearchContextR30R1 learner=ResearchContextR30R1.read(db,ctx);
                    int position=pick(learner);
                    assertTrue(position>0&&position<=10);
                    // Independent sum of squared deviations from uniform, directly from original draws.
                    double best=-1,chosen=-1;
                    int to=ctx.split.selectTo,from=Math.max(ctx.split.selectFrom,to-256);
                    for(int p=0;p<10;p++){
                        int[] hist=new int[10];double score=0;
                        for(int i=from;i<to;i++)hist[dataset.draws[i][p]-1]++;
                        for(int count:hist)score+=Math.pow((count+1)/(to-from+10.)-.1,2);
                        best=Math.max(best,score);if(position==p+1)chosen=score;
                    }
                    assertEquals(best,chosen,1e-12);
                    Map<String,Object> forged=new LinkedHashMap<>(hint);
                    forged.put("inputIdentity",StatsR27.sha256("fresh"));
                    assertFalse(MatrixAuthorityR24.canSkip(db,KIND,(String)forged.get("inputIdentity"),forged,
                            dataset.datasetHash,revision));
                    eraseMeasure(db,t);
                    assertFalse(MatrixAuthorityR24.canSkip(db,KIND,INPUT,hint,dataset.datasetHash,revision));
                    assertEquals(-1,pick(ResearchContextR30R1.read(db,ctx)));
                    assertNotNull(MatrixAuthorityR24.reopen(db,FLOW,flow.hash,SOURCE,null));
                    // A genuinely new dependency must be publishable after the bad original is isolated.
                    MatrixTensorR30R1.Tensor fresh=build(KIND,ctx,null,revision).scheduledR24((String)forged.get("inputIdentity"));
                    ResearchWriteQueueR27.Batch replacement=new ResearchWriteQueueR27.Batch();
                    MatrixTensorR30R1.append(replacement,fresh,System.currentTimeMillis());
                    apply(db,replacement);
                    assertEquals(position,pick(ResearchContextR30R1.read(db,ctx)));
                    db.execSQL("UPDATE research_matrix_snapshot_r930 SET payload_json=? WHERE matrix_hash=?",
                            new Object[]{flow.payload,fresh.hash});
                    assertThrows(IllegalArgumentException.class,()->MatrixAuthorityR24.reopen(db,KIND,fresh.hash,SOURCE,null));
                    assertEquals(-1,pick(ResearchContextR30R1.read(db,ctx)));
                    assertNotNull(MatrixAuthorityR24.reopen(db,FLOW,flow.hash,SOURCE,null));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    private static PolicySpecR27 hypothesis(ResearchContextR30R1 learner,PolicySpecR27 teacher){
        IdeaFamilyR27.Context ideas=new IdeaFamilyR27.Context();
        ideas.champion=teacher;ideas.generation=2;
        for(int seed=11;seed<27;seed++){
            learner.begin();
            PolicySpecR27 child=learner.premiseHypothesis(ideas,new StatsR27.SplitMix(seed));
            if(child!=null)return child;
        }
        return null;
    }
    private static MatrixTensorR30R1.Tensor register(SQLiteDatabase db,EvalContextR27 ctx,
                                                     long revision,String kind,PolicySpecR27 teacher)throws Exception{
        OutcomeR31 outcome=produceOrdinary(kind,ctx,Collections.singletonList(teacher),revision,db,null);
        assertEquals(kind+"/"+outcome.reason,StatusR31.PRODUCED,outcome.status);
        MatrixTensorR30R1.Tensor t=outcome.tensor.scheduledR24(INPUT);
        ResearchWriteQueueR27.Batch writes=new ResearchWriteQueueR27.Batch();
        MatrixTensorR30R1.append(writes,t,System.currentTimeMillis());
        apply(db,writes);
        assertNotNull(MatrixAuthorityR24.reopen(db,kind,t.hash,SOURCE,null));
        return t;
    }
    @Test public void commutativePremiseNeedsItsOwnReopenedPairedEvidence()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 dataset;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                dataset=PinColdR24AndroidTest.create(db,2400,false,true);
                ResearchEvolutionStoreR930.createSchema(db);
            }
            PolicyAstR27.Node product=PolicyAstR27.op("mul",PolicyAstR27.leaf("freq",1,32),
                    PolicyAstR27.leaf("cross",2,1));
            PolicySpecR27 teacher=new PolicySpecR27(PolicyAstR27.op("sub",product,PolicyAstR27.leaf("gap",1)),
                    1,PolicySpecR27.Rule.ALWAYS,0,1,.75,true,0,0,parent().meta);
            assertEquals(1,InvarianceStudyR24.exchange(teacher).index);
            MatrixTensorR30R1.Tensor evidence,reverse,pair;
            long revision;
            try(FeatureCacheR27 cache=new FeatureCacheR27(dataset)){
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(dataset,null),null);
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    revision=ResearchInputPinR30R1.revision(db,dataset.datasetHash);
                    evidence=register(db,ctx,revision,"EVIDENCE_TEACHER",teacher);
                    reverse=register(db,ctx,revision,"REVERSE_REASONING",teacher);
                    ResearchContextR30R1 partial=ResearchContextR30R1.read(db,ctx);
                    assertTrue(partial.sourceRunsR31().contains(MatrixTensorR30R1.researchRun(evidence)));
                    assertTrue(partial.sourceRunsR31().contains(MatrixTensorR30R1.researchRun(reverse)));
                    assertNull(hypothesis(partial,teacher));
                    pair=register(db,ctx,revision,"INVARIANCE",teacher);
                    assertTrue(MatrixContractR24.verify(pair).counts[0][0]>0);
                }
            }
            try(FeatureCacheR27 cache=new FeatureCacheR27(dataset);
                SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(dataset,null),null);
                assertEquals(revision,ResearchInputPinR30R1.revision(db,dataset.datasetHash));
                ResearchContextR30R1 full=ResearchContextR30R1.read(db,ctx);
                assertTrue(full.sourceRunsR31().contains(MatrixTensorR30R1.researchRun(pair)));
                PolicySpecR27 child=hypothesis(full,teacher);
                assertNotNull(child);
                assertNotEquals(teacher.policyHash(),child.policyHash());
                assertNotEquals(InvarianceStudyR24.exchange(teacher).alternative.policyHash(),child.policyHash());
                for(var tensor:Arrays.asList(evidence,reverse,pair))
                    assertTrue(child.meta.reason.contains(MatrixTensorR30R1.researchRun(tensor)));
                eraseMeasure(db,pair);
                assertNull(hypothesis(ResearchContextR30R1.read(db,ctx),teacher));
                assertNotNull(MatrixAuthorityR24.reopen(db,reverse.kind,reverse.hash,SOURCE,null));
                assertThrows(IllegalArgumentException.class,
                        ()->MatrixAuthorityR24.reopen(db,pair.kind,pair.hash,SOURCE,null));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

}
