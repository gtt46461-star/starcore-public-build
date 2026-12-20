package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/** One bounded discovery, paid and linked to an actual same-generation proposal.
 * No growth operation can itself register an asset, advance a future counter,
 * or touch the formal gate. A failed topology affects the next search only. */
final class JointStudyR24 {
    static final String OP="R24_JOINT_RANK", KEY="jointRanksR24", PAIR="jointComparisonR24",
            NEXT="jointFeedbackR24",PREVIOUS="jointPriorR24",VERSION="R24_TRAIN_RANK_GRAPH_1";
    private static final int MIN=640;
    private static String sha(Object o){return StatsR27.sha256(JsonR27.write(o));}
    private static void check(boolean ok){if(!ok)throw new IllegalStateException("R24_JOINT_STUDY");}
    private static Map<?,?> evidence(Object x){check(x instanceof Map);return (Map<?,?>)x;}
    private static int integer(Object x){
        check(x instanceof Number&&((Number)x).doubleValue()==((Number)x).intValue());
        return ((Number)x).intValue();
    }
    private static int excluded(Object prior,EvalContextR27 c,int g){
        if(prior==null)return -1;
        Map<?,?> row=evidence(prior);
        Map<Object,Object> body=new LinkedHashMap<>(row);Object digest=body.remove("digest");
        int excluded=integer(row.get("excluded"));
        check(sha(body).equals(digest)&&VERSION.equals(row.get("version"))&&Boolean.FALSE.equals(row.get("formal"))
                &&excluded>=-1&&excluded<JointGraphR24.FAMILIES&&integer(row.get("generation"))==g-1
                &&c.data.datasetHash.equals(row.get("dataset"))&&c.split.describe().equals(row.get("split")));
        return excluded;
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int generation){
        Object item=stats.get(NEXT);if(item==null)return null;
        Map<?,?> m=evidence(item);
        if(!c.data.datasetHash.equals(m.get("dataset"))||!c.split.describe().equals(m.get("split")))return null;
        excluded(m,c,generation);
        check(sha(stats.get(PAIR)).equals(m.get("verdict")));
        return item;
    }
    static long cost(EvalContextR27 c){
        // Includes fitting, admission reconstruction, all TRAIN tail controls,
        // SELECT controls, independent positive re-read and chronology.
        long n=c.split.trainTo,end=c.split.selectTo;
        long search=JointGraphR24.MAX_INPUTS*4096L*n+
                (JointGraphR24.MAX_INPUTS+JointGraphR24.MAX_PROBES)*300L*Math.min(n,JointGraphR24.MAX_ROWS);
        return 3L*search+(12*n+8*end)*(RankTableR24.WORK+512L)
                +2L*ChronologyControlR24.units(c.split.selectSize());
    }
    private static PolicySpecR27[] controls(PolicySpecR27 s){
        Node first=s.ast.kids[0],other=s.ast.kids[1];
        return new PolicySpecR27[]{
                s.withAst(first,s.meta),s.withAst(other,s.meta),
                s.withAst(op("add",op("zscore",first),op("zscore",other)),s.meta)};
    }
    private static Map<String,Object> tail(EvalContextR27 c,PolicySpecR27 child,int start,int stop){
        var result=new LinkedHashMap<String,Object>();
        double[] work=new double[10*start];
        Trace trace=RankRepairR24.run(c,child,start,stop,work);
        result.put("from",start);result.put("to",stop);result.put("temperature",trace.temperature);
        List<Object> rows=new ArrayList<>();boolean pass=true;
        for(PolicySpecR27 arm:controls(child)){
            Trace other=RankRepairR24.run(c,arm,start,stop,work);
            RankRepairR24.Counts k=new RankRepairR24.Counts();
            for(int t=start;t<stop;t++){
                if(!RankRepairR24.known(c.data,t,stop)){k.scheduled++;continue;}
                k.see(trace,other,t);
            }
            var r=k.record();r.put("control",arm.policyHash());r.put("temperature",other.temperature);
            boolean ok=k.eligible()&&k.raised>k.dropped&&100*k.hits>=35*k.own;
            r.put("cleared",ok);rows.add(r);pass&=ok;
        }
        result.put("comparisons",rows);result.put("cleared",pass);
        return result;
    }
    static PolicySpecR27 propose(EvalContextR27 c,PolicySpecR27 p,int generation,int depth,
                                 CreationBudgetR31 budget,Map<String,Object> stats){
        return fit(c,p,generation,depth,budget,stats,false);
    }
    private static PolicySpecR27 fit(EvalContextR27 c,PolicySpecR27 p,int generation,int depth,
                                      CreationBudgetR31 budget,Map<String,Object> stats,boolean reread){
        if(p==null||p.meta==null||!"R24_STREAM".equals(p.meta.operator)||p.meta.generation!=generation
                ||!p.meta.parents.isEmpty()||p.meta.seed<0||p.lr!=0||p.forget!=0
                ||!ScoreCalendarR24.quantile(p)||depth<4||p.ast.depth()+1>depth
                ||c.labels!=c.data.draws||c.split.trainSize()<MIN||!BirthGateR27.candidateContract(p).ok)return null;
        Object prior=stats.get(PREVIOUS);
        int avoid=excluded(prior,c,generation);
        int end=c.split.trainTo,until=end-Math.min(512,c.split.trainSize()/4);
        Map<String,Object> m=new LinkedHashMap<>();
        stats.put(KEY,m);
        m.put("version",VERSION);m.put("kernel",RankTableR24.ABI);m.put("formal",false);
        m.put("role","EXPLORATORY_TRAIN_ONLY");m.put("dataset",c.data.datasetHash);
        m.put("generation",generation);m.put("parent",p.policyHash());m.put("units",cost(c));
        m.put("prior",prior==null?null:evidence(prior).get("digest"));
        if(reread?budget.spentThisGeneration()<cost(c):!budget.reserveComparisonR24(p.meta.idea,cost(c))){
            m.put("state","BUDGET_WAIT");return null;
        }
        long bytes=JointGraphR24.bytes(until-c.split.trainFrom)+256L*c.data.size()+65536;
        var admission=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,bytes,
                ()->Thread.currentThread().isInterrupted());
        if(!admission.acquired())throw new MemoryBudgetR31.CapacityWait(admission.reason);
        try(MemoryBudgetR31.Lease lease=admission.lease){
            Node tree=JointGraphR24.derive(c,p,until,depth,avoid,m);
            if(tree==null){
                m.put("state",m.getOrDefault("unavailable","NO_REPEATED_CONDITIONAL_EFFECT"));
                return null;
            }
            PolicySpecR27 s=p.withAst(tree,IdeaFamilyR27.meta(p.meta.idea,OP,generation,p.meta.seed,
                    "按三段历史的联合排名残差生成 "+tree+"，在留出的训练尾段与两个单项及直接相加对照",p.policyHash()));
            if(!BirthGateR27.fitsR24(tree,depth)||!BirthGateR27.candidateContract(s).ok
                    ||!new FormulaMechanismR24(s).substantive||RouteGuardR24.reject(tree)!=null){
                m.put("state","CONTRACT");return null;
            }
            for(PolicySpecR27 arm:controls(s))if(!BirthGateR27.candidateContract(arm).ok){
                m.put("state","CONTROL_CONTRACT");return null;
            }
            m.put("child",s.policyHash());m.put("tail",tail(c,s,until,end));
            // Retain the experiment and all failed outcomes for diagnosis.
            // Neither this check nor a high development rate advances eligibility.
            m.put("state","PROPOSED");
            return s;
        }
    }
    static boolean tracks(PolicySpecR27 s){return s!=null&&s.meta!=null&&OP.equals(s.meta.operator);}
    static PolicySpecR27 admitted(Map<String,Object> stats,PolicySpecR27 child,List<Pending> seen,
                                  EvalContextR27 c,int gen,int depth,CreationBudgetR31 budget){
        if(!tracks(child)||child.meta.parents.size()!=1||!(stats.get(KEY) instanceof Map))return null;
        Map<?,?> plan=evidence(stats.get(KEY));
        if(!child.policyHash().equals(plan.get("child"))||!"PROPOSED".equals(plan.get("state")))return null;
        for(Pending p:seen){
            if(!"BORN".equals(p.state)||p.spec==null||!p.spec.policyHash().equals(child.meta.parents.get(0)))continue;
            var exact=new LinkedHashMap<String,Object>();exact.put(PREVIOUS,stats.get(PREVIOUS));
            var replay=fit(c,p.spec,gen,depth,budget,exact,true);
            if(replay!=null&&child.fullJson().equals(replay.fullJson())&&sha(plan).equals(sha(exact.get(KEY))))return p.spec;
        }
        return null;
    }
    private static Pending find(List<Pending> submitted,Object id,boolean joint){
        Pending chosen=null;
        for(Pending p:submitted){
            if(!"BORN".equals(p.state)||p.spec==null||p.spec.meta==null||!p.spec.policyHash().equals(id))continue;
            if(joint?!tracks(p.spec):!"R24_STREAM".equals(p.spec.meta.operator))continue;
            check(chosen==null);chosen=p;
        }
        return chosen;
    }
    private static Map<String,Object> compare(EvalContextR27 c,Map<?,?> plan,Pending p,Pending baseline){
        var record=new LinkedHashMap<String,Object>();
        record.put("plan",sha(plan));record.put("formal",false);record.put("passed",false);
        if(p==null||baseline==null){record.put("state","NO_ADMITTED_PAIR");return record;}
        check(p.trace!=null&&baseline.trace!=null&&p.spec.meta.parents.equals(
                Collections.singletonList(baseline.spec.policyHash())));
        PolicyContrastR24 full=new PolicyContrastR24(p.trace,c);
        record.put("full",full.summary());record.put("child",p.spec.policyHash());
        List<Object> contrasts=new ArrayList<>();
        boolean pass=Boolean.TRUE.equals(evidence(plan.get("tail")).get("cleared"));
        pass&=full.actions>0&&100L*full.hits>=35L*full.actions;
        int index=0;
        for(PolicySpecR27 arm:controls(p.spec)){
            CooperativeContinuationR26.poll();
            if(index==0)check(arm.policyHash().equals(baseline.spec.policyHash()));
            Trace t=index++==0?baseline.trace:FormulaExecutionR24.evaluate(c,arm).trace;
            var other=new PolicyContrastR24(t,c);
            var pair=new PolicyContrastR24.Pair(p.trace,t,c);
            var row=new LinkedHashMap<String,Object>();
            row.put("policy",arm.policyHash());row.put("summary",other.summary());row.put("paired",pair.summary());
            boolean ok=PermutationSearchR24.advantage(full,other,pair)&&full.longestLoss<=other.longestLoss
                    &&full.hits*(long)other.actions>other.hits*(long)full.actions;
            row.put("better",ok);contrasts.add(row);pass&=ok;
        }
        record.put("controls",contrasts);
        long trials=(1L+p.spec.meta.generation)*(JointGraphR24.MAX_PROBES+JointGraphR24.MAX_INPUTS);
        var chronological=ChronologyControlR24.run(c,p.trace,trials);
        record.put("calendar",chronological.audit);pass&=chronological.passed();
        record.put("passed",pass);record.put("state",pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
        return record;
    }
    static void measure(Map<String,Object> stats,List<Pending> proposals,EvalContextR27 c){
        if(!stats.containsKey(KEY))return;
        Map<?,?> m=evidence(stats.get(KEY));
        if(!"PROPOSED".equals(m.get("state")))return;
        stats.put(PAIR,compare(c,m,find(proposals,m.get("child"),true),find(proposals,m.get("parent"),false)));
    }
    static String inspect(Map<String,Object> stats,List<Pending> submitted,Pending child,EvalContextR27 c,
                          int generation,int depth,CreationBudgetR31 paid){
        Map<?,?> m=evidence(stats.get(KEY)),r=evidence(stats.get(PAIR));
        check(tracks(child.spec)&&child.spec.policyHash().equals(m.get("child"))&&sha(m).equals(r.get("plan"))
                &&c.data.datasetHash.equals(m.get("dataset"))&&integer(m.get("generation"))==generation
                &&Boolean.FALSE.equals(m.get("formal"))&&Boolean.FALSE.equals(r.get("formal")));
        if(!Boolean.TRUE.equals(r.get("passed")))return "R24_JOINT_RANK:NO_VALIDATED_GAIN";
        Pending parent=find(submitted,m.get("parent"),false);check(parent!=null);
        check(admitted(stats,child.spec,Collections.singletonList(parent),c,generation,depth,paid)!=null);
        List<Pending> reopened=new ArrayList<>();
        for(Pending old:Arrays.asList(parent,child)){
            var expected=FormulaExecutionR24.evaluate(c,old.spec);
            check(old.tau==expected.tau);
            // Transient traces are absent after a cold resume. Independently
            // replay both arms and compare the entire committed verdict below.
            var now=FormulaExecutionR24.measure(c,old.spec,generation,expected.trace);
            check(now!=null);
            if(old.trace!=null){
                var before=FormulaExecutionR24.measure(c,old.spec,generation,old.trace);
                check(before!=null&&before.proof.equals(now.proof));
            }
            Pending fresh=new Pending();fresh.state="BORN";fresh.spec=old.spec;fresh.trace=expected.trace;
            reopened.add(fresh);
        }
        check(sha(compare(c,m,reopened.get(1),reopened.get(0))).equals(sha(r)));
        return null;
    }
    static void finish(Map<String,Object> stats,List<EvolutionLoopR27.Member> survivors,
                       EvalContextR27 c,int generation){
        if(!stats.containsKey(PAIR))return;
        Map<?,?> m=evidence(stats.get(KEY)),r=evidence(stats.get(PAIR));
        check(sha(m).equals(r.get("plan"))&&generation==integer(m.get("generation")));
        boolean kept=false;
        for(var member:survivors)
            if(tracks(member.spec)&&member.hash().equals(m.get("child"))&&member.spec.meta.generation==generation)
                kept=true;
        boolean improved=kept&&Boolean.TRUE.equals(r.get("passed"));
        int excluded=improved?-1:integer(m.get("choice"));
        var next=new LinkedHashMap<String,Object>();
        next.put("version",VERSION);next.put("generation",generation);next.put("dataset",c.data.datasetHash);
        next.put("split",c.split.describe());next.put("formal",false);next.put("verdict",sha(r));
        next.put("previous",m.get("child"));next.put("survived",kept);next.put("improved",improved);
        next.put("excluded",excluded);next.put("digest",sha(next));stats.put(NEXT,next);
    }
    private JointStudyR24(){}
}
