package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;

/**
 * Balanced third mixed difference of a ten-dimensional conditional law.
 * Sum sign(c) E[Y|c] / 8 cancels every response depending on only one
 * or two of the sensors, irrespective of unequal cell frequencies. A
 * missing cell is not filled from a prior. Use the independent, first-block
 * sampling variance of each conditional mean to shrink the direction.
 *
 * The cross-block statistic is a gain in balanced squared distance from
 * the zero interaction. It is NOT a count of profitable forecasts.
 */
final class TripleContrastR24 {
    static final int CELLS=8,BLOCKS=4;
    final int[][] support=new int[BLOCKS][CELLS];
    final int[][][] counts=new int[BLOCKS][CELLS][K*K];
    final int[] samples=new int[BLOCKS],moved=new int[BLOCKS];
    final int[] ready=new int[3];
    void observe(int fold,TripleRuleR24.Frame f,int[] y,boolean available){
        add(fold,f,y);
        if(available){
            ready[fold]++;
            if(fold==2)add(3,f,y);
        }
    }
    void add(int b,TripleRuleR24.Frame f,int[] y){
        int c=f.cell;
        int[] z=counts[b][c];
        samples[b]++;support[b][c]++;
        if(f.moved>0)moved[b]++;
        for(int p=0;p<K;p++)z[p*K+f.digit[y[p]-1]]++;
    }
    static double dot(double[] a,double[] b){
        double v=0.;
        for(int k=0;k<K;k++)v+=a[k]*b[k];
        return v;
    }
    static final class Fit {
        final double[][] delta=new double[BLOCKS][K];
        final double[] noise=new double[BLOCKS],effective=new double[BLOCKS],gain=new double[BLOCKS];
        final int[] smallest=new int[BLOCKS];
        final double[] direction=new double[K];
        double weight,norm;
        boolean solve(TripleContrastR24 panel,int p,boolean turn){
            require(p>=0&&p<K);
            for(int b=0;b<BLOCKS;b++){
                int min=Integer.MAX_VALUE;
                for(int n:panel.support[b])min=Math.min(min,n);
                smallest[b]=min;
                if(min<2||turn&&panel.moved[b]==0){
                    if(b<2)return false;
                    continue;
                }
                double factor=0.;
                for(int c=0;c<CELLS;c++){
                    int n=panel.support[b][c];
                    int[] z=panel.counts[b][c];
                    double sign=TripleFitR24.WALSH[c][7]/8.,sq=0.;
                    int total=0;
                    for(int k=0;k<K;k++){
                        int m=z[p*K+k];total+=m;
                        double q=m/(double)n;
                        sq+=q*q;delta[b][k]+=sign*q;
                    }
                    require(total==n);
                    factor+=1./n;noise[b]+=Math.max(0.,1.-sq)/(64.*(n-1));
                }
                effective[b]=64./factor;
                if(b==0){
                    norm=dot(delta[b],delta[b]);
                    if(!(norm>noise[0]))return false;
                    weight=1.-noise[0]/norm;
                    for(int k=0;k<K;k++)direction[k]=weight*delta[0][k];
                }
                gain[b]=2.*dot(direction,delta[b])-dot(direction,direction);
                require(Double.isFinite(gain[b]));
            }
            return gain[0]>0.&&gain[1]>0.;
        }
        boolean consistent(){
            return effective[2]>=2*K&&effective[3]>=2*K&&gain[2]>0.&&gain[3]>0.;
        }
    }
}
