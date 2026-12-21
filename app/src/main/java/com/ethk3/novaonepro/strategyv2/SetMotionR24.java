package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;

/**
 * Geometry of the predicted set, measured on disjoint blocks of past
 * position permutations. No draw label for the pending prediction is
 * consulted. A row records destination slot -> previous origin slot.
 * The other two words apply two consecutive movements in chronological
 * and reversed order. A block of m rows has m-1 and m-2 edges, respectively.
 *
 * The columns store these three 10 by 10 binary matrices in slices of
 * 64 physical rows. The query selects any of 120 triples with three
 * Boolean unions. The index is lazy and disposable. A cached bit is not
 * evidence of visibility at a different forecast origin.
 */
final class SetMotionR24 {
    static final int FIRST=ChoiceGeometryR24.END,STEP=9,END=FIRST+STEP*(MARKS.length-1);
    static final int WORK=32768,MAX_ROWS=8192;
    private static final String[] TERMS={"单步转移差","两步依赖差","顺逆路径差"};
    private static final String[] ORDER={"单点","净配对","净三元"};
    // Harmonics on the 120 possible 3-sets, with common denominator
    // 105. Exact integer numerators prevent ties from changing sign.
    private static final int[][] H={{-45,5,55,105},{15,-15,15,105},{-3,5,-15,105}};
    private static final double[] SCALE={3.,StrictMath.sqrt(35.),StrictMath.sqrt(75.)};
    static String[] names(String[] old){
        if(old.length!=FIRST||END>128)throw new IllegalStateException("R24_MOTION_FIELDS");
        var out=Arrays.copyOf(old,END);
        for(int j=FIRST;j<END;j++){
            int q=(j-FIRST)/STEP,k=(j-FIRST)%STEP;
            out[j]="近"+MARKS[q]+"期对前"+(MARKS[q+1]-MARKS[q])+"期的"+ORDER[k%3]+TERMS[k/3];
        }
        return out;
    }
    static long bytes(int rows){
        int n=Math.min(rows,MAX_ROWS);
        return 4096L+4L*n+2400L*((n+63L)/64L);
    }
    private ReplayDatasetR27 data;
    private int words,last=-1,first;
    private long stamp;
    private long[] index;
    // Positive for one edge, negative for a complete pair, zero if empty.
    // Keep the full physical index plus one. A later visit of this ring
    // position must not reinterpret a former occupant as a new draw.
    private int[] occupied;
    private final int[] recent=new int[10],older=new int[10],inverse=new int[10];
    private final double[] left=new double[STEP],right=new double[STEP];
    private static boolean shown(ReplayDatasetR27 d,int i,long at){
        return d.legacyIdentityR31||d.recordedDrawKnownByR341(i,at)&&!d.causal.placeholder(i);
    }
    private void open(ReplayDatasetR27 d){
        int count=Math.min(d.size(),MAX_ROWS),n=(count+63)>>>6;
        index=new long[n*300];occupied=new int[count];words=n;last=-1;data=d;
    }
    private void map(int i,int[] result){
        int[] a=data.draws[i-1],b=data.draws[i];
        for(int j=0;j<10;j++)inverse[a[j]-1]=j;
        for(int j=0;j<10;j++)result[j]=inverse[b[j]-1];
    }
    private void offer(int t,boolean paths){
        int slot=t&(MAX_ROWS-1),id=t+1;
        int resident=occupied[slot];
        if(resident==-id||!paths&&resident==id)return;
        map(t,recent);
        if(paths)map(t-1,older);
        int word=slot>>>6;long mask=1L<<(t&63);
        if(resident!=0&&resident!=id)
            for(int i=word;i<index.length;i+=words)index[i]&=~mask;
        for(int i=0;i<10;i++){
            index[(10*i+recent[i])*words+word]|=mask;
            if(paths){
                index[(100+10*i+older[recent[i]])*words+word]|=mask;
                index[(200+10*i+recent[older[i]])*words+word]|=mask;
            }
        }
        occupied[slot]=paths?-id:id;
    }
    // Return the start of a segment that is both contiguous and already
    // known. A previous run can be reused only at a non-decreasing cutoff.
    // A formerly missing row may extend the left edge on a later issue.
    private int prepare(ReplayDatasetR27 d,int end,long at,int size){
        if(data!=d)open(d);
        int bound=Math.max(0,end+1-size),start=end;
        if(!shown(d,end,at))return end+1;
        while(start>bound){
            if(start==last&&at>=stamp&&start>first){start=Math.max(bound,first);continue;}
            int t=start-1;
            if(!d.consecutive(start,1)||!shown(d,t,at))break;
            if(!d.legacyIdentityR31){
                long then=d.causal.before(t);
                if(then<=0||then>=d.causal.before(start))break;
            }
            start=t;
            if((t&255)==0)CooperativeContinuationR26.poll();
        }
        // Only newly visible edges or newly joined pairs need indexing.
        int oldEnd=last,oldStart=first;
        for(int i=start+1;i<=end;i++){
            if(i>oldStart+1&&i<=oldEnd){i=oldEnd;continue;}
            if((i&255)==0)CooperativeContinuationR26.poll();
            offer(i,i>=start+2);
        }
        last=end;first=start;stamp=at;
        return start;
    }
    private long members(int row,int k,int a,int b,int c){
        int p=(10*row)*words+(k&((MAX_ROWS>>>6)-1));
        return index[p+a]|index[p+b]|index[p+c];
    }
    private void overlaps(int path,int start,int end,int[] slots,double[] dst){
        int a=slots[0],b=slots[1],c=slots[2],u=a*words,v=b*words,w=c*words;
        int one=0,pair=0,triple=0;
        int lo=start>>>6,hi=end>>>6;
        for(int k=lo;k<=hi;k++){
            long mask=k==lo?-1L<<(start&63):-1L;
            if(k==hi)mask&=-1L>>>(63-(end&63));
            long x=mask&members(path*10+a,k,u,v,w);
            long y=mask&members(path*10+b,k,u,v,w);
            long z=mask&members(path*10+c,k,u,v,w);
            long both=x&y;
            one+=Long.bitCount(x)+Long.bitCount(y)+Long.bitCount(z);
            pair+=Long.bitCount(both)+Long.bitCount(x&z)+Long.bitCount(y&z);
            triple+=Long.bitCount(both&z);
        }
        int n=end-start+1,n0=n-one+pair-triple,n1=one-2*pair+3*triple,n2=pair-3*triple;
        for(int k=0;k<3;k++){
            int[] h=H[k];
            dst[path*3+k]=(n0*h[0]+n1*h[1]+n2*h[2]+triple*h[3])/(105.*n);
        }
    }
    private void block(int start,int end,int[] slots,double[] dst){
        overlaps(0,start+1,end,slots,dst);
        overlaps(1,start+2,end,slots,dst);
        overlaps(2,start+2,end,slots,dst);
        for(int i=0;i<3;i++){
            // Compare a two-edge return with the square of the
            // corresponding one-edge moment. Keep the noncommuting
            // part separate. These are contrasts, not probabilities.
            dst[i+6]=dst[i+3]-dst[i+6];
            dst[i+3]-=dst[i]*dst[i];
        }
    }
    static double encode(double v){
        return .1*(1.+v/StrictMath.sqrt(1.+v*v));
    }
    void read(ReplayDatasetR27 d,int source,long before,int[] slots,double[] out,int limit){
        Arrays.fill(out,FIRST,END,Double.NaN);
        int pairs=(limit-FIRST+STEP-1)/STEP;
        if(pairs<=0||source+1<MARKS[1])return;
        int start=prepare(d,source,before,MARKS[pairs]);
        for(int j=0;j<pairs;j++){
            int width=MARKS[j],total=MARKS[j+1],mid=source+1-width,base=source+1-total;
            if(base<start)break;
            block(mid,source,slots,left);block(base,mid-1,slots,right);
            for(int i=0;i<STEP;i++){
                int drop=i<3?1:2;
                double scale=1./StrictMath.sqrt(1./(width-drop)+1./(total-width-drop));
                out[FIRST+j*STEP+i]=encode((left[i]-right[i])*scale*SCALE[i%3]);
            }
        }
    }
}
