package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.*;
import java.util.AbstractList;
import java.util.Arrays;
import static com.ethk3.novaonepro.AtomReplayR27.*;

/**
 * An owned reader of a causal suffix. Counters use integer sufficient
 * statistics, including both directions of a permutation and the two
 * interval moments. Rebuild on non-sequential access or a changed cutoff
 * boundary. The target is never a member of the history view.
 */
public final class AtomRollingR24 {
    static final int[] WIDTH={12,24,60,120,HISTORY};
    private final ReplayDatasetR27 d;
    private Rows rows;

    public AtomRollingR24(ReplayDatasetR27 source){d=source;}
    static final class Rows extends AbstractList<Models.Draw> {
        final Models.Draw[] ring=new Models.Draw[HISTORY];
        final int[][] inv=new int[HISTORY][10],next=new int[HISTORY][10];
        final int[] last=new int[100],count=new int[100],sum=new int[100],squares=new int[100];
        final int[] trans=new int[1000],move=new int[1000],from=new int[100],origin=new int[100];
        final int[][] frequency=new int[WIDTH.length][100];
        int start,end,run,late,backwards;
        long delay;
        Rows(int first){start=end=first;Arrays.fill(last,-1);}
        @Override public Models.Draw get(int i){
            if(i<0||i>=size())throw new IndexOutOfBoundsException();
            return ring[(start+i)%HISTORY];
        }
        @Override public int size(){return end-start;}
        void edge(int l,int r,int sign){
            var a=ring[l];var b=ring[r];
            if(a.openTime>b.openTime)backwards+=sign;
            for(int p=0;p<10;p++){
                int i=p*10+a.numbers[p]-1,j=p*10+inv[l][p];
                trans[i*10+b.numbers[p]-1]+=sign;from[i]+=sign;
                move[j*10+inv[r][p]]+=sign;origin[j]+=sign;
            }
        }
        void latency(Models.Draw row,int sign){
            if(row.openTime<=0||row.fetchTime<=0)return;
            long elapsed=Math.max(0L,row.fetchTime-row.openTime);
            delay+=sign*elapsed;
            if(elapsed>120000L)late+=sign;
        }
        void moment(int ix,int width,int sign){
            count[ix]+=sign;sum[ix]+=sign*width;squares[ix]+=sign*width*width;
        }
        void advance(Models.Draw row){
            if(!row.isValid())throw new IllegalArgumentException("R24_ATOM_ROLL_DRAW");
            int dest=end%HISTORY;
            for(int w=0;w<WIDTH.length;w++){
                int[] bins=frequency[w];
                int[] leaving=size()>=WIDTH[w]?ring[(end-WIDTH[w])%HISTORY].numbers:null;
                for(int p=0;p<10;p++){
                    if(leaving!=null)bins[10*p+leaving[p]-1]--;
                    bins[10*p+row.numbers[p]-1]++;
                }
            }
            if(size()==HISTORY){
                edge(dest,(dest+1)%HISTORY,-1);
                latency(ring[dest],-1);
                for(int p=0;p<10;p++){
                    int ix=10*p+ring[dest].numbers[p]-1;
                    if(last[ix]==start)last[ix]=-1;
                    else moment(ix,next[dest][p]-start,-1);
                }
                start++;
            }
            ring[dest]=row;
            latency(row,1);
            for(int p=0;p<10;p++){
                int n=row.numbers[p]-1,ix=p*10+n;
                inv[dest][n]=p;
                if(last[ix]>=start){
                    moment(ix,end-last[ix],1);
                    next[last[ix]%HISTORY][p]=end;
                }
                last[ix]=end;
            }
            if(end>start){
                int prev=(end-1)%HISTORY;
                edge(prev,dest,1);
                var resolver=TargetIssueResolver.next(ring[prev].issue);
                run=resolver.valid&&row.issue.equals(resolver.targetIssue)?Math.min(HISTORY,run+1):1;
            }else run=1;
            end++;
        }
        int[] control(int p){
            int[] k3=new int[3];
            int mask=0;
            for(int k=0;k<3;k++){
                int best=-1;
                for(int j=0;j<10;j++)if((mask&(1<<j))==0&&
                        (best<0||frequency[3][10*p+j]>frequency[3][10*p+best]))best=j;
                mask|=1<<best;k3[k]=best+1;
            }
            Arrays.sort(k3);return k3;
        }
        void export(double[][][] freq,int[][] gap,double[][] mean,double[][] cv,double[][][] transition,double[][][] migration){
            int n=size();
            for(int ix=0;ix<100;ix++){
                int p=ix/10,j=ix%10;
                for(int w=0;w<WIDTH.length;w++)freq[w][p][j]=frequency[w][ix]/(double)Math.min(n,WIDTH[w]);
                gap[p][j]=last[ix]<0?n:end-1-last[ix];
                int k=count[ix];
                double m=mean[p][j]=k==0?n:sum[ix]/(double)k;
                cv[p][j]=Math.sqrt(k==0?0.:Math.max(0.,squares[ix]/(double)k-m*m))/Math.max(1.,m);
                for(int u=0;u<10;u++){
                    transition[p][j][u]=(trans[ix*10+u]+.25)/(from[ix]+2.5);
                    migration[p][j][u]=(move[ix*10+u]+.25)/(origin[ix]+2.5);
                }
            }
        }
    }
    // Production passes a private, validated prefix and loans each reader
    // to a single thread. A cancelled advance is discarded, never resumed.
    public VisibleFrame read(int target,long cutoff){
        if(target<0||target>=d.size()||cutoff<=0)throw new IllegalArgumentException("R24_ATOM_CLOCK");
        int first=target;
        long lastKnown=0;
        while(first>0&&target-first<HISTORY&&d.ordinals[first-1]==d.ordinals[target]-(target-first+1)
                &&d.recordedDrawKnownByR341(first-1,cutoff)){
            first--;lastKnown=Math.max(lastKnown,d.knownAtR31[first]);
        }
        int depth=target-first;
        if(depth<MIN_ROWS)return null;
        return new VisibleFrame(project(target,first,null),
                ModelSurfaceProviderR30.historyHash(d,first,target),lastKnown);
    }
    public Frame project(int target,int first,int[] masks){
        int depth=target-first;
        if(depth<MIN_ROWS||depth>HISTORY||target>=d.size()||first<0)
            throw new IllegalArgumentException("R24_ATOM_PREFIX");
        Rows window=rows;rows=null;
        if(window==null||window.end+1!=target||Math.max(window.start,target-HISTORY)!=first)window=new Rows(first);
        while(window.end<target){
            if((window.end&31)==0)CooperativeContinuationR26.poll();
            window.advance(draw(d,window.end));
        }
        if(window.size()!=depth)throw new IllegalStateException("R24_ATOM_DEPTH");
        String hash=StatsR27.sha256(d.issues[first]+"|"+d.issues[target-1]+"|"+depth);
        var replay=new GenesisAtomicWorldR920.Replay(window,hash);
        Frame f=new Frame(depth,depth+1,10);
        for(int p=0;p<10;p++){
            if((p&3)==0)CooperativeContinuationR26.poll();
            int[] k3;
            if(masks==null)k3=window.control(p);
            else{
                if(masks.length!=10||(masks[p]&~1023)!=0||Integer.bitCount(masks[p])!=3)
                    throw new IllegalArgumentException("R24_ATOM_SLATE");
                k3=new int[3];int k=0;
                for(int j=0;j<10;j++)if((masks[p]&(1<<j))!=0)k3[k++]=j+1;
            }
            var a=new V51Models.PositionAction(p+1,k3[0],k3[1],k3[2],0,.3,0,0,0,0,0,new double[0],
                    masks==null?"R27_REPLAY_ROTATING_TOP3_120":"R24_JOINT_ATOM_REFERENCE",1,"");
            var v=replay.at(a);
            f.periodRow[p]=depth;f.values[p]=v.values.clone();f.present[p]=v.present.clone();
            f.position[p]=p+1;f.k3[p]=k3;
        }
        // The network archive expects a detached label. The joint tool
        // reader requests predictors only and receives outcomes later.
        if(masks==null)for(int p=0;p<10;p++){
            f.actual[p]=d.draws[target][p];
            f.hit[p]=Arrays.binarySearch(f.k3[p],f.actual[p])>=0?1:0;
        }
        rows=window;return f;
    }
}
