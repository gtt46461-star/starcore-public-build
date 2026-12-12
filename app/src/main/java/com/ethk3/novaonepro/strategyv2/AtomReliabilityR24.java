package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * The binary output refers to the frequency action only. A ranked K3 must
 * take its probability mass from the ten-number distribution. Prior outcomes
 * can calibrate the selected position only in a registered calibration block.
 * This object has no decision authorisation and emits no formal actions.
 */
public final class AtomReliabilityR24 {
    private AtomReliabilityR24(){}
    public static final String ABI="R24_SEPARATE_FREQUENCY_CLASS_AND_RANKED_K3_V1";
    static int mask(int[] k){
        if(k==null||k.length!=3)throw new IllegalArgumentException("R24_K3_WIDTH");
        int m=0;
        for(int n:k){if(n<1||n>10)throw new IllegalArgumentException("R24_K3_RANGE");m|=1<<(n-1);}
        if(Integer.bitCount(m)!=3)throw new IllegalArgumentException("R24_K3_DUPLICATE");
        return m;
    }
    static int hit(int mask,int cls){
        if(cls<0||cls>9)throw new IllegalArgumentException("R24_LABEL_CLASS_RANGE");
        return (mask>>>cls)&1;
    }
    static void probability(double p){
        if(!Double.isFinite(p)||p<0||p>1)throw new IllegalArgumentException("R24_INVALID_PROBABILITY");
    }
    public static final class Position {
        public final double frequencyHit,rankedMass;
        public final int rankedK3,frequencyK3;
        private final double[] probabilities;
        Position(double pHit,double[] p,int freq){
            probability(pHit);
            if(p.length!=10||freq<1||freq>=1024||Integer.bitCount(freq)!=3)
                throw new IllegalArgumentException("R24_PREDRAW_SHAPE");
            frequencyHit=pHit;frequencyK3=freq;
            probabilities=p.clone();
            double sum=0;
            for(double v:probabilities){probability(v);sum+=v;}
            if(Math.abs(sum-1)>PitGuardR30.PROB_SUM_TOLERANCE)
                throw new IllegalArgumentException("R24_CLASS_MASS");
            int[] order=new int[10];
            ReplayEvaluatorR27.top3(probabilities,order);
            rankedK3=mask(new int[]{order[0]+1,order[1]+1,order[2]+1});
            rankedMass=probabilities[order[0]]+probabilities[order[1]]+probabilities[order[2]];
            probability(rankedMass);
        }
        public double[] classes(){return probabilities.clone();}
        public double classLoss(int cls){
            if(cls<0||cls>9)throw new IllegalArgumentException("R24_CLASS_RANGE");
            return -Math.log(Math.max(1e-12,probabilities[cls]));
        }
        public double classBrier(int cls){
            if(cls<0||cls>9)throw new IllegalArgumentException("R24_CLASS_RANGE");
            double sum=0;
            for(int k=0;k<10;k++){double d=probabilities[k]-(k==cls?1:0);sum+=d*d;}
            return sum;
        }
    }
    static int choose(Position[] all){
        if(all.length!=10||Arrays.asList(all).contains(null))throw new IllegalArgumentException("R24_INCOMPLETE_PREDRAW");
        int best=0;
        for(int j=1;j<10;j++)if(all[j].rankedMass>all[best].rankedMass)best=j;
        return best;
    }
    static int bin(double p){probability(p);return Math.min(9,(int)(10*p));}
    /** Beta(3,7) shrinkage toward the 3/10 null. Inadequate support is reported
     * as missing, never substituted for the raw probability or a gate. */
    static Double calibrated(long n,long hits){
        if(n<0||hits<0||hits>n)throw new IllegalArgumentException("R24_CALIBRATION_COUNTS");
        return n<30?null:(3d+hits)/(10d+n);
    }
}
