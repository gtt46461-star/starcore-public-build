package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/** Geometry of two point-in-time fields on the same ten symbols.
 * All columns are formed before the winner is observed. One hypothesis
 * asks whether simultaneous levels are predictive together. The other
 * asks whether following a trajectory in one direction differs from
 * following the same trajectory backwards. Both remove the declared
 * first-order components on this issue, including ties. */
final class RankFieldR24 {
    static final int K=10,MAIN=4,DIM=8;
    private final double[][] a=new double[MAIN][K],b=new double[MAIN][K];
    private final double[][] current=new double[MAIN][K],basis=new double[DIM-1][K];
    private int last=-2,count;
    private static final double EPS=1.e-10;

    /** Conditional expectations under all permutations within each tied
     * block. Unscaled rank coordinates are -9,-7,...,9. The second degree
     * polynomial has mean zero since their mean square is 33. */
    static boolean ranks(double[] source,int offset,double[] level,double[] curve){
        boolean variation=false;
        for(int j=0;j<K;j++){
            double x=source[offset+j];
            if(!Double.isFinite(x))return false;
            int lo=0,n=0;
            for(int k=0;k<K;k++){
                double v=source[offset+k];
                if(v<x)lo++;
                if(v==x)n++;
            }
            int mean=2*lo+n-10;
            level[j]=mean/9.;
            curve[j]=(3.*mean*mean+n*n-100)/144.;
            if(n<K)variation=true;
        }
        return variation;
    }

    static double dot(double[] x,double[] y){
        double total=0;
        for(int j=0;j<K;j++)total+=x[j]*y[j];
        return total;
    }
    private static void center(double[] x){
        double total=0;
        for(int j=0;j<K;j++)total+=x[j];
        for(int j=0;j<K;j++)x[j]-=total/K;
    }
    // Use two orthogonalization passes. For degenerate fields the unused
    // column vanishes. Do not magnify a vanishing residual to unit length.
    private void remove(double[] x,int cols){
        for(int pass=0;pass<2;pass++){
            center(x);
            for(int k=0;k<cols;k++){
                double r=dot(basis[k],x);
                for(int j=0;j<K;j++)x[j]-=basis[k][j]*r;
            }
        }
    }
    private void decompose(double[][] out,boolean area){
        for(int k=0;k<MAIN;k++){
            System.arraycopy(current[k],0,out[k],0,K);
            double[] v=basis[k];
            System.arraycopy(current[k],0,v,0,K);
            remove(v,k);
            double length=StrictMath.sqrt(dot(v,v));
            if(length<EPS)Arrays.fill(v,0.);
            else for(int j=0;j<K;j++)v[j]/=length;
        }
        for(int u=0;u<2;u++)for(int v=2;v<4;v++){
            double[] effect=out[MAIN+2*u+v-2];
            for(int j=0;j<K;j++){
                if(area){
                    // Oriented double area of three consecutive observations
                    // in the two-dimensional plane of these rank coordinates.
                    effect[j]=((b[u][j]-a[u][j])*(current[v][j]-a[v][j])
                              -(b[v][j]-a[v][j])*(current[u][j]-a[u][j]))*.25;
                }else effect[j]=current[u][j]*current[v][j];
            }
            remove(effect,MAIN);
            double max=1.;
            for(double x:effect)max=Math.max(max,Math.abs(x));
            if(dot(effect,effect)<EPS*EPS)Arrays.fill(effect,0.);
            else if(max>1.)for(int j=0;j<K;j++)effect[j]/=max;
        }
    }
    private static boolean intensity(double[] src,int offset,double[] out,boolean order,double[] scratch){
        if(order)return ranks(src,offset,out,scratch);
        for(int j=0;j<K;j++){
            double v=src[offset+j];if(!Double.isFinite(v))return false;
            out[j]=v;
        }
        center(out);
        double peak=0.;
        for(double v:out)peak=Math.max(peak,Math.abs(v));
        if(peak<=EPS)return false;
        // Preserve relative spacings. Monotone changes of coordinates
        // are NOT interchangeable here, unlike in the rank ablation.
        for(int j=0;j<K;j++)out[j]/=peak;
        return true;
    }
    private void insert(int i,double[] column){
        double[] v=basis[i];System.arraycopy(column,0,v,0,K);
        remove(v,i);double length=StrictMath.sqrt(dot(v,v));
        if(length<EPS)Arrays.fill(v,0.);
        else for(int j=0;j<K;j++)v[j]/=length;
    }
    private void residual(double[] v,int columns){
        remove(v,columns);
        if(dot(v,v)<EPS*EPS){Arrays.fill(v,0.);return;}
        double max=1.;
        for(double x:v)max=Math.max(max,Math.abs(x));
        if(max>1.)for(int j=0;j<K;j++)v[j]/=max;
    }
    // A typed, three-process decomposition. Remove an operand BEFORE
    // projection. Removing only its final coefficient would leave its
    // information in every residual, invalidating the comparison.
    boolean tensor(double[] path,double[] channel,double[] age,int at,RankSurfaceR24.Cut cut,double[][] out){
        boolean order=cut==RankSurfaceR24.Cut.OTHER;
        double[] x=out[0],xx=out[1],y=out[2],z=out[3];
        if(!intensity(path,at,x,order,xx)||!intensity(channel,at,y,order,xx)
                ||!intensity(age,at,z,order,xx))return false;
        if(cut==RankSurfaceR24.Cut.NO_LEFT)Arrays.fill(x,0.);
        if(cut==RankSurfaceR24.Cut.NO_RIGHT)Arrays.fill(y,0.);
        if(cut==RankSurfaceR24.Cut.NO_THIRD)Arrays.fill(z,0.);
        for(int j=0;j<K;j++){
            xx[j]=x[j]*x[j];
            out[4][j]=x[j]*y[j];out[5][j]=x[j]*z[j];out[6][j]=y[j]*z[j];
            out[7][j]=cut==RankSurfaceR24.Cut.PAIR_ONLY?0.:x[j]*y[j]*z[j];
        }
        center(xx);
        for(int k=0;k<MAIN;k++)insert(k,out[k]);
        for(int k=MAIN;k<DIM-1;k++){
            residual(out[k],MAIN);
            insert(k,out[k]);
        }
        // The trilinear remainder is also orthogonal to all three
        // pair interactions, including the observation-only pair.
        residual(out[DIM-1],DIM-1);
        return true;
    }
    void reset(){last=-2;count=0;}
    boolean read(int t,double[] left,double[] right,int offset,boolean area,double[][] out){
        if(t!=last+1)count=0;
        if(!ranks(left,offset,current[0],current[1])||!ranks(right,offset,current[2],current[3])){
            reset();return false;
        }
        last=t;
        boolean ready=!area||count>=2;
        if(ready)decompose(out,area);
        if(area)for(int k=0;k<MAIN;k++){
            System.arraycopy(b[k],0,a[k],0,K);
            System.arraycopy(current[k],0,b[k],0,K);
        }
        count++;
        return ready;
    }
}
