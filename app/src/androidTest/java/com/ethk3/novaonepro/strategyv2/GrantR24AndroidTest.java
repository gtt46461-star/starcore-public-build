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
    static final String SESSION="controlled-session-A",TASK="r27-evolution",LOW="r27-study-r1";
    static ReplayDatasetR27 schema(SQLiteDatabase db)throws Exception{
        return schema(db,false);
    }
    static ReplayDatasetR27 schema(SQLiteDatabase db,boolean planted)throws Exception{
        return schema(db,planted,2100);
    }
    static ReplayDatasetR27 schema(SQLiteDatabase db,boolean planted,int n)throws Exception{
        ReplayDatasetR27 data=PinColdR24AndroidTest.create(db,n,false,planted);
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
                GrantWindowR24 audit=GrantWindowR24.read(db,GrantR24.prior(db,SESSION,TASK),true);
                assertEquals(3,audit.rows.size());assertEquals(3,audit.progress);
                assertEquals(1,audit.data.get("changed"));assertEquals(0,audit.failed);
                GrantWindowR24 pressure=GrantWindowR24.read(db,GrantR24.prior(db,SESSION,LOW),true);
                assertEquals(2,pressure.rows.size());assertEquals(1,pressure.missingCpu);
                assertEquals(1,pressure.failed);assertEquals(1,pressure.protectedSlices);assertEquals(0,pressure.data.get("changed"));
                assertNull(pressure.yield);assertEquals(0,pressure.trained);
                assertTrue(OriginalResearchR24.supports("R16"));
                Map<String,Object> frame=OriginalResearchR24.page(db,"R16",TASK,0,3);
                assertEquals(1L,frame.get("totalRows"));assertEquals(1L,frame.get("pageRows"));
                Map<?,?> row=(Map<?,?>)((List<?>)frame.get("sourceRecords")).get(0);
                assertEquals(3L,row.get("progress"));assertEquals(1,row.get("changed"));
                Map<String,Object> report=ReportResearchConsumptionR343.capture(db);
                Map<?,?> sections=(Map<?,?>)report.get("budgetExecutionWindows");
                List<?> windows=(List<?>)((Map<?,?>)sections.get("R16")).get("windows");
                assertEquals(2,windows.size());
                for(Object w:windows){
                    Map<?,?> header=(Map<?,?>)w;
                    if(TASK.equals(header.get("task")))assertEquals(3L,header.get("progress"));
                    else assertEquals(1L,header.get("failed"));
                }
                assertTrue(((List<?>)((Map<?,?>)sections.get(GrantR24.MATRIX)).get("windows")).isEmpty());
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void archivedWindowIsAtomicCompressedAndStillDetectsEarlierDeliveries()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                ReplayDatasetR27 data=schema(db);
                ResourceBudget b=publish(db,data,false,200000000,2000000);
                apply(db,plan(db,b));
                GrantR24 g=GrantR24.admitted(db,b,SESSION,TASK);
                RuntimeCoordinatorR26.Claim c=new RuntimeCoordinatorR26.Claim(TASK,SESSION,14,0);
                db.beginTransaction();
                try{
                    for(int i=1;i<=GrantPacketR24.ROWS+1;i++){
                        ExecutionGrantR24 row=new ExecutionGrantR24(g,14,i,false,2,"NORMAL",false);
                        row.finish(i*1000L,Outcome.progress(1,i),null,1000+i);
                        row.record(db,c);
                    }
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                GrantPacketR24.Pending page=GrantPacketR24.next(db);assertNotNull(page);
                db.beginTransaction();
                try{for(ResearchWriteQueueR27.Op op:page.batch.ops)db.execSQL(op.sql,op.args);}
                finally{db.endTransaction();}
                assertEquals("0",count(db,GrantPacketR24.PAGE));
                assertEquals("97",count(db,GrantR24.EXEC));
                apply(db,page.batch);
                assertEquals("1",count(db,GrantPacketR24.PAGE));
                assertEquals("1",count(db,GrantR24.EXEC));
                assertNull(GrantPacketR24.next(db));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                GrantR24 g=GrantR24.prior(db,SESSION,TASK);
                RuntimeCoordinatorR26.Claim c=new RuntimeCoordinatorR26.Claim(TASK,SESSION,14,0);
                try(Cursor q=db.rawQuery("SELECT "+GrantPacketR24.PACKED+" FROM "+GrantPacketR24.PAGE,null)){
                    assertTrue(q.moveToFirst());
                    assertEquals(96,GrantPacketR24.open(q,g).size());
                    System.out.println("R16 validated archive count=96 packed="+q.getBlob(6).length);
                }
                for(int i:new int[]{1,17,96,97}){
                    ExecutionGrantR24 x=new ExecutionGrantR24(g,14,i,false,2,"NORMAL",false);
                    x.finish(i*1000L,Outcome.progress(1,i),null,1000+i);
                    ledger(db,c,x);
                }
                assertEquals("1",count(db,GrantR24.EXEC));
                GrantWindowR24 all=GrantWindowR24.read(db,g,true);
                assertEquals(97,all.rows.size());assertEquals(97*49*1000,all.cpu);
                ExecutionGrantR24 altered=new ExecutionGrantR24(g,14,17,false,2,"NORMAL",false);
                altered.finish(2,Outcome.progress(1,17),null,1017);
                try{ledger(db,c,altered);fail();}catch(IllegalArgumentException conflict){
                    assertTrue(conflict.getMessage().contains("SEALED_EXECUTION_CONFLICT"));
                }
                db.execSQL("UPDATE "+GrantPacketR24.PAGE+" SET original=zeroblob(100)");
                try{ledger(db,c,altered);fail();}catch(IllegalArgumentException checksum){
                    assertTrue(checksum.getMessage().contains("PACKET_DIGEST"));
                }
                assertEquals("1",count(db,GrantR24.EXEC));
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
            // A random history may still yield a research survivor. Check
            // every granted identity against the in-memory selection, and
            // include a separately identifiable positive/negative control.
            Set<String> winners=new TreeSet<>();
            var controlled=new PolicySpecR27(PolicyAstR27.op("zscore",PolicyAstR27.leaf("cross",2,1)),1,
                    planted?PolicySpecR27.Rule.SCORE_QUANTILE:PolicySpecR27.Rule.ALWAYS,0,.35,1,true,.01,0,
                    IdeaFamilyR27.meta("I09","CONTROLLED_SIGNAL",8,123,
                            planted?"planted positive only":"must fail maximum action rate"));
            var randomControl=new PolicySpecR27(controlled.ast,1,PolicySpecR27.Rule.RANDOM,0,.35,1,true,.01,0,
                    IdeaFamilyR27.meta("I09","CONTROLLED_SIGNAL",8,123,"planted positive only"));
            try(FeatureCacheR27 cache=new FeatureCacheR27(data);
                EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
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
                        if(step==2){
                            loop.addPendingForTest(randomControl);
                            loop.addPendingForTest(controlled);
                        }
                        if(step==5){
                            for(var survivor:loop.population)assertTrue(winners.add(survivor.hash()));
                            assertEquals(winners.toString(),planted,winners.contains(controlled.policyHash()));
                        }
                        if(step==3)loop.commitResearchAdmissions(current.batch,System.currentTimeMillis());
                        if(step==4)loop.commitActualTrainingR24(current.batch);
                        apply(db,current.preparedRowsR24(db));
                        x.finish(15000000L,Outcome.progress(1,step),null,System.currentTimeMillis());
                        ledger(db,claim,x);
                    }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
                }
                // Close the grant independently of generation reporting.
                long before=Long.parseLong(count(db,GrantR24.CHILD));
                assertEquals(before,GrantWindowR24.read(db,g,true).children.size());
                GrantWindowR24 pending=GrantWindowR24.read(db,g,true);
                assertNull(pending.yield);assertEquals(0,pending.aged);assertEquals("OPEN",pending.data.get("status"));
                ResourceBudget next=publish(db,data,true,120000000,140000000);
                apply(db,plan(db,next));
                pending=GrantWindowR24.read(db,g,false);
                assertEquals("PENDING",pending.data.get("status"));assertNull(pending.yield);
                for(int step=6;step<=7;step++){
                    StoreR27.EvolutionSink record=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                    loop.setSink(record);assertEquals(step,loop.step);
                    loop.step();apply(db,record.preparedRowsR24(db));
                }
            }
            long born=Long.parseLong(count(db,GrantR24.CHILD));
            assertTrue(born>0);
            try(Cursor q=db.rawQuery("SELECT * FROM "+GrantR24.CHILD+" LIMIT 2",null)){
                while(q.moveToNext())System.out.println("R16 ROW mixed="+q.getInt(6)+" born="+q.getLong(7)+" train="+q.getLong(8)+" select="+q.getLong(9)+" at="+q.getLong(10));
            }
            assertEquals(Long.toString(born),count(db,GrantR24.CHILD+" WHERE mixed=0 AND trained>=born AND train_through<select_through"));
            assertEquals("4",count(db,GrantR24.EXEC));
            GrantWindowR24 observed=GrantWindowR24.read(db,g,true);
            assertEquals(observed.data.toString(),born,observed.children.size());
            assertEquals(observed.data.toString(),born,observed.trained);
            assertFalse(observed.children.contains(randomControl.policyHash()));
            try(Cursor q=db.rawQuery("SELECT state,state_reason FROM r27_policy WHERE policy_hash=?",
                    new String[]{randomControl.policyHash()})){
                assertTrue(q.moveToFirst());
                assertEquals("REJECTED",q.getString(0));
                assertTrue(q.getString(1).contains("R30_CONTRACT:CONTROL_ONLY"));
            }
            assertTrue(observed.children.contains(controlled.policyHash()));
            var credited=new TreeSet<String>();
            try(Cursor q=db.rawQuery("SELECT b.child,e.research_accepted,p.state,p.state_reason FROM "+GrantR24.CHILD+" b "
                    +"JOIN r26_evolution e ON e.attempt_id='R27:'||?||':BORN:'||b.child AND e.policy_hash=b.child "
                    +"JOIN r27_policy p ON p.policy_hash=b.child AND p.dataset_hash=b.dataset",
                    new String[]{RuntimeR27.LOOP})){
                assertEquals(born,q.getCount());
                while(q.moveToNext()){
                    String key=q.getString(0);
                    assertEquals(key,winners.contains(key)?1:0,q.getInt(1));
                    if(q.getInt(1)==1)assertTrue(credited.add(key));
                    if(!planted&&controlled.policyHash().equals(key)){
                        assertEquals("RETIRED",q.getString(2));
                        assertEquals("R0:ACT_RATE_GT_60PCT",q.getString(3));
                    }
                }
            }
            assertEquals(winners,credited);
            assertEquals(observed.data.toString(),winners.size(),observed.accepted);
            assertEquals(observed.data.toString(),born,observed.aged);
            assertEquals(60000000L,observed.cpu);
            assertEquals("COMPLETE",observed.data.get("status"));
            assertEquals(observed.accepted/.06,observed.yield,1e-9);
            assertTrue(GrantWindowR24.efficiency(db,SESSION).isEmpty());
            db.beginTransaction();
            try{
                db.execSQL("UPDATE "+GrantR24.CHILD+" SET mixed=1");
                GrantWindowR24 mixed=GrantWindowR24.read(db,g,true);
                assertNull(mixed.yield);assertEquals("UNRESOLVED_ATTRIBUTION",mixed.data.get("status"));
            }finally{db.endTransaction();}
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
                // The action and its original source still look valid.
                // Removing the state transition must defeat full verification.
                db.beginTransaction();
                try{
                    db.execSQL("DELETE FROM "+GrantR24.TABLE+" WHERE view='MATRIX:RESOURCE_EFFICIENCY' AND task=?",new Object[]{TASK});
                    report=ReportResearchConsumptionR343.read(db,false);
                    assertEquals(report.toString(),1L,((Number)report.get("invalidOrUnvalidatedRows")).longValue());
                    assertTrue(report.toString().contains("MISSING_CHANGE"));
                }finally{db.endTransaction();}
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+GrantR24.TABLE+" SET previous='' WHERE view='MATRIX:RESOURCE_EFFICIENCY'");
                    report=ReportResearchConsumptionR343.read(db,false);
                    assertEquals(report.toString(),2L,((Number)report.get("invalidOrUnvalidatedRows")).longValue());
                    assertTrue(report.toString().contains("PREDECESSOR"));
                }finally{db.endTransaction();}
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
