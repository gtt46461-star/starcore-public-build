package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.GrantR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;

public final class NextGrant35Test {
    private static final String LOOP=RuntimeR27.LOOP;
    private static final String CURSOR="SELECT snapshot FROM r27_evolution_cursor WHERE loop='"+LOOP+"'";
    private static final String MEASURE=" FROM r30r1_research_measure WHERE kind='";
    private static String count(SQLiteDatabase db,String kind){return value(db,"SELECT count(*)"+MEASURE+kind+"'");}
    private static Map<?,?> read(SQLiteDatabase db,String kind){
        assertEquals("1",count(db,kind));
        return (Map<?,?>)JsonR27.parse(value(db,"SELECT payload_json"+MEASURE+kind+"'"));
    }
    private static void reportAdmissions(SQLiteDatabase db,int generation){
        var cursor=(Map<?,?>)JsonR27.parse(value(db,CURSOR));
        var pending=(List<?>)cursor.get("pending");
        int pos=0;
        for(Object row:pending){
            var item=(Map<?,?>)row;
            String reason=String.valueOf(item.get("reason"));
            if(item.get("spec") instanceof String){
                String encoded=(String)item.get("spec");
                var policy=PolicySpecR27.parse(encoded);
                assertEquals(encoded,policy.fullJson());
                System.out.println("R35_EXPERT_PROGRAM g="+generation+" pos="+pos+" idea="+policy.meta.idea
                        +" hash="+policy.policyHash()+" graph="+policy.ast);
            }
            System.out.println("R35_EXPERT_ADMISSION g="+generation+" pos="+(pos++)
                    +" producer="+StatsR27.sha256(JsonR27.write(item.get("spec")))
                    +" state="+item.get("state")+" reason="+reason.substring(0,Math.min(196,reason.length())));
        }
    }
    @Test public void realExpertBudgetIsReadByTheNextColdGeneration()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        var cfg=new EvolutionLoopR27.Config();
        cfg.births=8;cfg.minPerFamily=0;cfg.i00PerGeneration=0;cfg.nullControl=false;
        cfg.expertShare=1;cfg.crossoverShare=cfg.fusionShare=cfg.mutationShare=0;
        ReplayDatasetR27 data;GrantR24 grant;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                data=ExpertPageR24AndroidTest.inputsR35(db);
                for(String s:RuntimeSchemaR26.DDL)if(s.startsWith("CREATE TABLE IF NOT EXISTS r26_session("))db.execSQL(s);
                db.execSQL("INSERT INTO r26_session VALUES(?,1,'test','RUNNING',1,1)",new Object[]{SESSION});
                GrantR24.install(db);
                var budget=publish(db,data,false,200000000,2000000);
                apply(db,plan(db,budget),true);
                grant=GrantR24.admitted(db,budget,SESSION,TASK);
            }
            try(var cache=new FeatureCacheR27(data)){
                for(int n=0;n<13;n++){
                    int step=n%9+1,gen=8+n/9;
                    var sink=new StoreR27.EvolutionSink(LOOP,"");
                    var claim=new RuntimeCoordinatorR26.Claim(TASK,SESSION,20+n,0);
                    var x=new ExecutionGrantR24(grant,20+n,1,false,2,"NORMAL",false);
                    claim.executionR24=x;RuntimeCoordinatorR26.bindBackgroundClaim(claim);
                    try(var db=SQLiteDatabase.openOrCreateDatabase(file,null);
                        var loop=n==0?new EvolutionLoopR27(cfg,cache,sink,()->0L):
                                EvolutionLoopR27.restore(value(db,CURSOR),cfg,cache,sink,()->0L)){
                        if(n==0)loop.generation=gen;
                        loop.sourceCommit=BuildConfig.SOURCE_COMMIT_R26;
                        assertEquals(step,loop.step);assertEquals(gen,loop.generation);
                        if(step==2)loop.researchContext=ResearchContextR30R1.read(db,loop.context());
                        if(step==3)loop.revalidateResearchAdmissions(db);
                        loop.step();
                        if(step==2)loop.stageResearchHypotheses(sink.batch,System.currentTimeMillis());
                        if(step==3)loop.commitResearchAdmissions(sink.batch,System.currentTimeMillis());
                        if(step==4)loop.commitActualTrainingR24(sink.batch,db);
                        if(step==5)loop.registerResearchSurvivorsR24(sink.batch);
                        var saved=loop.snapshot();
                        sink.batch.add("INSERT OR REPLACE INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",
                                LOOP,loop.generation,loop.step,data.datasetHash,loop.rng.state,saved,n+1L);
                        var ready=sink.preparedRowsR24(db);
                        if(gen==9&&(step==2||step==4)){
                            String prior=value(db,CURSOR);
                            apply(db,ready,false);
                            assertEquals(prior,value(db,CURSOR));
                            assertEquals("0",count(db,step==2?BudgetUseR35.DRAW:BudgetUseR35.FIT));
                        }
                        apply(db,ready,true);
                        assertEquals(saved,value(db,CURSOR));
                        if(step==3)reportAdmissions(db,gen);
                        x.finish(15000000L,ResearchPoolR27.Outcome.progress(1,n+1),null,System.currentTimeMillis());
                        ledger(db,claim,x);
                        System.out.println("R35_EXPERT_GRANT g="+gen+" phase="+step+" draw="+count(db,BudgetUseR35.DRAW)
                                +" fit="+count(db,BudgetUseR35.FIT));
                    }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var actual=read(db,BudgetUseR35.DRAW);var fit=read(db,BudgetUseR35.FIT);
                assertEquals("1",count(db,"NEXT_GENERATION_ALLOCATION"));
                assertEquals("OUTPUT",actual.get("status"));assertEquals(8L,actual.get("calls"));
                assertNotNull(actual.get("firstOutput"));
                assertEquals(actual.get("key"),fit.get("key"));
                assertEquals(StatsR27.sha256(JsonR27.write(actual)),fit.get("draw"));
                System.out.println("R35_EXPERT_TERMINAL "+JsonR27.write(fit));
                assertTrue(fit.toString(),Arrays.asList("NO_COMMON_WINDOW","PAIRED").contains(fit.get("status")));
                assertTrue(((List<?>)fit.get("results")).stream().anyMatch(x->"APPLIED".equals(((List<?>)x).get(4))));
                assertEquals("ok",value(db,"PRAGMA integrity_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
