package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;

/**
 * Estimate how much of a nominal three-slot advantage transfers.
 * A local likelihood is a mixture on the segment joining the uniform
 * law and the actual ten-way distribution. The observation is the event
 * "the previously chosen set contains the answer". No symbol frequencies
 * or answer-dependent partition are used to form the event.
 *
 * The routing tree grows from the observed geometry of forecasts. A node
 * compares pooled prediction against separate children by their marginal
 * likelihoods. Branch cuts are online means computed before the current
 * exposure. Both the partition and the set are stored on the ticket.
 * Numerical integration points are NOT strategies, votes or policies.
 */
final class SetReliabilityR24 {
    static final int DEPTH=3,FIRST=1<<DEPTH,SLOTS=2*FIRST,MASK=(1<<K)-1;
    static final double BASE=3./K;
    private static final int ORDER=8;
    private static final double[] X=new double[ORDER];
    static {
        // Equal-weight Chebyshev quadrature for a Beta(1/2,1/2) prior.
        for(int j=0;j<ORDER;j++)X[j]=(1.-StrictMath.cos(Math.PI*(j+.5)/ORDER))*.5;
    }
    private final double[] weight=new double[SLOTS*ORDER],pool=new double[FIRST],mean=new double[FIRST];
    private final int[] count=new int[FIRST],seen=new int[SLOTS];
    private final boolean rootOnly;
    SetReliabilityR24(boolean basic){rootOnly=basic;clear();}
    void clear(){
        Arrays.fill(weight,1./ORDER);Arrays.fill(pool,.5);Arrays.fill(mean,0.);
        Arrays.fill(count,0);Arrays.fill(seen,0);
    }
    // Return zero for an ambiguous third place. Ties strictly above or
    // below the boundary do not change the issued set.
    int seal(double[] p,int at){
        double a=-1,b=-1,c=-1,d=-1,lo=1.;
        int i=-1,j=-1,k=-1;
        for(int z=0;z<K;z++){
            double v=p[at+z];lo=Math.min(lo,v);
            if(v>a){d=c;c=b;b=a;a=v;k=j;j=i;i=z;}
            else if(v>b){d=c;c=b;b=v;k=j;j=z;}
            else if(v>c){d=c;c=v;k=z;}
            else d=Math.max(d,v);
        }
        if(c-d<=1.e-12)return 0;
        int mask=(1<<i)|(1<<j)|(1<<k);
        double range=a-lo;
        int r=1;
        if(!rootOnly)for(int level=0;level<DEPTH;level++){
            // Overall concentration, separation of ranks 3/4, and how
            // top-heavy the selected triple is relative to the field.
            double x=level==0?a+b+c:level==1?(c-d)/range:(a-c)/range;
            int side=count[r]==0||x<=mean[r]?0:1;
            mean[r]+=(x-mean[r])/(++count[r]);
            r=2*r+side;
        }
        return (r<<K)|mask;
    }
    static double mass(int mask,double[] p,int at){
        int bits=mask&MASK;
        double s=0.;
        for(int k=bits;k!=0;k&=k-1)s+=p[at+Integer.numberOfTrailingZeros(k)];
        return s;
    }
    double shrink(int key){
        if(key==0)return 1.;
        double child=0.;
        for(int r=key>>>K;r>0;r>>=1){
            double here=0.;
            for(int j=0;j<ORDER;j++)here+=X[j]*weight[r*ORDER+j];
            child=rootOnly||r>=FIRST?here:child+pool[r]*(here-child);
        }
        require(child>0.&&child<1.);
        return child;
    }
    // Settle exactly the path recorded before disclosure, never the path
    // today's geometry would choose. Update from the leaves up. A small
    // sequential reset prior leaves recently better partitions reachable.
    void learn(int key,double[] p,int at,int y){
        if(key==0)return;
        double q=mass(key,p,at),child=0.;
        boolean hit=(key&(1<<y))!=0;
        require(q>BASE&&q<=1.);
        for(int r=key>>>K;r>0;r>>=1){
            double here=0.;
            for(int j=0;j<ORDER;j++){
                double v=BASE+X[j]*(q-BASE);
                here+=weight[r*ORDER+j]*=hit?v:1.-v;
            }
            double reset=1./(++seen[r]+1.);
            require(here>0.);
            for(int j=0;j<ORDER;j++)
                weight[r*ORDER+j]=(1.-reset)*(weight[r*ORDER+j]/here)+reset/ORDER;
            if(rootOnly||r>=FIRST)child=here;
            else{
                double pooled=pool[r]*here;
                child=pooled+(1.-pool[r])*child;
                pool[r]=(1.-reset)*(pooled/child)+reset*.5;
            }
        }
    }
}
