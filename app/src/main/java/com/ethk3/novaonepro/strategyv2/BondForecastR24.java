package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BondNetworkR24.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * Two distinct mathematical mechanisms: interaction after removing
 * endpoint effects, and directed circulation after removing gradients.
 * A missing source cannot become an implicit near neighbour. Each true
 * forecast age has its own models, evidence and feedback weights.
 */
final class BondForecastR24 {
    static final int BYTES=1856*1024,WORK=32768,WAIT=128;
    private static final int MODELS=6,E=MODELS+1;
    static boolean present(Node n){
        if(kind(n.op))return true;
        for(var k:n.kids)if(present(k))return true;
        return false;
    }
    static String invalid(Node n){
        if(!kind(n.op)||n.kids.length!=1)return "TYPE:BOND_ARGUMENT";
        var w=n.kids[0];
        if(!PermutationWordR24.PATH.equals(w.op)||w.kids.length!=0||w.ints.length!=2||
                !PermutationWordR24.valid(w.op,w.ints[0],w.ints[1]))return "TYPE:BOND_PATH";
        return null;
    }
    static final class Audit {
        int offered,issued,learned,settled,delayed,expired,missing,resets;
        int[] lags=new int[MAX_AGE],leaders=new int[E];
        Map<String,Object> example;
        Map<String,Object> report(){
            var m=new LinkedHashMap<String,Object>();m.put("offered",offered);m.put("issued",issued);
            m.put("updateRows",learned);m.put("settled",settled);m.put("delayed",delayed);m.put("expired",expired);
            m.put("wait",missing);m.put("gaps",resets);m.put("lags",lags);m.put("leading",leaders);
            m.put("observation",example);m.put("formal",false);return m;
        }
    }
    private static final class Ticket {
        final Context raw=new Context();
        final Tape[] tapes=new Tape[MODELS];
        int time,source,lag;
        boolean issued;
        Ticket(){Arrays.setAll(tapes,i->new Tape());}
    }
    private static boolean active(Cut cut,int i){
        if(i==MODELS)return true;
        if(cut==Cut.NO_PAIR)return i<2;
        if(cut==Cut.NO_CONTEXT)return i<4;
        if(cut==Cut.LONG_ONLY)return i%2==1;
        if(cut==Cut.SHORT_ONLY)return i%2==0;
        return true;
    }
    private static final class Lane {
        final Network[] experts=new Network[MODELS];
        final double[] weight=new double[E],score=new double[K];
        final int count;
        Lane(boolean odd,Cut cut){
            int n=1;
            for(int i=0;i<MODELS;i++)if(active(cut,i)){
                experts[i]=new Network(i/2,i%2,odd);n++;
            }
            count=n;
            for(int i=0;i<E;i++)if(active(cut,i))weight[i]=1./n;
        }
        void predict(Ticket ticket,Cut cut,Audit stats){
            int leader=MODELS;
            Arrays.fill(score,weight[MODELS]/K);
            for(int i=0;i<MODELS;i++){
                if(experts[i]==null)continue;
                if(weight[i]>weight[leader])leader=i;
                var f=ticket.tapes[i];
                experts[i].predict(ticket.raw,f,cut,ticket.time);
                for(int s=0;s<K;s++)score[s]+=weight[i]*f.p[s];
            }
            double lo=1,hi=0;
            for(double v:score){
                if(!(v>0&&v<1))throw new IllegalStateException("R24_BOND_SCORE");
                lo=Math.min(lo,v);hi=Math.max(hi,v);
            }
            ticket.issued=cut==Cut.FROZEN||hi-lo>=1.e-12;
            if(stats!=null&&ticket.issued){
                stats.issued++;stats.leaders[leader]++;stats.lags[ticket.lag]++;
            }
        }
        void learn(Ticket ticket,int y,int now,Cut cut){
            if(ticket.issued&&cut!=Cut.NO_FEEDBACK){
                double sum=weight[MODELS],trust=decay(0,now-ticket.time-1);
                for(int i=0;i<MODELS;i++)if(experts[i]!=null){
                    weight[i]*=1+trust*(K*ticket.tapes[i].p[y]-1);
                    sum+=weight[i];
                }
                for(int i=0;i<E;i++)if(active(cut,i))
                    weight[i]=.99*weight[i]/sum+.01/count;
            }
            for(int i=0;i<MODELS;i++)if(experts[i]!=null)
                experts[i].learn(ticket.raw,ticket.tapes[i],y,ticket.time,now,cut);
        }
    }
    private final ReplayDatasetR27 d;
    private final int tp,anchor,word;
    private final boolean odd;
    private final Audit stats;
    private final int[][] labels;
    private final Cut cut;
    private final Ticket[] tickets=new Ticket[WAIT];
    private final int[] queue=new int[WAIT];
    private int size,first;
    private final Lane[] lanes=new Lane[MAX_AGE];
    private final DrawAlgebraR24.Frame frame=new DrawAlgebraR24.Frame();
    private final double[] x=new double[END];

    private BondForecastR24(Node n,ReplayDatasetR27 d,int tp,int[][] labels,Cut cut,Audit stats){
        this.d=d;this.tp=tp-1;this.labels=labels;this.cut=cut;this.stats=stats;
        anchor=n.kids[0].ints[0]-1;word=n.kids[0].ints[1];odd=ODD.equals(n.op);
    }
    private void settle(int t,long before){
        int keep=0;
        for(int j=0;j<size;j++){
            int r=queue[j];var q=tickets[r%WAIT];
            if(t<=r||r<=first||q.time!=r||t-r>WAIT)throw new IllegalStateException("R24_BOND_RECEIPT");
            if(!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(r,before)){
                if(t-r<WAIT&&cut!=Cut.NO_DELAY)queue[keep++]=r;
                else if(stats!=null)stats.expired++;
                continue;
            }
            // Counterfactual labels must never alter the historical
            // motion matrices. They are outcomes only, in source order.
            int label=labels[r][tp],s=0;
            while(s<K&&d.draws[q.source][s]!=label)s++;
            if(s==K)throw new IllegalArgumentException("R24_BOND_LABEL");
            lanes[q.lag].learn(q,s,t,cut);LearningStepsR24.observed(t);
            if(stats!=null){
                stats.learned++;
                if(t>r+1)stats.delayed++;
                if(q.issued)stats.settled++;
            }
        }
        size=keep;
    }
    private void run(int end,double[] out){
        Arrays.fill(out,Double.NaN);
        long prior=0;
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            long at=d.causal.before(t);
            if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(prior<=0||at<=prior))){
                if(stats!=null){stats.resets++;stats.expired+=size;}
                first=t;size=0;Arrays.fill(lanes,null);
            }
            prior=at;
            if(!d.legacyIdentityR31&&at<=0)continue;
            settle(t,at);
            if(!frame.coordinates(d,t,x)||frame.source-3<first||cut==Cut.NO_DELAY&&frame.source<t-1){
                if(stats!=null)stats.missing++;
                continue;
            }
            int i=t%WAIT;
            if(tickets[i]==null)tickets[i]=new Ticket();
            var q=tickets[i];q.time=t;q.source=frame.source;q.lag=t-1-frame.source;
            q.raw.set(frame,x,anchor,word);
            if(lanes[q.lag]==null)lanes[q.lag]=new Lane(odd,cut);
            var lane=lanes[q.lag];
            lane.predict(q,cut,stats);
            if(stats!=null){
                stats.offered++;
                if(stats.example==null&&q.issued){
                    var report=frame.explain(d);stats.example=report;
                    report.put("word",word);report.put("anchorSlot",anchor);
                    report.put("slotPath",q.raw.path.clone());report.put("field",odd?ODD:EVEN);
                    report.put("shape",q.raw.shape.clone());report.put("slotForecast",lane.score.clone());
                }
            }
            if(q.issued)for(int s=0;s<K;s++)out[t*K+d.draws[q.source][s]-1]=lane.score[s];
            if(cut!=Cut.FROZEN)queue[size++]=t;
        }
    }
    static void fill(Node n,ReplayDatasetR27 d,int target,int[][] labels,int end,double[] out,Cut cut,Audit stats){
        if(end<0||end>d.size()||end>10000||out.length<end*K||target<1||target>K||cut==null||invalid(n)!=null)
            throw new IllegalArgumentException("R24_BOND_SCOPE");
        new BondForecastR24(n,d,target,labels,cut,stats).run(end,out);
    }
    static void evaluate(Node n,FeatureCacheR27 f,int tp,int[][] labels,int end,double[] out,
                         boolean critical,boolean freeze){
        var priority=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var req=f.memoryBudgetR31().tryAcquire(n.op,priority,BYTES,()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        try(MemoryBudgetR31.Lease lease=req.lease){
            fill(n,f.data,tp,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,null);
        }
    }
}
