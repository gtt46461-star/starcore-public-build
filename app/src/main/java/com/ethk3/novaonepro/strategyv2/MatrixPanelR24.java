package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;

/**
 * Formation data are never a betting or independent-future record.
 * The first block selects scales and fits partial regressions. The
 * second ranks transfers. Only the selected structure may see the third
 * block, and there every ingredient has to be known at its actual issue.
 * A later chronological tail and all of SELECT are outside this object.
 */
final class MatrixPanelR24 {
    final ReplayDatasetR27 d;
    final int[] cut,ready,timely,starts;
    final LagWordR24.Coordinates path;
    final NavigableSet<Integer> spans=new TreeSet<>();
    final List<Object> changes=new ArrayList<>();
    final int low,stop;
    MatrixPanelR24(ReplayDatasetR27 data,int from,int end){
        require(from>=0&&end>from+100&&end<data.size()&&end<=10000&&ReplayEvaluatorR27.allowedRowsR24(end)==end);
        d=data;low=from;stop=end;
        cut=new int[]{from,from+3*(end-from)/5,from+4*(end-from)/5,end};
        ready=new int[end];timely=new int[end];starts=new int[end];
        path=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(data,end,true);
        BitSet absent=new BitSet(end);absent.set(0,end);
        var clock=new LagCalendarR24(data,data.draws,end,1,LagWordR24.edge(0,1),false,true);
        var reader=new LagCalendarR24.Listener(){
            @Override public void settle(int i,int t){}
            @Override public void release(int i,int t,boolean label){absent.clear(i);}
            @Override public void boundary(int t){}
        };
        for(int t=0;t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            clock.advance(t,reader);
            starts[t]=Math.max(from,clock.path.start);
            timely[t]=Math.max(0,t-Math.max(starts[t],absent.previousSetBit(t-1)+1));
        }
        for(int block=0;block<3;block++){
            int top=cut[block+1],last=from;
            long by=d.causal.before(top);
            for(int i=from;i<top;i++){
                boolean ok=LagPairsR24.canUse(d,top,i,by);
                if(ok&&!path.disclosed[i])path.release(i);
                last=Math.max(last,starts[i]);
                if(i>=cut[block]&&ok&&d.causal.label(i)){
                    ready[i]=i-last;
                    if(block==2)ready[i]=Math.min(ready[i],timely[i]);
                }
                if(!ok)last=i+1;
            }
        }
        scales();
    }
    int response(int t,int p){return path.inverse[(t-1)*K+d.draws[t][p]-1];}
    boolean offer(int t,MatrixExpressionR24 x){
        if(ready[t]<=x.span)return false;
        return x.complete(path,t-1,-1);
    }
    // With K exchangeable destinations use the integrated multinomial
    // sequential code with mass 1/2 per destination. Compare one table
    // to two independent tables before and after the proposed change.
    // Average across positions, so an issue cannot appear as ten draws.
    static final class Code {
        final int[] counts=new int[N];
        int size;
        double bits;
        void move(MatrixPanelR24 panel,int t,int delta){
            if(delta<0)size--;
            double s=0.;
            for(int i=0;i<K;i++){
                int idx=i*K+panel.response(t,i);
                if(delta<0)require(--counts[idx]>=0);
                s+=StrictMath.log(counts[idx]+.5);
                if(delta>0)counts[idx]++;
            }
            bits+=delta*(s/K-StrictMath.log(size+.5*K));
            if(delta>0)size++;
        }
    }
    private void scales(){
        int high=cut[1],run=0;
        for(int t=low;t<high;t++)run=Math.max(run,ready[t]);
        int limit=Math.min(run,(high-low)-Math.max(48,(high-low)/8));
        // Decimal landmarks plus data-dependent change lengths. No use
        // of any following row to choose the preceding block boundary.
        for(int q=10;q<=limit;q*=10)spans.add(q);
        for(int q=4;q<=limit;q*=2)spans.add(q);
        if(limit>=10)spans.add(limit);
        Code prefix=new Code(),suffix=new Code();
        for(int t=low;t<high;t++)if(ready[t]>0)prefix.move(this,t,1);
        double constant=prefix.bits;int best=0;
        double gain=Double.NEGATIVE_INFINITY;
        for(int i=high-1;i>=low;i--){
            if((i&127)==0)CooperativeContinuationR26.poll();
            if(ready[i]<1)continue;
            prefix.move(this,i,-1);suffix.move(this,i,1);
            int width=high-i+1;
            if(prefix.size<16||suffix.size<4||width>limit)continue;
            double net=prefix.bits+suffix.bits-constant-StrictMath.log(limit);
            if(net>gain){gain=net;best=width;}
        }
        if(best>0){
            changes.add(Arrays.asList(best,gain,gain>0.));
            if(gain>0.){
                spans.add(best);
                if(best>=8)spans.add(best/2);
                if(2*best<=limit)spans.add(2*best);
            }
        }
    }
    Map<String,Object> account(){
        var r=new LinkedHashMap<String,Object>();
        r.put("cuts",cut);r.put("widths",new ArrayList<>(spans));r.put("changes",changes);
        var info=new ArrayList<Object>();
        for(int w:spans){
            int[] seen=new int[3],atIssue=new int[3];
            for(int b=0;b<3;b++)for(int t=cut[b];t<cut[b+1];t++)if(ready[t]>=w){
                seen[b]++;if(timely[t]>=w)atIssue[b]++;
            }
            info.add(Arrays.asList(w,seen,atIssue));
        }
        r.put("support",info);return r;
    }
}
