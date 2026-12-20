package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.Clock;

/**
 * One training job per fully observed consecutive block. The job ending
 * at j has inputs [j-depth,j) and response j. Its due time is the maximum
 * first-seen time of the entire block. Unrevealed data are never read to
 * schedule or perform a job. No historical action or receipt is created.
 *
 * A decreasing deque maintains the maximum, a minimum heap delivers
 * windows in (availability, original ordinal) order. A late job doesn't
 * obstruct an independent later window. The buffers belong to one run.
 */
final class ObservedBlocksR24 {
    static final int MIN=24,MAX=480;
    private static final int CAP=MAX+2;
    private final int[] deque=new int[CAP],row;
    private final long[] stamp=new long[CAP],due;
    private int head,tail,size;
    private final int depth;

    ObservedBlocksR24(int depth,int end){
        if(depth<MIN||depth>MAX||end<0)throw new IllegalArgumentException("R24_BLOCK_LIMIT");
        this.depth=depth;
        row=new int[end];due=new long[end];
    }
    void reset(){head=tail=size=0;}

    private static long stamp(ReplayDatasetR27 d,int i){
        if(d.legacyIdentityR31)return 0;
        if(!d.recordedDrawKnownByR341(i,Long.MAX_VALUE))return Long.MAX_VALUE;
        return d.knownAtR31[i];
    }
    private static boolean before(long a,int i,long b,int j){return a<b||a==b&&i<j;}
    private void push(long at,int j){
        int k=size++;
        while(k>0){
            int p=(k-1)/2;
            if(!before(at,j,due[p],row[p]))break;
            due[k]=due[p];row[k]=row[p];k=p;
        }
        due[k]=at;row[k]=j;
    }
    // Append the immediately preceding row. On a segment boundary the
    // old segment is not allowed to train the new one.
    boolean advance(Clock c){
        int j=c.t-1;
        if(j<c.first)return false;
        while(head!=tail&&deque[head]<j-depth)head=(head+1)%CAP;
        long value=stamp(c.d,j);
        while(head!=tail){
            int k=(tail+CAP-1)%CAP;
            if(stamp[k]>value)break;
            tail=k;
        }
        stamp[tail]=value;deque[tail]=j;tail=(tail+1)%CAP;
        if(j-c.first>=depth&&stamp[head]!=Long.MAX_VALUE)push(stamp[head],j);
        // Now the predictor's input is [t-depth,t), which has one fewer
        // row than the supervised block just queued for j.
        if(deque[head]==j-depth)head=(head+1)%CAP;
        return c.t-c.first>=depth&&stamp[head]!=Long.MAX_VALUE
                &&(c.d.legacyIdentityR31||stamp[head]<=c.before);
    }
    int take(Clock c){
        if(size==0||!c.d.legacyIdentityR31&&due[0]>c.before)return -1;
        int v=row[0];
        int j=row[--size];long at=due[size];
        int k=0;
        for(int b=1;b<size;b=2*k+1){
            if(b+1<size&&before(due[b+1],row[b+1],due[b],row[b]))b++;
            if(!before(due[b],row[b],at,j))break;
            due[k]=due[b];row[k]=row[b];k=b;
        }
        row[k]=j;due[k]=at;
        return v;
    }
}
