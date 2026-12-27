package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/**
 * A conditional distribution on complete matchings. Learn whether the row
 * and column orders of an edge agree, and how that pair of orders changes
 * from one time scale to the next. No symbol or physical position biases.
 * The target is the single observed permutation. All 100 marginals enter
 * its gradient. Action outcomes are still recorded for one chosen row only.
 */
final class BoardOrderR24 extends BoardAssignmentR24 {
    static final String OP="field_order",ABI="JOINT_RANK_PERMANENT_1";
    static final int H=4,STEPS=2*H-1,DIFF=2*K-1;
    static final int SIZE=H*CELL+(H-1)*DIFF*DIFF;
    static final int FULL=(1<<K)-1;
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return OP.equals(BoardPreferenceR24.base(n));
    }
    static final class Receipt {
        final short[] keys=new short[STEPS*CELL];
        final double[] forecast=new double[CELL];
        final BoardCalibrationR24.Stamp calibration=new BoardCalibrationR24.Stamp();
        final double[] unadjusted=new double[K];
        final BoardCorrectionR24.Vote vote=new BoardCorrectionR24.Vote();
        int issued=-1,before=-1,after=-1;
    }
    /** Positive bounded unary potentials. Reverse differentiation of the
     * subset recurrence visits each transition once in each direction.
     * cost = 2*K*2^(K-1) edges. The occupancy is the derivative with
     * respect to log potential, including the other nine assignments.
     */
    static final class Partition {
        private final double[] prefix=BoardMathR35.AVAILABLE?null:new double[FULL+1];
        private final double[] adjoint=BoardMathR35.AVAILABLE?null:new double[FULL+1];
        private final double[] staged=BoardMathR35.AVAILABLE?null:new double[CELL];
        double solve(double[] potential,double[] marginals){
            if(potential.length!=CELL||marginals.length!=CELL||potential==marginals)
                throw new IllegalArgumentException("R35_BOARD_SHAPE");
            if(!BoardMathR35.AVAILABLE){
                double z=javaSolve(potential,staged,prefix,adjoint);
                System.arraycopy(staged,0,marginals,0,CELL);
                return z;
            }
            double z=BoardMathR35.partition(potential,marginals);
            if(!(z>0.)||!Double.isFinite(z))throw new IllegalStateException("ORDER_PARTITION");
            return z;
        }
        static double javaSolve(double[] potential,double[] marginals,double[] prefix,double[] adjoint){
            Arrays.fill(prefix,0.);
            prefix[0]=1.;
            for(int m=0;m<FULL;m++){
                if((m&255)==0)CooperativeContinuationR26.poll();
                int start=K*Integer.bitCount(m);
                double mass=prefix[m];
                for(int j=FULL^m;j!=0;j&=j-1){
                    int bit=j&-j;
                    prefix[m|bit]+=mass*potential[start+Integer.numberOfTrailingZeros(bit)];
                }
            }
            if(!(prefix[FULL]>0.)||!Double.isFinite(prefix[FULL]))
                throw new IllegalStateException("ORDER_PARTITION");
            Arrays.fill(marginals,0.);
            adjoint[FULL]=1./prefix[FULL];
            for(int m=FULL-1;m>=0;m--){
                if((m&255)==0)CooperativeContinuationR26.poll();
                int start=K*Integer.bitCount(m);
                double back=0.;
                for(int j=FULL^m;j!=0;j&=j-1){
                    int bit=j&-j;
                    int e=start+Integer.numberOfTrailingZeros(bit);
                    double term=potential[e]*adjoint[m|bit];
                    back+=term;
                    marginals[e]+=prefix[m]*term;
                }
                adjoint[m]=back;
            }
            return prefix[FULL];
        }
    }
    // All exact ties receive the same midrank. Changing symbols or
    // permuting row ids does not give any edge a position in a tie.
    static int rank(double[] x,int origin,int stride,double v){
        int less=0,same=0;
        for(int i=0;i<K;i++,origin+=stride){
            double z=x[origin];
            if(z<v-1.e-12)less++;
            else if(Math.abs(z-v)<=1.e-12)same++;
        }
        return less+(same-1)/2;
    }
    static void encode(Ticket q,Receipt a){
        if(BoardMathR35.AVAILABLE){
            BoardMathR35.order(q.predictions,a.keys);
            a.issued=q.issued;
        }else encodeJava(q,a);
    }
    static void encodeJava(Ticket q,Receipt a){
        for(int e=0;e<CELL;e++){
            int priorR=0,priorC=0;
            for(int h=0;h<H;h++){
                int base=h*CELL;
                double x=q.predictions[base+e];
                int r=rank(q.predictions,base+e-e%K,1,x);
                int c=rank(q.predictions,base+e%K,K,x);
                a.keys[base+e]=(short)(base+r*K+c);
                if(h>0){
                    int d=(priorR-r+K-1)*DIFF+priorC-c+K-1;
                    a.keys[(H+h-1)*CELL+e]=(short)(H*CELL+(h-1)*DIFF*DIFF+d);
                }
                priorR=r;priorC=c;
            }
        }
        a.issued=q.issued;
    }
    // Each level has a separate ageing clock. Changes between two
    // levels use the longer span. Entries age lazily, including when
    // the same structural key returns after a long absence.
    final double[] score=new double[SIZE],energy=new double[SIZE],step=new double[SIZE];
    final int[] at=new int[SIZE],seen=new int[SIZE],touched=new int[STEPS*CELL];
    final double[] logKeep=new double[STEPS];
    BoardOrderR24(){
        for(int k=0;k<STEPS;k++)logKeep[k]=StrictMath.log(.5)/SPANS[k<H?k:k-H+1];
    }
    void age(int key,int group,int t){
        if(at[key]==t)return;
        if(at[key]>t)throw new IllegalStateException("ORDER_CLOCK");
        if(at[key]>0){
            double a=StrictMath.exp(logKeep[group]*(t-at[key]));
            score[key]*=a;energy[key]*=a;
        }
        at[key]=t;
    }
    @Override void score(Ticket q,double[] p){
        if(q.issued<through)throw new IllegalStateException("ORDER_CLOCK");
        if(q.order==null)q.order=new Receipt();
        Receipt a=q.order;
        encode(q,a);
        for(int e=0;e<CELL;e++){
            double u=0.;
            for(int g=0;g<STEPS;g++){
                int key=a.keys[g*CELL+e];
                age(key,g,q.issued);
                u+=score[key]/StrictMath.sqrt(4.+energy[key]);
            }
            // Bounded log potentials keep the subset products finite.
            // An unobserved feature has zero log potential. Shared
            // evidence is scaled once across the seven structural axes.
            potential[e]=StrictMath.exp(Math.max(-4.,Math.min(4.,u/STEPS)));
        }
        project(a,p);
    }
    @Override void reveal(Ticket q,int[] y,int t){
        if(q.masks[0]==0)return;
        Receipt a=q.order;
        accept(q,a,y,t);
        // Sum the exact log-likelihood residuals BEFORE squaring. A
        // repeated rank bin gets a single correlated gradient per draw.
        // In particular a constant feature on every edge gets zero.
        int n=0;
        for(int e=0;e<CELL;e++){
            double d=(y[e/K]-1==e%K?1.:0.)-a.forecast[e];
            for(int g=0;g<STEPS;g++){
                int key=a.keys[g*CELL+e];
                if(seen[key]!=updates+1){
                    seen[key]=updates+1;touched[n++]=key;
                    step[key]=0.;
                }
                step[key]+=d;
            }
        }
        int delay=t-q.issued-1;
        for(int j=0;j<n;j++){
            int key=touched[j],g=key<H*CELL?key/CELL:H+(key-H*CELL)/(DIFF*DIFF);
            age(key,g,t);
            double w=delay==0?1.:StrictMath.exp(logKeep[g]*delay);
            double v=step[key];
            if(Math.abs(v)<1.e-12)continue;
            if(energy[key]==0.)learned++;
            score[key]+=w*v;energy[key]+=w*v*v;
        }
        updates++;
        a.issued=-1;
    }
}
