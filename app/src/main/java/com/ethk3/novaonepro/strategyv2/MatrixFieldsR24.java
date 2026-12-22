package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.K;

/**
 * Pure covariates of a matrix expression on a disclosed physical interval.
 * Share the 80 measurements, never the learned coefficients, mixture, label,
 * timing votes, or action. The right and left (disjoint) windows have
 * different slots even when they are requested at the same origin.
 * Confined to one verified SELECT, one expression and one seat.
 */
final class MatrixFieldsR24 {
    static final int DIM=D*K;
    private final int[] row=new int[2*MARKS.length];
    private final long[] source;
    private final double[] field;
    private final byte[] filled;
    private final int limit,seat;
    private final ReplayDatasetR27 data;
    int writes,reads;
    static int entries(int end){
        int count=0;
        for(int j=0;j<MARKS.length;j++)
            count+=Math.max(0,end-MARKS[j])*(j==0?1:2);
        return count;
    }
    static long bytes(int end){
        return 2048L+8L*K*end+(8L*DIM+1)*entries(end);
    }
    MatrixFieldsR24(ReplayDatasetR27 d,int position,int end,List<Object> arrays){
        data=d;limit=end;seat=position-1;
        int offset=0;
        for(int j=0;j<MARKS.length;j++){
            int size=Math.max(0,end-MARKS[j]);
            row[2*j]=offset;offset+=size;
            if(j>0){row[2*j-1]=offset;offset+=size;}
        }
        if(offset!=entries(end))throw new IllegalStateException("R24_MATRIX_SHAPE");
        field=new double[DIM*offset];source=new long[K*end];filled=new byte[offset];
        Collections.addAll(arrays,row,field,source,filled);
    }
    void measure(boolean write,int index,Scale s,Prediction f,LagWordR24.Coordinates path,
                 int anchor,double[] expression){
        int before=(index&1)==0?0:MARKS[index/2];
        int width=MARKS[(index+1)/2];
        int t=anchor+1+before;
        if(s.position!=seat||s.ticks!=width-before||path.data!=data||t>=limit||
                t<path.start+width||!path.disclosed[t-1]||!path.disclosed[anchor])
            throw new IllegalStateException("R24_MATRIX_FIELD_SCOPE");
        int q=row[index]+t-width;
        if(!write&&filled[q]!=0){
            // This is a feature of the same formula. Even a one-bit change
            // to its contracted row invalidates the substitution.
            for(int i=0;i<K;i++)if(source[t*K+i]!=Double.doubleToRawLongBits(expression[seat*K+i]))
                throw new IllegalStateException("R24_MATRIX_FIELD_INPUT");
            System.arraycopy(field,q*DIM,f.x,0,DIM);reads++;return;
        }
        // An ablation may request a window the full model never issued.
        // Such windows stay private, exactly as with no optional allocation.
        s.compute(f,path,anchor,expression);
        if(write){
            if(filled[q]!=0)throw new IllegalStateException("R24_MATRIX_FIELD_DUPLICATE");
            for(int i=0;i<K;i++)source[t*K+i]=Double.doubleToRawLongBits(expression[seat*K+i]);
            System.arraycopy(f.x,0,field,q*DIM,DIM);filled[q]=1;writes++;
        }
    }
}
