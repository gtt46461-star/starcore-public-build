package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankDestinationR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.MatrixWarmR24Test.*;

public class ClockExchangeR24Test {
    static PolicySpecR27 base(){
        return RetiredQuestionR24Test.base(.25).withSelector(1,PolicySpecR27.Rule.SCORE_QUANTILE,0,.269,
                RetiredQuestionR24Test.base(.25).meta);
    }
    static PolicySpecR27 child(PolicySpecR27 p){
        return new PolicySpecR27(ClockExchangeR24.wrap(p,.25),p.position,p.rule,0,p.rate,1,false,0,0,p.meta);
    }
    static double[] forecast(PolicySpecR27 s,ReplayDatasetR27 d,double[] x,int[][] labels,int stop,Cut mode,Audit audit){
        double[] y=new double[K*d.size()];
        try(var reader=ScopedScoresR31.legacy(x)){RankDestinationR24.fill(s.ast,d,s.position,reader,labels,stop,y,mode,audit);}
        return y;
    }
    @Test public void changesOnlyTheChosenSetNeverTheCalendarEvenWithGapsAndOnlineBias(){
        int n=5700;
        var origin=new RankDestinationR24Test.Fixture(n,2770);
        var d=ReplayDatasetR27.synthetic(n,205,new int[]{1020,1797,2798,3580,4150,4831}).withDraws(origin.d.draws);
        var p=base();var s=child(p);var log=new Audit();
        var raw=forecast(s,d,origin.x,d.draws,n,Cut.FULL,log);
        // The public array overload deliberately rebuilds learned roots
        // from the dataset. Bind the two manufactured columns explicitly
        // here, as in the paired control evaluator. Real AST test below.
        ReplayEvaluatorR27.Trace a,b;
        try(var left=ScopedScoresR31.legacy(origin.x);var right=ScopedScoresR31.legacy(raw)){
            a=ReplayEvaluatorR27.runScopedR31(p,left,d,d.draws,.25,0,n);
            b=ReplayEvaluatorR27.runScopedR31(s,right,d,d.draws,1.,0,n);
        }
        List<Integer> pair=EpisodeStudyR24.paired(b,a,0,n);
        assertEquals(log.exchange.slots,pair.get(0)+pair.get(1));
        assertEquals(log.exchange.exchanged,(int)pair.get(1));
        assertTrue(log.exchange.carried[4]>0&&log.exchange.carried[5]>0&&log.active[6]==0);
        var clear=new Audit();
        forecast(s,d,origin.x,d.draws,n,Cut.NO_ARCHIVE,clear);
        assertTrue(clear.active[4]==0&&clear.active[5]==0);
        System.out.println("PROBE PAIRED_SYNTHETIC "+pair+" "+log.exchange.row(p.rate));
        assertTrue(pair.get(1)>0&&pair.get(2)>pair.get(3));
        assertTrue(log.exchange.path.changed>0&&log.exchange.path.trained>3000);
        b.act[n-3]=!a.act[n-3];
        assertThrows(IllegalStateException.class,()->EpisodeStudyR24.paired(b,a,0,n));
    }
    @Test public void realScorerUsesTheParentClockThroughDelayExpiryAndAShift(){
        int n=2150;
        var all=TriplePolicyR24Test.changes(n+1,0,800,-1,702);
        var d=subset(all,0,n,n-19,-1);var e=subset(all,0,n+1,n-19,-1);
        var p=base();var s=child(p);
        try(var warm=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var now=new FeatureCacheR27(slot(e))){
            warm.bind(d,before,"abi|c");
            ReplayEvaluatorR27.predictNext(s,before,1,warm);
            assertEquals(n,warm.stage(Long.MAX_VALUE,()->false));
            warm.bind(e,now,"abi|c");
            var a=ReplayEvaluatorR27.run(p,now,now.data.draws,.25,0,n+2);
            var b=ReplayEvaluatorR27.run(s,now,now.data.draws,1.,0,n+2);
            EpisodeStudyR24.paired(b,a,0,n+2);
            try(var reader=warm.input(s,now);var cold=evalRealtimeScopedR31(s.ast,now,1)){
                for(int i=0;i<(n+2)*K;i++)assertEquals(Double.doubleToLongBits(cold.at(i)),Double.doubleToLongBits(reader.at(i)));
            }
            assertEquals(n,stat(warm,"consumedRows"));
        }
    }
    @Test public void aHorizonCanLoseLeadershipWithoutAnyScheduleOrThresholdChange(){
        var log=new PathHorizonR24.Log();var h=new PathHorizonR24(log);
        double[] stay=new double[100],move=new double[100];int[] origin=new int[10],a=new int[10],b=new int[10];
        Arrays.fill(stay,.01);Arrays.fill(move,.01);
        for(int i=0;i<10;i++){
            stay[i*10+i]=.91;move[i*10+(i+1)%10]=.91;
            origin[i]=i;a[i]=i+1;b[i]=1+(i+1)%10;
        }
        double first=0,second=0;
        for(int t=0;t<320;t++){
            h.stage(0,stay,origin,0,10);h.stage(9,move,origin,0,1000);h.freeze();
            assertEquals(1.,h.weight(0)+h.weight(9),1.e-12);
            if(t==0)assertEquals(.5,h.weight(0),0.);
            if(t==149)first=h.weight(0);
            if(t==319)second=h.weight(9);
            h.learn(t<150?a:b);
        }
        System.out.println("PROBE SWITCH_SYNTHETIC before="+first+" after="+second+" relative="+(log.score-log.uniform));
        assertTrue(first>.65&&second>.65&&log.changed>0&&log.score>log.uniform);
        h.reset();
        h.stage(0,stay,origin,0,10);h.stage(9,move,origin,0,1000);h.freeze();
        assertEquals(.5,h.weight(0),0.);
    }
    @Test public void anUnseenLabelCannotTrainOrRepriceItsOwnProposal(){
        var f=new RankDestinationR24Test.Fixture(1111,702);
        var p=base();var s=child(p);var d=f.d;
        int[][] labels=d.draws.clone();
        int stop=1028;
        for(int t=stop-1;t<d.size();t++)labels[t]=null;
        var got=forecast(s,d,f.x,labels,stop,Cut.FULL,null);
        var original=forecast(s,d,f.x,d.draws,d.size(),Cut.FULL,null);
        for(int i=0;i<K*stop;i++)assertEquals(Double.doubleToLongBits(original[i]),Double.doubleToLongBits(got[i]));
        for(int i=K*stop;i<got.length;i++)assertTrue(Double.isNaN(got[i]));
        assertTrue(BirthGateR27.candidateContract(s).ok);
        var timed=s.withSelector(1,s.rule,0,.30,s.meta);
        assertFalse(BirthGateR27.candidateContract(timed).ok);
        assertFalse(BirthGateR27.candidateContract(s.withAst(op("rank",s.ast),s.meta)).ok);
        assertEquals(s.canonical(),PolicySpecR27.parse(s.fullJson()).canonical());
        assertThrows(IllegalArgumentException.class,()->type(op(ClockExchangeR24.NAME,1.,p.ast,constant(.5),constant(0.),constant(0.))));
    }
}
