package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;

/**
 * The response to a pair of orthogonal position-by-digit fields.
 * A whole assignment contributes one point. For any centered unit
 * field the matched sum, scaled by sqrt(N-1)/N, has mean zero and
 * variance one under the reference uniform permutation. The two sums
 * have zero covariance by construction. Hence the other coordinates
 * are centered products, including a genuinely cross-field response.
 *
 * A Fenwick tree places an observation at its issue index ONLY after
 * it has become visible. Do not close a gap by compressing the axis.
 * Compute a causal row of the lag matrix in a Haar basis, using just
 * the available observations and their exact effective sample sizes.
 */
final class HankelTraceR24 {
    static final int WIDTH=5,SCALES=14,TERMS=WIDTH*SCALES;
    static final int CAP=10000;
    private final int end;
    // The largest legal issue and count are both <=10,000.
    // Keep the five response coordinates in full double precision.
    private final char[] count,run;
    private final boolean[] seen;
    private final double[] tree;
    private final double[] right=new double[WIDTH],left=new double[WIDTH];
    private final double[] current=new double[WIDTH];
    int first,now=-1;
    HankelTraceR24(int end){
        if(end<0||end>CAP||end>Character.MAX_VALUE)throw new IllegalArgumentException("R24_HANKEL_RANGE");
        this.end=end;count=new char[end+1];run=new char[end+1];tree=new double[(end+1)*WIDTH];seen=new boolean[end];
    }
    void advance(int at,boolean reset){
        if(at!=now+1||at>=end)throw new IllegalArgumentException("R24_HANKEL_STEP");
        now=at;if(reset)first=at;
    }
    static double matched(double[] field,int[] assignment){
        return AllocationWordR24.assigned(field,assignment)*StrictMath.sqrt(N-1.)/N;
    }
    void record(int issue,double u,double v,boolean hasU,boolean hasV){
        if(issue<first||issue>=now||seen[issue]||!Double.isFinite(u+v)
                ||Math.max(Math.abs(u),Math.abs(v))>N||!hasU&&u!=0.||!hasV&&v!=0.)
            throw new IllegalArgumentException("R24_HANKEL_RECORD");
        seen[issue]=true;
        if(!hasU&&!hasV)return;
        current[0]=u;current[1]=v;
        current[2]=u*v;
        current[3]=hasU?(u*u-1.)/StrictMath.sqrt(2.):0.;
        current[4]=hasV?(v*v-1.)/StrictMath.sqrt(2.):0.;
        for(int i=issue-first+1;i<=end-first;i+=i&-i){
            if(run[i]!=first){
                run[i]=(char)first;count[i]=0;
                Arrays.fill(tree,i*WIDTH,(i+1)*WIDTH,0.);
            }
            count[i]++;
            for(int j=0;j<WIDTH;j++)tree[i*WIDTH+j]+=current[j];
        }
    }
    private int range(int lo,int hi,double[] out){
        Arrays.fill(out,0.);int n=0;
        // Local indices and lazy epoch clearing keep floating-point
        // cancellation from disclosing anything across a hard reset.
        lo-=first;hi-=first;
        while(hi!=lo){
            if(hi>lo){
                if(run[hi]!=first){hi-=hi&-hi;continue;}
                n+=count[hi];
                for(int j=0;j<WIDTH;j++)out[j]+=tree[hi*WIDTH+j];
                hi-=hi&-hi;
            }else{
                if(run[lo]!=first){lo-=lo&-lo;continue;}
                n-=count[lo];
                for(int j=0;j<WIDTH;j++)out[j]-=tree[lo*WIDTH+j];
                lo-=lo&-lo;
            }
        }
        return n;
    }
    static double squash(double y){return y/StrictMath.sqrt(1.+y*y);}
    int read(double[] out){
        if(out.length<TERMS||now<0)throw new IllegalStateException("R24_HANKEL_INPUT");
        Arrays.fill(out,0.);
        if(now==first)return 0;
        int mask=0;
        int recent=range(now-1,now,right);
        if(recent==1){
            mask=1;
            for(int k=0;k<WIDTH;k++)out[k]=squash(right[k]);
        }
        for(int level=1;level<SCALES&&(1<<level)<=now-first;level++){
            int earlier=range(now-(1<<level),now-(1<<(level-1)),left);
            if(earlier>0&&recent>0){
                double norm=StrictMath.sqrt((double)recent*earlier/(recent+earlier));
                for(int j=0;j<WIDTH;j++)
                    out[level*WIDTH+j]=squash(norm*(right[j]/recent-left[j]/earlier));
                mask|=1<<level;
            }
            for(int j=0;j<WIDTH;j++)right[j]+=left[j];
            recent+=earlier;
        }
        return mask;
    }
}
