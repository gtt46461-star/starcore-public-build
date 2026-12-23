package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardMotionAxesR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.CELL;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * Choosing axes from marginal associations can discard an interaction
 * before the tree even sees it. Project each product off the constant and
 * its two main effects independently on each calendar segment. Compare the
 * residual cross-moments of all 100 response cells on the two segments.
 * The same six projections are shared by all signed lags and both axes.
 */
final class BoardPairAxesR24 {
    static final int PAIRS=CUES*(CUES-1)/2;
    static final long HEAP=704L<<10,WORK=16384L;
    final int[] product=new int[PAIRS];
    final int[] joint=new int[ARMS*CELL*PAIRS];
    final long[] z=new long[PAIRS],zz=new long[PAIRS],xz=new long[PAIRS],yz=new long[PAIRS];
    final Project[] projection=new Project[PAIRS];
    static final class Project {
        final int i,j;
        final double intercept,a,b,scale;
        Project(int i,int j,double a,double b,double c,double s){
            this.i=i;this.j=j;this.a=a;this.b=b;intercept=c;scale=s;
        }
        double value(int sum,Segment data,int base){
            return (sum-intercept*data.matrix[base]-a*data.matrix[base+(i+1)*CELL]
                    -b*data.matrix[base+(j+1)*CELL])/scale;
        }
    }
    void add(int[] x){
        int p=0;
        for(int i=0;i<CUES;i++)for(int j=i+1;j<CUES;j++){
            int v=product[p]=x[i]*x[j];
            z[p]+=v;zz[p]+=(long)v*v;xz[p]+=(long)x[i]*v;yz[p]+=(long)x[j]*v;p++;
        }
    }
    void point(int arm,int k){
        int at=arm*PAIRS*CELL+k;
        for(int i=0;i<PAIRS;i++,at+=CELL)joint[at]+=product[i];
    }
    void prepare(Segment s){
        int p=0;
        for(int i=0;i<CUES;i++)for(int j=i+1;j<CUES;j++,p++){
            projection[p]=null;
            if(s.n<K)continue;
            double n=s.n,mx=s.sum[i]/n,my=s.sum[j]/n,mz=z[p]/n;
            double xx=s.square[i]-s.sum[i]*mx,yy=s.square[j]-s.sum[j]*my,xy=z[p]-s.sum[i]*my;
            double u=xz[p]-s.sum[i]*mz,v=yz[p]-s.sum[j]*mz,det=xx*yy-xy*xy;
            if(!(xx>0.&&yy>0.&&det>1.e-10*xx*yy))continue;
            double a=(yy*u-xy*v)/det,b=(xx*v-xy*u)/det;
            double rem=zz[p]-z[p]*mz-a*u-b*v;
            if(rem>1.e-10*Math.max(1.,zz[p]))
                projection[p]=new Project(i,j,a,b,mz-a*mx-b*my,StrictMath.sqrt(rem*n));
        }
    }
    static double agreement(Segment a,Segment b,int arm){
        if(a.n<K||b.n<K)return Double.NEGATIVE_INFINITY;
        double best=0.;
        for(int p=0;p<PAIRS;p++){
            Project x=a.pairs.projection[p],y=b.pairs.projection[p];
            if(x==null||y==null)continue;
            int from=(arm*PAIRS+p)*CELL,base=arm*(CUES+1)*CELL;
            double score=0.;
            for(int k=0;k<CELL;k++)score+=x.value(a.pairs.joint[from+k],a,base+k)
                    *y.value(b.pairs.joint[from+k],b,base+k);
            if(score>best)best=score;
        }
        return best;
    }
}
