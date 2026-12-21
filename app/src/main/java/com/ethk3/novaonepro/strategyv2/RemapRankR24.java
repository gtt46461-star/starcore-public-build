package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.RemapPolicyR24.*;

/**
 * Pair comparisons in prior-position coordinates. Learn a conditional
 * odds surface for i versus j given that one of the two won the slot.
 * Nine contrasts per revealed slot have total weight one. Train against
 * the logits and geometry frozen at issue, including delayed labels.
 *
 * For a proposed set S, maximize sum_{i in S,j outside S} log p(i>j).
 * The pair kernel may have cycles. Evaluate the 120 possible cuts by
 * subtracting the three internal edges from the sum of row scores.
 * This optimization uses no result for the current issue.
 */
final class RemapRankR24 {
    static final int F=12,D=F+4;
    static final class Receipt {
        final double[] edges=new double[CELLS],field=new double[F*K];
        int epoch;
    }
    private final int slot;
    private final double[] pair=new double[D],marginal=new double[K],interior=new double[CELLS];
    private final double[] adjusted=new double[D],rhs=new double[D],normal=new double[D*D];
    private final double[] lower=new double[D*D],beta=new double[D];
    private int epoch;
    int learned,discarded;
    RemapRankR24(int slot){
        this.slot=slot;clear();
    }
    void clear(){
        epoch++;
        Arrays.fill(normal,0.);Arrays.fill(rhs,0.);Arrays.fill(beta,0.);
        for(int k=0;k<D;k++)normal[k*D+k]=1.;
    }
    // All operands live in slot coordinates. P P^T P measures how
    // much of the offered correspondence survives an alternating path
    // through another row and another column of the same assignment.
    private void features(Receipt r,int read,double[] raw,double[] alt,Frame frame){
        int s=slot*K,n=Integer.bitCount(read)-1;
        double[] f=r.field;
        for(int i=0;i<K;i++){
            double common=0.;
            for(int h=0;h<K;h++)common+=raw[s+h]*raw[i*K+h];
            marginal[i]=common;
        }
        for(int i=0;i<K;i++){
            int o=F*i;
            double p=raw[s+i],a=alt[s+i];
            double pressure=0.,collision=0.,flow=0.,reverse=0.;
            for(int j=0;j<K;j++){
                double u=raw[j*K+i];
                if(j!=slot){
                    pressure+=u*u;collision=Math.max(collision,u);
                    reverse+=alt[j*K+i]*alt[j*K+i];
                }
                flow+=marginal[j]*u;
            }
            double sum=0.,power=0.,skew=0.,first=0.,tail=0.;
            boolean head=false;
            for(int k=1;k<MAX;k++)if((read&(1<<k))!=0){
                double delta=raw[k*CELLS+s+i]-p;
                if(!head){first=delta;head=true;}
                sum+=delta;power+=delta*delta;skew+=delta*delta*delta;tail=delta;
            }
            if(n>0){sum/=n;power/=n;skew/=n;}
            f[o]=p;f[o+1]=a-p;f[o+2]=pressure;f[o+3]=collision;
            f[o+4]=flow-p;f[o+5]=reverse-pressure;f[o+6]=sum;
            f[o+7]=Math.max(0.,power-sum*sum);f[o+8]=skew;
            f[o+9]=first-tail;
            // Compare ordered paths with paths in the opposite order.
            // No digit value or empirical symbol frequency enters.
            f[o+10]=raw[s+frame.chain[i]]-raw[s+frame.a[frame.b[i]]];
            f[o+11]=alt[frame.a[slot]*K+frame.b[i]]-raw[frame.b[slot]*K+frame.a[i]];
        }
    }
    private void contrast(double[] f,int i,int j){
        int u=i*F,v=j*F;
        for(int k=0;k<F;k++)pair[k]=f[u+k]-f[v+k];
        // Exterior products: reversing the two columns negates every
        // coordinate. Unlike differences these need not be transitive.
        pair[F]=f[u]*f[v+2]-f[v]*f[u+2];
        pair[F+1]=f[u+1]*f[v+6]-f[v+1]*f[u+6];
        pair[F+2]=f[u+3]*f[v+7]-f[v+3]*f[u+7];
        pair[F+3]=f[u+10]*f[v+11]-f[v+10]*f[u+11];
    }
    int propose(Receipt r,int read,double[] raw,double[] alt,Frame frame){
        r.epoch=epoch;
        features(r,read,raw,alt,frame);
        for(int i=0;i<K;i++)for(int j=0;j<i;j++){
            contrast(r.field,i,j);
            double u=0.;
            for(int k=0;k<D;k++)u+=beta[k]*pair[k];
            r.edges[i*K+j]=u;r.edges[j*K+i]=-u;
        }
        return choose(r.edges);
    }
    int choose(double[] logits){
        Arrays.fill(marginal,0.);
        for(int i=0;i<K;i++)for(int j=0;j<i;j++){
            double x=logits[i*K+j];
            double shared=-StrictMath.log1p(StrictMath.exp(-Math.abs(x)));
            double a=shared+Math.min(0.,x),b=shared-Math.max(0.,x);
            marginal[i]+=a;marginal[j]+=b;
            interior[i*K+j]=a+b;
        }
        int selected=0;
        double best=Double.NEGATIVE_INFINITY,next=best;
        for(int i=2;i<K;i++)for(int j=1;j<i;j++)for(int h=0;h<j;h++){
            double u=marginal[i]+marginal[j]+marginal[h]
                    -interior[i*K+j]-interior[i*K+h]-interior[j*K+h];
            if(u>best){next=best;best=u;selected=(1<<i)|(1<<j)|(1<<h);}
            else next=Math.max(next,u);
        }
        return best-next>1.e-12*(1.+Math.abs(best))?selected:0;
    }
    // Fit the regularized sum of the tangent quadratic upper bounds
    // to the logistic losses. l'' <= 1/4 everywhere. The tangent is
    // at the previously issued margin, not the current coefficients.
    void learn(Receipt r,int answer){
        if(r.epoch!=epoch){discarded++;return;}
        learned++;
        for(int j=0;j<K;j++)if(j!=answer){
            contrast(r.field,answer,j);
            double m=r.edges[answer*K+j];
            double z=(1./(1.+StrictMath.exp(m))+.25*m)/(K-1);
            for(int k=0;k<D;k++){
                double a=pair[k];
                rhs[k]+=a*z;
                for(int l=0;l<=k;l++)normal[k*D+l]+=a*pair[l]*(.25/(K-1));
            }
        }
        for(int i=0;i<D;i++){
            double x=rhs[i];
            for(int j=0;j<=i;j++){
                double h=normal[i*D+j];
                for(int k=0;k<j;k++)h-=lower[i*D+k]*lower[j*D+k];
                if(i==j){
                    if(!(h>0.))throw new IllegalStateException("R24_REMAP_ODDS");
                    lower[i*D+i]=StrictMath.sqrt(h);
                }else{
                    lower[i*D+j]=h/lower[j*D+j];
                    x-=lower[i*D+j]*adjusted[j];
                }
            }
            adjusted[i]=x/lower[i*D+i];
        }
        for(int i=D-1;i>=0;i--){
            double x=adjusted[i];
            for(int j=i+1;j<D;j++)x-=lower[j*D+i]*beta[j];
            beta[i]=x/lower[i*D+i];
            if(!Double.isFinite(beta[i]))throw new IllegalStateException("R24_REMAP_PAIR");
        }
    }
    double[] coefficients(){return beta.clone();}
}
