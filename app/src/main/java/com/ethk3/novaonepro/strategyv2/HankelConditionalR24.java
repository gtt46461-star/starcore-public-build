package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.N;
import static com.ethk3.novaonepro.strategyv2.HankelIssueR24.Law;
import static com.ethk3.novaonepro.strategyv2.HankelIssueR24.SCALE;
import static com.ethk3.novaonepro.strategyv2.HankelProgramR24.Cut;

/**
 * Disintegrate the matching distribution at the requested row.
 *
 * P(Y=j) = exp(E[r,j]) perm(exp(E)[-r,-j]) / Z
 *
 * Centering eliminates the common normalizer. The second coordinate
 * is therefore the conditional opportunity cost imposed by the other
 * nine positions. Remove its projection on the direct energy under
 * the ORIGINAL target measure. A new term is a normalized tilt of
 * this measure. P(permutation | Y) is exactly preserved, so its gain
 * in joint log score equals its gain at the requested position.
 * The tape of observed whole assignments is unchanged.
 */
final class HankelConditionalR24 {
    final double[] direct=new double[N],other=new double[N];
    private final int[] order=new int[N];
    private final int row;
    private final boolean site,minor;
    int switches,inputs,rankTwo,answered,proposals,exams,selected,declined,applied,up,down;
    double gain;
    HankelConditionalR24(int target,Cut cut){
        row=target*N;
        site=cut!=Cut.NO_SITE;minor=cut!=Cut.NO_MINOR&&cut!=Cut.NO_ASSIGNMENT;
    }
    static Law original(HankelIssueR24 f){
        return f.window.used>0?f.window.applied:f.window.initial;
    }
    static double dot(double[] x,double[] y,double[] p){
        double z=0.;
        for(int i=0;i<N;i++)z+=x[i]*y[i]*p[i];
        return z;
    }
    private static double normalize(double[] x,double[] p){
        double center=0.;
        for(int j=0;j<N;j++)center+=x[j]*p[j];
        double hi=0.;
        for(int j=0;j<N;j++)hi=Math.max(hi,Math.abs(x[j]-=center));
        double v=dot(x,x,p);
        if(!Double.isFinite(v))throw new IllegalArgumentException("R24_CONDITIONAL_ROW");
        if(v<=1.e-20){Arrays.fill(x,0.);return 0.;}
        double scale=Math.max(StrictMath.sqrt(v),hi/N);
        for(int j=0;j<N;j++)x[j]/=scale;
        return dot(x,x,p);
    }
    int prepare(HankelIssueR24 f){
        var base=original(f);
        double[] p=base.p;
        for(int j=0;j<N;j++){
            if(!(p[j]>0.&&p[j]<1.))throw new IllegalArgumentException("R24_CONDITIONAL_PRIOR");
            double local=SCALE*(base.u*f.a[row+j]+base.v*f.b[row+j]);
            direct[j]=site?local:0.;
            other[j]=minor?StrictMath.log(p[j])-local:0.;
        }
        double width=normalize(direct,p);
        if(width>0.){
            double slope=dot(direct,other,p)/width;
            for(int j=0;j<N;j++)other[j]-=slope*direct[j];
        }
        double depth=normalize(other,p);
        return (width>0.?1:0)+(depth>0.?1:0);
    }
    void evaluate(HankelIssueR24 f,Law out,double one,double two){
        var base=original(f);
        if(out==base)throw new IllegalArgumentException("R24_CONDITIONAL_ALIAS");
        double hi=0.;
        for(int j=0;j<N;j++)hi=Math.max(hi,Math.abs(out.p[j]=one*direct[j]+two*other[j]));
        double z=0.,limit=StrictMath.log(N);
        double scale=hi<=limit?1.:limit/hi;
        if(hi==0.){
            // Preserve exact ties and canonical ordering at the null.
            System.arraycopy(base.p,0,out.p,0,N);
            out.u=out.v=out.expectedU=out.expectedV=out.logZ=0.;
            out.k3=base.k3;return;
        }
        for(int j=0;j<N;j++)z+=out.p[j]=base.p[j]*StrictMath.exp(out.p[j]*scale);
        out.logZ=StrictMath.log(z);
        out.u=one*scale;out.v=two*scale;out.expectedU=out.expectedV=0.;
        for(int j=0;j<N;j++){
            double p=out.p[j]/=z;
            out.expectedU+=p*direct[j];out.expectedV+=p*other[j];
        }
        out.k3=AllocationExchangeR24.mask(out.p,order);
    }
    void observe(HankelIssueR24 f,int actual){
        answered++;
        if(f.depth==0||!f.emitted)return;
        var base=original(f);
        double delta=f.full.log(direct[actual],other[actual]);
        if(Math.abs(StrictMath.log(f.full.p[actual]/base.p[actual])-delta)>1.e-10)
            throw new IllegalStateException("R24_CONDITIONAL_GAIN");
        applied++;gain+=delta;
        if(f.full.hit(actual)>base.hit(actual))up++;
        if(f.full.hit(actual)<base.hit(actual))down++;
    }
    java.util.List<Object> summary(){
        return Arrays.asList(switches,inputs,rankTwo,answered,proposals,exams,selected,declined,applied,up,down,gain);
    }
}
