package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.SwitchTreeR24.Cut;

/** Development controls for the live learner. In the pooling ablation,
 * only the context split is removed. Both arms, scale, clock, target,
 * optimizer and all seven competing forecasts remain unchanged. */
final class SwitchContrastR24 {
    static PolicySpecR27[] arms(PolicySpecR27 s){
        if(!SwitchTreeR24.OP.equals(s.ast.op)&&!BoundaryRankR24.kind(s.ast.op))throw new IllegalArgumentException("R24_SWITCH_ARMS");
        PolicySpecR27[] out={s.withAst(s.ast.kids[0],s.meta),s.withAst(s.ast.kids[1],s.meta)};
        // Stand-alone inputs retain their own TRAIN fits. The cuts of the
        // proposed operator use its exact frozen readout and selector.
        if(OpportunityClockR24.OP.equals(s.ast.op))for(int i=0;i<out.length;i++)
            out[i]=new PolicySpecR27(out[i].ast,s.position,s.rule,s.program,s.threshold,s.rate,1,true,s.lr,s.forget,s.meta);
        return out;
    }
    static Trace cut(EvalContextR27 c,PolicySpecR27 s,int from,int to,double tau,Cut mode,SwitchTreeR24.Audit audit){
        if(from<c.split.trainFrom||from>=to||to>c.split.selectTo||c.labels!=c.data.draws)
            throw new IllegalArgumentException("R24_SWITCH_SCOPE");
        PolicySpecR27[] pair=arms(s);
        var request=c.cache.memoryBudgetR31().tryAcquire("R24_SWITCH_ABLATION",
                MemoryBudgetR31.Kind.RESEARCH,SwitchTreeR24.BYTES+80L*to,
                ()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease;
            var a=c.borrowScoresR24(pair[0],to);var b=c.borrowScoresR24(pair[1],to)){
            double[] rows=new double[10*to];
            SwitchTreeR24.fill(c.data,s.position,a,b,c.labels,to,rows,mode,audit);
            try(var input=ScopedScoresR31.legacy(rows)){
                return ReplayEvaluatorR27.runScopedR31(s,input,c.data,c.labels,tau,from,to);
            }
        }
    }
    private static int count(PolicySpecR27 s){
        if(OpportunityClockR24.OP.equals(s.ast.op))return 6;
        return PairedClockR24.OP.equals(s.ast.op)?5:BoundaryRankR24.OP.equals(s.ast.op)?4:3;
    }
    private static String control(PolicySpecR27 s,int index){
        if(index<2)return arms(s)[index].policyHash();
        if(!BoundaryRankR24.kind(s.ast.op))return Cut.NO_SPLITS.name();
        if(index==5)return BoundaryRankR24.Cut.NO_OPPORTUNITY.name();
        if(index==4)return BoundaryRankR24.Cut.NO_CREDIT.name();
        return (index==2?BoundaryRankR24.Cut.NO_SWAP:BoundaryRankR24.Cut.NO_INTERACTION).name();
    }
    private static final class Cuts implements AutoCloseable{
        final EvalContextR27 c;
        final PolicySpecR27 s;
        final int from,to;
        final double tau;
        private ScopedScoresR31 a,b;
        Cuts(EvalContextR27 ctx,PolicySpecR27 s,int from,int to,double tau){
            c=ctx;this.s=s;this.from=from;this.to=to;this.tau=tau;
            if(from<c.split.trainFrom||from>=to||to>c.split.selectTo||c.labels!=c.data.draws)
                throw new IllegalArgumentException("R24_BOUNDARY_SCOPE");
        }
        Trace take(int index){
            if(index<2||index>=count(s))throw new IllegalArgumentException("R24_BOUNDARY_SCOPE");
            if(!BoundaryRankR24.kind(s.ast.op))return cut(c,s,from,to,tau,Cut.NO_SPLITS,null);
            // Reacquire after scoring the two stand-alone policies. Reuse
            // just these two read-only pre-draw columns across the cuts.
            if(a==null){
                var pair=arms(s);
                a=c.borrowScoresR24(pair[0],to);
                b=c.borrowScoresR24(pair[1],to);
            }
            boolean gate=OpportunityClockR24.OP.equals(s.ast.op);
            boolean paired=gate||PairedClockR24.OP.equals(s.ast.op);
            var request=c.cache.memoryBudgetR31().tryAcquire("R24_SWAP_CONTROL",MemoryBudgetR31.Kind.RESEARCH,
                    BoundaryRankR24.BYTES+PairedClockR24.BYTES+OpportunityClockR24.BYTES+80L*to,
                    ()->Thread.currentThread().isInterrupted());
            if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
            try(MemoryBudgetR31.Lease lease=request.lease){
                double[] raw=new double[10*to];
                BoundaryRankR24.fill(c.data,s.position,a,b,c.labels,to,raw,
                        BoundaryRankR24.Cut.valueOf(control(s,index)),null,paired,null,gate,null);
                try(var input=ScopedScoresR31.legacy(raw)){
                    return ReplayEvaluatorR27.runScopedR31(s,input,c.data,c.labels,tau,from,to);
                }
            }
        }
        @Override public void close(){
            try{if(b!=null)b.close();}
            finally{if(a!=null)a.close();}
        }
    }
    static Trace without(EvalContextR27 c,PolicySpecR27 s,int from,int to,double tau,int index){
        try(var views=new Cuts(c,s,from,to,tau)){return views.take(index);}
    }
    static Map<String,Object> tail(EvalContextR27 c,PolicySpecR27 s,int start){
        int stop=c.split.trainTo;
        double[] work=new double[10*start];
        Trace full=RankRepairR24.run(c,s,start,stop,work);
        var summary=new LinkedHashMap<String,Object>();
        summary.put("from",start);summary.put("to",stop);summary.put("scale",full.temperature);
        List<Object> controls=new ArrayList<>();
        boolean cleared=true;
        PolicySpecR27[] pair=arms(s);
        try(var views=new Cuts(c,s,start,stop,full.temperature)){
            for(int i=0;i<count(s);i++){
                Trace base=i>=2?views.take(i):
                        RankRepairR24.run(c,pair[i],start,stop,work);
                RankRepairR24.Counts test=new RankRepairR24.Counts();
                for(int t=start;t<stop;t++){
                    if(!RankRepairR24.known(c.data,t,stop)){test.scheduled++;continue;}
                    test.see(full,base,t);
                }
                Map<String,Object> row=test.record();
                row.put("arm",control(s,i));
                row.put("scale",base.temperature);
                boolean ok=test.eligible()&&test.raised>test.dropped;
                row.put("cleared",ok);controls.add(row);cleared&=ok;
            }
        }
        summary.put("controls",controls);summary.put("cleared",cleared);
        return summary;
    }
    static Map<String,Object> compare(EvalContextR27 c,Map<?,?> plan,EvolutionLoopR27.Pending p){
        Map<String,Object> report=new LinkedHashMap<>();
        report.put("plan",StatsR27.sha256(JsonR27.write(plan)));report.put("formal",false);
        if(p==null){report.put("passed",false);report.put("state","NO_ADMITTED_SWITCH");return report;}
        PolicySpecR27 s=p.spec;
        if(!s.policyHash().equals(plan.get("child"))||!(SwitchStudyR24.tracks(s)||BoundaryStudyR24.tracks(s))||p.trace==null)
            throw new IllegalStateException("R24_SWITCH_TRACE");
        PolicyContrastR24 full=new PolicyContrastR24(p.trace,c);
        report.put("full",full.summary());report.put("child",s.policyHash());
        boolean passed=Boolean.TRUE.equals(((Map<?,?>)plan.get("tail")).get("cleared"))
                &&full.actions>0&&100L*full.hits>=35L*full.actions;
        List<Object> controls=new ArrayList<>();
        PolicySpecR27[] pair=arms(s);
        try(var views=new Cuts(c,s,c.split.trainFrom,c.split.selectTo,p.trace.temperature)){
            for(int i=0;i<count(s);i++){
                Trace base=i>=2?views.take(i):
                        FormulaExecutionR24.evaluate(c,pair[i]).trace;
                PolicyContrastR24 arm=new PolicyContrastR24(base,c);
                var contrast=new PolicyContrastR24.Pair(p.trace,base,c);
                Map<String,Object> row=new LinkedHashMap<>();
                row.put("arm",control(s,i));
                row.put("scale",base.temperature);row.put("summary",arm.summary());row.put("pair",contrast.summary());
                boolean better=PermutationSearchR24.advantage(full,arm,contrast)
                        &&full.hits*(long)arm.actions>arm.hits*(long)full.actions&&full.longestLoss<=arm.longestLoss;
                row.put("better",better);passed&=better;
                controls.add(row);
            }
        }
        report.put("controls",controls);
        long trials=(1L+s.meta.generation)*(BoundaryStudyR24.tracks(s)?BoundaryStudyR24.TRIALS:SwitchGraphR24.MAX_TRIALS);
        var chronology=ChronologyControlR24.run(c,p.trace,trials);
        report.put("calendar",chronology.audit);passed&=chronology.passed();
        report.put("passed",passed);report.put("state",passed?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
        return report;
    }
    private SwitchContrastR24(){}
}
