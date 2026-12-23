package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * Independent causal readout for an induced pair of motion words.
 * The lifetime fit and dyadic restart fits learn the same issued
 * assignment. They compete by paired prequential log score. At most
 * one fit supplies a distribution. No ticket can choose after reveal.
 */
final class RemapPolicyR24 {
    static final int WAIT=128,LEVELS=10,MAX=1+LEVELS,BYTES=3200*1024;
    static final long OUTER_WORK=311296,INNER_WORK=114688;
    enum Cut {FULL,FROZEN,LIFETIME,NO_LEFT,NO_RIGHT,OTHER,ONLY_ORIGIN,
        UNCENTERED,ON_TIME,NO_TARGET,ONLY_TARGET,NO_REVOKE,IDENTITY,NO_LONG,NO_SHORT,NO_COUPLING,NO_BALANCE,NO_DETAIL,GLOBAL,STICKY,
        NO_RANK,NO_PAIR,NO_SHAPE,NO_CAL_RANK,NO_WORD_A,NO_WORD_B}
    static long work(String op){return OUTER.equals(op)?OUTER_WORK:INNER_WORK;}
    static final class Audit {
        int inputs,ready,issued,flat,ties,unavailable,settled,delayed,expired,dropped,outstanding;
        int noAnchor,insufficient,unreleased;
        int reportFrom;
        final int[] onSelect=new int[7];
        void beginSelect(int t){
            if(t==reportFrom){
                int[] raw={inputs,noAnchor,insufficient,unreleased,flat,ties,issued};
                for(int j=0;j<raw.length;j++)onSelect[j]=-raw[j];
            }
        }
        void finishSelect(){
            int[] raw={inputs,noAnchor,insufficient,unreleased,flat,ties,issued};
            for(int j=0;j<raw.length;j++)onSelect[j]+=raw[j];
            if(reportFrom<0||reportFrom>inputs||onSelect[0]!=inputs-reportFrom
                    ||onSelect[0]!=onSelect[1]+onSelect[2]+onSelect[3]+onSelect[4]+onSelect[5]+onSelect[6])
                throw new IllegalStateException("R24_REMAP_COVERAGE");
        }
        int resets,fitSteps,rebuilds,edits,openings,expiredEpochs,retired,changes,eligible,relayed;
        int altered,wins,losses,scored,paired;
        int detailSteps,calibrationSteps,calibrationResets,discarded,rankChanges,rankWins,rankLosses;
        int applied,conserved,unproven,pairSteps,expiredPairs,stale,reshaped;
        final int[][] offers=new int[RemapExchangeR24.N][6];
        double massCredit;
        double totalCorrection,targetCorrection;
        long distributions;
        double targetGain,allGain;
        final int[] active=new int[MAX],chosen=new int[MAX],paid=new int[MAX];
        final int[] exposure=new int[MAX];
        void verify(){
            if(inputs!=ready+unavailable||unavailable!=noAnchor+insufficient+unreleased||ready!=issued+flat+ties
                    ||ready!=settled+expired+dropped+outstanding||delayed>settled||altered>paired
                    ||wins+losses>altered||paired>scored||scored>settled
                    ||relayed>issued||calibrationSteps>fitSteps||rankChanges>scored
                    ||rankWins+rankLosses>rankChanges||detailSteps>ready||applied+conserved+unproven>ready
                    ||!Double.isFinite(targetGain+allGain+totalCorrection+targetCorrection))
                throw new IllegalStateException("R24_REMAP_TICKETS");
        }
    }
    private static final double PRICE=StrictMath.log(2.*LEVELS);
    private static final class Branch {
        final RemapTensorR24 tensor;
        int version;
        double paired,target,peak;
        boolean alive;
        Branch(boolean outer,Cut mode){
            tensor=new RemapTensorR24(outer,mode!=Cut.NO_LEFT,mode!=Cut.NO_RIGHT,mode!=Cut.UNCENTERED,mode!=Cut.NO_COUPLING);
        }
        void begin(){
            version++;alive=true;paired=target=peak=0.;tensor.clear();
        }
        double score(Cut mode){
            return mode==Cut.ONLY_TARGET?target:paired;
        }
        double value(Cut mode){
            if(!alive||mode!=Cut.NO_TARGET&&target<=0.)return 0.;
            return score(mode)-PRICE;
        }
    }
    private static final class Ticket {
        final Frame inputs;
        final int[] versions;
        final double[] probabilities;
        Ticket(Ticket issued){
            inputs=issued==null?new Frame():issued.inputs;
            versions=issued==null?new int[MAX]:issued.versions;
            probabilities=issued==null?new double[CELLS*MAX]:issued.probabilities;
        }
        final RemapExchangeR24.Receipt alternatives=new RemapExchangeR24.Receipt();
        final RemapBalanceR24.Receipt receipt=new RemapBalanceR24.Receipt();
        int row,selection,mask,baseline,read,uncorrected;
        boolean emitted;
    }
    private final RemapBalanceR24 balance;
    private final RemapExchangeR24 exchange;
    // These interventions change only the readout. They never alter the
    // input words, revealed rows, lifetime fit, branch openings or revocation
    // statistic. ONLY_TARGET, in contrast, changes the latter and must refit.
    static final java.util.Set<Cut> READOUTS=java.util.Collections.unmodifiableSet(
            java.util.EnumSet.of(Cut.ONLY_ORIGIN,Cut.NO_BALANCE,Cut.NO_DETAIL,Cut.GLOBAL,
                    Cut.NO_PAIR,Cut.NO_CAL_RANK,Cut.NO_RANK,Cut.NO_SHAPE,Cut.NO_TARGET,Cut.STICKY));
    private static final RemapPolicyR24[] NONE=new RemapPolicyR24[0];
    private RemapPolicyR24[] readers=NONE;
    private final boolean readOnly;
    private final double[] output;
    private final Branch[] models;
    private final Scratch scratch=new Scratch();
    private final Ticket[] pending=new Ticket[WAIT];
    private final int[] open=new int[WAIT],answer=new int[K],order=new int[K];
    private final double[] raw=new double[K],other=new double[K];
    private final boolean outer;
    private final Cut mode;
    private final int slot,first,last;
    private final Audit audit;
    private int count,trained,previous;
    RemapPolicyR24(Node n,int tp,Cut mode,Audit audit){
        this(n,tp,mode,audit,null,null);
    }
    private RemapPolicyR24(Node n,int tp,Cut mode,Audit audit,RemapPolicyR24 issuer,double[] output){
        readOnly=issuer!=null;
        this.output=output;
        if(readOnly)check(issuer.mode==Cut.FULL&&READOUTS.contains(mode)&&output!=null);
        check(valid(n)&&tp>=1&&tp<=K&&mode!=null);
        slot=tp-1;first=n.ints[0];last=n.ints[1];
        this.mode=mode;this.audit=audit!=null?audit:new Audit();
        outer=OUTER.equals(n.op)^(mode==Cut.OTHER);
        balance=mode==Cut.NO_BALANCE||mode==Cut.LIFETIME||mode==Cut.ONLY_ORIGIN
                ||mode==Cut.FROZEN?null:new RemapBalanceR24(slot,mode);
        exchange=balance==null?null:new RemapExchangeR24(slot,mode);
        models=readOnly?issuer.models:new Branch[MAX];
        if(!readOnly)for(int j=0;j<MAX;j++)models[j]=new Branch(outer,mode);
        for(int k=0;k<WAIT;k++)pending[k]=new Ticket(readOnly?issuer.pending[k]:null);
        clear(false);
    }
    private void clear(boolean reset){
        if(reset)audit.resets++;
        audit.dropped+=count;count=trained=previous=0;
        if(balance!=null){balance.clear();exchange.clear();}
        if(readOnly)return;
        models[0].begin();
        for(int j=1;j<MAX;j++)models[j].alive=false;
        for(var view:readers)view.clear(reset);
    }
    private void open(){
        if(mode==Cut.LIFETIME||trained==0||trained%K!=0)return;
        // At 10, 30, 50, ... settlements open the shortest scale.
        // At 20, 60, ... the next one. The longest date grows with
        // actual training depth. Delays change the wall clock, never
        // the number of observations charged.
        int j=1+Integer.numberOfTrailingZeros(trained/K);
        if(j>=MAX||mode==Cut.NO_SHORT&&j<=LEVELS/2||mode==Cut.NO_LONG&&j>LEVELS/2)return;
        models[j].begin();audit.openings++;
    }
    private void fit(Branch b){
        int before=b.tensor.rebuilds,old=b.tensor.edits;
        if(b.tensor.n>0)b.tensor.refresh();
        audit.rebuilds+=b.tensor.rebuilds-before;
        audit.edits+=b.tensor.edits-old;
    }
    private void forecast(Ticket f,int j){
        Branch b=models[j];
        if(!b.alive)return;
        fit(b);
        int offset=j*CELLS;
        for(int i=0;i<K;i++)b.tensor.distribution(f.inputs,i,f.probabilities,offset+i*K);
        f.versions[j]=b.version;f.read|=1<<j;
        audit.active[j]++;audit.distributions++;
        audit.exposure[j]=Math.max(audit.exposure[j],b.tensor.samples());
    }
    private int map(Ticket f,int j,double[] out){
        for(int x=0;x<K;x++)out[x]=f.probabilities[CELLS*j+K*slot+f.inputs.prior[x]];
        return top(out);
    }
    // A discontinuous boundary is evidence-free when third and
    // fourth are tied. Neither a numeric digit order nor the result
    // of sorting an array by address may break that tie.
    int top(double[] p){
        double total=0.;
        for(double q:p){
            if(!(q>0.&&q<=1.))throw new IllegalStateException("R24_REMAP_MASS");
            total+=q;
        }
        if(Math.abs(total-1.)>1.e-9)throw new IllegalStateException("R24_REMAP_TOTAL");
        ReplayEvaluatorR27.top3(p,order);
        double excluded=-1.;
        int mask=0;
        for(int j=0;j<3;j++)mask|=1<<order[j];
        for(int k=0;k<K;k++)if((mask&(1<<k))==0)excluded=Math.max(excluded,p[k]);
        if(p[order[2]]-excluded<=1.e-13)return 0;
        return mask;
    }
    private void issue(Ticket f,int now,double[] out){
        // Withhold the word from all readers, including the pair
        // contrasts. The availability calendar remains the original.
        // In an outer remap NO_LEFT and NO_RIGHT instead constrain a
        // latent endpoint to identity while retaining both inputs.
        boolean removeA=mode==Cut.IDENTITY||mode==Cut.NO_WORD_A||!outer&&mode==Cut.NO_LEFT;
        boolean removeB=mode==Cut.IDENTITY||mode==Cut.NO_WORD_B||!outer&&mode==Cut.NO_RIGHT;
        if(removeA)identity(f.inputs.a);
        if(removeB)identity(f.inputs.b);
        if(removeA||removeB)f.inputs.complete();
        f.row=now;f.read=0;f.selection=0;f.emitted=false;
        double best=0;
        for(int k=0;k<MAX;k++){
            if(!models[k].alive)continue;
            if(readOnly){
                if(f.versions[k]!=models[k].version)throw new IllegalStateException("R24_REMAP_BRANCH");
                f.read|=1<<k;
            }else forecast(f,k);
            if(k==0||mode==Cut.ONLY_ORIGIN)continue;
            double value=models[k].value(mode);
            if(value>0) audit.eligible++;
            if(value>best){best=value;f.selection=k;}
        }
        f.baseline=map(f,0,other);
        if(mode==Cut.ONLY_ORIGIN){
            models[0].tensor.baseline(slot,other);
            for(int i=0;i<K;i++)raw[i]=other[f.inputs.prior[i]];
            f.mask=top(raw);
        }else{
            f.uncorrected=f.mask=map(f,f.selection,raw);
            if(balance!=null){
                balance.predict(f.read,f.probabilities,f.selection,f.receipt);
                // Forecast both alternatives before this label can be visible.
                int route=exchange.issue(f.alternatives,f.inputs,f.read,f.probabilities,
                        f.receipt,balance.ready(),f.selection,raw);
                if(f.selection!=0)audit.conserved++;
                else if(route<0)audit.unproven++;
                else{
                    f.mask=top(raw);
                    if(f.mask==0||route==RemapExchangeR24.N&&f.mask!=f.uncorrected)
                        throw new IllegalStateException("R24_REMAP_DECISION");
                    audit.applied++;
                }
            }
        }
        if(f.mask==0){
            double lo=1.,hi=0.;
            for(double q:raw){lo=Math.min(lo,q);hi=Math.max(hi,q);}
            if(hi-lo<=1.e-13)audit.flat++;else audit.ties++;
            return;
        }
        audit.issued++;audit.chosen[f.selection]++;
        if(f.selection!=0)audit.relayed++;
        if(previous!=f.selection){audit.changes++;previous=f.selection;}
        f.emitted=true;
        System.arraycopy(raw,0,out,now*K,K);
    }
    private void settle(Ticket f,int[] draw,int now){
        f.inputs.response(draw,answer);
        audit.settled++;if(now>f.row+1)audit.delayed++;
        if(f.emitted){
            audit.scored++;
            if(f.baseline!=0){
                audit.paired++;
                if(f.mask!=f.baseline){
                    int bit=1<<(draw[slot]-1);audit.altered++;
                    boolean old=(f.baseline&bit)!=0,fresh=(f.mask&bit)!=0;
                    if(old&&!fresh)audit.losses++;
                    if(fresh&&!old)audit.wins++;
                }
            }
        }
        if(mode==Cut.FROZEN)return;
        if(balance!=null){
            if(f.emitted&&f.uncorrected!=0&&f.uncorrected!=f.mask){
                int bit=1<<(draw[slot]-1);
                audit.rankChanges++;
                if((f.mask&bit)!=0&&(f.uncorrected&bit)==0)audit.rankWins++;
                if((f.mask&bit)==0&&(f.uncorrected&bit)!=0)audit.rankLosses++;
            }
            exchange.settle(f.alternatives,f.probabilities,answer[slot]);
            int epoch=balance.resets;
            balance.learn(f.read,f.probabilities,f.selection,f.receipt,answer,mode!=Cut.STICKY);
            if(balance.resets!=epoch)exchange.clear();
        }
        // Each reader has updated only its own calibration and ranker.
        // The common tensor and branch lifetimes are updated exactly once.
        if(readOnly)return;
        // Ten projections furnish one mean log score. The target
        // check is separately paired against exactly the same issue.
        // A reset fit cannot inherit tickets of the previous version.
        for(int k=0;k<MAX;k++){
            if((f.read&(1<<k))==0)continue;
            Branch m=models[k];
            boolean valid=m.alive&&f.versions[k]==m.version;
            if(k!=0){
                double delta=0.,target=0.;
                for(int i=0;i<K;i++){
                    int v=i*K+answer[i];
                    double d=StrictMath.log(f.probabilities[k*CELLS+v]/f.probabilities[v]);
                    delta+=d/K;
                    if(i==slot)target=d;
                }
                if(k==f.selection&&f.emitted){audit.allGain+=delta;audit.targetGain+=target;}
                if(!valid){audit.expiredEpochs++;continue;}
                m.paired+=delta;m.target+=target;
                double s=m.score(mode);m.peak=Math.max(m.peak,s);
                if(mode!=Cut.NO_REVOKE&&m.peak-s>PRICE){
                    audit.retired++;m.alive=false;continue;
                }
            }
            m.tensor.observe(f.inputs,answer);
            audit.paid[k]++;
        }
        audit.fitSteps++;
        trained++;open();
        LearningStepsR24.observed(now);
    }
    private static int reach(int word){
        int d=0;
        for(;word!=0;word>>>=7)d=Math.max(d,lag(word&127));
        return d;
    }
    void step(OrbitSpectrumR24.Clock clock,boolean reset,int[][] labels,double[] out){
        if(reset)clear(true);
        int t=clock.t,left=0;
        audit.beginSelect(t);
        for(int k=0;k<count;k++){
            int index=open[k];Ticket f=pending[index];
            if(f.row>=t||t-f.row>WAIT)throw new IllegalStateException("R24_REMAP_RECEIPT");
            if(clock.visible(f.row)){
                for(var view:readers){
                    Ticket pf=view.pending[index];
                    if(pf.row!=f.row||pf.read!=f.read)throw new IllegalStateException("R24_REMAP_PAIR");
                    view.settle(pf,labels[f.row],t);
                }
                settle(f,labels[f.row],t);
            }
            else if(mode==Cut.ON_TIME||t-f.row>=WAIT)audit.expired++;
            else open[left++]=index;
        }
        count=left;
        audit.inputs++;
        Ticket f=pending[t%WAIT];
        if(!f.inputs.read(clock,first,last,scratch)){
            audit.unavailable++;
            if(!clock.visible(t-1))audit.noAnchor++;
            else if(t-clock.first<=Math.max(reach(first),reach(last)))audit.insufficient++;
            else audit.unreleased++;
            return;
        }
        if(count>=WAIT)throw new IllegalStateException("R24_REMAP_PENDING");
        audit.ready++;open[count++]=t%WAIT;
        issue(f,t,out);
        for(var view:readers){
            Ticket pf=view.pending[t%WAIT];
            view.issue(pf,t,view.output);
            if(pf.read!=f.read)throw new IllegalStateException("R24_REMAP_PAIR");
        }
    }
    private void finish(){
        if(balance!=null){
            audit.detailSteps=balance.changes;audit.calibrationSteps=balance.learned;
            audit.calibrationResets=balance.resets;audit.discarded=balance.discarded;
            audit.massCredit=exchange.shapeGain;audit.reshaped=exchange.reshaped;
            audit.pairSteps=exchange.learner.learned;audit.expiredPairs=exchange.learner.discarded;
            audit.stale=exchange.stale;
            for(int j=0;j<exchange.accounts.length;j++){
                var a=exchange.accounts[j];
                audit.offers[j]=new int[]{a.trials,a.won,a.lost,a.changes,a.revoked,a.late};
            }
            audit.totalCorrection=balance.pairedLoss;audit.targetCorrection=balance.targetLoss;
        }
        audit.outstanding=count;
        audit.finishSelect();
        audit.verify();
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,Cut cut,Audit audit){
        if(end<0||end>d.size()||end>RemapTensorR24.LIMIT||out.length<K*end)
            throw new IllegalArgumentException("R24_REMAP_SCOPE");
        Arrays.fill(out,Double.NaN);
        var m=new RemapPolicyR24(n,tp,cut,audit);
        m.scan(d,labels,end,out);
    }
    // One complete chronological stream. No replay of a recorded winner.
    // Each arm has private masks, calibration fits, ranking, and a bounded
    // pending ring. Scores can be released after the reader consumes them.
    static java.util.EnumMap<Cut,double[]> together(Node n,ReplayDatasetR27 d,int tp,int end,Audit audit){
        if(end<0||end>d.size()||end>RemapTensorR24.LIMIT)throw new IllegalArgumentException("R24_REMAP_SCOPE");
        var scores=new java.util.EnumMap<Cut,double[]>(Cut.class);
        var m=new RemapPolicyR24(n,tp,Cut.FULL,audit);
        m.readers=new RemapPolicyR24[READOUTS.size()];
        int i=0;
        for(Cut mode:READOUTS){
            var out=new double[K*end];
            Arrays.fill(out,Double.NaN);
            scores.put(mode,out);
            m.readers[i++]=new RemapPolicyR24(n,tp,mode,null,m,out);
        }
        var out=new double[K*end];
        Arrays.fill(out,Double.NaN);
        scores.put(Cut.FULL,out);
        m.scan(d,d.draws,end,out);
        return scores;
    }
    private void scan(ReplayDatasetR27 d,int[][] labels,int end,double[] out){
        var clock=new OrbitSpectrumR24.Clock(d);
        for(int t=0;t<end;t++){
            if((t&3)==0)CooperativeContinuationR26.poll();
            boolean reset=clock.advance(t);
            step(clock,reset,labels,out);
        }
        finish();
    }
    static void evaluate(Node n,FeatureCacheR27 f,int tp,int[][] labels,int end,double[] out,
                         boolean critical,boolean freeze){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=f.memoryBudgetR31().tryAcquire(n.op,kind,BYTES,()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(MemoryBudgetR31.Lease lease=state.lease){
            fill(n,f.data,tp,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,null);
        }
    }
}
