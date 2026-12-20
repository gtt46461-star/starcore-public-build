package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;

/**
 * Conditional likelihood on a complete orbit of swaps (order two)
 * or cyclic assignments (order three). The unordered outcomes are
 * fixed within each experiment. It is impossible to score by learning
 * a marginal preference for the numbers or positions in that set.
 *
 * Each receipt has total weight one. The 45 swaps and 120 cycles are
 * correlated counterfactuals, never additional draw observations.
 */
final class AllocationLossR24 {
    static final int D=5;
    final double[] gradient=new double[D],information=new double[D*D];
    final double[] first=new double[D],second=new double[D];
    double gain,weight;
    int terms;
    static void checkPermutation(int[] labels){
        int seen=0;
        if(labels==null||labels.length!=N)throw new IllegalArgumentException("R24_ASSIGNMENT_WIDTH");
        for(int v:labels){
            if(v<=0||v>N||(seen&1<<(v-1))!=0)throw new IllegalArgumentException("R24_ASSIGNMENT_LABEL");
            seen|=1<<(v-1);
        }
    }
    // Logits of the two wrong arrangements relative to the recorded one.
    private void accumulate(int n,double u,double v,boolean triple){
        double high=Math.max(0.,Math.max(u,triple?v:0.));
        double a=StrictMath.exp(u-high),b=triple?StrictMath.exp(v-high):0.;
        double z=StrictMath.exp(-high)+a+b;
        a/=z;b/=z;
        gain+=weight*(StrictMath.log(triple?3.:2.)-high-StrictMath.log(z));terms++;
        for(int j=0;j<n;j++){
            double x=first[j],y=second[j];
            double mean=a*x+b*y;
            gradient[j]-=weight*mean;
            for(int k=0;k<=j;k++){
                double i=first[k],h=second[k];
                information[j*D+k]+=weight*(a*x*i+b*y*h-mean*(a*i+b*h));
            }
        }
    }
    static double swap(double[] m,int a,int b,int x,int y){
        return m[a+y]-m[a+x]+m[b+x]-m[b+y];
    }
    static double rotation(double[] m,int a,int b,int c,int x,int y,int z){
        return m[a+y]-m[a+x]+m[b+z]-m[b+y]+m[c+x]-m[c+z];
    }
    void observe(double[][] fields,int n,double[] score,int[] label,boolean triple){
        checkPermutation(label);
        if(n<1||n>D)throw new IllegalArgumentException("R24_ASSIGNMENT_RANK");
        Arrays.fill(gradient,0.);Arrays.fill(information,0.);
        Arrays.fill(second,0.);terms=0;gain=0.;weight=1./(triple?120:45);
        for(int i=0;i<N;i++)for(int j=i+1;j<N;j++){
            int a=N*i,b=N*j,x=label[i]-1,y=label[j]-1;
            if(!triple){
                for(int k=0;k<n;k++)first[k]=swap(fields[k],a,b,x,y);
                accumulate(n,swap(score,a,b,x,y),0.,false);
                continue;
            }
            for(int l=j+1;l<N;l++){
                int c=N*l,z=label[l]-1;
                for(int k=0;k<n;k++){
                    first[k]=rotation(fields[k],a,b,c,x,y,z);
                    second[k]=rotation(fields[k],a,c,b,x,z,y);
                }
                accumulate(n,rotation(score,a,b,c,x,y,z),rotation(score,a,c,b,x,z,y),true);
            }
        }
        if(terms!=(triple?120:45)||!Double.isFinite(gain))throw new IllegalStateException("R24_ALLOCATION_LOSS");
        for(int i=1;i<n;i++)for(int j=0;j<i;j++)information[D*j+i]=information[D*i+j];
    }
}
