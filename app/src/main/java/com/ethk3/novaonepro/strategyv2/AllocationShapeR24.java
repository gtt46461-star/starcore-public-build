package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationLossR24.D;

/**
 * One response vector per observed permutation. For two centered
 * matrices M and H, the covariance of the sums over a uniform matching
 * is their Frobenius inner product divided by (N-1). Thus unit fields
 * have variance one after multiplying the sums by sqrt(N-1)/N. No
 * independence of the swaps, rotations or different axes is assumed.
 *
 * Coordinates are signed responses and centered second moments, not
 * the digit IDs. The second moments distinguish rearrangements that
 * leave all marginal responses unchanged. Terms keep their meaning
 * only while their expression survives. Their entire history, including
 * their crosses with other fields, is cleared before reusing any slot.
 */
final class AllocationShapeR24 {
    static final int TERMS=D+D*(D+1)/2;
    static final int WORK=8192,BYTES=64*1024;
    static int edge(int j,int i){return D+j*(j+1)/2+i;}
    static int count(int width){return width+width*(width+1)/2;}
    static final class Sums {
        final int[] seen=new int[TERMS];
        final double[] sum=new double[TERMS],norm=new double[TERMS];
        void add(int k,double y){
            seen[k]++;sum[k]+=y;norm[k]+=y*y;
        }
        void clear(){
            Arrays.fill(seen,0);Arrays.fill(sum,0.);Arrays.fill(norm,0.);
        }
        void forget(int k){
            seen[k]=0;sum[k]=norm[k]=0.;
        }
        void discardFrom(int j){
            for(int k=j;k<D;k++){
                forget(k);
                for(int i=0;i<=k;i++)forget(edge(k,i));
            }
        }
        void plus(Sums h,int sign){
            for(int k=0;k<TERMS;k++){
                seen[k]+=sign*h.seen[k];sum[k]+=sign*h.sum[k];norm[k]+=sign*h.norm[k];
            }
        }
        // Log integral of exp(b sum(y) - b^2 sum(y^2)/2) against
        // a unit normal measure. A bounded self-normalized objective
        // for learning only. Not a p-value or a qualification test.
        double value(int k){
            if(seen[k]<2)return 0.;
            double z=sum[k],q=1.+Math.max(0.,norm[k]);
            return .5*(z*z/q-StrictMath.log(q));
        }
        void observe(double[][] x,int n,int[] label,double[] scratch){
            for(int j=0;j<n;j++){
                double norm=inner(x[j],x[j])/CELLS;
                if(norm<.5){scratch[j]=Double.NaN;continue;}
                double y=AllocationWordR24.assigned(x[j],label)*StrictMath.sqrt(N-1)/N;
                scratch[j]=y;add(j,y);
                for(int i=0;i<=j;i++)if(Double.isFinite(scratch[i])){
                    double center=i==j?norm:inner(x[j],x[i])/CELLS;
                    add(edge(j,i),y*scratch[i]-center);
                }
            }
        }
    }
    private final double[] reference=new double[TERMS];
    private final Sums selected=new Sums();
    int weighed,supported,searches,coordinate;
    double advantage;
    void start(Sums all,int n,int blocks){
        for(int j=0;j<n;j++){
            reference[j]=all.value(j);
            for(int i=0;i<=j;i++){
                int k=edge(j,i);reference[k]=all.value(k);
            }
        }
        // Pay for the search over coordinates and all available cuts,
        // even if some lack support or reproduce the same direction.
        advantage=StrictMath.log((double)count(n)*Math.max(1,blocks-1));
        coordinate=-1;
        keep(all);
    }
    private boolean trial(Sums a,Sums b,int k){
        if(a.seen[k]<2||b.seen[k]<2)return false;
        searches++;
        double change=a.value(k)+b.value(k)-reference[k];
        if(change<=advantage)return false;
        coordinate=k;advantage=change;return true;
    }
    boolean changed(Sums earlier,Sums recent,int n){
        boolean winner=false;
        for(int j=0;j<n;j++){
            winner|=trial(earlier,recent,j);
            for(int i=0;i<=j;i++)winner|=trial(earlier,recent,edge(j,i));
        }
        return winner;
    }
    void keep(Sums stats){selected.clear();selected.plus(stats,1);}
    // A coefficient learned from conditional local permutations is not
    // automatically evidence for a displacement of the complete field.
    // Discount it by the two-part code for retaining that coordinate
    // versus omitting it. No probabilities or orderings are averaged.
    void restrict(double[] beta,int n){
        for(int j=0;j<n;j++){
            if(beta[j]==0.)continue;
            int seen=selected.seen[j];
            if(seen<2){beta[j]=0.;continue;}
            double v=selected.value(j);
            if(v>0.&&beta[j]*selected.sum[j]>0.)supported++;
            weighed++;
            if(beta[j]*selected.sum[j]<=0.)beta[j]=0.;
            else beta[j]/=1.+StrictMath.exp(-v);
        }
    }
}
