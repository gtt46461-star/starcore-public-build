package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.GeneratorStudyR35.*;

/** Choose the random stream by the two operator names before making
 * a proposal. No future observations exist until after enrollment. */
@SuppressWarnings("unchecked")
public final class GeneratorStudy35Test {
    static final String SOURCE="HOST_BOUND";
    static final long SEED=80621;
    static final int START=1200;
    static CreationBudgetR31 budget(){return new CreationBudgetR31(23,8000000,2000000);}
    static IdeaFamilyR27.Context context(EvalContextR27 c,int g){
        var idea=new IdeaFamilyR27.Context();idea.evaluation=c;idea.generation=g;return idea;
    }
    static OperatorBudgetR24 generate(EvalContextR27 ctx,CreationBudgetR31 b,boolean enabled,int g){
        var weights=MutationOpsR27.defaultWeights();
        if(enabled)for(int n=0;n<3;n++)
            assertTrue(b.creditOperator("M_LEAF","p","c"+n,"controlled",.20,0.));
        return new OperatorBudgetR24(g,ctx.data.datasetHash,ctx.split.describe(),b,null,weights,null,false);
    }
    static Map<String,Object> cold(Map<String,Object> m){
        return (Map<String,Object>)JsonR27.parse(JsonR27.write(m));
    }
    static Map<String,Object> enrollFirst(CreationBudgetR31 b){return enrollAt(b,START,3,null);}
    static Map<String,Object> enrollAt(CreationBudgetR31 b,int size,int g,Map<String,Object> prior){
        var stats=new LinkedHashMap<String,Object>();
        if(prior!=null)stats.put(PRIOR,carry(prior));
        var data=ReplayDatasetR27.synthetic(size,SEED,null);
        try(var cache=new FeatureCacheR27(data);var c=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            var idea=context(c,g);var lottery=generate(c,b,true,g);
            long seed=1;
            while(seed<10000){
                if("M_SUBTREE".equals(MutationOpsR27.pick(MutationOpsR27.defaultWeights(),new StatsR27.SplitMix(seed)))
                        &&"M_LEAF".equals(MutationOpsR27.pick(lottery.probabilities,new StatsR27.SplitMix(seed))))break;
                seed++;
            }
            assertTrue(seed<10000);
            var parent=new PolicySpecR27(op("add",op("zscore",leaf("freq",1,32)),op("zscore",leaf("cross",2,1))),
                    1,PolicySpecR27.Rule.QUANTILE,0,.38,1,true,.01,.02,IdeaFamilyR27.meta("I04","ORIGINAL",2,4,"fixture"));
            var r=new StatsR27.SplitMix(seed);
            String op=lottery.pick(r);
            var child=MutationOpsR27.mutate(parent,op,r,idea,null);
            lottery.proposal(op,0,child,parent);lottery.publish(stats);
            long after=r.state;
            advance(stats,c,b,g,SOURCE,idea,lottery,new HoldoutLedgerR27(),Collections.singletonList(child));
            assertEquals(after,r.state);
            return cold(stats);
        }
    }
    static Map<String,Object> next(Map<String,Object> stats,int g,int rows,int[] gaps,long seed,HoldoutLedgerR27 ledger,CreationBudgetR31 b){
        var data=ReplayDatasetR27.synthetic(rows,seed,gaps);
        var now=new LinkedHashMap<String,Object>();
        now.put(PRIOR,carry(stats));
        try(var cache=new FeatureCacheR27(data);var ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            var draw=generate(ctx,b,false,g);
            advance(now,ctx,b,g,SOURCE,context(ctx,g),draw,ledger,Collections.emptyList());
            return cold(now);
        }
    }
    static Object status(Map<String,Object> stats){
        var state=reopen(stats.get(KEY));
        return state.containsKey("closed")?((Map<?,?>)state.get("closed")).get("status"):state.get("status");
    }
    static Map<String,Object> first(){
        var initial=enrollFirst(budget());
        var m=reopen(initial.get(KEY));
        assertEquals(m.toString(),"FROZEN",m.get("status"));
        var a=reopen(m.get("pending"));
        assertEquals(1000000L+START,a.get("from"));
        assertEquals(1000000L+START+N-1,a.get("through"));
        assertNotEquals(((Map<?,?>)a.get("baseline")).get("structure"),((Map<?,?>)a.get("adaptive")).get("structure"));
        return initial;
    }
    @Test public void fourFutureBlocksSurviveRestartAndAreNeverBookedTwice(){
        var start=first();var ledger=new HoldoutLedgerR27();
        var wait=next(start,4,START+N-1,null,SEED,ledger,budget());
        assertEquals("WAIT_FUTURE",status(wait));
        assertEquals(JsonR27.write(reopen(start.get(KEY)).get("pending")),JsonR27.write(reopen(wait.get(KEY)).get("pending")));
        var charged=budget();
        var scored=next(wait,5,START+N,null,SEED,ledger,charged);
        assertTrue(charged.spentThisGeneration()>0);
        var actual=(Map<?,?>)reopen(scored.get(KEY)).get("closed");
        assertEquals("RESTORE_FIXED",actual.get("decision"));
        assertEquals(false,actual.get("defaultChanged"));
        for(String name:Arrays.asList("versusFixed","versusParent")){
            var comparison=(Map<?,?>)actual.get(name);
            assertEquals(4,((List<?>)comparison.get("blocks")).size());
            assertEquals(256L,comparison.get("issues"));
            System.out.println("R35_GENERATOR_FUTURE "+name+" status="+actual.get("status")+
                    " gain="+comparison.get("gain")+" lower="+comparison.get("lower")+" cost="+actual.get("cost"));
        }
        var again=next(scored,6,START+N,null,SEED,ledger,budget());
        assertEquals("NO_DRAW",status(again));
        assertEquals(1L,reopen(again.get(KEY)).get("count"));
        assertEquals(reopen(scored.get(KEY)).get("head"),reopen(again.get(KEY)).get("head"));
        assertTrue(ledger.snapshot().isEmpty());
    }
    @Test public void noReuseNoBackfillNoNarrowerWindow(){
        var a=first();var ledger=new HoldoutLedgerR27();
        assertEquals("INCOMPLETE_OR_OUTSIDE_SELECT",status(next(a,4,START+N,new int[]{START+90},SEED,ledger,budget())));
        assertEquals("PREFIX_CHANGED",status(next(a,4,START+N,null,SEED+1,ledger,budget())));
        var tiny=new CreationBudgetR31(23,3,1);
        assertEquals("REPLAY_OVER_BUDGET",status(next(a,4,START+N,null,SEED,ledger,tiny)));
        assertEquals(0,tiny.spentThisGeneration());
        long block=SplitR27.blockOf(1000000L+START+N-1);
        ledger.lookControl(block,"used");
        assertEquals("PRIOR_CONFIRMATION",status(next(a,4,START+N,null,SEED,ledger,budget())));
        assertEquals(1,ledger.controlExposures(block));
    }
    @Test public void scheduleDriftIsFatalAndOverloadChargesNeitherArm(){
        var b=new CreationBudgetR31(23,300,150);
        assertEquals("OVER_BUDGET",status(enrollFirst(b)));
        assertEquals(0L,b.spentThisGeneration());
        var a=first();
        var trial=reopen(reopen(a.get(KEY)).get("pending"));
        trial.put("through",12L);
        assertThrows(IllegalStateException.class,()->carry(a));
    }

    @Test public void successiveNegativeBlocksDecayOnceThenRestoreExploration(){
        var one=first();
        var second=enrollAt(budget(),START+N,4,one);
        var s=reopen(second.get(KEY));
        assertEquals("FROZEN",s.get("status"));
        var open=reopen(s.get("pending"));
        assertEquals(1000000L+START+N,open.get("from"));
        assertEquals(1L,s.get("count"));
        var done=next(second,5,START+2*N,null,SEED,new HoldoutLedgerR27(),budget());
        assertEquals(2L,reopen(done.get(KEY)).get("count"));
        Object due=carry(done);
        assertTrue(restoreFixed(due,SOURCE,6));
        assertFalse(restoreFixed(due,SOURCE,7));
        assertFalse(restoreFixed(due,"OTHER",6));
        assertTrue(response(due,SOURCE,6).isEmpty());
        var reductions=response(due,SOURCE,7);
        assertEquals(Collections.singletonMap("M_LEAF",.5),reductions);
        assertEquals(reductions,response(due,SOURCE,8));
        assertTrue(response(due,SOURCE,9).isEmpty());
        assertTrue(response(due,"FOREIGN",7).isEmpty());
        var original=MutationOpsR27.defaultWeights();
        var plain=new OperatorBudgetR24(6,"d","s",budget(),null,original,null,false);
        var ledger=budget();
        for(int m=0;m<3;m++)assertTrue(ledger.creditOperator("M_CONST","parent","child"+m,"w",.25,0.));
        var request=OperatorBudgetR24.request(5,"d","s",100,45);
        var rollback=new OperatorBudgetR24(6,"d","s",ledger,null,original,request,false,
                response(due,SOURCE,6),restoreFixed(due,SOURCE,6));
        assertArrayEquals(plain.probabilities,rollback.probabilities,0.);
        assertEquals(Boolean.FALSE,rollback.record.get("responseApplied"));
        assertEquals(3,ledger.operatorSupport("M_CONST"));
        var feedback=new OperatorBudgetR24(7,"d","s",budget(),null,original,null,false,reductions,false);
        assertTrue(feedback.probabilities[2]<plain.probabilities[2]);
        OperatorBudgetR24Test.check(feedback);
        int different=0;
        var a=new StatsR27.SplitMix(277);var b=new StatsR27.SplitMix(277);
        for(int i=0;i<1024;i++)if(!plain.pick(a).equals(feedback.pick(b)))different++;
        assertEquals(a.state,b.state);assertTrue(different>0);
        System.out.println("R35_GENERATOR_RESTORE failures=2 changedDraws="+different+" sameSeed=277 trials=1024");
    }
}
