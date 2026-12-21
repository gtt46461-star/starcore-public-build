package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RankDestinationR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;

/**
 * Online choice of evidence horizon, separate from top-three rewards.
 * Each expert predicts the ten simultaneous destinations. The objective
 * is a mean of ten marginal log scores on one draw, not ten settlements
 * or a likelihood that assumes independence of positions.
 *
 * The assignment summaries are equivariant to relabeling digits. The
 * state compares paths on the same origin, short vs long assignments,
 * competition for the target and recent performance vs the slower mean.
 */
final class PathHorizonR24 {
    static final int DIM=10,HIDDEN=6,ROWS=K*K;
    static final class Log {
        int steps,frames,trained,changed;
        final int[] leads=new int[H];
        double score,uniform;
        List<Object> record(){
            var leader=new ArrayList<Object>();
            for(int h=0;h<H;h++)leader.add(Arrays.asList(MARKS[h],leads[h]));
            return Arrays.asList(frames,trained,changed,steps,score,uniform,leader);
        }
    }
    private static final class Head {
        final double[] x=new double[DIM],y=new double[HIDDEN];
        final double[] hidden=new double[HIDDEN*DIM],out=new double[HIDDEN],linear=new double[DIM];
        final double[] v=new double[HIDDEN*DIM+HIDDEN+DIM];
        double fast,slow;
        Head(){reset();}
        void reset(){
            // Share the same deterministic initial function across every
            // origin and horizon. No horizon has a built-in advantage.
            Arrays.fill(v,1.);Arrays.fill(linear,0);Arrays.fill(out,0);
            for(int i=0;i<hidden.length;i++)hidden[i]=.25*StrictMath.cos((1+i% DIM)*(1+i/DIM));
            fast=slow=0;
        }
        double predict(){
            double z=0.;
            for(int j=0;j<DIM;j++)z+=linear[j]*x[j];
            for(int h=0;h<HIDDEN;h++){
                double a=0.;
                for(int j=0;j<DIM;j++)a+=hidden[h*DIM+j]*x[j];
                y[h]=StrictMath.tanh(a);
                z+=out[h]*y[h];
            }
            return z;
        }
        private double step(double previous,int index,double g){
            v[index]=1.+.99*(v[index]-1.)+g*g;
            return Math.max(-2.,Math.min(2.,.999*previous+.2*g/StrictMath.sqrt(v[index])));
        }
        void train(double g,double score){
            fast+=(score-fast)/10;slow+=(score-slow)/100;
            for(int h=0;h<HIDDEN;h++){
                double u=g*out[h]*(1-y[h]*y[h]);
                for(int j=0;j<DIM;j++){
                    int id=h*DIM+j;
                    hidden[id]=step(hidden[id],id,u*x[j]);
                }
                out[h]=step(out[h],hidden.length+h,g*y[h]);
            }
            for(int j=0;j<DIM;j++)linear[j]=step(linear[j],hidden.length+HIDDEN+j,g*x[j]);
        }
    }
    private final Head[] heads=new Head[EXPERTS];
    private final double[][] table=new double[EXPERTS][ROWS];
    private final boolean[] open=new boolean[EXPERTS];
    private final double[] w=new double[EXPERTS],mixture=new double[K];
    private final int[] digit=new int[K];
    private final Log log;
    private int count,leader=-1,prior=-1;
    PathHorizonR24(Log log){this.log=log;Arrays.setAll(heads,i->new Head());}
    void reset(){for(var h:heads)h.reset();prior=-1;clear();}
    void clear(){count=0;leader=-1;Arrays.fill(open,false);}
    // Row normalization is part of the score, including the control
    // without the alternating row/column balancing step.
    void stage(int id,double[] matrix,int[] origin,int target,int support){
        if(open[id])throw new IllegalStateException("R24_HORIZON_DOUBLE_STAGE");
        double[] p=table[id];
        for(int i=0;i<K;i++){
            digit[origin[i]%K]=i;
            double sum=0.;int at=i*K;
            for(int j=0;j<K;j++)sum+=matrix[at+j];
            for(int j=0;j<K;j++)p[at+j]=matrix[at+j]/sum;
        }
        int brief=id%A,near=id-A;
        double energy=0,skew=0,cycles=0,shortGap=0,localGap=0,boundary=0;
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int k=i*K+digit[j];
            double a=p[k],b=p[j*K+digit[i]];
            energy+=a*a;skew+=Math.abs(a-b);cycles+=a*b;
            if(open[brief])shortGap+=Math.abs(a-table[brief][k]);
            if(near>=0&&open[near])localGap+=Math.abs(a-table[near][k]);
            if(i==target)boundary+=a*a;
        }
        var h=heads[id];double[] x=h.x;
        x[0]=1.;x[1]=energy/K;x[2]=skew/(2*K);x[3]=cycles/K;
        x[4]=shortGap/(2*K);x[5]=localGap/(2*K);x[6]=target<0?energy/K:boundary;
        x[7]=support/(double)MARKS[id/A];x[8]=StrictMath.tanh(h.fast-h.slow);x[9]=StrictMath.tanh(h.slow);
        w[id]=h.predict();open[id]=true;count++;
    }
    void freeze(){
        if(count==0)return;
        double peak=-Double.MAX_VALUE,norm=0.;
        for(int i=0;i<EXPERTS;i++)if(open[i]&&w[i]>peak){peak=w[i];leader=i;}
        for(int i=0;i<EXPERTS;i++)if(open[i])norm+=w[i]=StrictMath.exp(w[i]-peak);
        for(int i=0;i<EXPERTS;i++)if(open[i])w[i]/=norm;
        if(log!=null){
            log.frames++;log.leads[leader/A]++;
            if(prior>=0&&prior/A!=leader/A)log.changed++;
        }
        prior=leader;
    }
    double weight(int i){return open[i]?w[i]:0.;}
    void learn(int[] result){
        if(count==0)return;
        if(leader<0)throw new IllegalStateException("R24_HORIZON_PENDING");
        Arrays.fill(mixture,0.);
        for(int i=0;i<EXPERTS;i++)if(open[i]){
            for(int r=0;r<K;r++)mixture[r]+=w[i]*table[i][r*K+result[r]-1];
        }
        if(log!=null)log.trained++;
        for(int r=0;r<K;r++)if(!(mixture[r]>0&&mixture[r]<=1.+1.e-9))
            throw new IllegalStateException("R24_HORIZON_PROBABILITY");
        // d log mixture / d logit_i = responsibility_i - weight_i.
        // Every update uses just the figures frozen before this draw.
        double equal=0.;
        for(int i=0;i<EXPERTS;i++)if(open[i]){
            double g=0.,score=0.;
            for(int r=0;r<K;r++){
                double p=table[i][r*K+result[r]-1];
                g+=w[i]*(p/mixture[r]-1.);
                score+=StrictMath.log(K*p);
            }
            heads[i].train(g/K,score/K);
            if(log!=null)log.steps++;
        }
        if(log!=null)for(int r=0;r<K;r++){
            equal=0.;
            for(int i=0;i<EXPERTS;i++)if(open[i])equal+=table[i][r*K+result[r]-1]/count;
            log.score+=StrictMath.log(K*mixture[r])/K;
            log.uniform+=StrictMath.log(K*equal)/K;
        }
        clear();
    }
}
