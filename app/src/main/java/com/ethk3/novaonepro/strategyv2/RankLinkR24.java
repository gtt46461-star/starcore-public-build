package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.RankHistoryR24.*;

/**
 * Cross-time response in the two fields' own rank coordinates. An edge
 * exists only when the immediately preceding mark was already visible
 * at forecast time. Never derive a regressor at settlement or connect
 * across an empty issue. Statistics are additive by target issue.
 */
final class RankLinkR24 {
    int n;
    final double[] lag=new double[MAIN],current=new double[MAIN];
    final double[] inner=new double[MAIN*MAIN],cross=new double[MAIN*MAIN];
    void clear(){
        n=0;Arrays.fill(lag,0.);Arrays.fill(current,0.);
        Arrays.fill(inner,0.);Arrays.fill(cross,0.);
    }
    void update(double[] past,double[][] x,int label){
        n++;
        for(int j=0;j<MAIN;j++){
            lag[j]+=past[j];current[j]+=x[j][label];
            for(int k=0;k<=j;k++)inner[j*MAIN+k]+=past[j]*past[k];
            for(int k=0;k<MAIN;k++)cross[j*MAIN+k]+=past[j]*x[k][label];
        }
    }
    void add(RankLinkR24 r){
        n+=r.n;
        for(int j=0;j<MAIN;j++){lag[j]+=r.lag[j];current[j]+=r.current[j];}
        for(int j=0;j<inner.length;j++){inner[j]+=r.inner[j];cross[j]+=r.cross[j];}
    }
    static final class Regression {
        private final RankLinkR24 data=new RankLinkR24();
        private final double[] bound=new double[MAIN*MAIN],whitened=new double[MAIN*MAIN];
        private final double[] query=new double[MAIN];
        private final double[] delta=new double[MAIN];
        double gain,penalty;
        void reset(){data.clear();gain=penalty=0.;}
        void observe(RankLinkR24 part){data.add(part);}
        /**
         * Let L L' be the ridged past scatter and H H' the mean current
         * information. Whiten the centred cross moment C on BOTH sides:
         * T = L^-1 C H^-T. The fitted increment at u is H^-T T' L^-1 u.
         * Pay for all four response coordinates and a distinct matrix.
         * The quadratic description score below is for prediction only.
         */
        boolean project(double[] past,Estimate response){
            gain=penalty=0.;int n=data.n;
            if(n<=MAIN||response.n<n)return false;
            double sqrtN=StrictMath.sqrt(response.n);
            for(int j=0;j<MAIN;j++){
                int at=j*MAIN;
                double u=past[j]-data.lag[j]/n;
                for(int k=0;k<=j;k++){
                    double a=data.inner[at+k]-data.lag[j]*data.lag[k]/n;
                    for(int i=0;i<k;i++)a-=bound[at+i]*bound[k*MAIN+i];
                    if(k==j){
                        double d=StrictMath.sqrt(1.+a);
                        if(!(d>0.))throw new IllegalStateException("R24_LAG_GRAM");
                        bound[at+j]=d;query[j]=u/d;
                        penalty+=2.*MAIN*StrictMath.log(d);
                    }else{
                        bound[at+k]=a/bound[k*MAIN+k];u-=bound[at+k]*query[k];
                    }
                }
            }
            for(int k=0;k<MAIN;k++)for(int j=0;j<MAIN;j++){
                double c=data.cross[j*MAIN+k]-data.lag[j]*data.current[k]/n;
                for(int i=0;i<j;i++)c-=bound[j*MAIN+i]*whitened[i*MAIN+k];
                whitened[j*MAIN+k]=c/bound[j*MAIN+j];
            }
            Arrays.fill(delta,0.);
            for(int j=0;j<MAIN;j++)for(int k=0;k<MAIN;k++){
                double c=whitened[j*MAIN+k]*sqrtN;
                for(int i=0;i<k;i++)c-=response.factor[k*MAIN+i]*whitened[j*MAIN+i];
                double v=c/response.factor[k*MAIN+k];
                whitened[j*MAIN+k]=v;gain+=v*v;delta[k]+=query[j]*v;
            }
            if(!(gain>penalty))return false;
            for(int k=MAIN-1;k>=0;k--){
                double x=delta[k]*sqrtN;
                for(int i=k+1;i<MAIN;i++)x-=response.factor[i*MAIN+k]*delta[i];
                delta[k]=x/response.factor[k*MAIN+k];
            }
            double fraction=1.-penalty/gain;
            for(int k=0;k<MAIN;k++)response.coefficient[k]+=fraction*delta[k];
            return true;
        }
    }
}
