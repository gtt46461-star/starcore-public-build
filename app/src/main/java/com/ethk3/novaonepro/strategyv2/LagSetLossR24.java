package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;

/** Smooth support function of exactly three included slots. Let
 * F(p)=log(sum_{|S|=3} exp(K*sum_{j in S}p[j]))/K.
 * Its gradient is the vector of inclusion probabilities. The proper
 * score (p-e_y).grad F(p)-F(p) has expected excess equal to the Bregman
 * divergence from the truth. Adding the categorical log loss keeps
 * strict propriety. No pseudo-labels, slot-wise independence assumption,
 * extra credit for a fourth slot, or post-result choice of a triple.
 *
 * Forward/backward elementary symmetric polynomials and their directional
 * derivatives compute Hessian(F)*(p-e_y) in O(3*K) time, independent of
 * the 120 possible triples. Positive sums avoid cancellation at a vertex.
 * Uses only frozen issue probabilities, including for late settlements. */
final class LagSetLossR24 {
    final double[] w=new double[K],dw=new double[K];
    final double[] left=new double[K],pairs=new double[K],dl=new double[K],dp=new double[K];
    final double[] inclusion=new double[K],gradient=new double[K];
    double differentiate(double[] p,int at,int y){
        require(at>=0&&at+K<=p.length&&y>=0&&y<K);
        double a=0.,b=0.,c=0.,u=0.,v=0.,s=0.,total=0.;
        for(int i=0;i<K;i++){
            double prob=p[at+i];
            require(prob>=0.&&prob<=1.);total+=prob;
            left[i]=a;pairs[i]=b;dl[i]=u;dp[i]=v;
            double e=w[i]=StrictMath.exp(K*prob),d=dw[i]=e*K*(prob-(i==y?1.:0.));
            c+=b*e;s+=v*e+b*d;
            b+=a*e;v+=u*e+a*d;
            a+=e;u+=d;
        }
        require(Math.abs(total-1.)<=1.e-9&&c>0.);
        double mean=s/c,cross=0.,mass=0.;
        a=b=u=v=0.;
        for(int i=K-1;i>=0;i--){
            double e=w[i],d=dw[i];
            double q=pairs[i]+left[i]*a+b,r=dp[i]+dl[i]*a+left[i]*u+v;
            double inc=inclusion[i]=q*e/c;
            mass+=inc;
            double h=gradient[i]=(r*e+q*d)/c-inc*mean;
            cross+=p[at+i]*h;
            b+=a*e;v+=u*e+a*d;
            a+=e;u+=d;
        }
        require(Math.abs(mass-3.)<1.e-10&&Double.isFinite(cross));
        for(int i=0;i<K;i++)gradient[i]=p[at+i]*(gradient[i]-cross);
        return (mean-StrictMath.log(c))/K;
    }
}
