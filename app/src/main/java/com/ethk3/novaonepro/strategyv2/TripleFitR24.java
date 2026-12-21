package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;

/**
 * Binary tensor regression in the complete Walsh basis. Terms 0,1,2,4
 * are constant and main effects, 3,5,6 are pair effects and 7 is the
 * third mixed difference. A restricted learner never sees the columns
 * removed from its design, including during the rank-one inverse update.
 * Predictions are normalized in moving slot coordinates.
 */
final class TripleFitR24 {
    static final int D=1<<N;
    static final int EVERYTHING=(1<<D)-1,LOWER=EVERYTHING^(1<<7),MIXED=1|(1<<7);
    static final int[][] WALSH=walsh();
    static int[][] walsh(){
        int[][] r=new int[D][D];
        for(int i=0;i<D;i++)for(int j=0;j<D;j++)r[i][j]=1-2*(Integer.bitCount(i&j)&1);
        return r;
    }
    // Excluding sensor j must also exclude all its interactions.
    static int without(int j){
        require(j>=0&&j<N);
        int m=0;
        for(int k=0;k<D;k++)if((k&(1<<j))==0)m|=1<<k;
        return m;
    }
    final int mask;
    final int[] active;
    final double[] inverse=new double[D*D],theta=new double[K*D];
    final double[] movement=new double[D],g=new double[K];
    int seen;
    TripleFitR24(int columns){
        require((columns&1)!=0&&(columns&~EVERYTHING)==0);
        mask=columns;active=new int[Integer.bitCount(columns)];
        int n=0;for(int j=0;j<D;j++)if((mask&(1<<j))!=0)active[n++]=j;
        clear();
    }
    void clear(){
        Arrays.fill(inverse,0.);Arrays.fill(theta,0.);seen=0;
        for(int j:active)inverse[j*D+j]=1./D;
    }
    void issue(int cell,double[] p,int at){
        int[] x=WALSH[cell];
        double max=Double.NEGATIVE_INFINITY;
        for(int y=0;y<K;y++){
            double z=0.;
            for(int j:active)z+=x[j]*theta[y*D+j];
            p[at+y]=z;max=Math.max(z,max);
        }
        double norm=0.;
        for(int y=0;y<K;y++)norm+=p[at+y]=StrictMath.exp(p[at+y]-max);
        require(norm>=1.&&norm<=K);
        for(int y=0;y<K;y++)p[at+y]/=norm;
    }
    /**
     * The conditional score for an unordered pair is a binary log loss.
     * Each pair is charged only when the outcome lies inside it. Averaging
     * over the other nine slots gives one composite observation per issue.
     * The probabilities are the frozen ones, even across delayed arrivals.
     */
    double derivative(double[] p,int at,int y,boolean compare){
        double py=p[at+y],loss=-StrictMath.log(py),b=1./(K-1);
        for(int k=0;k<K;k++)g[k]=p[at+k]-(k==y?1.:0.);
        if(compare)for(int k=0;k<K;k++)if(k!=y){
            double q=p[at+k],err=b*q/(q+py);
            g[y]-=err;g[k]+=err;loss+=b*StrictMath.log1p(q/py);
        }
        return loss;
    }
    /** One online Newton step. H = D I + sum c x x^T. The factor
     * c majorizes the largest eigenvalue of the current item Hessian
     * (twice the largest weighted graph degree). */
    void update(int cell,double[] p,int at,int y,boolean compare,boolean coupled){
        int[] x=WALSH[cell];
        double py=p[at+y],m=0.,extra=0.;
        for(int k=0;k<K;k++){
            double q=p[at+k];m=Math.max(m,q*(1.-q));
            if(compare&&k!=y)extra+=q*py/((q+py)*(q+py));
        }
        double curvature=2.*(m+extra/(K-1));
        require(curvature>0.&&Double.isFinite(curvature));
        if(coupled){
            double denom=1.;
            for(int i:active){
                double z=0.;
                for(int j:active)z+=inverse[i*D+j]*x[j];
                movement[i]=z;denom+=curvature*x[i]*z;
            }
            require(denom>=1.-1.e-10);
            double scale=curvature/denom;
            for(int i:active)for(int j:active)inverse[i*D+j]-=scale*movement[i]*movement[j];
            for(int i:active)movement[i]/=denom;
        }else{
            for(int i:active){
                int j=i*D+i;
                inverse[j]/=1.+curvature*inverse[j];movement[i]=inverse[j]*x[i];
            }
        }
        derivative(p,at,y,compare);
        double norm=0.;
        for(int k=0;k<K;k++)for(int j:active){
            double w=theta[k*D+j]-=g[k]*movement[j];
            norm+=w*w;
        }
        require(Double.isFinite(norm));
        // The Euclidean ball keeps every conditional score finite even
        // on adversarial sequences of thousands of delayed gradients.
        if(norm>D){
            double s=StrictMath.sqrt(D/norm);
            for(int i=0;i<theta.length;i++)theta[i]*=s;
        }
        seen++;
    }
}
