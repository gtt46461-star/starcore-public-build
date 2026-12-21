package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LagFactorsR24.*;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;
import static com.ethk3.novaonepro.strategyv2.LagCalendarR24.FEATURES;

public final class LagFactorsR24Test {
    static double loss(LagFactorsR24 fit,float[] x,int mask,int label,boolean linear){
        double[] t=new double[SNAPSHOT];fit.issue(x,0,t,0,linear);
        double total=-Math.log(t[label]);
        if((mask&(1<<label))!=0){
            double a=0.;for(int i=0;i<K;i++)if((mask&(1<<i))!=0)a+=t[i];
            total-=Math.log(t[label]/a);
        }
        return total;
    }
    @Test public void gradientAtIssueIncludesTheActualBoundaryAndSurvivesUnrelatedUpdates(){
        var f=new LagFactorsR24();var rng=new Random(71622);
        var x=new float[FEATURES*K];var tape=new double[SNAPSHOT];
        assertEquals(0,f.issue(x,0,tape,0,false));
        for(int k=0;k<x.length;k++)x[k]=rng.nextFloat()*2-1;
        for(boolean linear:new boolean[]{false,true}){
            for(int k=0;k<PARAMS;k++)f.w[k]=rng.nextGaussian()*.15;
            int mask=f.issue(x,0,tape,0,linear);
            assertEquals(2,Integer.bitCount(mask));
            for(int label:new int[]{f.rank[2],f.rank[3],f.rank[0]}){
                double[] weights=f.w.clone();
                f.differentiate(x,0,tape,0,mask,label,linear);
                double[] expected=f.gradient.clone();
                for(int k=0;k<PARAMS;k++){
                    double e=1.e-6;f.w[k]=weights[k]+e;
                    double plus=loss(f,x,mask,label,linear);
                    f.w[k]=weights[k]-e;
                    double minus=loss(f,x,mask,label,linear);f.w[k]=weights[k];
                    assertEquals("coefficient "+k,(plus-minus)/(2*e),expected[k],1.e-8);
                }
                for(int k=0;k<PARAMS;k++)f.w[k]=rng.nextGaussian()*.7;
                f.differentiate(x,0,tape,0,mask,label,linear);
                assertArrayEquals(expected,f.gradient,0.);
                System.arraycopy(weights,0,f.w,0,PARAMS);
            }
        }
    }
    @Test public void exchangingTwoDigitNamesCannotFavorEitherMemberOfABoundaryTie(){
        var f=new LagFactorsR24();f.w[0]=1.;
        var x=new float[FEATURES*K];
        for(int k=0;k<K;k++)x[k]=k;
        x[6]=x[7];x[5]=x[7];
        double[] note=new double[SNAPSHOT];
        int mask=f.issue(x,0,note,0,false);
        assertEquals((1<<5)|(1<<6)|(1<<7),mask);
        f.differentiate(x,0,note,0,mask,6,false);
        double[] atSix=f.gradient.clone();
        f.differentiate(x,0,note,0,mask,7,false);
        assertArrayEquals(atSix,f.gradient,1e-14);
    }
    @Test public void gatedProductsLearnXorWhenNoLinearMemberHasAnyMarginalSignal(){
        var nonlinear=new LagFactorsR24();var linear=new LagFactorsR24();
        var x=new float[FEATURES*K];var note=new double[SNAPSHOT];
        var rng=new Random(8571);int a=0,b=0;
        for(int t=0;t<1500;t++){
            // Two slots with matching signs, two with opposite signs
            // and six with no sign. The winning slot is randomized among
            // the two concordant slots and independent of each sign.
            int[] order=CircuitPolicyR24Test.shuffle(rng);
            Arrays.fill(x,0.f);
            for(int j=0;j<4;j++){
                x[K*3+order[j]]=j%2==0?1:-1;
                x[K*9+order[j]]=j==0||j==3?1:-1;
            }
            int y=order[rng.nextInt(2)];
            for(int i=0;i<2;i++){
                var m=i==0?nonlinear:linear;
                m.issue(x,0,note,0,i!=0);
                if(t>=1000&&(m.rank[0]==y||m.rank[1]==y)){
                    if(i==0)a++;else b++;
                }
                m.accept(x,0,note,0,0,y,i!=0);
            }
        }
        assertTrue(a+" vs "+b,a>=475&&a>b+120);
    }
}
