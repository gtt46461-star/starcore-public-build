package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.DIM;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.K;

/**
 * Two learned coordinates appended to the eight cross-sectional fields.
 * Normal equations are evaluated under the distribution that was actually
 * available at issue. No label, held choice or controller update changes
 * those exposures afterwards. This matrix is a supervised score in the
 * local categorical Fisher metric. Its second output is leverage in that
 * same metric, independent of the fitted score's sign.
 */
final class FactorAxesR24 {
    static final int WIDTH=DIM+2;
    private final double[] information=new double[DIM*DIM],gradient=new double[DIM];
    private final double[] lower=new double[DIM*DIM],slope=new double[DIM];
    private final double[] mu=new double[DIM],work=new double[DIM];
    int observations;
    void reset(){
        observations=0;Arrays.fill(information,0.);Arrays.fill(gradient,0.);
    }
    private void mean(double[][] x,double[] p){
        for(int i=0;i<DIM;i++){
            double m=0.;
            for(int d=0;d<K;d++)m+=p[d]*x[i][d];
            mu[i]=m;
        }
    }
    void observe(double[][] x,double[] p,int mark){
        if(mark<0||mark>=K)throw new IllegalArgumentException("R24_FACTOR_MARK");
        mean(x,p);
        for(int i=0;i<DIM;i++){
            gradient[i]+=x[i][mark]-mu[i];
            for(int j=0;j<=i;j++){
                double v=0.;
                for(int d=0;d<K;d++)v+=p[d]*(x[i][d]-mu[i])*(x[j][d]-mu[j]);
                information[DIM*i+j]+=v;
            }
        }
        observations++;
    }
    private void factor(){
        // I + sum Cov_p(X), including off-diagonal correlations between
        // fields. Solve using forward substitution only. Neither inverse
        // nor a per-symbol normal equation has to be materialised.
        for(int i=0;i<DIM;i++){
            int at=i*DIM;double b=gradient[i];
            for(int j=0;j<=i;j++){
                double a=information[at+j];
                for(int k=0;k<j;k++)a-=lower[at+k]*lower[DIM*j+k];
                if(i==j){
                    double diag=StrictMath.sqrt(1.+a);
                    if(!(diag>0.))throw new IllegalStateException("R24_FACTOR_INFORMATION");
                    lower[at+i]=diag;slope[i]=b/diag;
                }else{
                    double entry=lower[at+j]=a/lower[DIM*j+j];
                    b-=entry*slope[j];
                }
            }
        }
    }
    void project(double[][] x,double[] p,double[][] coordinates){
        mean(x,p);factor();
        for(int d=0;d<K;d++){
            double score=0.,leverage=0.;
            for(int i=0;i<DIM;i++){
                double v=x[i][d]-mu[i];
                for(int j=0;j<i;j++)v-=lower[DIM*i+j]*work[j];
                work[i]=v/lower[DIM*i+i];
                score+=work[i]*slope[i];leverage+=work[i]*work[i];
            }
            if(!Double.isFinite(score)||!Double.isFinite(leverage))
                throw new IllegalStateException("R24_FACTOR_PROJECTION");
            coordinates[DIM][d]=score;coordinates[DIM+1][d]=leverage;
        }
    }
    static int ordered(double[] axis,int mask,int[] out){
        int n=0;
        for(int digit=0;digit<K;digit++)if((mask>>digit&1)!=0){
            double v=axis[digit];if(!Double.isFinite(v))throw new IllegalArgumentException("R24_FACTOR_NAN");
            int j=n++;
            while(j>0&&axis[out[j-1]]<v){out[j]=out[j-1];j--;}
            out[j]=digit;
        }
        return n;
    }
    static boolean separated(double a,double b){
        // Near-identical projected values cannot yield an order from a
        // floating-point accident or the numerical identity of a digit.
        return a>b&&a-b>1.e-10*Math.max(1.,Math.max(Math.abs(a),Math.abs(b)));
    }
}
