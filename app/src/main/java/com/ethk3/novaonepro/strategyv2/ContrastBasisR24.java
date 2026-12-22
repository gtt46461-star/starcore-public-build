package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.K;

/**
 * Local multinomial likelihood around the posted, common-support pool.
 * Each ticket contributes one gradient and one categorical covariance.
 * Conditioning on the already selected coordinates uses a Schur complement,
 * so a covariate that merely copies another cannot spend its full gain again.
 * Fits are recomputed from rolling sufficient statistics, without replaying a
 * favourable answer into an earlier prediction. None of these model scores
 * is evidence for qualification.
 */
final class ContrastBasisR24 {
    static final int N=8, CELLS=N+N*(N+1)/2;
    static String term(int i){
        switch(i){
            case 0:return "共同置信度";
            case 1:return "两模型概率差";
            case 2:return "排序分歧";
            case 3:return "独选方向";
            case 4:return "共同入选";
            case 5:return "分歧强度与排序交互";
            case 6:return "路径正反向差";
            case 7:return "结构分歧与路径交互";
            default:throw new IllegalArgumentException("R24_CONTRAST_TERM");
        }
    }
    static final class Design {
        final double[] p=new double[K],x=new double[N*K],mu=new double[N];
        final double[] rankA=new double[K],rankB=new double[K];
        private static void ranks(double[] q,int at,double[] r){
            for(int i=0;i<K;i++){
                int above=0,equal=0;
                for(int j=0;j<K;j++)if(q[at+j]>q[at+i])above++;else if(q[at+j]==q[at+i])equal++;
                r[i]=(K-2*above-equal)/(double)(K-1);
            }
        }
        // Relabelling digit names together with the permutation leaves
        // all eight coordinates equivariant. No frequency or gap lookup.
        void freeze(double[] a,double[] b,int at,int first,int second,int[] source,int[] path,int[] inverse){
            ranks(a,at,rankA);ranks(b,at,rankB);
            double separation=0.,sum=0.;
            for(int i=0;i<K;i++){
                double f=a[at+i],g=b[at+i];
                if(!(f>=0.)||!(g>=0.)||f>1.||g>1.)throw new IllegalArgumentException("R24_CONTRAST_MASS");
                double pooled=Math.max(1.e-12,.5*(f+g));
                p[i]=pooled;sum+=pooled;
                x[i*N]=StrictMath.log(K*pooled);
                x[i*N+1]=.5*(f-g)/pooled;
                x[i*N+2]=.5*(rankA[i]-rankB[i]);
                x[i*N+3]=((first>>>i)&1)-((second>>>i)&1);
                x[i*N+4]=((first&second)>>>i)&1;
                separation+=.5*Math.abs(f-g);
                x[i*N+6]=x[i*N+7]=0.;
            }
            if(!Double.isFinite(sum)||Math.abs(sum-1.)>1.e-6)throw new IllegalArgumentException("R24_CONTRAST_NORMALIZATION");
            for(int i=0;i<K;i++){
                p[i]/=sum;
                x[i*N+5]=separation*x[i*N+2];
            }
            if(path!=null){
                OrbitSpectrumR24.invert(path,inverse);
                for(int j=0;j<K;j++){
                    int i=source[j]-1,forward=source[path[j]]-1,back=source[inverse[j]]-1;
                    double slope=.5*(x[forward*N+2]-x[back*N+2]);
                    x[i*N+6]=slope;
                    x[i*N+7]=slope*x[i*N+1];
                }
            }
            Arrays.fill(mu,0.);
            for(int i=0;i<K;i++)for(int j=0;j<N;j++)mu[j]+=p[i]*x[i*N+j];
            for(int i=0;i<K;i++)for(int j=0;j<N;j++)x[i*N+j]-=mu[j];
        }
        void record(double[] row,int offset,int outcome){
            System.arraycopy(x,outcome*N,row,offset,N);
            int r=offset+N;
            for(int j=0;j<N;j++)for(int k=0;k<=j;k++){
                double v=0.;
                for(int i=0;i<K;i++)v+=p[i]*x[i*N+j]*x[i*N+k];
                row[r++]=v;
            }
        }
    }
    final double[] sum=new double[CELLS];
    int samples;
    void clear(){samples=0;Arrays.fill(sum,0.);}
    void move(double[] row,int at,int sign){
        int size=samples+sign;
        if((sign!=1&&sign!=-1)||size<0)throw new IllegalStateException("R24_CONTRAST_MOVE");
        samples=size;
        if(size==0){clear();return;}
        for(int i=0;i<CELLS;i++)sum[i]+=sign*row[at+i];
    }
    static final class Projection {
        private final double[] a=new double[N*N],b=new double[N],scores=new double[K];
        final double[] slope=new double[N];
        private final int[] selected=new int[N];
        int mask,first;
        // Unit Gaussian regularization. A new axis must pay both its
        // local information cost and the number of remaining choices.
        void fit(ContrastBasisR24 fit){
            mask=0;first=-1;
            int p=N;
            System.arraycopy(fit.sum,0,b,0,N);Arrays.fill(slope,0.);
            for(int i=0;i<N;i++){
                for(int j=0;j<=i;j++)a[i*N+j]=a[j*N+i]=fit.sum[p++];
                a[i*N+i]+=1.;
            }
            int count=0;
            while(count<N){
                double best=StrictMath.log(N-count);
                int axis=-1;
                for(int i=0;i<N;i++)if((mask&(1<<i))==0){
                    double d=a[i*N+i];
                    if(!(d>=1.-1.e-7)||!Double.isFinite(d)||!Double.isFinite(b[i]))
                        throw new IllegalStateException("R24_CONTRAST_CONDITIONING");
                    double gain=.5*(b[i]*b[i]/d-StrictMath.log(Math.max(1.,d)));
                    if(gain>best){best=gain;axis=i;}
                }
                if(axis<0)break;
                if(count==0)first=axis;
                selected[count++]=axis;mask|=1<<axis;
                for(int i=0;i<N;i++)if((mask&(1<<i))==0){
                    double scale=a[i*N+axis]/a[axis*N+axis];
                    b[i]-=scale*b[axis];
                    for(int j=0;j<N;j++)if((mask&(1<<j))==0)a[i*N+j]-=scale*a[axis*N+j];
                }
            }
            for(int i=count-1;i>=0;i--){
                int axis=selected[i];
                double value=b[axis];
                for(int j=i+1;j<count;j++)value-=a[axis*N+selected[j]]*slope[selected[j]];
                slope[axis]=value/a[axis*N+axis];
            }
        }
        void predict(Design d,double[] out,int at){
            if(mask==0){System.arraycopy(d.p,0,out,at,K);return;}
            double peak=0.;
            for(int i=0;i<K;i++){
                double v=0.;
                for(int j=0;j<N;j++)v+=d.x[i*N+j]*slope[j];
                peak=Math.max(peak,Math.abs(v));scores[i]=v;
            }
            double trust=1./StrictMath.sqrt(1.+peak*peak),s=0.;
            for(int i=0;i<K;i++){
                double w=d.p[i]*StrictMath.exp(trust*scores[i]);
                out[at+i]=w;s+=w;
            }
            if(!(s>0.)||!Double.isFinite(s))throw new IllegalStateException("R24_CONTRAST_PROBABILITY");
            for(int i=0;i<K;i++)out[at+i]/=s;
        }
    }
}
