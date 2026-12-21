package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;

/**
 * Three distinct estimands for a discovered matrix expression. Training
 * consumes a previously sealed input only after the response is disclosed.
 * For a delayed label gradients are evaluated at the current weights.
 * They can update the learner, never the prediction on its original ticket.
 */
abstract class MatrixModelR24 {
    final int target;
    int count;
    MatrixModelR24(int position){target=position;}
    static MatrixModelR24 build(String op,int position){
        switch(op){
            case ASSIGN:return new Assignment(position);
            case MEMORY:return new Analogue(position);
            case DEEP:return new Network(position);
            default:throw new IllegalArgumentException("R24_RESPONSE_MODEL");
        }
    }
    abstract void clear();
    abstract void predict(double[] x,int at,double[] p,int start);
    abstract void train(double[] x,int at,int[] y);

    /** Conditional exponential family over bijections. Learn destination
     * interactions from the FULL observed movement. The derivative of
     * log Z is the exact marginal, not ten independent softmaxes. */
    static final class Assignment extends MatrixModelR24 {
        final AllocationMassR24 law=new AllocationMassR24();
        final double[] w=new double[N],energy=new double[N],margin=new double[N];
        final double[] scale=new double[N],gradient=new double[N];
        final double[] proposal=new double[K];
        Assignment(int pos){super(pos);clear();}
        void clear(){Arrays.fill(w,0.);Arrays.fill(scale,1.);count=0;}
        void scores(double[] x,int at){
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                double s=0.;
                for(int z=0;z<K;z++)s+=x[at+i*K+z]*w[z*K+j];
                energy[i*K+j]=s;
            }
        }
        void predict(double[] x,int at,double[] p,int start){
            scores(x,at);law.single(energy,proposal,target,false);
            System.arraycopy(proposal,0,p,start,K);
        }
        void train(double[] x,int at,int[] y){
            scores(x,at);law.infer(energy,margin,false);
            for(int k=0;k<K;k++)for(int j=0;j<K;j++){
                double delta=0.;
                for(int i=0;i<K;i++)
                    delta+=x[at+i*K+k]*(margin[i*K+j]-(y[i]==j?1.:0.));
                gradient[k*K+j]=delta;
            }
            step(w,scale,gradient,StrictMath.sqrt(2.*K));
            count++;
        }
    }
    /** Exact conditional kernel memory without a table of past exemplars.
     * The kernel between two matrices is the mean of normalized squared
     * inner products of their augmented rows. The packed outer products
     * below are sufficient for every future query, independent of age. */
    static final class Analogue extends MatrixModelR24 {
        static final int PACK=K*(K+1)*(K+2)/2;
        final double[] history=new double[PACK*K],basis=new double[PACK];
        Analogue(int pos){super(pos);}
        void clear(){Arrays.fill(history,0.);count=0;}
        void feature(double[] x,int at){
            int q=0;
            for(int i=0;i<K;i++){
                int base=at+i*K;
                double length=1.;
                for(int j=0;j<K;j++)length+=x[base+j]*x[base+j];
                for(int j=0;j<=K;j++){
                    double v=j==K?1.:x[base+j];
                    for(int k=0;k<=j;k++)
                        basis[q++]=v*(k==K?1.:x[base+k])*(k==j?1.:StrictMath.sqrt(2.))/length;
                }
            }
        }
        void predict(double[] x,int at,double[] p,int start){
            feature(x,at);
            double z=0.;
            for(int j=0;j<K;j++){
                double q=0.;
                for(int i=0;i<PACK;i++)q+=basis[i]*history[j*PACK+i];
                require(q>=-1.e-7);
                z+=p[start+j]=.5+Math.max(0.,q)/K;
            }
            for(int j=0;j<K;j++)p[start+j]/=z;
        }
        void train(double[] x,int at,int[] y){
            feature(x,at);int start=PACK*y[target];
            for(int j=0;j<PACK;j++)history[start+j]+=basis[j];count++;
        }
    }
    static void step(double[] w,double[] diag,double[] g,double radius){
        double norm=0.;
        for(int i=0;i<w.length;i++){
            double d=g[i];
            diag[i]+=d*d;
            double v=w[i]-=d/StrictMath.sqrt(K*diag[i]);
            norm+=v*v;
        }
        require(Double.isFinite(norm));
        if(norm>radius*radius){
            double bound=radius/StrictMath.sqrt(norm);
            for(int j=0;j<w.length;j++)w[j]*=bound;
        }
    }
    /** Two learned nonlinear feature maps and a categorical readout.
     * The second gradient also prices membership of all 120 unordered
     * triples. All three weight matrices receive backpropagated errors.
     * Deterministic dense initialization is independent of raw data. */
    static final class Network extends MatrixModelR24 {
        // An intercept represents the conditional base rate of each
        // moving slot. Without it every score is an odd function of x:
        // reversing the design reverses ALL class contrasts, including
        // those of unobserved slots. Learn the residual and offset jointly.
        static final int BIAS=K*N+N+N,W=BIAS+K;
        final double[] weights=new double[W],gradient=new double[W],diag=new double[W];
        final double[] u=new double[K],v=new double[K],a=new double[K],b=new double[K];
        final double[] raw=new double[K];
        final LagSetLossR24 sets=new LagSetLossR24();
        Network(int pos){super(pos);clear();}
        void clear(){
            count=0;Arrays.fill(diag,1.);Arrays.fill(weights,0.);
            for(int i=0;i<K*N+N;i++){
                // Aperiodic phases avoid duplicating a row or column
                // contrast annihilated by the zero-margin projection.
                weights[i]=StrictMath.sin((i+1.)*(i+3.))/StrictMath.sqrt(i<K*N?N:K);
            }
        }
        void predict(double[] x,int at,double[] p,int start){
            for(int i=0;i<K;i++){
                double s=0.;for(int j=0;j<N;j++)s+=weights[i*N+j]*x[at+j];
                u[i]=StrictMath.tanh(s);
            }
            for(int i=0;i<K;i++){
                double s=0.;for(int j=0;j<K;j++)s+=weights[K*N+i*K+j]*u[j];
                v[i]=StrictMath.tanh(s);
            }
            double high=Double.NEGATIVE_INFINITY,total=0.;
            for(int i=0;i<K;i++){
                double s=weights[BIAS+i];for(int j=0;j<K;j++)s+=weights[K*N+N+i*K+j]*v[j];
                p[start+i]=s;high=Math.max(high,s);
            }
            for(int i=0;i<K;i++)total+=p[start+i]=StrictMath.exp(p[start+i]-high);
            for(int i=0;i<K;i++)p[start+i]/=total;
        }
        void differentiate(double[] x,int at,int y){
            predict(x,at,raw,0);sets.differentiate(raw,0,y);
            Arrays.fill(a,0.);Arrays.fill(b,0.);
            for(int i=0;i<K;i++){
                double err=raw[i]-(i==y?1.:0.)+sets.gradient[i];
                gradient[BIAS+i]=err;
                for(int j=0;j<K;j++){
                    int k=K*N+N+i*K+j;
                    gradient[k]=err*v[j];b[j]+=err*weights[k];
                }
            }
            for(int i=0;i<K;i++){
                double err=b[i]*(1.-v[i]*v[i]);
                for(int j=0;j<K;j++){
                    int k=K*N+i*K+j;
                    gradient[k]=err*u[j];a[j]+=err*weights[k];
                }
            }
            for(int i=0;i<K;i++){
                double err=a[i]*(1.-u[i]*u[i]);
                for(int j=0;j<N;j++)gradient[i*N+j]=err*x[at+j];
            }
        }
        void train(double[] x,int at,int[] y){
            differentiate(x,at,y[target]);
            step(weights,diag,gradient,StrictMath.sqrt(2.*K));count++;
        }
    }
}
