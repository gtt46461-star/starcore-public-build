package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;
import static com.ethk3.novaonepro.strategyv2.LagFactorsR24.*;
import static com.ethk3.novaonepro.strategyv2.LagCalendarR24.FEATURES;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/** Issued prediction and both derivative tapes survive a delay of up to
 * 1024 physical issues. Label arrival settles the OLD predictions. Shared
 * state has a long memory; local state is learned separately according
 * to whether an observation is one, a few, tens or many steps ahead.
 * A retired local learner cannot be trained by its predecessor's tickets.
 * All four contexts share one externally visible forecast, or abstain.
 */
final class LagPolicyR24 implements LagCalendarR24.Listener {
    static final int HORIZONS=4,WAIT=1024,ROW=FEATURES*K,PAIR=2*SNAPSHOT;
    static final long BYTES=3L<<20;
    static final int WORK=81920;
    enum Cut { FULL,SINGLE,PAIR_ONLY,OPPOSITE,RECENT,REMOTE,NO_FACTOR,NO_PAIR_LOSS,NO_SET,
        NO_LOCAL,NO_SHARED,NO_SWITCH,NO_RESET,IMMEDIATE,ON_TIME,FROZEN }
    static int mask(Cut c){
        int m=0;
        for(int j=0;j<FEATURES;j++)if(c==Cut.SINGLE&&j%5>=3||c==Cut.PAIR_ONLY&&j%5<3
                ||c==Cut.RECENT&&j>=5||c==Cut.REMOTE&&j<5)m|=1<<j;
        return m;
    }
    static int group(int horizon){
        require(horizon>0);return horizon==1?0:horizon<=4?1:horizon<=16?2:3;
    }
    static final class Audit {
        int rows,noAnchor,noSupport,tickets,cold,issued,distinct,late,closed,trained,skipped,expired,open;
        int local,stale,retired,returned,cleared,voided,moved,selected,interactions,informative,maxLag;
        long donors;
        final int[] queries=new int[HORIZONS],settlements=new int[HORIZONS],choices=new int[HORIZONS];
        final long[] samples=new long[3],full=new long[3];
        double localGain;
        void finish(){
            require(rows==noAnchor+noSupport+tickets&&tickets==cold+issued
                    &&tickets==closed+open+expired+voided&&closed==trained+skipped
                    &&late<=closed&&trained==local+stale
                    &&distinct<=tickets&&returned<=issued&&selected<=issued&&moved<=issued
                    &&informative<=tickets&&interactions<=tickets&&Double.isFinite(localGain));
            int n=0,k=0,m=0;
            for(int i=0;i<HORIZONS;i++){
                require(queries[i]>=choices[i]&&queries[i]>=settlements[i]);
                n+=queries[i];k+=settlements[i];m+=choices[i];
            }
            require(n==tickets&&k==closed&&m==selected&&donors==samples[0]+samples[1]+samples[2]);
        }
    }
    static final class Branch {
        final LagFactorsR24 learner=new LagFactorsR24();
        int epoch,previous=-1;
        double gain,peak;
        void clear(){
            learner.clear();gain=peak=0.;epoch++;
        }
        boolean prefer(Cut c){
            if(c==Cut.NO_LOCAL||c==Cut.NO_SWITCH)return false;
            if(c==Cut.NO_SHARED)return true;
            return gain>StrictMath.log(2.+epoch);
        }
        boolean accept(double delta,Cut c){
            gain+=delta;peak=Math.max(peak,gain);
            if(c==Cut.NO_RESET||peak-gain<=StrictMath.log(K*(1.+epoch)*(2.+epoch)))return false;
            clear();return true;
        }
    }
    final LagFactorsR24 persistent=new LagFactorsR24();
    final Branch[] branches=new Branch[HORIZONS];
    final LagCalendarR24 clock;
    final Audit a;
    final Cut cut;
    final int suppress;
    final int width;
    final int[] id,epoch,spread,edge;
    final double[] stored;
    final float[] design;
    int prev=-1;
    LagPolicyR24(Node n,int tp,ReplayDatasetR27 d,int[][] labels,int end,Cut c,Audit report){
        require(c!=null&&end<=10000);
        a=report==null?new Audit():report;cut=c;suppress=mask(c);
        clock=new LagCalendarR24(d,labels,end,tp,word(n),ALTERNATING.equals(n.op));
        width=Math.min(WAIT,end);
        id=new int[width];epoch=new int[width];spread=new int[width];edge=new int[width];
        stored=new double[width*PAIR];design=new float[width*ROW];
        Arrays.setAll(branches,i->new Branch());Arrays.fill(id,-1);
    }
    @Override public void boundary(int t){
        a.cleared++;prev=-1;
        for(int i=0;i<width;i++)if(id[i]!=-1){id[i]=-1;a.voided++;}
        persistent.clear();
        for(var b:branches){b.clear();b.previous=-1;b.epoch=0;}
    }
    @Override public void settle(int index,int t){
        int row=index%width;
        if(id[row]!=index)return;
        id[row]=-1;int gap=t-index;
        require(gap>0&&gap<=WAIT);
        if(gap>1)a.late++;
        int k=spread[row];var b=branches[k];
        a.closed++;a.settlements[k]++;
        int at=PAIR*row,other=at+SNAPSHOT;
        int truth=clock.labels[index][clock.position]-1;
        require(truth>=0&&truth<K);
        double delta=StrictMath.log(stored[other+truth])-StrictMath.log(stored[at+truth]);
        a.localGain+=delta;
        if(cut==Cut.ON_TIME&&gap>1||cut==Cut.FROZEN){a.skipped++;return;}
        persistent.accept(design,ROW*row,stored,at,0,truth,cut==Cut.NO_FACTOR,cut!=Cut.NO_SET);
        if(b.epoch==epoch[row]){
            int pair=cut==Cut.NO_PAIR_LOSS?0:edge[row];
            b.learner.accept(design,ROW*row,stored,other,pair,truth,cut==Cut.NO_FACTOR,cut!=Cut.NO_SET);
            a.local++;
            if(b.accept(delta,cut))a.retired++;
        }else a.stale++;
        a.trained++;
        LearningStepsR24.observed(t);
    }
    void step(int t,double[] out){step(t,out,null);}
    private void step(int t,double[] out,LagDesignR24 shared){
        a.rows++;
        clock.advance(t,this);
        int row=t%width;
        if(id[row]!=-1){require(t-id[row]==WAIT);id[row]=-1;a.expired++;}
        boolean projected=shared!=null?shared.project(t,clock):
                clock.anchor>=0&&clock.build(cut==Cut.OPPOSITE,cut==Cut.IMMEDIATE);
        if(clock.anchor<0){a.noAnchor++;return;}
        if(!projected){a.noSupport++;return;}
        int h=clock.horizon,i=group(h);var b=branches[i];
        if(prev!=clock.anchor)a.distinct++;
        prev=clock.anchor;
        a.maxLag=Math.max(h,a.maxLag);
        a.queries[i]++;a.donors+=clock.samples;a.tickets++;
        int combined=0;
        for(int k=0;k<clock.design.length;k++){
            a.samples[k]+=clock.design[k].samples;
            if(clock.ranks[k]==31)a.full[k]++;
            combined|=clock.ranks[k];
        }
        if((combined&24)!=0)a.interactions++;
        if((combined&6)!=0)a.informative++;
        int start=ROW*row,slot=PAIR*row;
        if(shared==null)clock.freeze(design,start,suppress);
        else shared.freeze(t,design,start,suppress);
        id[row]=t;epoch[row]=b.epoch;spread[row]=i;
        persistent.issue(design,start,stored,slot,cut==Cut.NO_FACTOR);
        edge[row]=b.learner.issue(design,start,stored,slot+SNAPSHOT,cut==Cut.NO_FACTOR);
        boolean local=b.prefer(cut);
        if(local)slot+=SNAPSHOT;
        double low=1.,high=0.;
        for(int k=0;k<K;k++){
            double v=stored[slot+k];low=Math.min(low,v);high=Math.max(high,v);
        }
        if(high-low<=1.e-12){a.cold++;return;}
        if(local){a.selected++;a.choices[i]++;}
        int who=local?1:0;
        if(b.previous!=-1&&b.previous!=who)a.moved++;
        b.previous=who;
        if(h>1)a.returned++;
        a.issued++;
        System.arraycopy(stored,slot,out,t*K,K);
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,Cut cut,Audit audit){
        fill(n,d,tp,labels,end,out,cut,audit,null);
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,Cut cut,
                     Audit audit,LagDesignR24 shared){
        require(end>=0&&end<=d.size()&&end*K<=out.length&&ReplayEvaluatorR27.allowedRowsR24(end)==end);
        Arrays.fill(out,Double.NaN);
        if(shared!=null)shared.begin(n,d,tp,labels,end,cut);
        var reader=new LagPolicyR24(n,tp,d,labels,end,cut,audit);
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            reader.step(t,out,shared);
        }
        for(int v:reader.id)if(v>=0)reader.a.open++;
        reader.a.finish();
        if(shared!=null)shared.finish();
    }
    static void evaluate(Node n,FeatureCacheR27 f,int tp,int[][] labels,int end,double[] out,
                         boolean critical,boolean freeze){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=f.memoryBudgetR31().tryAcquire(n.op,kind,BYTES,()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(var lease=state.lease){fill(n,f.data,tp,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,null);}
    }
}
