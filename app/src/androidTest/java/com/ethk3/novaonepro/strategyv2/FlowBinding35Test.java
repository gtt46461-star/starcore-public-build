package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

/** Exercise the original admission function after reopening both stores. */
public final class FlowBinding35Test {
    static EvolutionLoopR27.Config config(){
        var cfg=new EvolutionLoopR27.Config();
        cfg.minPerFamily=0;cfg.births=1;cfg.expertShare=0;cfg.i00PerGeneration=0;
        return cfg;
    }
    static Map<?,?> row(String state){
        List<?> rows=(List<?>)((Map<?,?>)JsonR27.parse(state)).get("pending");
        assertEquals(1,rows.size());return (Map<?,?>)rows.get(0);
    }
    static void publish(SQLiteDatabase db,EvalContextR27 ctx)throws Exception{
        long rev=ResearchInputPinR30R1.revision(db,ctx.data.datasetHash);
        var tensor=MatrixResearchR30R1.build("CROSS_POSITION_FLOW",ctx,null,rev);
        MatrixBinding35Test.publish(db,tensor.scheduledR24(StatsR27.sha256("r35-flow")));
    }
    @SuppressWarnings("unchecked")
    void fixture(int change)throws Exception{
        File f=ResearchDutyR24AndroidTest.file();ReplayDatasetR27 d;
        String state,id,run;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                d=CreationLoad35Test.seed(db,true);
                var sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                try(var cache=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(config(),cache,sink,()->0L)){
                    loop.step();
                    EvalContextR27 ctx=loop.context();
                    publish(db,ctx);
                    var research=MechanismR24AndroidTest.read(db,ctx);
                    var budget=new CreationBudgetR31(7,1<<26,1<<20);
                    var small=new CreationBudgetR31(7,32,16);
                    assertNull(research.directedFlowR35(ctx,loop.generation,8,small));
                    assertEquals(0,small.spentThisGeneration());
                    PolicySpecR27 child=research.directedFlowR35(ctx,loop.generation,8,budget);
                    assertNotNull(research.isolatedSourcesR341().toString(),child);
                    assertTrue(budget.spentThisGeneration()>0);
                    assertEquals(1,ResearchContextR30R1.references(child).size());
                    run=ResearchContextR30R1.references(child).get(0);
                    assertNull(research.withoutSourceRunR31(run).directedFlowR35(ctx,loop.generation,8,budget));
                    var b=new ResearchWriteQueueR27.Batch();
                    id=research.stageBoundR31(b,child,ctx,1<<20,System.currentTimeMillis());
                    apply(db,b);assertNotNull(id);
                    loop.directedResearch=Collections.singletonList(new ResearchStoreR30R1.Ready(id,child));
                    loop.step();state=loop.snapshot();
                    assertEquals(id,row(state).get("researchProposal"));
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                String wire=single(db,"SELECT payload_json FROM r30r1_proposal WHERE proposal_id=?",id);
                Map<String,Object> proposal=(Map<String,Object>)JsonR27.parse(wire);
                var plan=(Map<String,Object>)proposal.get("actionContractR31");
                Map<?,?> arm=(Map<?,?>)((List<?>)plan.get("ablations")).get(0);
                assertEquals("MEASURED_SELECT_ONLY",arm.get("state"));
                assertNotEquals(arm.get("withHash"),arm.get("withoutHash"));
                if(change==1)proposal.put("candidate",MechanismR24AndroidTest.a.fullJson());
                if(change==2)proposal.put("sourceRuns",Arrays.asList(run,run));
                if(change==3)((Map<String,Object>)plan.get("crossSelectionR24")).put("source",0);
                if(change==4)db.execSQL("UPDATE r30r1_research_measure SET payload_json='{}' WHERE run_id=?",new Object[]{run});
                if(change>=1&&change<=3){
                    String raw=JsonR27.write(proposal);
                    db.execSQL("UPDATE r30r1_proposal SET payload_json=?,payload_hash=? WHERE proposal_id=?",
                            new Object[]{raw,StatsR27.sha256(raw),id});
                }
                var sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                try(var cache=new FeatureCacheR27(d);var loop=EvolutionLoopR27.restore(state,config(),cache,sink,()->0L)){
                    loop.revalidateResearchAdmissions(db);
                    Map<?,?> item=row(loop.snapshot());
                    assertEquals("tamper="+change+" reason="+item.get("reason"),
                            change==0?"NEW":"RESEARCH_STALE",item.get("state"));
                    assertEquals(0,CreationLoad35Test.number(db,"SELECT count(*) FROM r30r1_consume"));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void original()throws Exception{fixture(0);}
    @Test public void swapProgram()throws Exception{fixture(1);}
    @Test public void repeatSource()throws Exception{fixture(2);}
    @Test public void substituteEdge()throws Exception{fixture(3);}
    @Test public void replaceOriginal()throws Exception{fixture(4);}
}
