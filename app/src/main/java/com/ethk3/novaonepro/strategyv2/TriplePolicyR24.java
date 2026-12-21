package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.TripleSwitchR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * A scheduled outcome can pay at most one ticket or one catch-up
 * transition. When the input at issue was incomplete, a disclosed past
 * transition is useful as a training example but has NO issued forecast,
 * hit, profit, promotion vote or official settlement. No prediction of
 * the missing row is reconstructed. A tombstone also survives expiry.
 * Real tickets carry the complete output coordinate map and all
 * pre-update probability vectors. Long horizons never train the one-step
 * model. Physical gaps invalidate open obligations and local state.
 */
final class TriplePolicyR24 implements LagCalendarR24.Listener {
    enum Cut { FULL,LOWER,MAIN,NO_MAIN,NO_PAIR,DROP_A,DROP_B,DROP_C,OTHER_FRAME,
        DIAGONAL,NO_RANK,NO_BACKFILL,BACKFILL_ONLY,NO_LOCAL,NO_SWITCH,NO_RESET,
        ALWAYS_JOINT,IMMEDIATE,FROZEN,ORIGINAL,LOG_SCALED,NO_SCALE,ROOT_ONLY,NO_INTERVAL,NO_STATE,NO_LINKS,NO_PARTITION,NO_TRANSFER,NO_SHOCK }
    static final int BANDS=LagPolicyR24.HORIZONS,WAIT=LagPolicyR24.WAIT;
    static final int WORK=131072;
    // At 10k rows, 4 bands x 6 comparisons of int[10001] use
    // 960096 bytes. Issued double[1024*60] uses 491520 bytes.
    // The bounded calendar, 13 paired windows, compiler scratch
    // and issue identities fit in the residual 2 MiB. Preserve room for
    // the selector and birth metadata charged by BirthGateR27.
    static final long BYTES=3584L<<10;
    static final class Audit {
        int rows,segments,noAnchor,noPath,tickets,flat,issued,closed,trained,withheld,expired,voided,open;
        int late,batches,largest,backfilled,backLate,eligible,moved,updates,stale,outdated,switches,resets;
        final int[] queries=new int[BANDS],paid=new int[BANDS],head=new int[HEADS],cells=new int[8];
        double jointGain,codeLoss;
        int ranked,wins,decisive,positive,support,recent;
        double expected,adjusted,rawSquared,finalSquared;
        int timely,deferred,regimes,singles,links,products,partitioned,lawUpdates,lawSwitches,shocks,transfers;
        int lastChannel=-1,lastSpan,lastVolume,lastGroups,lastCode;
        double lastDebt;
        void finish(){
            require(rows==noAnchor+noPath+tickets&&tickets==flat+issued
                    &&tickets==closed+expired+voided+open&&closed==trained+withheld
                    &&trained+backfilled==updates&&backfilled<=eligible&&eligible<=noAnchor+noPath
                    &&closed>=late&&rows>=updates&&backLate<=backfilled
                    &&moved<=tickets&&stale<=trained&&outdated<=trained
                    &&switches<=trained&&resets<=trained&&batches<=updates&&largest<=updates
                    &&Double.isFinite(jointGain)&&Double.isFinite(codeLoss)&&codeLoss>=0.);
            require(wins<=ranked&&ranked<=trained&&ranked<=issued
                    &&adjusted<=expected+1.e-8&&expected<=ranked+1.e-8&&adjusted+1.e-8>=.3*ranked
                    &&rawSquared>=0.&&rawSquared<=ranked&&finalSquared>=0.&&finalSquared<=ranked
                    &&recent<=switches&&positive<=support&&support<=decisive&&decisive<=(HEADS-1)*trained);
            require(timely+deferred==trained&&regimes==singles+links+products+shocks&&regimes<=timely&&transfers<=partitioned
                    &&lawUpdates<=2*trained&&lawSwitches<=switches&&partitioned<=regimes
                    &&(regimes==0?lastChannel==-1&&lawUpdates+lawSwitches==0:
                    lastDebt>0.&&lastSpan>0&&lastGroups>0&&lastGroups<=8&&lastVolume>0));
            int q=0,p=0,h=0,z=0;
            for(int i=0;i<BANDS;i++){require(queries[i]>=paid[i]);q+=queries[i];p+=paid[i];}
            for(int i:head)h+=i;for(int i:cells)z+=i;
            require(q==tickets&&p==closed&&h==issued&&z==updates);
        }
    }
    final Audit a;
    final Cut cut;
    final TripleRuleR24 rule;
    final boolean turn;
    final TripleRuleR24.Frame frame=new TripleRuleR24.Frame();
    final LagCalendarR24 clock;
    final TripleSwitchR24[] group=new TripleSwitchR24[BANDS];
    final int width;
    final MatrixBreakR24 detector;
    final ResponseShockR24 shock=new ResponseShockR24();
    int consecutivePay=-1;
    final ResponsePartitionR24.Compiler compiler;
    final int omit;
    final boolean[] used;
    final int[] id,cell,band,epoch,version,choice,keys;
    final double[] factors;
    final byte[] slotOf;
    final double[] ticket,scratch=new double[WIDTH_P];
    int lastStep=-1,currentBatch;
    TriplePolicyR24(Node n,int tp,ReplayDatasetR27 d,int[][] y,int end,Cut mode,Audit audit){
        require(mode!=null&&end<=10000&&valid(n));
        cut=mode;a=audit==null?new Audit():audit;
        rule=new TripleRuleR24(rule(n));turn=TURN.equals(n.op)^(cut==Cut.OTHER_FRAME);
        clock=new LagCalendarR24(d,y,end,tp,LagWordR24.edge(0,1),false);
        Arrays.setAll(group,i->new TripleSwitchR24(mode,end));
        boolean track=mode!=Cut.NO_STATE&&mode!=Cut.NO_LOCAL&&mode!=Cut.FROZEN&&mode!=Cut.BACKFILL_ONLY
                &&mode!=Cut.ORIGINAL&&mode!=Cut.LOG_SCALED&&mode!=Cut.NO_SWITCH&&mode!=Cut.ALWAYS_JOINT;
        omit=cut==Cut.DROP_A?0:cut==Cut.DROP_B?1:cut==Cut.DROP_C?2:-1;
        detector=track?new MatrixBreakR24(end,tp-1,group[0].learner[JOINT].mask,cut!=Cut.NO_LINKS):null;
        compiler=track?new ResponsePartitionR24.Compiler():null;
        width=Math.min(WAIT,end);
        used=new boolean[end];slotOf=new byte[width*K];ticket=new double[width*WIDTH_P];
        keys=new int[HEADS*width];factors=new double[width];
        id=new int[width];cell=new int[width];band=new int[width];epoch=new int[width];
        version=new int[width];choice=new int[width];Arrays.fill(id,-1);
    }
    @Override public void boundary(int t){
        a.segments++;
        for(int r=0;r<width;r++)if(id[r]>=0){id[r]=-1;a.voided++;}
        for(var b:group)b.clear();
        if(detector!=null)detector.clear();
        consecutivePay=-1;shock.clear();
    }
    private void learned(int t,int z){
        if(lastStep!=t){
            LearningStepsR24.observed(t);a.batches++;lastStep=t;currentBatch=0;
        }
        a.updates++;a.cells[z]++;a.largest=Math.max(a.largest,++currentBatch);
    }
    @Override public void settle(int i,int t){
        int r=i%width;
        if(id[r]!=i)return;
        require(used[i]&&t-i>0&&t-i<=WAIT);
        id[r]=-1;
        a.closed++;a.paid[band[r]]++;
        if(t-i>1)a.late++;
        if(cut==Cut.FROZEN||cut==Cut.BACKFILL_ONLY){a.withheld++;return;}
        int y=slotOf[K*r+clock.labels[i][clock.position]-1];
        var b=group[band[r]];
        b.settle(cell[r],ticket,r*WIDTH_P,y,epoch[r],version[r],choice[r],a,keys,r*HEADS,factors[r]);
        a.trained++;learned(t,cell[r]);
        // Only the on-time one-step stream may date a structural break.
        // Historical imports, missing anchors and late labels remain fully
        // visible in the other accounts but cannot start a fresh regime.
        if(band[r]!=0||i+1!=t){a.deferred++;return;}
        a.timely++;
        if(detector!=null){
            var changed=detector.offer(clock.d.ordinals[i],cell[r],clock.labels[i],slotOf,K*r);
            if(consecutivePay+1!=i)shock.clear();
            consecutivePay=i;
            if(changed==null&&cut!=Cut.NO_SHOCK&&shock.pay(clock.d.ordinals[i],cell[r],y,
                    keys[r*HEADS+choice[r]],ticket,r*WIDTH_P+choice[r]*K,factors[r],detector.alarms))
                changed=detector.turn(clock.d.ordinals[i],shock);
            if(changed!=null){
                b.induce(detector,changed,compiler,a);
                shock.clear();
            }
        }
    }
    @Override public void release(int i,int t,boolean label){
        if(label)settle(i,t);
        // The last ingredient of an unpaid observation at j can only be
        // its response j or one of the operands at j-1-u. No suffix scan.
        if((i&31)==0)CooperativeContinuationR26.poll();
        catchUp(i,t);
        for(int j=0;j<rule.count;j++)catchUp(i+1+rule.offsets[j],t);
    }
    void catchUp(int j,int t){
        if(j>=t||used[j]||!clock.path.disclosed[j]||!clock.d.causal.label(j)
                ||!rule.ready(clock.path,j-1))return;
        require(j>clock.path.start&&clock.d.ordinals[j-1]+1==clock.d.ordinals[j]);
        used[j]=true;a.eligible++;
        if(cut==Cut.NO_BACKFILL||cut==Cut.FROZEN)return;
        // Historical training only. Build the design from j-1 and older
        // rows. Do not let the newly disclosed label select the design.
        frame.read(rule,clock.path,j-1,turn,omit);
        var b=group[0];
        b.forecast(frame.cell,scratch,0);
        int y=frame.digit[clock.labels[j][clock.position]-1];
        b.fit(frame.cell,scratch,0,y,b.epoch);
        a.backfilled++;if(t-j>1)a.backLate++;
        learned(t,frame.cell);
    }
    void step(int t,double[] out){
        clock.advance(t,this);a.rows++;
        int r=t%width;
        if(id[r]>=0){require(t-id[r]==WAIT);id[r]=-1;a.expired++;}
        if(clock.anchor<0){a.noAnchor++;return;}
        if(!rule.ready(clock.path,clock.anchor)||cut==Cut.IMMEDIATE&&clock.horizon!=1){a.noPath++;return;}
        frame.read(rule,clock.path,clock.anchor,turn,omit);
        int z=frame.cell,k=LagPolicyR24.group(clock.horizon),at=WIDTH_P*r;
        var b=group[k];
        b.forecast(z,ticket,at);
        factors[r]=b.seal(ticket,at,keys,r*HEADS);
        require(!used[t]);used[t]=true;id[r]=t;cell[r]=z;band[r]=k;
        epoch[r]=b.epoch;version[r]=b.version;choice[r]=b.selected;
        a.tickets++;a.queries[k]++;if(frame.moved>0)a.moved++;
        int p=at+choice[r]*K;double hi=0.,lo=1.;
        for(int j=0;j<K;j++){
            slotOf[K*r+j]=(byte)frame.digit[j];
            hi=Math.max(hi,ticket[p+j]);lo=Math.min(lo,ticket[p+j]);
        }
        if(hi-lo<=1.e-12){a.flat++;return;}
        a.issued++;a.head[choice[r]]++;
        double rho=factors[r];
        for(int j=0;j<K;j++)out[t*K+frame.slot[j]]=rho*ticket[p+j]+(1.-rho)/K;
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,Cut cut,Audit audit){
        require(end>=0&&end<=d.size()&&end*K<=out.length&&ReplayEvaluatorR27.allowedRowsR24(end)==end);
        Arrays.fill(out,Double.NaN);
        var reader=new TriplePolicyR24(n,tp,d,labels,end,cut,audit);
        for(int t=0;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            reader.step(t,out);
        }
        for(int v:reader.id)if(v>=0)reader.a.open++;
        reader.a.finish();
    }
    static void evaluate(Node n,FeatureCacheR27 f,int tp,int[][] labels,int end,double[] out,
                         boolean critical,boolean freeze){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=f.memoryBudgetR31().tryAcquire(n.op,kind,BYTES,()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(var lease=state.lease){fill(n,f.data,tp,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,null);}
    }
}
