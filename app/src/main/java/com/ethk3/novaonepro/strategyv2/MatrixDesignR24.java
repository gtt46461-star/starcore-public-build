package com.ethk3.novaonepro.strategyv2;

import java.util.List;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * Coordinates for one MatrixStudyR24.compare. Each covered cut has
 * the same complete expression, but its own local fits, decisions,
 * returns and clocks. A design may only read the NEXT original input
 * of the common learner. No cross-call cache or access by future date.
 */
final class MatrixDesignR24 {
    final int[] released;
    final long[] draws,frames;
    int arrivals,calls,expectedArrivals,computed,reused;
    final String expression;
    final Node term;
    static long bytes(int n){return 4096L+20L*n;}
    MatrixDesignR24(Node root,int n,List<Object> arrays){
        term=root.kids[0];expression=root.toString();
        released=new int[n];draws=new long[n];frames=new long[n];
        arrays.add(released);arrays.add(draws);arrays.add(frames);
    }
    private static void need(boolean pass){
        if(!pass)throw new IllegalStateException("R24_MATRIX_DESIGN_CHANGED");
    }
    void begin(Node root){
        need(root.kids[0]==term&&expression.equals(root.toString()));
        calls=arrivals=0;
    }
    void release(boolean writing,LagWordR24.Coordinates path,int i,int t,boolean label){
        need(i>=path.start&&i<t&&t<released.length&&path.disclosed[i]&&arrivals<released.length);
        // 14 bits per time address (construction limit 10,000), one
        // label bit, and all ten symbols in a separate 40-bit word.
        int tag=(i<<15)|(t<<1)|(label?1:0);
        long row=0;
        for(int j=0;j<K;j++){
            int symbol=path.data.draws[i][j]-1;
            need(symbol>=0&&symbol<K&&path.inverse[i*K+symbol]==j);
            row=(row<<4)|symbol;
        }
        if(writing){released[arrivals]=tag;draws[arrivals]=row;}
        else need(arrivals<expectedArrivals&&released[arrivals]==tag&&draws[arrivals]==row);
        arrivals++;
    }
    void next(boolean writing,LagWordR24.Coordinates path,MatrixExpressionR24 expr,
              int anchor,boolean history,int slot,double[] values,int offset){
        need(calls<frames.length&&expr.nodes[expr.root]==term&&slot>=0&&slot<2*frames.length
                &&path.start>=0&&anchor>=path.start+expr.span&&anchor<frames.length&&path.disclosed[anchor]);
        // Both callers already proved an uninterrupted interval of
        // disclosed operands. At most one design per originating date:
        // backfill is permitted only in the absence of an earlier ticket.
        long tag=(((long)arrivals<<14)|path.start);
        tag=(tag<<14)|anchor;
        tag=(tag<<16)|(slot<<1)|(history?1L:0L);
        if(writing){
            need(expr.complete(path,anchor,-1));
            frames[calls]=tag;computed++;
        }else{
            need(calls<computed&&frames[calls]==tag);
            System.arraycopy(values,offset,expr.values[expr.root],0,N);
            reused++;
        }
        calls++;
    }
    void end(boolean writing){
        if(writing)expectedArrivals=arrivals;
        else need(arrivals==expectedArrivals&&calls==computed);
    }
}
