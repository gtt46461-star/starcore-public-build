package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;

public final class RemapTensorR24Test {
    static long exact(long[] w){
        long[] dp=new long[1<<K];
        Arrays.fill(dp,Long.MIN_VALUE);dp[0]=0;
        for(int mask=0;mask<dp.length;mask++){
            int i=Integer.bitCount(mask);
            for(int j=0;j<K;j++)if((mask&(1<<j))==0){
                int next=mask|(1<<j);
                dp[next]=Math.max(dp[next],dp[mask]+w[i*K+j]);
            }
        }
        return dp[dp.length-1];
    }
    @Test public void exactDualCertificateMatchesIndependentSubsetEnumeration(){
        var rng=new Random(6594);
        var solver=new AssignmentMapR24();
        long[] w=new long[CELLS];int[] map=new int[K];
        for(int sample=0;sample<80;sample++){
            for(int i=0;i<w.length;i++)w[i]=(long)(rng.nextInt(sample+1)-sample/2)*100000000003L;
            long optimum=exact(w);
            assertEquals(optimum,solver.maximize(w,map));
            long total=0;int used=0;
            for(int i=0;i<K;i++){
                total+=w[i*K+map[i]];used|=1<<map[i];
                if(sample==0)assertEquals(i,map[i]);
            }
            assertEquals((1<<K)-1,used);assertEquals(total,optimum);
        }
        w[0]=Long.MIN_VALUE;
        assertThrows(IllegalArgumentException.class,()->solver.maximize(w,map));
    }
    static void shuffle(Random r,int[] a){
        identity(a);
        for(int k=K-1;k>0;k--){
            int j=r.nextInt(k+1),v=a[k];a[k]=a[j];a[j]=v;
        }
    }
    static Frame frame(Random r){
        var f=new Frame();shuffle(r,f.a);shuffle(r,f.b);identity(f.prior);f.complete();return f;
    }
    static int[] outcome(Frame f,int[] a,int[] b,boolean outer){
        int[] y=new int[K];
        for(int i=0;i<K;i++)
            y[i]=outer?b[f.b[f.a[a[i]]]]:f.b[a[f.a[i]]];
        return y;
    }
    static double[][] distribution(RemapTensorR24 tensor,Frame f){
        var matrix=new double[K][K];
        double[] cols=new double[K];
        for(int i=0;i<K;i++){
            tensor.distribution(f,i,matrix[i],0);
            double total=0;
            for(int j=0;j<K;j++){
                double p=matrix[i][j];
                assertTrue(p>=0&&p<=1.);
                assertEquals(p,tensor.probability(f,i,j),0.);
                cols[j]+=p;total+=p;
            }
            assertEquals(1.,total,2.e-14);
        }
        for(double x:cols)assertEquals(1.,x,2.e-14);
        return matrix;
    }
    @Test public void hiddenPermutationsAreRecoveredOutOfSampleAndTheirPlacementMatters(){
        for(boolean outer:new boolean[]{false,true}){
            var r=new Random(73908L);
            int[] a=new int[K],b=new int[K];shuffle(r,a);shuffle(r,b);
            var fit=new RemapTensorR24(outer,true,true,true);
            var wrong=new RemapTensorR24(!outer,true,true,true);
            int[] initial=fit.mapping(true);
            for(int i=0;i<400;i++){
                var f=frame(r);int[] y=outcome(f,a,b,outer);
                fit.observe(f,y);wrong.observe(f,y);
                fit.refresh();wrong.refresh();
            }
            fit.refit();wrong.refit();
            if(outer){
                assertArrayEquals(a,fit.mapping(true));assertArrayEquals(b,fit.mapping(false));
                assertTrue(fit.objective()>0);assertTrue(fit.edits>0);
            }
            double held=0.,opposite=0.;
            for(int t=0;t<100;t++){
                var f=frame(r);int[] y=outcome(f,a,b,outer);
                var p=distribution(fit,f);var q=distribution(wrong,f);
                for(int j=0;j<K;j++){held+=p[j][y[j]];opposite+=q[j][y[j]];}
            }
            assertTrue(held>940.);assertTrue(opposite<200.);
            assertEquals(400,fit.n);fit.clear();assertEquals(0,fit.samples());
            assertArrayEquals(initial,fit.mapping(true));
            for(double[] v:distribution(fit,frame(r)))for(double x:v)assertEquals(.1,x,1.e-12);
        }
    }
    @Test public void constantMotionCannotEstablishInteractionAtEitherEnd(){
        var fit=new RemapTensorR24(true,true,true,true);
        var r=new Random(351);
        for(int i=0;i<100;i++){
            var f=frame(r);
            fit.observe(f,new int[]{5,3,8,2,0,1,7,9,4,6});
            fit.refresh();assertEquals(0L,fit.objective());
        }
        assertEquals(0,fit.edits);
        var q=new int[K];identity(q);
        assertArrayEquals(q,fit.mapping(true));assertArrayEquals(q,fit.mapping(false));
    }
    @Test public void operatorsRejectAliasesAndUnrepresentableWords(){
        assertTrue(valid(OUTER,push(3,4),1));
        assertFalse(valid(OUTER,3,push(4,1)));
        assertTrue(valid(INNER,3,push(4,1)));
        assertFalse(valid(OUTER,3,67));
        assertTrue(valid(INNER,3,67));
        for(int w:new int[]{-1,0,64,128,1<<28,push(1,65),push(66,2),63})
            assertFalse(valid(w));
        int last=0;
        for(int j=1;j<64;j++){
            assertTrue(lag(j)>last);
            assertEquals(lag(j),lag(j|64));
            assertEquals(lag(j)<10000,valid(j));last=lag(j);
        }
        assertEquals("+1,-2|+1",text(push(7,67),7,true));
        assertEquals("+7,-3|+7",text(push(7,67),7,false));
        assertThrows(IllegalArgumentException.class,()->push(1,64));
        assertThrows(IllegalArgumentException.class,()->order(new int[10],new int[10]));
    }
}
