package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;

/**
 * Retry a specific calibration failure once, using a shrinkage estimate
 * from TRAIN. This is a readout/updater variant, never a structural birth.
 * The original SELECT result can nominate a repair but is EXPOSED, even
 * after restart. It cannot be used as independent confirmation or paid data.
 */
final class ConfidenceRepairR24 {
    static final String OP="M_READOUT_R24", NEXT="readoutFailureR24", PREVIOUS="priorReadoutR24",
            KEY="readoutTrainingR24", PAIR="readoutComparisonR24";
    private static final String CAUSE="BRIER_WORSE_THAN_CONSTANT_0_30";
    private static final String VERSION="R24_READOUT_TRANSFER_1";
    private static void check(boolean v){if(!v)throw new IllegalStateException("R24_READOUT_BINDING");}
    private static String hash(Object o){return StatsR27.sha256(JsonR27.write(o));}
    private static Map<?,?> row(Object r){check(r instanceof Map);return (Map<?,?>)r;}
    static boolean tracks(PolicySpecR27 p){return p!=null&&p.meta!=null&&OP.equals(p.meta.operator);}
    private static boolean legal(PolicySpecR27 p){
        return p!=null&&p.meta!=null&&!tracks(p)&&!SetIntersectionPolicyR30.exact(p)
                &&p.ast.modelPositions==0&&ScoreCalendarR24.quantile(p)&&p.fitTemperature
                &&p.temperature>=.05&&p.lr>=0&&BirthGateR27.candidateContract(p).ok
                &&new FormulaMechanismR24(p).substantive;
    }
    private static boolean evidence(PolicyContrastR24 x){
        return x.available>=160&&x.actions>=32&&x.hits>=CertificateGateR27.MIN_HR*x.actions&&x.net>0;
    }
    static void nominate(Map<String,Object> stats,SuccessiveHalvingR27.Result r,EvalContextR27 c,int gen){
        if(c.labels!=c.data.draws||c.split.trainSize()<800||!(stats.get(BirthCohortR24.KEY) instanceof Map))return;
        double best=-1;
        SuccessiveHalvingR27.Candidate winner=null;
        PolicyContrastR24 merit=null;
        for(var item:r.retired){
            if(!"R1".equals(item.retiredRound)||!CAUSE.equals(item.retiredReason)||!legal(item.spec))continue;
            PolicyContrastR24 x=new PolicyContrastR24(item.trace,c);
            if(!evidence(x))continue;
            double floor=StatsR27.wilson(x.hits,x.actions,StatsR27.Z95_ONE_SIDED)[0];
            double value=floor*x.actions/(x.actions+100.)/(1+x.longestLoss*.1);
            if(winner==null||value>best||value==best&&item.spec.policyHash().compareTo(winner.spec.policyHash())<0){
                best=value;winner=item;merit=x;
            }
        }
        if(winner==null)return;
        Map<?,?> cohort=row(stats.get(BirthCohortR24.KEY));
        List<?> ids=(List<?>)stats.get("birthPolicyHashes"),outcomes=(List<?>)cohort.get("outcomes");
        int i=ids.indexOf(winner.spec.policyHash());
        check(i>=0&&ids.lastIndexOf(winner.spec.policyHash())==i&&("R1/"+CAUSE).equals(outcomes.get(i)));
        Map<String,Object> ticket=new LinkedHashMap<>();
        ticket.put("version",VERSION);ticket.put("dataset",c.data.datasetHash);ticket.put("split",c.split.describe());
        ticket.put("generation",gen);ticket.put("formal",false);ticket.put("build",cohort.get("build"));
        ticket.put("failure","R1/"+CAUSE);ticket.put("cohort",cohort.get("digest"));ticket.put("index",i);
        ticket.put("hash",winner.spec.policyHash());ticket.put("original",winner.spec.fullJson());
        ticket.put("tau",winner.temperature);ticket.put("comparison",merit.summary());
        ticket.put("digest",hash(ticket));stats.put(NEXT,ticket);
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(NEXT)==null)return null;
        Map<?,?> t=row(stats.get(NEXT));
        if(!c.data.datasetHash.equals(t.get("dataset"))||!c.split.describe().equals(t.get("split"))
                ||!build.equals(t.get("build")))return null;
        Map<?,?> cohort=row(stats.get(BirthCohortR24.KEY));
        List<?> ids=(List<?>)stats.get("birthPolicyHashes"),outcomes=(List<?>)cohort.get("outcomes");
        int i=((Number)t.get("index")).intValue();
        check(i>=0&&i<ids.size()&&ids.size()==outcomes.size()&&ids.get(i).equals(t.get("hash"))
                &&("R1/"+CAUSE).equals(outcomes.get(i))&&build.equals(cohort.get("build"))
                &&t.get("cohort").equals(cohort.get("digest"))
                &&t.get("cohort").equals(BirthCohortR24.digest(ids,cohort)));
        original(t,c,gen);
        return t;
    }
    static PolicySpecR27 original(Map<?,?> t,EvalContextR27 c,int gen){
        var body=new LinkedHashMap<>(t);Object digest=body.remove("digest");
        check(hash(body).equals(digest)&&VERSION.equals(t.get("version"))&&("R1/"+CAUSE).equals(t.get("failure"))
                &&Boolean.FALSE.equals(t.get("formal"))&&c.data.datasetHash.equals(t.get("dataset"))
                &&c.split.describe().equals(t.get("split"))&&((Number)t.get("generation")).doubleValue()==gen-1);
        PolicySpecR27 p=PolicySpecR27.parse((String)t.get("original"));
        check(legal(p)&&p.policyHash().equals(t.get("hash"))&&p.fullJson().equals(t.get("original")));
        return p;
    }
    /** Estimate the reliability slope of the forecast advantage over 3/10.
     * Average one all-forecast estimate with an ACT-only estimate shrunk to
     * that value. The latter cannot be used to increase the confidence of
     * an overconfident model. Both masks are fixed before the result. */
    static final class Slope {
        int n,actions;
        double energy,alignment,actEnergy,actAlignment;
        void add(double probability,int hit,boolean act){
            double x=probability-StatsR27.BASE,y=hit-StatsR27.BASE;
            n++;energy+=x*x;alignment+=x*y;
            if(act){actions++;actEnergy+=x*x;actAlignment+=x*y;}
        }
        double scale(){
            double all=StatsR27.clamp(alignment/(.25+energy),0,1);
            return .5*(all+StatsR27.clamp((actAlignment+all)/(1+actEnergy),0,1));
        }
        List<Object> receipt(){
            return Arrays.asList(n,actions,energy,alignment,actEnergy,actAlignment,scale());
        }
    }
    private static long cost(EvalContextR27 c,PolicySpecR27 s){
        // Reserve before the first read. Three builds of the same TRAIN
        // proposal plus the two parent comparisons, full parent failure
        // validation per build and a fresh independent read of the child.
        long upper=CreationBudgetR31.costUnits(s,1)+4096;
        return upper*(9L*c.split.trainTo+13L*c.split.selectTo);
    }
    private static long result(PolicyContrastR24 x){return 99L*x.hits-30L*x.actions;}
    static Trace rejected(EvalContextR27 c,Map<?,?> ticket,PolicySpecR27 p){
        var evaluated=FormulaExecutionR24.evaluate(c,p);
        var record=new PolicyContrastR24(evaluated.trace,c);
        check(evidence(record)&&hash(record.summary()).equals(hash(ticket.get("comparison")))
                &&evaluated.tau==((Number)ticket.get("tau")).doubleValue());
        var candidate=new SuccessiveHalvingR27.Candidate(p,evaluated.trace,evaluated.tau);
        var test=SuccessiveHalvingR27.run(Collections.singletonList(candidate),c.split,c.data);
        check(test.retired.size()==1&&CAUSE.equals(candidate.retiredReason)&&"R1".equals(candidate.retiredRound));
        return evaluated.trace;
    }
    private static PolicySpecR27 build(EvalContextR27 c,PolicySpecR27 p,
                                        Map<String,Object> m,int gen){
        int start=c.split.trainFrom,stop=c.split.trainTo,end=stop-Math.min(512,c.split.trainSize()/4);
        m.put("until",end);
        try(var raw=c.borrowScoresR24(p,stop)){
            double tau=RankRepairR24.scale(p,c,raw,end,new double[end*10]);
            Trace original=ReplayEvaluatorR27.runScopedR31(p,raw,c.data,c.labels,tau,start,stop);
            Slope slope=new Slope();
            for(int t=start;t<end;t++){
                if((t&127)==0)CooperativeContinuationR26.poll();
                if(!original.skipped[t]&&RankRepairR24.known(c.data,t,end))
                    slope.add(original.pHit[t],original.hit[t],original.act[t]);
            }
            m.put("slope",slope.receipt());m.put("baseScale",tau);
            if(slope.n<160||slope.actions<16){m.put("state","INSUFFICIENT_TRAIN");return null;}
            double next=Math.max(.05,tau*slope.scale());
            if(!(next<tau)){m.put("state","NO_CONFIDENCE_SHRINKAGE");return null;}
            // Shrink both sources of logits. Shrinking only the input
            // would allow the old per-digit bias to take over the ranking.
            var child=new PolicySpecR27(p.ast,p.position,p.rule,p.program,p.threshold,p.rate,next,false,p.lr*(next/tau),
                    p.forget,IdeaFamilyR27.meta("I13",OP,gen,p.meta.seed,
                    "原公式校准未通过。用训练段估计置信度收缩，同步缩放在线偏差，原策略族内重试",p.policyHash()));
            m.put("readout",next);m.put("learningRate",child.lr);
            if(!BirthGateR27.candidateContract(child).ok){m.put("state","CONTRACT");return null;}
            Trace adjusted=ReplayEvaluatorR27.runScopedR31(child,raw,c.data,c.labels,next,start,stop);
            int v=0,a=0,b=0,rescued=0,lost=0;double delta=0,lift=0;
            for(int t=end;t<stop;t++){
                if(!RankRepairR24.known(c.data,t,stop))continue;
                check(original.skipped[t]==adjusted.skipped[t]);
                if(original.skipped[t])continue;
                v++;
                double old=original.pHit[t]-original.hit[t],now=adjusted.pHit[t]-adjusted.hit[t];
                delta+=old*old-now*now;
                lift+=StrictMath.log(Math.max(1e-12,adjusted.pActual[t])/Math.max(1e-12,original.pActual[t]));
                if(original.act[t])a++;if(adjusted.act[t])b++;
                if(adjusted.hit[t]>original.hit[t])rescued++;
                if(adjusted.hit[t]<original.hit[t])lost++;
            }
            m.put("trainTail",Arrays.asList(end,stop,v,a,b,rescued,lost,delta,lift));
            if(v<64||a<4||b<4||delta<=0||lift<=0){
                m.put("state","NO_HELD_TRAIN_IMPROVEMENT");return null;
            }
            m.put("state","PROPOSED");m.put("child",child.policyHash());return child;
        }
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,CreationBudgetR31 paid,Map<String,Object> stats){
        return fit(c,gen,paid,stats,false);
    }
    private static PolicySpecR27 fit(EvalContextR27 c,int gen,CreationBudgetR31 paid,Map<String,Object> stats,boolean repeat){
        if(stats.get(PREVIOUS)==null||gen<1||c.labels!=c.data.draws||c.split.trainSize()<800)return null;
        Map<?,?> t=row(stats.get(PREVIOUS));PolicySpecR27 p=original(t,c,gen);
        var m=new LinkedHashMap<String,Object>();stats.put(KEY,m);
        m.put("prior",t.get("digest"));m.put("generation",gen);m.put("formal",false);
        m.put("scope","EXPOSED_PARENT_REPAIR_TRAIN_ONLY");m.put("parent",p.policyHash());
        long charge=cost(c,p);m.put("cost",charge);
        if(repeat?paid.spentThisGeneration()<charge:!paid.reserveComparisonR24("I13",charge)){
            m.put("state","BUDGET_WAIT");return null;
        }
        var admission=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                65536L+384L*c.data.size(),()->Thread.currentThread().isInterrupted());
        if(!admission.acquired())throw new MemoryBudgetR31.CapacityWait(admission.reason);
        try(MemoryBudgetR31.Lease lease=admission.lease){
            rejected(c,t,p);
            return build(c,p,m,gen);
        }
    }
    static PolicySpecR27 admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,
                                   int gen,CreationBudgetR31 paid){
        if(!tracks(s)||s.meta.parents.size()!=1||stats.get(KEY)==null||stats.get(PREVIOUS)==null)return null;
        var plan=row(stats.get(KEY));
        if(!"PROPOSED".equals(plan.get("state"))||!s.policyHash().equals(plan.get("child")))return null;
        var cold=new LinkedHashMap<String,Object>();cold.put(PREVIOUS,stats.get(PREVIOUS));
        var again=fit(c,gen,paid,cold,true);
        return again!=null&&s.fullJson().equals(again.fullJson())&&hash(plan).equals(hash(cold.get(KEY)))
                ?original(row(stats.get(PREVIOUS)),c,gen):null;
    }
    private static Map<String,Object> compare(Map<String,Object> stats,EvalContextR27 c,Trace trace){
        var receipt=new LinkedHashMap<String,Object>();receipt.put("formal",false);
        receipt.put("plan",hash(stats.get(KEY)));receipt.put("scope","EXPOSED_SELECT_READOUT_VARIANT");
        if(trace==null){receipt.put("state","NOT_EXECUTED");receipt.put("passed",false);return receipt;}
        var t=row(stats.get(PREVIOUS));
        PolicySpecR27 p=PolicySpecR27.parse((String)t.get("original"));
        Trace base=rejected(c,t,p);
        var x=new PolicyContrastR24(trace,c);var y=new PolicyContrastR24(base,c);
        var pair=new PolicyContrastR24.Pair(trace,base,c);
        boolean ok=evidence(x)&&x.available==y.available&&x.brier<y.brier&&x.logLoss<=y.logLoss
                &&result(x)>=result(y)&&x.hits*(long)y.actions>=y.hits*(long)x.actions&&x.longestLoss<=y.longestLoss;
        receipt.put("base",y.summary());receipt.put("variant",x.summary());receipt.put("paired",pair.summary());
        receipt.put("state",ok?"DEVELOPMENT_REPAIR":"RETIRED_AFTER_COMPARISON");receipt.put("passed",ok);
        return receipt;
    }
    static void measure(Map<String,Object> stats,List<Pending> all,EvalContextR27 c){
        if(stats.get(KEY)==null||!"PROPOSED".equals(row(stats.get(KEY)).get("state")))return;
        Trace trace=null;
        for(Pending p:all)if("BORN".equals(p.state)&&tracks(p.spec)){
            check(trace==null&&p.spec.policyHash().equals(row(stats.get(KEY)).get("child"))&&p.trace!=null);
            trace=p.trace;
        }
        stats.put(PAIR,compare(stats,c,trace));
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,CreationBudgetR31 paid){
        var verdict=row(stats.get(PAIR));check(tracks(p.spec)&&hash(stats.get(KEY)).equals(verdict.get("plan"))
                &&p.spec.policyHash().equals(row(stats.get(KEY)).get("child"))&&Boolean.FALSE.equals(verdict.get("formal")));
        if(!Boolean.TRUE.equals(verdict.get("passed")))return OP+":NO_CALIBRATED_GAIN";
        check(admitted(stats,p.spec,c,gen,paid)!=null);
        var fresh=FormulaExecutionR24.evaluate(c,p.spec);check(fresh.tau==p.tau);
        if(p.trace!=null){
            var a=FormulaExecutionR24.measure(c,p.spec,gen,p.trace);
            var b=FormulaExecutionR24.measure(c,p.spec,gen,fresh.trace);
            check(a!=null&&b!=null&&a.proof.equals(b.proof));
        }
        check(hash(verdict).equals(hash(compare(stats,c,fresh.trace))));
        return null;
    }
    private ConfidenceRepairR24(){}
}
