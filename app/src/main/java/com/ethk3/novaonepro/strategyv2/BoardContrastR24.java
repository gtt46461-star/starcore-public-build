package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * A graph network on the complete position x number field. Its inputs
 * come directly from the four transported causal histories. It has no
 * external network dependency and never synthesizes a model receipt.
 *
 * For a hidden edge H(i,j), contrast the two pairings on the rectangle
 * (i,j),(k,l):  D = H(i,j)+H(k,l)-H(i,l)-H(k,j).
 * Over k,l drawn independently from all ten vertices on each axis,
 * E D = C(i,j), where C is the doubly centered H. The variance is
 * mean(C^2)+mean_row_i(C^2)+mean_col_j(C^2). The mixed terms vanish by
 * centering. Thus one message sees every alternative reassignment, in
 * O(K^2) time per channel. Row and column offsets carry no evidence.
 *
 * Fit the entire assignment by its exact log likelihood. This is a
 * different objective from fitting the 45 swaps of the observed answer.
 * All hidden layers and the time-scale combination learn after reveal.
 */
final class BoardContrastR24 extends BoardAssignmentR24 {
    static final String OP="field_contrast",ABI="JOINT_RECTANGLE_NETWORK_1";
    static final int CODE=40;
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return OP.equals(BoardPreferenceR24.base(n));
    }

    static final int H=4,S=H+1,B=H*S,OUT=B+H*S,W=OUT+H;
    static final double RIDGE=1./K;
    static final class Stamp {
        int issued=-1;
        // Recompute activations from the original 400 transported cells
        // and these exact weights. No history access at delayed reveal.
        final double[] weights=new double[W],advice=new double[H*W];
    }
    final double[] input=new double[H*CELL],a=new double[H*CELL],centered=new double[H*CELL];
    final double[] inverse=new double[H*CELL],message=new double[H*CELL],hidden=new double[H*CELL];
    final double[] derivative=new double[CELL],reverse=new double[H*CELL],error=new double[CELL];
    final double[] rows=new double[K],columns=new double[K],grad=new double[W];
    final double[] prior=new double[W],sum=new double[H*W],energy=new double[H*W];
    final double[] weight=new double[H],logKeep=new double[H];
    final boolean[] used=new boolean[W];
    int clock=-1;
    private Stamp lastPass;

    BoardContrastR24(){
        if(SPANS.length!=H)throw new IllegalStateException("CONTRAST_WINDOWS");
        // Orthogonal temporal contrasts break hidden-channel symmetry.
        // No site, winning number or learned state is baked into a seed.
        for(int h=0;h<H;h++){
            for(int j=0;j<H;j++)prior[h*S+j]=(Integer.bitCount(h&j)%2==0?.5:-.5);
            prior[B+h*S+h]=1.;
            prior[OUT+h]=h==0?.5:0.;
            logKeep[h]=StrictMath.log(.5)/SPANS[h];weight[h]=1./H;
        }
    }
    static double squash(double x){return x/(1.+Math.abs(x));}
    static double slope(double output){double a=1.-Math.abs(output);return a*a;}

    // This symmetric linear projection is also its own adjoint.
    void center(double[] src,int off,double[] dst,int out){
        Arrays.fill(rows,0.);Arrays.fill(columns,0.);double total=0.;
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double x=src[off+i*K+j];rows[i]+=x;columns[j]+=x;total+=x;
        }
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int e=i*K+j;dst[out+e]=src[off+e]-(rows[i]+columns[j])/K+total/CELL;
        }
    }
    void pool(int off){
        center(a,off,centered,off);
        Arrays.fill(rows,0.);Arrays.fill(columns,0.);double total=0.;
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double c=centered[off+i*K+j],v=c*c;
            total+=v;rows[i]+=v;columns[j]+=v;
        }
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int e=off+i*K+j;
            inverse[e]=1./StrictMath.sqrt(RIDGE+total/CELL+(rows[i]+columns[j])/K);
            message[e]=centered[e]*inverse[e];
        }
    }
    void forward(Ticket q,double[] w){
        for(int j=0;j<input.length;j++)input[j]=StrictMath.log(Math.max(1.e-12,K*q.predictions[j]));
        for(int h=0;h<H;h++){
            int b=h*S,off=h*CELL;
            for(int e=0;e<CELL;e++){
                double u=w[b+H];
                for(int j=0;j<H;j++)u+=input[j*CELL+e]*w[b+j];
                a[off+e]=squash(u);
            }
            pool(off);
        }
        for(int e=0;e<CELL;e++){
            double z=0.;
            for(int h=0;h<H;h++){
                int b=B+h*S;double u=w[b+H];
                for(int j=0;j<H;j++)u+=w[b+j]*message[j*CELL+e];
                hidden[h*CELL+e]=squash(u);
                z+=w[OUT+h]*hidden[h*CELL+e];
            }
            double scale=1./StrictMath.sqrt(1.+z*z/16.);
            potential[e]=StrictMath.exp(z*scale);derivative[e]=scale*scale*scale;
        }
    }
    void backward(double[] w,double[] forecast,int[] y){
        Arrays.fill(grad,0.);Arrays.fill(reverse,0.);
        for(int e=0;e<CELL;e++){
            double u=derivative[e]*((y[e/K]==1+e%K?1.:0.)-forecast[e]);
            for(int h=0;h<H;h++){
                int b=B+h*S;double v=hidden[h*CELL+e];
                grad[OUT+h]+=u*v;
                double dh=u*w[OUT+h]*slope(v);
                grad[b+H]+=dh;
                for(int j=0;j<H;j++){
                    grad[b+j]+=dh*message[j*CELL+e];
                    reverse[j*CELL+e]+=dh*w[b+j];
                }
            }
        }
        for(int h=0;h<H;h++){
            int off=h*CELL,b=h*S;
            Arrays.fill(rows,0.);Arrays.fill(columns,0.);double total=0.;
            // Every variance receives a contribution from every edge,
            // including sites that did not win the position contest.
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int e=off+i*K+j;
                double v=-.5*reverse[e]*message[e]*inverse[e]*inverse[e];
                total+=v;rows[i]+=v;columns[j]+=v;
            }
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int e=off+i*K+j;
                error[i*K+j]=reverse[e]*inverse[e]+2.*centered[e]*(total/CELL+(rows[i]+columns[j])/K);
            }
            center(error,0,error,0);
            for(int e=0;e<CELL;e++){
                double dz=error[e]*slope(a[off+e]);
                grad[b+H]+=dz;
                for(int j=0;j<H;j++)grad[b+j]+=dz*input[j*CELL+e];
            }
        }
    }
    void age(int t){
        if(t<clock)throw new IllegalStateException("CONTRAST_TIME");
        if(clock>=0&&t!=clock){
            for(int h=0;h<H;h++){
                double keep=StrictMath.exp((t-clock)*logKeep[h]);
                for(int j=h*W;j<(h+1)*W;j++){sum[j]*=keep;energy[j]*=keep;}
            }
        }
        clock=t;
    }
    void issue(Stamp s,int t){
        age(t);s.issued=t;
        System.arraycopy(prior,0,s.weights,0,W);
        for(int h=0;h<H;h++)for(int j=0;j<W;j++){
            int k=h*W+j;
            double proposal=squash(sum[k]/StrictMath.sqrt(1.+energy[k]));
            s.advice[k]=proposal;
            s.weights[j]+=weight[h]*proposal;
        }
    }
    void apply(Stamp s,int t){
        age(t);
        int lag=t-s.issued-1;
        if(s.issued<0||lag<0)throw new IllegalStateException("CONTRAST_RECEIPT");
        double norm=0.,total=0.;
        for(int j=0;j<W;j++){
            if(!Double.isFinite(grad[j]))throw new IllegalStateException("CONTRAST_GRADIENT");
            if(!used[j]&&Math.abs(grad[j])>1.e-12){used[j]=true;learned++;}
            norm+=grad[j]*grad[j];
        }
        // Score the advice actually issued by each memory using the
        // first-order likelihood gain relative to the issued mixture.
        // A time scale with no advice gets no credit for recent wins.
        for(int h=0;h<H;h++){
            double dot=0.,square=0.,fresh=StrictMath.exp(lag*logKeep[h]);
            for(int j=0;j<W;j++){
                int k=h*W+j;double g=grad[j];
                double difference=s.advice[k]-(s.weights[j]-prior[j]);
                dot+=g*difference;square+=difference*difference;
                sum[k]+=fresh*g;energy[k]+=fresh*g*g;
            }
            double gain=dot/StrictMath.sqrt((1.+norm)*(1.+square));
            weight[h]*=StrictMath.exp(fresh*gain);total+=weight[h];
        }
        // Fixed-share online tracking; a stale learner can recover.
        for(int h=0;h<H;h++)weight[h]=.99*weight[h]/total+.01/H;
        s.issued=-1;updates++;
    }
    @Override void score(Ticket q,double[] p){
        if(q.order==null)q.order=new BoardOrderR24.Receipt();
        if(q.contrast==null)q.contrast=new Stamp();
        if(q.contrast.issued>=0||q.issued<through)throw new IllegalStateException("CONTRAST_OVERWRITE");
        issue(q.contrast,q.issued);
        q.order.issued=q.issued;
        forward(q,q.contrast.weights);
        lastPass=q.contrast;
        project(q.order,p);
    }
    @Override void reveal(Ticket q,int[] y,int t){
        if(q.masks[0]==0)return;
        if(q.contrast==null||q.issued!=q.contrast.issued)throw new IllegalStateException("CONTRAST_RECEIPT");
        accept(q,q.order,y,t);
        // Ordinary in-order reveal can reuse the last pass. Recompute
        // from the issued stamp if any later origin intervened.
        if(lastPass!=q.contrast)forward(q,q.contrast.weights);
        lastPass=null;
        backward(q.contrast.weights,q.order.forecast,y);
        apply(q.contrast,t);
        q.order.issued=-1;
    }
}
