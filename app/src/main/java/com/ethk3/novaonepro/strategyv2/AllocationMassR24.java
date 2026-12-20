package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;

/**
 * Exact full-permutation normalization for a learned unary energy.
 * Prefix is a permanent of the used columns. A reverse differentiation
 * of that same polynomial yields all one hundred conditional marginals.
 * Both passes reuse fixed storage, without enumerating ten factorial
 * outcomes or treating positions as independent.
 */
final class AllocationMassR24 {
    private static final int SIZE=1<<N,ALL=SIZE-1;
    private final double[] prefix=new double[SIZE],suffix=new double[SIZE],weight=new double[CELLS];
    // Conditional marginals for one target with a derived component
    // removed. Expand all other rows first. Each size-nine coefficient
    // is then the permanent excluding exactly one digit. Static
    // normalization inside each row cancels in the final ratio.
    void single(double[] score,double[] out,int target,boolean separate){
        if(target<0||target>=N||score.length!=CELLS||out.length!=N||score==out)
            throw new IllegalArgumentException("R24_ALLOCATION_TARGET");
        int end=0;
        for(int k=0;k<N;k++){
            int begin=k*N;
            double high=score[begin];
            for(int j=1;j<N;j++)high=Math.max(high,score[begin+j]);
            for(int j=0;j<N;j++){
                double d=score[begin+j]-high;
                if(!(d>=-32.&&d<=0.))throw new IllegalArgumentException("R24_ASSIGNMENT_SCALE");
                if(k==target)out[j]=StrictMath.exp(d);
                else if(!separate)weight[end++]=StrictMath.exp(d);
            }
        }
        prefix[0]=1.;
        if(!separate)for(int used=1;used<ALL;used++){
            int row=N*(Integer.bitCount(used)-1);
            double total=0.;
            for(int bits=used;bits!=0;bits&=bits-1){
                int flag=bits&-bits;
                total+=weight[row+Integer.numberOfTrailingZeros(flag)]*prefix[used^flag];
            }
            prefix[used]=total;
        }
        double sum=0.;
        for(int j=0;j<N;j++){
            double p=out[j];
            sum+=out[j]=separate?p:p*prefix[ALL^(1<<j)];
        }
        if(!(sum>0.&&Double.isFinite(sum)))throw new IllegalStateException("R24_ALLOCATION_REDUCED_MASS");
        for(int j=0;j<N;j++)out[j]/=sum;
    }
    double infer(double[] score,double[] p,boolean separate){
        if(p.length!=CELLS||score.length!=CELLS||p==score)
            throw new IllegalArgumentException("R24_ASSIGNMENT_SHAPE");
        double scale=0.;
        for(int offset=0;offset<CELLS;offset+=N){
            double high=score[offset];
            for(int j=0;j<N;j++)high=Math.max(high,score[offset+j]);
            scale+=high;double z=0.;
            for(int j=offset;j<offset+N;j++){
                double d=score[j]-high;
                if(!(d>=-32.&&d<=0.))throw new IllegalArgumentException("R24_ASSIGNMENT_SCALE");
                z+=weight[j]=StrictMath.exp(d);
            }
            if(separate){
                scale+=StrictMath.log(z);
                for(int j=offset;j<offset+N;j++)p[j]=weight[j]/z;
            }
        }
        if(separate)return scale;
        prefix[0]=1.;
        for(int used=1;used<SIZE;used++){
            int offset=(Integer.bitCount(used)-1)*N;
            double total=0;
            for(int bits=used;bits!=0;bits&=bits-1){
                int mask=bits&-bits,j=Integer.numberOfTrailingZeros(mask);
                total+=prefix[used^mask]*weight[offset+j];
            }
            prefix[used]=total;
        }
        Arrays.fill(p,0.);
        Arrays.fill(suffix,0.);
        suffix[ALL]=1./prefix[ALL];
        for(int used=ALL;used>0;used--){
            int offset=(Integer.bitCount(used)-1)*N;
            for(int bits=used;bits!=0;bits&=bits-1){
                int mask=bits&-bits,j=offset+Integer.numberOfTrailingZeros(mask);
                double d=suffix[used]*weight[j];
                suffix[used^mask]+=d;
                p[j]+=d*prefix[used^mask];
            }
        }
        if(!(Math.abs(suffix[0]-1.)<1.e-10))throw new IllegalStateException("R24_ASSIGNMENT_MASS");
        return scale+StrictMath.log(prefix[ALL]);
    }
}
