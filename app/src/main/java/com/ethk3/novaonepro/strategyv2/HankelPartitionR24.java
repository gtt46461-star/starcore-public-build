package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.HankelProgramR24.Cut;

/**
 * Conditional coding of a decisive exchange. Each coordinate of a
 * lattice node is a wildcard, a negative test or its complement.
 * The root integrates every order of refinement, including stopping
 * at a partially specified rule. Each child has separate evidence.
 * An observation appears only once in any one candidate tree.
 *
 * At each node compare an expanding KT code with an online code
 * that integrates the possible locations of one recent regime break.
 * Predict before reveal. A delayed label updates evidence in reveal
 * order, never by recomputing the probability scored on its ticket.
 */
final class HankelPartitionR24 {
    static final int AXES=5,SETS=1<<AXES,CELLS=243;
    private static final int MEMORY=Integer.SIZE;
    private static final double HALF=StrictMath.log(.5);
    private final int[] count=new int[CELLS],fresh=new int[CELLS],history=new int[CELLS];
    private final double[] ever=new double[CELLS],moving=new double[CELLS],tree=new double[CELLS];
    private final double[] pred=new double[SETS],gamma=new double[MEMORY+1],fact=new double[MEMORY+1];
    private final int[] node=new int[SETS],powers={1,3,9,27,81};
    private final boolean split,shift;
    int populated,feedback;
    HankelPartitionR24(Cut cut){
        split=cut!=Cut.NO_SUBSET;shift=cut!=Cut.NO_CHANGE;
        for(int i=1;i<=MEMORY;i++){
            gamma[i]=gamma[i-1]+StrictMath.log(i-.5);
            fact[i]=fact[i-1]+StrictMath.log(i);
        }
    }
    void clear(){
        Arrays.fill(count,0);Arrays.fill(fresh,0);Arrays.fill(history,0);
        Arrays.fill(ever,0.);Arrays.fill(moving,0.);Arrays.fill(tree,0.);
    }
    private double kt(int n,int positive){
        return gamma[positive]+gamma[n-positive]-fact[n];
    }
    private double revised(int s,double expanding){
        int n=Math.min(count[s],MEMORY);
        if(!shift||n<2)return expanding;
        int sequence=history[s],yes=Integer.bitCount(sequence);
        double log=kt(n,yes);
        // Half the prior mass is on no break in the observed suffix.
        // The other half is divided equally over all internal cuts.
        double weight=n-1.,q=weight*(yes+.5)/(n+1.);
        int right=0;
        for(int i=1;i<n;i++){
            right+=(sequence>>>(i-1))&1;
            double odds=StrictMath.exp(kt(n-i,yes-right)+kt(i,right)-log);
            weight+=odds;
            q+=odds*(right+.5)/(i+1.);
        }
        return q/weight;
    }
    private static double mix(double a,double b){
        double hi=Math.max(a,b);
        return hi+StrictMath.log1p(StrictMath.exp(Math.min(a,b)-hi));
    }
    private void prepare(int code){
        if(code<0||code>=SETS)throw new IllegalArgumentException("R24_PARTITION_CODE");
        if(!split)return;
        for(int m=1;m<SETS;m++){
            int axis=Integer.numberOfTrailingZeros(m);
            node[m]=node[m&(m-1)]+powers[axis]*(1+((code>>>axis)&1));
        }
    }
    // A posterior for one question is computed bottom-up. The
    // likelihood for the unvisited half of a split remains in its
    // weight even though it contributes no forecast to this question.
    private double scan(int code,int reveal){
        prepare(code);
        for(int m=split?SETS-1:0;m>=0;m--){
            int s=node[m];
            double a=(fresh[s]+.5)/(count[s]+1.);
            double b=revised(s,a);
            if(reveal>=0){
                ever[s]+=StrictMath.log(reveal==1?a:1.-a);
                moving[s]+=StrictMath.log(reveal==1?b:1.-b);
                if(count[s]++==0)populated++;
                fresh[s]+=reveal;history[s]=(history[s]<<1)|reveal;
            }
            double log=shift?HALF+mix(ever[s],moving[s]):ever[s];
            double q=shift?.5*(StrictMath.exp(ever[s]-log)*a+StrictMath.exp(moving[s]-log)*b):a;
            int rest=split?SETS-1-m:0;
            if(rest!=0){
                double total=HALF+log,weighted=q;
                double prior=HALF-StrictMath.log(Integer.bitCount(rest));
                for(int bits=rest;bits!=0;bits&=bits-1){
                    int bit=Integer.lowestOneBit(bits);
                    int step=powers[Integer.numberOfTrailingZeros(bit)];
                    double branch=prior+tree[s+step]+tree[s+2*step];
                    double next=mix(total,branch);
                    if(reveal<0)weighted=StrictMath.exp(total-next)*weighted
                            +StrictMath.exp(branch-next)*pred[m|bit];
                    total=next;
                }
                log=total;q=weighted;
            }
            if(reveal>=0)tree[s]=log;else pred[m]=q;
        }
        return pred[0];
    }
    double forecast(int code){
        double p=scan(code,-1);
        if(!(p>0.&&p<1.))throw new IllegalStateException("R24_PARTITION_MASS");
        return p;
    }
    void learn(int code,int outcome){
        if(outcome!=0&&outcome!=1)throw new IllegalArgumentException("R24_PARTITION_OUTCOME");
        scan(code,outcome);feedback++;
    }
    double logEvidence(){return tree[0];}
    int known(){return count[0];}
}
