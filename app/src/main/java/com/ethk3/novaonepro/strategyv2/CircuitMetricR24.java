package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.Receipt;
import static com.ethk3.novaonepro.strategyv2.RelationFrameR24.*;

/**
 * A target-conditional tangent space at the actually issued baseline.
 * For each of the other positions and every unordered slot pair, take
 * the Hessian of the two possible assignments at their conditional odds.
 * This sums 405 rank-one contributions. The response label is not an
 * operand. Row and column intercepts are exactly in the null space.
 *
 * Project the new energy off both input directions AND the learned
 * nonlinear baseline. Carry only the innovation as an exponential tilt
 * of the incumbent law. Differentiation applies the transpose of this
 * generally non-symmetric projection. The baseline has its own loss.
 */
final class CircuitMetricR24 {
    final double[][] basis=new double[3][CELLS],dual=new double[3][CELLS];
    final double[] work=new double[CELLS],gradient=new double[CELLS];
    final double[] odds=new double[K];
    int rank;
    Receipt offset;
    void prepare(Receipt base,double[] x,int at){
        need(at>=0&&at<K&&!base.tilted);
        rank=0;offset=base;
        for(int i=0;i<CELLS;i++){
            basis[0][i]=x[i*WIDTH+L];
            basis[1][i]=x[i*WIDTH+B];
            basis[2][i]=base.value[i];
        }
        for(double[] v:dual)Arrays.fill(v,0.);
        int a=K*at;
        for(int j=0;j<K;j++)if(j!=at){
            int b=K*j;
            for(int i=0;i<K;i++)odds[i]=StrictMath.exp(base.value[a+i]-base.value[b+i]);
            for(int m=0;m<K;m++)for(int n=m+1;n<K;n++){
                double p=odds[m]/(odds[m]+odds[n]),f=p*(1.-p);
                for(int k=0;k<3;k++){
                    double[] v=basis[k],u=dual[k];
                    double change=f*((v[a+m]-v[b+m])-(v[a+n]-v[b+n]));
                    u[a+m]+=change;u[b+n]+=change;u[a+n]-=change;u[b+m]-=change;
                }
            }
        }
        for(int k=0;k<3;k++){
            // The rectangular contrasts are insensitive to the two
            // intercepts. Remove those before normalizing the direction.
            center(basis[k]);
            double norm=dot(basis[k],dual[k]);
            for(int pass=0;pass<2;pass++)for(int b=0;b<rank;b++){
                double d=dot(basis[k],dual[b]);
                for(int t=0;t<CELLS;t++){
                    basis[k][t]-=d*basis[b][t];
                    dual[k][t]-=d*dual[b][t];
                }
            }
            double d=dot(basis[k],dual[k]);
            need(Double.isFinite(d));
            if(d<=1.e-10*Math.max(1.,norm))continue;
            double scale=1./StrictMath.sqrt(d);
            for(int t=0;t<CELLS;t++){
                basis[rank][t]=basis[k][t]*scale;
                dual[rank][t]=dual[k][t]*scale;
            }
            rank++;
        }
    }
    static void center(double[] v){
        for(int i=0;i<K;i++){
            double m=0.;
            for(int j=0;j<K;j++)m+=v[i*K+j];
            for(int j=0;j<K;j++)v[i*K+j]-=m/K;
        }
        for(int i=0;i<K;i++){
            double m=0.;
            for(int j=0;j<K;j++)m+=v[j*K+i];
            for(int j=0;j<K;j++)v[j*K+i]-=m/K;
        }
    }
    void forward(Receipt ticket){
        need(offset!=null&&!ticket.tilted);
        System.arraycopy(ticket.value,0,ticket.raw,0,CELLS);
        double[] a=ticket.value;
        center(a);
        for(int k=0;k<rank;k++){
            double factor=dot(dual[k],a);
            for(int i=0;i<CELLS;i++)a[i]-=factor*basis[k][i];
        }
        ticket.scale=1./StrictMath.sqrt(1.+dot(a,a)/(K-1.));
        for(int i=0;i<CELLS;i++)a[i]=offset.value[i]+ticket.scale*a[i];
        ticket.tilted=true;
    }
    double[] backward(Receipt ticket,double[] g){
        need(ticket.tilted&&offset!=null);
        for(int i=0;i<CELLS;i++)work[i]=ticket.value[i]-offset.value[i];
        double s=dot(work,g)/(K-1.);
        for(int i=0;i<CELLS;i++)gradient[i]=(g[i]-s*work[i])*ticket.scale;
        for(int k=rank-1;k>=0;k--){
            double d=dot(basis[k],gradient);
            for(int i=0;i<CELLS;i++)gradient[i]-=d*dual[k][i];
        }
        center(gradient);return gradient;
    }
    private static double dot(double[] x,double[] y){return RelationFrameR24.dot(x,y);}
}
