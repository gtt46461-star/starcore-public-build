package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.PositionFlowR24.*;

/**
 * Both laws reconstruct the issued source in its own units. The
 * source's optimizer, position counts, structural fit and comparison
 * ledger are independent. The only path from a label to a prediction
 * passes through a strictly later issue's visibility clock.
 */
final class FlowPolicyR24 {
    static final String TREE="flow_partition",PROJECTION="flow_projection",ABI="R24_POSITION_FLOW_1";
    static final int BYTES=1792*1024,WORK=65536,WAIT=128;
    static boolean kind(String op){return TREE.equals(op)||PROJECTION.equals(op);}
    static boolean present(Node n){
        if(kind(n.op))return true;
        for(Node k:n.kids)if(present(k))return true;
        return false;
    }
    static String validate(Node n){
        if(n.kids.length!=6)return "TYPE:FLOW_ARITY";
        for(int i=4;i<=5;i++){
            Node arg=n.kids[i];
            if(!"c".equals(arg.op)||arg.ints.length!=0||arg.kids.length!=0||
                    !Double.isFinite(arg.param))return "TYPE:FLOW_LITERAL";
        }
        double timed=n.kids[4].param,cut=n.kids[5].param;
        if(timed!=0.&&timed!=1.||cut<0.||cut>(timed==1.?1.:BirthGateR27.MAX_THRESHOLD_R24))
            return "RANGE:FLOW_SELECTOR";
        String reason=BranchUpdateR24.validate(op("adapt",n.kids[0],n.kids[1],n.kids[2],n.kids[3]));
        if(reason!=null)return reason;
        if(!kind(n.op)||n.ints.length!=0||present(n.kids[0])||RankResponseR24.diagnostic(n.kids[0])
                ||n.kids[0].modelPositions!=0)return "TYPE:FLOW_SOURCE";
        return null;
    }
    static Node wrap(PolicySpecR27 parent,double tau,String type){
        if(!kind(type))throw new IllegalArgumentException("R24_FLOW_ARM");
        boolean timed=ScoreCalendarR24.uses(parent);
        if(!timed&&parent.rule!=PolicySpecR27.Rule.MARGIN)throw new IllegalArgumentException("R24_FLOW_SELECTOR");
        Node n=op(type,parent.ast,constant(tau),constant(parent.lr),constant(parent.lr==0?0:parent.forget),
                constant(timed?1:0),constant(timed?parent.rate:parent.threshold));
        String fault=validate(n);
        if(fault!=null)throw new IllegalArgumentException(fault);
        return n;
    }
    enum Cut {FULL, SOURCE, FROZEN, NO_SOURCE, SOURCE_ONLY, NO_DIRECTED, NO_PATH,
        NO_CONTEXT, NO_PRODUCT, LOCAL, EXPANDING, NO_TRUST, NO_PROOF, ORDER, TIME, NO_LEDGER, NO_CONDITION, TRIAL_ORDER, TRIAL_TIME}
    static final class Audit {
        int available,issued,learned,restarts,late,expired,abandoned,pending,open;
        int moves,lag1,lag2,features,changes,contests,saved,lost,proposedWon,proposedLost;
        int nodes,depth,starts,drops,shifts,adjusted,revoked;
        double score;
        int activated,held,retired,stale;
        final int[] interventions=new int[4],samples=new int[5],net=new int[5];
        final int[] active=new int[W];
    }
    private static final class Ticket {
        int row;
        boolean valid;
        final PositionFlowR24.Frame geometry=new PositionFlowR24.Frame();
        final FlowProofR24.Frame record=new FlowProofR24.Frame();
        final FlowLedgerR24.Frame ticket=new FlowLedgerR24.Frame();
        final FlowTreeR24.Frame branches;
        final FlowProjectionR24.Frame coefficients;
        final double[] x=new double[K*W];
        Ticket(boolean tree){
            branches=tree?new FlowTreeR24.Frame():null;
            coefficients=tree?null:new FlowProjectionR24.Frame();
        }
    }
    private final PositionFlowR24 history;
    private final FlowProofR24 proof=new FlowProofR24();
    private final FlowCalendarR24 calendar;
    private final FlowTreeR24 tree;
    private final FlowProjectionR24 projection;
    private final Ticket[] pending=new Ticket[WAIT];
    private final int[] queue=new int[WAIT];
    private final Cut cut;
    private final Audit audit;
    private final double[] bias=new double[K],logits=new double[K];
    private final int target;
    private int size,last=-1;
    private FlowPolicyR24(int position,Node n,Cut mode,Audit report){
        boolean partition=TREE.equals(n.op);
        calendar=new FlowCalendarR24(n.kids[4].param==1.,n.kids[5].param,mode);
        target=position-1;cut=mode;audit=report;
        history=new PositionFlowR24(position);
        boolean simple=cut==Cut.LOCAL,adapt=cut!=Cut.EXPANDING;
        tree=partition?new FlowTreeR24(simple,adapt):null;
        projection=partition?null:new FlowProjectionR24(simple,adapt);
        for(int i=0;i<WAIT;i++)pending[i]=new Ticket(partition);
    }
    private void clear(){
        if(audit!=null){
            audit.restarts++;
            for(int i=0;i<size;i++)if(pending[queue[i]%WAIT].valid)audit.abandoned++;
        }
        size=0;last=-1;
        Arrays.fill(bias,0.);
        history.clear();proof.clear();calendar.clear();
        if(tree!=null)tree.clear();else projection.clear();
    }
    private int axes(Ticket t){
        int mask=history.design(t.geometry,t.record.base,t.x),keep=(1<<W)-1;
        switch(cut){
            case NO_SOURCE:keep&=~3;break;
            case SOURCE_ONLY:keep=3;break;
            case NO_DIRECTED:keep&=~((15<<2)|(1<<14));break;
            case NO_PATH:keep&=~((15<<6)|(1<<15));break;
            case NO_CONTEXT:keep&=~(15<<10);break;
            case NO_PRODUCT:keep&=~((1<<5)|(1<<8)|(1<<9)|(1<<12)|(1<<13));break;
            default:break;
        }
        for(int w=0;w<W;w++){
            if((keep&(1<<w))==0)Arrays.fill(t.x,K*w,K*(w+1),0.);
            else if(audit!=null&&(mask&(1<<w))!=0){audit.active[w]++;audit.features++;}
        }
        return mask&keep;
    }
    private void predict(Ticket t,long issue,double[] out){
        var f=t.record;
        if(cut==Cut.SOURCE||cut==Cut.FROZEN){
            System.arraycopy(f.source,0,out,K*t.row,K);
            return;
        }
        proof.prepare(f,cut!=Cut.NO_TRUST,cut==Cut.NO_SOURCE);
        int active=axes(t);
        if(tree!=null)tree.predict(t.branches,f.base,t.x,active,f.trial);
        else projection.predict(t.coefficients,f.base,t.x,f.trial);
        proof.publish(f,cut==Cut.NO_PROOF,cut==Cut.TIME,cut==Cut.ORDER);
        calendar.decide(t.ticket,f,t.x,issue,cut);
        double sum=0.;
        for(double v:f.published){
            if(!(v>0.&&v<=1.))throw new IllegalStateException("R24_FLOW_READOUT");
            sum+=v;
        }
        if(Math.abs(sum-1.)>1.e-9)throw new IllegalStateException("R24_FLOW_MASS");
        System.arraycopy(f.published,0,out,K*t.row,K);
        if(audit!=null)audit.issued++;
    }
    private void settle(ReplayDatasetR27 d,int[][] labels,int now,long before){
        int retained=0;
        for(int i=0;i<size;i++){
            int row=queue[i];
            Ticket t=pending[row%WAIT];
            if(row!=t.row||row>=now||now-row>WAIT)throw new IllegalStateException("R24_FLOW_RECEIPT");
            if(d.legacyIdentityR31||d.recordedDrawKnownByR341(row,before)){
                int[] actual=labels[row];
                history.learn(t.geometry,actual);
                if(audit!=null&&t.geometry.depth>0){
                    audit.moves++;
                    if(t.geometry.depth>1)audit.lag1++;
                    if(t.geometry.depth>2)audit.lag2++;
                }
                if(t.valid){
                    int y=actual[target]-1;
                    if(y<0||y>=K)throw new IllegalArgumentException("R24_FLOW_OBSERVED");
                    var f=t.record;
                    if(tree!=null)tree.learn(t.branches,y);
                    else projection.learn(t.coefficients,f.base,t.x,y);
                    proof.learn(f,y);calendar.ledger.post(t.ticket,y);
                    LearningStepsR24.observed(now);
                    if(audit!=null){
                        audit.learned++;if(now-row>1)audit.late++;
                        audit.score+=StrictMath.log(f.published[y])-StrictMath.log(f.source[y]);
                    }
                }
            }else if(now-row<WAIT)queue[retained++]=row;
            else if(audit!=null&&t.valid)audit.expired++;
        }
        size=retained;
    }
    private void finish(){
        if(audit==null)return;
        for(int i=0;i<size;i++)if(pending[queue[i]%WAIT].valid)audit.pending++;
        audit.changes=calendar.shifted;audit.contests=proof.contests;
        audit.activated=calendar.activated;audit.held=calendar.held;
        var ledger=calendar.ledger;
        audit.retired=ledger.retired;audit.stale=ledger.stale;
        System.arraycopy(ledger.chosen,0,audit.interventions,0,4);
        System.arraycopy(ledger.samples,0,audit.samples,0,5);
        System.arraycopy(ledger.netTenths,0,audit.net,0,5);
        audit.saved=proof.won;audit.lost=proof.lost;
        audit.proposedWon=proof.plus;audit.proposedLost=proof.minus;
        if(tree!=null){
            audit.nodes=tree.trained;audit.depth=tree.deepest;audit.starts=tree.openings;
            audit.drops=tree.removed;audit.shifts=tree.switches;audit.revoked=tree.revoked;
        }else{
            audit.nodes=projection.settled;audit.shifts=projection.shifts;
            audit.adjusted=projection.changed;audit.revoked=projection.stale;
        }
        if(audit.issued!=audit.pending+audit.abandoned+audit.learned+audit.expired)
            throw new IllegalStateException("R24_FLOW_TICKETS");
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,ScoreInputR31 input,int[][] labels,int end,
                     double[] out,Cut cut,Audit audit){
        String fault=validate(n);
        if(fault!=null)throw new IllegalArgumentException(fault);
        if(end<0||end>d.size()||!pos(tp)||out.length<K*end)throw new IllegalArgumentException("R24_FLOW_SCOPE");
        Arrays.fill(out,Double.NaN);
        var m=new FlowPolicyR24(tp,n,cut,audit);
        final double tau=n.kids[1].param,lr=n.kids[2].param,forget=n.kids[3].param;
        var clock=new OrbitSpectrumR24.Clock(d);
        for(int i=0;i<end;i++){
            if((i&7)==0)CooperativeContinuationR26.poll();
            if(clock.advance(i))m.clear();
            m.calendar.begin(d,i);
            if(!d.legacyIdentityR31&&clock.before<=0)continue;
            if(audit!=null)audit.open++;
            m.settle(d,labels,i,clock.before);
            if(d.causal.reset(i))Arrays.fill(m.bias,0.);
            else if(i>0&&m.last==i-1&&lr>0&&cut!=Cut.FROZEN&&d.causal.label(i-1)&&clock.visible(i-1)){
                int y=labels[i-1][tp-1]-1;
                if(y<0||y>=K)throw new IllegalArgumentException("R24_FLOW_PARENT");
                ReplayEvaluatorR27.updateR24(m.bias,lr,forget,y,m.pending[(i-1)%WAIT].record.source);
            }
            Ticket t=m.pending[i%WAIT];
            t.row=i;t.valid=false;
            if(cut!=Cut.SOURCE&&cut!=Cut.FROZEN){
                t.geometry.freeze(clock);
                if(m.size>=WAIT)throw new IllegalStateException("R24_FLOW_CAP");
                m.queue[m.size++]=i;
            }
            if(!ReplayEvaluatorR27.logitsR24(n.kids[0],input,i,m.logits))continue;
            if(RankResponseR24.unit(n.kids[0],tau,m.bias))input.copyRow(i,t.record.source);
            else ReplayEvaluatorR27.softmax(m.logits,tau,m.bias,t.record.source);
            boolean ok=true;
            for(double v:t.record.source)if(!(v>0.&&v<=1.))ok=false;
            if(!ok)continue;
            t.valid=true;m.last=i;
            if(audit!=null)audit.available++;
            m.predict(t,d.ordinals[i],out);
        }
        m.finish();
    }
    static void evaluate(Node n,FeatureCacheR27 f,int tp,ScoreInputR31 input,int[][] labels,int end,
                         double[] out,boolean critical,boolean freeze){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=f.memoryBudgetR31().tryAcquire(n.op,kind,BYTES,()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(MemoryBudgetR31.Lease lease=state.lease){
            fill(n,f.data,tp,input,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,null);
        }
    }
}
