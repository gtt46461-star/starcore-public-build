package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PositionFlowR24.*;

/**
 * One observation per complete categorical response. The normal
 * matrix sums X (diag(p) - p p') X' on the issued reference. In
 * particular the ten negative/positive contrasts are NOT ten labels.
 * Score equations and curvature use the same immutable ticket.
 * Full coupling can suppress redundant or reverse-signed paths.
 */
final class FlowProjectionR24 {
    private static final class Fit {
        private final double[] normal=new double[W*W],score=new double[W],beta=new double[W];
        private boolean dirty;
        Fit(){clear();}
        void clear(){
            Arrays.fill(normal,0.);
            for(int i=0;i<W;i++)normal[i*W+i]=1.;
            Arrays.fill(score,0.);Arrays.fill(beta,0.);dirty=false;
        }
        void add(double[] gram,double[] target){
            for(int i=0;i<W;i++){
                score[i]+=target[i];
                for(int j=i*W;j<=i*W+i;j++)normal[j]+=gram[j];
            }
            dirty=true;
        }
        // Cholesky with independent scratch. No repeated inversion
        // downdate can turn a duplicate or constant axis into evidence.
        void solve(double[] lower){
            if(!dirty)return;
            for(int i=0;i<W;i++){
                int a=i*W;
                for(int j=0;j<=i;j++){
                    double sum=normal[a+j];
                    int b=j*W;
                    for(int k=0;k<j;k++)sum-=lower[a+k]*lower[b+k];
                    if(i==j){
                        if(!(sum>0.))throw new IllegalStateException("R24_FLOW_FISHER");
                        lower[a+j]=StrictMath.sqrt(sum);
                    }else lower[a+j]=sum/lower[b+j];
                }
                double y=score[i];
                for(int k=0;k<i;k++)y-=lower[a+k]*beta[k];
                beta[i]=y/lower[a+i];
            }
            for(int i=W-1;i>=0;i--){
                double y=beta[i];
                for(int j=i+1;j<W;j++)y-=lower[j*W+i]*beta[j];
                beta[i]=y/lower[i*W+i];
            }
            dirty=false;
        }
        void apply(double[] x,double[] base,double[] q,double[] lower){
            solve(lower);
            double largest=Double.NEGATIVE_INFINITY,smallest=Double.POSITIVE_INFINITY;
            for(int d=0;d<K;d++){
                double lift=0.;
                for(int w=0;w<W;w++)lift+=x[w*K+d]*beta[w];
                q[d]=lift;largest=Math.max(largest,lift);smallest=Math.min(smallest,lift);
            }
            if(largest==smallest&&Double.isFinite(largest)){
                System.arraycopy(base,0,q,0,K);return;
            }
            // Positive radial projection onto the probability simplex.
            // All relative likelihoods move along the same solved
            // direction. No low-probability class is clipped or dropped.
            double sum=0.;
            for(int d=0;d<K;d++){
                q[d]=base[d]*(1.+(q[d]-smallest));sum+=q[d];
            }
            if(!(sum>0.&&Double.isFinite(sum)))
                throw new IllegalStateException("R24_FLOW_NORMAL");
            for(int d=0;d<K;d++)q[d]/=sum;
        }
    }
    static final class Frame {
        final double[] expanding=new double[K],current=new double[K];
        int epoch;
    }
    private final Fit longRun=new Fit(),recent=new Fit();
    private final double[] lower=new double[W*W],centered=new double[K*W],pseudo=new double[W],gram=new double[W*W];
    private final boolean independent,adapt;
    private static final double PRICE=StrictMath.log(2.*W);
    int settled,stale,shifts,epoch,age,changed;
    double peak,gain,weight;
    FlowProjectionR24(boolean diagonal,boolean restart){independent=diagonal;adapt=restart;clear();}
    void clear(){
        longRun.clear();renew();
    }
    private void renew(){
        recent.clear();epoch++;age=0;
        peak=gain=0.;weight=.5;
    }
    void predict(Frame f,double[] base,double[] x,double[] out){
        f.epoch=epoch;
        longRun.apply(x,base,f.expanding,lower);
        if(!adapt||shifts==0){
            System.arraycopy(f.expanding,0,f.current,0,K);
            System.arraycopy(f.expanding,0,out,0,K);
            return;
        }
        recent.apply(x,base,f.current,lower);
        boolean different=false;
        for(int d=0;d<K;d++){
            different|=f.current[d]!=f.expanding[d];
            out[d]=f.expanding[d]+weight*(f.current[d]-f.expanding[d]);
        }
        if(different)changed++;
    }
    void learn(Frame f,double[] base,double[] x,int y){
        if(y<0||y>=K)throw new IllegalArgumentException("R24_FLOW_LABEL");
        // Every entry of base and x was known at issue, including the
        // feature centering. No column of today's transport is used.
        for(int i=0;i<W;i++){
            int a=i*K;
            double mu=0.;
            for(int d=0;d<K;d++)mu+=base[d]*x[a+d];
            for(int d=0;d<K;d++)centered[a+d]=x[a+d]-mu;
            pseudo[i]=centered[a+y];
            for(int j=independent?i:0;j<=i;j++){
                int b=j*K;
                double sum=0.;
                for(int d=0;d<K;d++)sum+=base[d]*centered[a+d]*centered[b+d];
                gram[i*W+j]=sum;
            }
        }
        longRun.add(gram,pseudo);settled++;
        if(!adapt)return;
        if(f.epoch!=epoch){stale++;return;}
        age++;
        gain+=StrictMath.log(f.current[y])-StrictMath.log(base[y]);
        peak=Math.max(peak,gain);
        if(peak-gain>PRICE){
            // The label that triggered the stop remains long-run evidence
            // only. A new fit begins with subsequent issued observations.
            shifts++;renew();return;
        }
        if(shifts!=0){
            double u=weight*f.current[y],v=(1.-weight)*f.expanding[y];
            double posterior=u/(u+v);
            weight=posterior+(.5-posterior)/(age+1.);
        }
        recent.add(gram,pseudo);
    }
    void coefficients(double[] result){
        longRun.solve(lower);System.arraycopy(longRun.beta,0,result,0,W);
    }
}
