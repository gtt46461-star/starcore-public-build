package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.PathMarketR24.H;

/**
 * Two estimators of a changing relationship between positions. In the
 * coordinate system of the last available assignment, F is a frozen
 * contrast and Y is the next permutation, disclosed AFTER the forecast.
 * A scalar times F can only preserve or invert the ranks of a given row.
 * Fit E[Y F'] F and F E[F' Y] separately on each physical time scale.
 * Drop their uniform and scalar components. Each time scale compares
 * both predictions with its original scalar using the same paid tickets.
 */
final class PathTransferR24 {
    static final int SCALAR=0,DESTINATION=1,ORIGIN=2,ROUTES=3;
    static final int LONGEST=MARKS[H-1], SCALE=16384;
    // Physical windows contain at most this many observations. Quantize
    // once on settlement so that removal is the exact integer inverse.
    // Slots in this ring are never an eligibility or sample counter.
    private final short[] tape;
    private final byte[] labels;
    private final int[] owner;
    final int slots;
    final int[][] left=new int[H][CELLS],right=new int[H][CELLS];
    final double[][] weights=new double[H][ROUTES];
    private final double[] row=new double[K],col=new double[K],map=new double[CELLS];
    final int target;
    final Log log;
    static final class Log {
        final int[] lead=new int[ROUTES];
        int issued,settled,changed;
        double relative;
        List<Object> record(){
            return Arrays.asList(issued,settled,changed,relative,lead);
        }
    }
    static final class Forecast {
        // All three vectors at each active horizon are the actual posted
        // values, including on delayed settlement. Never refit a ticket.
        final double[] values=new double[H*ROUTES*K],combined=new double[H*K];
        final double[] aggregate=new double[K];
        final double[] confidence=new double[ROUTES];
        int selected;
        double scalar;
        void begin(){
            Arrays.fill(aggregate,0.);
            Arrays.fill(confidence,0.);
            selected=-1;
        }
    }
    PathTransferR24(int position,int rows,Log audit){
        check(position>=0&&position<K&&rows>=0&&rows<=RemapTensorR24.LIMIT);
        target=position;log=audit;slots=Math.min(LONGEST,Math.max(1,rows));
        owner=new int[slots];Arrays.fill(owner,-1);
        tape=new short[slots*CELLS];labels=new byte[slots*K];
        for(double[] v:weights)Arrays.fill(v,1./ROUTES);
    }
    void remember(int at,double[] field,int[] origin,int[] result){
        int slot=at%slots;
        check(owner[slot]<0);
        owner[slot]=at;
        for(int j=0;j<CELLS;j++)tape[slot*CELLS+j]=(short)StrictMath.rint(field[j]*SCALE);
        for(int j=0;j<K;j++)labels[slot*K+j]=(byte)origin[result[j]-1];
    }
    void change(int at,int h,int sign){
        int slot=at%slots,a=slot*CELLS,b=slot*K;
        check(owner[slot]==at&&(sign==1||sign==-1));
        int[] l=left[h],r=right[h];
        for(int i=0;i<K;i++){
            int y=labels[b+i];
            for(int j=0;j<K;j++){
                l[i*K+j]+=sign*tape[a+j*K+y];
                r[j*K+y]+=sign*tape[a+i*K+j];
            }
        }
        if(sign<0&&h==H-1)owner[slot]=-1;
    }
    // Orthogonal projection H M H - tr(H M H) H/(K-1), H=I-11'/K.
    // The same norm bound holds for all positions, so the result times
    // F (or F times the result) remains a legal assignment contrast.
    double[] fit(int[] partial,double information,boolean byRow){
        Arrays.fill(row,0.);Arrays.fill(col,0.);
        double mean=0.,trace=0.;
        for(int r=0;r<K;r++)for(int c=0;c<K;c++){
            double v=partial[r*K+c]/(double)SCALE;
            row[r]+=v;col[c]+=v;mean+=v;
            if(r==c)trace+=v;
        }
        mean/=K*K;
        trace=(trace-K*mean)/(K-1);
        Arrays.fill(map,0.);
        double divisor=4.+information*K/(K-1);
        for(int i=0;i<K;i++){
            double norm=0.;
            for(int j=0;j<K;j++){
                int r=byRow?i:j,c=byRow?j:i;
                double v=partial[r*K+c]/(double)SCALE-(row[r]+col[c])/K+mean-trace*((r==c?1.:0.)-1./K);
                map[r*K+c]=v;norm+=Math.abs(v);
            }
            divisor=Math.max(divisor,norm);
        }
        double scale=.99/divisor;
        for(int j=0;j<CELLS;j++)map[j]*=scale;
        return map;
    }
    void stage(Forecast q,int h,double beta,double[] f,double evidence,double weight,boolean equal){
        int start=h*ROUTES*K,slot=target*K;
        var u=fit(left[h],evidence,true);
        for(int j=0;j<K;j++){
            double x=0.;
            for(int i=0;i<K;i++)x+=u[slot+i]*f[i*K+j];
            q.values[start+K+j]=x;
        }
        var v=fit(right[h],evidence,false);
        for(int j=0;j<K;j++){
            double x=0.;
            for(int i=0;i<K;i++)x+=f[slot+i]*v[i*K+j];
            q.values[start+2*K+j]=x;
            q.values[start+j]=beta*f[slot+j];
        }
        for(int j=0;j<K;j++){
            double mix=0.;
            for(int r=0;r<ROUTES;r++){
                double level=equal?1./ROUTES:weights[h][r];
                mix+=level*q.values[start+r*K+j];
                if(j==0)q.confidence[r]+=weight*level;
            }
            q.combined[h*K+j]=mix;
            q.aggregate[j]+=weight*mix;
        }
    }
    static int first(double[] vector,int offset){
        int choice=0;
        for(int j=1;j<K;j++)if(vector[offset+j]>vector[offset+choice])choice=j;
        return choice;
    }
    void finish(Forecast q,double total,double base,double[] f){
        check(total>0.);
        q.scalar=base;
        int best=0;
        for(int r=1;r<ROUTES;r++)if(q.confidence[r]>q.confidence[best])best=r;
        q.selected=best;
        log.issued++;log.lead[best]++;
        int k=0;
        for(int j=0;j<K;j++){
            q.aggregate[j]/=total;
            if(base*f[target*K+j]>base*f[target*K+k])k=j;
        }
        if(first(q.aggregate,0)!=k)log.changed++;
    }
    // The response is scored against posted vectors. Updating the CURRENT
    // weights in order of disclosure never rewrites the weights at issue.
    double settle(Forecast q,int h,int observed){
        int offset=(h*ROUTES)*K+observed;
        double[] w=weights[h];
        double sum=0.;
        for(int r=0;r<ROUTES;r++){
            double p=1.+q.values[offset+r*K];
            check(p>0.&&Double.isFinite(p));
            w[r]*=p;sum+=w[r];
        }
        final double share=1./MARKS[2];
        for(int r=0;r<ROUTES;r++)w[r]=(1.-share)*w[r]/sum+share/ROUTES;
        return 1.+q.combined[h*K+observed];
    }
    void account(Forecast q,int observed,double focused,double[] original){
        if(q.selected<0)return;
        log.settled++;
        log.relative+=StrictMath.log1p(original[observed])-StrictMath.log1p(q.scalar*focused);
    }
}
