package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;

/** A fresh source and an actual publication transaction per study.
 * Standalone historical fixtures deliberately omit the live scheduler head. */
public final class HeadSource35Fixture {
    private static void lineage(SQLiteDatabase db,ReplayDatasetR27 data,List<PolicySpecR27> policies){
        for(int i=0;i<2;i++){
            var parent=policies.get(i);
            var child=parent.withAst(PolicyAstR27.op("add",parent.ast,PolicyAstR27.leaf("crosscond",i+3)),
                    IdeaFamilyR27.meta("I09","M_GROW",2,i,"alternative",parent.policyHash()));
            MoleculeR24AndroidTest.record(db,data,child);
            db.execSQL("INSERT INTO r27_lineage VALUES(?,?,?,?,?,?,?,?)",
                    new Object[]{child.policyHash(),parent.policyHash(),"MUTATION","M_GROW",2,i+1,"R27",""});
        }
    }
    public static void publish(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec)throws Exception{
        String id=spec.id;
        ReplayDatasetR27 d;
        List<PolicySpecR27> policies=MechanismR24AndroidTest.pair;
        boolean needs=ResearchHeadR24.needsStudent(id);
        switch(id){
            case "R05":
                d=MoleculeR24AndroidTest.seed(db,false,3300,false);
                policies=List.of(FailureEditR24AndroidTest.parent());
                MoleculeR24AndroidTest.record(db,d,policies.get(0));break;
            case "R09":d=ExpertPageR24AndroidTest.inputsR35(db,false);break;
            case "R13":policies=List.of(ActChangeR24AndroidTest.original(true));
                d=ActChangeR24AndroidTest.setup(db,policies.get(0),false);break;
            case "R17":policies=List.of(PruneLinkR24AndroidTest.parent());
                d=MemoryR24AndroidTest.seed(db);break;
            default:d=MechanismR24AndroidTest.seed(db);
        }
        for(var sql:ResearchActionSchemaR33.DDL)db.execSQL(sql);
        try(var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            if(needs){
                try(var owner=new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,
                        new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
                    db.execSQL("INSERT INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",new Object[]{
                            RuntimeR27.LOOP,owner.generation,owner.step,d.datasetHash,owner.rng.state,
                            owner.snapshot(),System.currentTimeMillis()});
                }
            }
            if("R05".equals(id)){
                for(int slot=0;slot<2;slot++)FailureEditR24AndroidTest.store(db,ctx,policies.get(0),slot,System.currentTimeMillis());
                return;
            }
            if("R10".equals(id))lineage(db,d,policies);
            if("R17".equals(id))MemoryR24AndroidTest.experiment(db,ctx,policies.get(0),2,true);
            long revision=ResearchInputPinR30R1.admittedRevisionR341(db,d.datasetHash);
            StringBuilder ids=new StringBuilder();
            if(needs)for(var policy:policies)ids.append(policy.policyHash());
            String students=StatsR27.sha256(ids.toString());
            String receipt=StatsR27.sha256(sourceWatermarkR335(db,id));
            String identity=ResearchHeadR24.key(id,d.datasetHash,revision,students,receipt);
            long started=System.nanoTime();
            Map<String,Object> f;
            if("R16".equals(id)){
                var costs=new ResearchPoolR27.TaskCostsR24();
                for(int i=0;i<2;i++){
                    long t=android.os.Debug.threadCpuTimeNanos();
                    var forecast=ReplayEvaluatorR27.predictNext(policies.get(i),cache,1.);
                    long used=android.os.Debug.threadCpuTimeNanos()-t;
                    assertEquals(policies.get(i).position==0?15:14,forecast.length);
                    assertEquals(1.,Arrays.stream(forecast,0,10).sum(),1e-9);
                    assertEquals(3,Arrays.stream(forecast,10,13).distinct().count());
                    assertTrue("NO_CPU_OBSERVATION",used>0);
                    costs.record("test-forecast-"+i,used);
                }
                f=header(id,ctx);
                var records=costs.snapshot("display-fixture");
                f.put("actualTaskCpu",records);budgetRowsR19(f,records,List.of());
            }else if(Set.of("R09","R10","R17").contains(id))f=stored(id,ctx,db,null);
            else f=compute(id,ctx,needs?policies:List.of(),revision);
            f.put("dependencyR24",identity);f.put("studentHashR24",students);f.put("receiptHashR24",receipt);
            long at=System.currentTimeMillis();
            var batch=productR335(db,id,spec.measure,ctx,revision,f,System.nanoTime()-started,at);
            appendHeadR335(batch,id,identity,f,at);
            if("R09".equals(id))ExpertPageR24.advance(batch,f,at);
            AtomLedgerR24AndroidTest.apply(db,batch);
            assertTrue(id,ResearchHeadR24.current(db,spec,d,revision,identity));
        }
    }
}
