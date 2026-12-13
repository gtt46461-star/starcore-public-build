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
import static com.ethk3.novaonepro.strategyv2.MoleculeR24AndroidTest.record;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;
import static com.ethk3.novaonepro.strategyv2.MechanismStudyR24.KEY;

@RunWith(AndroidJUnit4.class)
public class MechanismR24AndroidTest {
    static PolicySpecR27 policy(Node ast,int position,String name,double threshold){
        return new PolicySpecR27(ast,position,threshold==0?PolicySpecR27.Rule.ALWAYS:PolicySpecR27.Rule.MARGIN,
                threshold,1,threshold==.5?.05:1,false,0,0,IdeaFamilyR27.meta(name,"CONTROL",1,1,"original"));
    }
    static final PolicySpecR27 a=policy(leaf("trans1"),1,"I03",0);
    static final PolicySpecR27 b=policy(leaf("knn",3,20),1,"I03",0);
    static final List<PolicySpecR27> pair=Arrays.asList(a,b);
    static ReplayDatasetR27 seed(SQLiteDatabase db)throws Exception{
        ReplayDatasetR27 d=GrantR24AndroidTest.schema(db,false,3200);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL(BehaviorSignatureR30.DDL);FormulaCatalogR24.install(db);DiscoveryDutyR24.install(db);
        StudyOutcomeR24.install(db);
        for(PolicySpecR27 p:pair)record(db,d,p);
        return d;
    }
    static Map<String,Object> publish(SQLiteDatabase db,EvalContextR27 ctx,String view)throws Exception{
        long rev=ResearchInputPinR30R1.revision(db,ctx.data.datasetHash);
        Map<String,Object> f=compute(view,ctx,pair,rev);
        apply(db,product(view,view.equals("R08")?"BEHAVIOR_DIVERSITY":"FUSION_COMPLEMENTARITY",
                ctx,rev,f,12,System.currentTimeMillis()));
        return f;
    }
    static ResearchContextR30R1 read(SQLiteDatabase db,EvalContextR27 ctx){
        return ResearchContextR30R1.readForCandidates(db,ctx,null,pair,System.currentTimeMillis());
    }
    static int n(Map<?,?> m,String k){return ((Number)m.get(k)).intValue();}
    static Map<?,?> item(Map<String,Object> frame,int i){return (Map<?,?>)points(frame).get(i);}
    @Test public void aliasesSameTargetSelectorsAbstentionAndLateLabelsDoNotCreateAnIdea()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=seed(db);
            List<PolicySpecR27> ps=Arrays.asList(a,policy(a.ast,1,"I09",0),policy(a.ast,1,"I09",.1),
                    policy(a.ast,2,"I03",0),b,policy(a.ast,1,"I09",.5),policy(b.ast,2,"I09",.5),
                    policy(leaf("cross",3,1),1,"I07",0));
            Map<String,Object> probe;int end;
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                end=ctx.split.trainTo;probe=compute("R08",ctx,ps,1);
                List<String> reasons=new ArrayList<>();
                for(int i=0;i<ps.size();i++)reasons.add(String.valueOf(item(probe,i).get("statusR24")));
                System.out.println("R08 TRAIN groups="+probe.get("distinctSupportedMechanisms")+" "+reasons);
                assertEquals(3,n(probe,"distinctSupportedMechanisms"));
                assertEquals("DISTINCT",reasons.get(0));assertEquals("SAME_STRATEGY",reasons.get(1));
                assertNotEquals("DISTINCT",reasons.get(2));assertEquals("DISTINCT",reasons.get(3));
                assertEquals("DISTINCT",reasons.get(4));assertEquals("ALL_PASS",reasons.get(5));
                assertEquals("ALL_PASS",reasons.get(6));assertEquals("CONTROL_OR_DESCRIPTOR",reasons.get(7));
                for(Object e:(List<?>)probe.get("edges"))assertEquals(1,n((Map<?,?>)e,"position"));
                assertEquals(500,n(item(probe,0),"n"));assertEquals(d.ordinals[end-1],probe.get("throughOrdinal"));
            }
            for(int t=end;t<d.size();t++){int u=d.draws[t][0];d.draws[t][0]=d.draws[t][1];d.draws[t][1]=u;}
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                assertEquals(JsonR27.write(probe),JsonR27.write(compute("R08",ctx,ps,1)));
            }
        }
    }

    static EvolutionLoopR27.Config config(){
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.births=24;cfg.minPerFamily=1;cfg.i00PerGeneration=0;cfg.expertShare=0;cfg.fusionShare=0;cfg.crossoverShare=0;
        return cfg;
    }
    static Map<?,?> ledger(String s){
        return (Map<?,?>)((Map<?,?>)((Map<?,?>)JsonR27.parse(s)).get("genStats")).get(KEY);
    }
    static void cursor(ResearchWriteQueueR27.Batch batch,EvolutionLoopR27 loop,String state){
        batch.add("INSERT OR REPLACE INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",RuntimeR27.LOOP,
                loop.generation,loop.step,loop.context().data.datasetHash,0,state,System.currentTimeMillis());
    }
    @Test public void priorComplementaryRunsActuallyAllocateProduceAndTrainAfterReopen()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();ReplayDatasetR27 d;String restart;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                d=seed(db);
                try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvolutionLoopR27 loop=new EvolutionLoopR27(config(),
                        cache,new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
                    loop.generation=5;loop.step();assertEquals(2,loop.step);
                    EvalContextR27 ctx=loop.context();
                    Map<String,Object> probe=publish(db,ctx,"R08");
                    assertTrue(read(db,ctx).mechanismsR24.eligible.isEmpty());
                    Map<String,Object> dev=publish(db,ctx,"R12");Map<?,?> p=item(dev,0);
                    System.out.println("R12 SELECT common="+p.get("bothAct")+" rescue="+p.get("rescuedByLeft")+
                            "/"+p.get("rescuedByRight")+" residual="+p.get("residualCorrelation")+
                            " grouping="+probe.get("distinctSupportedMechanisms"));
                    assertEquals(n(p,"calendarIssues"),n(p,"bothAct")+n(p,"leftOnlyAct")+n(p,"rightOnlyAct")+n(p,"bothPass"));
                    assertTrue(n(p,"bothAct")>=200);assertTrue((Boolean)p.get("complementaryResearchOnly"));
                    ResearchContextR30R1 r=read(db,ctx);loop.researchContext=r;
                    assertEquals(r.isolatedSourcesR341().toString(),2,r.mechanismsR24.eligible.size());
                    loop.step();restart=loop.snapshot();Map<?,?> m=ledger(restart);
                    assertNotNull(m);assertEquals(probe.get("runId"),m.get("R08"));assertEquals(dev.get("runId"),m.get("R12"));
                    assertEquals(2,((Map<?,?>)m.get("proposals")).size());
                    assertEquals(2,n((Map<?,?>)m.get("allocated"),"I09")-n((Map<?,?>)m.get("neutral"),"I09"));
                    ResearchWriteQueueR27.Batch tx=new ResearchWriteQueueR27.Batch();
                    loop.stageResearchHypotheses(tx,System.currentTimeMillis());cursor(tx,loop,restart);
                    db.execSQL("UPDATE r27_policy SET spec_json=? WHERE policy_hash=?",new Object[]{a.fullJson(),b.policyHash()});
                    assertTrue(read(db,ctx).mechanismsR24.eligible.isEmpty());
                    try{apply(db,tx);fail();}catch(IllegalArgumentException expected){}
                    assertEquals("0",count(db,"r27_evolution_cursor"));assertEquals("0",count(db,"r33_research_applied"));
                    db.execSQL("UPDATE r27_policy SET spec_json=? WHERE policy_hash=?",new Object[]{b.fullJson(),b.policyHash()});
                    apply(db,tx);assertEquals("1",count(db,"r33_research_applied WHERE view_id='R08'"));
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);FeatureCacheR27 cache=new FeatureCacheR27(d)){
                StoreR27.EvolutionSink gate=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                String stored=LagBirthR24AndroidTest.single(db,"SELECT snapshot FROM r27_evolution_cursor WHERE loop=?",RuntimeR27.LOOP);
                assertEquals(restart,stored);
                try(EvolutionLoopR27 loop=EvolutionLoopR27.restore(stored,config(),cache,gate,System::currentTimeMillis)){
                    assertEquals(3,loop.step);loop.revalidateResearchAdmissions(db);loop.step();
                    loop.commitResearchAdmissions(gate.batch,System.currentTimeMillis());apply(db,gate.preparedRowsR24(db));
                    StoreR27.EvolutionSink replay=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");loop.setSink(replay);
                    loop.step();loop.commitActualTrainingR24(replay.batch,db);
                    Map<?,?> m=ledger(loop.snapshot());int trained=0;
                    for(Object value:((Map<?,?>)m.get("proposals")).values()){
                        Map<?,?> result=(Map<?,?>)value;
                        System.out.println("R08 REOPEN "+JsonR27.write(result));
                        assertNotEquals(result.get("strategyKey"),result.get("childStrategy"));
                        assertEquals(1,n(result,"granted"));
                        if(n(result,"trained")==0)continue;
                        trained++;assertEquals(1,n(result,"born"));
                        assertEquals(n(result,"calendar"),n(result,"actions")+n(result,"passes")+n(result,"gaps")+n(result,"unavailable"));
                        assertEquals("SELECT",result.get("role"));
                    }
                    assertTrue(trained>0);
                    cursor(replay.batch,loop,loop.snapshot());apply(db,replay.preparedRowsR24(db));
                    String recovered=LagBirthR24AndroidTest.single(db,"SELECT snapshot FROM r27_evolution_cursor WHERE loop=?",RuntimeR27.LOOP);
                    assertEquals(JsonR27.write(m),JsonR27.write(ledger(recovered)));
                    String run=m.get("R08").toString(),note=MechanismReplayR24.describe(db,run);
                    assertTrue(note,note.contains("名额 1 → 3")&&note.contains("开发命中/出手"));
                    db.execSQL("UPDATE r24_mechanism_replay SET detail='{}'");
                    assertTrue(MechanismReplayR24.describe(db,run).contains("失效"));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
