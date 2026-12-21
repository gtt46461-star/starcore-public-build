package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.OrderFieldR24.*;

/**
 * One-step-ahead conditional Brier regression on the centered rank design.
 * At any disclosure the normal equation is
 * (I + sum X'X) b = sum X'(e_y - a).
 * Each sum runs over disclosed issues, never over hypothetical permutations.
 * The 10 rank-one updates solve one vector observation. No prediction is
 * made inside an update. A delayed label is paired with its issued geometry.
 * Only the predicted ordering is used. Fitted residuals are not probabilities.
 */
final class OrderFitR24 {
    final double[][] inverse=new double[DIM][DIM];
    final double[] projected=new double[DIM],beta=new double[DIM];
    int observations;
    OrderFitR24(){clear();}
    void clear(){
        observations=0;
        Arrays.fill(beta,0.);
        for(int j=0;j<DIM;j++){Arrays.fill(inverse[j],0.);inverse[j][j]=1.;}
    }
    double score(double[] x){
        double value=0.;
        for(int k=0;k<DIM;k++)value+=x[k]*beta[k];
        return value;
    }
    void order(double[] anchor,OrderFieldR24 design,double[] output,double[] values,int[] order){
        for(int i=0;i<K;i++){
            values[i]=anchor[i]+score(design.x[i]);
            need(Double.isFinite(values[i]));
        }
        sort(values,order);transport(anchor,design.a.order,order,output);
    }
    void accept(OrderFieldR24 design,double[] anchor,int label){
        need(label>=0&&label<K);
        for(int row=0;row<K;row++){
            var x=design.x[row];
            double w=1.;
            for(int i=0;i<DIM;i++){
                double[] line=inverse[i];double z=0.;
                for(int j=0;j<DIM;j++)z+=line[j]*x[j];
                projected[i]=z;w+=x[i]*z;
            }
            need(w>=1.-1.e-8&&Double.isFinite(w));
            double error=(row==label?1.:0.)-anchor[row]-score(x);
            for(int i=0;i<DIM;i++){
                double alpha=projected[i]/w;
                beta[i]+=alpha*error;
                for(int j=0;j<=i;j++)inverse[j][i]=inverse[i][j]-=alpha*projected[j];
            }
        }
        observations++;
    }
}
