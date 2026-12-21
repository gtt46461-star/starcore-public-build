package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.D;
import static com.ethk3.novaonepro.strategyv2.SetReliabilityR24.mass;

/**
 * Conditional reliability of an already issued triple. For each coordinate
 * of the window compare its mean inside the triple with the outside mean.
 * A second view compares the weakest inside slot with its direct competitor.
 * The archive contributes only the conditional residuals that were visible
 * at this origin. No digit identity, recency count or previous hit is a
 * feature. A relabelling of the slots leaves the inputs unchanged.
 *
 * logit P(hit) - logit p0 = b.x + sum_h tanh(A_h.x) tanh(B_h.x)
 *
 * Both factors and the direct effects learn from the same disclosed binary
 * event. This loss has a derivative even if the forecast was close to flat.
 * Scoring the projection for actual use is a separate paired experiment.
 */
final class TimingResponseR24 {
    static final int V=2*D+FragmentFitR24.D+4,H=4,N=V*(1+2*H);
    final double[] x=new double[V],w=new double[N],diag=new double[N],gradient=new double[N];
    final double[] vector=new double[H*2];
    double predicted,proposed;
    int steps;
    TimingResponseR24(){clear();}
    void clear(){
        Arrays.fill(w,0.);Arrays.fill(diag,1.);steps=0;
        // Identity at birth. Initial directions from distinct physical
        // coordinates break the symmetry of a zero x zero product.
        for(int i=0;i<H;i++)w[(2*i+1)*V+2*i]=1.;
    }
    void encode(MatrixScalesR24.Prediction p,FragmentFitR24.Head h,
                double[] prior,double[] selected,int mask,double fraction){
        Arrays.fill(x,0.);
        double weak=1.,strong=0.;
        for(int i=0;i<K;i++){
            boolean in=(mask&(1<<i))!=0;
            double sign=in?1./3.:-1./(K-3);
            int index=i*D;
            for(int j=0;j<D;j++)x[j]+=sign*p.x[index+j];
            if(h!=null&&h.pending)for(int j=0;j<FragmentFitR24.D;j++)
                x[2*D+j]+=sign*h.design[i*FragmentFitR24.D+j];
            if(in)weak=Math.min(weak,selected[i]);else strong=Math.max(strong,selected[i]);
        }
        // Tied members on either side split the contrast symmetrically.
        int a=0,b=0;
        for(int i=0;i<K;i++){
            if((mask&(1<<i))!=0){if(selected[i]==weak)a++;}
            else if(selected[i]==strong)b++;
        }
        require(weak>strong&&a!=0&&b!=0);
        for(int i=0;i<K;i++){
            double contrast=selected[i]==weak?1./a:selected[i]==strong?-1./b:0.;
            for(int j=0;j<D;j++)x[D+j]+=contrast*p.x[i*D+j];
        }
        double q=mass(mask,selected,0),old=mass(mask,prior,0);
        x[V-4]=mass(mask,p.p,0)-old;x[V-3]=q-old;
        x[V-2]=weak-strong;x[V-1]=fraction-.5;
        double square=0.;
        for(double v:x)square+=v*v;
        double norm=StrictMath.sqrt(1.+square);
        for(int i=0;i<V;i++)x[i]/=norm;
    }
    double dot(int offset){
        double y=0.;
        for(int j=0;j<V;j++)y+=x[j]*w[offset+j];
        return y;
    }
    double predict(double base){
        double z=dot(0);
        for(int i=0;i<vector.length;i++)vector[i]=StrictMath.tanh(dot((i+1)*V));
        for(int i=0;i<vector.length;i+=2)z+=vector[i]*vector[i+1];
        double odds=base*StrictMath.exp(z);
        predicted=z==0.?base:odds/(1.-base+odds);
        require(predicted>0.&&predicted<1.);
        return predicted;
    }
    double propose(double q,double rho){
        double base=.3+(q-.3)*rho;
        double v=predict(base);
        if(v==base||q<=.3)return proposed=rho;
        double desired=Math.max(0.,Math.min(1.,(v-.3)/(q-.3)));
        // Keep a strict ranking even if the fitted head asks to abstain.
        return proposed=.5*(rho+desired);
    }
    void differentiate(int hit){
        require(hit==0||hit==1);
        double error=predicted-hit;
        for(int j=0;j<V;j++)gradient[j]=error*x[j];
        for(int i=0;i<vector.length;i++){
            double r=error*vector[i^1]*(1.-vector[i]*vector[i]);
            for(int j=0;j<V;j++)gradient[(i+1)*V+j]=r*x[j];
        }
    }
    void train(int hit){
        differentiate(hit);MatrixModelR24.step(w,diag,gradient,StrictMath.sqrt(2.*H));steps++;
    }
}
