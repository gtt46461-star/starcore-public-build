package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * A conditional surface or a signed path through two recovered atomic
 * fields. The operands identify the source, the conditional law, and the
 * second observation process. Neither the response coefficients nor the
 * two change boundaries are serialized guesses. They are learned by
 * replaying only receipts available at the actual decision clock.
 */
final class RankSurfaceR24 {
    static final String JOINT="rank_surface",AREA="rank_area",TENSOR="intensity_tensor",ABI="R24_RANK_FIELD_4";
    static final int WAIT=128,WORK=28672+RankOddsR24.WORK+RankChoiceR24.WORK,BYTES=896*1024+RankChoiceR24.BYTES;
    static final int TENSOR_WORK=8192,TENSOR_BYTES=900*1024;
    enum Cut {FULL,ON_TIME,NO_LEFT,NO_RIGHT,NO_THIRD,PAIR_ONLY,MAIN_ONLY,JOINT_ONLY,OTHER,NO_LINK,DENSE_ONLY,DENSE_UNSPLIT,RAW_RESPONSE,NO_SWAP,NO_TIME,LAG_ONLY,UNSPLIT,UNCALIBRATED,FROZEN,NO_RULES,ONE_SPLIT,NO_AXES,NO_RESTART,NO_WORD,NO_PRUNE,REORDER,NO_ASSIGNMENT,OLD_SURFACE,LOCAL_ONLY,NO_EDIT,BASE_EDIT,LINEAR_EDIT,
        FIRST_ORDER,LINEAR,RAW_LINEAR,NO_LINEAR,ONE_LEVEL,RECENT,NO_REUSE,NO_REFIT,OLD_FIELD,POOLED,NO_RANGE,NO_RENEWAL,NO_LONG,NO_RETRACT,NO_BOUNDARY,NO_SUBSET,NO_CHANGE,NO_CONDITIONAL,NO_SITE,NO_MINOR,NO_EXTENSION}
    static boolean sparse(Cut cut){
        return cut==Cut.NO_RULES||cut==Cut.ONE_SPLIT||cut==Cut.NO_AXES||cut==Cut.NO_RESTART
                ||cut==Cut.FULL||cut==Cut.NO_SWAP||cut==Cut.NO_TIME||cut==Cut.RAW_RESPONSE
                ||cut==Cut.UNSPLIT||cut==Cut.OTHER||cut==Cut.ON_TIME||cut==Cut.UNCALIBRATED;
    }
    static boolean kind(String s){return JOINT.equals(s)||AREA.equals(s)||TENSOR.equals(s)||FactorLawR24.program(s)||AllocationPolicyR24.kind(s)||HankelScreenR24.kind(s);}
    static boolean sparse(Cut cut,boolean tensor){
        return sparse(cut)||tensor&&(cut==Cut.NO_LEFT||cut==Cut.NO_RIGHT||cut==Cut.NO_THIRD||cut==Cut.PAIR_ONLY);
    }
    static boolean present(Node n){
        if(kind(n.op))return true;
        for(Node child:n.kids)if(present(child))return true;
        return false;
    }
    static boolean source(Node atom){
        return atom.leaf()&&ArrivalPathR24.PATH.equals(ArrivalPathR24.transform(atom.op));
    }
    static boolean context(Node atom){
        return atom.leaf()&&ArrivalPathR24.WINDOW.equals(ArrivalPathR24.transform(atom.op))
                &&!"regime".equals(atom.op)&&!"gaprank".equals(atom.op);
    }
    static boolean age(Node x){return x.leaf()&&("gap".equals(x.op)||"meangap".equals(x.op));}
    static String invalid(Node n){
        if(FactorLawR24.tensor(n.op))return n.ints.length!=0||n.param!=0||n.kids.length!=3||!source(n.kids[0])
                ||!context(n.kids[1])||age(n.kids[1])||!age(n.kids[2])?"TYPE:THIRD_ORDER":null;
        return !kind(n.op)||n.ints.length!=0||n.param!=0||n.kids.length!=2
                ||!source(n.kids[0])||!context(n.kids[1])?"TYPE:RANK_FIELD":null;
    }
    static final class Audit {
        int predictions,receipts,late,released,expired,pending,cleared,withheld,flat,interactions,contrasts;
        int mainChanges,jointChanges,distinctClocks,selectedOther,corrected,damaged,common;
        int mainRows,jointRows,edges,usedEdges;
        RankOddsR24 paths;
        RankChoiceR24 routing;
        RankTapeR24 tape;
        FactorRulesR24 tree;
        FactorSheetR24 factors;
        AllocationPolicyR24.Audit assignment;
        HankelBookR24 temporal;
        double mainScale,jointScale,brierGain,logGain;
        final ArrivalPathR24.Audit path=new ArrivalPathR24.Audit(),window=new ArrivalPathR24.Audit(),third=new ArrivalPathR24.Audit();
    }
    static final class Ticket {
        int t=-1;
        boolean edge,partition;
        FactorRulesR24.Ticket node;
        RankOddsR24.Frame path;
        RankChoiceR24.Decision route,mirror;
        final double[] original=new double[K];
        final double[] previous=new double[MAIN];
        final double[][] x=new double[DIM][K];
        final double[] marginal=new double[K],combined=new double[K];
        final double[] forecast=new double[K],without=new double[K];
        int chosen,reference;
        double mass,oldMass;
    }
    private final RankFieldR24 geometry=new RankFieldR24();
    private final RankHistoryR24 history=new RankHistoryR24();
    private final Ticket[] tickets=new Ticket[WAIT];
    private final int[] index=new int[WAIT],order=new int[K];
    private final Cut cut;
    private final Audit audit;
    private int pending,changeA,changeB;
    private final double[] last=new double[MAIN];
    private int observed=-2;
    private final double[] surprise=new double[DIM];
    private final RankOddsR24 odds;
    private final RankChoiceR24 router;
    private final RankTapeR24 tape;
    private final boolean tensor;
    private final FactorRulesR24 tree;
    RankSurfaceR24(Cut cut,Audit a){this(cut,a,JOINT);}
    private RankSurfaceR24(Cut cut,Audit a,String law){
        tensor=FactorLawR24.tensor(law);
        var mode=FactorLawR24.mode(law,cut);tree=mode==null?null:new FactorRulesR24(mode);
        if(a!=null)a.tree=tree;
        if(cut==null)throw new IllegalArgumentException("R24_RANK_CUT");
        this.cut=cut;audit=a;
        odds=sparse(cut,tensor)?new RankOddsR24(cut!=Cut.UNSPLIT):null;
        router=odds==null||cut==Cut.RAW_RESPONSE?null:new RankChoiceR24(cut!=Cut.NO_SWAP,cut!=Cut.NO_TIME);
        tape=cut==Cut.FULL&&audit!=null?audit.tape:null;
        if(audit!=null){audit.paths=odds;audit.routing=router;}
        for(int j=0;j<WAIT;j++){
            tickets[j]=new Ticket();
            if(tree!=null)tickets[j].node=new FactorRulesR24.Ticket();
            if(odds!=null)tickets[j].path=new RankOddsR24.Frame();
            if(router!=null)tickets[j].route=new RankChoiceR24.Decision();
        }
    }
    private void clear(int t){
        geometry.reset();history.reset();changeA=changeB=t;observed=-2;
        if(odds!=null)odds.clear();
        if(router!=null)router.reset();
        if(tape!=null)tape.reset();
        if(tree!=null)tree.reset();
        if(audit!=null)audit.cleared+=pending;
        pending=0;
    }
    private int select(double[] p){
        ReplayEvaluatorR27.top3(p,order);
        return (1<<order[0])|(1<<order[1])|(1<<order[2]);
    }
    private double mass(double[] p){return p[order[0]]+p[order[1]]+p[order[2]];}

    // Project a zero-sum density-ratio tilt onto its ray inside the
    // simplex. Reserve the same one-count support as a ten-way Laplace
    // law only if a component would reach the boundary.
    static boolean density(double[] p,double[] x,double a,double[] y,double b,int n){
        double mean=0.;
        for(int j=0;j<K;j++){p[j]=x[j]*a+y[j]*b;mean+=p[j];}
        mean/=K;
        double min=0.,max=0.;
        for(int j=0;j<K;j++){
            double v=p[j]-=mean;
            if(!Double.isFinite(v))throw new IllegalStateException("R24_RANK_FIT");
            min=Math.min(min,v);max=Math.max(max,v);
        }
        double bound=n/(n+(double)K),scale=min < -bound?bound/(-min):1.;
        for(int j=0;j<K;j++)p[j]=(1.+scale*p[j])/K;
        return scale*(max-min)>1.e-10;
    }

    private void learn(Ticket f,int y,int current){
        if(f.t>=current||current-f.t>WAIT||y<0||y>=K)throw new IllegalStateException("R24_RANK_RECEIPT");
        history.accept(f.t,y,f.x,f.marginal,f.combined,f.edge?f.previous:null);
        if(odds!=null)odds.settle(f.path,current,y);
        if(router!=null)router.release(f.route,current,y);
        if(tape!=null)tape.settle(f,current,y);
        if(f.partition)tree.settle(f.node,current,y);
        if(current==f.t+1){
            if(odds!=null)f.path.observe(y,surprise);
            observed=f.t;
            for(int j=0;j<MAIN;j++)last[j]=f.x[j][y];
        }
        LearningStepsR24.observed(current);
        if(audit!=null){
            audit.receipts++;
            if(f.t+1<current)audit.late++;
            if(f.chosen!=0){
                audit.released++;
                if(f.reference!=0){
                    audit.common++;
                    int a=f.chosen>>y&1,b=f.reference>>y&1;
                    if(f.chosen!=f.reference)audit.selectedOther++;
                    if(a>b)audit.corrected++;if(a<b)audit.damaged++;
                    audit.brierGain+=(b-f.oldMass)*(b-f.oldMass)-(a-f.mass)*(a-f.mass);
                    audit.logGain+=StrictMath.log(f.forecast[y]/f.without[y]);
                }
            }
        }
        f.t=-1;
    }
    void settle(OrbitSpectrumR24.Clock c,int[][] labels,int target,boolean reset){
        int now=c.t;
        if(reset||now==0)clear(now);
        history.open(now);
        int keep=0;
        for(int j=0;j<pending;j++){
            int slot=index[j];Ticket f=tickets[slot];
            if(c.visible(f.t))learn(f,labels[f.t][target]-1,now);
            else if(now-f.t==WAIT){if(audit!=null)audit.expired++;f.t=-1;}
            else index[keep++]=slot;
        }
        pending=keep;
        if(audit!=null)audit.pending=pending;
    }
    private boolean predict(Ticket f){
        history.fit(cut==Cut.UNSPLIT||cut==Cut.DENSE_UNSPLIT);
        boolean conditional=f.edge&&history.condition(f.previous);
        if(conditional&&audit!=null)audit.usedEdges++;
        var x=history.main;var y=history.joint;
        double left=cut==Cut.UNCALIBRATED?1:x.scale,right=cut==Cut.UNCALIBRATED?1:y.scale;
        double norm=0.;
        for(int j=0;j<K;j++){
            f.marginal[j]=x.effect(f.x,0,j);
            f.combined[j]=y.effect(f.x,MAIN,j);
            norm+=Math.abs(f.combined[j]);
        }
        f.chosen=f.reference=0;
        if(audit!=null){
            if(x.start!=changeA)audit.mainChanges++;
            if(y.start!=changeB)audit.jointChanges++;
            changeA=x.start;changeB=y.start;
            if(x.start!=y.start)audit.distinctClocks++;
            audit.mainRows=x.n;audit.jointRows=y.n;
            audit.mainScale=left;audit.jointScale=right;
        }
        if(tape!=null)tape.marginal(f,left,right,x.n,y.n);
        boolean only=cut==Cut.JOINT_ONLY,base=cut==Cut.MAIN_ONLY||cut==Cut.LAG_ONLY
                ||!tensor&&(cut==Cut.NO_LEFT||cut==Cut.NO_RIGHT);
        int n=only?y.n:base?x.n:Math.min(x.n,y.n);
        boolean active=n>=MAIN&&density(f.forecast,f.marginal,only?0.:left,f.combined,base?0.:right,n);
        boolean withheld=false;f.partition=false;
        if(odds!=null){
            if(!active)Arrays.fill(f.forecast,1./K);
            boolean old=active;int paid=odds.dominant;
            System.arraycopy(f.forecast,0,f.original,0,K);
            active=odds.issue(f.path,f.t,f.x,f.forecast,active,f.edge?surprise:null)&&n>=MAIN;
            boolean shift=x.start!=y.start,dominant=paid!=odds.dominant;
            if(tape!=null)tape.capture(f,old,active,shift,dominant);
            if(router!=null){
                boolean opportunity=old||active;
                active=router.choose(f.route,f.t,f.original,old,f.forecast,active,shift,dominant);
                withheld=opportunity&&!active;
            }
            if(tape!=null)tape.beforeTiming(f);
        }
        // Branches can learn through an indifferent calibration, but
        // never bypass support requirements or a timing hold.
        if(tree!=null&&!withheld&&n>=MAIN){
            f.partition=true;
            active=tree.quote(f.node,f.t,f.x,f.forecast,active);
        }
        if(!active)return false;
        if(audit!=null){
            f.chosen=select(f.forecast);f.mass=mass(f.forecast);
            if(density(f.without,f.marginal,left,f.combined,0.,x.n)){
                f.reference=select(f.without);f.oldMass=mass(f.without);
            }
            if(!base&&right*norm>1.e-10)audit.interactions++;
            audit.predictions++;
        }
        return true;
    }
    boolean issue(int t,boolean area,double[] a,double[] b,int offset,double[] out,int dst){
        return issue(t,area,a,b,null,offset,out,dst);
    }
    private boolean issue(int t,boolean area,double[] a,double[] b,double[] c,int offset,double[] out,int dst){
        if(cut==Cut.FROZEN)return false;
        int s=t%WAIT;Ticket f=tickets[s];
        boolean ready=tensor?geometry.tensor(a,b,c,offset,cut,f.x):
                geometry.read(t,a,b,offset,area!=(cut==Cut.OTHER),f.x);
        if(!ready){
            if(audit!=null)audit.withheld++;
            return false;
        }
        // The two one-sided controls see exactly the supported common
        // clock. Their regressors and their updates have only one operand.
        if(!tensor&&(cut==Cut.NO_RIGHT||cut==Cut.NO_LEFT)){
            int first=cut==Cut.NO_LEFT?0:2;
            for(int k=first;k<first+2;k++)Arrays.fill(f.x[k],0.);
            for(int k=MAIN;k<DIM;k++)Arrays.fill(f.x[k],0.);
        }
        if(audit!=null)audit.contrasts++;
        f.t=t;index[pending++]=s;
        f.edge=observed==t-1&&cut!=Cut.NO_LINK&&cut!=Cut.MAIN_ONLY&&cut!=Cut.JOINT_ONLY;
        if(f.edge){
            System.arraycopy(last,0,f.previous,0,MAIN);
            if(audit!=null)audit.edges++;
        }
        if(audit!=null)audit.pending=pending;
        // Preserve also a cold or cancelled readout to learn from a
        // subsequent revelation. A hold never turns into a past issue.
        if(!predict(f)){if(audit!=null)audit.flat++;return false;}
        System.arraycopy(f.forecast,0,out,dst,K);
        return true;
    }
    static void run(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,double[] a,double[] b,
                    Cut cut,Audit audit){
        if(invalid(n)!=null||end<0||end>d.size()||end>10000||out.length<end*K||a==b||a==out||b==out)
            throw new IllegalArgumentException("R24_RANK_SURFACE_INPUT");
        if(HankelScreenR24.kind(n.op)){
            if(cut==Cut.OLD_FIELD||cut==Cut.OLD_SURFACE){
                if(audit!=null)throw new IllegalArgumentException("R24_MOMENT_COMPARATOR");
                String field=HankelScreenR24.PATH.equals(n.op)?AllocationPolicyR24.CYCLE:AllocationPolicyR24.PAIR;
                run(op(cut==Cut.OLD_SURFACE?JOINT:field,n.kids),d,tp,labels,end,out,a,b,Cut.FULL,null);return;
            }
            var report=HankelReviewR24.run(n,d,tp,labels,end,out,cut,audit!=null);
            if(audit!=null)audit.temporal=report;
            return;
        }
        if(AllocationPolicyR24.kind(n.op)){
            if(cut==Cut.OLD_SURFACE){
                if(audit!=null)throw new IllegalArgumentException("R24_ASSIGNMENT_COMPARATOR");
                run(op(JOINT,n.kids),d,tp,labels,end,out,a,b,Cut.FULL,null);return;
            }
            var account=audit==null?null:new AllocationPolicyR24.Audit();
            if(audit!=null)audit.assignment=account;
            AllocationPolicyR24.run(n,d,tp,labels,end,out,AllocationPolicyR24.Variant.valueOf(cut.name()),account);
            return;
        }
        type(n);
        if(rangeAndCausality(n)!=null)throw new IllegalArgumentException("R24_RANK_SURFACE_CLOCK");
        Arrays.fill(out,Double.NaN);
        if(cut==Cut.FROZEN)return;
        var atoms=cut==Cut.ON_TIME?ArrivalPathR24.Cut.ON_TIME_ONLY:ArrivalPathR24.Cut.FULL;
        ArrivalPathR24.fill(op(ArrivalPathR24.PATH,n.kids[0]),d,tp,labels,end,a,atoms,audit==null?null:audit.path);
        ArrivalPathR24.fill(op(ArrivalPathR24.WINDOW,n.kids[1]),d,tp,labels,end,b,atoms,audit==null?null:audit.window);
        boolean tensor=FactorLawR24.tensor(n.op);
        if(!tensor&&(cut==Cut.NO_THIRD||cut==Cut.PAIR_ONLY))throw new IllegalArgumentException("R24_RANK_CONTROL");
        double[] third=null;
        if(tensor){
            third=new double[end*K];
            ArrivalPathR24.fill(op(ArrivalPathR24.WINDOW,n.kids[2]),d,tp,labels,end,third,atoms,audit==null?null:audit.third);
        }
        if(!FactorLawR24.program(n.op)&&(cut==Cut.NO_RULES||cut==Cut.ONE_SPLIT||cut==Cut.NO_AXES||cut==Cut.NO_RESTART))
            throw new IllegalArgumentException("R24_FACTOR_CONTROL");
        var learner=new RankSurfaceR24(cut,audit,n.op);
        var clock=new OrbitSpectrumR24.Clock(d);
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            boolean reset=clock.advance(t);
            learner.settle(clock,labels,tp-1,reset);
            learner.issue(t,AREA.equals(FactorLawR24.source(n.op)),a,b,third,K*t,out,K*t);
        }
    }
    static void evaluate(Node n,FeatureCacheR27 f,int tp,int[][] labels,int end,double[] out,
                         boolean critical,boolean freeze,double[] a,double[] b){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var req=f.memoryBudgetR31().tryAcquire(n.op,kind,FactorLawR24.bytes(n.op),()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        try(MemoryBudgetR31.Lease lease=req.lease){
            run(n,f.data,tp,labels,end,out,a,b,freeze?Cut.FROZEN:Cut.FULL,null);
        }
    }
}
