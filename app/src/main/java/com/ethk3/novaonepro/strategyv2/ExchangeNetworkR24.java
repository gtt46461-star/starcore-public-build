package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.RelationFrameR24.WIDTH;

/** Shared edge network for an exchange experiment. No digit embedding,
 * position bias or one-hot target. A receipt freezes both the edge
 * energies and the entire parameter vector. Delayed differentiation is
 * at issuance, never at a fit that already knows the answer. */
final class ExchangeNetworkR24 {
    static final int FIRST=4,SECOND=2;
    static final int LAYER=WIDTH,HIDDEN=LAYER+(WIDTH+1)*FIRST,
            HEAD=HIDDEN+(FIRST+1)*SECOND,SIZE=HEAD+SECOND;
    static final class Receipt {
        final double[] value=new double[CELLS],weights=new double[SIZE];
        final double[] p=new double[K];
        int mask,epoch;
        final double[] raw=new double[CELLS];
        final OrdinalCalibrationR24.Note note=new OrdinalCalibrationR24.Note();
        final double[] original=new double[K];
        boolean tilted;
        double scale;
    }
    // Hidden layers use a differentiable, bounded soft sign. The
    // derivative is (1-|output|)^2 including at zero.
    static double squash(double x){return x/(1.+Math.abs(x));}
    static double slope(double y){double d=1.-Math.abs(y);return d*d;}
    final boolean deep;
    final double[] weights=new double[SIZE],sum=new double[SIZE];
    final double[] hidden=new double[FIRST],last=new double[SECOND];
    final double[] grad=new double[SIZE],back=new double[FIRST];
    final ExchangeLossR24 loss=new ExchangeLossR24();
    int epoch,steps;
    ExchangeNetworkR24(boolean include){deep=include;reset();}
    void reset(){
        Arrays.fill(weights,0.);Arrays.fill(sum,0.);
        if(deep){
            // Orthogonal signed input and hidden directions. Both the
            // direct and residual heads start at exactly zero energy.
            for(int i=0;i<FIRST;i++)for(int j=0;j<WIDTH;j++)
                weights[LAYER+(WIDTH+1)*i+j]=((Integer.bitCount((i+1)&j)&1)==0?1.:-1.)/StrictMath.sqrt(WIDTH);
            for(int i=0;i<SECOND;i++)for(int j=0;j<FIRST;j++)
                weights[HIDDEN+(FIRST+1)*i+j]=((Integer.bitCount(i&j)&1)==0?1.:-1.)/StrictMath.sqrt(FIRST);
        }
        steps=0;epoch++;
    }
    // For a signed reversal, retain the learned feature extractor but
    // change the orientation of both heads. The old optimizer, label
    // count and any eligibility are never imported. Squash is odd.
    void reverseFrom(Receipt ticket){
        reset();
        System.arraycopy(ticket.weights,0,weights,0,SIZE);
        for(int j=0;j<WIDTH;j++)weights[j]=-weights[j];
        for(int j=HEAD;j<SIZE;j++)weights[j]=-weights[j];
    }
    double forward(double[] x,int a,double[] w){
        double y=0.;
        for(int i=0;i<WIDTH;i++)y+=x[a+i]*w[i];
        if(!deep)return y;
        for(int i=0;i<FIRST;i++){
            int r=LAYER+(WIDTH+1)*i;
            double v=w[r+WIDTH];
            for(int j=0;j<WIDTH;j++)v+=x[a+j]*w[r+j];
            hidden[i]=squash(v);
        }
        for(int i=0;i<SECOND;i++){
            int r=HIDDEN+(FIRST+1)*i;
            double v=w[r+FIRST];
            for(int j=0;j<FIRST;j++)v+=hidden[j]*w[r+j];
            last[i]=squash(v);
            y+=w[HEAD+i]*last[i];
        }
        return y;
    }
    void issue(double[] x,Receipt ticket){
        System.arraycopy(weights,0,ticket.weights,0,SIZE);ticket.epoch=epoch;ticket.tilted=false;
        for(int k=0;k<CELLS;k++)ticket.value[k]=4.*squash(.25*forward(x,k*WIDTH,ticket.weights));
    }
    void differentiate(boolean rotation,double[] x,int[] answer,Receipt f){
        differentiate(rotation,x,answer,f,null);
    }
    void differentiate(boolean rotation,double[] x,int[] answer,Receipt f,CircuitMetricR24 metric){
        need((metric!=null)==f.tilted);
        loss.compute(rotation,f.value,answer);
        double[] delta=metric==null?loss.change:metric.backward(f,loss.change);
        double[] logits=metric==null?f.value:f.raw;
        double[] w=f.weights;
        Arrays.fill(grad,0.);
        for(int k=0;k<CELLS;k++){
            int a=k*WIDTH;
            double g=delta[k]*slope(logits[k]*.25);
            if(g==0.)continue;
            for(int j=0;j<WIDTH;j++)grad[j]+=g*x[a+j];
            if(!deep)continue;
            forward(x,a,w);
            Arrays.fill(back,0.);
            for(int i=0;i<SECOND;i++){
                grad[HEAD+i]+=g*last[i];
                double t=g*w[HEAD+i]*slope(last[i]);
                int r=HIDDEN+(FIRST+1)*i;
                for(int j=0;j<FIRST;j++){
                    grad[r+j]+=t*hidden[j];
                    back[j]+=t*w[r+j];
                }
                grad[r+FIRST]+=t;
            }
            for(int i=0;i<FIRST;i++){
                int r=LAYER+(WIDTH+1)*i;
                double t=back[i]*slope(hidden[i]);
                for(int j=0;j<WIDTH;j++)grad[r+j]+=t*x[a+j];
                grad[r+WIDTH]+=t;
            }
        }
    }
    boolean learn(boolean rotation,double[] x,int[] answer,Receipt f){
        return learn(rotation,x,answer,f,null);
    }
    boolean learn(boolean rotation,double[] x,int[] answer,Receipt f,CircuitMetricR24 metric){
        if(epoch!=f.epoch)return false;
        differentiate(rotation,x,answer,f,metric);
        double norm=0.;
        for(double g:grad)norm+=g*g;
        need(Double.isFinite(norm));
        if(norm==0.)return false;
        double scale=1./Math.max(1.,StrictMath.sqrt(norm));
        for(int i=0;i<SIZE;i++){
            double g=grad[i]*scale;
            sum[i]+=g*g;
            weights[i]+=g/StrictMath.sqrt(1.+sum[i]);
        }
        steps++;
        return true;
    }
}
