package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationShapeR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationLossR24.D;
import static com.ethk3.novaonepro.strategyv2.AllocationPolicyR24.*;

public final class AllocationShapeR24Test {
    static double[][] fields(){
        var m=new double[D][CELLS];
        for(int k=0;k<D;k++){
            int p=22*k;
            m[k][p]=m[k][p+11]=5.;
            m[k][p+10]=m[k][p+1]=-5.;
        }
        return m;
    }
    static int[] assignment(boolean left,boolean right){
        return new int[]{left?2:1,left?1:2,right?4:3,right?3:4,5,6,7,8,9,10};
    }
    @Test public void wholeResponsesHaveTheClaimedScaleAndEverySwapUsesTheSameObservation(){
        // Only the first four rows can contribute. Each ordered four
        // occurs exactly 6! times in the full 10! assignments.
        var m=fields();var aggregate=new Sums();var scratch=new double[D];
        var energy=new double[CELLS];var loss=new AllocationLossR24();
        int[] order=new int[N];
        for(int i=1;i<=N;i++)for(int j=1;j<=N;j++)if(i!=j)
            for(int a=1;a<=N;a++)if(a!=i&&a!=j)for(int b=1;b<=N;b++)if(b!=i&&b!=j&&b!=a){
                order[0]=i;order[1]=j;order[2]=a;order[3]=b;
                int cursor=4;
                for(int x=1;x<=N;x++)if(x!=i&&x!=j&&x!=a&&x!=b)order[cursor++]=x;
                aggregate.observe(m,2,order,scratch);
                for(int p=1;p<=2;p++){
                    loss.observe(m,2,energy,order,p==2);
                    assertEquals(p==1?45:120,loss.terms);
                    for(int k=0;k<2;k++){
                        double raw=AllocationWordR24.assigned(m[k],order);
                        assertEquals(p*raw/(N-1.),loss.gradient[k],1.e-12);
                        assertEquals(raw*.3,scratch[k],1.e-11);
                    }
                }
            }
        for(int j=0;j<2;j++){
            assertEquals(5040,aggregate.seen[j]);
            assertEquals(0.,aggregate.sum[j],1.e-10);
            assertEquals(5040.,aggregate.norm[j],1.e-10);
            for(int i=0;i<=j;i++)assertEquals(0.,aggregate.sum[edge(j,i)],1.e-10);
        }
    }
    @Test public void aPureDependencyBreakAppearsEvenWhenEveryFirstMomentAndVarianceRemainUnchanged(){
        var rows=fields();var loss=new AllocationLossR24();double[] beta=new double[D];
        for(boolean change:new boolean[]{false,true}){
            var h=new AllocationHistoryR24();
            for(int t=0;t<1024;t++){
                boolean left=t%2==0,right=left^(change&&t>=512);
                h.accept(loss,2,beta,rows,assignment(left,right));
            }
            h.fit(2,false,false);
            assertEquals(0,h.start);
            h.fit(2,false,true);
            assertEquals(0,h.start);
            assertEquals(change?edge(1,0):-1,h.change.term);
            // The next observation can score a challenge but cannot
            // prove a change in isolation.
            h.accept(loss,2,beta,rows,assignment(false,change));
            h.fit(2,false,true);assertEquals(0,h.start);
            h.accept(loss,2,beta,rows,assignment(true,!change));
            h.fit(2,false,true);
            assertEquals(change?512:0,h.start);
            assertEquals(change?1:0,h.change.dependence);
            assertEquals(1026,h.receipts());
            for(int j=0;j<256;j++){
                h.accept(loss,2,beta,rows,assignment(false,change));
                h.fit(2,false,true);
                assertTrue(h.start>=(change?512:0));
            }
        }
    }
    @Test public void supportBelongsToTheExactCoordinateAndToTheSelectedSuffix(){
        var h=new AllocationHistoryR24();var loss=new AllocationLossR24();
        var terms=fields();
        for(int i=0;i<512;i++)h.accept(loss,D,new double[D],terms,assignment(i>=256,i%2==0));
        h.fit(D,false,true);
        assertEquals(0,h.start);assertEquals(0,h.change.term);
        for(int i=512;i<514;i++)h.accept(loss,D,new double[D],terms,assignment(true,i%2==0));
        h.fit(D,false,true);
        assertEquals(256,h.start);assertEquals(258,h.selected);
        var beta=new double[]{.4,.3,.4,-.3,.4};
        h.shape.restrict(beta,D);
        assertEquals(0.,beta[0],0.);assertEquals(0.,beta[1],0.);
        assertTrue(beta[2]>.39);assertEquals(0.,beta[3],0.);
        assertEquals(2,h.shape.supported);
        h.discardFrom(2);h.refit(2);
        Arrays.fill(beta,.1);h.shape.restrict(beta,D);
        assertArrayEquals(new double[D],beta,0.);
        h.reset();h.fit(D,false,true);
        Arrays.fill(beta,.2);h.shape.restrict(beta,D);
        assertArrayEquals(new double[D],beta,0.);
    }
    @Test public void olderTicketsCannotConfirmANewerBoundaryAndAFailedProposalCannotTrimThePrefix(){
        var h=new AllocationHistoryR24();var loss=new AllocationLossR24();
        var x=fields();double[] beta=new double[D];
        for(int i=0;i<256;i++)h.accept(loss,2,beta,x,assignment(i>=128,false),i);
        h.fit(2,false,true,290);
        assertEquals(0,h.change.term);
        for(int t=280;t<290;t++)h.accept(loss,2,beta,x,assignment(true,false),t);
        assertEquals(0,h.change.compared);assertEquals(0,h.change.accepted);
        h.accept(loss,2,beta,x,assignment(false,false),290);
        h.accept(loss,2,beta,x,assignment(false,false),291);
        assertEquals(1,h.change.rejected);assertEquals(0,h.change.accepted);
        assertEquals(-1,h.change.term);
        h.fit(2,false,true,292);assertEquals(0,h.start);assertEquals(268,h.selected);
        h.reset();assertEquals(-1,h.change.term);
        assertEquals(h.change.proposed,h.change.rejected+h.change.abandoned);
    }
    @Test public void assigningANewMeaningToADerivedTermVoidItsPendingBreak(){
        var trial=new AllocationBreakR24();
        var all=new AllocationHistoryR24.State();var recent=new AllocationHistoryR24.State();
        int product=edge(3,0);
        for(int j=0;j<8;j++){
            recent.size++;all.size+=2;
            recent.whole.add(product,1.);
            all.whole.add(product,1.);all.whole.add(product,-1.);
        }
        trial.propose(62,product,all,recent);
        trial.discardFrom(4);assertEquals(product,trial.term);
        trial.discardFrom(3);assertEquals(-1,trial.term);assertEquals(1,trial.abandoned);
    }
    @Test public void unusedOrMissingFieldsCannotManufactureEvidence(){
        var stats=new Sums();double[][] a=fields();
        Arrays.fill(a[2],0.);
        for(int j=0;j<30;j++)stats.observe(a,3,assignment(j%2==0,j%3==0),new double[D]);
        assertEquals(0,stats.seen[2]);
        for(int j=0;j<=2;j++)assertEquals(0,stats.seen[edge(2,j)]);
        var h=new Sums();h.plus(stats,1);h.plus(stats,-1);
        assertArrayEquals(new int[TERMS],h.seen);
        for(int j=0;j<TERMS;j++)assertEquals(0.,h.value(j),0.);
        stats.discardFrom(1);
        assertEquals(30,stats.seen[0]);assertEquals(30,stats.seen[edge(0,0)]);
        assertEquals(0,stats.seen[edge(1,0)]);
    }
}
