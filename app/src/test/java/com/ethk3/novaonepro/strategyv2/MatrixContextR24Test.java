package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static org.junit.Assert.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24Test.run;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;

/** Controlled alternatives. No held real-world performance claim. */
public final class MatrixContextR24Test {
    // Independent calculation from the two raw, non-overlapping intervals.
    // Nothing from the target row reaches the argument of the law.
    static double[] movements(int[][] draws,int start,int end,boolean slope){
        double[] count=new double[K];
        for(int t=start+1;t<end;t++){
            int j=0;
            while(draws[t-1][j]!=draws[t][K-1])j++;
            count[j]+=slope?2*t-(start+end):1;
        }
        for(int j=0;j<K;j++){
            double n=end-start-1.;
            double x=slope?count[j]/Math.sqrt(n*(n*n-1.)/3.):(count[j]-n/K)/Math.sqrt(n);
            count[j]=x/(1.+Math.abs(x));
        }
        return count;
    }
    static int direction(int[][] draws,int t,boolean slope){
        double[] a=movements(draws,t-10,t,slope),b=movements(draws,t-100,t-10,slope);
        double z=0.,u=0.,v=0.;
        for(int j=0;j<K;j++){z+=a[j]*b[j];u+=a[j]*a[j];v+=b[j]*b[j];}
        if(u==0.||v==0.||Math.abs(z)/Math.sqrt(u*v)<=1.e-12)return 0;
        return z>0.?1:-1;
    }
    static ReplayDatasetR27 regime(int size,int batch,int change){return inputs(size,batch,change,true);}
    static ReplayDatasetR27 inputs(int size,int batch,int change,boolean slope){
        var d=changes(size,batch,size,-1,7191);
        Random rng=new Random(672913);
        int[][] draws=new int[size][K];
        for(int t=0;t<size;t++){
            int[] row=draws[t];
            for(int i=0;i<K;i++)row[i]=i+1;
            for(int i=K-1;i>0;i--){
                int j=rng.nextInt(i+1),v=row[i];row[i]=row[j];row[j]=v;
            }
            if(t<100)continue;
            boolean side=(direction(draws,t,slope)>0)^(t>=change);
            int previous=(side?1:6)+rng.nextInt(3);
            int v=draws[t-1][previous],where=0;
            while(row[where]!=v)where++;
            row[where]=row[K-1];row[K-1]=v;
        }
        return d.withDraws(draws);
    }
    @Test public void reinforcingLevelsProduceOnlyOneDirectionAndCannotLearnASpuriousFork(){
        var d=inputs(1920,0,1920,false);
        for(int t=100;t<d.size();t++)assertEquals(1,direction(d.draws,t,false));
        var a=new Audit();run(DEEP,d,d.size(),Cut.FULL,a);
        assertEquals(0,a.windows.recall.forks);
        assertEquals(0,a.windows.recall.used);
    }
    @Test public void crossWindowMatchesIndependentlyBuiltIntervals(){
        var d=regime(1920,0,1920);
        var path=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(d,d.size());
        for(int t=0;t<d.size();t++)path.release(t);
        var role=new MatrixScalesR24(9,d.size(),Cut.FULL,new MatrixScalesR24.Log());
        var model=new MatrixExpressionR24(MatrixProgramR24Test.series(DEEP,10,40).kids[0]);
        double[] base=new double[K];Arrays.fill(base,.1);
        int[] slots=new int[3];int mismatches=0;
        var p=new MatrixContextR24.Probes();
        int first=-1;
        for(int t=100;t<d.size();t++){
            assertTrue(model.read(path,t-1,-1));var expr=model.values[model.root];
            role.scales[0].prepare(role.scales[0].issue,path,t-1,expr,base,0);
            int expected=direction(d.draws,t,true);
            int y=0;while(d.draws[t-1][y]!=d.draws[t][9])y++;
            assertEquals(expected>0,y<=3);
            slots[expected+1]++;
            byte[] flag=new byte[MatrixContextR24.FIELDS];
            role.recall.geometry.encode(role.scales,path,t-1,100,expr,false,flag);
            if(flag[1]!=expected)mismatches++;
            int fork=p.update(flag,y,0);
            if(fork>=0&&first<0)first=fork;
        }
        System.out.println("PROBE DIRECTIONS "+Arrays.toString(slots)+" disagreements="+mismatches+" first="+first+" factor="+p.credit[1]);
        assertEquals(0,mismatches);
        assertTrue(slots[0]>=40&&slots[1]>0&&slots[2]>=40);assertEquals(1,first);
    }
    @Test public void discoveryRequiresNewLabelsAndCanRevisitAnOldState(){
        var d=regime(1920,0,1920);
        var a=new Audit();
        double[] actual=run(DEEP,d,d.size(),Cut.FULL,a);
        var r=a.windows.recall;
        System.out.println("PROBE CONTEXT SYNTHETIC labels="+r.paid+" branches="+r.forks+" returns="+r.returns+
                " selected="+Arrays.toString(r.chosen)+" won="+r.rescued+" lost="+r.harmed);
        assertTrue(r.fields[1]>0);
        assertTrue(r.returns>0&&r.chosen[MatrixRecallR24.CONDITIONAL]>0);
        assertTrue(r.rescued>r.harmed&&r.gain>0&&r.brier>0);
        assertEquals(0,r.historical);
        double[] off=run(DEEP,d,d.size(),Cut.NO_RECALL,new Audit());
        assertFalse(Arrays.equals(actual,off));
        var pooled=new Audit();
        run(DEEP,d,d.size(),Cut.ONE_CONTEXT,pooled);
        assertEquals(0,pooled.windows.recall.forks);
        assertEquals(0,pooled.windows.recall.chosen[MatrixRecallR24.CONDITIONAL]);
        var shortPrefix=new Audit();
        run(DEEP,d,100,Cut.FULL,shortPrefix);
        assertEquals(0,shortPrefix.windows.recall.tickets);
        assertArrayEquals(Arrays.copyOf(off,100*K),Arrays.copyOf(actual,100*K),0.);
        assertArrayEquals(Arrays.copyOf(actual,951*K),run(DEEP,d,951,Cut.FULL,new Audit()),0.);
        // Rename every symbol, leave the hidden slot dynamics intact.
        int[][] renamed=new int[d.size()][K];
        for(int t=0;t<d.size();t++)for(int k=0;k<K;k++)renamed[t][k]=K+1-d.draws[t][k];
        var repeat=new Audit();
        var reverse=run(DEEP,d.withDraws(renamed),d.size(),Cut.FULL,repeat);
        assertEquals(JsonR27.write(r.record()),JsonR27.write(repeat.windows.recall.record()));
        for(int i=0;i<d.size();i++)for(int k=0;k<K;k++)
            assertEquals(actual[K*i+k],reverse[K*i+K-1-k],0.);
    }
    @Test public void unseenReversalCannotChooseThePrecedingSetOrBeCalledAWin(){
        var d=regime(1920,0,1920);int split=1030;
        var reversed=regime(1920,0,split);
        var frozen=new Audit();var a=new Audit();
        var before=run(DEEP,d,d.size(),Cut.FULL,frozen);
        var after=run(DEEP,reversed,reversed.size(),Cut.FULL,a);
        int n=(split+1)*K;
        assertArrayEquals(Arrays.copyOf(before,n),Arrays.copyOf(after,n),0.);
        assertFalse(Arrays.equals(before,after));
        assertTrue(a.windows.recall.removed>0);
        assertTrue(a.windows.recall.harmed>0);
    }
    @Test public void historicalBatchTeachesStructureWithoutPayingAComparison(){
        var d=regime(1510,1220,1510);
        var a=new Audit();run(MEMORY,d,1221,Cut.FULL,a);
        var r=a.windows.recall;
        assertTrue(r.historical>0&&r.forks>0);
        assertEquals(0,r.paid+r.used+r.settled+r.harmed+r.rescued);
        for(int n:r.tests)assertEquals(0,n);
        var live=new Audit();run(MEMORY,d,d.size(),Cut.FULL,live);
        assertTrue(live.windows.recall.paid>0);
        assertEquals(r.historical,live.windows.recall.historical);
    }
    @Test public void tieOrConstantFieldCannotForkAndEachSplitPaysForBothSides(){
        var p=new MatrixContextR24.Probes();
        var flags=new byte[MatrixContextR24.FIELDS];
        var x=new double[D*K];var z=new double[D*K];
        assertEquals(0,MatrixContextR24.contrast(x,z,flags,0));
        for(int i=0;i<500;i++){
            flags[0]=1;flags[1]=i%2==0?(byte)-1:(byte)1;
            assertEquals(-1,p.update(flags,i%5,0));
        }
        var q=new MatrixContextR24.Probes();
        int fork=-1;
        for(int i=0;i<100&&fork<0;i++){
            flags[0]=i%2==0?(byte)-1:(byte)1;flags[1]=0;
            fork=q.update(flags,i%2,0);
            if(i<39)assertEquals(-1,fork);
        }
        assertEquals(0,fork);
    }
    @Test public void sparseAndDenseDuelAgreeIncludingRestartAndUpperBound(){
        var sparse=new RankDuelR24(310,true);var dense=new RankDuelR24(310);
        for(int trial=0;trial<2;trial++){
            sparse.clear();dense.clear();
            for(int t=0;t<310;t++){
                int answer=(t%9)==1?0:1;
                assertEquals(dense.pay(1,2,answer,true),sparse.pay(1,2,answer,true),0.);
            }
            assertThrows(IllegalArgumentException.class,()->sparse.pay(1,2,0,true));
        }
    }
    @Test public void neitherSharedHitsNorLossesCanActivateOrReviveAReplacement(){
        var t=new MatrixRecallR24.Trial(0);
        var a=new MatrixRecallR24.Log();
        // Two sets share the third slot. The challenger wins the first
        // decisions but forecasts the set probability poorly.
        for(int j=0;j<32;j++)t.pay(0,5,6,1,.5,-.02,a);
        assertTrue(t.gain>0.&&t.brier<0.);assertFalse(t.active);
        t.pay(0,5,6,2,.25,.9,a);assertTrue(t.brier>0.);
        assertFalse(t.active);assertEquals(Double.NEGATIVE_INFINITY,t.score(),0.);
        t.pay(0,5,6,0,-.1,-.01,a);assertFalse(t.active);
        t.pay(0,5,6,1,.5,.16,a);assertTrue(t.active);assertTrue(t.score()>0.);
        t.pay(0,5,6,2,-.5,-.8,a);assertFalse(t.active);
        t.pay(0,5,6,2,.25,.75,a);assertFalse(t.active);
        t.pay(0,5,6,1,.5,.2,a);assertTrue(t.active);
        t.pay(0,5,6,0,-15.,-.8,a);assertEquals(1,t.reset);assertFalse(t.active);
        assertEquals(0,t.votes.size);assertEquals(0.,t.gain,0.);
    }
}
