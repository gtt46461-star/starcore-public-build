package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.OrderFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.OrderTreeR24.*;

/**
 * Two independently frozen programs for the same position. The left
 * program supplies the probability bins and the action clock. The right
 * program can change the order of those bins. A learned field competes
 * with both full transfer and the unchanged order, using only prior
 * disclosed labels. It cannot extend the clock to an unavailable row.
 */
final class RankTransportR24 {
    static final String TENSOR="order_cross",WALK="order_walk";
    static final int WORK=98304,BYTES=448*1024,WAIT=128;
    static boolean kind(String s){return TENSOR.equals(s)||WALK.equals(s);}
    static boolean present(Node n){
        if(n==null)return false;
        if(kind(n.op))return true;
        for(Node child:n.kids)if(present(child))return true;
        return false;
    }
    static boolean clock(PolicySpecR27 p){
        return p!=null&&(p.rule==PolicySpecR27.Rule.QUANTILE||p.rule==PolicySpecR27.Rule.SCORE_QUANTILE
                ||p.rule==PolicySpecR27.Rule.MARGIN
                ||p.rule==PolicySpecR27.Rule.CONDITIONAL&&p.program!=null&&!p.program.usesTriples());
    }
    static boolean complete(PolicySpecR27 p){
        return p!=null&&kind(p.ast.op)&&p.lr==0.&&p.forget==0.&&!p.fitTemperature&&p.temperature==1.
                &&clock(p)&&validate(p.ast)==null&&OrderClockR24.matches(p);
    }
    static String validate(Node n){
        if(!kind(n.op)||n.kids.length!=9||n.param!=0.)return "TYPE:TRANSPORT_SHAPE";
        try{OrderClockR24.parse(n,1);}
        catch(IllegalArgumentException bad){return "TYPE:TRANSPORT_CLOCK";}
        for(int a=0;a<2;a++){
            var source=n.kids[a];
            if(present(source)||source.modelPositions!=0||RankResponseR24.diagnostic(source))
                return "TYPE:TRANSPORT_INPUT";
            int start=2+3*a;
            String error=BranchUpdateR24.validate(op("adapt",source,n.kids[start],n.kids[start+1],n.kids[start+2]));
            if(error!=null)return error;
        }
        if(n.kids[0].equals(n.kids[1]))return "TYPE:TRANSPORT_DUPLICATE";
        return null;
    }
    static Node graph(String law,PolicySpecR27 a,double ta,PolicySpecR27 b,double tb){
        need(a.position==b.position&&clock(a));
        Node root=new Node(law,OrderClockR24.encode(a),0.,a.ast,b.ast,constant(ta),constant(a.lr),constant(a.lr==0.?0.:a.forget),
                constant(tb),constant(b.lr),constant(b.lr==0.?0.:b.forget),constant(OrderClockR24.value(a)));
        String error=validate(root);
        if(error!=null)throw new IllegalArgumentException(error);
        return root;
    }
    enum Cut {
        FULL,IDENTITY,TRANSFER,FIELD,ADDITIVE,NO_SHAPE,OTHER_GRAPH,POOLED,
        LIFETIME,NO_PARENT_UPDATE,NO_DELAY,FROZEN,LOCAL_ONLY,ALL_ROWS,NO_LOCAL,LOG_ONLY
    }
    static final class Channel {
        final double tau,lr,forget;
        final double[] bias=new double[K],scratch=new double[K],forecast=new double[K];
        final Node syntax;
        final ScoreInputR31 values;
        int last=-1;
        Channel(Node root,int branch,ScoreInputR31 scores){
            int j=2+3*branch;syntax=root.kids[branch];tau=root.kids[j].param;
            lr=root.kids[j+1].param;forget=root.kids[j+2].param;values=scores;
        }
        boolean open(ReplayDatasetR27 d,int[][] labels,int t,int tp,boolean frozen){
            if(d.causal.reset(t))Arrays.fill(bias,0.);
            else if(!frozen&&lr!=0.&&t>0&&last==t-1&&!d.causal.placeholder(t-1)
                    &&(d.legacyIdentityR31||d.recordedDrawKnownByR341(t-1,d.causal.before(t)))&&d.causal.label(t-1)){
                int y=labels[t-1][tp-1]-1;
                need(y>=0&&y<K);
                ReplayEvaluatorR27.updateR24(bias,lr,forget,y,forecast);
                LearningStepsR24.observed(t-1);
            }
            if(!ReplayEvaluatorR27.logitsR24(syntax,values,t,scratch))return false;
            if(RankResponseR24.unit(syntax,tau,bias))values.copyRow(t,forecast);
            else ReplayEvaluatorR27.softmax(scratch,tau,bias,forecast);
            for(double w:forecast)if(!(w>0.&&w<=1.))return false;
            last=t;return true;
        }
    }
    static final class Note {
        int epoch,issued=-1,leaf,selected;
        boolean active;
        final double[] other=new double[K];
        final double[][] paths=new double[EXPERTS][K];
        final int[] masks=new int[EXPERTS];
    }
    static final class Audit {
        int opened,missed,alone,paired,trained,matured,late,expired,voided,stale,discarded,open;
        int restarts,retired,splits,changes,deepest;
        int nominated,active,credited,localFits,decided,filled,settled,swapped,earned,hurt;
        final int[] used=new int[EXPERTS],resolved=new int[EXPERTS],different=new int[EXPERTS];
        final int[] recovered=new int[EXPERTS],lost=new int[EXPERTS];
        final double[] logGain=new double[EXPERTS],brierGain=new double[EXPERTS];
        void check(){
            need(opened==missed+alone+paired&&paired==matured+expired+voided+open);
            need(matured==trained+discarded+stale&&late<=matured);
            need(nominated==active+filled&&active<=paired&&filled<=alone&&settled<=active
                    &&settled>=swapped&&swapped>=earned+hurt&&credited<=trained&&localFits<=credited
                    &&decided<=trained&&credited<=settled&&settled<=matured);
            int count=0,paid=0;
            for(int i=0;i<EXPERTS;i++){
                count+=used[i];paid+=resolved[i];
                need(used[i]>=resolved[i]&&resolved[i]>=different[i]&&different[i]>=recovered[i]+lost[i]
                        &&Double.isFinite(logGain[i]+brierGain[i]));
            }
            need(count==paired&&paid==matured&&different[0]==0&&retired<=trained&&splits<=paired
                    &&changes<=paired&&deepest<=DEPTH);
        }
    }
    final Note[] queue=new Note[WAIT];
    final OrderFieldR24 features=new OrderFieldR24();
    final OrderTreeR24 tree=new OrderTreeR24();
    final OrderFitR24 fit=new OrderFitR24(),local=new OrderFitR24();
    final double[] values=new double[K];
    final int[] order=new int[K];
    final Audit audit;
    final boolean directed;
    final Cut mode;
    final int prior;
    RankTransportR24(String op,Cut mode,Audit counters){
        need(kind(op));this.mode=mode;this.audit=counters;
        directed=WALK.equals(op)^(mode==Cut.OTHER_GRAPH);
        prior=directed?TRANSFER:FIELD;
        Arrays.setAll(queue,k->new Note());
    }
    void reset(boolean gap){
        tree.clear();fit.clear();local.clear();
        if(gap){
            audit.restarts++;
            for(var old:queue)if(old.issued>=0){old.issued=-1;audit.voided++;}
        }else audit.retired++;
    }
    void bind(Note note){
        features.prepare(note.paths[ANCHOR],note.other,directed,mode!=Cut.ADDITIVE,mode!=Cut.NO_SHAPE);
    }
    void register(int t,double[] anchor,double[] other,boolean late,boolean take,double[] out){
        Note v=queue[t%WAIT];
        need(v.issued<0);
        v.issued=t;v.epoch=tree.epoch;v.active=take;
        if(take)audit.active++;
        System.arraycopy(anchor,0,v.paths[ANCHOR],0,K);
        System.arraycopy(other,0,v.other,0,K);
        bind(v);
        v.leaf=region(features,directed,late);
        transport(anchor,features.a.order,features.b.order,v.paths[TRANSFER]);
        fit.order(anchor,features,v.paths[FIELD],values,order);
        if(mode==Cut.NO_LOCAL||local.observations==0)
            System.arraycopy(v.paths[FIELD],0,v.paths[LOCAL],0,K);
        else local.order(anchor,features,v.paths[LOCAL],values,order);
        for(int j=0;j<EXPERTS;j++){
            ReplayEvaluatorR27.top3(v.paths[j],order);
            v.masks[j]=mask(order);
        }
        // Never report the proposed permutation as the evaluated triple.
        // Exact ties can map different orders onto the same top three.
        switch(mode){
            case IDENTITY:v.selected=ANCHOR;break;
            case TRANSFER:v.selected=TRANSFER;break;
            case FIELD:v.selected=FIELD;break;
            case LOCAL_ONLY:v.selected=LOCAL;break;
            case FROZEN:v.selected=ANCHOR;break;
            default:v.selected=take||mode==Cut.ALL_ROWS?tree.elect(v.leaf,mode==Cut.POOLED,prior):ANCHOR;
        }
        audit.used[v.selected]++;audit.paired++;
        System.arraycopy(v.paths[v.selected],0,out,K*t,K);
    }
    void observe(Note v,int label,int delay){
        int k=v.selected;
        audit.matured++;audit.resolved[k]++;
        if(delay>1)audit.late++;
        if(v.masks[k]!=v.masks[ANCHOR])audit.different[k]++;
        int hit=(v.masks[k]>>>label)&1,old=(v.masks[ANCHOR]>>>label)&1;
        if(v.active){
            audit.settled++;
            if(v.masks[k]!=v.masks[ANCHOR])audit.swapped++;
            if(hit>old)audit.earned++;
            if(hit<old)audit.hurt++;
        }
        if(hit>old)audit.recovered[k]++;
        if(hit<old)audit.lost[k]++;
        audit.logGain[k]+=StrictMath.log(v.paths[k][label])-StrictMath.log(v.paths[0][label]);
        double mass=0.;
        for(int slot=0;slot<K;slot++)if((v.masks[0]&(1<<slot))!=0)mass+=v.paths[0][slot];
        audit.brierGain[k]+=(mass-old)*(mass-old)-(mass-hit)*(mass-hit);
        if(v.epoch!=tree.epoch)audit.stale++;
        else if(mode==Cut.FROZEN||delay>1&&mode==Cut.NO_DELAY)audit.discarded++;
        else{
            bind(v);
            fit.accept(features,v.paths[ANCHOR],label);audit.trained++;
            LearningStepsR24.observed(v.issued);
            // One disclosed label. The pooled equation sees all pairs.
            // The conditional equation and the routing code see only
            // those selected at issue time, even for delayed labels.
            if(v.active){
                audit.credited++;
                if(mode!=Cut.NO_LOCAL){
                    local.accept(features,v.paths[ANCHOR],label);
                    audit.localFits++;
                }
            }
            if(v.active||mode==Cut.ALL_ROWS){
                audit.decided++;
                boolean stop=mode==Cut.LOG_ONLY
                        ?tree.observe(v.leaf,v.paths,label,k,prior,false)
                        :tree.observeSet(v.leaf,v.masks,label,k,prior,mode==Cut.LIFETIME);
                if(stop)reset(false);
            }
        }
        v.issued=-1;
    }
    void settle(ReplayDatasetR27 d,int[][] labels,int t,int tp,long before){
        for(int j=Math.max(0,t-WAIT);j<t;j++){
            Note v=queue[j%WAIT];
            if(v.issued!=j)continue;
            if((d.legacyIdentityR31||d.recordedDrawKnownByR341(j,before))&&d.causal.label(j)
                    &&!d.causal.placeholder(j)){
                int label=labels[j][tp-1]-1;need(label>=0&&label<K);
                observe(v,label,t-j);
            }else if(t-j==WAIT){
                audit.expired++;v.issued=-1;
            }
        }
    }
    static void fill(Node root,ReplayDatasetR27 d,int tp,ScoreInputR31 a,ScoreInputR31 b,
                     int[][] labels,int end,double[] out,Cut mode,Audit audit){
        String error=validate(root);
        if(error!=null)throw new IllegalArgumentException(error);
        need(pos(tp)&&end>=0&&end<=d.size()&&out.length>=end*K&&ReplayEvaluatorR27.allowedRowsR24(end)==end);
        Arrays.fill(out,Double.NaN);
        if(audit==null)audit=new Audit();
        var learner=new RankTransportR24(root.op,mode,audit);
        var clock=new Channel(root,0,a);
        var times=new OrderClockR24(root,tp);
        var source=new Channel(root,1,b);
        long last=0;
        boolean frozen=mode==Cut.NO_PARENT_UPDATE||mode==Cut.FROZEN;
        for(int t=0;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            long before=d.causal.before(t);
            if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(last<=0||before<=last)))
                learner.reset(true);
            last=before;
            learner.settle(d,labels,t,tp,before);
            boolean actor=clock.open(d,labels,t,tp,frozen);
            boolean rival=source.open(d,labels,t,tp,frozen);
            boolean take=times.issue(d,t,actor?clock.forecast:null);
            audit.opened++;
            if(take)audit.nominated++;
            if(!actor){audit.missed++;continue;}
            if(!rival){
                System.arraycopy(clock.forecast,0,out,K*t,K);
                if(take)audit.filled++;
                audit.alone++;continue;
            }
            boolean late=t>0&&!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(t-1,before);
            learner.register(t,clock.forecast,source.forecast,late,take,out);
        }
        for(Note v:learner.queue)if(v.issued>=0)audit.open++;
        audit.changes=learner.tree.changes;audit.splits=learner.tree.splits;audit.deepest=learner.tree.deepest;
        audit.check();
    }
    static void evaluate(Node n,FeatureCacheR27 f,int tp,ScoreInputR31 a,ScoreInputR31 b,int[][] labels,
                         int to,double[] scores,boolean critical,boolean freeze){
        var type=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var ticket=f.memoryBudgetR31().tryAcquire(n.op,type,BYTES,()->Thread.currentThread().isInterrupted());
        if(!ticket.acquired())throw new MemoryBudgetR31.CapacityWait(ticket.reason);
        try(var state=ticket.lease){
            fill(n,f.data,tp,a,b,labels,to,scores,freeze?Cut.FROZEN:Cut.FULL,null);
        }
    }
}
