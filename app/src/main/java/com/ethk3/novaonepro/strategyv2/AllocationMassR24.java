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
    /** One immutable edge schedule for the finite ten-column lattice.
     * The score and prefix remain local to a reader. Keep mask order
     * and the original ascending order of removed columns, including
     * the last bit of each floating-point sum. */
    private static final class Schedule {
        static final int[] arc=new int[N*(SIZE/2)];
        static final int[] end=new int[SIZE];
        static {
            int j=0;
            for(int used=1;used<=ALL;used++){
                int row=N*(Integer.bitCount(used)-1);
                for(int bits=used;bits!=0;bits&=bits-1){
                    int flag=bits&-bits;
                    arc[j++]=((used^flag)<<7)|(row+Integer.numberOfTrailingZeros(flag));
                }
                end[used]=j;
            }
            if(j!=arc.length)throw new AssertionError("R24_ASSIGNMENT_ARCS");
        }
    }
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
        if(!separate){
            int[] arcs=Schedule.arc,ends=Schedule.end;
            int j=0;
            for(int used=1;used<ALL;used++){
                int stop=ends[used];
                double total=0.;
                do{
                    int arc=arcs[j++];
                    total+=weight[arc&127]*prefix[arc>>>7];
                }while(j<stop);
                prefix[used]=total;
            }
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
        // Use the same complete schedule in both directions. Only
        // the traversal order of masks reverses. Within each mask
        // additions still follow ascending column order.
        int[] arcs=Schedule.arc,ends=Schedule.end;
        int index=0;
        for(int used=1;used<=ALL;used++){
            int stop=ends[used];
            double total=0.;
            do{
                int arc=arcs[index++];
                total+=prefix[arc>>>7]*weight[arc&127];
            }while(index<stop);
            prefix[used]=total;
        }
        Arrays.fill(p,0.);
        Arrays.fill(suffix,0.);
        suffix[ALL]=1./prefix[ALL];
        for(int used=ALL;used>0;used--){
            double adjoint=suffix[used];
            int stop=ends[used];
            for(int q=ends[used-1];q<stop;q++){
                int arc=arcs[q],cell=arc&127,parent=arc>>>7;
                double d=adjoint*weight[cell];
                suffix[parent]+=d;
                p[cell]+=d*prefix[parent];
            }
        }
        if(!(Math.abs(suffix[0]-1.)<1.e-10))throw new IllegalStateException("R24_ASSIGNMENT_MASS");
        return scale+StrictMath.log(prefix[ALL]);
    }
}
