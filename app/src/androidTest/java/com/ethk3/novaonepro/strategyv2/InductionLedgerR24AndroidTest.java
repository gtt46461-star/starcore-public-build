package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.file;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

/** Isolated production generation sink, with no confirmation dispatch or
 * payment capabilities. Planted signals are engineering controls only. */
@SuppressWarnings("unchecked")
@RunWith(AndroidJUnit4.class)
public class InductionLedgerR24AndroidTest {
    static final String OWNER="R24_INDUCTION_CONTROL";
    private static void schema(SQLiteDatabase db){
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:RuntimeSchemaR26.DDL)
            if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL(BehaviorSignatureR30.DDL);
        FormulaCatalogR24.install(db);
        DiscoveryDutyR24.install(db);
    }
    private static ReplayDatasetR27 fixture(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(3000,2352L,null);
        StatsR27.SplitMix random=new StatsR27.SplitMix(2363L);
        int[][] x=new int[d.size()][];
        int[] last=new int[11];
        for(int t=0;t<d.size();t++){
            int[] a=x[t]=d.draws[t].clone();
            if(t>40&&random.chance(.91)){
                random.nextInt(2);
                int oldest=1;
                for(int j=2;j<=10;j++)if(last[j]<last[oldest])oldest=j;
                int target=random.chance(.56)?oldest:x[t-1][1];
                int j=0;while(a[j]!=target)j++;
                a[j]=a[0];a[0]=target;
            }
            last[a[0]]=t;
        }
        return d.withDraws(x);
    }
    static Map<String,Object> asMap(Object v){return (Map<String,Object>)v;}
    /** Two interacting sources in a disposable permutation stream. The generator
     * sees only prefixes. No program, fitted weights or labels enter production. */
    static ReplayDatasetR27 dualFixture(){return planted(0);}
    // Same stream in every case. Retain the original max branch as a
    // veto control. Separate development controls exercise two products
    // (branch 1) and a difference (branch 2), including actual halving.
    static ReplayDatasetR27 planted(int branch){
        ReplayDatasetR27 original=ReplayDatasetR27.synthetic(3000,31242L,null);
        int[][] x=new int[original.size()][];
        int[][][] counts=new int[2][10][10];
        StatsR27.SplitMix random=new StatsR27.SplitMix(31243L);
        for(int t=0;t<x.length;t++){
            int[] a=x[t]=original.draws[t].clone();
            if(t>=40&&random.chance(branch==1?.62:.91)){
                int[] last=x[t-1];
                double[] one=controlScale(counts[0][last[0]-1]),two=controlScale(counts[1][x[t-2][0]-1]);
                double best=Double.NEGATIVE_INFINITY;int at=0;
                for(int d=1;d<=10;d++){
                    double l=(d==last[1]?3:-1./3)*one[d-1];
                    double b=d==last[2]?3:-1./3;
                    double r=branch==1?b*two[d-1]:branch==2?b-two[d-1]:Math.max(b,two[d-1]);
                    double y=(branch==2?l-r:Math.min(l,r))+1.e-5*random.nextInt(100);
                    if(y>best){best=y;at=d;}
                }
                int j=0;while(a[j]!=at)j++;
                a[j]=a[0];a[0]=at;
            }
            for(int k=0;k<2;k++)if(t>k)counts[k][x[t-1-k][0]-1][a[0]-1]++;
        }
        return original.withDraws(x);
    }
    private static double[] controlScale(int[] row){
        double[] result=new double[10];
        double mu=Arrays.stream(row).average().getAsDouble(),s=0;
        for(int i=0;i<10;i++){result[i]=row[i]-mu;s+=result[i]*result[i];}
        if(s>0)for(int i=0;i<10;i++)result[i]/=StrictMath.sqrt(s/10);
        return result;
    }

    @Test public void committedCursorResumesMinedStructureAndActualStoreReportsPairedOutcomes()throws Exception{
        verifyGeneration(planted(2),false,true);
    }
    @Test public void learnedBranchesRemainBoundAfterEverySqliteReopenAndPayAllSixComparisons()throws Exception{
        verifyGeneration(planted(1),true,true);
    }
    @Test public void tiedDescriptorRetiresOriginalSingleWithoutObserverCredit()throws Exception{
        verifyGeneration(fixture(),false,false);
    }
    @Test public void originalDualReopensBeforeVetoAndPreservesAllSixComparisons()throws Exception{
        verifyGeneration(dualFixture(),true,false);
    }
    private void verifyGeneration(ReplayDatasetR27 d,boolean composed,boolean admitted)throws Exception{
        File file=file();
        try(FeatureCacheR27 cache=new FeatureCacheR27(d)){
            EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
            cfg.births=8;cfg.minPerFamily=0;cfg.expertShare=0;cfg.nullControl=false;
            String root=null,policy=null;
            for(int stage=1;stage<=7;stage++){
                if(stage==5&&composed)reopenAlteredSelection(file,cfg,cache);
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    if(stage==1)schema(db);
                    StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(OWNER,d.issues[d.size()-1]);
                    String before=stage==1?null:value(db,"SELECT snapshot FROM r27_evolution_cursor");
                    try(EvolutionLoopR27 loop=stage==1?new EvolutionLoopR27(cfg,cache,sink,()->777L)
                            :EvolutionLoopR27.restore(before,cfg,cache,sink,()->777L)){
                        assertEquals(stage,loop.step);
                        if(stage==3){
                            apply(db,FormulaCatalogR24.prepareImport(db).batch);
                            loop.revalidateResearchAdmissions(db);
                            loop.bindCatalogR24(db,sink.batch);
                        }
                        if(stage==2)loop.stageObserverLearningR24(db);
                        loop.step();
                        if(stage==2)loop.stageResearchHypotheses(sink.batch,777L);
                        if(stage==5)loop.registerResearchSurvivorsR24(sink.batch);
                        String bytes=loop.snapshot();
                        assertEquals(JsonR27.write(JsonR27.parse(bytes)),JsonR27.writeCursorR24(JsonR27.parseCursorR24(bytes)));
                        Map<String,Object> snapshot=asMap(JsonR27.parse(bytes));
                        if(stage>=2&&stage<=4){
                            Map<String,Object> record=asMap(asMap(snapshot.get(InductionLedgerR24.KEY)).get("trial"));
                            assertNotNull(record);
                            if(stage==2){
                                root=(String)record.get("plan");policy=(String)record.get("candidate");
                                assertNotNull(policy);
                            }
                            assertEquals(root,record.get("plan"));assertEquals(policy,record.get("candidate"));
                        }
                        sink.batch.add("INSERT OR REPLACE INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",
                                OWNER,loop.generation,loop.step,d.datasetHash,loop.rng.state,bytes,777);
                        apply(db,sink.preparedRowsR24(db));
                        assertEquals(bytes,value(db,"SELECT snapshot FROM r27_evolution_cursor"));
                        if(stage==3)assertTrue(StoreR27.recordedPolicies(db,Collections.singleton(policy),d.datasetHash).contains(policy));
                    }
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                String body=value(db,"SELECT detail_json FROM r27_generation WHERE generation=0");
                Map<String,Object> receipt=asMap(asMap(JsonR27.parse(body)).get(InductionLedgerR24.KEY));
                assertEquals(root,receipt.get("plan"));assertEquals(policy,receipt.get("candidate"));
                Map<String,Object> paired=asMap(receipt.get("paired"));
                assertEquals("BORN",paired.get("state"));
                assertEquals("DEVELOPMENT_GAIN",paired.get("decision"));
                String veto="R24_INDUCED:SELECT_DESCRIPTOR_VETO";
                assertEquals(admitted?"RESEARCH_SURVIVOR":veto,receipt.get("result"));
                assertEquals(true,paired.get("retained"));
                assertEquals(admitted,receipt.get("retained"));
                assertEquals(admitted?"CLEARED":"SELECT_DESCRIPTOR_VETO",paired.get(DescriptorChallengeR24.POPULATION));
                assertEquals(admitted?"ACTIVE":"RETIRED",value(db,"SELECT state FROM r27_policy WHERE policy_hash='"+policy+"'"));
                if(!admitted){
                    assertEquals(veto,receipt.get("gateOrRetirement"));
                    assertEquals(veto,value(db,"SELECT state_reason FROM r27_policy WHERE policy_hash='"+policy+"'"));
                }
                List<?> measures=(List<?>)paired.get("ablation");
                Map<String,Object> ref=asMap(measures.get(measures.size()-1));
                assertEquals(DescriptorChallengeR24.ROLE,ref.get("drop"));
                assertNotEquals(policy,ref.get("control"));
                assertEquals(admitted,ref.get("gain"));
                if(!admitted&&!composed){
                    Map<String,Object> difference=asMap(ref.get("paired"));
                    assertEquals(198,((Number)difference.get("commonActions")).intValue());
                    assertEquals(0.0,JsonR27.num(difference.get("hitDifference")),0.0);
                }
                double acted=JsonR27.num(asMap(paired.get("candidate")).get("coverage"));
                assertTrue(acted>=SuccessiveHalvingR27.MIN_ACT&&acted<=SuccessiveHalvingR27.MAX_ACT);
                assertTrue(((List<?>)paired.get("ablation")).size()>=2);
                if(composed){
                    Map<String,Object> fit=asMap(receipt.get("fit"));
                    assertEquals("TWO_SUBTREES",fit.get("model"));
                    List<?> measured=measures.subList(0,measures.size()-1),registered=(List<?>)fit.get("leaveOneOut");
                    assertEquals(7,measures.size());
                    assertEquals(6,measured.size());assertEquals(6,registered.size());
                    Set<Object> names=new HashSet<>();
                    for(int i=0;i<6;i++){
                        var arm=asMap(measured.get(i));
                        assertEquals(asMap(registered.get(i)).get("removed"),arm.get("drop"));
                        assertTrue(names.add(arm.get("drop")));
                        assertEquals(true,arm.get("gain"));
                        assertNotEquals(policy,arm.get("control"));
                    }
                    assertTrue(names.contains("DROP_LEFT")&&names.contains("DROP_RIGHT"));
                    assertEquals(false,fit.get("formal"));
                }
                assertEquals("0",value(db,"SELECT verified FROM r27_generation"));
                String saved=value(db,"SELECT spec_json FROM r27_policy WHERE policy_hash='"+policy+"'");
                assertEquals(policy,PolicySpecR27.parse(saved).policyHash());
                assertEquals(policy,new FormulaCatalogR24(db).program(PolicySpecR27.parse(saved)));
                DiscoveryDutyR24 duty=DiscoveryDutyR24.oldest(db,1,0);
                if(admitted){
                    assertNotNull(duty);
                    assertEquals(policy,duty.base);assertEquals(receipt.get("feedback"),duty.origin);
                    assertEquals("AWAIT_OBSERVER_ROSTER",duty.state);
                }else assertNull(duty);
                assertEquals(new FormulaMechanismR24(PolicySpecR27.parse(saved)).strategy,
                        value(db,"SELECT strategy FROM r24_formula_catalog WHERE policy='"+policy+"'"));
                assertEquals("64",value(db,"SELECT length(actions) FROM r24_formula_catalog WHERE policy='"+policy+"'"));
                assertEquals("0",value(db,"SELECT count(*) FROM r27_live_shadow"));
                System.out.println("R24_INDUCTION_STORED TEST_ONLY "+policy+" "+receipt.get("feedback")
                        +" "+receipt.get("result")+" "+receipt.get("relation")
                        +" reason="+receipt.get("gateOrRetirement")+" coverage="+asMap(paired.get("candidate")).get("coverage")
                        +" state="+value(db,"SELECT state FROM r27_policy WHERE policy_hash='"+policy+"'"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    private static String digest(Object x){return StatsR27.sha256(JsonR27.write(x));}

    // Exercise actual SQLite persistence across process-style cold reads.
    // Rewrite the nested receipt, digest and channel binding in each case.
    // An intact cursor must still finish through the original owner below.
    private static void reopenAlteredSelection(File file,EvolutionLoopR27.Config cfg,FeatureCacheR27 cache){
        String sql="SELECT snapshot FROM r27_evolution_cursor";
        String original;
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            original=value(db,sql);
        }
        for(int change=0;change<4;change++){
            Map<String,Object> cursor=asMap(JsonR27.parse(original));
            Map<String,Object> main=asMap(cursor.get(InductionLedgerR24.KEY));
            Map<String,Object> trial=asMap(main.get("trial"));
            Map<String,Object> obs=asMap(trial.get("paired"));
            assertEquals(true,obs.get("retained"));
            List<?> arms=(List<?>)obs.get("ablation");
            var reference=asMap(arms.get(arms.size()-1));
            assertEquals(DescriptorChallengeR24.ROLE,reference.get("drop"));
            if(change==0)Collections.swap(arms,0,1);
            if(change==1)asMap(obs.get("candidate")).put("actionHash",digest("other selection"));
            if(change==2)asMap(reference.get("trace")).put("actionHash",digest("other reference"));
            if(change==3)asMap(reference.get("paired")).put("digest",digest("other interval"));
            trial.put("receipt",digest(Arrays.asList(trial.get("plan"),obs)));
            main.remove("digest");main.put("digest",digest(main));
            Map<String,Object> extra=asMap(cursor.get(DiscoveryCohortR24.KEY));
            extra.remove("binding");extra.put("binding",digest(Arrays.asList(main,extra)));
            String broken=JsonR27.write(cursor);
            assertNotEquals(original,broken);
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("UPDATE r27_evolution_cursor SET snapshot=?",new Object[]{broken});
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                String loaded=value(db,sql);
                assertEquals(broken,loaded);
                StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(OWNER,"");
                boolean[] opened={false};
                IllegalStateException bad=assertThrows(IllegalStateException.class,()->{
                    try(EvolutionLoopR27 loop=EvolutionLoopR27.restore(loaded,cfg,cache,sink,()->777L)){
                        opened[0]=true;
                        loop.step();
                    }
                });
                assertEquals("R24_INDUCTION_SELECT_EVIDENCE",bad.getMessage());
                assertEquals(change!=0,opened[0]);
                assertEquals(broken,value(db,sql));
                assertEquals("0",value(db,"SELECT count(*) FROM r27_generation"));
                db.execSQL("UPDATE r27_evolution_cursor SET snapshot=?",new Object[]{original});
            }
        }
    }

    @Test public void robustDiscoveryReadsBackEachTemperatureWindowAndRestoresOriginalPolicy()throws Exception{
        ReplayDatasetR27 base=fixture();
        int[][] x=new int[base.size()][10];
        for(int t=0;t<x.length;t++)for(int j=0;j<10;j++)x[t][(j+7)%10]=base.draws[t][j];
        ReplayDatasetR27 d=base.withDraws(x);
        File local=file();
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.births=80;cfg.minPerFamily=0;cfg.expertShare=0;cfg.nullControl=false;
        String control=null,chosen=null;
        try(FeatureCacheR27 cache=new FeatureCacheR27(d)){
            for(int stage=1;stage<=3;stage++){
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(local,null)){
                    if(stage==1)schema(db);
                    StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(OWNER,d.issues[d.size()-1]);
                    String previous=stage==1?null:value(db,"SELECT snapshot FROM r27_evolution_cursor");
                    try(EvolutionLoopR27 loop=stage==1?new EvolutionLoopR27(cfg,cache,sink,()->777L)
                            :EvolutionLoopR27.restore(previous,cfg,cache,sink,()->777L)){
                        assertEquals(stage,loop.step);
                        if(stage==2)loop.stageObserverLearningR24(db);
                        if(stage==3){
                            apply(db,FormulaCatalogR24.prepareImport(db).batch);
                            loop.revalidateResearchAdmissions(db);
                            loop.bindCatalogR24(db,sink.batch);
                        }
                        loop.step();
                        if(stage==2)loop.stageResearchHypotheses(sink.batch,777L);
                        sink.batch.add("INSERT OR REPLACE INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",
                                OWNER,loop.generation,loop.step,d.datasetHash,loop.rng.state,loop.snapshot(),777);
                        apply(db,sink.preparedRowsR24(db));
                        if(stage==1)continue;
                        String persisted=value(db,"SELECT snapshot FROM r27_evolution_cursor");
                        Map<String,Object> snapshot=asMap(JsonR27.parse(persisted));
                        Map<String,Object> extra=asMap(snapshot.get(DiscoveryCohortR24.KEY));
                        Map<String,Object> trial=asMap(asMap(extra.get("offset7")).get("trial"));
                        Map<String,Object> fit=asMap(trial.get("fit"));
                        assertEquals("SEND_TO_BIRTH_GATE",fit.get("result"));
                        FitRegimesR24.verify(fit);
                        String panels=JsonR27.write(fit.get("fitStability"));
                        assertEquals(8,((Number)trial.get("axis")).intValue());
                        assertEquals(fit.get("policy"),trial.get("candidate"));
                        if(stage==2){
                            control=panels;chosen=(String)trial.get("candidate");
                            assertNotNull(chosen);
                            asMap(fit.get("fitStability")).put("penaltyNats",-1);
                            assertThrows(IllegalStateException.class,()->DiscoveryCohortR24.restore(snapshot));
                            assertEquals(persisted,value(db,"SELECT snapshot FROM r27_evolution_cursor"));
                        }else{
                            assertEquals(control,panels);
                            assertEquals(chosen,trial.get("candidate"));
                            assertTrue(StoreR27.recordedPolicies(db,Collections.singleton(chosen),d.datasetHash).contains(chosen));
                        }
                        assertEquals("0",value(db,"SELECT count(*) FROM r27_live_shadow"));
                    }
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(local);}
    }
}
