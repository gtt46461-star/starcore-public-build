package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;

/**
 * Learn two different actions of permutations on held-out symbols.
 * With input maps A and B and next observed motion Y, estimate either
 *
 *   INNER: Y = B C A       by pulling Y into the middle coordinates,
 *   OUTER: Y = R B A L     by alternating conditional assignments.
 *
 * OUTER's four-way tensor counts ((i,Yi),(u,BAu)). The objective
 * removes the product of both empirical marginal tables before
 * matching. A preference for an output regardless of input therefore
 * cannot establish an interaction. Each separate matching is exact.
 * The joint discrete problem is nonconvex. Its incumbent only changes
 * on a strict increase. This is not a claim of a joint optimum.
 */
final class RemapTensorR24 {
    static final int LIMIT=10000;
    final boolean outer;
    private final boolean learnA,learnB,center,coupled;
    private final AllocationMassR24 matching;
    private final double[] energies=new double[CELLS],prior=new double[CELLS];
    private final int[] cross,observed=new int[CELLS],given=new int[CELLS];
    private final int[] left=new int[K],right=new int[K],testLeft=new int[K],testRight=new int[K];
    private final long[] weights=new long[CELLS];
    private final AssignmentMapR24 solve=new AssignmentMapR24();
    private final int[] first=new int[CELLS],second=new int[CELLS];
    int n,rebuilds,edits;
    private int fitted;
    RemapTensorR24(boolean outside,boolean a,boolean b,boolean residual){
        this(outside,a,b,residual,true);
    }
    RemapTensorR24(boolean outside,boolean a,boolean b,boolean residual,boolean couple){
        outer=outside;learnA=a;learnB=b;center=residual;coupled=!outer&&couple;
        matching=coupled?new AllocationMassR24():null;
        cross=outer?new int[CELLS*CELLS]:null;clear();
    }
    void clear(){
        n=fitted=0;
        Arrays.fill(prior,outer?1./K:1.);
        if(outer)Arrays.fill(energies,1./K);
        if(outer)Arrays.fill(cross,0);
        Arrays.fill(observed,0);Arrays.fill(given,0);
        Arrays.fill(first,0);Arrays.fill(second,0);
        identity(left);identity(right);
    }
    void observe(Frame f,int[] out){
        if(n>=LIMIT)throw new IllegalArgumentException("R24_REMAP_SIZE");
        n++;
        for(int i=0;i<K;i++){
            int y=out[i];
            observed[i*K+y]++;
            if(!outer){
                int a=learnA?f.a[i]:i,b=learnB?f.inv[y]:y;
                first[a*K+b]++;
            }else{
                given[i*K+f.chain[i]]++;
                int offset=(i*K+y)*CELLS;
                for(int u=0;u<K;u++)cross[offset+u*K+f.chain[u]]++;
            }
        }
    }
    private long joint(int o,int g){
        return (long)n*cross[o*CELLS+g]-(center?(long)observed[o]*given[g]:0L);
    }
    // A squared contingency norm initializes L without assuming a
    // known R. This is a row correspondence, not a ranking of labels.
    private void seed(int[] dst){
        for(int i=0;i<K;i++)for(int u=0;u<K;u++){
            long energy=0;
            for(int y=0;y<K;y++)for(int v=0;v<K;v++){
                long q=joint(i*K+y,u*K+v);
                energy+=q*q;
            }
            weights[i*K+u]=energy/n;
        }
        solve.maximize(weights,dst);
    }
    private long objective(int[] a,int[] b){
        long score=0;
        for(int i=0;i<K;i++)for(int v=0;v<K;v++)
            score+=joint(i*K+b[v],a[i]*K+v);
        return score;
    }
    // Fix the right substitution and optimize the left one (or vice
    // versa). Save full conditional counts when preparing the readout.
    private void conditionalLeft(int[] fixed,int[] dst){
        Arrays.fill(weights,0L);
        if(dst!=null)Arrays.fill(dst,0);
        for(int i=0;i<K;i++)for(int v=0;v<K;v++){
            int o=i*K+fixed[v];
            for(int u=0;u<K;u++){
                int slot=i*K+u,g=u*K+v;
                weights[slot]+=joint(o,g);
                if(dst!=null)dst[slot]+=cross[o*CELLS+g];
            }
        }
    }
    private void conditionalRight(int[] fixed,int[] dst){
        Arrays.fill(weights,0L);
        if(dst!=null)Arrays.fill(dst,0);
        for(int i=0;i<K;i++)for(int y=0;y<K;y++){
            int o=i*K+y;
            for(int v=0;v<K;v++){
                int slot=v*K+y,g=fixed[i]*K+v;
                weights[slot]+=joint(o,g);
                if(dst!=null)dst[slot]+=cross[o*CELLS+g];
            }
        }
    }
    private void update(boolean fresh){
        long start=objective(left,right);
        if(learnA&&fresh)seed(testLeft);else System.arraycopy(left,0,testLeft,0,K);
        System.arraycopy(right,0,testRight,0,K);
        long before=objective(testLeft,testRight);
        for(int iter=0;iter<K;iter++){
            if(learnB){
                conditionalRight(testLeft,null);
                solve.maximize(weights,testRight);
            }
            if(learnA){
                conditionalLeft(testRight,null);
                solve.maximize(weights,testLeft);
            }
            long next=objective(testLeft,testRight);
            if(next<before)throw new IllegalStateException("R24_REMAP_DECREASE");
            if(next==before)break;
            before=next;
        }
        if(before>start){
            System.arraycopy(testLeft,0,left,0,K);System.arraycopy(testRight,0,right,0,K);edits++;
        }
    }
    void refit(){
        if(n==0||n==fitted)return;
        if(outer){
            update(true);update(false);
            conditionalLeft(right,first);
            conditionalRight(left,second);
            // OUTER does not use the INNER prior or its score table.
            // Materialize both conditionals once per actual refit.
            // The readout reuses exactly the former divided operands,
            // never a reciprocal multiply or a different sum order.
            for(int i=0;i<CELLS;i++){
                prior[i]=(first[i]+1.)/(n+K);
                energies[i]=(second[i]+1.)/(n+K);
            }
        }else if(coupled){
            // The smoothed assignment posterior encodes competition
            // between rows for the same slot. Estimate it on the
            // previous fit only. Preserve exactly K prior units per
            // row and column. It is a regularizer, never a label.
            for(int i=0;i<CELLS;i++)energies[i]=StrictMath.log1p(first[i]);
            matching.infer(energies,prior,false);
            for(int i=0;i<CELLS;i++)prior[i]*=K;
        }
        fitted=n;rebuilds++;
    }
    int samples(){return outer?fitted:n;}
    void refresh(){
        // Re-solve on a square-root schedule. Every receipt still
        // contributes to sufficient statistics at its disclosure date.
        if(fitted==0||(long)(n-fitted)*(n-fitted)>=fitted)refit();
    }
    // Both conditional tables have row and column sums n. Compose
    // their smoothed measures, preserving uncertainty in BOTH maps.
    // A marked cut replaces an entire action by identity.
    void distribution(Frame f,int slot,double[] out,int offset){
        if(!outer){
            int i=learnA?f.a[slot]:slot;
            for(int v=0;v<K;v++){
                int y=learnB?f.b[v]:v;
                out[offset+y]=(first[K*i+v]+prior[K*i+v])/(n+K);
            }
            return;
        }
        Arrays.fill(out,offset,offset+K,0.);
        for(int u=0;u<K;u++){
            if(!learnA&&u!=slot)continue;
            double a=learnA?prior[slot*K+u]:1.;
            int v=f.chain[u];
            if(!learnB)out[offset+v]+=a;
            else for(int j=0;j<K;j++)out[offset+j]+=a*energies[v*K+j];
        }
    }
    double probability(Frame f,int slot,int y){
        if(!outer){
            int i=learnA?f.a[slot]:slot,v=learnB?f.inv[y]:y;
            return (first[K*i+v]+prior[K*i+v])/(n+K);
        }
        double total=0;
        for(int u=0;u<K;u++){
            if(!learnA&&u!=slot)continue;
            double a=learnA?prior[slot*K+u]:1.;
            int v=f.chain[u];
            if(!learnB){if(v==y)total+=a;}
            else total+=a*energies[v*K+y];
        }
        return total;
    }
    void baseline(int slot,double[] out){
        for(int j=0;j<K;j++)out[j]=(observed[slot*K+j]+1.)/(n+K);
    }
    long objective(){return outer?objective(left,right):0;}
    int[] mapping(boolean front){return (front?left:right).clone();}
}
