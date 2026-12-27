package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * A two-sided autoregression of observed assignment innovations.
 *
 * Convert each revealed permutation and its unmodified forecast to the
 * issued path coordinates. The error Y-P is in the doubly centred subspace.
 * At each horizon accumulate these errors, not occurrences of a number.
 * Predict logits from A X + X B, where X is the normalized accumulated
 * innovation. A transports errors between rows, B between column roles.
 * Resolve the complete permutation by the permanent. The derivative of
 * log P(Y) w.r.t. each physical logit is Y-P. Backpropagate it through
 * both matrix products and through the learned time-scale mixture.
 *
 * Every ticket keeps its own inputs, pre-saturation outputs and mixture.
 * A delayed label may change future parameters once, but never the
 * projection or gradient at another origin.
 */
final class BoardInnovationR24 extends BoardAssignmentR24 {
    static final String OP="field_innovation",ABI="TWO_SIDED_ASSIGNMENT_ERROR_1";
    static final int CODE=64,H=4,EXTRA=40<<10,TICKET=9<<10;
    static final long COST=65536L;
    static final double LIMIT=StrictMath.log(K);
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return OP.equals(BoardPreferenceR24.base(n));
    }
    static final class Stamp {
        final double[] x=new double[H*CELL],z=new double[H*CELL],share=new double[H];
        int issued=-1;
    }
    // All these arrays are private to one learner and one input stream.
    final double[] state=new double[H*CELL],left=new double[H*CELL],right=new double[H*CELL];
    final double[] gate=new double[H],gateNorm=new double[H],norm=new double[H],share=new double[H];
    final double[] error=new double[CELL],gradient=new double[CELL],a=new double[CELL],b=new double[CELL];
    int time=-1;
    static double retain(int h,int age){return age==0?1.:StrictMath.pow(.5,age/(double)SPANS[h]);}
    void age(int t){
        if(t<time||t<0)throw new IllegalStateException("INNOVATION_REWIND");
        if(time==t)return;
        if(time>=0)for(int h=0;h<H;h++){
            double r=retain(h,t-time);
            gate[h]*=r;gateNorm[h]*=r*r;norm[h]*=r*r;
            for(int k=h*CELL;k<(h+1)*CELL;k++){
                state[k]*=r;left[k]*=r;right[k]*=r;
            }
        }
        time=t;
    }
    static void product(double[] l,double[] r,double[] x,int off,double[] out){
        if(BoardMathR35.AVAILABLE&&out!=x&&out!=l&&out!=r)
            BoardMathR35.innovation(l,r,x,off,out);
        else productJava(l,r,x,off,out);
    }
    static void productJava(double[] l,double[] r,double[] x,int off,double[] out){
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int row=off+i*K;double sum=0.;
            for(int k=0;k<K;k++){
                int col=off+k*K+j;
                sum+=l[row+k]*x[col]+x[row+k]*r[col];
            }
            out[row+j]=sum;
        }
    }
    static void backward(double[] x,int off,double[] delta,double[] a,double[] b){
        if(BoardMathR35.AVAILABLE&&a!=b&&x!=a&&x!=b&&delta!=a&&delta!=b)
            BoardMathR35.derivative(x,off,delta,a,b);
        else backwardJava(x,off,delta,a,b);
    }
    static void backwardJava(double[] x,int off,double[] delta,double[] a,double[] b){
        // A' = delta X^T. B' = X^T delta.
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double l=0.,r=0.;
            for(int k=0;k<K;k++){
                l+=delta[i*K+k]*x[off+j*K+k];
                r+=x[off+k*K+i]*delta[k*K+j];
            }
            a[i*K+j]=l;b[i*K+j]=r;
        }
    }
    static double mixed(Stamp s,int k){
        double total=0.;
        for(int h=0;h<H;h++)total+=s.share[h]*s.z[h*CELL+k];
        return total;
    }
    void projectTerms(Stamp s){
        double max=gate[0],weight=0.;
        for(int h=1;h<H;h++)max=Math.max(max,gate[h]);
        for(int h=0;h<H;h++)weight+=share[h]=StrictMath.exp(gate[h]-max);
        for(int h=0;h<H;h++){
            s.share[h]=share[h]/=weight;
            int off=h*CELL;
            // One uniform assignment has squared residual norm K-1.
            // Keep near-zero residuals small rather than normalizing noise.
            double energy=K-1.;
            for(int k=off;k<off+CELL;k++)energy+=state[k]*state[k];
            double scale=1./StrictMath.sqrt(energy);
            for(int k=off;k<off+CELL;k++)s.x[k]=state[k]*scale;
            product(left,right,s.x,off,s.z);
        }
    }
    @Override void score(Ticket q,double[] p){
        age(q.issued);
        if(q.innovation==null)q.innovation=new Stamp();
        if(q.order==null)q.order=new BoardOrderR24.Receipt();
        var s=q.innovation;
        if(s.issued!=-1)throw new IllegalStateException("INNOVATION_PENDING");
        s.issued=q.order.issued=q.issued;
        projectTerms(s);
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int k=q.row[i]*K+q.column[j];
            potential[i*K+j]=StrictMath.exp(LIMIT*StrictMath.tanh(mixed(s,k)/LIMIT));
        }
        project(q.order,p);
    }
    @Override void reveal(Ticket q,int[] y,int t){
        if(q.masks[0]==0)return;
        var s=q.innovation;
        if(s==null||s.issued!=q.issued||t<time)throw new IllegalStateException("INNOVATION_RECEIPT");
        accept(q,q.order,y,t);
        age(t);
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int k=q.row[i]*K+q.column[j];
            double diff=error[k]=(y[i]==j+1?1.:0.)-q.order.forecast[i*K+j];
            double v=StrictMath.tanh(mixed(s,k)/LIMIT);
            gradient[k]=diff*(1.-v*v);
        }
        double mean=0.;
        for(int k=0;k<CELL;k++)mean+=gradient[k]*mixed(s,k);
        for(int h=0;h<H;h++){
            int off=h*CELL;
            double decay=retain(h,t-q.issued-1),advantage=-mean;
            backward(s.x,off,gradient,a,b);
            double scale=decay*s.share[h],size=0.;
            for(int k=0;k<CELL;k++){
                advantage+=s.z[off+k]*gradient[k];
                size+=a[k]*a[k]+b[k]*b[k];
            }
            norm[h]+=size*scale*scale;
            double step=scale/StrictMath.sqrt(1.+norm[h]);
            for(int k=0;k<CELL;k++){
                state[off+k]+=decay*error[k];
                left[off+k]+=step*a[k];right[off+k]+=step*b[k];
            }
            double dir=scale*advantage;
            gateNorm[h]+=dir*dir;
            gate[h]=Math.max(-LIMIT,Math.min(LIMIT,gate[h]+dir/StrictMath.sqrt(1.+gateNorm[h])));
        }
        updates++;learned=0;
        for(int k=0;k<H*CELL;k++){
            if(left[k]!=0.)learned++;
            if(right[k]!=0.)learned++;
        }
        s.issued=q.order.issued=-1;
    }
}
