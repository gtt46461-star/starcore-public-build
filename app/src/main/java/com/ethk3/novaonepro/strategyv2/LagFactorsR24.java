package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.LagCalendarR24.FEATURES;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;

/** Shared across the ten slots so digit names cannot train a preference.
 * A score has a linear term and rank-one interactions between two learned
 * projections. Each factor can couple different ages, the local anchor
 * geometry and the two-position residual. The second objective adds the
 * conditional log loss within the actual third/fourth comparison. The
 * pair is frozen before knowing the label. It never counts as a second
 * observation. No change in the pair is inferred for a late result. */
final class LagFactorsR24 {
    static final int H=3,ROWS=1+2*H,COEF=ROWS*FEATURES,PARAMS=COEF+H;
    static final int P=ROWS*K,SNAPSHOT=P+H;
    final double[] w=new double[PARAMS],sum=new double[PARAMS],gradient=new double[PARAMS];
    final double[] step=new double[ROWS];
    final int[] rank=new int[K];
    final LagSetLossR24 sets=new LagSetLossR24();
    int updates;
    LagFactorsR24(){clear();}
    void clear(){
        Arrays.fill(w,0.);Arrays.fill(sum,0.);updates=0;
        // The residual gates start closed. Only a real target can open
        // them. The bases use different orders and physical age bands.
        for(int j=0;j<H;j++){
            w[(1+2*j)*FEATURES+5*j+3]=1.;
            w[(2+2*j)*FEATURES+5*((j+1)%H)+4]=1.;
        }
    }
    static double soft(double a){return a/(1.+Math.abs(a));}
    static double slope(double activation){
        double z=1.-Math.abs(activation);return z*z;
    }
    // Store posterior, every projection activation and all output weights.
    // The delayed gradient below reads none of the current parameters.
    int issue(float[] x,int start,double[] ticket,int at,boolean linear){
        for(int h=0;h<H;h++)ticket[at+P+h]=linear?0.:w[COEF+h];
        double max=Double.NEGATIVE_INFINITY;
        for(int k=0;k<K;k++){
            double score=0.;
            for(int i=0;i<(linear?1:ROWS);i++){
                double v=0.;
                for(int j=0;j<FEATURES;j++)v+=w[i*FEATURES+j]*x[start+j*K+k];
                if(i==0)score=v;
                else ticket[at+i*K+k]=soft(v);
            }
            if(!linear)for(int h=0;h<H;h++)
                score+=ticket[at+P+h]*ticket[at+(2*h+1)*K+k]*ticket[at+(2*h+2)*K+k];
            ticket[at+k]=score;max=Math.max(max,score);
        }
        double total=0.;
        for(int k=0;k<K;k++)total+=ticket[at+k]=StrictMath.exp(ticket[at+k]-max);
        for(int k=0;k<K;k++){
            ticket[at+k]/=total;require(ticket[at+k]>0.);
            int p=k;
            while(p>0&&ticket[at+rank[p-1]]<ticket[at+k]){rank[p]=rank[p-1];p--;}
            rank[p]=k;
        }
        // Never learn an arbitrary tie break. Use the union of both
        // tied groups straddling the three-slot boundary.
        double hi=ticket[at+rank[2]],lo=ticket[at+rank[3]];
        int mask=0;
        for(int i=0;i<K;i++)if(ticket[at+i]>=lo&&ticket[at+i]<=hi)mask|=1<<i;
        return mask==(1<<K)-1?0:mask;
    }
    void differentiate(float[] x,int start,double[] ticket,int at,int pair,int label,boolean linear){
        differentiate(x,start,ticket,at,pair,label,linear,false);
    }
    void differentiate(float[] x,int start,double[] ticket,int at,int pair,int label,boolean linear,boolean structured){
        if(structured)sets.differentiate(ticket,at,label);
        require(label>=0&&label<K&&pair>=0&&pair<(1<<K));
        Arrays.fill(gradient,0.);
        boolean selected=(pair&(1<<label))!=0;
        double norm=0.;
        if(selected){
            for(int j=0;j<K;j++)if((pair&(1<<j))!=0)norm+=ticket[at+j];
            require(norm>0.&&Integer.bitCount(pair)>=2);
        }
        for(int k=0;k<K;k++){
            double err=ticket[at+k]-(label==k?1.:0.);
            if(structured)err+=sets.gradient[k];
            if(selected&&(pair&(1<<k))!=0)err+=ticket[at+k]/norm-(label==k?1.:0.);
            step[0]=err;
            if(!linear)for(int h=0;h<H;h++){
                int i=1+2*h;
                double u=ticket[at+i*K+k],v=ticket[at+(i+1)*K+k],g=ticket[at+P+h];
                step[i]=err*g*slope(u)*v;
                step[i+1]=err*g*slope(v)*u;
                gradient[COEF+h]+=err*u*v;
            }
            for(int i=0;i<(linear?1:ROWS);i++)if(step[i]!=0.)
                for(int j=0;j<FEATURES;j++)gradient[i*FEATURES+j]+=step[i]*x[start+j*K+k];
        }
    }
    void accept(float[] x,int start,double[] ticket,int at,int pair,int label,boolean linear){
        accept(x,start,ticket,at,pair,label,linear,true);
    }
    void accept(float[] x,int start,double[] ticket,int at,int pair,int label,boolean linear,boolean structured){
        differentiate(x,start,ticket,at,pair,label,linear,structured);
        // Project each update to a bounded score model. One optimizer
        // step per disclosed request, including a boundary comparison.
        double norm=0.;
        for(int i=0;i<PARAMS;i++){
            double v=gradient[i];sum[i]+=v*v;
            if(v!=0.)w[i]-=v/StrictMath.sqrt(FEATURES*(FEATURES+sum[i]));
            norm+=w[i]*w[i];
        }
        require(Double.isFinite(norm));
        if(norm>16.){
            double scale=4./StrictMath.sqrt(norm);
            for(int i=0;i<PARAMS;i++)w[i]*=scale;
        }
        updates++;
    }
}
