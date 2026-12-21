package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.require;
import static com.ethk3.novaonepro.strategyv2.SetReliabilityR24.mass;

/**
 * Learn the conditional direction of a decisive displacement. Everything
 * below is a function of forecasts available at issue, or of previously
 * closed disagreements. No current digit, label or retrospective winner
 * can enter the features. The learner partitions new trials; it has no
 * right to replace a triple on its own.
 */
final class ExchangeContextR24 {
    static final int COST=12288;
    private static final int[] WIDTH={8,32,128,512};
    private static final int D=10+3*MARKS.length+2*WIDTH.length;
    private final double[] x=new double[D],w=new double[D],diag=new double[D],grad=new double[D];
    private final byte[] ring=new byte[512];
    private final int[] sums=new int[WIDTH.length];
    private int n;
    private boolean issued;
    private double p;
    ExchangeContextR24(){clear();}
    void clear(){
        n=0;issued=false;Arrays.fill(sums,0);
        Arrays.fill(w,0.);Arrays.fill(diag,1.);
    }
    private static double inclination(double[] q,int introduced,int removed){
        double a=mass(introduced,q,0),b=mass(removed,q,0);
        require(Double.isFinite(a+b)&&a>=0.&&b>=0.);
        return a+b==0.?0.:(a-b)/(a+b);
    }
    // Posterior location and support are separate. A missing scale is
    // not a vote for zero. Per-scale deviations from the two endpoints
    // preserve direction when their pooled average is exactly identical.
    int issue(int old,int next,double[] left,double[] right,Scale[] scales){
        issued=false;
        if(scales==null||left==null||right==null)return -1;
        Arrays.fill(x,0.);
        int plus=next&~old,minus=old&~next;
        double a=inclination(left,plus,minus),b=inclination(right,plus,minus);
        int present=0,offset=10;
        double u=0.,v=0.,shortest=0.,longest=0.;
        for(int i=0;i<MARKS.length;i++){
            var model=scales[i];
            if(model==null||!model.issue.ready)continue;
            double delta=inclination(model.issue.p,plus,minus);
            int j=offset+3*i;
            x[j]=1.;x[j+1]=delta;x[j+2]=delta*(b+a);
            if(present==0)shortest=delta;
            longest=delta;
            u+=delta;v+=delta*delta;present++;
        }
        if(present<2)return -1;
        u/=present;
        x[0]=1.;x[1]=a;x[2]=b;x[3]=a+b;x[4]=b-a;
        x[5]=Integer.bitCount(plus)/3.;x[6]=u;
        x[7]=Math.max(0.,v/present-u*u);x[8]=shortest-longest;
        x[9]=mass(old&next,right,0)-mass(old&next,left,0);
        offset+=3*MARKS.length;
        for(int i=0;i<WIDTH.length;i++)if(n>=WIDTH[i]){
            double drift=sums[i]/(double)WIDTH[i];
            x[offset+2*i]=drift;
            x[offset+2*i+1]=drift*(shortest-longest);
        }
        double norm=1.;for(double value:x)norm+=value*value;
        double score=0.,scale=1./StrictMath.sqrt(norm);
        for(int i=0;i<D;i++){x[i]*=scale;score+=w[i]*x[i];}
        issued=true;p=1./(1.+StrictMath.exp(-score));
        require(p>0.&&p<1.);
        if(n<WIDTH[0]||Math.abs(score)<1.e-12)return -1;
        return score>0.?SetExchangeR24.FAVOUR:SetExchangeR24.AGAINST;
    }
    void pay(int direction,SetExchangeR24.Log out){
        if(!issued)return;
        issued=false;
        out.exposures++;
        if(direction==0)return;
        out.trained++;
        out.gain+=StrictMath.log(2.*(direction>0?p:1.-p));
        double e=p-(direction>0?1.:0.);
        for(int i=0;i<D;i++)grad[i]=x[i]*e;
        MatrixModelR24.step(w,diag,grad,StrictMath.sqrt(D));
        for(int i=0;i<WIDTH.length;i++){
            if(n>=WIDTH[i])sums[i]-=ring[(n-WIDTH[i])&511];
            sums[i]+=direction;
        }
        ring[n++&511]=(byte)direction;
    }
}
