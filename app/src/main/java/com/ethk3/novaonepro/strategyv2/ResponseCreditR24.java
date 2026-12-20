package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * A proposed reorder is evaluated on the true outcome of its original
 * frozen ten-way forecast, even if declined. Measure only the disagreements
 * for incremental hit credit. Proper scores, including holds, give separate
 * evidence against both the parent and a uniform ten-way distribution.
 * This controls internal model adaptation. It is not a qualification test.
 */
final class ResponseCreditR24 {
    private static final int[] HALF={24,144,864,5184};
    private static final int N=HALF.length;
    private final double[] gain=new double[N],noise=new double[N],different=new double[N],
            vsBaseline=new double[N],vsUniform=new double[N];
    static final class Timing {
        final double[] value=new double[N],variance=new double[N],calibration=new double[N],
                moved=new double[N],coverage=new double[N];
        private final double[] ring=new double[ReplayEvaluatorR27.QUANTILE_WINDOW];
        private final long[] dates=new long[ring.length];
        private int count;
        void clear(){
            for(double[] x:new double[][]{value,variance,calibration,moved,coverage})Arrays.fill(x,0.);
            count=0;
        }
        // Fraction of strict historical-quantile rules with rates in
        // [15%, 50%] which would accept this mass. The area between the
        // two acceptance curves is signed. It is not an actual action.
        double area(long issue,double mass){
            int lower=0,due=0;
            for(int i=0;i<Math.min(count,ring.length);i++){
                if(issue-dates[i]>ring.length)continue;
                due++;
                if(ring[i]<mass)lower++;
            }
            int slot=count++%ring.length;
            ring[slot]=mass;dates[slot]=issue;
            return due<ScoreCalendarR24.MIN?0:Math.max(0,Math.min(1,(lower/(double)due-.5)/.35));
        }
        void age(int h,double w){
            value[h]*=w;variance[h]*=w*w;calibration[h]*=w;
            moved[h]*=w;coverage[h]*=w;
        }
        void learn(int h,double w,boolean hit,double parent,double after,double delta){
            double y=hit?1:0,gain=delta*(y-BREAK);
            double old=parent-y,updated=after-y;
            value[h]+=w*gain;variance[h]+=w*w*gain*gain;
            calibration[h]+=w*(old*old-updated*updated);
            moved[h]+=w*Math.abs(delta);coverage[h]+=w*delta;
        }
        boolean supported(){
            if(value[0]<-StrictMath.sqrt(1+variance[0])||value[1]<=0||calibration[1]<0)return false;
            for(int h=2;h<N;h++)if(moved[h]<12||value[h]<=StrictMath.sqrt(1+variance[h])
                    ||coverage[h]<-.5*moved[h]||calibration[h]<=0)return false;
            return true;
        }
    }
    private static final double BREAK=com.ethk3.novaonepro.AppConfig.MISS_LOSS/
            (com.ethk3.novaonepro.AppConfig.WIN_NET_PROFIT+com.ethk3.novaonepro.AppConfig.MISS_LOSS);
    final Timing timing=new Timing();
    private int last=-1;
    void clear(){
        last=-1;timing.clear();
        for(double[] x:new double[][]{gain,noise,different,vsBaseline,vsUniform})Arrays.fill(x,0.);
    }
    void advance(int row){
        if(row<last)throw new IllegalStateException("R24_RESPONSE_CLOCK");
        if(last==row)return;
        if(last>=0)for(int h=0;h<N;h++){
            double w=StrictMath.pow(.5,(row-last)/(double)HALF[h]);
            timing.age(h,w);
            gain[h]*=w;noise[h]*=w*w;different[h]*=w;
            vsBaseline[h]*=w;vsUniform[h]*=w;
        }
        last=row;
    }
    // proposed is a mask in the pre-recorded *parent rank* coordinates.
    void post(int row,int proposed,int rank,double probability,double parent,
              double baseMass,double revisedMass,double difference){
        if(last<=row||rank<0||rank>=10||Integer.bitCount(proposed)!=3||(proposed>>>10)!=0||
                !(probability>0&&probability<=1&&parent>0&&parent<=1))
            throw new IllegalArgumentException("R24_RESPONSE_SETTLEMENT");
        int delta=((proposed>>rank)&1)-(rank<3?1:0);
        double relative=StrictMath.log(probability)-StrictMath.log(parent);
        double absolute=StrictMath.log(probability*10);
        for(int h=0;h<N;h++){
            double w=StrictMath.pow(.5,(last-row-1)/(double)HALF[h]);
            timing.learn(h,w,rank<3,baseMass,revisedMass,difference);
            gain[h]+=w*delta;noise[h]+=w*w*delta*delta;
            if(proposed!=7)different[h]+=w;
            vsBaseline[h]+=w*relative;vsUniform[h]+=w*absolute;
        }
    }
    boolean supported(){
        if(gain[0]<-StrictMath.sqrt(noise[0]+1)||gain[1]<=0||vsBaseline[1]<=0)return false;
        for(int h=2;h<N;h++)if(different[h]<12||gain[h]<=StrictMath.sqrt(1+noise[h])
                ||vsBaseline[h]<=0||vsUniform[h]<=0)return false;
        return true;
    }
}
