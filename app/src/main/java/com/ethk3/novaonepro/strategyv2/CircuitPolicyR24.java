package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.RelationFrameR24.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.Receipt;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/** One issue/one receipt, using a separate causal coordinate for the
 * observed permutation and for release of its label. Keep an incumbent
 * and an actual competing fit. Absolute deterioration opens a contest.
 * A switch is paid for by paired post-opening evidence only. */
final class CircuitPolicyR24 {
    static final int WAIT=128,BYTES=3328*1024;
    static final long WORK=423936;
    static final double PRICE=StrictMath.log(K);
    enum Cut {FULL, NO_NEURAL, SWAP_LOSS, ROTATION_LOSS, FROZEN, LIFETIME,
        NO_MATRIX, NO_DETAIL, NO_LEFT, NO_RIGHT, NO_PATH, NO_AGE, NO_PROJECTION,
        NO_ASSIGNMENT, IMMEDIATE, ON_TIME, AGGRESSIVE, NO_TRANSFER, NO_TARGET, NO_EXCHANGE,
        UNGUARDED, POOLED, NO_SCALES, UNGUARDED_COLD, INNOVATION, TANGENT, NO_OFFSET, NO_CALIBRATION, RAW_INNOVATION, BASE_ONLY, ALWAYS_CALIBRATE, NEVER_CALIBRATE, NO_CONTEXT, ADDITIVE}
    static final class Audit {
        final CircuitElectionR24 election=new CircuitElectionR24();
        final CircuitTimingR24 timing=new CircuitTimingR24();
        int input,available,missing,absent,delayed,reanchored,issued,held;
        int settled,late,expired,dropped,open,learned,cold,used,alt,stale,ordinalSteps;
        int reversed,starts,pruned,adopted,paired,gained,lost,stable,rejected;
        long comparisons;
        double assignment,target,contest;
        int from;
        final int[] select=new int[6];
        void begin(int t){
            if(t==from){
                select[0]=-input;select[1]=-missing;select[2]=-absent;
                select[3]=-held;select[4]=-issued;select[5]=-delayed;
            }
        }
        void finish(int remaining,boolean active){
            open=remaining;
            int decisions=0;
            for(int j=0;j<3;j++){
                decisions+=election.chosen[j];
                need(election.wins[j]+election.losses[j]<=election.scored[j]&&election.scored[j]<=election.chosen[j]);
            }
            need(decisions==0||decisions==available);
            select[0]+=input;select[1]+=missing;select[2]+=absent;
            select[3]+=held;select[4]+=issued;select[5]+=delayed;
            need(from>=0&&from<=input&&select[0]==input-from
                    &&select[0]==select[1]+select[2]+select[3]+select[4]
                    &&select[5]<=select[3]+select[4]&&input==missing+absent+available
                    &&available==issued+held&&available==settled+open+expired+dropped
                    &&late<=settled&&learned<=settled&&delayed<=available
                    &&reversed<=starts&&starts==pruned+adopted+(active?1:0)&&gained+lost<=paired&&alt<=settled
                    &&Double.isFinite(assignment+target+contest));
        }
    }
    static final class Ticket {
        final double[] x=new double[CELLS*WIDTH];
        final int[] slot=new int[K];
        final Receipt[] order={new Receipt(),new Receipt()};
        final Receipt base=new Receipt(),linear=new Receipt();
        final CircuitTimingR24.Note timing=new CircuitTimingR24.Note();
        final CircuitResponseR24.Note[] context={new CircuitResponseR24.Note(),new CircuitResponseR24.Note()};
        int row,live,pick,routed;
        boolean delayed;
        boolean trial;
    }
    static final class Contest {
        int pairs,delta,a,b,maxA,maxB;
        double assignment,target;
        void clear(){pairs=delta=a=b=maxA=maxB=0;assignment=target=0.;}
        void compare(Receipt current,Receipt other,int truth,double d,double log,Audit result){
            assignment+=d;target+=log;result.contest+=d;
            if(current.mask==0||other.mask==0)return;
            pairs++;result.paired++;
            int old=(current.mask>>>truth)&1,newer=(other.mask>>>truth)&1;
            delta+=newer-old;
            if(newer>old)result.gained++;
            if(old>newer)result.lost++;
            a=old==1?0:a+1;b=newer==1?0:b+1;
            maxA=Math.max(maxA,a);maxB=Math.max(maxB,b);
        }
        int verdict(Cut cut){
            // A restart is a change of local representation only. It
            // does not transfer a single confirmation or action.
            if(target<=-PRICE||assignment<=-PRICE)return -1;
            if(cut==Cut.AGGRESSIVE&&assignment>0.)return 1;
            if(assignment<=0.||cut!=Cut.NO_TARGET&&target<=PRICE)return 0;
            return cut==Cut.NO_EXCHANGE||pairs>=K&&delta>0&&maxB<=maxA?1:0;
        }
    }
    final ExchangeNetworkR24[] models=new ExchangeNetworkR24[2];
    final ExchangeNetworkR24 base=new ExchangeNetworkR24(true),linear=new ExchangeNetworkR24(false);
    final double[] channels=new double[CELLS*WIDTH];
    final boolean competition,offset,compose;
    final OrdinalCalibrationR24[] calibration={new OrdinalCalibrationR24(),new OrdinalCalibrationR24(),new OrdinalCalibrationR24()};
    final CircuitMetricR24 metric=new CircuitMetricR24();
    final RelationFrameR24 frame=new RelationFrameR24();
    final AllocationMassR24 normalizer=new AllocationMassR24();
    final Ticket[] tickets=new Ticket[WAIT];
    final int[] pending=new int[WAIT],answer=new int[K],order=new int[K];
    final long program;
    final boolean rotate;
    final int target;
    final Cut cut;
    final Audit audit;
    final Contest contest=new Contest();
    int count,live;
    boolean trial;
    final ExchangeLossR24 inverted=new ExchangeLossR24();
    final double[] contrary=new double[CELLS],negative=new double[K];
    double shock,reversal;
    CircuitPolicyR24(Node s,int position,Cut arm,Audit diagnostics){
        program=word(s);need(position>0&&position<=K);
        rotate=arm==Cut.ROTATION_LOSS||arm!=Cut.SWAP_LOSS&&CYCLE.equals(s.op);
        cut=arm;target=position-1;
        competition=cut!=Cut.UNGUARDED&&cut!=Cut.NO_NEURAL&&cut!=Cut.NO_MATRIX
                &&cut!=Cut.FROZEN&&cut!=Cut.LIFETIME&&cut!=Cut.UNGUARDED_COLD
                &&cut!=Cut.INNOVATION&&cut!=Cut.TANGENT&&cut!=Cut.RAW_INNOVATION&&cut!=Cut.BASE_ONLY;
        offset=competition||cut==Cut.BASE_ONLY||cut==Cut.INNOVATION||cut==Cut.TANGENT||cut==Cut.RAW_INNOVATION;
        compose=offset&&cut!=Cut.NO_OFFSET;
        audit=diagnostics==null?new Audit():diagnostics;
        for(int i=0;i<2;i++)models[i]=new ExchangeNetworkR24(cut!=Cut.NO_NEURAL);
        for(int i=0;i<WAIT;i++)tickets[i]=new Ticket();
    }
    void reset(){
        audit.dropped+=count;count=0;live=0;
        if(trial)audit.pruned++;
        trial=false;reversal=shock=0.;contest.clear();
        for(var net:models)net.reset();
        for(var model:calibration)model.clear();
        base.reset();linear.reset();audit.election.clear();audit.timing.clear();
    }
    void intervene(double[] x){
        if(cut==Cut.FULL)return;
        for(int a=0;a<x.length;a+=WIDTH){
            switch(cut){
                case NO_AGE:x[a+H]=0.;break;
                case NO_PATH:x[a+M]=x[a+S]=0.;break;
                case NO_PROJECTION:x[a+D]=x[a+T]=0.;break;
                case NO_LEFT:
                case NO_RIGHT:
                case NO_MATRIX:
                    // Delete the complete computation fed by this
                    // operand, not just one direct coefficient.
                    if(cut!=Cut.NO_MATRIX)x[a+(cut==Cut.NO_LEFT?L:B)]=0.;
                    x[a+R]=x[a+D]=x[a+M]=x[a+T]=x[a+S]=x[a+H]=0.;break;
                case NO_DETAIL:
                    Arrays.fill(x,a+L,a+WIDTH,0.);break;
                default:return;
            }
        }
    }
    void baseline(Ticket q){
        for(int i=0;i<channels.length;i+=WIDTH){
            channels[i+L]=q.x[i+L];channels[i+B]=q.x[i+B];
        }
    }
    void predict(Ticket q,int j){
        Receipt f=q.order[j];
        models[j].issue(q.x,f);
        if(compose)metric.forward(f);
        normalize(f);
    }
    void normalize(Receipt f){
        normalizer.single(f.value,f.p,target,cut==Cut.NO_ASSIGNMENT);
        System.arraycopy(f.p,0,f.original,0,K);
        ReplayEvaluatorR27.top3(f.p,order);
        int mask=(1<<order[0])|(1<<order[1])|(1<<order[2]);
        double rest=-1.;
        for(int k=0;k<K;k++)if((mask&(1<<k))==0)rest=Math.max(rest,f.p[k]);
        f.mask=f.p[order[2]]-rest>1.e-13?mask:0;
    }
    void issue(int t,long ordinal,double[] out){
        int index=t%WAIT;
        need(count<WAIT);pending[count++]=index;
        var q=tickets[index];
        q.row=t;q.live=live;q.trial=trial;q.timing.valid=false;q.pick=CircuitElectionR24.BASE;
        System.arraycopy(frame.toSlot,0,q.slot,0,K);
        frame.features(q.x);intervene(q.x);
        if(offset){
            q.delayed=frame.lag!=1;
            baseline(q);base.issue(channels,q.base);normalize(q.base);
            if(compose)metric.prepare(q.base,q.x,target);
            linear.issue(q.x,q.linear);
            if(compose)metric.forward(q.linear);
            normalize(q.linear);
        }
        predict(q,live);
        if(trial)predict(q,1-live);
        var issued=q.order[live];
        if(offset&&cut!=Cut.NO_CALIBRATION&&cut!=Cut.RAW_INNOVATION){
            calibration[0].apply(q.base);calibration[1].apply(q.linear);calibration[2].apply(issued);
        }
        if(cut==Cut.BASE_ONLY)issued=q.base;
        if(cut==Cut.TANGENT)issued=q.linear;
        if(competition){
            var e=audit.election;
            if(cut!=Cut.NO_CONTEXT){
                e.context[0].encode(q.context[0],q.x,q.base,q.linear,target,cut==Cut.ADDITIVE);
                e.context[1].encode(q.context[1],q.x,q.base,issued,target,cut==Cut.ADDITIVE);
            }
            q.pick=e.select(q.delayed,cut==Cut.POOLED,cut==Cut.NO_SCALES,cut==Cut.NO_CONTEXT?null:q.context);
            q.routed=e.routed;
            if(q.pick==CircuitElectionR24.BASE)issued=q.base;
            if(q.pick==CircuitElectionR24.LINEAR)issued=q.linear;
        }
        if(issued.mask==0){audit.held++;return;}
        audit.issued++;
        double[] values=issued.p;
        if((competition||cut==Cut.BASE_ONLY)&&cut!=Cut.ALWAYS_CALIBRATE&&cut!=Cut.NO_CALIBRATION){
            if(cut==Cut.NEVER_CALIBRATE||!audit.timing.choose(ordinal,issued,q.timing,order))values=issued.original;
        }
        for(int k=0;k<K;k++)out[t*K+k]=values[q.slot[k]];
    }

    void settle(Ticket q,int now,int[] label){
        audit.settled++;if(now>q.row+1)audit.late++;
        if(cut==Cut.FROZEN)return;
        var current=q.order[q.live];
        int occupied=0;
        for(int i=0;i<K;i++){
            answer[i]=q.slot[label[i]-1];occupied|=1<<answer[i];
        }
        need(occupied==1023);
        int y=answer[target];
        boolean active=live==q.live&&current.epoch==models[live].epoch,other=false;
        if(offset){
            if(q.timing.valid){
                Receipt arm=q.pick==CircuitElectionR24.BASE?q.base:q.pick==CircuitElectionR24.LINEAR?q.linear:current;
                audit.timing.settle(q.timing,arm,y);
            }
            if(competition){
                var e=audit.election;
                if(cut!=Cut.NO_CONTEXT){
                    other|=e.context[0].accept(q.context[0],q.base,q.linear,y,q.delayed,q.routed==1);
                    if(active)other|=e.context[1].accept(q.context[1],q.base,current,y,q.delayed,q.routed==2);
                }
                e.settle(q.base,q.linear,current,y,q.pick,q.delayed,active);
            }
            if(offset&&cut!=Cut.NO_CALIBRATION&&cut!=Cut.RAW_INNOVATION){
                if(calibration[0].observe(q.base.note,y)){audit.ordinalSteps++;other=true;}
                if(calibration[1].observe(q.linear.note,y)){audit.ordinalSteps++;other=true;}
                if(active&&calibration[2].observe(current.note,y)){audit.ordinalSteps++;other=true;}
            }
            // Rebuild the projection from the frozen input and logits,
            // without touching the mutable current baseline.
            if(compose)metric.prepare(q.base,q.x,target);
            baseline(q);
            other|=base.learn(rotate,channels,answer,q.base);
            other|=linear.learn(rotate,q.x,answer,q.linear,compose?metric:null);
        }
        if(!active){
            audit.stale++;
            if(other){audit.learned++;LearningStepsR24.observed(now);}
            return;
        }
        // Only the issued network and scores are differentiated.
        boolean changed=models[live].learn(rotate,q.x,answer,current,compose?metric:null)|other;
        double gain=models[live].loss.gain;
        double targetScore=StrictMath.log(K*current.original[y]);
        audit.assignment+=gain;audit.target+=targetScore;
        audit.comparisons+=models[live].loss.alternatives;
        if(current.mask!=0)audit.used++;else audit.cold++;
        if(trial&&q.trial){
            int b=1-live;
            var candidate=q.order[b];
            if(candidate.epoch==models[b].epoch){
                changed|=models[b].learn(rotate,q.x,answer,candidate,compose?metric:null);
                audit.alt++;
                double advantage=models[b].loss.gain-gain;
                double relative=StrictMath.log(candidate.original[y]/current.original[y]);
                contest.compare(current,candidate,y,advantage,relative,audit);
                int verdict=contest.verdict(cut);
                if(verdict!=0){
                    if(verdict>0){live=b;audit.adopted++;audit.election.retireNetwork();calibration[2].clear();audit.timing.restart();}
                    else audit.pruned++;
                    trial=false;reversal=shock=0.;contest.clear();
                }else audit.stable++;
            }else audit.rejected++;
        }else if(!trial&&cut!=Cut.LIFETIME&&cut!=Cut.NO_NEURAL&&cut!=Cut.NO_MATRIX){
            // One statistic per forecast, with an issue-wide penalty
            // and a target-specific term. No division into 45/120 rows.
            double relativeGain=compose?gain-base.loss.gain:gain;
            double relativeTarget=compose?StrictMath.log(current.original[y]/q.base.original[y]):targetScore;
            double increment=cut==Cut.NO_TARGET?relativeGain:(relativeGain+relativeTarget)*.5;
            shock=Math.max(0.,shock-increment);
            if(cut!=Cut.NO_TRANSFER&&cut!=Cut.UNGUARDED_COLD){
                // Fixed opposite orientation is a diagnostic alternative,
                // computed solely from this issue's immutable receipt.
                // No witness used to open the contest can win it.
                for(int j=0;j<CELLS;j++)contrary[j]=(compose?2.*q.base.value[j]:0.)-current.value[j];
                inverted.compute(rotate,contrary,answer);
                normalizer.single(contrary,negative,target,cut==Cut.NO_ASSIGNMENT);
                double d=inverted.gain-gain;
                if(cut!=Cut.NO_TARGET)d=(d+StrictMath.log(negative[y]/current.original[y]))*.5;
                reversal=Math.max(0.,reversal+d);
            }
            if(Math.max(shock,reversal)>=PRICE){
                if(reversal>shock){
                    models[1-live].reverseFrom(current);audit.reversed++;
                }else models[1-live].reset();
                trial=true;audit.starts++;contest.clear();reversal=shock=0.;
            }
        }
        if(changed){audit.learned++;LearningStepsR24.observed(now);}
    }
    void step(Clock c,boolean restart,int[][] labels,double[] out){
        if(restart)reset();
        int t=c.time.t;
        audit.begin(t);
        int keep=0;
        for(int i=0;i<count;i++){
            if((i&3)==3)CooperativeContinuationR26.poll();
            int index=pending[i];var q=tickets[index];
            need(q.row<t&&t-q.row<=WAIT);
            if(c.time.visible(q.row))settle(q,t,labels[q.row]);
            else if(t-q.row==WAIT||cut==Cut.ON_TIME)audit.expired++;
            else pending[keep++]=index;
        }
        count=keep;audit.input++;
        if(c.anchor<0||cut==Cut.IMMEDIATE&&c.anchor!=t-1){audit.missing++;return;}
        if(!frame.load(c,program,false)){audit.absent++;return;}
        audit.available++;
        if(frame.lag>1)audit.delayed++;
        if(frame.lag>1&&frame.anchor!=prior)audit.reanchored++;
        prior=frame.anchor;
        issue(t,c.time.d.ordinals[t],out);
    }
    private int prior=-1;
    static void fill(Node s,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,Cut mode,Audit audit){
        need(end>=0&&end<=d.size()&&end<=10000&&out.length>=K*end&&labels.length>=end);
        Arrays.fill(out,Double.NaN);
        var reader=new CircuitPolicyR24(s,tp,mode,audit);
        Clock clock=new Clock(d);
        for(int t=0;t<end;t++){
            if((t&1)==0)CooperativeContinuationR26.poll();
            boolean reset=clock.advance(t);reader.step(clock,reset,labels,out);
        }
        reader.audit.finish(reader.count,reader.trial);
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
