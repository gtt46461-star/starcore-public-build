package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * Inclusive interval [anchor-old,anchor-recent]. Each edge P_i maps
 * every slot in row i to its location in row i-1. Retain exact integer
 * counts and time moments; incremental eviction is bit-for-bit equal to
 * rebuilding the interval. The bridge is a conditional dependence
 * residual: sum(AB) - sum(A)sum(B)/n on the SAME n adjacent pairs.
 * The last statistic measures order dependence sum(AB-BA).
 * No digit histograms and no artificial edge over a missing draw.
 */
final class MatrixWindowR24 {
    final int recent,old;
    final String name;
    final int[] count=new int[N],time=new int[N],front=new int[N],back=new int[N];
    final int[] direct=new int[N],reverse=new int[N];
    final int[] u=new int[K],v=new int[K];
    int end=-1;
    private boolean withEdges;
    LagWordR24.Coordinates owner;
    MatrixWindowR24(Node n){
        name=n.op;recent=n.ints[0];old=n.ints[1];
        require(ROLLING.contains(name)&&old-recent>=3);
    }
    private void edge(LagWordR24.Coordinates c,int i,int sign){
        require(i>c.start&&c.disclosed[i]&&c.disclosed[i-1]);
        int[] row=c.data.draws[i];
        for(int k=0;k<K;k++){
            int z=k*K+c.inverse[(i-1)*K+row[k]-1];
            count[z]+=sign;time[z]+=sign*i;
        }
    }
    private void pair(LagWordR24.Coordinates c,int i,int sign,boolean timed){
        require(i>c.start+1&&c.disclosed[i]&&c.disclosed[i-1]&&c.disclosed[i-2]);
        int[] x=c.data.draws[i],z=c.data.draws[i-1];
        for(int k=0;k<K;k++){
            u[k]=c.inverse[(i-1)*K+x[k]-1];
            v[k]=c.inverse[(i-2)*K+z[k]-1];
        }
        for(int k=0;k<K;k++){
            int cell=k*K+u[k];
            front[cell]+=sign;
            // A pair ending at i contains exactly the newer edge at i.
            if(timed){count[cell]+=sign;time[cell]+=sign*i;}
            back[k*K+v[k]]+=sign;
            direct[k*K+v[u[k]]]+=sign;
            reverse[k*K+u[v[k]]]+=sign;
        }
    }
    // Scale fitting consumes raw fields, not a rounded/materialized
    // matrix. Advance all six counts with one walk over disclosed pairs.
    void joint(LagWordR24.Coordinates c,int anchor){
        require(TWIST.equals(name));
        advance(c,anchor,true);
    }
    private int advance(LagWordR24.Coordinates c,int anchor,boolean timed){
        int hi=anchor-recent,lo=anchor-old;
        require(lo>=c.start&&hi<c.disclosed.length);
        boolean edges=FLOW.equals(name)||SLOPE.equals(name);
        int delta=edges?1:2,n=hi-lo+1-delta;
        int from=lo+delta;
        if(owner==c&&withEdges==timed&&end>=from&&end<=hi&&end-(old-recent)>=c.start){
            if(end==hi)return n;
            // The oldest single edge has no earlier neighbour inside
            // the window. Account for it exactly once, outside pair().
            if(timed)edge(c,end-(old-recent)+1,-1);
            for(int i=end-n+1;i<from;i++){
                if((i&255)==0)CooperativeContinuationR26.poll();
                if(edges)edge(c,i,-1);else pair(c,i,-1,timed);
            }
            from=end+1;
        }else{
            Arrays.fill(count,0);Arrays.fill(time,0);
            Arrays.fill(front,0);Arrays.fill(back,0);Arrays.fill(direct,0);Arrays.fill(reverse,0);
        }
        for(int i=from;i<=hi;i++){
            if((i&255)==0)CooperativeContinuationR26.poll();
            if(edges)edge(c,i,1);else pair(c,i,1,timed);
        }
        if(timed)edge(c,lo+1,1);
        owner=c;end=hi;withEdges=timed;
        return n;
    }
    void read(LagWordR24.Coordinates c,int anchor,double[] out){
        int n=advance(c,anchor,false);
        int hi=anchor-recent,lo=anchor-old;
        switch(name){
            case FLOW:for(int q=0;q<N;q++)out[q]=count[q];break;
            case SLOPE:
                for(int q=0;q<N;q++)out[q]=2*time[q]-(hi+lo+1)*count[q];
                break;
            case BRIDGE:
                for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                    int sum=0;
                    for(int k=0;k<K;k++)sum+=front[i*K+k]*back[k*K+j];
                    out[i*K+j]=n*direct[i*K+j]-sum;
                }
                break;
            case TWIST:
                for(int q=0;q<N;q++)out[q]=direct[q]-reverse[q];
                break;
            default:throw new IllegalArgumentException("R24_WINDOW_KIND");
        }
    }
}
