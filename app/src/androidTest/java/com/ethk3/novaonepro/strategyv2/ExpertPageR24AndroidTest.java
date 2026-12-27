package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;

@RunWith(AndroidJUnit4.class)
public class ExpertPageR24AndroidTest {
    private static final String OWNER="CONTROLLED_EXPERT";
    private static final int GENERATION=7;
    private static void tables(SQLiteDatabase db){
        FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL(BehaviorSignatureR30.DDL);FormulaCatalogR24.install(db);DiscoveryDutyR24.install(db);
        ExpertTraceR24.install(db);
    }
    private static PolicySpecR27 policy(Node n,String expert,PolicySpecR27 parent){
        PolicySpecR27.Meta meta=parent==null?IdeaFamilyR27.meta("I09","CONTROL",1,1,"neutral"):
                IdeaFamilyR27.meta("EXPERT:"+expert,"EXPERT_PROPOSAL",GENERATION,1,"controlled",parent.policyHash());
        return new PolicySpecR27(n,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,meta);
    }
    private static String offer(StoreR27.EvolutionSink sink,String data,String expert,PolicySpecR27 child,int draw){
        ExpertProposalsR27.Proposal p=new ExpertProposalsR27.Proposal(expert,"residual","conditional transfer",
                "replace predictor","transport","loss fails to decrease",child);
        String ticket=ExpertTraceR24.issue(p,data,GENERATION,draw,0,null);
        sink.expert(p,GENERATION);return ticket;
    }
    private static void policy(SQLiteDatabase db,PolicySpecR27 spec,String dataset,int generation){
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                new Object[]{spec.policyHash(),spec.fullJson(),spec.meta.idea,generation,"",dataset,"ACTIVE","CONTROL",1,1});
    }
    private static Map<String,Object> publish(SQLiteDatabase db,EvalContextR27 ctx)throws Exception{
        long now=System.currentTimeMillis(),rev=ResearchInputPinR30R1.revision(db,ctx.data.datasetHash);
        Map<String,Object> frame=stored("R09",ctx,db,null);
        ResearchWriteQueueR27.Batch batch=product("R09","EXPERT_EXECUTABLE_CREDIT",ctx,rev,frame,14,now);
        ExpertPageR24.advance(batch,frame,now);
        apply(db,batch);return frame;
    }
    private static void join(StoreR27.EvolutionSink sink,PolicySpecR27 child,PolicySpecR27 parent){
        sink.lineage(child.policyHash(),parent.policyHash(),"PARENT",child.meta.operator,GENERATION);
    }
    static void landing(SQLiteDatabase db,ReplayDatasetR27 data,PolicySpecR27 champion,String source)throws Exception{
        String loopId=RuntimeR27.LOOP;
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.births=16;cfg.minPerFamily=0;cfg.i00PerGeneration=0;cfg.expertShare=1;cfg.fusionShare=cfg.crossoverShare=0;
        String saved;
        StoreR27.EvolutionSink stage=new StoreR27.EvolutionSink(loopId,"");
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,stage,()->0L)){
            loop.sourceCommit=com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26;
            loop.step();loop.generation=8;loop.champion=champion;
            loop.researchContext=ResearchContextR30R1.read(db,loop.context());
            loop.step();
            loop.stageResearchHypotheses(stage.batch,System.currentTimeMillis());
            saved=loop.snapshot();
            assertTrue(saved.contains(ExpertTraceR24.FIELD));assertTrue(saved.contains("selectedExpertsR344"));
            stage.batch.add("INSERT INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",loopId,8,3,data.datasetHash,0,saved,42);
            apply(db,stage.batch);
        }
        int all=0,programs=0;
        Set<String> tickets=new LinkedHashSet<>();
        try(Cursor q=db.rawQuery("SELECT proposal_json,policy_hash FROM r27_expert_proposal WHERE generation=8",null)){
            while(q.moveToNext()){
                ++all;
                Map<String,Object> m=PruneLinkR24.decode(q.getString(0)),inputs=PruneLinkR24.map(m.get("sourceInputs"));
                assertEquals(source,inputs.get("sourceRunR09"));
                if(!q.isNull(1)){
                    programs++;
                    assertTrue(tickets.add(StatsR27.sha256(q.getString(0))));
                    assertEquals(q.getString(1),PolicySpecR27.parse((String)inputs.get("program")).policyHash());
                }
            }
        }
        assertEquals(16,all);assertTrue(programs>0);
        assertEquals("1",AtomLedgerR24AndroidTest.count(db,"r33_research_applied WHERE view_id='R09' AND action_kind='BUDGET_APPLIED'"));
        StoreR27.EvolutionSink gate=new StoreR27.EvolutionSink(loopId,"");
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);
            EvolutionLoopR27 resumed=EvolutionLoopR27.restore(saved,cfg,cache,gate,()->0L)){
            resumed.revalidateResearchAdmissions(db);resumed.step();
            resumed.commitResearchAdmissions(gate.batch,System.currentTimeMillis());
            apply(db,gate.preparedRowsR24(db));
        }
        int born=0;
        try(Cursor q=db.rawQuery("SELECT g.ticket,g.outcome,p.spec_json,g.child FROM r24_expert_gate g "+
                "LEFT JOIN r27_policy p ON p.policy_hash=g.child AND p.birth_generation=g.generation WHERE g.generation=8",null)){
            while(q.moveToNext()){
                assertTrue(tickets.remove(q.getString(0)));
                if("BORN".equals(q.getString(1))){
                    born++;assertEquals(q.getString(3),PolicySpecR27.parse(q.getString(2)).policyHash());
                }
            }
        }
        System.out.println("R09 ACTUAL EXPERT GATE control selected="+all+" executable="+programs+" born="+born);
        assertTrue(tickets.isEmpty());assertTrue(born>0);
    }
    public static void displayFixture(SQLiteDatabase db)throws Exception{inputsR35(db);}
    static ReplayDatasetR27 inputsR35(SQLiteDatabase db)throws Exception{
        return inputsR35(db,true);
    }
    static ReplayDatasetR27 inputsR35(SQLiteDatabase db,boolean publishNow)throws Exception{
        ReplayDatasetR27 d=PinColdR24AndroidTest.create(db,3200,false,true);tables(db);
        PolicySpecR27 p=policy(op("zscore",leaf("freq",7,32)),null,null);
        policy(db,p,d.datasetHash,1);
        StoreR27.EvolutionSink stage=new StoreR27.EvolutionSink(OWNER,"");
        for(int i=0;i<2;i++){
            Node x=op("zscore",leaf("cross",2,1));
            String expert=i==0?"E03":"E04";
            PolicySpecR27 child=policy(i==0?x:op("neg",x),expert,p);
            policy(db,child,d.datasetHash,GENERATION);
            String ticket=offer(stage,d.datasetHash,expert,child,i);
            ExpertTraceR24.gate(stage.batch,ticket,d.datasetHash,GENERATION,child.policyHash(),"BORN","controlled",System.currentTimeMillis());
            join(stage,child,p);
        }
        apply(db,stage.batch);
        if(!publishNow)return d;
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            assertEquals(2,points(publish(db,ctx)).size());
        }
        return d;
    }
    @Test public void lateLineageAndSignedPairsBehindAuditOnlyRowsAreNotSkipped()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        PolicySpecR27 a=policy(op("zscore",leaf("freq",7,32)),null,null);
        PolicySpecR27 better=policy(op("zscore",leaf("cross",2,1)),"E03",a);
        PolicySpecR27 worse=policy(op("neg",op("zscore",leaf("cross",2,1))),"E04",a);
        PolicySpecR27 denied=policy(op("zscore",leaf("cross",3,1)),"E05",a);
        ReplayDatasetR27 data;String ticket;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                data=PinColdR24AndroidTest.create(db,3200,false,true);tables(db);
                policy(db,a,data.datasetHash,1);policy(db,better,data.datasetHash,GENERATION);policy(db,worse,data.datasetHash,GENERATION);
                StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(OWNER,"");
                for(int i=0;i<20;i++)offer(sink,data.datasetHash,"E02",null,i);
                for(PolicySpecR27 child:Arrays.asList(better,worse,denied)){
                    String e=child==better?"E03":child==worse?"E04":"E05";
                    String t=offer(sink,data.datasetHash,e,child,Integer.parseInt(e.substring(1))+18);
                    ExpertTraceR24.gate(sink.batch,t,data.datasetHash,GENERATION,child.policyHash(),
                            child==denied?"DUPLICATE_BEHAVIOR":"BORN","test",System.currentTimeMillis());
                }
                apply(db,sink.batch);
                try(FeatureCacheR27 cache=new FeatureCacheR27(data);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
                    Map<String,Object> first=publish(db,ctx);
                    assertEquals(23L,first.get("recordedExpertProposals"));assertEquals(16,first.get("proposalsOnPage"));
                    assertTrue(points(first).isEmpty());assertEquals(true,first.get("moreProposals"));
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);FeatureCacheR27 cache=new FeatureCacheR27(data);
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
                Map<String,Object> second=publish(db,ctx);
                assertEquals(7,second.get("proposalsOnPage"));assertTrue(points(second).isEmpty());
                assertEquals(false,second.get("moreProposals"));
                String before=sourceWatermarkR335(db,"R09");
                OriginalResearchR24.Reader reader=new OriginalResearchR24.Reader(db,"R09","",4);
                Map<String,Object> page=reader.read(0);
                assertEquals(23L,page.get("totalRows"));
                List<?> records=(List<?>)page.get("sourceRecords");
                assertEquals("NOT_BORN",((Map<?,?>)records.get(0)).get("audit"));
                assertEquals("WAITING_LINEAGE",((Map<?,?>)records.get(1)).get("audit"));
                ticket=(String)((Map<?,?>)records.get(2)).get("ticket");
                assertEquals(3L,reader.read(5).get("pageRows"));
                assertEquals(20L,new OriginalResearchR24.Reader(db,"R09","E02",3).read(0).get("totalRows"));
                StoreR27.EvolutionSink lineage=new StoreR27.EvolutionSink(OWNER,"");
                join(lineage,better,a);join(lineage,worse,a);apply(db,lineage.batch);
                assertNotEquals(before,sourceWatermarkR335(db,"R09"));
                try{reader.read(1);fail();}catch(OriginalResearchR24.Changed expected){}
                assertEquals(16,publish(db,ctx).get("proposalsOnPage"));
                Map<String,Object> measured=publish(db,ctx);
                assertEquals(2,points(measured).size());
                assertTrue(JsonR27.num(((Map<?,?>)points(measured).get(0)).get("lower"))>0);
                assertTrue(JsonR27.num(((Map<?,?>)points(measured).get(1)).get("upper"))<0);
                ExpertPageR24.validate(db,ctx,measured);
                ResearchContextR30R1 research=ResearchContextR30R1.read(db,ctx);
                StatsR27.SplitMix rng=new StatsR27.SplitMix(64);
                Map<String,Integer> choices=new TreeMap<>();
                for(int i=0;i<4096;i++)choices.merge(research.expertR335(rng),1,Integer::sum);
                Map<String,Double> w=research.expertWeightsR335();
                assertEquals(research.isolatedSourcesR341().toString(),16,w.size());
                assertTrue(w.get("E03")>1d/16&&w.get("E04")<1d/16);
                assertTrue(choices.get("E03")>choices.get("E04"));
                assertEquals(measured.get("runId"),research.expertSourceR24());
                before=sourceWatermarkR335(db,"R09");
                db.execSQL("INSERT INTO r27_replay_score VALUES(?,?,'H_SELECT',400,226,168,0.1,null,null,null,8,0.2,0.1,0,22)",
                        new Object[]{better.policyHash(),data.datasetHash});
                assertNotEquals(before,sourceWatermarkR335(db,"R09"));
                Map<String,Object> rows=new OriginalResearchR24.Reader(db,"R09",better.policyHash(),2).read(0);
                Map<?,?> row=(Map<?,?>)((List<?>)rows.get("sourceRecords")).get(0);
                assertEquals(ticket,row.get("ticket"));assertEquals("DEVELOPMENT_SCORE_RECORDED",row.get("training"));
                assertEquals(a.fullJson(),row.get("actualParent"));assertEquals(better.fullJson(),row.get("actualChild"));
                for(String attack:new String[]{
                        "UPDATE r24_expert_gate SET outcome='REJECTED' WHERE ticket='"+ticket+"'",
                        "UPDATE r27_lineage SET generation=generation+1",
                        "UPDATE r27_policy SET spec_json='{}' WHERE policy_hash='"+a.policyHash()+"'",
                        "UPDATE r27_expert_proposal SET proposal_json=proposal_json||' ' WHERE expert='E03'"}){
                    db.beginTransaction();
                    try{
                        db.execSQL(attack);
                        ResearchContextR30R1 bad=ResearchContextR30R1.read(db,ctx);bad.expertR335(rng);
                        assertTrue(attack,bad.expertWeightsR335().isEmpty());
                    }finally{db.endTransaction();}
                }
                landing(db,data,a,research.expertSourceR24());
                System.out.println("R09 CONTROLLED proposals=23 parentPairs=2 attempts=4096 E03="+choices.get("E03")+" E04="+choices.get("E04"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    @Test public void jointExpertsSurviveGenerationResumeAndAreScoredOnAllPhysicalRows()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        String loopId=RuntimeR27.LOOP;
        var cfg=new EvolutionLoopR27.Config();
        cfg.births=8;cfg.minPerFamily=0;cfg.i00PerGeneration=0;cfg.expertShare=1;
        cfg.fusionShare=cfg.crossoverShare=0;
        ReplayDatasetR27 d;String saved;
        PolicySpecR27 a=BoardProgramR24.policy(leaf(BoardProgramR24.TRANSPORT,0,0),
                IdeaFamilyR27.meta("I04","GENERATE",1,99,"whole field"));
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                d=PinColdR24AndroidTest.create(db,2210,false,true);
                tables(db);policy(db,a,d.datasetHash,1);
                var sink=new StoreR27.EvolutionSink(loopId,"");
                try(var cache=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
                    loop.sourceCommit=com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26;
                    loop.step();loop.generation=GENERATION;loop.champion=a;
                    loop.step();loop.stageResearchHypotheses(sink.batch,System.currentTimeMillis());
                    saved=loop.snapshot();
                    assertTrue(saved.contains(ExpertTraceR24.FIELD));
                    sink.batch.add("INSERT INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",
                            loopId,GENERATION,3,d.datasetHash,0,saved,42);
                    apply(db,sink.batch);
                }
                assertEquals("8",AtomLedgerR24AndroidTest.count(db,"r27_expert_proposal"));
                assertEquals("0",AtomLedgerR24AndroidTest.count(db,"r24_expert_gate"));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);
                var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                var stage=new StoreR27.EvolutionSink(loopId,"");
                try(var loop=EvolutionLoopR27.restore(saved,cfg,cache,stage,()->0L)){
                    loop.revalidateResearchAdmissions(db);loop.step();
                    loop.commitResearchAdmissions(stage.batch,System.currentTimeMillis());
                    apply(db,stage.preparedRowsR24(db));
                }
                var view=publish(db,ctx);
                int total=Integer.parseInt(AtomLedgerR24AndroidTest.count(db,"r24_expert_gate"));
                int born=Integer.parseInt(AtomLedgerR24AndroidTest.count(db,"r24_expert_gate WHERE outcome='BORN'"));
                System.out.println("R09 WHOLE CONTROL gates="+total+" born="+born+" pairs="+points(view).size());
                assertTrue(total>0&&born>0);
                assertFalse(points(view).isEmpty());
                for(Object object:points(view)){
                    var point=(Map<?,?>)object;
                    assertEquals(ExpertFieldGainR24.ABI,point.get("jointLossR24"));
                    assertEquals(a.policyHash(),point.get("parentHash"));
                    assertEquals(0,((Number)point.get("position")).intValue());
                    assertEquals(Boolean.TRUE,point.get("gateVerifiedR24"));
                    assertEquals(20,((List<?>)point.get("siteChoicesR24")).size());
                    var counts=ExpertChoicesR24.read((Map<?,?>)JsonR27.parse(JsonR27.write(point)));
                    assertEquals(100,counts.size());
                    assertTrue(counts.stream().anyMatch(n->n>0));
                    int paired=((Number)point.get("matchedBoards")).intValue();
                    int scored=((Number)point.get("n")).intValue();
                    assertTrue(paired>0&&paired<=ctx.split.selectSize());
                    assertTrue(scored<=paired&&scored%64==0);
                }
                ExpertPageR24.validate(db,ctx,view);
                String child=(String)((Map<?,?>)points(view).get(0)).get("childHash");
                var reader=new OriginalResearchR24.Reader(db,"R09",child,4);
                var row=(Map<?,?>)((List<?>)reader.read(0).get("sourceRecords")).get(0);
                assertEquals("ORIGINAL_PAIR",row.get("audit"));assertEquals(ExpertFieldGainR24.ABI,row.get("jointLossR24"));
                for(String sql:new String[]{
                        "UPDATE r24_expert_gate SET proof='changed' WHERE child='"+child+"'",
                        "UPDATE r27_policy SET birth_generation="+GENERATION+" WHERE policy_hash='"+a.policyHash()+"'",
                        "UPDATE r27_lineage SET generation=generation+1"}){
                    db.beginTransaction();
                    try{
                        db.execSQL(sql);
                        assertThrows(IllegalArgumentException.class,()->ExpertPageR24.validate(db,ctx,view));
                    }finally{db.endTransaction();}
                }
                Object field=PruneLinkR24.map(points(view).get(0)).put("sitePairsR24",Collections.nCopies(100,0));
                assertThrows(IllegalArgumentException.class,()->ExpertPageR24.validate(db,ctx,view));
                PruneLinkR24.map(points(view).get(0)).put("sitePairsR24",field);
                PruneLinkR24.map(points(view).get(0)).put("siteDifferences",-1);
                assertThrows(IllegalArgumentException.class,()->ExpertPageR24.validate(db,ctx,view));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    @Test public void coldStartWithoutAnyParentFitsTenPositionsAndReopensItsOriginal()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        String loopId=RuntimeR27.LOOP;
        var cfg=new EvolutionLoopR27.Config();
        cfg.births=8;cfg.minPerFamily=0;cfg.i00PerGeneration=0;cfg.expertShare=1;
        cfg.fusionShare=cfg.crossoverShare=0;
        ReplayDatasetR27 d;String saved;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                d=PinColdR24AndroidTest.create(db,1460,false,true);
                tables(db);
                var sink=new StoreR27.EvolutionSink(loopId,"");
                try(var cache=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
                    loop.sourceCommit=com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26;
                    loop.step();assertEquals(0,loop.generation);assertNull(loop.champion);
                    loop.step();loop.stageResearchHypotheses(sink.batch,System.currentTimeMillis());
                    saved=loop.snapshot();
                    assertTrue(saved.contains(ExpertTraceR24.FIELD));
                    sink.batch.add("INSERT INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",
                            loopId,0,3,d.datasetHash,0,saved,42);
                    apply(db,sink.batch);
                }
                assertEquals("8",AtomLedgerR24AndroidTest.count(db,"r27_expert_proposal"));
                assertEquals("0",AtomLedgerR24AndroidTest.count(db,"r24_expert_gate"));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);
                var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                var stage=new StoreR27.EvolutionSink(loopId,"");
                try(var loop=EvolutionLoopR27.restore(saved,cfg,cache,stage,()->0L)){
                    loop.revalidateResearchAdmissions(db);loop.step();
                    loop.commitResearchAdmissions(stage.batch,System.currentTimeMillis());
                    apply(db,stage.preparedRowsR24(db));
                }
                int born=Integer.parseInt(AtomLedgerR24AndroidTest.count(db,"r24_expert_gate WHERE outcome='BORN'"));
                var page=new LinkedHashMap<String,Object>();
                ExpertPageR24.page(db,page,"",0,16);
                int starts=0;
                for(Object entry:(List<?>)page.get("sourceRecords")){
                    var row=(Map<?,?>)entry;
                    if(!"BORN".equals(row.get("gate")))continue;
                    assertEquals(row.toString(),"VERIFIED_DRAFT_WITHOUT_PAIR",row.get("audit"));
                    assertEquals(0,((Number)row.get("position")).intValue());
                    assertNull(row.get("parentHash"));assertTrue(((List<?>)row.get("parentsR24")).isEmpty());
                    var training=(Map<?,?>)row.get(ExpertSeedR24.KEY);
                    assertEquals("H_TRAIN",training.get("scope"));assertEquals(1023L,training.get("positions"));
                    assertEquals(ctx.split.trainTo,((Number)((List<?>)training.get("cutoffs")).get(4)).intValue());
                    starts++;
                }
                assertEquals(born,starts);assertTrue(starts>0);
                var frame=map();
                frame.put("points",new ArrayList<>());
                new ExpertPageR24(db).evaluate(ctx,frame,new TreeSet<>());
                assertTrue(points(frame).isEmpty());
                System.out.println("R09 FIRST COLD selected=8 executable="+
                        AtomLedgerR24AndroidTest.count(db,"r27_expert_proposal WHERE policy_hash IS NOT NULL")+
                        " born="+born+" allSite="+starts+" gainPairs=0");
                db.execSQL("UPDATE r24_expert_gate SET proof='unverified' WHERE outcome='BORN'");
                var changed=new LinkedHashMap<String,Object>();ExpertPageR24.page(db,changed,"",0,16);
                for(Object entry:(List<?>)changed.get("sourceRecords")){
                    var r=(Map<?,?>)entry;assertNull(r.get(ExpertSeedR24.KEY));
                    assertNotEquals("VERIFIED_DRAFT_WITHOUT_PAIR",r.get("audit"));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
