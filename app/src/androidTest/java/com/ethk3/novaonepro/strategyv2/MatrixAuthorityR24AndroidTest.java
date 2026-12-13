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
                    for(String kind:new String[]{"CAUSAL_SUPPORT","COUNTER_EVIDENCE"}){
                        MatrixTensorR30R1.Tensor t=persist(db,ctx,kind,rev);
                        assertNotNull(MatrixAuthorityR24.reopen(db,kind,t.hash,SOURCE,null));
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
}
