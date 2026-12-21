package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.TripleFitR24.WALSH;
import static com.ethk3.novaonepro.strategyv2.MatrixBreakR24.LOG;

/**
 * Induce a rule from the post-change joint response. Two of the eight
 * observable sensor states may share a forecast even if all three input
 * bits differ. Compare all set partitions by exact subset DP instead of
 * fixing a decision-tree axis or assuming independent main effects.
 * Data identify the number of output laws AND the truth table.
 *
 * Score = KT marginal log likelihood minus the code for the partition
 * given k (Stirling number of the second kind) and a telescoping code
 * for k. This is a training criterion only. Every new program starts
 * with empty prospective comparisons, even when its syntax recurs.
 */
final class ResponsePartitionR24 {
    static final int D=8,ALL=(1<<D)-1;
    private static final int[] COUNT={0,1,127,966,1701,1050,266,28,1};
    private static final double[] NUM=new double[10001],DEN=new double[10001];
    static {
        for(int i=0;i<10000;i++){
            NUM[i+1]=NUM[i]+LOG[2*i+1];
            DEN[i+1]=DEN[i]+LOG[2*i+K];
        }
    }
    /** A deleted sensor/interaction must not be recovered by regrouping
     * the full truth table: every learned leaf indicator lives in the
     * allowed Walsh subspace. */
    static boolean allowed(int mask,int columns){
        for(int j=1;j<D;j++)if((columns&(1<<j))==0){
            int v=0;
            for(int b=mask;b!=0;b&=b-1)v+=WALSH[Integer.numberOfTrailingZeros(b)][j];
            if(v!=0)return false;
        }
        return true;
    }
    static final class Compiler {
        private final int[] data=new int[(ALL+1)*K],first=new int[(ALL+1)*(D+1)];
        private final double[] best=new double[first.length];
        final ResponsePartitionR24 draft=new ResponsePartitionR24();
        final ResponsePartitionR24 ancestor=new ResponsePartitionR24();
        boolean inherited;
        private int ix(int mask,int groups){return mask*(D+1)+groups;}
        // A change can arrive after only a few labels. Transfer an
        // independently learned partition, never its old directions,
        // counts, votes or apparent quality. Compare its new integrated
        // code to learning an entirely new grouping on this prefix.
        ResponsePartitionR24 propose(int[] old,int[] recent,int columns,boolean transfer){
            inherited=false;
            compile(recent,columns,draft);
            if(!transfer)return draft;
            int support=0;
            for(int x:old)support+=x;
            if(support==0)return draft;
            compile(old,columns,ancestor);
            if(ancestor.size<2)return draft;
            Arrays.fill(ancestor.n,0);Arrays.fill(ancestor.table,0);
            int n=0;double neutral=0.;
            for(int x=0;x<K;x++){
                int m=0;
                for(int cell=0;cell<D;cell++){
                    int v=recent[cell*K+x];
                    int group=ancestor.route[cell];
                    ancestor.n[group]+=v;ancestor.table[group*K+x]+=v;m+=v;
                }
                n+=m;neutral+=NUM[m];
            }
            double cost=0.;
            for(int group=0;group<ancestor.size;group++){
                for(int x=0;x<K;x++)cost+=NUM[ancestor.table[group*K+x]];
                cost-=DEN[ancestor.n[group]];
            }
            ancestor.extra=cost-(neutral-DEN[n]);
            inherited=ancestor.extra>draft.extra;
            return inherited?ancestor:draft;
        }
        void compile(int[] response,int columns,ResponsePartitionR24 result){
            Arrays.fill(best,Double.NEGATIVE_INFINITY);
            int total=0;
            for(int value:response){require(value>=0);total+=value;}
            require(total>=1&&total<=10000&&response.length==K*D&&(columns&1)==1);
            for(int set=1;set<=ALL;set++){
                int low=set&-set,other=set^low,c=Integer.numberOfTrailingZeros(low);
                int n=0;double score=0.;
                for(int x=0;x<K;x++){
                    int v=data[set*K+x]=data[other*K+x]+response[c*K+x];
                    score+=NUM[v];n+=v;
                }
                if(n>0&&allowed(set,columns)){
                    best[ix(set,1)]=score-DEN[n];
                    first[ix(set,1)]=set;
                }
                // Requiring the smallest state in this leaf enumerates
                // unordered partitions exactly once. Subproblems are smaller.
                for(int rest=other;rest!=0;rest=(rest-1)&other){
                    int part=set^rest;
                    double one=best[ix(part,1)];
                    if(!Double.isFinite(one))continue;
                    int m=Integer.bitCount(rest);
                    for(int k=1;k<=m;k++){
                        int node=ix(set,k+1);
                        double fit=one+best[ix(rest,k)];
                        if(fit>best[node]){best[node]=fit;first[node]=part;}
                    }
                }
            }
            int groups=0;double peak=Double.NEGATIVE_INFINITY;
            for(int k=1;k<=D;k++){
                double fit=best[ix(ALL,k)]-StrictMath.log((double)COUNT[k]*k*(k+1));
                if(fit>peak){peak=fit;groups=k;}
            }
            require(groups>0&&Double.isFinite(peak));
            result.clear();result.size=groups;
            result.extra=peak-(best[ix(ALL,1)]-StrictMath.log(2.));
            int left=ALL;
            for(int i=0;i<groups;i++){
                int leaf=first[ix(left,groups-i)];
                require(leaf>0&&(leaf&left)==leaf&&allowed(leaf,columns));
                for(int s=0;s<D;s++)if((leaf&(1<<s))!=0)result.route[s]=i;
                for(int x=0;x<K;x++)result.n[i]+=result.table[i*K+x]=data[leaf*K+x];
                left^=leaf;
            }
            require(left==0);
        }
    }
    final int[] route=new int[D],table=new int[D*K],n=new int[D];
    int size,version;
    double extra;
    void clear(){
        version++;size=0;extra=0.;
        Arrays.fill(n,0);Arrays.fill(table,0);Arrays.fill(route,0);
    }
    void install(ResponsePartitionR24 source){
        clear();size=source.size;extra=source.extra;
        System.arraycopy(source.route,0,route,0,D);
        System.arraycopy(source.n,0,n,0,D);
        System.arraycopy(source.table,0,table,0,table.length);
    }
    int code(){
        int x=0;
        for(int i=D-1;i>=0;i--)x=x*D+route[i];
        return x;
    }
    void issue(int cell,double[] p,int at){
        int r=route[cell];
        for(int i=0;i<K;i++)p[at+i]=(2.*table[r*K+i]+1.)/(2.*n[r]+K);
    }
    void learn(int cell,int y){
        require(size>0&&n[route[cell]]<10000);
        int r=route[cell];n[r]++;table[r*K+y]++;
    }
}
