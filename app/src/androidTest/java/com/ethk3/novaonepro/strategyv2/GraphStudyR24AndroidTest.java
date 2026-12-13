package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.GraphCaptureR24.Product;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.GraphCaptureR24.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;

@RunWith(AndroidJUnit4.class)
public class GraphStudyR24AndroidTest {
    static IdeaFamilyR27.Context direction(EvalContextR27 ctx,ResearchContextR30R1 r,PolicySpecR27 parent){
        IdeaFamilyR27.Context i=new IdeaFamilyR27.Context();
        i.evaluation=ctx;i.research=r;i.generation=7;
        if(parent!=null){i.archive=Collections.singletonList(parent);i.champion=parent;}
        return i;
    }
    static String publish(SQLiteDatabase db,EvalContextR27 ctx,String view)throws Exception{
        long rev=ResearchInputPinR30R1.revision(db,ctx.data.datasetHash);
        Map<String,Object> report=ResearchObservatoryR30R1.compute(view,ctx,Collections.emptyList(),rev);
        apply(db,ResearchObservatoryR30R1.product(view,ResearchMeasureKindR31.fromViewId(view).name(),ctx,rev,report,19,System.currentTimeMillis()));
        return s(report,"runId");
    }
    static void variation(GraphCaptureR24 cap,String view)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d="R07".equals(view)?MoleculeR24AndroidTest.seed(db,true,2800):
                    PinColdR24AndroidTest.create(db,3300,false,"R03".equals(view),false,
                            "R01".equals(view)||"R02".equals(view)?1:0);
            for(String sql:SchemaR27.DDL)db.execSQL(sql);
            FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                String run="R07".equals(view)?s(MoleculeR24AndroidTest.publish(db,ctx),"runId"):publish(db,ctx,view);
                Product p=cap.published(db,view,run,ctx);
                ResearchContextR30R1 r=ResearchContextR30R1.read(db,ctx),ablation=r.withoutSourceRunR31(run);
                if("R04".equals(view)){
                    int ignored=0,other=0;
                    for(int seed=0;seed<64;seed++){
                        StatsR27.SplitMix rng=new StatsR27.SplitMix(seed);
                        int[] pair=r.intersectionHintR335(rng,1,8,32);
                        if(pair==null){ignored++;assertEquals(seed,rng.state);}
                        else{other++;assertFalse(pair[0]==8&&pair[1]==32);}
                    }
                    assertTrue(ignored>0&&other>0);
                }
                IdeaFamilyR27[] families="R03".equals(view)?new IdeaFamilyR27[]{new IdeaI04CrossPositionR27()}:
                    "R04".equals(view)?new IdeaFamilyR27[]{new SetIntersectionPolicyR30()}:
                    "R07".equals(view)?new IdeaFamilyR27[]{new IdeaI09SymbolicFormulaR27()}:StructureGeneratorRegistryR30.ALL;
                for(IdeaFamilyR27 f:families)for(int seed=0;seed<512;seed++){
                    PolicySpecR27 a=ablation.proposeFamilyR31(f,new StatsR27.SplitMix(seed),direction(ctx,ablation,null));
                    PolicySpecR27 b=r.proposeFamilyR31(f,new StatsR27.SplitMix(seed),direction(ctx,r,null));
                    if(a==null||b==null||a.policyHash().equals(b.policyHash())||!ResearchContextR30R1.references(b).contains(run))continue;
                    assertFalse(ResearchContextR30R1.references(a).contains(run));
                    Product.Change change=p.start("ResearchContextR30R1#proposeFamilyR31","CANDIDATE",f.id()+"/"+seed,
                            obj("programHash",a.policyHash()),a.fullJson());
                    PolicySpecR27 after=r.proposeFamilyR31(f,new StatsR27.SplitMix(seed),direction(ctx,r,null));
                    assertEquals(b.policyHash(),after.policyHash());
                    assertTrue(ResearchContextR30R1.references(after).contains(run));
                    change.finish(obj("programHash",after.policyHash()),after.fullJson(),null,null);
                    p.reject();return;
                }
                fail(view+" no effective change in seeded population");
            }
        }
    }
    static void directed(GraphCaptureR24 cap,String view)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            PolicySpecR27 parent;
            ReplayDatasetR27 d;
            String entry;
            switch(view){
                case "R05":
                    parent=FailureEditR24AndroidTest.parent();
                    d=MoleculeR24AndroidTest.seed(db,false,3300,false);
                    MoleculeR24AndroidTest.record(db,d,parent);
                    entry="ResearchContextR30R1#failurePrescriptionR335";break;
                case "R06":
                    parent=PruneLinkR24AndroidTest.parent();
                    d=GrantR24AndroidTest.schema(db,true,3200);
                    entry="ResearchStoreR30R1#ready";break;
                case "R13":
                    parent=ActChangeR24AndroidTest.original(true);
                    d=ActChangeR24AndroidTest.setup(db,parent,false);
                    entry="ResearchContextR30R1#calibrationHypothesis";break;
                case "R17":
                    parent=PruneLinkR24AndroidTest.parent();
                    d=MemoryR24AndroidTest.seed(db);
                    entry="ResearchContextR30R1#measuredPrune";break;
                default:throw new AssertionError(view);
            }
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                String run;
                if(view.equals("R05")){
                    long stamp=System.currentTimeMillis()-500;
                    FailureEditR24AndroidTest.store(db,ctx,parent,0,stamp);
                    run=FailureEditR24AndroidTest.store(db,ctx,parent,1,stamp+1);
                }else if(view.equals("R06")){
                    run=GrantPairR24AndroidTest.study(db,d,parent,ctx);
                }else if(view.equals("R13")){
                    run=ActChangeR24AndroidTest.publish(db,parent,ctx,false);
                }else{
                    PairedReplayRunnerR30R1 arm=MemoryR24AndroidTest.experiment(db,ctx,parent,2,true);
                    Map<String,Object> page=MemoryR24AndroidTest.page(db,ctx);
                    apply(db,ResearchObservatoryR30R1.product("R17",MemoryProofR24.KIND,ctx,arm.contract.sourceRevision,
                            page,20,System.currentTimeMillis()));
                    run=s(page,"runId");
                }
                Product p=cap.published(db,view,run,ctx);
                Product.Change change=p.start(entry,"CANDIDATE",parent.policyHash(),obj("programHash",parent.policyHash()),parent.fullJson());
                PolicySpecR27 child=null;
                if(view.equals("R06")){
                    List<ResearchStoreR30R1.Ready> rows=ResearchStoreR30R1.ready(db,ctx,7,4,new ResearchWriteQueueR27.Batch());
                    assertEquals(1,rows.size());child=rows.get(0).child;
                    assertEquals(run,single(db,"SELECT run_id FROM r30r1_proposal WHERE proposal_id=?",rows.get(0).proposal));
                }else{
                    ResearchContextR30R1 r=ResearchContextR30R1.readForCandidates(db,ctx,null,Collections.singletonList(parent),System.currentTimeMillis());
                    IdeaFamilyR27.Context ic=direction(ctx,r,parent);
                    for(int seed=0;seed<32&&child==null;seed++){
                        StatsR27.SplitMix rng=new StatsR27.SplitMix(seed);
                        child=view.equals("R13")?r.calibrationHypothesis(parent,ic,rng):view.equals("R05")?
                                r.failurePrescriptionR335(parent,ic,rng):r.measuredPrune(parent,ic.generation);
                    }
                    assertNotNull(view,child);
                    assertTrue(view+" "+ResearchContextR30R1.references(child),ResearchContextR30R1.references(child).contains(run));
                }
                assertTrue(child.meta.parents.contains(parent.policyHash()));
                change.finish(obj("programHash",child.policyHash()),child.fullJson(),null,null);
                p.reject();
            }
        }
    }
    static List<String> identifiers(List<PolicySpecR27> policies){
        List<String> out=new ArrayList<>();
        for(PolicySpecR27 p:policies)out.add(p.policyHash());
        return out;
    }
    static void selection(GraphCaptureR24 cap)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=MechanismR24AndroidTest.seed(db);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvolutionLoopR27 loop=new EvolutionLoopR27(
                    MechanismR24AndroidTest.config(),cache,new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
                loop.generation=5;loop.step();assertEquals(2,loop.step);EvalContextR27 ctx=loop.context();
                String probe=s(MechanismR24AndroidTest.publish(db,ctx,"R08"),"runId");
                String dev=s(MechanismR24AndroidTest.publish(db,ctx,"R12"),"runId");
                Product groups=cap.published(db,"R08",probe,ctx);
                Product pair=cap.published(db,"R12",dev,ctx);
                ResearchContextR30R1 r=MechanismR24AndroidTest.read(db,ctx);
                // Keep the untouched ordering and the rejected, unrelated parent in the control.
                List<PolicySpecR27> pool=new ArrayList<>(MechanismR24AndroidTest.pair);
                PolicySpecR27 unrelated=PruneLinkR24AndroidTest.parent();
                assertEquals(1,unrelated.position);pool.add(unrelated);
                MoleculeR24AndroidTest.record(db,d,unrelated);
                assertEquals(3,new HashSet<>(identifiers(pool)).size());
                Product.Change choice=pair.start("ResearchContextR30R1#fusionParents","FUSION",id(identifiers(pool)),
                        obj("approvedParents",identifiers(pool)),identifiers(pool));
                List<PolicySpecR27> chosen=pool;
                for(int seed=0;seed<16&&chosen.size()>2;seed++){
                    chosen=r.fusionParents(pool,new StatsR27.SplitMix(seed));
                    assertEquals(pool,r.withoutSourceRunR31(dev).fusionParents(pool,new StatsR27.SplitMix(seed)));
                }
                assertEquals(2,chosen.size());assertTrue(chosen.containsAll(MechanismR24AndroidTest.pair));
                choice.finish(obj("approvedParents",identifiers(chosen)),identifiers(chosen),null,null);
                pair.reject();
                loop.researchContext=MechanismR24AndroidTest.read(db,ctx);
                loop.step();String snapshot=loop.snapshot();
                Map<?,?> ledger=MechanismR24AndroidTest.ledger(snapshot);
                assertEquals(probe,ledger.get("R08"));assertEquals(dev,ledger.get("R12"));
                Map<?,?> neutral=(Map<?,?>)ledger.get("neutral"),allocated=(Map<?,?>)ledger.get("allocated");
                assertEquals(2,n(allocated,"I09")-n(neutral,"I09"));
                Product.Change allocation=groups.start("EvolutionLoopR27#stepBirth","ALLOCATION",probe+"/I09",
                        obj("researchBudget",n(neutral,"I09")),neutral);
                ResearchWriteQueueR27.Batch tx=new ResearchWriteQueueR27.Batch();
                loop.stageResearchHypotheses(tx,System.currentTimeMillis());
                MechanismR24AndroidTest.cursor(tx,loop,snapshot);
                apply(db,tx);
                String consumed=single(db,"SELECT consume_key FROM r33_research_applied WHERE view_id='R08' AND source_run=?",probe);
                assertNotNull(consumed);
                String cold=single(db,"SELECT snapshot FROM r27_evolution_cursor WHERE dataset_hash=?",d.datasetHash);
                assertEquals(snapshot,cold);
                allocation.finish(obj("researchBudget",n(allocated,"I09")),MechanismR24AndroidTest.ledger(cold),consumed,n(allocated,"I09"));
                groups.reject();
            }
        }
    }
    static void cost(GraphCaptureR24 cap)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=GrantR24AndroidTest.schema(db);
            // Isolated CPU contrast fixture, not a physical phone throughput measurement.
            ResearchPoolR27.ResourceBudget b=GrantR24AndroidTest.publish(db,d,false,200000000,2000000);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                Product p=cap.published(db,"R16",b.run,ctx);
                String session=GrantR24AndroidTest.SESSION,task=GrantR24AndroidTest.TASK;
                assertNull(GrantR24.prior(db,session,task));
                Map<String,Object> old=obj("issuedQuantum",GrantR24.DEFAULT);
                Product.Change change=p.start("GrantR24#prepare","ALLOCATION",session+"/"+task,old,old);
                apply(db,GrantR24AndroidTest.plan(db,b));
                GrantR24 grant=GrantR24.admitted(db,b,session,task);
                assertEquals(GrantR24.DEFAULT,grant.before);assertNotNull(grant.action);
                assertEquals(grant.action,single(db,"SELECT consume_key FROM r33_research_applied WHERE consume_key=?",grant.action));
                change.finish(obj("issuedQuantum",grant.request),obj("version",grant.token,"task",task,
                        "requested",grant.request,"previous",grant.before,"action",grant.action),grant.action,grant.request);
                p.reject();
            }
        }
    }
    static void experts(GraphCaptureR24 cap)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ExpertPageR24AndroidTest.displayFixture(db);
            String run=single(db,"SELECT run_id FROM r30r1_research_measure WHERE measure_key=?","R09");
            String hash=single(db,"SELECT dataset_hash FROM r30r1_analysis_run WHERE run_id=?",run);
            ReplayDatasetR27 d=ResearchInputPinR30R1.load(db,hash).data;
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                Product p=cap.published(db,"R09",run,ctx);
                ResearchContextR30R1 r=ResearchContextR30R1.read(db,ctx);
                Map<String,Double> uniform=new TreeMap<>();
                for(String[] e:ExpertProposalsR27.EXPERTS)uniform.put(e[0],1.0/ExpertProposalsR27.EXPERTS.length);
                Product.Change change=p.start("ResearchContextR30R1#expertR335","SELECTION",hash+"/experts",
                        obj("weightsHash",id(uniform)),uniform);
                assertNotNull(r.expertR335(new StatsR27.SplitMix(117)));
                Map<String,Double> after=new TreeMap<>(r.expertWeightsR335());
                assertEquals(uniform.keySet(),after.keySet());
                assertTrue(after.get("E03")>uniform.get("E03")&&after.get("E04")<uniform.get("E04"));
                change.finish(obj("weightsHash",id(after)),after,null,null);p.reject();
            }
        }
    }
    static void operators(GraphCaptureR24 cap)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=GrantR24AndroidTest.schema(db,true,3200);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                PolicySpecR27 parent=MechanismR24AndroidTest.policy(op("neg",op("zscore",leaf("cross",2,1))),1,"I04",0);
                IdeaFamilyR27.Context input=direction(ctx,null,parent);input.generation=2;
                PolicySpecR27 child=MutationOpsR27.mutate(parent,"M_HOIST",new StatsR27.SplitMix(9),input,null);
                assertNotNull(child);
                for(PolicySpecR27 rule:Arrays.asList(parent,child))MoleculeR24AndroidTest.record(db,d,rule);
                db.execSQL("INSERT INTO r27_lineage VALUES(?,?,?,?,?,?,?,?)",new Object[]{child.policyHash(),
                        parent.policyHash(),"MUTATION",child.meta.operator,2,2,"R27",""});
                long start=System.nanoTime();
                Map<String,Object> product=ResearchObservatoryR30R1.stored("R10",ctx,db,null);
                apply(db,ResearchObservatoryR30R1.product("R10","OPERATOR_GAIN_COST",ctx,ResearchInputPinR30R1.revision(db,d.datasetHash),
                        product,System.nanoTime()-start,System.currentTimeMillis()));
                String run=s(product,"runId");
                Product p=cap.published(db,"R10",run,ctx);
                ResearchContextR30R1 r=ResearchContextR30R1.read(db,ctx);
                double[] prior=MutationOpsR27.defaultWeights();
                Product.Change change=p.start("ResearchContextR30R1#weights","ALLOCATION",d.datasetHash+"/operators",
                        obj("weightsHash",id(prior)),prior);
                double[] after=r.weights(prior);
                assertSame(prior,r.withoutSourceRunR31(run).weights(prior));
                assertEquals(run,r.operatorRunR24());
                int which=Arrays.asList(MutationOpsR27.OPS).indexOf("M_HOIST");
                assertTrue(JsonR27.write(product.get("points")),after[which]/after[0]>prior[which]/prior[0]);
                change.finish(obj("weightsHash",id(after)),after,null,null);
                p.reject();
            }
        }
    }
    static void drift(GraphCaptureR24 cap)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=PinColdR24AndroidTest.create(db,1800,false,false,false,2);
            for(String sql:ResearchActionSchemaR33.DDL)db.execSQL(sql);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                long target=d.ordinals[d.size()-1]+2,rev=ResearchInputPinR30R1.revision(db,d.datasetHash);
                String json=OnlineResearchWindowR30R1.registrationR24(target);
                String hash=HashingSU1.text(json),id=HashingSU1.fields(OnlineResearchWindowR30R1.VERSION,d.datasetHash,hash,COMMIT);
                long at=System.currentTimeMillis()-1000;
                db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                        id,d.datasetHash,HashingSU1.text(AtomNetSessionR30.OWNER),"ONLINE_RESEARCH",COMMIT,
                        rev,target,target+1439,hash,OnlineResearchWindowR30R1.STATUS,json,at});
                OnlineResearchWindowR30R1.Window w=OnlineResearchWindowR30R1.find(db,d.datasetHash,target);
                assertNotNull(w);
                String source=publish(db,ctx,"R15");
                Product p=cap.published(db,"R15",source,ctx);
                ModelSurfaceProviderR30.FrozenModelRef current=new ModelSurfaceProviderR30.FrozenModelRef(
                        new AtomNetR27(12,7).encode(),target-2,at-200);
                ModelSurfaceProviderR30.FrozenModelRef prior=new ModelSurfaceProviderR30.FrozenModelRef(
                        new AtomNetR27(12,6).encode(),target-3,at-300);
                ModelSurfaceProviderR30.FrozenModelRef leak=new ModelSurfaceProviderR30.FrozenModelRef(
                        new AtomNetR27(12,8).encode(),target,at-200);
                long now=System.currentTimeMillis();
                assertNull(ModelReplayStudyR30R1.planR24(db,d,target,now,w,current,current));
                assertNull(ModelReplayStudyR30R1.planR24(db,d,target,now,w,leak,prior));
                assertNull(ModelReplayStudyR30R1.planR24(db,d,target,w.registeredAt,w,current,prior));
                String query="SELECT payload_json FROM r30r1_research_measure WHERE kind='SELECT_REPLAY_REQUEST' AND measure_key=?";
                String key="SELECT_REPLAY_REQUEST:"+id;
                assertNull(single(db,query,key));
                Product.Change change=p.start("ModelReplayStudyR30R1#planR24","REPLAY_PLAN",key,
                        obj("actionHash",StatsR27.sha256("null")),obj("requested",false,"windowId",id));
                ResearchWriteQueueR27.Batch batch=ModelReplayStudyR30R1.planR24(db,d,target,now,w,current,prior);
                ResearchWriteQueueR27.Batch other=ModelReplayStudyR30R1.planR24(db,d,target,now,w,current,prior);
                assertNotNull(batch);assertNotNull(other);
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE r30r1_research_measure SET payload_json='{}' WHERE run_id=?",new Object[]{source});
                    assertTrue(batch.before.call(db)<0);
                    assertNull(ModelReplayStudyR30R1.planR24(db,d,target,now,w,current,prior));
                }finally{db.endTransaction();}
                assertNull(single(db,query,key));
                apply(db,batch);
                assertTrue(other.before.call(db)<0);
                assertNull(ModelReplayStudyR30R1.planR24(db,d,target,now,w,current,prior));
                String payload=single(db,query,key);
                assertNotNull(payload);
                String consume=single(db,"SELECT consume_key FROM r33_research_applied WHERE object_key=?",key);
                assertNotNull(consume);
                assertEquals(id(payload),single(db,"SELECT after_hash FROM r33_research_applied WHERE consume_key=?",consume));
                assertEquals("1",single(db,"SELECT action_budget FROM r33_research_applied WHERE consume_key=?",consume));
                change.finish(obj("actionHash",id(payload)),payload,consume,1);
                p.reject();
            }
        }
    }
    @Test public void originalEventsAndGatesForEachView()throws Exception{
        try(GraphCaptureR24 cap=new GraphCaptureR24()){
            for(String view:Arrays.asList("R01","R02","R03","R04","R07"))variation(cap,view);
            for(String view:Arrays.asList("R05","R06","R13","R17"))directed(cap,view);
            selection(cap);
            cost(cap);experts(cap);
            operators(cap);
            drift(cap);
            for(String view:Arrays.asList("R11","R14","R18"))try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                if(view.equals("R11"))ConfirmationReadR24AndroidTest.evaluate(db);
                else if(view.equals("R14"))NeuralReadR24AndroidTest.setUp(db);
                else ExactGraphR24AndroidTest.setup(db,3);
                db.execSQL("PRAGMA query_only=ON");
                cap.observe(db,view);
            }
        }
    }
}
