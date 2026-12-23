package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardSpectrumSpaceR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.SPANS;

/**
 * Joint class forecasts. Per horizon compare a marginal model with a
 * Markov kernel conditioned on the current pre-draw transport. Each stores
 * the probability it actually assigned to EVERY possible future class.
 * Delayed feedback can arrive out of order, but cannot score a refit.
 */
final class BoardSpectrumWindowsR24 {
    static final int MODELS=2*SPANS.length;
    static final class Stamp {
        int issued=-1,pivot,context;
        double mix;
        boolean changed;
        final double[] mass=new double[MODELS*BINS];
    }

    static final class Window {
        final int width;
        final int[] ring;
        final int[] count=new int[BINS],context=new int[BINS],pair=new int[BINS*BINS];
        int now=-1,n;
        Window(int width){this.width=width;ring=new int[width];}
        void tick(int t){
            if(now>t||t<0)throw new IllegalArgumentException("SPECTRUM_CLOCK");
            // At t, include only disclosed labels issued on [t-width,t).
            if(now>=0){
                for(int k=now;k<t&&k-now<width;k++){
                    int slot=k%width,edge=ring[slot]-1;
                    if(edge>=0){
                        ring[slot]=0;--n;
                        --count[edge%BINS];--context[edge/BINS];--pair[edge];
                    }
                }
            }
            now=t;
        }
        void update(int origin,int state,int event){
            if(origin>=now)throw new IllegalArgumentException("SPECTRUM_CAUSAL");
            if(origin<now-width)return;
            int edge=state*BINS+event,slot=origin%width;
            if(ring[slot]!=0)throw new IllegalArgumentException("SPECTRUM_DUPLICATE");
            ring[slot]=edge+1;++n;++count[event];++context[state];++pair[edge];
        }
        void distribution(Stamp q,int index,double[] reference){
            int at=index*BINS,s=q.context;
            int offset=s*BINS;
            // Symmetric treatment of permutations, not of uneven bins.
            // One prior unit per degree of freedom in the class simplex.
            double prior=BINS-1.;
            for(int b=0;b<BINS;b++){
                double a=prior*reference[b];
                q.mass[at+b]=(a+count[b])/(prior+n);
                q.mass[at+BINS+b]=(a+pair[offset+b])/(prior+context[s]);
            }
        }
    }

    final Window[] history=new Window[SPANS.length];
    final double[] reference=new double[BINS],combined=new double[BINS];
    // A hidden Markov mixture over both predictor and persistence time.
    // Every predictor competes on the same issued outcomes. Comparing
    // sums over unequal histories would bake in an advantage for long
    // spans and make several hundred contrary arrivals count for little.
    final double[][] regime=new double[SPANS.length][MODELS+1];
    final double[] weight=new double[MODELS+1],evidence=new double[MODELS+1];
    static double initial(int model){return (model==MODELS?.5:.5/MODELS)/SPANS.length;}
    int now=-1,settled;
    BoardSpectrumWindowsR24(BoardSpectrumSpaceR24 space){
        for(int b=0;b<BINS;b++)reference[b]=(double)space.size[b]/TOTAL;
        for(int h=0;h<SPANS.length;h++){
            history[h]=new Window(SPANS[h]);
            for(int i=0;i<=MODELS;i++)regime[h][i]=initial(i);
        }
    }
    // The stream resets on any break in consecutive ordinals. Within a
    // segment a row is one issue, even if it has no available feedback.
    void tick(int t){
        if(t==now)return;
        for(Window window:history)window.tick(t);
        if(now>=0){
            // Each run has a geometric lifetime. At a boundary redistribute
            // its mass over every horizon, kernel, duration and the null.
            for(int step=now;step<t;step++){
                double move=0.;
                for(int h=0;h<SPANS.length;h++)for(int i=0;i<=MODELS;i++){
                    double x=regime[h][i]/SPANS[h];
                    regime[h][i]-=x;move+=x;
                }
                for(double[] row:regime)for(int i=0;i<=MODELS;i++)row[i]+=move*initial(i);
            }
        }
        now=t;
    }
    void predict(Stamp q,int t,int context){
        tick(t);
        q.issued=t;q.context=context;q.mix=0.;
        for(int h=0;h<history.length;h++)history[h].distribution(q,2*h,reference);
        Arrays.fill(weight,0.);
        for(double[] row:regime)for(int i=0;i<=MODELS;i++)weight[i]+=row[i];
        double sum=0.;
        for(int i=0;i<MODELS;i++)sum+=weight[i];
        double nullMass=weight[MODELS];
        if(settled<SPANS[0]||sum<=nullMass)return;
        q.mix=(sum-nullMass)/(sum+nullMass);
        Arrays.fill(combined,0.);
        for(int i=0;i<MODELS;i++)for(int b=0;b<BINS;b++)
            combined[b]+=weight[i]/sum*q.mass[i*BINS+b];
    }
    void reveal(Stamp q,int outcome,int t){
        int from=q.issued;
        if(from<0||from>=t||outcome<0||outcome>=BINS)throw new IllegalArgumentException("SPECTRUM_TICKET");
        tick(t);
        int age=t-from-1;
        Arrays.fill(evidence,1.);
        for(int h=0;h<history.length;h++){
            Window w=history[h];
            if(age>=w.width)continue;
            w.update(from,q.context,outcome);
            for(int i=h*2;i<h*2+2;i++){
                double ratio=q.mass[i*BINS+outcome]/reference[outcome];
                if(!(ratio>0.)||!Double.isFinite(ratio))throw new IllegalStateException("SPECTRUM_LIKELIHOOD");
                // The prior receipt gives a likelihood ratio on one
                // legal board. Down-weight delayed evidence by its age.
                evidence[i]=age==0?ratio:StrictMath.pow(ratio,StrictMath.exp(-(double)age/w.width));
            }
        }
        if(age<SPANS[SPANS.length-1]){
            double sum=0.;
            for(double[] row:regime)for(int i=0;i<=MODELS;i++)sum+=(row[i]*=evidence[i]);
            if(!(sum>0.)||!Double.isFinite(sum))throw new IllegalStateException("SPECTRUM_POSTERIOR");
            for(double[] row:regime)for(int i=0;i<=MODELS;i++)row[i]/=sum;
            ++settled;
        }
        q.issued=-1;
    }
}
