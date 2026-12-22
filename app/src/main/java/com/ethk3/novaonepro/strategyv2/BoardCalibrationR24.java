package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/**
 * Two distinct questions. Does the ordered assignment improve the joint
 * log score on arriving draws? Does a row's relative residual predict
 * anything on its NEXT receipt? A global calibration error is never
 * evidence that a particular physical row is permanently unsuitable.
 */
final class BoardCalibrationR24 {
    static final int H=4;
    static final double LOG_UNIFORM_COST=StrictMath.log(3628800.);
    static final class Stamp {
        final double[] logEdge=new double[CELL],prior=new double[H];
        final double[] proposed=new double[H*K],adjusted=new double[K];
        double logNorm,share;
    }
    final double[] logKeep=new double[H],odds=new double[H],weight=new double[H];
    final double[] count=new double[H],sumSqWeight=new double[H],sumNorm=new double[H];
    final double[] residual=new double[H*K],trial=new double[H],support=new double[H];
    final double[] truth=new double[K];
    int through=-1,received;
    BoardCalibrationR24(){
        for(int h=0;h<H;h++){
            logKeep[h]=StrictMath.log(.5)/SPANS[h];
            weight[h]=1./H;
        }
    }
    void age(int t){
        if(t==through)return;
        if(t<through)throw new IllegalStateException("ORDER_CALENDAR");
        for(int h=0;h<H;h++){
            double d=through<0?1.:StrictMath.exp(logKeep[h]*(t-through));
            count[h]*=d;sumSqWeight[h]*=d*d;sumNorm[h]*=d;
            trial[h]*=d;support[h]*=d;
            for(int i=h*K;i<h*K+K;i++)residual[i]*=d;
            // A regime change forgets the previously selected model
            // and allows either expert to recover from a wrong run.
            double p=.5+d*(1./(1.+StrictMath.exp(-odds[h]))-.5);
            odds[h]=StrictMath.log(p/(1.-p));
        }
        through=t;
    }
    void project(int issued,Stamp s,double normal,double[] potential,double[] marginal){
        age(issued);
        s.logNorm=StrictMath.log(normal);s.share=0.;
        for(int h=0;h<H;h++){
            s.prior[h]=1./(1.+StrictMath.exp(-odds[h]));
            s.share+=weight[h]*s.prior[h];
        }
        for(int e=0;e<CELL;e++){
            s.logEdge[e]=StrictMath.log(potential[e]);
            marginal[e]=1./K+s.share*(marginal[e]-1./K);
        }
    }
    // Empirical dispersion across all ten rows, minus sampling noise
    // computed from complete historical residual vectors. No individual
    // row is a separate unit of evidence. The neutral action is zero.
    void propose(Stamp s){
        java.util.Arrays.fill(s.adjusted,0.);
        for(int h=0;h<H;h++){
            double n=count[h],level=0.;
            int off=h*K;
            for(int i=off;i<off+K;i++)level+=residual[i]*residual[i];
            double noise=n>0.?sumNorm[h]*sumSqWeight[h]/n:0.;
            double shrink=level<=noise?0.:(1.-noise/level)/(n+1.);
            // Estimate how much of this proposal transfers on later
            // tickets. Consistent reversals switch off the correction.
            double use=Math.min(1.,Math.max(0.,support[h]/(1.+trial[h])));
            for(int i=0;i<K;i++){
                double v=s.proposed[off+i]=shrink*residual[off+i];
                s.adjusted[i]+=use*v/H;
            }
        }
        double high=0.;
        for(double x:s.adjusted)high=Math.max(high,x);
        for(int i=0;i<K;i++)s.adjusted[i]-=high;
    }
    void reveal(Ticket q,Stamp s,int[] y,int t){
        age(t);
        double joint=LOG_UNIFORM_COST-s.logNorm,avg=0.;
        for(int i=0;i<K;i++){
            int symbol=y[i]-1;
            joint+=s.logEdge[i*K+symbol];
            avg+=(truth[i]=((q.masks[i]>>>symbol)&1)-q.mass[i])/K;
        }
        double norm=0.;
        for(int i=0;i<K;i++){
            truth[i]-=avg;
            norm+=truth[i]*truth[i];
        }
        double total=0.;
        // One likelihood ratio per *whole matching*. Log potentials are
        // bounded by four so the ratio remains in floating point range.
        double ratio=StrictMath.exp(joint);
        for(int h=0;h<H;h++){
            double w=StrictMath.exp(logKeep[h]*(t-q.issued-1));
            odds[h]=Math.max(-24.,Math.min(24.,odds[h]+w*joint));
            double evidence=(1.-s.prior[h])+s.prior[h]*ratio;
            total+=(weight[h]*=StrictMath.pow(evidence,w));
            count[h]+=w;sumSqWeight[h]+=w*w;sumNorm[h]+=w*norm;
            for(int i=0;i<K;i++){
                int id=h*K+i;
                double v=s.proposed[id];
                trial[h]+=w*v*v;support[h]+=w*v*truth[i];
                residual[id]+=w*truth[i];
            }
        }
        for(int h=0;h<H;h++)weight[h]=.99*weight[h]/total+.01/H;
        received++;
    }
}
