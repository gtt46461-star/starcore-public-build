package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoundaryRankR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public final class BoundaryRankR24Test {
    static double[] run(ReplayDatasetR27 d,double[] left,double[] right,int[][] y,int end,Cut mode,Audit a){
        try(var x=ScopedScoresR31.legacy(left);var z=ScopedScoresR31.legacy(right)){
            double[] out=new double[d.size()*10];
            fill(d,1,x,z,y,end,out,mode,a);
            return out;
        }
    }
    static int matched(double[] rows,int first,int to,int[][] labels){
        double[] p=new double[10];int[] order=new int[10];
        int count=0;
        for(int t=first;t<to;t++){
            System.arraycopy(rows,10*t,p,0,10);
            assertEquals(1,Arrays.stream(p).sum(),1e-12);
            ReplayEvaluatorR27.top3(p,order);
            for(int j=0;j<3;j++)if(order[j]+1==labels[t][0])count++;
        }
        return count;
    }
    // The target changes from an initially buried band to the winner
    // of a different ranking. Both score vectors were constructed from
    // independent previous permutations, never the current target.
    @Test public void correctsMissesThenProtectsSelectionsOnANewRegime(){
        int length=2200;
        var d=ReplayDatasetR27.synthetic(length,12353,null);
        var b=ReplayDatasetR27.synthetic(length,71441,null);
        int[][] y=new int[length][];
        double[] x=new double[length*10],z=x.clone();
        for(int t=0;t<length;t++){
            int prior=Math.max(0,t-1);
            int[] left=d.draws[prior],right=b.draws[prior];
            for(int k=0;k<10;k++){
                x[t*10+left[k]-1]=10-k;z[t*10+right[k]-1]=10-k;
            }
            int actual=t<1100?left[3+t%3]:right[0];int[] r=y[t]=d.draws[t].clone();
            for(int j=0;j<10;j++)if(r[j]==actual){r[j]=r[0];r[0]=actual;break;}
        }
        var a=new Audit();
        double[] all=run(d,x,z,y,length,Cut.FULL,a);
        double[] frozen=run(d,x,z,y,length,Cut.FROZEN,null);
        double[] noSwap=run(d,x,z,y,length,Cut.NO_SWAP,null);
        assertEquals(length-1,a.settled);assertEquals(length-1,a.challenge+a.defend);
        assertTrue(a.challenge>0&&a.defend>0&&a.movement>1);
        assertFalse(Arrays.equals(all,noSwap));
        int initial=matched(all,220,1100,y),after=matched(all,1320,length,y);
        assertTrue("initial "+initial,initial>=765);assertTrue("after "+after,after>=765);
        assertTrue(matched(frozen,1320,length,y)<400);
    }
    @Test public void scopeUsesOnlyRevealedResultsAndWithholdsMissingFeatures(){
        int n=620;
        var d=ReceiptMatrixR24Test.mixed(n,458,-1,112);
        var f=new SwitchTreeR24Test.Fixture(n,1);
        Arrays.fill(f.a,1800,1900,Double.NaN);
        Arrays.fill(f.b,1830,1980,Double.NaN);
        var audit=new Audit();double[] x=run(d,f.a,f.b,d.draws,n,Cut.FULL,audit);
        assertEquals(n-7,audit.issued);assertEquals(7,audit.skipped);
        assertEquals(3,audit.onlyRight);assertEquals(8,audit.onlyLeft);
        assertEquals(1,audit.cleared);assertTrue(audit.expired>0&&audit.late>0);
        int q=3+13*8;
        int[][] y=d.draws.clone();y[q]=y[q].clone();
        int k=y[q][0];y[q][0]=y[q][7];y[q][7]=k;
        double[] changed=run(d,f.a,f.b,y,n,Cut.FULL,null);
        // This label did not arrive until after expiry. It cannot be
        // applied to another issue that reused the same ring entry.
        assertArrayEquals(x,changed,0);
        int end=334;
        double[] prefix=run(d,f.a,f.b,d.draws,end,Cut.FULL,null);
        assertArrayEquals(Arrays.copyOf(x,end*10),Arrays.copyOf(prefix,end*10),0);
        for(int i=end*10;i<10*n;i++)assertTrue(Double.isNaN(prefix[i]));
    }
    @Test public void loggedPosteriorRetainsScaleInBirthReplayAndLivePrediction(){
        var d=ReplayDatasetR27.synthetic(1200,213,null);
        var p=SwitchStudyR24Test.seed(2).spec;
        var n=op(OP,leaf(ReceiptMatrixR24.TRANSITION,4),leaf(ReceiptMatrixR24.ORBIT,2));
        var s=p.withAst(n,p.meta);
        assertEquals(Type.PROB,type(n));assertTrue(BirthGateR27.candidateContract(s).ok);
        assertEquals(s.policyHash(),PolicySpecR27.parse(s.fullJson()).policyHash());
        assertTrue(s.canonical().contains("TARGET_POSITION_LOG_POSTERIOR_R24"));
        assertTrue(CreationBudgetR31.costUnits(s,1)>WORK+2*ReceiptMatrixR24.WORK);
        assertThrows(IllegalArgumentException.class,()->type(op(OP,n,constant(0))));
        try(var cache=new FeatureCacheR27(d)){
            var scores=ReplayEvaluatorR27.scores(s,cache);
            var trace=ReplayEvaluatorR27.run(s,cache,d.draws,1,0,d.size());
            var live=ReplayEvaluatorR27.predictNext(s,cache,1);
            assertFalse(trace.skipped[d.size()-1]);
            for(int i=0;i<10;i++){
                assertEquals(scores[10*(d.size()-1)+i],live[i],1e-12);
                assertEquals(trace.lastProbs[i],live[i],0);
            }
            assertTrue(new BirthGateR27(cache,d.size()).checkCandidate(s).ok);
        }
        double[] tiny=new double[10],raw=new double[10],out=new double[10];
        Arrays.fill(tiny,.1);tiny[1]+=.00001;tiny[2]-=.00001;
        assertTrue(ReplayEvaluatorR27.logitsR24(n,tiny,0,raw));
        ReplayEvaluatorR27.softmax(raw,1,null,out);assertArrayEquals(tiny,out,1.e-14);
        tiny[0]=.4;assertFalse(ReplayEvaluatorR27.logitsR24(n,tiny,0,raw));
        tiny[0]=-.1;assertFalse(ReplayEvaluatorR27.logitsR24(n,tiny,0,raw));
        assertTrue(ReplayEvaluatorR27.logitsR24(p.ast,tiny,0,raw));
        double[] old=new double[10];ReplayEvaluatorR27.standardize(tiny,0,old);
        assertArrayEquals(old,raw,0);
    }
}
