package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;

/** Separate disposable owners. No pressure control sets the generation, a
 * policy state, birth threshold, learned counter or confirmation status. */
public final class CreationLoad35Test {
    static long number(SQLiteDatabase db,String q){
        try(Cursor c=db.rawQuery(q,null)){assertTrue(q,c.moveToFirst());return c.getLong(0);}
    }
    static ReplayDatasetR27 seed(SQLiteDatabase db,boolean planted)throws Exception{
        return finishSeed(db,GrantR24AndroidTest.schema(db,planted,2400));
    }
    // Predeclared disjoint calendars. Two different causal directions and
    // an iid negative control. Each has its own source pin and raw draws.
    static ReplayDatasetR27 independent(SQLiteDatabase db,int round)throws Exception{
        int n=2400,lag=round==2?2:1,source=round==2?7:2;
        long seed=1926497L+round;
        long start=TargetIssueResolver.sequenceOrdinalSU1(
                new String[]{"202602011427","202604011427","202606011427"}[round]);
        StatsR27.SplitMix rng=new StatsR27.SplitMix(seed);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        PinColdR24AndroidTest.schema(db);
        db.beginTransaction();
        try{
            for(int t=0;t<n;t++){
                String issue=TargetIssueResolver.fromSequenceOrdinalSU1(start+t);
                long scheduled=StageClock.due(issue);
                int[] numbers=ReplayDatasetR27.randomPermutation(rng);
                if(round!=1&&t>=lag&&rng.chance(.40)){
                    int value=rows.get(t-lag).numbers[source-1];
                    for(int j=0;j<10;j++)if(numbers[j]==value){
                        numbers[j]=numbers[0];numbers[0]=value;break;
                    }
                }
                ReplayDatasetR27.Row row=new ReplayDatasetR27.Row(issue,start+t,numbers,scheduled,
                        scheduled+(t==99?69000:600),ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN");
                rows.add(row);PinColdR24AndroidTest.insert(db,row);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        ReplayDatasetR27 d=ReplayDatasetR27.of(rows);
        long rev=SchemaR27.liveSourceRevision(db),now=System.currentTimeMillis();
        assertEquals(n,rev);
        var batch=new ResearchWriteQueueR27.Batch();
        ResearchInputPinR30R1.append(batch,d,rev,now);
        ReplayKnowledgeStoreR31.appendR31(batch,d,rev,"NEW_INPUT_PINNED",now);
        batch.add("INSERT INTO r27_replay_dataset VALUES(?,?,?,?,?,?,?,?)",d.datasetHash,d.issues[0],
                d.issues[n-1],n,d.segments(),SplitR27.of(d,null).describe(),now,1);
        apply(db,batch);
        System.out.println("SYNTHETIC_INPUT seed="+seed+" dataset="+d.datasetHash+" first="+d.issues[0]
                +" last="+d.issues[n-1]+" signal="+(round==1?"NONE":source+"@"+lag+" -> 1 p=.40"));
        FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_session("))db.execSQL(sql);
        db.execSQL("INSERT INTO r26_session VALUES(?,1,'test','RUNNING',1,1)",new Object[]{GrantR24AndroidTest.SESSION});
        GrantR24.install(db);
        return finishSeed(db,d);
    }
    static ReplayDatasetR27 finishSeed(SQLiteDatabase db,ReplayDatasetR27 d)throws Exception{
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL(BehaviorSignatureR30.DDL);FormulaCatalogR24.install(db);DiscoveryDutyR24.install(db);
        StudyOutcomeR24.install(db);
        for(PolicySpecR27 p:MechanismR24AndroidTest.pair)MoleculeR24AndroidTest.record(db,d,p);
        for(int k=0;k<12;k++){
            var page=FormulaCatalogR24.prepareImport(db);
            if(page==null)break;
            apply(db,page.batch);
        }
        new FormulaCatalogR24(db);
        return d;
    }
    static EvolutionLoopR27.Config config(int round){
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.births=160;cfg.seed=624917+round;
        return cfg;
    }
    private static void store(SQLiteDatabase db,StoreR27.EvolutionSink sink,EvolutionLoopR27 loop)throws Exception{
        String state=loop.snapshot();
        MechanismR24AndroidTest.cursor(sink.batch,loop,state);
        var rows=sink.preparedRowsR24(db);
        db.beginTransaction();
        try{ResearchWriteQueueR27.execute(db,rows,"R35_CREATION_LOAD");db.setTransactionSuccessful();}
        finally{db.endTransaction();}
        assertEquals(state,single(db,"SELECT snapshot FROM r27_evolution_cursor WHERE loop=?",RuntimeR27.LOOP));
    }
    static int count(String state,boolean gate,Set<String> allIdeas,Set<String> mechanisms){
        List<?> items=(List<?>)((Map<?,?>)JsonR27.parse(state)).get("pending");
        Set<String> distinct=new LinkedHashSet<>(),families=new TreeSet<>();
        Map<String,Integer> reasons=new TreeMap<>();
        int slots=0,executable=0;
        for(Object row:items){
            Map<?,?> fields=(Map<?,?>)row;
            if(gate&&!"BORN".equals(fields.get("state"))){
                String reason=String.valueOf(fields.get("reason"));
                reasons.merge(reason.split("[:@]")[0],1,Integer::sum);continue;
            }
            if(!(fields.get("spec") instanceof String))continue;
            PolicySpecR27 p=PolicySpecR27.parse((String)fields.get("spec"));slots++;
            if(!BirthGateR27.candidateContract(p).ok||RouteGuardR24.reject(p.ast)!=null)continue;
            executable++;families.add(EvolutionLoopR27.familyR31(p));
            distinct.add(FormulaIdentityR341.normalizedPolicy(p));
            if(gate){
                FormulaMechanismR24 f=new FormulaMechanismR24(p);
                if(f.substantive){allIdeas.add(f.idea);mechanisms.add(f.strategy);}
            }
        }
        System.out.println("SYNTHETIC_BIRTH gate="+gate+" slots="+items.size()+" compiled="+slots+" executable="+executable
                +" normalized="+distinct.size()+" families="+families+" refusals="+reasons);
        return distinct.size();
    }
    // Count a model once for its actual update equation. Never give a
    // second name to a new lag, horizon, hyperparameter or readout.
    static String law(PolicySpecR27 p,FormulaExecutionR24.Record r){
        if(r.changed>0&&BoardProgramR24.root(p)){
            String op=BoardPreferenceR24.base(p.ast);
            if(BoardProcessR24.supports(op))return "PERMUTATION_LIKELIHOOD_SWITCH";
            if(BoardAdaptiveR24.supports(op))return "POOLED_RIDGE_RESPONSE";
            if(BoardSequenceR24.LINK.equals(op))return "DIRECTED_JOINT_INNOVATION";
            if(BoardProgramR24.TRANSPORT.equals(op))return "DECAYED_TRANSPORT";
        }
        if(r.fit>0&&p.fitTemperature&&!BoardProgramR24.root(p))return "TRAIN_TEMPERATURE";
        return null;
    }
    static int readTraining(SQLiteDatabase db,ReplayDatasetR27 d){
        int actual=0;
        try(Cursor c=db.rawQuery("SELECT proposal,child,generation FROM r24_study_development",null)){
            while(c.moveToNext()){
                var proof=StudyOutcomeR24.read(db,c.getString(0),c.getString(1),d.datasetHash,c.getInt(2));
                if(StudyFitR35.actual(proof))actual++;
            }
        }
        var report=ReportResearchConsumptionR343.read(db,true);
        assertEquals(0,((Number)report.get("developmentTrainingUnverified")).intValue());
        var byView=(Map<?,?>)report.get("fittedOrUpdatedAndActedByViewR35");
        assertNotNull(byView);assertTrue(((Number)byView.get(LagResearchR24.MATRIX)).intValue()>0);
        return actual;
    }
    static long[] run(File f,int round,Set<String> ideas,Set<String> mechanisms,Set<String> laws)throws Exception{
        boolean planted=round!=1;long started=System.nanoTime();int compiled,born;
        ReplayDatasetR27 d;
        EvolutionLoopR27.Config cfg=config(round);
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            d=independent(db,round);
            StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,sink,System::currentTimeMillis)){
                loop.sourceCommit=BuildConfig.SOURCE_COMMIT_R26;
                loop.step();assertEquals(2,loop.step);var ctx=loop.context();
                System.out.println("SYNTHETIC_ROUND "+round+" planted="+planted+" "+ctx.split.describe()+" seed="+cfg.seed);
                for(String view:Arrays.asList("R08","R12"))MechanismR24AndroidTest.publish(db,ctx,view);
                var policies=MechanismR24AndroidTest.pair;
                long rev=ResearchInputPinR30R1.revision(db,d.datasetHash);
                for(String kind:Arrays.asList("NUMBER_POSITION_COMPATIBILITY","CROSS_POSITION_FLOW","FORWARD_REASONING",
                        "REVERSE_REASONING","EVIDENCE_TEACHER","CONTRADICTION","TEACHER_DIVERSITY","ALGORITHM_COMPLEMENTARITY")){
                    var outcome=MatrixResearchR30R1.produceOrdinary(kind,ctx,policies,rev,db,null);
                    assertNotNull(kind+":"+outcome.reason,outcome.tensor);
                    MatrixBinding35Test.publish(db,outcome.tensor.scheduledR24(StatsR27.sha256("LOAD:"+kind+":"+round)));
                }
                loop.researchContext=MechanismR24AndroidTest.read(db,ctx);
                System.out.println("SYNTHETIC_SOURCE available="+loop.researchContext.sourceRunsR31().size()+
                        " isolated="+loop.researchContext.isolatedSourcesR341());
                loop.step();assertEquals(3,loop.step);
                loop.stageResearchHypotheses(sink.batch,System.currentTimeMillis());
                compiled=count(loop.snapshot(),false,ideas,mechanisms);store(db,sink,loop);
            }
        }
        for(int stage=3;stage<=4;stage++){
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null);FeatureCacheR27 cache=new FeatureCacheR27(d)){
                StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                String state=single(db,"SELECT snapshot FROM r27_evolution_cursor WHERE loop=?",RuntimeR27.LOOP);
                try(EvolutionLoopR27 loop=EvolutionLoopR27.restore(state,cfg,cache,sink,System::currentTimeMillis)){
                    loop.sourceCommit=BuildConfig.SOURCE_COMMIT_R26;
                    assertEquals(stage,loop.step);
                    if(stage==3){
                        loop.revalidateResearchAdmissions(db);loop.bindCatalogR24(db,sink.batch);loop.step();
                        loop.commitResearchAdmissions(sink.batch,System.currentTimeMillis());
                        count(loop.snapshot(),true,ideas,mechanisms);
                    }else{
                        loop.step();loop.commitActualTrainingR24(sink.batch,db);
                    }
                    store(db,sink,loop);
                    System.out.println("SYNTHETIC_STEP round="+round+" stage="+stage+" spent="+loop.creation.spentThisGeneration()
                            +" elapsedMs="+(System.nanoTime()-started)/1000000);
                }
            }
        }
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
            born=(int)number(db,"SELECT count(*) FROM r27_policy WHERE state='BORN'");
            long trained=0,acted=0;
            String cols="e."+FormulaExecutionR24.COLUMNS.replace(",",",e.");
            try(var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,SplitR27.of(d,null),null);
                var c=db.rawQuery("SELECT "+cols+",p.spec_json FROM r24_formula_execution e JOIN r27_policy p ON p.policy_hash=e.policy "
                    +"AND p.dataset_hash=e.dataset AND p.birth_generation=e.generation JOIN r24_formula_catalog g ON g.policy=e.policy "
                    +"WHERE p.state='BORN' AND g.source='OBSERVED_PROBE'",null)){
                while(c.moveToNext()){
                    var proof=FormulaExecutionR24.Record.read(c);
                    if(!proof.trained()||!proof.used())continue;
                    trained++;
                    if(proof.acts==0)continue;
                    acted++;
                    PolicySpecR27 p=PolicySpecR27.parse(c.getString(16));
                    assertEquals(proof.policy,p.policyHash());
                    String law=law(p,proof);
                    if(law==null||laws.contains(law))continue;
                    var fresh=FormulaExecutionR24.evaluate(ctx,p);
                    var replay=FormulaExecutionR24.measure(ctx,p,proof.generation,fresh.trace);
                    assertEquals(law,proof.proof,replay.proof);
                    System.out.println("SYNTHETIC_RETRAIN model="+law+" policy="+proof.policy+
                            " execution="+proof.proof+" fit="+proof.fit+" changed="+proof.changed+
                            " actions="+proof.acts+" hits="+proof.hits);
                    laws.add(law);
                }
            }
            long bound=number(db,"SELECT count(*) FROM r30r1_proposal");
            long used=number(db,"SELECT count(*) FROM r30r1_consume");
            long study=number(db,"SELECT count(*) FROM r24_study_development");
            int actual=readTraining(db,d);
            System.out.println("SYNTHETIC_READBACK round="+round+" executable="+compiled+" born="+born+
                    " trained="+trained+" developmentActions="+acted+" bound="+bound+" consumed="+used+" study="+study+
                    " actualFit="+actual+" models="+laws.size()+" cumulativeIdeas="+ideas.size()+" mechanisms="+mechanisms.size()+" dbBytes="+f.length());
            return new long[]{compiled,born,trained,acted,bound,used,study,actual};
        }
    }
    @Test public void independentEqualBudgetDevelopmentTurns()throws Exception{
        Set<String> ideas=new HashSet<>(),mechanisms=new HashSet<>(),laws=new TreeSet<>();
        List<long[]> results=new ArrayList<>();
        for(int round=0;round<3;round++){
            File f=ResearchDutyR24AndroidTest.file();
            try{results.add(run(f,round,ideas,mechanisms,laws));}
            finally{
                String folder=System.getProperty("starcore.rev35.replayDirectory");
                if(folder!=null&&f.length()>0)java.nio.file.Files.copy(f.toPath(),
                        new File(folder,"synthetic-round-"+round+".db").toPath());
                SQLiteDatabase.deleteDatabase(f);
            }
        }
        for(long[] r:results){
            assertTrue(Arrays.toString(r),r[0]>=100);
            assertTrue(Arrays.toString(r),r[1]>=10&&r[2]>=10&&r[3]>=10);
            assertTrue(Arrays.toString(r),r[4]>=1&&r[5]>=1&&r[6]>=1&&r[7]>=1);
        }
        assertTrue(laws.toString(),laws.size()>=4);assertTrue(ideas.size()>=6);assertTrue(mechanisms.size()>=20);
    }
}
