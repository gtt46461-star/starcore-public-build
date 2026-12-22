package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/** Two whole-permutation models. A control retrains on its own sequence
 * and neither model reuses mutable hidden state from another candidate. */
abstract class BoardAlignmentR24 {
    static BoardAlignmentR24 create(PolicyAstR27.Node n){
        if(EXCHANGE.equals(n.op))return new Exchange();
        if(COMPATIBLE.equals(n.op))return new Compatible();
        return null;
    }
    abstract void score(Ticket q,double[] p);
    abstract void learn(Ticket q,int[] y);

    /** Joint assignment frequencies. Row pair (a,b), column pair (c,d)
     * indexes the event a->c AND b->d. The two assignments must not share
     * an endpoint. A candidate's support excludes its own row and column.
     * Independent row and column effects disappear in the final projection. */
    static final class Compatible extends BoardAlignmentR24 {
        final double[] joint=new double[CELL*CELL],counts=new double[CELL],z=new double[CELL];
        final int[] actual=new int[K];
        double scale=1.;
        final double retain=StrictMath.pow(.5,1./1000);
        @Override void score(Ticket q,double[] p){
            for(int i=0;i<K;i++)for(int j=0;j<K;j++)z[q.row[i]*K+q.column[j]]=p[K*i+j]-.1;
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int a=q.row[i],c=q.column[j],id=a*K+c;
                double dot=0.;
                // Unobserved assignments contribute zero. The diagonal
                // accounts for the only term with a repeated endpoint.
                for(int d=0;d<CELL;d++)dot+=joint[id*CELL+d]*z[d];
                dot-=counts[id]*z[id];
                // Under random matched peers the average sum of their
                // centered probabilities is z[id]/(K-1).
                double effect=(dot-counts[id]*z[id]/(K-1))*scale/(24.+counts[id]*scale);
                p[i*K+j]*=StrictMath.exp(Math.max(-2.,Math.min(2.,effect)));
            }
            balance(p,0);
        }
        @Override void learn(Ticket q,int[] y){
            scale*=retain;
            if(scale<1e-5){
                for(int j=0;j<counts.length;j++)counts[j]*=scale;
                for(int j=0;j<joint.length;j++)joint[j]*=scale;
                scale=1.;
            }
            for(int i=0;i<K;i++)actual[i]=q.row[i]*K+q.column[y[i]-1];
            double w=1./scale;
            for(int a:actual){
                counts[a]+=w;
                for(int b:actual)joint[a*CELL+b]+=w;
            }
        }
    }

    /** Shared nonlinear edge network with two hidden layers. It has no
     * position or digit bias table. Training compares a full assignment
     * with its 45 two-edge exchanges. Every update uses the ticket saved
     * before the outcome, including both hidden activations and weights.
     * Only pre-outcome differences between feasible permutations matter. */
    static final class Exchange extends BoardAlignmentR24 {
        static final int X=8,H=6,J=3,A=X*H,B=A+H*J,W=B+J;
        static final int STRIDE=X+H+J+1,LAST=STRIDE-1;
        final double[] w=new double[W],sum=new double[W],grad=new double[W],dz=new double[CELL];
        final double[] hGrad=new double[H];
        Exchange(){
            // Break symmetry deterministically, independent of issue and
            // label identity. All candidates share initial conditions.
            for(int i=0;i<B;i++)w[i]=.37*StrictMath.sin((i+1)*2.399963229728653);
        }
        static double activation(double v){return v/(1.+Math.abs(v));}
        static double derivative(double a){double k=1.-Math.abs(a);return k*k;}
        static double dot(double[] x,int a,double[] weights,int b,int n){
            double d=0.;for(int i=0;i<n;i++)d+=x[a+i]*weights[b+i];return d;
        }
        @Override void score(Ticket q,double[] p){
            if(q.hidden==null)q.hidden=new double[CELL*STRIDE+W];
            var t=q.hidden;
            System.arraycopy(w,0,t,CELL*STRIDE,W);
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int id=i*K+j,x=id*STRIDE;
                double level=p[id],peer=0.,competitor=0.;
                for(int u=0;u<K;u++){
                    if(u!=i)peer=Math.max(peer,p[u*K+j]);
                    if(u!=j)competitor=Math.max(competitor,p[K*i+u]);
                }
                t[x]=1.;t[x+1]=(level-.1)*K;
                t[x+2]=(level-peer)*K;t[x+3]=(level-competitor)*K;
                t[x+4]=(q.predictions[id]-q.predictions[CELL+id])*K;
                t[x+5]=(q.predictions[CELL+id]-q.predictions[3*CELL+id])*K;
                t[x+6]=q.column[j]==q.row[i]?1.:-1./9;
                t[x+7]=q.column[j]==i?1.:-1./9;
                for(int a=0;a<H;a++)t[x+X+a]=activation(dot(t,x,w,a*X,X));
                for(int b=0;b<J;b++)t[x+X+H+b]=activation(dot(t,x+X,w,A+b*H,H));
                double correction=dot(t,x+X+H,w,B,J);
                t[x+LAST]=StrictMath.log(Math.max(1e-12,level))+correction;
            }
            for(int i=0;i<CELL;i++)p[i]=StrictMath.exp(t[i*STRIDE+LAST]);
            balance(p,0);
        }
        @Override void learn(Ticket q,int[] y){
            if(q.masks[0]==0||q.hidden==null)return;
            double[] t=q.hidden;
            Arrays.fill(dz,0.);Arrays.fill(grad,0.);
            for(int i=0;i<K;i++)for(int j=0;j<i;j++){
                int a=K*i+y[i]-1,b=K*j+y[j]-1,c=K*i+y[j]-1,d=K*j+y[i]-1;
                double margin=t[a*STRIDE+LAST]+t[b*STRIDE+LAST]-t[c*STRIDE+LAST]-t[d*STRIDE+LAST];
                double step=1./(45.*(1.+StrictMath.exp(margin)));
                dz[a]+=step;dz[b]+=step;dz[c]-=step;dz[d]-=step;
            }
            int weights=CELL*STRIDE;
            for(int i=0;i<CELL;i++){
                int x=i*STRIDE;
                Arrays.fill(hGrad,0.);
                for(int b=0;b<J;b++){
                    double act=t[x+X+H+b];
                    grad[B+b]+=dz[i]*act;
                    double g=dz[i]*t[weights+B+b]*derivative(act);
                    for(int a=0;a<H;a++){
                        grad[A+b*H+a]+=g*t[x+X+a];
                        hGrad[a]+=g*t[weights+A+b*H+a];
                    }
                }
                for(int a=0;a<H;a++){
                    double g=hGrad[a]*derivative(t[x+X+a]);
                    for(int k=0;k<X;k++)grad[a*X+k]+=g*t[x+k];
                }
            }
            for(int j=0;j<W;j++){
                double g=grad[j]-.00025*w[j];
                sum[j]=.995*sum[j]+g*g;
                w[j]=Math.max(-2.,Math.min(2.,w[j]+.08*g/StrictMath.sqrt(.01+sum[j])));
            }
        }
    }
}
