package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.HankelTraceR24.TERMS;

/** Both matching responses share the same inverse lag Gram matrix.
 * Freeze the forecast, including predictive leverage, at issue. The
 * posterior update below can arrive in any visibility order. */
final class HankelRegressionR24 {
    private final double[] inverse=new double[TERMS*TERMS];
    private final double[] direction=new double[TERMS],u=new double[TERMS],v=new double[TERMS];
    private double predictionU,predictionV;
    // Out-of-sample 2 by 2 transfer matrix. Its inputs are the two
    // forecasts frozen before the corresponding permutation was visible.
    // Keep the full Gram matrix so highly correlated errors do not get
    // counted independently. Identity regularization, zero prior mean.
    private double aa,ab,bb,au,av,bu,bv;
    int rows;
    double energy,alignment;
    HankelRegressionR24(){clear();}
    void clear(){
        rows=0;energy=alignment=0.;
        aa=bb=1.;ab=au=av=bu=bv=0.;
        Arrays.fill(u,0.);Arrays.fill(v,0.);Arrays.fill(inverse,0.);
        for(int i=0;i<TERMS;i++)inverse[i*TERMS+i]=1.;
    }
    private double prepare(double[] x){
        double variance=1.,a=0.,b=0.;
        for(int j=0;j<TERMS;j++){
            double s=0.;int p=j*TERMS;
            for(int i=0;i<TERMS;i++)s+=inverse[p+i]*x[i];
            direction[j]=s;variance+=s*x[j];
            a+=x[j]*u[j];b+=x[j]*v[j];
        }
        if(!(variance>.999999&&Double.isFinite(variance+a+b)))
            throw new IllegalStateException("R24_HANKEL_LEVERAGE");
        predictionU=a;predictionV=b;
        return variance;
    }
    void read(double[] x,double[] issued){
        double scale=1./prepare(x);
        issued[0]=predictionU*scale;issued[1]=predictionV*scale;
    }
    void transfer(double[] issued,double[] out){
        double det=aa*bb-ab*ab;
        if(!(det>0.&&Double.isFinite(det)))throw new IllegalStateException("R24_HANKEL_GRAM");
        double a=(bb*issued[0]-ab*issued[1])/det;
        double b=(aa*issued[1]-ab*issued[0])/det;
        out[0]=a*au+b*bu;out[1]=a*av+b*bv;
    }
    // Retain the pooled fit as a matched ablation, including its flat
    // outputs whenever the sum of correlations is nonpositive.
    double weight(){
        return Math.max(0.,Math.min(1.,alignment/(1.+energy)));
    }
    void learn(double[] x,double[] issued,double a,double b){
        if(!Double.isFinite(a+b+issued[0]+issued[1]))throw new IllegalArgumentException("R24_HANKEL_LABEL");
        double scale=1./prepare(x);
        double x0=issued[0],x1=issued[1];
        aa+=x0*x0;bb+=x1*x1;ab+=x0*x1;
        au+=a*x0;av+=b*x0;bu+=a*x1;bv+=b*x1;
        alignment+=a*issued[0]+b*issued[1];
        energy+=issued[0]*issued[0]+issued[1]*issued[1];rows++;
        a-=predictionU;b-=predictionV;
        for(int j=0;j<TERMS;j++){
            double step=direction[j]*scale;
            u[j]+=step*a;v[j]+=step*b;
            for(int i=0;i<=j;i++){
                double t=inverse[j*TERMS+i]-step*direction[i];
                inverse[j*TERMS+i]=inverse[i*TERMS+j]=t;
            }
        }
    }
}
