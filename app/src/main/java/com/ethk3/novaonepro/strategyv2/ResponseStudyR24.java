package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.RankResponseR24.Cut;

/**
 * Spend one discretionary place on rebuilding a retired formula's ranking
 * law. The nomination, calibration-only retry and this question all share
 * the same exposed cohort. They provide no confirmation or formal record.
 */
final class ResponseStudyR24 {
    static final String OP="R24_RANK_RESPONSE",KEY="responseTrainingR24",PAIR="responseComparisonR24";
    static final String PREVIOUS=ConfidenceRepairR24.PREVIOUS;
    private static final Cut[] ARMS={Cut.BASE,Cut.ORDER,Cut.TIME,Cut.NO_SHAPE,Cut.NO_STREAM,
            Cut.NO_CREDIT,Cut.NO_PROOF,Cut.NO_TIMING_GUARD,Cut.SINGLE_LOSS};
    private static void check(boolean b){if(!b)throw new IllegalStateException("R24_RESPONSE_BINDING");}
    private static Map<?,?> row(Object o){check(o instanceof Map);return (Map<?,?>)o;}
    private static String hash(Object o){return StatsR27.sha256(JsonR27.write(o));}
    static boolean tracks(PolicySpecR27 s){return s!=null&&s.meta!=null&&OP.equals(s.meta.operator);}
    private static long cost(EvalContextR27 c,PolicySpecR27 p){
        // Reserve the initial fit and two reopening fits, the original
        // failure (each time), every control and an independent cold read.
        long per=CreationBudgetR31.costUnits(p,1)+RankResponseR24.WORK+2048;
        return (12L*c.split.trainTo+(10L+2L*ARMS.length)*c.split.selectTo)*per+
                2L*ChronologyControlR24.units(c.split.selectSize());
    }
    static Trace cut(EvalContextR27 c,PolicySpecR27 s,PolicySpecR27 parent,int to,Cut mode,
                     RankResponseR24.Audit audit){
        check(to>=c.split.trainTo&&to<=c.split.selectTo&&c.labels==c.data.draws&&s.position==parent.position
                &&RankResponseR24.OP.equals(s.ast.op)&&s.ast.kids[0].equals(parent.ast));
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                RankResponseR24.BYTES+80L*to,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease;var scores=c.borrowScoresR24(parent,to)){
            double[] raw=new double[to*10];
            RankResponseR24.fill(s.ast,c.data,s.position,scores,c.labels,to,raw,mode,audit);
            try(var in=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                return ReplayEvaluatorR27.runScopedR31(s,in,c.data,c.labels,1,c.split.trainFrom,to);
            }
        }
    }
    static Map<String,Object> tail(EvalContextR27 c,PolicySpecR27 s,PolicySpecR27 p,int from){
        int end=c.split.trainTo;
        var a=new RankResponseR24.Audit();
        var full=cut(c,s,p,end,Cut.FULL,a);
        var original=cut(c,s,p,end,Cut.BASE,null);
        var m=new LinkedHashMap<String,Object>();
        m.put("from",from);m.put("to",end);m.put("issued",a.issued);m.put("learned",a.learned);
        m.put("late",a.late);m.put("expired",a.expired);m.put("restarts",a.restarts);
        m.put("retimed",a.retimed);m.put("revised",a.revised);m.put("withheld",a.withheld);
        m.put("retained",a.retained);m.put("logGain",a.logGain);
        int n=0,old=0,acts=0,changed=0,hit=0,prior=0;
        double brier=0,proper=0;
        long utility=0;
        for(int t=from;t<end;t++){
            if(!RankRepairR24.known(c.data,t,end))continue;
            check(full.skipped[t]==original.skipped[t]);
            if(full.skipped[t])continue;
            n++;
            if(full.act[t]){acts++;hit+=full.hit[t];}
            if(original.act[t]){old++;prior+=original.hit[t];}
            if(full.signature(t)!=original.signature(t))changed++;
            double x=original.hit[t]-original.pHit[t],y=full.hit[t]-full.pHit[t];
            brier+=x*x-y*y;
            proper+=StrictMath.log(full.pActual[t])-StrictMath.log(original.pActual[t]);
            utility+=(full.act[t]?99*full.hit[t]-30:0)-(original.act[t]?99*original.hit[t]-30:0);
        }
        m.put("available",n);m.put("original",Arrays.asList(old,prior));m.put("proposed",Arrays.asList(acts,hit));
        m.put("changed",changed);m.put("brierGain",brier);m.put("properGain",proper);
        m.put("netTenths",utility);
        m.put("passed",n>=64&&acts>=8&&old>=8&&proper>0&&changed>0&&utility>0&&brier>0);
        return m;
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,Map<String,Object> stats){
        return build(c,gen,depth,paid,stats,false);
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                       Map<String,Object> stats,boolean reopened){
        if(gen<1||c.labels!=c.data.draws||stats.get(PREVIOUS)==null||c.split.trainSize()<800)return null;
        Map<?,?> ticket=row(stats.get(PREVIOUS));
        var p=ConfidenceRepairR24.original(ticket,c,gen);
        var plan=new LinkedHashMap<String,Object>();stats.put(KEY,plan);
        plan.put("version",RankResponseR24.ABI);plan.put("scope","RETIRED_EXPOSED_DEVELOPMENT");
        plan.put("question",ticket.get("digest"));plan.put("parent",p.policyHash());
        plan.put("generation",gen);plan.put("formal",false);
        if(!ScoreCalendarR24.uses(p)||p.rate<.15||p.rate>.5||RankResponseR24.present(p.ast)){
            plan.put("state","UNSUPPORTED_SOURCE");return null;
        }
        var probe=PolicyAstR27.op(RankResponseR24.OP,p.ast,PolicyAstR27.constant(1),
                PolicyAstR27.constant(p.lr),PolicyAstR27.constant(p.lr==0?0:p.forget));
        if(RankResponseR24.validate(probe)!=null||!BirthGateR27.fitsR24(probe,depth)){
            plan.put("state","INPUT_OR_DEPTH");return null;
        }
        long charge=cost(c,p);plan.put("cost",charge);
        if(reopened?paid.spentThisGeneration()<charge:!paid.reserveComparisonR24(p.meta.idea,charge)){
            plan.put("state","BUDGET_WAIT");return null;
        }
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                512L*1024+320L*c.data.size(),()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease){
            ConfidenceRepairR24.rejected(c,ticket,p);
            int start=c.split.trainTo-Math.min(512,c.split.trainSize()/4);
            double tau;
            try(var raw=c.borrowScoresR24(p,start)){
                tau=RankRepairR24.scale(p,c,raw,start,new double[start*10]);
            }
            plan.put("fitUntil",start);plan.put("parentScale",tau);
            if(!(tau>=.05&&tau<=20)){plan.put("state","READOUT_RANGE");return null;}
            var s=new PolicySpecR27(RankResponseR24.wrap(p,tau,RankResponseR24.OP),
                    p.position,p.rule,p.program,p.threshold,p.rate,1,false,0,0,
                    IdeaFamilyR27.meta(p.meta.idea,OP,gen,p.meta.seed,
                            "研究校准失败的原公式。分开学习前三名命中概率与名次分布，独立积累换号和时机证据",p.policyHash()));
            if(!BirthGateR27.candidateContract(s).ok||!FormulaIdentityR341.graphChangeR24(p,s)
                    ||RouteGuardR24.reject(s.ast)!=null){plan.put("state","CONTRACT");return null;}
            plan.put("child",s.policyHash());plan.put("tail",tail(c,s,p,start));
            // A negative tail remains useful to diagnose response failures.
            // Always carry its veto into the development comparison.
            plan.put("state","PROPOSED");return s;
        }
    }    static PolicySpecR27 admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,int gen,int depth,
                                   CreationBudgetR31 paid){
        if(!tracks(s)||s.meta.parents.size()!=1||stats.get(KEY)==null||stats.get(PREVIOUS)==null)return null;
        var plan=row(stats.get(KEY));
        if(!"PROPOSED".equals(plan.get("state"))||!s.policyHash().equals(plan.get("child")))return null;
        var cold=new LinkedHashMap<String,Object>();cold.put(PREVIOUS,stats.get(PREVIOUS));
        var again=build(c,gen,depth,paid,cold,true);
        return again!=null&&s.fullJson().equals(again.fullJson())&&hash(plan).equals(hash(cold.get(KEY)))
                ?ConfidenceRepairR24.original(row(stats.get(PREVIOUS)),c,gen):null;
    }
    static Map<String,Object> compare(Map<String,Object> stats,EvalContextR27 c,PolicySpecR27 s,Trace tr){
        var verdict=new LinkedHashMap<String,Object>();var plan=row(stats.get(KEY));
        verdict.put("plan",hash(plan));verdict.put("formal",false);
        verdict.put("scope","RETIRED_EXPOSED_DEVELOPMENT");
        if(tr==null){verdict.put("state","NOT_EXECUTED");verdict.put("passed",false);return verdict;}
        check(tracks(s)&&s.policyHash().equals(plan.get("child")));
        Map<?,?> q=row(stats.get(PREVIOUS));
        var p=ConfidenceRepairR24.original(q,c,s.meta.generation);
        var full=new PolicyContrastR24(tr,c);
        verdict.put("full",full.summary());
        boolean pass=Boolean.TRUE.equals(row(plan.get("tail")).get("passed"))&&full.actions>0
                &&100L*full.hits>=35L*full.actions&&full.longestLoss<=CertificateGateR27.MAX_LOSS_STREAK;
        var controls=new ArrayList<Object>();
        Trace frozen=null;
        for(int i=-1;i<ARMS.length;i++){
            CooperativeContinuationR26.poll();
            var ref=i<0?ConfidenceRepairR24.rejected(c,q,p):cut(c,s,p,c.split.selectTo,ARMS[i],null);
            if(i==0)frozen=ref;
            if(i>0&&(ARMS[i]==Cut.TIME||ARMS[i]==Cut.ORDER)){
                check(Arrays.equals(frozen.skipped,ref.skipped));
                if(ARMS[i]==Cut.TIME)check(Arrays.equals(frozen.k3,ref.k3));
                else check(Arrays.equals(frozen.act,ref.act)&&Arrays.equals(frozen.pHit,ref.pHit));
            }
            var arm=new PolicyContrastR24(ref,c);var pair=new PolicyContrastR24.Pair(tr,ref,c);
            boolean better=PermutationSearchR24.advantage(full,arm,pair)
                    &&full.available==arm.available&&full.brier<arm.brier&&full.longestLoss<=arm.longestLoss
                    &&full.hits*(long)arm.actions>arm.hits*(long)full.actions;
            var item=new LinkedHashMap<String,Object>();
            item.put("control",i<0?"RETIRED_PARENT":ARMS[i].name());item.put("tau",ref.temperature);
            item.put("result",arm.summary());item.put("pair",pair.summary());item.put("improved",better);
            controls.add(item);pass&=better;
        }
        var chronology=ChronologyControlR24.run(c,tr,(1L+s.meta.generation)*(1+ARMS.length));
        verdict.put("calendar",chronology.audit);pass&=chronology.passed();
        verdict.put("controls",controls);verdict.put("passed",pass);
        verdict.put("state",pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
        return verdict;
    }
    static void measure(Map<String,Object> stats,List<Pending> all,EvalContextR27 c){
        if(stats.get(KEY)==null||!"PROPOSED".equals(row(stats.get(KEY)).get("state")))return;
        Pending found=null;
        for(Pending p:all)if("BORN".equals(p.state)&&tracks(p.spec)){
            check(found==null&&p.trace!=null&&p.spec.policyHash().equals(row(stats.get(KEY)).get("child")));
            found=p;
        }
        stats.put(PAIR,compare(stats,c,found==null?null:found.spec,found==null?null:found.trace));
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,int depth,
                          CreationBudgetR31 paid){
        var verdict=row(stats.get(PAIR));check(tracks(p.spec)&&hash(stats.get(KEY)).equals(verdict.get("plan"))
                &&p.spec.policyHash().equals(row(stats.get(KEY)).get("child"))&&Boolean.FALSE.equals(verdict.get("formal")));
        if(!Boolean.TRUE.equals(verdict.get("passed")))return OP+":NO_RELIABLE_GAIN";
        check(admitted(stats,p.spec,c,gen,depth,paid)!=null);
        var fresh=FormulaExecutionR24.evaluate(c,p.spec);check(fresh.tau==p.tau);
        if(p.trace!=null){
            var a=FormulaExecutionR24.measure(c,p.spec,gen,p.trace);
            var b=FormulaExecutionR24.measure(c,p.spec,gen,fresh.trace);
            check(a!=null&&b!=null&&a.proof.equals(b.proof));
        }
        check(hash(verdict).equals(hash(compare(stats,c,p.spec,fresh.trace))));
        return null;
    }
    private ResponseStudyR24(){}
}
