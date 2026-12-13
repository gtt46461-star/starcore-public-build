package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TemporalMatrixR24.*;
import static com.ethk3.novaonepro.strategyv2.PermutationLearnerR24.*;

/** Artificial falsification examples only. Every ten-row block in both
 * groups contains exactly the same permutations with the same multiplicities. */
public final class TemporalMatrixR24Test {
    private static final int[] RELABEL={6,3,10,1,4,5,2,8,9,7};
    static int[] relabel(int[] x){
        int[] out=new int[10];for(int j=0;j<10;j++)out[j]=RELABEL[x[j]-1];return out;
    }
    static int[][] latin(boolean ordered){
        int[][] data=new int[1800][10];
        int[] offsets={0,1,3,8,7,5,4,2,9,6};
        StatsR27.SplitMix rng=new StatsR27.SplitMix(72);
        for(int k=0;k<data.length;k+=10){
            if(!ordered)for(int i=9;i>0;i--){
                int j=rng.nextInt(i+1),tmp=offsets[i];offsets[i]=offsets[j];offsets[j]=tmp;
            }
            for(int i=0;i<10;i++)for(int j=0;j<10;j++)data[k+i][j]=(offsets[i]+j)%10+1;
        }
        return data;
    }
    @Test public void equalMarginalCountsDifferentDynamicsAndNumberBijection(){
        int[][] x=latin(true),noise=latin(false);
        for(int i=0;i<x.length;i+=10)for(int d=0;d<10;d++){
            int[] a=new int[11],b=new int[11];
            for(int j=i;j<i+10;j++){a[x[j][d]]++;b[noise[j][d]]++;}
            assertArrayEquals(a,b);for(int r=1;r<=10;r++)assertEquals(1,a[r]);
        }
        for(String law:new String[]{MATCH,PATH}){
            PermutationLearnerR24 a=new PermutationLearnerR24(law,1,2,Cut.FULL),
                    b=new PermutationLearnerR24(law,1,2,Cut.FULL),
                    c=new PermutationLearnerR24(law,1,2,Cut.FULL);
            double[] p=new double[10],q=new double[10],r=new double[10];
            double first=0,other=0,distance=0;
            for(int t=0;t<x.length;t++){
                if(t>=600){
                    a.copy(p,0);b.copy(q,0);c.copy(r,0);
                    for(int j=0;j<10;j++){
                        assertEquals(p[j],r[RELABEL[j]-1],0);
                        distance+=Math.abs(p[j]-q[j]);
                    }
                    first-=Math.log(p[x[t][0]-1]);other-=Math.log(q[noise[t][0]-1]);
                }
                a.reveal(x[t]);b.reveal(noise[t]);c.reveal(relabel(x[t]));
            }
            System.out.println("R24_LATIN_ORDER_CONTROL synthetic=true law="+law+" logLossOrdered="+first/1200+
                    " logLossShuffled="+other/1200+" distance="+distance/1200);
            assertTrue(distance>120);
            assertTrue(first+120<other);
        }
    }
    @Test public void everyDestinationAndSlotHasUnitMassAfterProjection(){
        ReplayDatasetR27 data=ReplayDatasetR27.synthetic(990,57819,null);
        PermutationLearnerR24[] all=new PermutationLearnerR24[10];
        for(int i=0;i<10;i++)all[i]=new PermutationLearnerR24(MATCH,i+1,5,Cut.FULL);
        double[] p=new double[10],columns=new double[10];
        for(int i=0;i<data.size();i++){
            Arrays.fill(columns,0);
            for(PermutationLearnerR24 m:all){
                m.reveal(data.draws[i]);if(i<12)continue;
                double sum=0;m.copy(p,0);
                for(int j=0;j<10;j++){columns[j]+=p[j];sum+=p[j];}
                assertEquals(1,sum,1e-12);
            }
            if(i>=12)for(double v:columns)assertEquals(1,v,1.0001e-7);
        }
    }

    @Test public void exactRollingCountsSwitchingWeightsResetAndFrozenHistory(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(1632,78235,null);
        for(String law:new String[]{MATCH,PATH}){
            int cells=MATCH.equals(law)?10:1,warm=cells==10?2:3;
            TemporalMatrixR24 table=new TemporalMatrixR24(law,2,7,Cut.FULL);
            int[] inv=new int[10];double drift=0,maxError=0;
            for(int t=0;t<d.size();t++){
                if(t==865)table.clear();
                int[] x=d.draws[t];table.reveal(x,inv,x[2]-1);
                for(int j=0;j<10;j++)inv[x[j]-1]=j;
                int span=t<865?t:t-865;
                int n=Math.max(0,span+1-warm);
                assertEquals(Math.min(32,n)*cells,table.samples(0));
                assertEquals(Math.min(128,n)*cells,table.samples(1));
                assertEquals(Math.min(512,n)*cells,table.samples(2));
                assertEquals(1,table.weight(0)+table.weight(1)+table.weight(2),1e-12);
                if(n<=32)assertEquals(1./3,table.weight(0),1e-12);
                drift+=Math.abs(table.weight(2)-1./3);
                maxError=Math.max(maxError,table.rawError());
                assertTrue(table.balanceError()<=1e-7);
            }
            if(cells==10)assertTrue(maxError>.01);
            assertTrue(drift>1);
            double[] p=new double[d.size()*10],q=p.clone();
            fill(d,law,3,8,Cut.FULL,p);fill(d,law,3,8,Cut.NO_SPAN_ADAPT,q);
            int diff=0;for(int j=2000;j<p.length;j++)if(Math.abs(p[j]-q[j])>1e-10)diff++;
            assertTrue(diff>d.size());
        }
    }

    @Test public void diagnosticFileIdentityReopensLegacyEventsAndRefusesInvalidNames(){
        String id=HashingSU1.text("legacy-writer");
        for(long t:new long[]{1,9,10,100001,1718888888888L,Long.MAX_VALUE})
            assertEquals(String.format(Locale.ROOT,"%019d-%s.evt",t,id),WriterHoldFaultsR31.eventFileNameR24(t,id));
        assertThrows(IllegalArgumentException.class,()->WriterHoldFaultsR31.eventFileNameR24(0,id));
        assertThrows(IllegalArgumentException.class,()->WriterHoldFaultsR31.eventFileNameR24(1,id.substring(1)));
    }
}
