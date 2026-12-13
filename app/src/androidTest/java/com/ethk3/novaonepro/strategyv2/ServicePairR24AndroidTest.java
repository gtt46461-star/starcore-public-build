package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import java.util.concurrent.locks.LockSupport;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.GrantR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.ResearchPoolR27.*;

/** Fixed ready stream for R16. This tests the actual selection function,
 * not background scheduling latency on a user device. The CPU figures
 * cover dispatched work only. Downstream selection is measured separately. */
@RunWith(AndroidJUnit4.class)
public class ServicePairR24AndroidTest {
    static final String O="r27-observatory-r1",L="r27-live",E=TASK,S=LOW;
    static final long QUANTUM=200_000_000L;
    static final int SLOTS=16;
    static final class Run {
        final Map<String,Object> out=new LinkedHashMap<>();
        final Map<String,Long> calls=new TreeMap<>(),ns=new TreeMap<>();
        final Set<String> born=new TreeSet<>(),trained=new TreeSet<>(),selected=new TreeSet<>();
        final Map<String,PolicySpecR27> drafted=new LinkedHashMap<>();
        final List<Long> delays=new ArrayList<>();
        final List<String> requests=new ArrayList<>();
        final ExplorationShareR24 scheduler=new ExplorationShareR24();
        final boolean modern;
        long due;
        Run(boolean modern){this.modern=modern;}
        void collect(SQLiteDatabase db,String ds,GrantR24 grant){
            for(String h:drafted.keySet()){
                try(Cursor q=db.rawQuery("SELECT c.trained,c.born,e.research_accepted,s.n_sched,g.finished_at,c.train_through,c.select_through "+
                        "FROM "+GrantR24.CHILD+" c JOIN r27_policy p ON c.child=p.policy_hash AND c.born=p.created_at "+
                        "AND p.birth_generation=c.generation AND p.dataset_hash=c.dataset AND p.state!='REJECTED' "+
                        "LEFT JOIN r26_evolution e ON e.attempt_id='R27:'||?||':BORN:'||p.policy_hash AND e.policy_hash=c.child "+
                        "LEFT JOIN r27_replay_score s ON s.policy_hash=c.child AND s.dataset_hash=c.dataset AND s.split='H_SELECT' "+
                        "LEFT JOIN r27_generation g ON g.generation=c.generation AND g.loop=? AND g.dataset_hash=c.dataset "+
                        "WHERE c.grant_id=? AND c.child=? AND c.dataset=? AND c.mixed=0",
                        new String[]{RuntimeR27.LOOP,RuntimeR27.LOOP,Long.toString(grant.id),h,ds})){
                    if(!q.moveToFirst())continue;
                    born.add(h);
                    if(!q.isNull(0)&&q.getLong(0)>=q.getLong(1)&&!q.isNull(5)&&q.getLong(5)<q.getLong(6)){
                        trained.add(h);if(q.getLong(2)==1&&q.getLong(3)>0&&q.getLong(4)>=q.getLong(0))selected.add(h);
                    }
                    assertFalse(q.moveToNext());
                }
            }
        }
        void slots(ReplayDatasetR27 d,FeatureCacheR27 live,EvalContextR27 ctx,PairedReplayRunnerR30R1 study)throws Exception{
            IdeaFamilyR27.Context context=new IdeaFamilyR27.Context();context.generation=8;context.evaluation=ctx;
            IdeaFamilyR27[] ideas={new IdeaI03TransitionChainR27(),new IdeaI05PermutationConsistencyR27(),
                    new IdeaI09SymbolicFormulaR27(),new IdeaI06RegimeSwitchR27()};
            PolicySpecR27 p=study.parent;
            assertNotNull(ReplayEvaluatorR27.predictNext(p,live,1));
            assertTrue(new DriftWindowR24(d,ctx.split).valid);
            List<String> service=new ArrayList<>();int missed=0,overruns=0,generated=0;
            long start=System.nanoTime();
            for(int slot=0;slot<SLOTS;slot++){
                long target=start+slot*QUANTUM;
                await(target);
                // Ordered ready lists are frozen at 200 ms dispatch boundaries;
                // the baseline is the original first-runnable round-robin policy.
                boolean request=slot==4||slot==12;
                if(request)due=target;
                List<String> ready;
                if(request)ready=Arrays.asList(O,S,E,L);
                else if(slot==5||slot==13)ready=Arrays.asList(L,O,S,E);
                else if(slot%4==3)ready=Arrays.asList(E,O,S);
                else if(slot==6||slot==14)ready=Arrays.asList(S,O,E);
                else ready=Arrays.asList(O,E,S);
                requests.add(ready.toString());
                ExplorationShareR24.Turn t=modern?scheduler.choose(ready,request,false,Collections.emptyMap()):null;
                String task=modern?t.task:ready.get(0);service.add(task);
                long ticks=android.os.Debug.threadCpuTimeNanos();
                if(L.equals(task)){
                    double[] next=ReplayEvaluatorR27.predictNext(p,live,1);
                    assertNotNull(next);
                    if(due!=0){delays.add(System.nanoTime()-due);due=0;}
                }else if(E.equals(task)){
                    PolicySpecR27 child=ideas[generated%ideas.length].generate(new StatsR27.SplitMix(89236+generated),context);
                    generated++;
                    if(child!=null)drafted.put(child.policyHash(),child);
                }else if(S.equals(task)){
                    study.advance(ctx,2);
                }else{
                    DriftWindowR24 observation=new DriftWindowR24(d,ctx.split);
                    if(!observation.valid)throw new AssertionError("invalid window");
                }
                long actual=android.os.Debug.threadCpuTimeNanos()-ticks;
                assertTrue(actual>0);calls.put(task,calls.getOrDefault(task,0L)+1);ns.put(task,ns.getOrDefault(task,0L)+actual);
                if(modern)scheduler.finish(t,true,Outcome.progress(1,slot),actual);
                if(System.nanoTime()>target+QUANTUM)overruns++;
                if(request&&due!=0)missed++;
            }
            await(start+QUANTUM*SLOTS);
            out.put("elapsedNs",System.nanoTime()-start);out.put("availableNs",QUANTUM*SLOTS);
            out.put("overrunSlots",overruns);out.put("readyHash",StatsR27.sha256(JsonR27.write(requests)));
            out.put("dispatch",service);out.put("delayedFirstTurn",missed);out.put("urgentToScoreNs",delays);
            out.put("service",calls);out.put("workCpuNs",ns);out.put("drafts",drafted.size());out.put("pairedCursor",study.cursor());
            if(modern)out.put("allocation",scheduler.snapshot(SESSION));
        }
        static void await(long target)throws Exception{
            long left;
            while((left=target-System.nanoTime())>0){
                LockSupport.parkNanos(left);
                if(Thread.interrupted())throw new InterruptedException();
            }
        }
        void execute()throws Exception{
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                ReplayDatasetR27 d=MemoryR24AndroidTest.seed(db);
                long rev=ResearchInputPinR30R1.revision(db,d.datasetHash);
                ResourceBudget b=publish(db,d,false,200000000,2000000);apply(db,plan(db,b));
                GrantR24 g=GrantR24.admitted(db,b,SESSION,E);
                ReplayDatasetR27 next=d.append(new ReplayDatasetR27.Row("PLACEHOLDER",d.ordinals[d.size()-1]+1,
                        new int[]{1,2,3,4,5,6,7,8,9,10}));
                EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();cfg.births=4;cfg.minPerFamily=0;
                cfg.i00PerGeneration=0;cfg.expertShare=0;cfg.crossoverShare=0;cfg.fusionShare=0;
                try(FeatureCacheR27 cache=new FeatureCacheR27(d);FeatureCacheR27 live=new FeatureCacheR27(next);
                    EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,new StoreR27.EvolutionSink(RuntimeR27.LOOP,""),System::currentTimeMillis)){
                    loop.step();loop.generation=8;
                    EvalContextR27 ctx=loop.context();PolicySpecR27 p=PruneLinkR24AndroidTest.parent();
                    ResearchContractR30R1 c=new ResearchContractR30R1(d.datasetHash,p.policyHash(),FrozenConfirmationR30.currentSemantics(),
                            BuildConfig.SOURCE_COMMIT_R26,StatsR27.sha256("R16_PAIRED_WINDOW"),ResearchContractR30R1.Role.SELECT,
                            d.ordinals[ctx.split.selectFrom],d.ordinals[ctx.split.selectTo-1],System.currentTimeMillis(),rev);
                    slots(d,live,ctx,new PairedReplayRunnerR30R1(c,p,"root/1",ctx,1,8,64,PairedReplayRunnerR30R1.Protocol.RETRAIN_REMOVED));
                    long gateCpu=0;
                    for(int step=2;step<=7;step++){
                        RuntimeCoordinatorR26.Claim claim=new RuntimeCoordinatorR26.Claim(E,SESSION,20+step,0);
                        ExecutionGrantR24 x=GrantPairR24AndroidTest.slice(g,claim);
                        long start=android.os.Debug.threadCpuTimeNanos();
                        try{
                            RuntimeCoordinatorR26.bindBackgroundClaim(claim);
                            StoreR27.EvolutionSink current=new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                            loop.setSink(current);assertEquals(step,loop.step);
                            if(step==3)loop.revalidateResearchAdmissions(db);
                            loop.step();
                            if(step==2)for(PolicySpecR27 idea:drafted.values())loop.addPendingForTest(idea);
                            if(step==3)loop.commitResearchAdmissions(current.batch,System.currentTimeMillis());
                            if(step==4)loop.commitActualTrainingR24(current.batch,db);
                            apply(db,current.preparedRowsR24(db));
                            long cpu=android.os.Debug.threadCpuTimeNanos()-start;gateCpu+=cpu;
                            x.finish(cpu,Outcome.progress(1,step),null,System.currentTimeMillis());ledger(db,claim,x);
                        }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
                    }
                    out.put("postWindowGateCpuNs",gateCpu);
                }
                apply(db,plan(db,publish(db,d,true,30000000,80000000)));
                collect(db,d.datasetHash,g);
                out.put("developmentBorn",born.size());out.put("developmentTrained",trained.size());
                out.put("developmentSelected",new ArrayList<>(selected));out.put("data",d.datasetHash);out.put("independentFuture",false);
                out.put("control",modern?"RESERVE_AND_INTERRUPT":"FIRST_READY");
                out.put("scope","ENGINEERING_SERVICE_ONLY");
                System.out.println("R16 SLOT CONTROL "+JsonR27.write(out));
                assertFalse(drafted.isEmpty());assertFalse(born.isEmpty());assertEquals(born,trained);assertTrue(trained.containsAll(selected));
                assertEquals(2,delays.size());
            }
        }
    }
    @Test public void equalReadyWindowsRetainExplorationAndPreemptForLiveScoring()throws Exception{
        Run baseline=new Run(false),next=new Run(true);
        baseline.execute();next.execute();
        assertEquals(baseline.requests,next.requests);
        assertEquals(baseline.out.get("data"),next.out.get("data"));
        assertEquals(2,baseline.out.get("delayedFirstTurn"));assertEquals(0,next.out.get("delayedFirstTurn"));
        Map<?,?> s=next.scheduler.snapshot(SESSION);
        assertEquals(2L,s.get("preempted"));assertEquals(0L,s.get("owed"));
        assertTrue((Long)s.get("delivered")>=(Long)s.get("completedBlocks"));
        assertTrue((Long)s.get("explorationService")>=(Long)s.get("completedBlocks"));
    }
}
