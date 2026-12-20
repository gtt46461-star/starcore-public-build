package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.EpisodeRankR24.*;

public final class EpisodeRankR24Test {
    static double[] run(ReplayDatasetR27 d,double[] x,int[][] y,int to,Cut mode,Audit a){
        double[] out=new double[d.size()*10];
        try(var input=ScopedScoresR31.legacy(x)){
            fill(d,1,input,y,to,out,mode,a);
        }
        return out;
    }
    @Test public void canDiscoverDurationAndTransportWhenTheirEffectsAreIndependent(){
        int n=4000;
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(n,1227,null);
        for(boolean duration:new boolean[]{true,false}){
            var random=new StatsR27.SplitMix(8465);
            double[] input=new double[10*n];int[][] y=new int[n][];
            for(int t=0;t<n;t++){
                int k=0;
                for(int j=0;j<10;j++){
                    int digit=d.draws[t][j]-1;
                    input[10*t+digit]=10-j;
                    if(t>0&&y[t-1][0]==digit+1)k=j;
                }
                // The scores are an independently generated order. The
                // intervention uses either run length or movement of the
                // previously seen winner; neither state is supplied as input.
                int j=duration?(t%3==2?random.nextInt(3):3+random.nextInt(7))
                        :k<5?random.nextInt(3):7+random.nextInt(3);
                y[t]=d.draws[t].clone();y[t][0]=d.draws[t][j];y[t][j]=d.draws[t][0];
            }
            var a=new Audit();
            var full=run(d,input,y,n,Cut.FULL,a);
            var drop=run(d,input,y,n,duration?Cut.NO_DURATION:Cut.NO_TRANSPORT,null);
            int hits=BoundaryRankR24Test.matched(full,1800,n,y);
            int without=BoundaryRankR24Test.matched(drop,1800,n,y);
            assertTrue(duration+" "+hits+"/"+without,hits>without+200);
            assertEquals(n,a.issued);assertEquals(n-1,a.settled);
            assertTrue(a.transport>0&&a.duration>0&&a.loss<a.formulaLoss);
            if(duration)assertTrue(a.recovered>100);
        }
    }
    @Test public void delaysDoNotWriteIntoPastForecastsOrReuseExpiredOutcomes(){
        int n=961;var data=ReceiptMatrixR24Test.mixed(n,458,-1,112);
        var fixtures=new SwitchTreeR24Test.Fixture(n,12);
        var a=new Audit();double[] input=fixtures.a;
        var rows=run(data,input,data.draws,n,Cut.FULL,a);
        assertTrue(a.late>0&&a.expired>0&&a.restarts>0);
        int q=3+13*8;int[][] y=data.draws.clone();y[q]=y[q].clone();
        int k=y[q][0];y[q][0]=y[q][7];y[q][7]=k;
        assertArrayEquals(rows,run(data,input,y,n,Cut.FULL,null),0);
        int stop=301;
        for(int i=stop;i<n;i++)y[i]=null;
        var prefix=run(data,input,y,stop,Cut.FULL,null);
        assertArrayEquals(Arrays.copyOf(rows,10*stop),Arrays.copyOf(prefix,10*stop),0);
        for(int i=10*stop;i<prefix.length;i++)assertTrue(Double.isNaN(prefix[i]));
        assertFalse(Arrays.equals(rows,run(data,input,data.draws,n,Cut.FROZEN,null)));
    }
    @Test public void equalRankGroupsAreExchangeableAndNoMeanSignalDoesNotMintARanking(){
        int n=611;var data=ReplayDatasetR27.synthetic(n,12223,null);
        double[] x=new double[10*n];
        for(int t=1;t<n;t++)for(int i=0;i<10;i++)x[t*10+i]=i<6?.3:.2;
        var a=new Audit();double[] y=run(data,x,data.draws,n,Cut.FULL,a);
        assertEquals(1,a.skipped);assertTrue(a.tied>0);
        for(int i=0;i<10;i++)assertTrue(Double.isNaN(y[i]));
        for(int t=1;t<n;t++)for(int i=0;i<10;i++)assertEquals(y[t*10+(i<6?0:6)],y[t*10+i],0);
        assertThrows(IllegalArgumentException.class,()->type(op(OP,constant(1))));
        var p=SwitchStudyR24Test.seed(3).spec;var child=p.withAst(op(OP,p.ast),p.meta);
        assertTrue(FormulaIdentityR341.graphChangeR24(p,child));
        assertNotEquals(new FormulaMechanismR24(p).strategy,new FormulaMechanismR24(child).strategy);
        assertTrue(ReplayEvaluatorR27.nativeProbabilityR24(child.ast));
        assertTrue(CreationBudgetR31.costUnits(child,10)>WORK*10L);
    }
}
