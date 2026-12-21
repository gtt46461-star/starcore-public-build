package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;

/** Conditional composite likelihood of an entire assignment. For a
 * pair condition on all other edges and their two unused slots. For a
 * triple also condition on parity, leaving two directed rotations and
 * the observation. One unit of gradient, never 45 or 120 samples. */
final class ExchangeLossR24 {
    static final int PAIRS=45,TRIPLES=120;
    static final double TWO=StrictMath.log(2.),THREE=StrictMath.log(3.);
    final double[] change=new double[CELLS];
    double gain;
    int alternatives;
    void compute(boolean cycles,double[] energy,int[] permutation){
        need(energy.length==CELLS);
        int occupied=0;
        for(int i=0;i<K;i++){
            int u=permutation[i];
            need(u>=0&&u<K);occupied|=1<<u;
        }
        need(occupied==1023);
        int count=0;
        double ll=0.;
        double[] d=change;
        Arrays.fill(d,0.);
        for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
            int x=permutation[i],y=permutation[j];
            int a=i*K+x,b=j*K+y,u=i*K+y,v=j*K+x;
            double own=energy[a]+energy[b];
            if(!cycles){
                double delta=energy[u]+energy[v]-own;
                double z=Math.max(0.,delta);
                double q=StrictMath.exp(delta-z),sum=StrictMath.exp(-z)+q;
                double p=q/sum;
                d[a]+=p;d[b]+=p;d[u]-=p;d[v]-=p;
                ll+=TWO-z-StrictMath.log(sum);count++;
                continue;
            }
            for(int k=j+1;k<K;k++){
                int w=permutation[k];
                int c=k*K+w,r=j*K+w,s=k*K+x,t=k*K+y,h=i*K+w;
                double match=own+energy[c];
                double forward=energy[u]+energy[r]+energy[s]-match;
                double reverse=energy[v]+energy[t]+energy[h]-match;
                double z=Math.max(0.,Math.max(forward,reverse));
                double p=StrictMath.exp(forward-z),q=StrictMath.exp(reverse-z);
                double sum=StrictMath.exp(-z)+p+q;
                p/=sum;q/=sum;
                d[u]-=p;d[r]-=p;d[s]-=p;
                d[v]-=q;d[t]-=q;d[h]-=q;
                d[a]+=p+q;d[b]+=p+q;d[c]+=p+q;
                ll+=THREE-z-StrictMath.log(sum);count++;
            }
        }
        need(count==(cycles?TRIPLES:PAIRS)&&Double.isFinite(ll));
        for(int i=0;i<CELLS;i++)d[i]/=count;
        gain=ll/count;
        alternatives=cycles?count*2:count;
    }
}
