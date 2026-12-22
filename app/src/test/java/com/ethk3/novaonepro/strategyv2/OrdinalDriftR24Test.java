package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.SuccessiveHalvingR27.*;

/** Constructed schedules prove routing, never forecasting performance. */
public final class OrdinalDriftR24Test {
    private static ReplayEvaluatorR27.Trace trace(EvalContextR27 c,boolean leftRank,boolean rightRank,boolean flat){
        int end=c.split.selectTo,from=c.split.selectFrom;
        var r=new ReplayEvaluatorR27.Trace(c.data.size(),c.split.trainFrom,end,1,1.);
        Arrays.fill(r.skipped,true);
        long[] ord=c.data.ordinals;long span=ord[end-1]-ord[from]+1;
        int[] counts=new int[4];
        for(int t=from;t<end;t++){
            if(!RankRepairR24.known(c.data,t,end))continue;
            int q=(int)(4*(ord[t]-ord[from])/span),k=counts[q]++;
            if(k>=200)continue;
            int take=62+(q&1),got=flat?23+(q&1):17+13*(q&1);
            int all=(q<2?leftRank:rightRank)?56+42*(q&1):74;
            r.act[t]=k<take;
            r.hit[t]=(byte)((k<take?k<got:k-take<all-got)?1:0);
            r.skipped[t]=false;r.pHit[t]=.31;r.pActual[t]=.1;
            r.u[t]=r.act[t]?r.hit[t]-.30:0;
            int actual=c.labels[t][0]-1;
            for(int j=0;j<3;j++)r.k3[3*t+j]=(byte)((actual+j+1-r.hit[t])%10);
        }
        for(int n:counts)assertTrue(n>=200);
        return r;
    }
    @Test public void fourElapsedPeriodsDetectWhatTwoEqualActionTotalsMiss(){
        var d=ReplayDatasetR27.synthetic(5000,18420,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var x=trace(c,false,false,false);var y=trace(c,true,true,false);
            assertArrayEquals(x.act,y.act);assertArrayEquals(x.u,y.u,0.);
            var a=ActionDriftR24.observe(c,x);var b=ActionDriftR24.observe(c,y);
            assertEquals(250,a.actions);assertEquals(94,a.hits);assertEquals(0,a.width);
            assertTrue(a.selection);assertFalse(a.ordering());assertTrue(b.ordering());assertFalse(b.selection);
            assertEquals(c.split.selectSize(),b.elapsed.span);
            assertEquals(47,b.elapsed.part[0].correct+b.elapsed.part[1].correct);
            assertEquals(47,b.older.correct+b.recent.correct);
            var text=new StringBuilder();ActionDriftR24.describe(text,b.values());
            assertTrue(text.toString().contains("出手覆盖")&&text.toString().contains("优先研究排序"));
            assertNull(ActionDriftR24.observe(c,trace(c,false,false,true)));
            var unsure=ActionDriftR24.observe(c,trace(c,true,false,false));
            assertFalse(unsure.selection);assertFalse(unsure.ordering());
            assertThrows(IllegalStateException.class,()->ActionDriftR24.verify(a.values(),c,y));
            x.act[c.split.selectFrom]=false;x.skipped[c.split.selectFrom]=true;
            assertNull(ActionDriftR24.observe(c,x));
        }
    }
    @Test public void gapsCountAsMissingNotAsHoldsAndChangedProvenanceCannotTravel(){
        var d=ReplayDatasetR27.synthetic(5000,53361,new int[]{2990,3410});
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var tr=trace(c,false,false,false);var a=ActionDriftR24.observe(c,tr);
            assertEquals(c.split.selectSize()+6,a.elapsed.span);
            assertEquals(c.split.selectSize(),Arrays.stream(a.elapsed.rows).sum());
            var original=a.values();var b=ActionDriftR24.read(original);
            assertEquals(800,Arrays.stream(b.elapsed.part).mapToInt(q->q.issued).sum());
            var wrong=new ArrayList<>(original);wrong.set(3,251);
            assertThrows(IllegalStateException.class,()->ActionDriftR24.read(wrong));
            var swapped=new ArrayList<>(original);swapped.set(6,"RANK");
            assertThrows(IllegalStateException.class,()->ActionDriftR24.read(swapped));
            var shifted=new ArrayList<>(original);shifted.set(1,a.elapsed.first+1);
            assertThrows(IllegalStateException.class,()->ActionDriftR24.verify(shifted,c,tr));
            tr.hit[c.split.selectTo-1]=1;tr.act[c.split.selectTo-1]=true;
            ActionDriftR24.verify(original,c,tr);
        }
    }
    @Test public void chooseDifferentRepairsWithoutTransferringSelectedHitsIntoFit(){
        var data=ReplayDatasetR27.synthetic(5000,51133,null);
        try(var cache=new FeatureCacheR27(data);var c=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            var p=base(.5);var q=base(.45);
            var result=new Result();
            result.retired.add(ActionDriftR24Test.entry(p,trace(c,false,false,false),"R0"));
            result.retired.add(ActionDriftR24Test.entry(q,trace(c,true,true,false),"R0"));
            var source=question(c,result);RuleStudyR24.nominate(source,result,c,0);
            var time=RuleStudyR24.carry(source,c,1,BUILD);var rank=EpisodeStudyR24.carry(source,c,1,BUILD);
            assertEquals(p.policyHash(),((Map<?,?>)time).get("hash"));
            assertEquals(q.policyHash(),((Map<?,?>)rank).get("parent"));
            var next=new LinkedHashMap<String,Object>();
            next.put(RuleStudyR24.PREVIOUS,time);next.put(EpisodeStudyR24.PREVIOUS,rank);
            assertThrows(IllegalStateException.class,()->RuleStudyR24.propose(c,1,budget(),next));
            assertThrows(IllegalStateException.class,()->EpisodeStudyR24.propose(c,1,6,budget(),next));
            assertTrue(result.survivors.isEmpty());
        }
    }
}
