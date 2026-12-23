package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.TripleFitR24.WALSH;

/**
 * A change in the action of the permutations need not change any digit
 * marginal. Compare adjacent PHYSICAL blocks on three experiments:
 * (1) all ten moving coordinates, (2) all 45 oriented edges and their
 * 90 ordered images, (3) the target response conditional on the seven
 * nonconstant Walsh contrasts of the input. Never count the 62 views
 * of a single draw as independent repetitions. A winning code proposes
 * a new conditional law. It has no live selection or qualification power.
 */
final class MatrixBreakR24 {
    static final int EDGES=K*(K-1)/2,IMAGES=2*EDGES,MODES=7;
    static final int PAIRS=K,PRODUCTS=K+EDGES,TESTS=PRODUCTS+MODES;
    private static final int START=K*K+EDGES*IMAGES,DIM=START+MODES*2*K;
    static final int MIN_SHIFT=1;
    static final double[] LOG=logs();
    private static double[] logs(){
        var r=new double[2*10000+IMAGES+1];
        for(int i=1;i<r.length;i++)r[i]=StrictMath.log(i);
        return r;
    }
    // The odd products in a matched pair are usually small, even when
    // the trace is long. Reuse exact log ratios, never log(a)-log(b):
    // the latter would alter rounding and could move a decision boundary.
    private static final int HALF=64;
    private static final double[] GAIN=pairTable();
    private static double[] pairTable(){
        var table=new double[HALF*HALF];
        for(int i=0;i<HALF;i++)for(int j=0;j<HALF;j++){
            int a=2*i+1,b=2*j+1;
            table[i*HALF+j]=StrictMath.log((2.*a)/(a+b));
        }
        return table;
    }
    // Both factors are 2*count + 1, and each count is at most 8192.
    static double logRatio(int left,int right){
        return (left|right)<2*HALF?GAIN[(left>>>1)*HALF+(right>>>1)]:
                StrictMath.log((2.*left)/(left+right));
    }
    static final class Block {
        final short[] counts=new short[DIM];
        final int[] response=new int[8*K];
        int n;
        void clear(){
            n=0;Arrays.fill(counts,(short)0);Arrays.fill(response,0);
        }
    }
    static final class Window {
        final int shift,width;
        final double penalty;
        final double[] advantage=new double[TESTS];
        final Block old=new Block(),now=new Block();
        long id=Long.MIN_VALUE;
        int pairs,looks;
        final int[] used=new int[MODES*2];
        Window(int exponent){
            shift=exponent;width=1<<shift;
            penalty=StrictMath.log(TESTS*(double)shift*(shift+1.));
        }
        void reset(){
            if(id!=Long.MIN_VALUE){old.clear();now.clear();id=Long.MIN_VALUE;}
            Arrays.fill(advantage,0.);pairs=looks=0;
        }
        private void roll(long next){
            if(next==id)return;
            int previous=next==id+1?now.n:0;
            if(pairs!=0)Arrays.fill(old.counts,(short)0);
            System.arraycopy(now.response,0,old.response,0,old.response.length);
            old.n=previous;now.clear();pairs=0;
            id=next;Arrays.fill(advantage,0.);Arrays.fill(used,0);
        }
        // Condition on the UNORDERED pair. If before/after are
        // exchangeable given earlier pairs, either order has probability
        // 1/2, even in a sparse category with unknown base frequency.
        // Learn direction from past pairs only. A new/new or repeated
        // same/same pair gives zero advantage. No plug-in null fit.
        private void pair(int channel,int a,int b){
            if(a!=b){
                int left=(2*old.counts[a]+1)*(2*now.counts[b]+1);
                int right=(2*old.counts[b]+1)*(2*now.counts[a]+1);
                if(left!=right)advantage[channel]+=logRatio(left,right);
            }
            old.counts[a]++;now.counts[b]++;
        }
        void push(long ordinal,int cell,int y,int[] keys,int allowed,boolean edges,
                  long earlier,int target,int[] previous,long[] stamps,long[] history){
            roll(ordinal>>shift);
            now.n++;now.response[cell*K+y]++;
            if(earlier==0||old.n*2<width)return;
            pairs++;
            for(int i=0;i<K;i++){
                previous[i]=(int)(earlier>>>(4*i))&15;
                pair(i,i*K+previous[i],keys[i]);
            }
            int pos=K;
            if(edges)for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
                int x=previous[i],z=previous[j];
                pair(pos,K*K+(pos-PAIRS)*IMAGES+x*(K-1)+(z<x?z:z-1),keys[pos]);
                pos++;
            }
            // Conditional responses must be paired under the SAME
            // predicate. Match chronologically inside the adjacent old
            // block using the pre-issue design only. No searching on y,
            // duplicating an observation, or borrowing across a gap.
            long origin=ordinal&-((long)width);
            if(origin<Long.MIN_VALUE+width)return;
            for(int j=1;j<=MODES;j++)if((allowed&(1<<j))!=0){
                int sign=WALSH[cell][j],side=(j-1)*2+(sign<0?1:0);
                int start=START+side*K;
                while(used[side]<width){
                    long past=origin-width+used[side]++;
                    int slot=(int)Math.floorMod(past,(long)history.length);
                    if(stamps[slot]!=past)continue;
                    long record=history[slot];
                    if(record==0||WALSH[(int)(record>>>(K*4))&7][j]!=sign)continue;
                    int oldTarget=(int)(record>>>(4*target))&15;
                    pair(PRODUCTS+j-1,start+oldTarget,start+y);
                    break;
                }
            }
        }
        boolean ready(long ordinal,long last){
            return (ordinal&(width-1))==width-1&&pairs*2>=width
                    &&ordinal>=Long.MIN_VALUE+2L*width&&ordinal-2L*width+1>last;
        }
    }
    final Window[] windows;
    final int[] keys=new int[PRODUCTS],image=new int[K];
    final int target,allowed;
    private final long[] stamps,history;
    private final int[] previous=new int[K];
    final boolean edges;
    private long last=Long.MIN_VALUE,seen=Long.MIN_VALUE;
    int alarms;
    private final Window shock=new Window(1);
    Window turn(long ordinal,ResponseShockR24 loss){
        require(loss.volume>=2&&loss.gain>0.&&loss.previous>0&&ordinal==seen);
        System.arraycopy(loss.prefix,0,shock.old.response,0,loss.prefix.length);
        System.arraycopy(loss.suffix,0,shock.now.response,0,loss.suffix.length);
        shock.old.n=loss.previous;shock.now.n=loss.volume;
        channel=TESTS;span=loss.volume;gain=loss.gain;last=ordinal;alarms++;
        return shock;
    }
    int channel,span;
    double gain;
    MatrixBreakR24(int limit,int position,int allowed,boolean edges){
        require(limit>=0&&limit<=10000&&position>=0&&position<K);
        target=position;this.allowed=allowed;this.edges=edges;
        stamps=new long[limit];history=new long[limit];
        int m=0;
        while((1<<(MIN_SHIFT+m))<=limit)m++;
        windows=new Window[m];Arrays.setAll(windows,j->new Window(j+MIN_SHIFT));
    }
    void clear(){
        alarms=0;last=seen=Long.MIN_VALUE;
        Arrays.fill(history,0L);for(Window w:windows)w.reset();
    }
    // Called only at the next physical decision after an actually
    // forecast one-step draw. A catch-up row cannot enter this detector.
    Window offer(long ordinal,int cell,int[] row,byte[] slot,int off){
        require(ordinal>seen&&cell>=0&&cell<8);seen=ordinal;
        int all=0;
        for(int i=0;i<K;i++){
            int x=slot[off+row[i]-1];
            require(x>=0&&x<K);
            image[i]=x;keys[i]=i*K+x;all|=1<<x;
        }
        require(all==(1<<K)-1);
        int pos=K;
        if(edges)for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
            int a=image[i],b=image[j];
            keys[pos]=K*K+(pos-PAIRS)*IMAGES+a*(K-1)+(b<a?b:b-1);
            pos++;
        }
        // Ten four-bit coordinates plus the three sensor bits and
        // a presence bit. Access requires the exact physical ordinal.
        long packed=(long)(cell+8)<<(4*K);
        for(int i=0;i<K;i++)packed|=(long)image[i]<<(4*i);
        Window selected=null;
        double price=StrictMath.log1p(alarms);
        channel=-1;span=0;gain=0.;
        for(var w:windows){
            // Even perfect directions could not pay for these short
            // intervals, so avoid maintaining their paired tables.
            if(w.width*LOG[2]<=w.penalty||ordinal<Long.MIN_VALUE+w.width)continue;
            long age=ordinal-w.width;
            int s=(int)Math.floorMod(age,(long)stamps.length);
            long past=stamps[s]==age?history[s]:0L;
            w.push(ordinal,cell,image[target],keys,allowed,edges,past,target,previous,stamps,history);
            if(!w.ready(ordinal,last))continue;
            // A description cost for repeated examinations of one scale.
            // No formal error rate is inferred for dependent draw streams.
            int index=++w.looks;
            double look=index<LOG.length?LOG[index]:StrictMath.log(index);
            for(int k=0;k<TESTS;k++){
                double net=w.advantage[k]-w.penalty-price-look;
                if(net>gain){selected=w;span=w.width;channel=k;gain=net;}
            }
        }
        int slotId=(int)Math.floorMod(ordinal,(long)stamps.length);
        stamps[slotId]=ordinal;history[slotId]=packed;
        if(selected!=null){last=ordinal;alarms++;}
        return selected;
    }
}
