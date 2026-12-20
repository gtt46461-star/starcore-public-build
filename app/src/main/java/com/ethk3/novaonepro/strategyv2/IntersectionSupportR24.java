package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/** A bounded support scan for the existing conditional set family. Reads only the
 * TRAIN probe and its input history. Counts the presence of an exact action,
 * never its outcome. It neither supplies a missing number nor relaxes admission. */
final class IntersectionSupportR24 {
    private final EvalContextR27 context;
    private final int[][][] census;
    private IntersectionSupportR24(EvalContextR27 context,int windows) {
        this.context=context;
        census=new int[windows][windows][];
    }

    static int[] supported(IdeaFamilyR27.Context ctx,int seed,int s,int l) {
        int[] w=StructureGeneratorRegistryR30.W;
        if(ctx.intersectionSupport==null||ctx.intersectionSupport.context!=ctx.evaluation)
            ctx.intersectionSupport=new IntersectionSupportR24(ctx.evaluation,w.length);
        IntersectionSupportR24 scan=ctx.intersectionSupport;
        int a=s,b=l;
        // Keep the sampled horizon whenever it has support. Only if every
        // position abstains, rotate once through the remaining ordered pairs.
        do {
            if(scan.census[a][b]==null)
                scan.census[a][b]=counts(scan.context.data,scan.context.split.trainTo,w[a],w[b]);
            int[] hits=scan.census[a][b];
            for(int i=0;i<10;i++){
                int next=(seed+i-1)%10;
                if(hits[next]>0)return new int[]{next+1,w[a],w[b]};
            }
            if(++b==w.length){
                a=(a+1)%(w.length-1);
                b=a+1;
            }
        }while(a!=s||b!=l);
        return new int[]{seed,w[s],w[l]};
    }

    static int[] counts(ReplayDatasetR27 data,int end,int sw,int lw) {
        if(end<0||end>data.size()||!PolicyAstR27.window(sw)||!PolicyAstR27.window(lw)||sw>=lw)
            throw new IllegalArgumentException("I20_HISTORY_SCOPE");
        int from=Math.max(0,end-BirthGateR27.PROBE), repeats=0;
        int[] hits=new int[10];
        int[][] shortCounts=new int[10][10],longCounts=new int[10][10];
        double[] a=new double[10],b=new double[10];
        int start=Math.max(0,from-lw-1);
        for(int t=start;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            if(t==start||!data.consecutive(t,1)){
                for(int p=0;p<10;p++){
                    Arrays.fill(shortCounts[p],0);
                    Arrays.fill(longCounts[p],0);
                }
                repeats=0;
                continue;
            }
            int n=Math.min(t-start,data.causal.depth(t)),i=t-1;
            for(int p=0;p<10;p++){
                int number=data.draws[i][p];
                shortCounts[p][number-1]++;
                longCounts[p][number-1]++;
                if(n>sw)shortCounts[p][data.draws[i-sw][p]-1]--;
                if(n>lw)longCounts[p][data.draws[i-lw][p]-1]--;
                if(n>1&&number==data.draws[i-1][p])repeats++;
                if(n>lw+1&&data.draws[i-lw][p]==data.draws[i-lw-1][p])repeats--;
            }
            if(t<from||n<lw||repeats<=Math.min(n-1,lw))continue;
            for(int p=0;p<10;p++){
                for(int k=0;k<10;k++){
                    a[k]=shortCounts[p][k]/(double)sw;
                    b[k]=.5*(longCounts[(p+9)%10][k]/(double)lw+longCounts[(p+1)%10][k]/(double)lw);
                }
                int mask=SetIntersectionPolicyR30.mask(a,0);
                if(mask!=0&&mask==SetIntersectionPolicyR30.mask(b,0))hits[p]++;
            }
        }
        return hits;
    }
}
