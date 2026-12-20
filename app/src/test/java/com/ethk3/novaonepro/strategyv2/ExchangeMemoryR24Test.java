package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.K;
import static com.ethk3.novaonepro.strategyv2.OrbitMemoryR24.*;
import static com.ethk3.novaonepro.strategyv2.OrbitMemoryR24Test.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeMemoryR24.*;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.*;

/** Fixed mechanistic experiments. No ticket here can enter a live ledger. */
public class ExchangeMemoryR24Test {
    static void refuses(Runnable r){
        try{r.run();fail("invalid receipt");}catch(IllegalArgumentException expected){
            assertEquals("R24_ORBIT_PROGRAM",expected.getMessage());
        }
    }
    static Receipt present(int t,Random rng,boolean transport){
        var x=open(t,rng,transport);
        Arrays.fill(x.p,.1);
        return x;
    }
    static int[] rot(int shift){
        int[] a=new int[K];
        for(int i=0;i<K;i++)a[i]=(i+shift)%K;
        return a;
    }
    static void verify(Stamp s){
        for(int i=0;i<2*FIELDS+1;i++){
            validAssignment(Arrays.copyOfRange(s.vectors,i*WIDTH,(i+1)*WIDTH));
        }
        validAssignment(s.mix);
    }
    @Test public void countsMatchAnIndependentEnumerationAndScoreEachDrawOnce(){
        for(boolean moving:new boolean[]{false,true}){
            var rng=new Random(851);
            var log=new Log();
            var m=new ExchangeMemoryR24(2,Cut.FULL,log);
            int[][][] table=new int[FIELDS][K][K];
            for(int t=0;t<128;t++){
                int[] y=perm(rng);var x=present(t,rng,moving);
                x.issued=true;
                double[] before=m.weights();
                m.predict(x);
                var saved=x.exact.vectors.clone();var forecast=x.exact.mix.clone();
                verify(x.exact);
                int[] c=x.context,view=moving?c:rot(0);
                for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                    int u=view[i],v=view[j],cell=i*K+j;
                    assertEquals((1.+table[0][u][v])/(t+K),saved[cell],1.e-14);
                    assertEquals((1.+table[1][c[u]][v])/(t+K),saved[cell+WIDTH],1.e-14);
                    assertEquals((1.+table[2][u][c[v]])/(t+K),saved[cell+2*WIDTH],1.e-14);
                }
                double[] expected=new double[MODELS];
                double sum=0;
                for(int a=0;a<MODELS;a++){
                    double prior=a==BASE?.5:.5/(MODELS-1);
                    double value=((t+1.)*before[a]+prior)/(t+2.);
                    if(a>=WHOLE){
                        double product=1;
                        for(int i=0;i<K;i++)product*=K*saved[(a-WHOLE)*WIDTH+i*K+y[i]];
                        value*=StrictMath.pow(product,1./K);
                    }
                    expected[a]=value;sum+=value;
                }
                for(int i=0;i<K;i++){
                    int u=view[i],v=view[y[i]];
                    table[0][u][v]++;table[1][c[u]][v]++;table[2][u][c[v]]++;
                }
                int switches=log.changes;
                m.consume(x,y,t+1);
                assertEquals(t+1,m.samples(false));
                if(switches==log.changes&&switches==0)for(int i=0;i<MODELS;i++)assertEquals(expected[i]/sum,m.weights()[i],1e-13);
                assertArrayEquals(forecast,x.exact.mix,0);
                assertArrayEquals(saved,x.exact.vectors,0);
            }
            assertEquals(128,log.deposits);assertEquals(127,log.lossRows);
            assertEquals(log.lossRows*StrictMath.log(K),log.rawLoss,1e-10);
            assertTrue(log.comparisons>0);
        }
    }

    @Test public void invalidEarlyRepeatedCrossedAndNonPermutationReceiptsLeaveNoEffect(){
        var m=new ExchangeMemoryR24(1,Cut.FULL,new Log());
        var other=new ExchangeMemoryR24(1,Cut.FULL,null);Random r=new Random(1171);
        var x=present(0,r,true);int[] y=perm(r);
        refuses(()->m.consume(x,y,1));
        m.predict(x);double[] before=m.weights();
        refuses(()->m.consume(x,y,0));refuses(()->other.consume(x,y,1));
        refuses(()->m.consume(x,new int[K],1));refuses(()->m.consume(x,new int[0],1));
        int[] invalid=y.clone();invalid[2]+=K;refuses(()->m.consume(x,invalid,1));
        refuses(()->m.predict(x));refuses(()->m.predict(present(0,r,true)));
        assertArrayEquals(before,m.weights(),0);assertEquals(0,m.samples(false));
        m.consume(x,y,1);
        refuses(()->m.consume(x,y,2));refuses(()->m.predict(x));
        assertEquals(1,m.samples(false));assertEquals(0,other.samples(false));
    }

    @Test public void adaptiveBlocksRespectActualArrivalOrderAndDoNotRelearnExpiredLosses(){
        var rng=new Random(223);
        var log=new Log();var m=new ExchangeMemoryR24(1,Cut.FULL,log);
        // Hold out an early ticket until after the regime changes.
        var first=present(0,rng,false);m.predict(first);
        for(int i=1;i<=64;i++){
            var x=present(i,rng,false);m.predict(x);
            m.consume(x,rot(i<=32?1:6),i+1);
        }
        assertEquals(33,m.since());assertEquals(32,m.samples(true));
        assertEquals(64,m.samples(false));assertEquals(1,log.changes);
        assertEquals(65,log.last);
        double[] before=m.weights();m.consume(first,rot(1),65);
        assertEquals(1,log.old);assertArrayEquals(before,m.weights(),0);
        assertEquals(32,m.samples(true));assertEquals(65,m.samples(false));
        for(int i=66;i<=89;i++){
            var x=present(i,rng,false);m.predict(x);
            m.consume(x,rot(6),i+1);
        }
        var current=present(90,rng,false);m.predict(current);
        assertTrue(current.exact.mix[6]>.7);
        assertTrue(current.exact.mix[6]>current.exact.vectors[6]);
        // The two adjacent blocks in settlement order overlap in issue order.
        // No temporal comparison is permissible at this boundary.
        log=new Log();m=new ExchangeMemoryR24(1,Cut.FULL,log);
        var rows=new Receipt[8];
        for(int j=0;j<8;j++){rows[j]=present(j,rng,false);m.predict(rows[j]);}
        for(int j:new int[]{0,2,4,6,1,3,5,7})m.consume(rows[j],rot(3*(j%2)),8);
        assertEquals(1,log.ambiguous);assertEquals(0,log.changes);assertEquals(-1,m.since());
        assertEquals(8,m.samples(false));assertEquals(8,m.samples(true));
    }

    @Test public void recentAblationUsesIssueAgesIncludingAfterOutOfOrderReceipts(){
        var rng=new Random(889);var m=new ExchangeMemoryR24(1,Cut.RECENT,null);
        var early=present(0,rng,false);m.predict(early);
        for(int i=1;i<=101;i++){
            var x=present(i,rng,false);m.predict(x);
            m.consume(x,rot(2),i+1);
            if(i==80)m.consume(early,rot(5),i+1);
            assertEquals(Math.min(SHORT,i),m.samples(false));
        }
        var after=present(192,rng,false);m.predict(after);
        assertEquals(0,m.samples(false));assertFalse(after.exact.available);
        validAssignment(after.exact.mix);
    }
    @Test public void threeIndependentPredictorsMatchSharedCalculationThroughGapsAndLateAnswers(){
        for(String channel:Arrays.asList(MOMENTS,MOVING)){
            for(var d:new ReplayDatasetR27[]{ReceiptMatrixR24Test.mixed(1724,950,-1,83761),planted(1232)}){
                for(int target:new int[]{1,7}){
                    var branch=branch(channel);int n=d.size()-12;
                    double[][] batch=new double[3][d.size()*K];
                    panel(branch,d,target,d.draws,n,batch[0],batch[1],batch[2]);
                    int j=0;
                    for(Cut c:Arrays.asList(Cut.LEGACY_BANK,Cut.NO_SEGMENT,Cut.NO_AXES)){
                        double[] own=new double[d.size()*K];
                        fill(branch,d,target,d.draws,n,own,c,null);
                        assertArrayEquals(c.toString(),own,batch[j++],0);
                    }
                    refuses(()->panel(branch,d,target,d.draws,n,batch[1],batch[1],batch[2]));
                }
            }
        }
    }
    @Test public void arbitraryNumberMappingsDoNotProduceHighConfidenceOnTheNull(){
        for(String channel:Arrays.asList(MOMENTS,MOVING)){
            var d=ReplayDatasetR27.synthetic(2400,41215,null);var log=new Audit();
            var q=run(d,channel,Cut.FULL,log);
            var base=run(d,channel,Cut.LEGACY_BANK,null);
            double model=BondForecastR24Test.loss(q,600,d.size(),d.draws);
            double old=BondForecastR24Test.loss(base,600,d.size(),d.draws);
            assertTrue(log.exact.lossRows>2000);
            assertTrue(model+" vs "+old,Math.abs(model-StrictMath.log(K))<.03&&model<old);
            assertTrue(log.exact.loss<log.exact.rawLoss);
        }
    }
}
