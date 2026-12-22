package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.require;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;

/**
 * Training archive, not a continuous feature window. Each atom is
 * a pair of actual adjacent movements A -> B -> C. No link may
 * cross an issue gap, a bad clock or a missing observation. The
 * interval [t-outer,t-inner) counts original stored rows, including
 * unusable ones. All three endpoints must be inside that interval.
 * The last ten rows are disjoint query data. Age is never reset by
 * filtering an unavailable row. No atom is an action or a label
 * for the pending issue.
 */
final class FragmentArchiveR24 {
    static final int BANDS=MARKS.length-1,CELLS=K*K;
    static final int LIMIT=10000;
    static final class Table {
        // n(x_i=r, y=j). x is the B -> A source permutation,
        // y is the slot in B selected by the target position in C.
        final short[] joint=new short[CELLS*K],x=new short[CELLS],y=new short[K];
        int n,external;
        void clear(){
            n=external=0;
            Arrays.fill(joint,(short)0);Arrays.fill(x,(short)0);Arrays.fill(y,(short)0);
        }
        void add(int[] first,int second,int weight,boolean old){
            n+=weight;if(old)external+=weight;
            require(n>=0&&external>=0&&external<=n);
            y[second]+=weight;
            for(int i=0;i<K;i++){
                int k=i*K+first[i];
                x[k]+=weight;joint[second*CELLS+k]+=weight;
            }
        }
        double centred(int outcome,int k){
            return joint[outcome*CELLS+k]-x[k]*(double)y[outcome]/n;
        }
    }
    final Table[] tables=new Table[BANDS];
    // Ten rows of the query are known at prediction. Do not use
    // the current result or any scored model to form its movements.
    final int[] current=new int[CELLS],slope=new int[CELLS],lastMove=new int[K];
    private final int[] scratch=new int[K],inverse=new int[K];
    private final int[] waiting;
    private final boolean[] ready;
    final int position;
    private final boolean history;
    private int last=-1,size;
    private long stamp;
    private ReplayDatasetR27 previous;
    FragmentArchiveR24(int target,int extent){this(target,extent,true);}
    FragmentArchiveR24(int target,int extent,boolean allowEarlier){
        history=allowEarlier;
        require(target>=0&&target<K&&extent<=LIMIT&&extent>0);
        position=target;
        waiting=new int[extent];ready=new boolean[extent];
        for(int j=0;j<BANDS;j++)if(MARKS[j+1]<extent)tables[j]=new Table();
    }
    // Invoked only by MatrixWarm after checking the entire old prefix,
    // including its label and first-disclosure clocks. No new row is read.
    void extendChecked(ReplayDatasetR27 old,ReplayDatasetR27 next){
        require(next.size()==ready.length&&old.size()+2==next.size());
        if(previous==null)return;
        require(previous==old&&last<old.size());
        previous=next;
    }
    private static boolean known(ReplayDatasetR27 d,int i,long at){
        return d.legacyIdentityR31||(!d.causal.placeholder(i)&&d.recordedDrawKnownByR341(i,at));
    }
    private static boolean adjacent(ReplayDatasetR27 d,int i){
        return d.consecutive(i,1)&&(d.legacyIdentityR31||
                d.causal.before(i-1)>0&&d.causal.before(i-1)<d.causal.before(i));
    }
    private static long at(ReplayDatasetR27 d,int i){
        long[] times=d.knownAtR31;
        return Math.max(times[i],Math.max(times[i-1],times[i-2]));
    }
    private void schedule(ReplayDatasetR27 d,int i,long before){
        if(!adjacent(d,i)||!adjacent(d,i-1)||!known(d,i,Long.MAX_VALUE)
                ||!known(d,i-1,Long.MAX_VALUE)||!known(d,i-2,Long.MAX_VALUE))return;
        if(d.legacyIdentityR31||at(d,i)<=before){ready[i]=true;return;}
        int h=size++;
        long moment=at(d,i);
        while(h>0){
            int p=(h-1)>>>1;if(at(d,waiting[p])<=moment)break;
            waiting[h]=waiting[p];h=p;
        }
        waiting[h]=i;
    }
    private int take(ReplayDatasetR27 d){
        int first=waiting[0],v=waiting[--size],p=0;
        while(2*p+1<size){
            int a=2*p+1;
            if(a+1<size&&at(d,waiting[a+1])<at(d,waiting[a]))a++;
            if(at(d,v)<=at(d,waiting[a]))break;
            waiting[p]=waiting[a];p=a;
        }
        waiting[p]=v;return first;
    }
    private void move(int[] a,int[] b,int[] sequence){
        for(int k=0;k<K;k++)inverse[a[k]-1]=k;
        for(int k=0;k<K;k++)sequence[k]=inverse[b[k]-1];
    }
    private void update(ReplayDatasetR27 d,int i,int weight,int t,Table tab){
        if(!ready[i]||!history&&!d.consecutive(t,t-i))return;
        int[] b=d.draws[i-1];
        move(d.draws[i-2],b,scratch);
        int symbol=d.draws[i][position],j=0;
        while(b[j]!=symbol)j++;
        tab.add(scratch,j,weight,!d.consecutive(t,t-i));
    }
    private void clear(boolean reset){
        last=-1;size=0;
        // Advancing to a disjoint segment cannot visit an older index.
        // A rewind or dataset replacement, on the other hand, can.
        if(reset)Arrays.fill(ready,false);
        for(var v:tables)if(v!=null)v.clear();
    }
    private void window(ReplayDatasetR27 d,int t,long before){
        if(d!=previous||t<last||before<stamp){
            clear(true);previous=d;
        }else if(!history&&last>=0&&!d.consecutive(t,t-last)){
            clear(false);
        }
        int first=history?2:2+d.segmentStart[d.segment[t]];
        if(last==t&&stamp==before)return;
        // A new segment cannot carry either a model vote or a link.
        // A table may still describe complete historical observations.
        if(last>=0&&!d.consecutive(t,t-last))
            for(var v:tables)if(v!=null)v.external=v.n;
        // Late labels join the OLD window first. Expiry and transfer
        // below then account for each exactly once in the new ranges.
        while(size>0&&at(d,waiting[0])<=before){
            if((size&127)==0)CooperativeContinuationR26.poll();
            int i=take(d);require(!ready[i]);ready[i]=true;
            for(int j=0;j<BANDS;j++)if(tables[j]!=null&&last>=MARKS[j+1]&&i>=last-MARKS[j+1]+2&&i<last-MARKS[j])
                update(d,i,1,t,tables[j]);
        }
        for(int i=Math.max(first,last-MARKS[0]);i<t-MARKS[0];i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            schedule(d,i,before);
        }
        for(int j=0;j<BANDS;j++){
            var tab=tables[j];if(tab==null)continue;
            int outer=MARKS[j+1],inner=MARKS[j];
            int lo=Math.max(first,t-outer+2),hi=t-inner;
            int start=Math.max(first,last-outer+2),end=last-inner;
            // Tables are awake only once the entire physical interval
            // exists. This prevents a partial old bank trading as a full one.
            if(t<outer)continue;
            if(last>=outer)for(int i=start;i<Math.min(end,lo);i++){
                if((i&127)==0)CooperativeContinuationR26.poll();
                update(d,i,-1,t,tab);
            }
            for(int i=last<outer?lo:Math.max(lo,end);i<hi;i++){
                if((i&127)==0)CooperativeContinuationR26.poll();
                update(d,i,1,t,tab);
            }
            require(tab.n<=outer-inner-2);
        }
        last=t;stamp=before;
    }
    boolean read(ReplayDatasetR27 d,int t){
        require(t>=0&&t<d.size()&&t<ready.length);
        if(t<MARKS[1])return false;
        long before=d.causal.before(t);
        if(!d.legacyIdentityR31&&before<=0)return false;
        for(int i=t-MARKS[0];i<t;i++)
            if(!known(d,i,before)||!adjacent(d,i+1))return false;
        window(d,t,before);
        Arrays.fill(current,0);Arrays.fill(slope,0);
        for(int i=t-MARKS[0]+1;i<t;i++){
            move(d.draws[i-1],d.draws[i],lastMove);
            for(int k=0;k<K;k++){
                int slot=k*K+lastMove[k];
                current[slot]++;
                slope[slot]+=i-(t-5);
            }
        }
        return true;
    }
    static int capacity(int band){return MARKS[band+1]-MARKS[band]-2;}
    boolean reusableAt(ReplayDatasetR27 d,int seat,int t){
        return history&&previous==d&&position==seat&&last==t&&stamp==d.causal.before(t);
    }
    boolean supports(int band){
        var v=tables[band];
        return v!=null&&last>=MARKS[band+1]&&v.n*2>=capacity(band);
    }
}
