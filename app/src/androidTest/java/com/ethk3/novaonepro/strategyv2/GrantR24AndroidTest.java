package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResearchPoolR27.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;

@RunWith(AndroidJUnit4.class)
public class GrantR24AndroidTest {
    static final String SESSION="controlled-session-A",TASK="r27-evolution",LOW="r27-evidence";
    static ReplayDatasetR27 schema(SQLiteDatabase db)throws Exception{
        return schema(db,false);
    }
    static ReplayDatasetR27 schema(SQLiteDatabase db,boolean planted)throws Exception{
        ReplayDatasetR27 data=PinColdR24AndroidTest.create(db,2100,false,planted);
        FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_session("))db.execSQL(sql);
        db.execSQL("INSERT INTO r26_session VALUES(?,1,'test','RUNNING',1,1)",new Object[]{SESSION});
        GrantR24.install(db);GrantR24.install(db);return data;
    }
    static ResourceBudget publish(SQLiteDatabase db,ReplayDatasetR27 data,boolean matrix,long high,long low)throws Exception{
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            TaskCostsR24 meter=new TaskCostsR24();
            meter.record(TASK,high);meter.record(LOW,low);
            long rev=ResearchInputPinR30R1.revision(db,data.datasetHash),now=System.currentTimeMillis();
            List<Map<String,Object>> costs=meter.snapshot(SESSION);
            ResearchWriteQueueR27.Batch b;
            if(matrix){
                b=new ResearchWriteQueueR27.Batch();
                MatrixTensorR30R1.Tensor t=MatrixEvidenceR30R1.efficiencyR24(c,rev,costs);
                MatrixTensorR30R1.append(b,t,now);
            }else{
                Map<String,Object> f=header("R16",c);
                f.put("actualTaskCpu",costs);budgetRowsR19(f,costs,Collections.emptyList());
                b=product("R16","RESEARCH_BUDGET",c,rev,f,2,now);
            }
            apply(db,b);
            ResourceBudget budget=readResourceBudgetR24(db,SESSION);
            assertNotNull(budget.source);
            assertEquals(matrix?GrantR24.MATRIX:GrantR24.CHART,budget.source.view);
            return budget;
        }
    }
    static ResearchWriteQueueR27.Batch plan(SQLiteDatabase db,ResourceBudget b){
        return GrantR24.prepare(db,SESSION,b,System.currentTimeMillis());
    }
    static void ledger(SQLiteDatabase db,RuntimeCoordinatorR26.Claim claim,ExecutionGrantR24 x){
        db.beginTransaction();
        try{x.record(db,claim);db.setTransactionSuccessful();}
        finally{db.endTransaction();}
    }
    @Test public void repeatedExecutionIsOneAndPressureDoesNotCreateAResearchChange()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                ReplayDatasetR27 data=schema(db);ResourceBudget b=publish(db,data,false,200000000,2000000);
                apply(db,plan(db,b));
                GrantR24 g=GrantR24.admitted(db,b,SESSION,TASK),low=GrantR24.admitted(db,b,SESSION,LOW);
                RuntimeCoordinatorR26.Claim claim=new RuntimeCoordinatorR26.Claim(TASK,SESSION,9,0);
                for(int i=1;i<=3;i++){
                    ExecutionGrantR24 x=new ExecutionGrantR24(g,9,i,false,2,"NORMAL",false);
                    x.finish(67000000L+i,Outcome.progress(1,i),null,100L+i);
                    ledger(db,claim,x);if(i==3)ledger(db,claim,x);
                }
                assertEquals("3",count(db,GrantR24.EXEC));
                ExecutionGrantR24 wrong=new ExecutionGrantR24(g,9,3,false,2,"NORMAL",false);
                wrong.finish(19L,Outcome.progress(1,3),null,103);
                try{ledger(db,claim,wrong);fail();}catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("CONFLICT"));}
                assertEquals("3",count(db,GrantR24.EXEC));
                RuntimeCoordinatorR26.Claim other=new RuntimeCoordinatorR26.Claim(LOW,SESSION,10,0);
                ExecutionGrantR24 pressure=new ExecutionGrantR24(low,10,1,true,1,"HOT",false);
                assertEquals(200,low.request);assertEquals(100,pressure.granted);
                pressure.finish(7000L,Outcome.idle("WAITING_INPUT",0,0),null,104);
                ledger(db,other,pressure);
                ExecutionGrantR24 failed=new ExecutionGrantR24(low,10,2,false,2,"NORMAL",false);
                failed.finish(-1,null,new InterruptedException(),105);ledger(db,other,failed);
                assertEquals("1",count(db,"r33_research_applied"));
                assertEquals("2",count(db,"r30r1_research_measure WHERE kind='RESOURCE_QUANTUM_APPLICATION'"));
                assertEquals("1",count(db,GrantR24.EXEC+" WHERE outcome='FAILED' AND cpu_ns IS NULL AND units=0"));
                assertEquals("1",count(db,GrantR24.EXEC+" WHERE units=0 AND pressure=1 AND granted=100"));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals("5",count(db,GrantR24.EXEC));
                assertEquals("3",count(db,GrantR24.EXEC+" WHERE outcome='PROGRESS'"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void realGateReplayAndHalvingKeepTheOriginWithTheChild()throws Exception{
        development(false);development(true);
    }
    static void development(boolean planted)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 data=schema(db,planted);
            for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
            db.execSQL(BehaviorSignatureR30.DDL);FormulaCatalogR24.install(db);DiscoveryDutyR24.install(db);
            ResourceBudget b=publish(db,data,false,200000000,2000000);
            apply(db,plan(db,b));GrantR24 g=GrantR24.admitted(db,b,SESSION,TASK);
            EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();cfg.births=8;cfg.minPerFamily=0;cfg.i00PerGeneration=0;
            cfg.expertShare=0;cfg.crossoverShare=0;cfg.fusionShare=0;
            try(FeatureCacheR27 cache=new FeatureCacheR27(data);
                EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),()->0L)){
                loop.step();loop.generation=8;
                for(int step=2;step<=5;step++){
                    assertEquals(step,loop.step);
                    RuntimeCoordinatorR26.Claim claim=new RuntimeCoordinatorR26.Claim(TASK,SESSION,10+step,0);
                    ExecutionGrantR24 x=new ExecutionGrantR24(g,claim.fence,1,false,2,"NORMAL",false);
                    claim.executionR24=x;
                    try{
                        RuntimeCoordinatorR26.bindBackgroundClaim(claim);
                        StoreR27.EvolutionSink current=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                        loop.setSink(current);
                        if(step==3)loop.revalidateResearchAdmissions(db);
                        loop.step();
                        if(planted&&step==2){
                            loop.addPendingForTest(new PolicySpecR27(PolicyAstR27.op("zscore",PolicyAstR27.leaf("cross",2,1)),1,
                                    PolicySpecR27.Rule.RANDOM,0,.35,1,true,.01,0,
                                    IdeaFamilyR27.meta("I09","CONTROLLED_SIGNAL",8,123,"planted positive only")));
                        }
                        if(step==3)loop.commitResearchAdmissions(current.batch,System.currentTimeMillis());
                        if(step==4)loop.commitActualTrainingR24(current.batch);
                        apply(db,current.preparedRowsR24(db));
                        x.finish(15000000L,Outcome.progress(1,step),null,System.currentTimeMillis());
                        ledger(db,claim,x);
                    }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
                }
            }
            long born=Long.parseLong(count(db,GrantR24.CHILD));
            assertTrue(born>0);
            try(Cursor q=db.rawQuery("SELECT * FROM "+GrantR24.CHILD+" LIMIT 2",null)){
                while(q.moveToNext())System.out.println("R16 ROW mixed="+q.getInt(6)+" born="+q.getLong(7)+" train="+q.getLong(8)+" select="+q.getLong(9)+" at="+q.getLong(10));
            }
            assertEquals(Long.toString(born),count(db,GrantR24.CHILD+" WHERE mixed=0 AND trained>=born AND train_through<select_through"));
            assertEquals("4",count(db,GrantR24.EXEC));
            if(planted)assertNotEquals("0",count(db,"r26_evolution WHERE research_accepted=1"));
            System.out.println("R16 CONTROLLED planted="+planted+" gate enrollment="+born+" training="+count(db,GrantR24.CHILD+" WHERE trained IS NOT NULL")+
                    " admitted="+count(db,"r26_evolution WHERE research_accepted=1"));
        }
    }
    @Test public void rollbackRevocationAndTaskScopedChangesAreDistinctFromExecution()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 data;ResourceBudget b;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                data=schema(db);b=publish(db,data,false,200000000,2000000);
                assertNull(GrantR24.admitted(db,b,SESSION,TASK));
                ResearchWriteQueueR27.Batch cancel=plan(db,b);
                db.beginTransaction();
                try{ResearchWriteQueueR27.execute(db,cancel,"CONTROL_ROLLBACK");}
                finally{db.endTransaction();}
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals("0",count(db,GrantR24.TABLE));assertEquals("0",count(db,"r33_research_applied"));
                apply(db,plan(db,b));
                assertEquals("2",count(db,GrantR24.TABLE));assertEquals("1",count(db,"r33_research_applied"));
                assertEquals(100,GrantR24.admitted(db,b,SESSION,TASK).request);
                assertNull(GrantR24.admitted(db,b,SESSION,LOW).action);
                assertNull(GrantR24.admitted(db,b,"stale",TASK));
                assertTrue(plan(db,b).ops.isEmpty());
                db.execSQL("UPDATE r26_session SET user_enabled=0");
                assertNull(GrantR24.admitted(db,b,SESSION,TASK));
                db.execSQL("UPDATE r26_session SET user_enabled=1");
                db.beginTransaction();
                try{
                    db.execSQL("INSERT INTO r30r1_research_measure VALUES(?,'REVOKED','INPUT_INVALIDATION','x','x',1,2,0,null,null,null,'{}')",
                            new Object[]{b.run});
                    assertNull(GrantR24.admitted(db,b,SESSION,TASK));
                    assertNull(readResourceBudgetR24(db,SESSION).run);
                }finally{db.endTransaction();}
                assertEquals("0",count(db,GrantR24.EXEC));
                ResourceBudget c=publish(db,data,true,1000000,220000000);
                apply(db,plan(db,c));
                assertNull(GrantR24.admitted(db,b,SESSION,TASK));
                assertEquals("2",count(db,"r33_research_applied WHERE view_id='MATRIX:RESOURCE_EFFICIENCY'"));
                assertEquals("1",count(db,"r33_research_applied WHERE view_id='R16'"));
                assertEquals(200,GrantR24.admitted(db,c,SESSION,TASK).request);
                assertEquals(100,GrantR24.admitted(db,c,SESSION,LOW).request);
                Map<String,Object> report=ReportResearchConsumptionR343.read(db,false);
                assertEquals(report.toString(),"READ_OK",report.get("status"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
