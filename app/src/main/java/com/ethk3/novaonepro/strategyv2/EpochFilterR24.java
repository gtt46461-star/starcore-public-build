package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.SPANS;

/**
 * Exact forward recursion over a latent assignment source and a renewal
 * half-life. A redraw from the source prior starts a new segment. The
 * segment counter is marginalized, with no cap on the number of changes.
 *
 * Observations can arrive in any order. Keep one link per still sealed
 * issue. Closed stretches between two holes collapse to a scaled forward
 * operator. All matrices share ONE scale, including across half-lives.
 * Never recompute a predictor with later data. Only insert its frozen
 * board likelihood into the correct chronological slot.
 */
final class EpochFilterR24 {
    static final int N=7,H=4,STATE=N*H,SQUARE=N*STATE;
    static final class Pending {
        final int issued;
        int through;
        double[] kernel;
        Pending(int target){issued=through=target;}
    }
    final ArrayList<Pending> pending=new ArrayList<>();
    final double[] closed=new double[STATE],view=new double[STATE],vector=new double[STATE];
    final double[] matrix=new double[SQUARE],persist=new double[H];
    int through=-1,last=-1,received,reordered;
    EpochFilterR24(){Arrays.fill(closed,1./STATE);}
    void register(int at){
        if(at<0||at<=last)throw new IllegalStateException("R24_EPOCH_ORDER");
        last=at;pending.add(new Pending(at));
    }
    void time(int dt){
        if(dt<0)throw new IllegalStateException("R24_EPOCH_BACKWARDS");
        for(int h=0;h<H;h++)persist[h]=StrictMath.pow(.5,dt/(double)SPANS[h]);
    }
    static void normalize(double[] v){
        double sum=0.;
        for(double z:v){
            if(!(z>=0.)||!Double.isFinite(z))throw new IllegalStateException("R24_EPOCH_MEASURE");
            sum+=z;
        }
        if(!(sum>0.)||!Double.isFinite(sum))throw new IllegalStateException("R24_EPOCH_ZERO");
        for(int k=0;k<v.length;k++)v[k]/=sum;
    }
    /** Forward each row by T(delta), an optional disclosed diagonal,
     * then the already compacted right interval. A null kernel is identity. */
    void propagate(double[] source,int rows,int dt,double[] opened,double[] right,double[] out){
        time(dt);
        for(int h=0;h<H;h++){
            int block=h*N*N;
            for(int r=0;r<rows;r++){
                int index=(h*rows+r)*N;
                double total=0.;
                if(source==null)total=1.;
                else for(int j=0;j<N;j++)total+=source[index+j];
                double share=total*(1.-persist[h])/N;
                if(right!=null)Arrays.fill(out,index,index+N,0.);
                for(int i=0;i<N;i++){
                    double z=source==null?(i==r?1.:0.):source[index+i];
                    z=share+persist[h]*z;
                    if(opened!=null)z*=opened[i];
                    if(right==null)out[index+i]=z;
                    else for(int j=0;j<N;j++)out[index+j]+=z*right[block+i*N+j];
                }
            }
        }
        normalize(out);
    }
    void forecast(int target,double[] source,double[] duration){
        if(target<=last||target<0)throw new IllegalStateException("R24_EPOCH_FORECAST");
        int date=through;
        System.arraycopy(closed,0,view,0,STATE);
        for(Pending gap:pending){
            if(gap.kernel==null)continue;
            propagate(view,1,date<0?0:gap.issued-date,null,gap.kernel,vector);
            System.arraycopy(vector,0,view,0,STATE);date=gap.through;
        }
        propagate(view,1,date<0?0:target-date,null,null,vector);
        Arrays.fill(source,0.);Arrays.fill(duration,0.);
        for(int h=0;h<H;h++)for(int j=0;j<N;j++){
            double x=vector[h*N+j];source[j]+=x;duration[h]+=x;
        }
    }
    void reveal(int issued,double[] observed){
        if(observed.length!=N)throw new IllegalArgumentException("R24_EPOCH_SOURCES");
        for(double x:observed)if(!(x>0.)||!Double.isFinite(x))
            throw new IllegalArgumentException("R24_EPOCH_SCORE");
        int lo=0,hi=pending.size();
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            if(pending.get(mid).issued<issued)lo=mid+1;
            else hi=mid;
        }
        if(lo==pending.size()||pending.get(lo).issued!=issued)
            throw new IllegalStateException("R24_EPOCH_UNBOUND");
        Pending hit=pending.get(lo);
        if(lo==0){
            propagate(closed,1,through<0?0:issued-through,observed,hit.kernel,vector);
            System.arraycopy(vector,0,closed,0,STATE);through=hit.through;
        }else{
            Pending left=pending.get(lo-1);
            propagate(left.kernel,N,issued-left.through,observed,hit.kernel,matrix);
            if(left.kernel==null)left.kernel=new double[SQUARE];
            System.arraycopy(matrix,0,left.kernel,0,SQUARE);
            left.through=hit.through;reordered++;
        }
        pending.remove(lo);received++;
    }
}
