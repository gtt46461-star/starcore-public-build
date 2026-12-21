package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;
import static com.ethk3.novaonepro.strategyv2.LagProjectionR24.TERMS;

/**
 * At issue t let a be the last disclosed permutation, g=t-a. A donor
 * j predicts its own outcome at j+g and uses an already disclosed path
 * ending at j. BOTH endpoints and every interior letter are checked.
 * The suffix is never compacted. All known rows can become anchors; a
 * late arrival cannot overwrite a past query. Disjoint ages avoid paying
 * one target twice as "short" and "long".
 */
final class LagCalendarR24 {
    static final int BANDS=3,FEATURES=BANDS*TERMS;
    static final int[] AGES=ages();
    // All 64 latest endpoints, then one physical endpoint per bin at
    // successively doubled resolution. Bin offsets cycle without consulting
    // any label, digit or query parameter. Missing entries are not replaced.
    static int[] ages(){
        int[] a=new int[640];int n=0;
        for(int i=0;i<64;i++)a[n++]=i;
        for(int age=64;age<1<<20;age<<=1){
            int stride=age/32;
            for(int k=0;k<32;k++)a[n++]=age+k*stride+((k*13+7)&(stride-1));
        }
        return Arrays.copyOf(a,n);
    }
    static int band(int age){return age<64?0:age<512?1:2;}
    interface Listener {
        void settle(int index,int t);
        /** A row outside the label cut may still be a disclosed operand.
         * Existing listeners consume eligible labels only. */
        default void release(int index,int t,boolean label){if(label)settle(index,t);}
        void boundary(int t);
    }
    final ReplayDatasetR27 d;
    final int[][] labels;
    final int position;
    final boolean oriented;
    final LagWordR24.Coordinates path;
    final int[] pending;
    int size,now=-1;
    long clock=-1;
    final LagProjectionR24[] design=new LagProjectionR24[BANDS];
    final double[] x=new double[FEATURES*K];
    final int[] ranks=new int[BANDS];
    int anchor,horizon,samples;
    LagCalendarR24(ReplayDatasetR27 data,int[][] y,int end,int tp,long word,boolean exterior){
        this(data,y,end,tp,word,exterior,false);
    }
    LagCalendarR24(ReplayDatasetR27 data,int[][] y,int end,int tp,long word,boolean exterior,boolean inverseOnly){
        require(end>=0&&end<=data.size()&&end<=1<<20&&y.length>=end&&tp>=1&&tp<=K);
        d=data;labels=y;position=tp-1;oriented=exterior;
        path=new LagWordR24(word).new Coordinates(data,end,inverseOnly);
        pending=new int[end];
        Arrays.setAll(design,i->new LagProjectionR24());
    }
    // When the next live snapshot exactly extends the prefix, move the
    // disclosure queue to its real dataset. Do not fabricate any future
    // issue, label, opening time or permutation to allocate capacity.
    LagCalendarR24 resumeMatrix(ReplayDatasetR27 actual){
        require(d.size()+2==actual.size()&&labels==d.draws&&now>=-1&&now<d.size()
                &&!oriented&&samples==0&&actual.causal.placeholder(actual.size()-1));
        var r=new LagCalendarR24(actual,actual.draws,actual.size(),position+1,edge(0,1),false,true);
        r.size=size;r.now=now;r.clock=clock;r.anchor=anchor;r.horizon=horizon;
        System.arraycopy(pending,0,r.pending,0,size);
        r.path.latest=path.latest;r.path.start=path.start;
        System.arraycopy(path.disclosed,0,r.path.disclosed,0,path.disclosed.length);
        System.arraycopy(path.inverse,0,r.path.inverse,0,path.inverse.length);
        return r;
    }
    private boolean earlier(int x,int y){
        long a=d.knownAtR31[x],b=d.knownAtR31[y];
        return a<b||a==b&&x<y;
    }
    private void insert(int i){
        int k=size++;
        while(k>0){
            int p=(k-1)>>>1;
            if(earlier(pending[p],i))break;
            pending[k]=pending[p];k=p;
        }
        pending[k]=i;
    }
    private int pop(){
        int v=pending[0],x=pending[--size],k=0;
        while(2*k+1<size){
            int j=2*k+1;
            if(j+1<size&&earlier(pending[j+1],pending[j]))j++;
            if(earlier(x,pending[j]))break;
            pending[k]=pending[j];k=j;
        }
        if(size>0)pending[k]=x;
        return v;
    }
    void advance(int t,Listener owner){
        require(t==now+1&&t<pending.length);now=t;
        long at=d.causal.before(t);
        if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(clock<=0||at<=clock))){
            path.clear(t);size=0;owner.boundary(t);
        }
        clock=at;
        if(t>path.start&&(d.legacyIdentityR31||at>0)){
            int i=t-1;
            if(!d.causal.placeholder(i)&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(i,Long.MAX_VALUE)))insert(i);
            while(size>0&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(pending[0],at))){
                if((size&31)==0)CooperativeContinuationR26.poll();
                int r=pop();path.release(r);
                owner.release(r,t,d.causal.label(r));
            }
        }
        anchor=path.latest;horizon=anchor<0?0:t-anchor;
    }
    boolean build(boolean reverse,boolean immediateOnly){
        samples=0;Arrays.fill(x,0.);Arrays.fill(ranks,0);
        for(var block:design)block.clear();
        if(anchor<0||!path.prepare(anchor)||immediateOnly&&horizon!=1)return false;
        int limit=anchor-horizon-path.start;
        for(int i=0;i<AGES.length;i++){
            int age=AGES[i];if(age>limit)break;
            int r=anchor-age,j=r-horizon;
            if(!path.disclosed[r]||!d.causal.label(r)||!path.prepare(j))continue;
            require(r<now&&j>=path.start&&d.ordinals[r]-d.ordinals[j]==d.ordinals[now]-d.ordinals[anchor]);
            int truth=labels[r][position]-1;require(truth>=0&&truth<K);
            design[band(age)].consume(path,position,anchor,j,truth,oriented^reverse);
            samples++;
        }
        if(samples<24)return false;
        for(int i=0;i<BANDS;i++)if(design[i].samples>0)
            ranks[i]=design[i].project(x,i*TERMS*K);
        return true;
    }
    /** Re-express the design in the issued digit coordinates before
     * leaving the current frame. No later word reconstruction is needed. */
    void freeze(float[] features,int offset,int dropped){
        require(offset>=0&&offset+FEATURES*K<=features.length);
        int[] slots=d.draws[anchor];
        for(int j=0;j<FEATURES;j++){
            boolean skip=(dropped&(1<<j))!=0;
            int dest=offset+j*K;
            for(int k=0;k<K;k++){
                double z=x[j*K+k];
                features[dest+slots[k]-1]=skip?0.f:(float)(z/StrictMath.hypot(1.,z));
            }
        }
    }
}
