package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationWordR24.Ticket;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.WAIT;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Prequential estimation on a single sequence of complete matchings.
 * All interventions below rerun the same chronological release queue. */
final class AllocationPolicyR24 {
    static final String PAIR="swap_field",CYCLE="cycle_field";
    static final int BYTES=AllocationInputR24.BYTES+1840*1024+AllocationShapeR24.BYTES+AllocationExchangeR24.BYTES,
            WORK=143360+AllocationShapeR24.WORK+AllocationExchangeR24.WORK;
    static final List<String> LAWS=Collections.unmodifiableList(Arrays.asList(PAIR,CYCLE));
    enum Variant {FULL,NO_LEFT,NO_RIGHT,NO_WORD,NO_PRUNE,UNSPLIT,NO_ASSIGNMENT,OTHER,REORDER,ON_TIME,LOCAL_ONLY,NO_EDIT,BASE_EDIT,LINEAR_EDIT,FROZEN}
    static boolean kind(String name){return PAIR.equals(name)||CYCLE.equals(name);}
    static final class Audit {
        int unavailable,ready,emitted,cleared,expired,overdue,pending,receipts,delayed;
        int updated,dropped,formed,used,judged,retained,timed,questions,attempts,eligible;
        int trained,selected,changes,deep,pruned,decisions,leftLate,rightLate,segments;
        int weighed,supported,searches,shifts,dependence;
        int proposed,rejected,abandoned,open,compared;
        List<Object> exchanges;
        int pairedChoices,acceptedWins,acceptedLosses,reversedWins,reversedLosses;
        double exchangeGain;
        int saturated,unavailableTerms,revoked,newWindows;
        double likelihood,forecast,advantage,increment;
        String code="";
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("offers",Arrays.asList(unavailable,ready,emitted,used,judged));
            m.put("arrivals",Arrays.asList(receipts,delayed,cleared,expired,pending,overdue));
            m.put("updates",Arrays.asList(updated,dropped,formed,retained,pruned,deep));
            m.put("exposures",Arrays.asList(timed,questions,attempts,eligible));
            m.put("capacity",Arrays.asList(saturated,unavailableTerms,revoked,newWindows));
            m.put("clocks",Arrays.asList(trained,selected,changes,decisions,segments,leftLate,rightLate));
            m.put("lossReduction",Arrays.asList(likelihood,forecast,advantage,increment));
            m.put("validation",Arrays.asList(proposed,rejected,abandoned,open,compared));
            m.put("whole",Arrays.asList(weighed,supported,searches,shifts,dependence));
            m.put("exchanges",exchanges);
            m.put("word",code);return m;
        }
    }
    private final boolean cycles;
    private final int target;
    private final Variant mode;
    final AllocationWordR24 word;
    final AllocationHistoryR24 history=new AllocationHistoryR24();
    private final AllocationMassR24 mass=new AllocationMassR24();
    private final AllocationLossR24 full=new AllocationLossR24(),prefix=new AllocationLossR24();
    private final Ticket[] tickets=new Ticket[WAIT];
    private final int[] pending=new int[WAIT];
    private final double[] restricted=new double[CELLS],reduced=new double[N];
    private final AllocationExchangeR24 exchange;
    private final Audit audit;
    private int count,rootAt;
    AllocationPolicyR24(String role,int position,Variant mode,Audit a){
        if(!kind(role)||!pos(position)||mode==null)throw new IllegalArgumentException("R24_ASSIGNMENT_MODEL");
        cycles=CYCLE.equals(role)^(mode==Variant.OTHER);
        word=new AllocationWordR24(CYCLE.equals(role)^(mode==Variant.REORDER));
        exchange=mode==Variant.LOCAL_ONLY||mode==Variant.NO_EDIT?null:
                new AllocationExchangeR24(mode==Variant.LINEAR_EDIT,mode==Variant.BASE_EDIT);
        this.target=position-1;this.mode=mode;audit=a;
        for(int i=0;i<tickets.length;i++)tickets[i]=new Ticket();
    }
    private void settle(Ticket f,int[] label,int now){
        if(f.time<0||now<=f.time||now-f.time>WAIT)throw new IllegalStateException("R24_ASSIGNMENT_RECEIPT");
        AllocationLossR24.checkPermutation(label);
        full.observe(f.basis,f.depth,f.energy,label,cycles);
        double extra=0.;
        if(f.depth>2){
            int last=f.depth-1;
            for(int i=0;i<CELLS;i++)restricted[i]=f.energy[i]-f.basis[last][i]*f.beta[last];
            prefix.observe(f.basis,last,restricted,label,cycles);
            extra=full.gain-prefix.gain;
        }
        double tilt=0.;
        boolean evaluated=exchange!=null&&f.depth>2&&f.emitted;
        if(evaluated)tilt=exchange.release(f.choice,f,target,label[target]-1,now,f.epoch==word.epoch);
        if(audit!=null){
            audit.receipts++;audit.timed+=full.terms;
            if(f.time+1!=now)audit.delayed++;
            if(f.emitted){
                audit.judged++;
                double conditional=full.gain;
                if(evaluated&&f.choice.selected!=f.choice.source){
                    // Remapping two target values corresponds to a tilt
                    // of that single row. Its expectation is exactly one
                    // under the complete assignment, so logZ is fixed.
                    System.arraycopy(f.energy,0,restricted,0,CELLS);
                    for(int j=0;j<N;j++)restricted[N*target+j]+=
                            StrictMath.log(f.choice.output[j]/f.law[N*target+j]);
                    prefix.observe(f.basis,1,restricted,label,cycles);
                    conditional=prefix.gain;
                }
                audit.likelihood+=conditional;
                audit.forecast+=StrictMath.log(10.*f.law[target*N+label[target]-1])+tilt;
                if(mode!=Variant.NO_ASSIGNMENT)
                    audit.advantage+=StrictMath.log(3628800.)+AllocationWordR24.assigned(f.energy,label)-f.logZ+tilt;
                if(f.depth>2)audit.increment+=extra;
            }
        }
        // An old word may be scored as issued. Its gradient must never
        // update an unrelated expression that reused the same slot.
        if(f.epoch==word.epoch){
            int confirmed=history.change.accepted;
            history.accept(full,f.depth,f.beta,mode==Variant.LOCAL_ONLY?null:f.basis,label,f.time);
            if(exchange!=null&&history.change.accepted!=confirmed)exchange.reset();
            if(audit!=null)audit.updated++;
            LearningStepsR24.observed(now);
            if(word.learn(f,label,now,mode==Variant.NO_PRUNE?0.:extra)){
                if(word.active<f.depth)history.discardFrom(word.active);
                if(f.depth==2&&word.active==3)rootAt=history.receipts();
            }
        }else if(audit!=null)audit.dropped++;
        f.time=-1;
    }
    void receive(OrbitSpectrumR24.Clock clock,int[][] labels,boolean reset){
        int t=clock.t;
        if(reset||t==0){
            if(audit!=null){audit.cleared+=count;audit.segments++;}
            for(int i=0;i<count;i++)tickets[pending[i]].time=-1;
            rootAt=count=0;word.reset();history.reset();
            if(exchange!=null)exchange.reset();
        }
        int n=0;
        for(int i=0;i<count;i++){
            int slot=pending[i];Ticket f=tickets[slot];
            if(clock.visible(f.time))settle(f,labels[f.time],t);
            else if(mode==Variant.ON_TIME){
                f.time=-1;if(audit!=null)audit.overdue++;
            }else if(t-f.time>=WAIT){
                f.time=-1;if(audit!=null)audit.expired++;
            }else pending[n++]=slot;
        }
        count=n;
    }
    // A bounded log-density applies the same scale to all ten rows.
    // No relative order is determined by a number ID.
    static void energy(Ticket f,double[] coefficients){
        Arrays.fill(f.energy,0.);
        for(int j=0;j<f.depth;j++){
            f.beta[j]=coefficients[j];
            for(int k=0;k<CELLS;k++)f.energy[k]+=coefficients[j]*f.basis[j][k];
        }
        double max=0.;
        for(double v:f.energy)max=Math.max(max,Math.abs(v));
        if(max>StrictMath.log(N)){
            double scale=StrictMath.log(N)/max;
            for(int i=0;i<CELLS;i++)f.energy[i]*=scale;
            for(int j=0;j<f.depth;j++)f.beta[j]*=scale;
        }
    }
    void issue(int t,double[] a,double[] b,double[] out,int offset){
        int slot=t%WAIT;
        Ticket f=tickets[slot];
        if(count>=WAIT||f.time!=-1)throw new IllegalStateException("R24_ASSIGNMENT_OVERFLOW");
        pending[count++]=slot;f.time=t;
        boolean responsive=mode!=Variant.LOCAL_ONLY;
        history.fit(word.active,mode==Variant.UNSPLIT,responsive,t);
        // The selected recent regime contains no observation from the
        // induction of the root term. Reopen the grammar, including
        // slots that would otherwise stay saturated indefinitely.
        // Keep the base information but discard EVERY stale cross-term.
        if(mode!=Variant.NO_PRUNE&&word.active>2&&history.start>=rootAt){
            if(audit!=null)audit.newWindows++;
            word.reset();history.discardFrom(2);
            if(responsive)history.refit(2);
            else history.fit(2,false);
        }
        word.prepare(f,a,b,mode==Variant.NO_LEFT,mode==Variant.NO_RIGHT,mode!=Variant.NO_WORD);
        if(responsive)history.shape.restrict(history.beta,word.active);
        energy(f,history.beta);
        f.logZ=mass.infer(f.energy,f.law,mode==Variant.NO_ASSIGNMENT);
        word.register(f);
        double low=1.,high=0.;
        for(int j=0;j<N;j++){
            double v=f.law[target*N+j];
            if(!(v>0&&v<1))throw new IllegalStateException("R24_ASSIGNMENT_FORECAST");
            low=Math.min(low,v);high=Math.max(high,v);
        }
        f.emitted=history.selected>=N&&high-low>1.e-10;
        if(f.emitted&&f.depth>2&&exchange!=null){
            int last=f.depth-1;
            for(int k=0;k<CELLS;k++)restricted[k]=f.energy[k]-f.basis[last][k]*f.beta[last];
            mass.single(restricted,reduced,target,mode==Variant.NO_ASSIGNMENT);
            exchange.choose(f.choice,f,target,reduced);
            System.arraycopy(f.choice.output,0,out,offset,N);
        }else if(f.emitted)System.arraycopy(f.law,N*target,out,offset,N);
        if(audit!=null){
            audit.ready++;
            if(f.emitted){
                audit.emitted++;
                if(f.depth>2)audit.used++;
            }
        }
    }
    void finish(AllocationInputR24 input){
        if(audit==null)return;
        var summary=history.shape;
        audit.weighed=summary.weighed;audit.supported=summary.supported;
        var review=history.change;
        audit.searches=summary.searches;audit.shifts=review.accepted;audit.dependence=review.dependence;
        audit.proposed=review.proposed;audit.rejected=review.rejected;audit.abandoned=review.abandoned;
        audit.open=review.term>=0?1:0;audit.compared=review.compared;
        if(exchange!=null){
            audit.exchanges=exchange.record();
            audit.pairedChoices=exchange.seats;audit.exchangeGain=exchange.change;
            audit.acceptedWins=exchange.addedWins;audit.acceptedLosses=exchange.addedLosses;
            audit.reversedWins=exchange.reversedWins;audit.reversedLosses=exchange.reversedLosses;
        }
        audit.pending=count;audit.trained=history.receipts();audit.selected=history.selected;
        audit.changes=history.changes;audit.decisions=history.examined;
        audit.leftLate=input.transition.late;audit.rightLate=input.observation.late;
        audit.code=word.code();audit.formed=word.created;audit.retained=word.active-2;
        audit.pruned=word.dropped;audit.deep=word.depth;
        audit.questions=word.questions;audit.attempts=word.attempts;audit.eligible=word.eligible;
        audit.saturated=word.saturated;audit.unavailableTerms=word.unavailable;audit.revoked=word.failedOver;
        if(word.failedOver+word.saturated+word.unavailable+word.eligible!=audit.updated
                ||audit.ready!=audit.receipts+audit.pending+audit.expired+audit.cleared+audit.overdue
                ||audit.receipts!=audit.updated+audit.dropped||word.created-word.dropped!=word.active-2)
            throw new IllegalStateException("R24_ASSIGNMENT_ACCOUNT");
    }
    static void run(Node node,ReplayDatasetR27 d,int position,int[][] labels,int end,double[] out,
                    Variant mode,Audit audit){
        if(!kind(node.op)||RankSurfaceR24.invalid(node)!=null||rangeAndCausality(node)!=null
                ||end<0||end>10000||end>d.size()||out.length<N*end)
            throw new IllegalArgumentException("R24_ASSIGNMENT_SCOPE");
        type(node);Arrays.fill(out,Double.NaN);
        if(mode==Variant.FROZEN)return;
        var stream=new AllocationInputR24(node.kids[0],node.kids[1],d,position,labels,end,mode==Variant.ON_TIME);
        var engine=new AllocationPolicyR24(node.op,position,mode,audit);
        var clock=new OrbitSpectrumR24.Clock(d);
        for(int t=0;t<end;t++){
            if((t&3)==0)CooperativeContinuationR26.poll();
            boolean reset=clock.advance(t);
            engine.receive(clock,labels,reset);
            if(stream.read(t))engine.issue(t,stream.path,stream.context,out,t*N);
            else if(audit!=null)audit.unavailable++;
        }
        engine.finish(stream);
    }
}
