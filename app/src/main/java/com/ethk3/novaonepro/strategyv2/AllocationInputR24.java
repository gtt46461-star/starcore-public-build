package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Two fields on the complete assignment, not ten independent copies
 * of target outcomes. The two supplied atoms are anchored to the
 * original target. Each other row transports the same source offset
 * and lag to its own position before accessing the causal input clock.
 */
final class AllocationInputR24 {
    static final int N=10,CELLS=N*N;
    // One full release heap and visibility bitmap, a conservative
    // allowance per pair of 10x10 counters plus score vectors, and
    // both projected fields. No per-target arrays grow with history.
    static final int BYTES=ArrivalPathR24.BYTES+(2*N+1)*(16<<10);
    private final ArrivalPathR24.Clock clock;
    private final ArrivalPathR24[] left=new ArrivalPathR24[N],right=new ArrivalPathR24[N];
    final double[] path=new double[CELLS],context=new double[CELLS];
    final ArrivalPathR24.Audit transition=new ArrivalPathR24.Audit(),observation=new ArrivalPathR24.Audit();
    static Node shift(Node raw,int origin,int destination){
        if(!pos(origin)||!pos(destination))throw new IllegalArgumentException("R24_ALLOCATION_POSITION");
        if(raw.ints.length==0)return raw;
        int[] v=raw.ints.clone();
        v[0]=1+Math.floorMod(v[0]-1+destination-origin,N);
        return leaf(raw.op,v);
    }
    AllocationInputR24(Node a,Node b,ReplayDatasetR27 d,int position,int[][] labels,int end,boolean timely){
        if(!RankSurfaceR24.source(a)||!RankSurfaceR24.context(b))
            throw new IllegalArgumentException("R24_ALLOCATION_OPERAND");
        var mode=timely?ArrivalPathR24.Cut.ON_TIME_ONLY:ArrivalPathR24.Cut.FULL;
        clock=new ArrivalPathR24.Clock(d,labels,end,mode,2*N);
        for(int r=0;r<N;r++){
            Node source=op(ArrivalPathR24.PATH,shift(a,position,r+1));
            Node window=op(ArrivalPathR24.WINDOW,shift(b,position,r+1));
            left[r]=clock.attach(source,r+1,transition);
            right[r]=clock.attach(window,r+1,observation);
        }
    }
    boolean read(int t){
        clock.step(t);
        boolean ready=true;
        for(int i=0;i<N;i++){
            ready&=left[i].output(t,path,N*i);
            ready&=right[i].output(t,context,N*i);
        }
        return ready;
    }
    static double inner(double[] a,double[] b){
        double total=0;
        for(int i=0;i<CELLS;i++)total+=a[i]*b[i];
        return total;
    }
    static void remove(double[] x,double[] unit){
        double dot=inner(x,unit)/CELLS;
        for(int i=0;i<CELLS;i++)x[i]-=dot*unit[i];
    }
    // Every permutation has the same row and column sums. Row and
    // column offsets, even very large ones, have zero exchange evidence.
    static void project(double[] a){
        for(int i=0;i<CELLS;i+=N){
            double total=0.;
            for(int d=0;d<N;d++)total+=a[i+d];
            for(int d=0;d<N;d++)a[i+d]-=total/N;
        }
        for(int d=0;d<N;d++){
            double total=0.;
            for(int i=d;i<CELLS;i+=N)total+=a[i];
            for(int i=d;i<CELLS;i+=N)a[i]-=total/N;
        }
    }
    static boolean normalize(double[] a){
        double norm=StrictMath.sqrt(inner(a,a)/CELLS);
        if(!Double.isFinite(norm))throw new IllegalArgumentException("R24_ALLOCATION_INPUT");
        if(norm<1.e-10){Arrays.fill(a,0.);return false;}
        for(int j=0;j<CELLS;j++)a[j]/=norm;
        return true;
    }
    // Hadamard interaction and contraction along two distinct indices.
    // Projection removes assignment-invariant terms before normalization.
    static void product(double[] a,double[] b,double[] out){
        for(int i=0;i<CELLS;i++)out[i]=a[i]*b[i];
        project(out);
    }
    static void contract(double[] a,double[] b,double[] c,double[] out){
        Arrays.fill(out,0.);
        for(int i=0;i<CELLS;i+=N)for(int j=0;j<CELLS;j+=N){
            double dot=0;
            for(int k=0;k<N;k++)dot+=a[i+k]*b[j+k];
            for(int k=0;k<N;k++)out[i+k]+=dot*c[j+k]/CELLS;
        }
        project(out);
    }
    // Remove the complete earlier span twice for near-collinear arms.
    static boolean residual(double[] a,double[][] basis,int n){
        for(int pass=0;pass<2;pass++)for(int j=0;j<n;j++)remove(a,basis[j]);
        return normalize(a);
    }
}
