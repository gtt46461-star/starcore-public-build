package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.ResidualGrowthR24Test.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;

@SuppressWarnings("unchecked")
public final class JointStudyR24Test {
    static Map<String,Object> read(Map<String,Object> stats,String name){
        return (Map<String,Object>)stats.get(name);
    }
    static Map<String,Object> reopened(Map<String,Object> x){
        return (Map<String,Object>)JsonR27.parse(JsonR27.write(x));
    }
    static Pending record(EvalContextR27 ctx,PolicySpecR27 spec){
        var m=FormulaExecutionR24.evaluate(ctx,spec);
        Pending p=new Pending();p.spec=spec;p.trace=m.trace;p.tau=m.tau;p.state="BORN";
        return p;
    }
    static void reject(Runnable r){
        try{r.run();fail("unsupported credit");}catch(IllegalStateException expected){
            assertEquals("R24_JOINT_STUDY",expected.getMessage());
        }
    }
    @Test public void originalProgramAndReceiptAreBothNecessaryAndColdRestoreCannotMintCredit(){
        var d=ReplayDatasetR27.synthetic(4000,113411,null);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();var paid=budget();
            var child=propose(c,source(),0,6,paid,stats);
            assertNotNull(child);assertTrue(tracks(child));
            assertEquals(JointStudyR24.cost(c),paid.spentThisGeneration());
            var parent=record(c,source());var candidate=record(c,child);
            var input=Arrays.asList(parent,candidate);
            assertNull(admitted(stats,child,Collections.emptyList(),c,0,6,paid));
            assertSame(parent.spec,admitted(reopened(stats),child,input,c,0,6,paid));
            assertNull(admitted(stats,child,input,c,0,6,budget()));
            var edited=reopened(stats);read(edited,KEY).put("inputs",1);
            assertNull(admitted(edited,child,input,c,0,6,paid));
            measure(stats,input,c);
            assertEquals(3,((List<?>)read(stats,PAIR).get("controls")).size());
            assertEquals(false,read(stats,PAIR).get("passed"));
            assertNotNull(inspect(stats,input,candidate,c,0,6,paid));
            var forged=reopened(stats);
            read(forged,PAIR).put("passed",true);
            parent.trace=null;candidate.trace=null;
            reject(()->inspect(forged,input,candidate,c,0,6,paid));
            finish(stats,Collections.emptyList(),c,0);
            Object rolled=carry(reopened(stats),c,1);
            assertNotNull(rolled);
            var stale=reopened(stats);read(stale,NEXT).put("excluded",55);
            reject(()->carry(stale,c,1));
            reject(()->carry(stats,c,2));
            var next=new LinkedHashMap<String,Object>();next.put(PREVIOUS,rolled);
            propose(c,PermutationSearchR24.policy(1,1,2,0,0,1),1,6,budget(),next);
            assertEquals(((Number)read(stats,NEXT).get("excluded")).intValue(),read(next,KEY).get("blocked"));
        }
    }
    @Test public void lastTrainTailAndAllLaterLabelsAreBlindToStructureSelection(){
        var d=ReplayDatasetR27.synthetic(4000,32133,null);
        int end=SplitR27.of(d,null).trainTo,cut=end-512;
        var alt=shift(d,cut,2,5);
        assertFalse(Arrays.deepEquals(d.draws,alt.draws));
        String expected=null;int tail=0;
        for(var dataset:new ReplayDatasetR27[]{d,alt}){
            try(var cache=new FeatureCacheR27(dataset);var c=new EvalContextR27(cache,SplitR27.of(dataset,null),null)){
                var out=new LinkedHashMap<String,Object>();
                var child=propose(c,source(),0,6,budget(),out);
                assertNotNull(child);
                var note=read(out,KEY);
                assertEquals(cut,note.get("stop"));
                assertTrue(((Number)note.get("lastUsed")).intValue()<cut);
                assertTrue((int)note.get("available")<=1536);
                assertTrue((int)note.get("probes")<=JointGraphR24.MAX_PROBES);
                var check=(Map<?,?>)note.get("tail");
                assertEquals(3,((List<?>)check.get("comparisons")).size());
                String id=child.policyHash()+JsonR27.write(note.get("stages"));
                if(expected==null)expected=id;else assertEquals(expected,id);
                tail++;
            }
        }
        assertEquals(2,tail);
    }
    @Test public void unavailablePeriodsAreNotFilledAndBudgetWaitDoesNotStartASearch(){
        var d=CausalRowsR24Test.dataset(1500,-1,-1,1501);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int t=0;t<d.size();t++)rows.add(new ReplayDatasetR27.Row(d.issues[t],d.ordinals[t],d.draws[t],
                d.openTimeR31[t],d.openTimeR31[t]+61000,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        var late=ReplayDatasetR27.of(rows);
        try(var f=new FeatureCacheR27(late);var c=new EvalContextR27(f,SplitR27.of(late,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            assertNull(propose(c,source(),0,6,new CreationBudgetR31(1,100,100),stats));
            assertEquals("BUDGET_WAIT",read(stats,KEY).get("state"));
            assertNull(propose(c,source(),0,6,budget(),stats));
            assertEquals("TOO_FEW_PARENT_SCORES",read(stats,KEY).get("state"));
            assertEquals(0,read(stats,KEY).get("available"));
        }
    }
    @Test public void actualLoopConsumesThePriorInterventionAfterColdReopen(){
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;
        cfg.crossoverShare=cfg.mutationShare=cfg.fusionShare=0;
        var sink=new R27BirthGateTest.Recorder();
        var d=BranchTrialR24Test.data(false);
        try(var cache=new FeatureCacheR27(d)){
            EvolutionLoopR27 l=new EvolutionLoopR27(cfg,cache,sink,()->6L);
            try{
                int n=0,rotated=0;
                Map<String,Object> previous=null;
                for(int i=0;i<3;i++){
                    for(int step=1;step<=9;step++){
                        String s=l.snapshot();l.close();
                        l=EvolutionLoopR27.restore(s,cfg,cache,sink,()->6L);
                        l.step();
                    }
                    Map<String,Object> record=ResidualFeedbackR24Test.stats(l);
                    assertTrue(record.containsKey(KEY));var plan=read(record,KEY);
                    if(previous!=null){
                        assertEquals(previous.get("digest"),plan.get("prior"));
                        assertEquals(previous.get("excluded"),plan.get("blocked"));
                        if(((Number)previous.get("excluded")).intValue()>=0){
                            assertNotEquals(previous.get("excluded"),plan.get("choice"));rotated++;
                        }
                    }
                    previous=read(record,NEXT);
                    if(previous!=null){
                        n++;
                        assertEquals(false,previous.get("formal"));assertEquals(false,previous.get("improved"));
                        assertEquals(plan.get("child"),previous.get("previous"));
                        assertEquals(false,read(record,PAIR).get("passed"));
                    }
                }
                assertTrue("actual scored candidates",n>=2);
                assertTrue("actual blocked mutation",rotated>=1);
            }finally{l.close();}
        }
    }
    // A nonlinear rank association is deliberately planted for this
    // isolated control. No expression, trial statistic or rank table is
    // provided to the production learner.
    static ReplayDatasetR27 linkedRanks(int law,int mode,int seed,int n){
        var d=ReplayDatasetR27.synthetic(n,seed,null);
        var a=new PermutationLearnerR24("perm_route",1,2,PermutationLearnerR24.Cut.FULL);
        var b=new PermutationLearnerR24(new String[]{"renewal_odds","route_mlp"}[law],
                1,2,PermutationLearnerR24.Cut.FULL);
        int[][] rows=new int[n][];
        double[] x=new double[10],y=new double[10];
        for(int t=0;t<n;t++){
            var r=rows[t]=d.draws[t].clone();
            a.copy(x,0);b.copy(y,0);
            if(t%9!=0&&Double.isFinite(x[0])&&Double.isFinite(y[0])){
                for(int k=0;k<10;k++){
                    int digit=r[k]-1;
                    int u=RankTableR24.bucket(x,digit),v=RankTableR24.bucket(y,digit);
                    if(v!=((mode<4?u:3-u)+mode)%4)continue;
                    r[k]=r[0];r[0]=digit+1;break;
                }
            }
            a.reveal(r);b.reveal(r);
        }
        return d.withDraws(rows);
    }

    @Test public void executableInteractionMustEarnItsReproductionAfterColdReopen(){
        var recovered=new HashSet<String>();
        for(int i:new int[]{0,1,3}){
            var data=linkedRanks(i%2,i/2,7731,5000);
            try(var cache=new FeatureCacheR27(data);var c=new EvalContextR27(cache,SplitR27.of(data,null),null)){
                var stats=new LinkedHashMap<String,Object>();var paid=budget();
                var child=propose(c,source(),0,6,paid,stats);assertNotNull(child);
                assertEquals(RankTableR24.OP,child.ast.op);
                var original=record(c,source());var candidate=record(c,child);
                var input=Arrays.asList(original,candidate);
                measure(stats,input,c);
                var cold=reopened(stats);
                original.trace=null;candidate.trace=null;
                var result=inspect(cold,input,candidate,c,0,6,paid);
                assertEquals(false,read(cold,PAIR).get("formal"));
                if(i==1){
                    // Strong apparent hit rate by itself does not justify a child.
                    var summary=(Map<?,?>)read(cold,PAIR).get("full");
                    assertTrue(((Number)summary.get("hits")).intValue()*2>
                               ((Number)summary.get("actions")).intValue());
                    assertNotNull(result);
                    continue;
                }
                assertNull(result);
                assertEquals("DEVELOPMENT_GAIN",read(cold,PAIR).get("state"));
                recovered.add(child.ast.kids[1].op);
                var edit=reopened(cold);
                ((Map<String,Object>)read(edit,PAIR).get("full")).put("hits",0);
                reject(()->inspect(edit,input,candidate,c,0,6,paid));
                var dropped=reopened(cold);
                finish(dropped,Collections.emptyList(),c,0);
                assertEquals(false,read(dropped,NEXT).get("improved"));
                var accepted=new EvolutionLoopR27.Member();accepted.spec=child;
                finish(cold,Collections.singletonList(accepted),c,0);
                assertEquals(true,read(cold,NEXT).get("improved"));
                assertEquals(false,read(cold,NEXT).get("formal"));
                assertNotNull(carry(reopened(cold),c,1));
            }
        }
        assertEquals(new HashSet<>(Arrays.asList("renewal_odds","route_mlp")),recovered);
    }
}
