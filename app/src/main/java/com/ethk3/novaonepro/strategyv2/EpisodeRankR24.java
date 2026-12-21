package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.ScoreInputR31;

/**
 * A Markov renewal model in a dynamically learned formula's coordinates.
 * Each observation is the position of the realized digit in that issue's
 * ORIGINAL ordering. Estimate where that rank moves after runs of errors
 * and as the previous winner moves through the new ordering. The operator
 * never sees a candidate's selection grade or an account entry.
 */
final class EpisodeRankR24 {
    static final String OP="episode_rank",GUARDED="episode_transfer",ABI="R24_RANK_DURATION_TRANSPORT_2";
    static boolean kind(String name){return OP.equals(name)||GUARDED.equals(name)||RankDestinationR24.OP.equals(name);}
    static final int WORK=4096,BYTES=512*1024,WAIT=128;
    private static final int K=10,LEVELS=5,H=4,MODELS=2+H*LEVELS,CELLS=136;
    private static final int[] HALF={12,96,768,6144};
    enum Cut {FULL,NO_DURATION,NO_TRANSPORT,NO_TRANSFER,FROZEN}
    static final class Audit{
        int issued,settled,expired,skipped,recovered,restarts,late,duration,transport,tied;
        double maxDuration,maxTransport,loss,formulaLoss;
    }
    private static final class Ticket{
        final int[] lo=new int[K],hi=new int[K],keys=new int[LEVELS];
        final double[] predicted=new double[K*MODELS],issued=new double[K];
        final OpportunityClockR24.Prediction offer=new OpportunityClockR24.Prediction();
        int at;
    }
    private final int target;
    private final OpportunityClockR24 gate;
    private final Cut cut;
    private final Audit audit;
    private final Ticket[] slots=new Ticket[WAIT];
    private final int[] work=new int[WAIT],clock=new int[CELLS];
    private final double[] count=new double[CELLS*H*K],seen=new double[CELLS*H];
    private final double[] mix=new double[MODELS],row=new double[K],base=new double[K],prior=new double[K];
    private final int[] ordered=new int[K];
    private int size,last=-1,winner=-1,rank=-1,miss;
    private EpisodeRankR24(int pos,Cut mode,Audit stats,boolean guarded,OpportunityClockR24.Audit log){
        gate=guarded&&mode!=Cut.NO_TRANSFER&&mode!=Cut.FROZEN?new OpportunityClockR24(log):null;
        target=pos-1;cut=mode;audit=stats;
        Arrays.setAll(slots,i->new Ticket());reset();
    }
    static boolean present(PolicyAstR27.Node node){
        if(kind(node.op))return true;
        for(var k:node.kids)if(present(k))return true;
        return false;
    }
    private void reset(){
        if(gate!=null)gate.clear();
        if(audit!=null)audit.expired+=size;
        size=miss=0;last=winner=rank=-1;
        Arrays.fill(clock,-1);Arrays.fill(seen,0);Arrays.fill(count,0);
        Arrays.fill(mix,.5/(MODELS-2));mix[0]=mix[1]=.25;
    }
    private static double fade(int h,int span){
        return StrictMath.pow(.5,span/(double)HALF[h]);
    }
    private void tick(int id,int t){
        int old=clock[id];if(t==old)return;
        clock[id]=t;if(old<0)return;
        if(old>t)throw new IllegalStateException("R24_RANK_EPISODE_ORDER");
        for(int h=0;h<H;h++){
            double w=fade(h,t-old);
            int offset=id*H+h;seen[offset]*=w;
            for(int j=0;j<K;j++)count[offset*K+j]*=w;
        }
    }
    private boolean coordinate(Ticket f){
        double mean=0,scale=0;
        for(double x:row){if(!Double.isFinite(x))return false;mean+=x/K;}
        for(int j=0;j<K;j++){
            int i=j;
            while(i>0&&row[ordered[i-1]]<row[j]){ordered[i]=ordered[i-1];i--;}
            ordered[i]=j;
            double u=row[j]-mean;scale+=u*u/K;
        }
        if(!(scale>1e-24)||!Double.isFinite(scale))return false;
        int begin=0;
        while(begin<K){
            int end=begin;
            while(end+1<K&&row[ordered[begin]]==row[ordered[end+1]])end++;
            for(int i=begin;i<=end;i++){
                int digit=ordered[i];f.lo[digit]=begin;f.hi[digit]=end;
                base[digit]=(row[digit]-mean)/StrictMath.sqrt(scale);
            }
            begin=end+1;
        }
        ReplayEvaluatorR27.softmax(base,.25,null,prior);
        return true;
    }
    private void predict(ReplayDatasetR27 d,Ticket f,int t,double[] output){
        f.at=t;
        Arrays.fill(f.keys,-1);f.keys[0]=0;
        // Never treat a late label as if it were the last scheduled issue.
        if(last==t-1&&last>=0&&rank>=0){
            int duration=Math.min(4,miss),now=f.lo[winner]+f.hi[winner];
            if(cut!=Cut.NO_DURATION){
                f.keys[1]=1+duration;
                if(audit!=null)audit.duration++;
            }
            f.keys[2]=6+rank;
            if(cut!=Cut.NO_TRANSPORT){
                f.keys[3]=16+rank*K+now/2;
                if(cut!=Cut.NO_DURATION)
                    f.keys[4]=116+4*duration+(now<2?0:now<6?1:now<12?2:3);
                if(audit!=null)audit.transport++;
            }
        }
        Arrays.fill(f.predicted,0,K,.1);
        System.arraycopy(prior,0,f.predicted,K,K);
        for(int level=0;level<LEVELS;level++){
            int id=f.keys[level];
            if(id>=0)tick(id,t);
            for(int h=0;h<H;h++){
                int block=id*H+h,expert=2+level*H+h;
                double support=id<0?0:seen[block];
                for(int j=0;j<K;j++){
                    // Fractional counts keep tied ranks exchangeable. No
                    // learning of a numeric digit ordering from tie breaks.
                    double hits=0;
                    if(id>=0)for(int i=f.lo[j];i<=f.hi[j];i++)hits+=count[block*K+i];
                    double mean=hits/(1+f.hi[j]-f.lo[j]);
                    f.predicted[expert*K+j]=(mean+2)/(support+20);
                }
            }
        }
        for(int j=0;j<K;j++){
            double p=0;
            for(int k=0;k<MODELS;k++)p+=mix[k]*f.predicted[k*K+j];
            output[t*K+j]=f.issued[j]=p;
        }
        if(gate!=null){
            // The baseline is the unmodified rank of this column,
            // before the retired program's fitted temperature and digit
            // bias. The actual frozen parent remains a separate control.
            int situation=d.causal.consecutive(t,12)?0:d.causal.consecutive(t,1)?1:2;
            gate.decide(f.offer,d,t,situation,prior,output);
            System.arraycopy(output,t*K,f.issued,0,K);
        }
        if(cut!=Cut.FROZEN)work[size++]=t;
        if(audit!=null){
            audit.issued++;
            double duration=0,transport=0;
            for(int h=0;h<H;h++){
                duration+=mix[2+H+h]+mix[2+4*H+h];
                transport+=mix[2+3*H+h]+mix[2+4*H+h];
            }
            audit.maxDuration=Math.max(audit.maxDuration,duration);
            audit.maxTransport=Math.max(audit.maxTransport,transport);
        }
    }
    private void learn(Ticket f,int label,int t){
        int lag=t-1-f.at;
        if(gate!=null)gate.settle(f.offer,label,f.at,t);
        int low=f.lo[label],high=f.hi[label];
        if(audit!=null){
            audit.settled++;if(lag>0)audit.late++;
            if(low!=high)audit.tied++;
            audit.loss-=StrictMath.log(f.issued[label]);audit.formulaLoss-=StrictMath.log(f.predicted[K+label]);
        }
        double norm=0,w=fade(1,lag);
        for(int k=0;k<MODELS;k++){
            double likelihood=f.predicted[k*K+label];
            mix[k]*=1+w*(K*likelihood-1);norm+=mix[k];
        }
        for(int k=0;k<MODELS;k++)mix[k]=.99*mix[k]/norm+.01/MODELS;
        for(int id:f.keys){
            if(id<0)continue;
            tick(id,t);
            for(int h=0;h<H;h++){
                int block=id*H+h;double value=fade(h,lag);seen[block]+=value;
                for(int j=low;j<=high;j++)count[block*K+j]+=value/(high-low+1);
            }
        }
        if(f.at<=last)return;
        if(f.at!=last+1||rank<0)miss=0;
        if(low>=3)miss++;
        else{
            if(miss>=2&&high<3&&audit!=null)audit.recovered++;
            miss=0;
        }
        // A tie straddling the rank cut has no observed hit/miss state.
        rank=low<3&&high>=3?-1:(low+high)/2;
        last=f.at;winner=label;
    }
    private void mature(ReplayDatasetR27 d,int[][] labels,int t,long before){
        int keep=0;
        for(int i=0;i<size;i++){
            int old=work[i];
            Ticket f=slots[old%WAIT];
            if(f.at!=old||old>=t||t-old>WAIT)throw new IllegalStateException("R24_RANK_EPISODE_QUEUE");
            if(d.legacyIdentityR31||d.recordedDrawKnownByR341(old,before)){
                int label=labels[old][target]-1;
                if(label<0||label>=K)throw new IllegalArgumentException("R24_RANK_EPISODE_LABEL");
                learn(f,label,t);
                LearningStepsR24.observed(t);
            }else if(t-old<WAIT)work[keep++]=old;
            else if(audit!=null)audit.expired++;
        }
        size=keep;
    }
    static void fill(ReplayDatasetR27 d,int position,ScoreInputR31 x,int[][] labels,int end,double[] out,
                     Cut cut,Audit audit){
        fill(d,position,x,labels,end,out,cut,audit,false,null);
    }
    static void fill(ReplayDatasetR27 d,int position,ScoreInputR31 x,int[][] labels,int end,double[] out,
                     Cut cut,Audit audit,boolean guarded,OpportunityClockR24.Audit log){
        if(position<1||position>K||end<0||end>d.size()||labels.length<end||out.length<end*K||cut==null)
            throw new IllegalArgumentException("R24_RANK_EPISODE_DOMAIN");
        Arrays.fill(out,Double.NaN);
        var m=new EpisodeRankR24(position,cut,audit,guarded,log);
        long last=-1;
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            long cutoff=d.causal.before(t);
            if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(cutoff<=last||last<=0))){
                m.reset();if(audit!=null)audit.restarts++;
            }
            last=cutoff;
            if(!d.legacyIdentityR31&&cutoff<=0){if(audit!=null)audit.skipped++;continue;}
            m.mature(d,labels,t,cutoff);
            x.copyRow(t,m.row);Ticket f=m.slots[t%WAIT];
            if(!m.coordinate(f)){if(audit!=null)audit.skipped++;continue;}
            m.predict(d,f,t,out);
        }
    }
    static void evaluate(FeatureCacheR27 f,int tp,ScoreInputR31 x,int[][] labels,int end,
                         double[] out,boolean critical,boolean frozen,boolean guarded){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=f.memoryBudgetR31().tryAcquire(guarded?GUARDED:OP,kind,
                BYTES+(guarded?OpportunityClockR24.BYTES:0),()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(MemoryBudgetR31.Lease lease=state.lease){
            fill(f.data,tp,x,labels,end,out,frozen?Cut.FROZEN:Cut.FULL,null,guarded,null);
        }
    }
}
