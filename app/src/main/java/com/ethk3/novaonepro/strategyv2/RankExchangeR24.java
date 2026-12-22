package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.K;

/**
 * Predictive rank exchanges on a fixed opportunity calendar. Only proposals
 * posted before the result can teach the exchange model. A blocked exchange
 * is still scored, so an early losing regime cannot lock it out forever.
 * This is part of the estimator, never a qualification test or stake rule.
 */
final class RankExchangeR24 {
    // Keep structurally different questions apart. A reranking that follows
    // the linear model is not evidence for a new third choice.
    static final int TYPES=3;
    static int lane(int base,int alternate,int suggestion,int pooled){
        if(suggestion==0||suggestion==base)return -1;
        return suggestion==alternate?0:suggestion==pooled?1:2;
    }
    static String name(int lane){
        switch(lane){
            case 0:return "跟随线性排序";
            case 1:return "采用等权排序";
            case 2:return "采用条件修正";
            default:throw new IllegalArgumentException("R24_RANK_LANE");
        }
    }
    final int[][] benefit=new int[PairedTransportR24.H][TYPES],cost=new int[PairedTransportR24.H][TYPES];
    private final byte[] history;
    RankExchangeR24(int size){history=new byte[size];}
    void clear(){
        for(int[] v:benefit)Arrays.fill(v,0);
        for(int[] v:cost)Arrays.fill(v,0);
        Arrays.fill(history,(byte)0);
    }
    private void move(int h,int value,int sign){
        if(value==0)return;
        int[] group=value>0?benefit[h]:cost[h];
        int next=group[Math.abs(value)-1]+=sign;
        if(next<0||next>PairedTransportR24.span(h))throw new IllegalStateException("R24_RANK_SUPPORT");
    }
    void expire(int h,int slot){move(h,history[slot],-1);}
    void settle(int slot,int age,int lane,int base,int target,int actual){
        int direction=lane<0?0:((target>>>actual)&1)-((base>>>actual)&1);
        int value=direction*(lane+1);
        history[slot]=(byte)value;
        if(value!=0)for(int h=0;h<PairedTransportR24.H;h++)
            if(age<=PairedTransportR24.span(h))move(h,value,1);
    }
    // Integrated likelihood of a different direction (uniform beta prior)
    // vs. equal gains and losses. Use a code cost for scale and proposal type.
    // Scores are prequential development feedback, not independent evidence.
    private static final double[] LOG_FACT=logFactorials();
    private static double[] logFactorials(){
        double[] v=new double[PairedTransportR24.SIZE+1];
        for(int i=2;i<v.length;i++)v[i]=v[i-1]+StrictMath.log(i);
        return v;
    }
    static double evidence(int win,int loss){
        int n=win+loss;
        if(win<0||loss<0||n>=PairedTransportR24.SIZE)throw new IllegalArgumentException("R24_RANK_FOLD");
        return n*StrictMath.log(2.)+LOG_FACT[win]+LOG_FACT[loss]-LOG_FACT[n+1];
    }
    static boolean admit(double[] share,int[] wins,int[] losses){
        double direction=0.;
        for(int h=0;h<share.length;h++)if(share[h]>0.){
            double bits=evidence(wins[h],losses[h])-StrictMath.log(TYPES*share.length);
            if(bits>0.)direction+=share[h]*StrictMath.tanh(.5*bits)*(wins[h]-losses[h])/(wins[h]+losses[h]+2.);
        }
        return direction>0.;
    }
    // Solve the minimum number of swaps. Among them put the largest
    // departing masses on the entrants with greatest proposed probability.
    // If their order cannot be resolved, leave the entire vector unchanged.
    static boolean exchange(double[] anchor,int offset,double[] alternative,double[] out,int oldMask,int newMask){
        System.arraycopy(anchor,offset,out,0,K);
        int drop=oldMask&~newMask,add=newMask&~oldMask;
        if(newMask==0||drop==0||Integer.bitCount(newMask)!=3||Integer.bitCount(oldMask)!=3)return false;
        while(drop!=0){
            int from=-1,to=-1;
            boolean tied=false,same=false;
            for(int j=0;j<K;j++){
                if((drop&(1<<j))!=0){
                    if(from<0||out[j]>out[from]){from=j;same=false;}
                    else if(out[j]==out[from])same=true;
                }
                if((add&(1<<j))!=0){
                    if(to<0||alternative[j]>alternative[to]){to=j;tied=false;}
                    else if(alternative[j]==alternative[to])tied=true;
                }
            }
            if(tied||same){
                System.arraycopy(anchor,offset,out,0,K);return false;
            }
            double v=out[from];out[from]=out[to];out[to]=v;
            drop^=1<<from;add^=1<<to;
        }
        return true;
    }
}
