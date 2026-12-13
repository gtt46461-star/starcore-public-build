package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.BuildConfig;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.GrantR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;
import static com.ethk3.novaonepro.strategyv2.ResearchPoolR27.*;

/** Synthetic owner envelopes exercise the SQL joins. The paired study,
 * proposal, gate, training and selection use their actual implementations. */
@RunWith(AndroidJUnit4.class)
public class GrantPairR24AndroidTest {
    static String study(SQLiteDatabase db,ReplayDatasetR27 d,PolicySpecR27 p,EvalContextR27 ctx)throws Exception{
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,1,"",d.datasetHash,"ACTIVE","CONTROL",1,1});
        ResearchContractR30R1 contract=new ResearchContractR30R1(d.datasetHash,p.policyHash(),FrozenConfirmationR30.currentSemantics(),
                BuildConfig.SOURCE_COMMIT_R26,StatsR27.sha256("CONTROLLED_R06_SELECT"),ResearchContractR30R1.Role.SELECT,
                d.ordinals[ctx.split.selectFrom],d.ordinals[ctx.split.selectTo-1],2,ResearchInputPinR30R1.revision(db,d.datasetHash));
        PairedReplayRunnerR30R1 r=new PairedReplayRunnerR30R1(contract,p,"root/1",ctx,1,2,64,
                PairedReplayRunnerR30R1.Protocol.RETRAIN_REMOVED);
        while(!r.complete())r.advance(ctx,79);
        assertTrue(r.gain().estimate().upper95<0);
        apply(db,ResearchStoreR30R1.paired(r,System.currentTimeMillis()));
        return single(db,"SELECT run_id FROM r30r1_proposal WHERE parent_hash=?",p.policyHash());
    }
    static ExecutionGrantR24 slice(GrantR24 g,RuntimeCoordinatorR26.Claim c){
        return c.executionR24=new ExecutionGrantR24(g,c.fence,1,false,2,"NORMAL",false);
    }
    static void identity(SQLiteDatabase db,String run,GrantR24 g){
        String code=BuildConfig.SOURCE_COMMIT_R26;
        String commit=StatsR27.sha256("controlled-commit"),payload=StatsR27.sha256("controlled-batch"),input=StatsR27.sha256("controlled-input");
        RuntimeCoordinatorR26.Claim claim=new RuntimeCoordinatorR26.Claim(LOW,SESSION,12,0);
        ExecutionGrantR24 x=slice(g,claim);
        db.execSQL(SchemaR27.R31_WRITE_DDL[0]);
        for(String ddl:ResearchStoreR30R1.funnelDefinitionsR344())db.execSQL(ddl.replace("CREATE TABLE ","CREATE TABLE IF NOT EXISTS ")
                .replace("CREATE INDEX ","CREATE INDEX IF NOT EXISTS "));
        String body=single(db,"SELECT summary_json FROM r30r1_analysis_run WHERE run_id=?",run);
        String contract=single(db,"SELECT contract_hash FROM r30r1_analysis_run WHERE run_id=?",run);
        db.execSQL("INSERT INTO r344_research_object VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{code,SESSION,"RUN",run,LOW,12,input,commit,payload,StatsR27.sha256(body),contract,System.currentTimeMillis()});
        db.execSQL("INSERT INTO r31_commit_receipt VALUES(?,?,?,?,?,?,?,?,?,?)",
                new Object[]{commit,payload,"ENGINEERING_ONLY",LOW,SESSION,12,input,1,"CONTROLLED",System.currentTimeMillis()});
        GrantProducerR24.product(db,claim,run,commit);
        x.finish(9000000L,Outcome.progress(1,2),null,System.currentTimeMillis());ledger(db,claim,x);
    }
    public static Map<String,Object> seed(SQLiteDatabase db)throws Exception{
        ReplayDatasetR27 d=schema(db,true,3200);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL(BehaviorSignatureR30.DDL);FormulaCatalogR24.install(db);DiscoveryDutyR24.install(db);
        ResourceBudget b=publish(db,d,false,200000000,2000000);
        apply(db,plan(db,b));
        GrantR24 gate=GrantR24.admitted(db,b,SESSION,TASK),producer=GrantR24.admitted(db,b,SESSION,LOW);
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();cfg.births=8;cfg.minPerFamily=0;cfg.i00PerGeneration=0;
        cfg.expertShare=0;cfg.crossoverShare=0;cfg.fusionShare=0;
        String child;
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
            loop.generation=7;loop.step();
            String run=study(db,d,PruneLinkR24AndroidTest.parent(),loop.context());
            identity(db,run,producer);
            loop.directedResearch=ResearchStoreR30R1.ready(db,loop.context(),7,1,new ResearchWriteQueueR27.Batch());
            assertEquals(1,loop.directedResearch.size());child=loop.directedResearch.get(0).child.policyHash();
            for(int step=2;step<=7;step++){
                RuntimeCoordinatorR26.Claim c=new RuntimeCoordinatorR26.Claim(TASK,SESSION,20+step,0);
                ExecutionGrantR24 x=slice(gate,c);
                try{
                    RuntimeCoordinatorR26.bindBackgroundClaim(c);
                    StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");loop.setSink(sink);
                    if(step==3)loop.revalidateResearchAdmissions(db);
                    loop.step();
                    if(step==3)loop.commitResearchAdmissions(sink.batch,System.currentTimeMillis());
                    if(step==4)loop.commitActualTrainingR24(sink.batch);
                    apply(db,sink.preparedRowsR24(db));
                    x.finish(13000000L,Outcome.progress(1,step),null,System.currentTimeMillis());ledger(db,c,x);
                }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
            }
        }
        ResourceBudget next=publish(db,d,true,30000000,80000000);
        apply(db,plan(db,next));
        GrantWindowR24 w=GrantWindowR24.read(db,producer,true),other=GrantWindowR24.read(db,gate,true);
        assertEquals(w.data.toString(),Collections.singleton(child),w.children);
        assertEquals(w.data.toString(),"COMPLETE",w.data.get("status"));assertEquals(1,w.trained);
        assertFalse(other.children.contains(child));assertFalse(other.children.isEmpty());
        assertEquals(other.data.toString(),"COMPLETE",other.data.get("status"));
        assertEquals(2,GrantWindowR24.efficiency(db,SESSION).size());
        System.out.println("R16 paired task grants, single owner: study="+w.children.size()+"/"+w.trained+"/"+w.accepted+
                " evolution="+other.children.size()+"/"+other.trained+"/"+other.accepted+" CONTROLLED_CPU_ONLY");
        return w.data;
    }
    @Test public void producerOwnsOnlyItsOriginalChildAndMissingCommitMakesYieldUnknown()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            Map<String,Object> valid=seed(db);
            db.execSQL("DELETE FROM r31_commit_receipt");
            assertTrue(GrantWindowR24.efficiency(db,SESSION).isEmpty());
            Map<?,?> frame=OriginalResearchR24.page(db,"R16",(String)valid.get("budgetVersion"),0,2);
            Map<?,?> item=(Map<?,?>)((List<?>)frame.get("sourceRecords")).get(0);
            assertEquals(1,item.get("unlinked"));assertEquals(0,item.get("born"));assertNull(item.get("acceptedPerCpuSecond"));
        }
    }
}
