package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.HankelTraceR24.*;

/**
 * Data-induced bilateral modes for two assignment response channels.
 *
 * For each eligible settled issue, observe its frozen response residual e,
 * its lag vector x and the previous vector w as it was issued. Regress e
 * on a SYMMETRIC or an ALTERNATING quadratic form. The former acts on a
 * point. The latter acts on an ordered pair and changes sign when the
 * path is reversed. No coefficient change converts one into the other.
 *
 * Accumulate two centered signed moment matrices. At promotion time,
 * contract their output coordinate and solve the generalized left and
 * right systems in the empirical input metric. A mode is a proposal.
 * Neither its training contraction nor a fitting residual can establish
 * a right to act. Responses in a later trial must support its direction.
 */
final class HankelModeR24 {
    static final int DEPTH=4,DIM=TERMS+DEPTH,TRI=DIM*(DIM+1)/2;
    static final int PASSES=10;
    final boolean alternating;
    private final double[] product=new double[TRI],gram=new double[TRI];
    private final double[] one=new double[TRI],two=new double[TRI];
    private final double[] cholesky=new double[TRI];
    private final double[] other=new double[DIM];
    private int rows,dim;
    private double totalU,totalV;
    int observed(){return rows;}
    HankelModeR24(boolean alternating){this.alternating=alternating;begin(TERMS);}
    void begin(int width){
        if(width<=0||width>DIM)throw new IllegalArgumentException("R24_HANKEL_WIDTH");
        dim=width;rows=0;totalU=totalV=0.;
        int n=width*(width+1)/2;
        for(double[] a:new double[][]{product,gram,one,two})Arrays.fill(a,0,n,0.);
    }
    static double dot(double[] a,double[] b,int n){
        double y=0.;for(int i=0;i<n;i++)y+=a[i]*b[i];return y;
    }
    static int ix(int j,int i){return j*(j+1)/2+i;}
    void observe(double[] x,double[] w,double u,double v){
        if(x.length<dim||alternating&&w.length<dim||!Double.isFinite(u+v))
            throw new IllegalArgumentException("R24_HANKEL_OBSERVATION");
        for(int i=0;i<dim;i++)if(!(Math.abs(x[i])<=1.)||alternating&&!(Math.abs(w[i])<=1.))
            throw new IllegalArgumentException("R24_HANKEL_COORDINATE");
        rows++;totalU+=u;totalV+=v;
        int p=0;
        for(int j=0;j<dim;j++){
            double a=x[j],b=alternating?w[j]:0.;
            if(a==0.&&b==0.){p+=j+1;continue;}
            for(int i=0;i<=j;i++,p++){
                double s=a*x[i],z=s;
                if(alternating){
                    s=(s+b*w[i])*.5;
                    z=(a*w[i]-b*x[i])*.5;
                }
                gram[p]+=s;product[p]+=z;
                one[p]+=u*z;two[p]+=v*z;
            }
        }
    }
    static final class Mode {
        final int n;
        final boolean oriented;
        final double[] a,b;
        double first,second,mean,strength;
        String key(){
            var links=new java.util.ArrayList<Object>();
            for(int j=0;j<n;j++)links.add(Arrays.asList(a[j],b[j]));
            return ResearchSignalR24.hash(Arrays.asList("R24_BILINEAR_FORM_1",oriented,links,first,second,mean));
        }
        Mode(int width,boolean alternating){
            n=width;oriented=alternating;
            a=new double[n];b=new double[n];
        }
        double raw(double[] x,double[] w){
            double y=dot(a,x,n);
            if(!oriented)return y*dot(b,x,n);
            return .5*(y*dot(b,w,n)-dot(b,x,n)*dot(a,w,n));
        }
        double value(double[] x,double[] w){return squash(raw(x,w)-mean);}
    }
    // The same ridge is used for both input axes. Its trace contribution
    // follows the observed feature norm and is independent of the labels.
    private double factor(){
        double lambda=1.;
        for(int i=0;i<dim;i++)lambda+=gram[ix(i,i)]/rows;
        for(int j=0;j<dim;j++)for(int i=0;i<=j;i++){
            int p=ix(j,i);
            double z=gram[p]+(j==i?lambda:0.);
            for(int k=0;k<i;k++)z-=cholesky[ix(j,k)]*cholesky[ix(i,k)];
            if(j==i){
                if(!(z>0.)||!Double.isFinite(z))throw new IllegalStateException("R24_HANKEL_METRIC");
                cholesky[p]=StrictMath.sqrt(z);
            }else cholesky[p]=z/cholesky[ix(i,i)];
        }
        return lambda;
    }
    private boolean solve(double[] a){
        double q=0.;
        for(int i=0;i<dim;i++){
            double p=a[i];
            for(int k=0;k<i;k++)p-=cholesky[ix(i,k)]*other[k];
            other[i]=p/cholesky[ix(i,i)];q+=other[i]*other[i];
        }
        if(!(q>1.e-22))return false;
        if(!Double.isFinite(q))throw new IllegalStateException("R24_HANKEL_SOLVE");
        double f=StrictMath.sqrt(rows/q);
        for(int i=dim-1;i>=0;i--){
            double p=other[i]*f;
            for(int k=dim-1;k>i;k--)p-=cholesky[ix(k,i)]*a[k];
            a[i]=p/cholesky[ix(i,i)];
        }
        return true;
    }
    private void contract(Mode m,boolean right){
        double[] out=right?m.b:m.a,x=right?m.a:m.b;
        Arrays.fill(out,0.);
        double center=(totalU*m.first+totalV*m.second)/rows;
        double sign=alternating?-1.:1.;
        int p=0;
        for(int j=0;j<dim;j++)for(int i=0;i<=j;i++,p++){
            double y=m.first*one[p]+m.second*two[p]-center*product[p];
            if(right)y*=sign;
            out[j]+=y*x[i];
            if(i!=j)out[i]+=sign*y*x[j];
        }
    }
    private boolean output(Mode m){
        double u=0.,v=0.,mean=0.;
        int p=0;
        for(int j=0;j<dim;j++)for(int i=0;i<=j;i++,p++){
            double f=m.a[j]*m.b[i];
            if(i!=j)f+=(alternating?-1.:1.)*m.a[i]*m.b[j];
            u+=f*one[p];v+=f*two[p];mean+=f*product[p];
        }
        m.mean=mean/rows;
        u-=m.mean*totalU;v-=m.mean*totalV;
        double r=StrictMath.hypot(u,v);
        if(!(r>1.e-10))return false;
        m.first=u/r;m.second=v/r;m.strength=r/rows;return true;
    }
    Mode propose(){
        if(rows<2)return null;
        double ridge=factor();
        // Deterministic initialization from the largest standardized
        // entry of the response tensor, no random restarts or grid search.
        int at=-1;double best=0.,u=0.,v=0.;
        for(int j=0;j<dim;j++)for(int i=0;i<=j;i++){
            int p=ix(j,i);
            double x=one[p]-product[p]*(totalU/rows);
            double y=two[p]-product[p]*(totalV/rows);
            double score=(x*x+y*y)/((ridge+gram[ix(i,i)])*(ridge+gram[ix(j,j)]));
            if(score>best){at=i;best=score;u=x;v=y;}
        }
        if(at<0||!(best>1.e-20))return null;
        double norm=StrictMath.hypot(u,v);
        Mode m=new Mode(dim,alternating);
        m.first=u/norm;m.second=v/norm;m.b[at]=1.;
        for(int epoch=0;epoch<PASSES;epoch++){
            contract(m,false);if(!solve(m.a))return null;
            contract(m,true);if(!solve(m.b)||!output(m))return null;
        }
        return m;
    }
}
