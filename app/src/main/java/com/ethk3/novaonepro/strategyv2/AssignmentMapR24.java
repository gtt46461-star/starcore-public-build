package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;

/**
 * Maximum-weight assignment by augmenting along zero reduced cost
 * paths. Long integer sufficient statistics leave all ties exact.
 * Return a certificate of optimality via the feasible dual labelling.
 */
final class AssignmentMapR24 {
    private final long[] row=new long[K+1],col=new long[K+1],slack=new long[K+1];
    private final int[] link=new int[K+1],via=new int[K+1];
    private final boolean[] reached=new boolean[K+1];
    private static final long INF=Long.MAX_VALUE/32;
    long maximize(long[] weight,int[] assignment){
        if(weight.length!=CELLS||assignment.length!=K)
            throw new IllegalArgumentException("R24_ASSIGNMENT_SIZE");
        Arrays.fill(row,0L);Arrays.fill(col,0L);Arrays.fill(link,0);Arrays.fill(via,0);
        for(long w:weight)if(w<=-INF/(K*K)||w>=INF/(K*K))
            throw new IllegalArgumentException("R24_ASSIGNMENT_RANGE");
        for(int x=1;x<=K;x++){
            link[0]=x;int j=0;
            Arrays.fill(reached,false);Arrays.fill(slack,INF);
            do{
                reached[j]=true;
                int i=link[j],next=-1;long d=INF;
                for(int k=1;k<=K;k++)if(!reached[k]){
                    long r=-weight[(i-1)*K+k-1]-row[i]-col[k];
                    if(r<slack[k]){slack[k]=r;via[k]=j;}
                    if(slack[k]<d){d=slack[k];next=k;}
                }
                if(next<0)throw new IllegalStateException("R24_ASSIGNMENT_INCOMPLETE");
                for(int k=0;k<=K;k++){
                    if(reached[k]){row[link[k]]+=d;col[k]-=d;}
                    else slack[k]-=d;
                }
                j=next;
            }while(link[j]!=0);
            do{
                int parent=via[j];
                link[j]=link[parent];j=parent;
            }while(j!=0);
        }
        long best=0;
        for(int j=1;j<=K;j++){
            assignment[link[j]-1]=j-1;
            best+=weight[(link[j]-1)*K+j-1];
        }
        for(int i=1;i<=K;i++)for(int j=1;j<=K;j++){
            long gap=-weight[(i-1)*K+j-1]-row[i]-col[j];
            if(gap<0||j==assignment[i-1]+1&&gap!=0)
                throw new IllegalStateException("R24_ASSIGNMENT_DUAL");
        }
        if(best!=col[0])throw new IllegalStateException("R24_ASSIGNMENT_PRIMAL");
        return best;
    }
}
