package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.ArrivalFitnessR24.*;

/** A retired formula supplies coordinates, never a transferable result.
 * Fit temperatures on a prefix, compare distinct subgraphs on the next
 * two adjacent intervals, freeze the choice and veto it on the TRAIN tail.
 * Only that choice may consume a discretionary slot or exposed SELECT.
 */
final class ArrivalStudyR24 {
    static final String OP="R24_CONDITIONAL_PATH", CLOCK="M_WINDOW_REOPEN_R24",
            KEY="arrivalSearchR24",PAIR="arrivalComparisonR24";
    private static final String[] ORIGINS={EpisodeStudyR24.PREVIOUS,ConfidenceRepairR24.PREVIOUS};
    static boolean tracks(PolicySpecR27 s){
        return s!=null&&s.meta!=null&&(OP.equals(s.meta.operator)||CLOCK.equals(s.meta.operator));
    }
    private static boolean episode(String k){return EpisodeStudyR24.PREVIOUS.equals(k);}
    private static String hash(Object o){return StatsR27.sha256(JsonR27.write(o));}
    private static void check(boolean b){if(!b)throw new IllegalStateException("R24_ARRIVAL_BINDING");}
    private static Map<?,?> row(Object r){check(r instanceof Map);return (Map<?,?>)r;}
    private static PolicySpecR27 original(String k,Map<?,?> item,EvalContextR27 c,int gen){
        check(episode(k)||ConfidenceRepairR24.PREVIOUS.equals(k));
        return episode(k)?EpisodeStudyR24.original(item,c,gen):ConfidenceRepairR24.original(item,c,gen);
    }
    private static Trace reopen(String k,Map<?,?> q,PolicySpecR27 p,EvalContextR27 c){
        return episode(k)?EpisodeStudyR24.reopen(c,p,q):ConfidenceRepairR24.rejected(c,q,p);
    }
    private static PolicySpecR27 trial(PolicySpecR27 p,PolicyAstR27.Node n,double tau,int gen){
        boolean path=false;
        for(var k:PolicyAstR27.nodes(n))if(ArrivalPathR24.PATH.equals(k.op))path=true;
        return new PolicySpecR27(n,p.position,p.rule,p.program,p.threshold,p.rate,tau,false,p.lr,p.forget,
                IdeaFamilyR27.meta(p.meta.idea,path?OP:CLOCK,gen,p.meta.seed,
                        path?"按已到达的来源和目标转移矩阵计算缺失状态的条件分布":"按实际到达时间恢复窗口，沿用原策略族",
                        p.policyHash()));
    }
    static long cost(EvalContextR27 c,PolicySpecR27 parent,List<PolicyAstR27.Node> options){
        long base=CreationBudgetR31.costUnits(parent,1)+4096,total=base,max=base;
        for(var n:options){
            long per=CreationBudgetR31.costUnits(parent.withAst(n,parent.meta),1)+4096;
            total+=per;max=Math.max(max,per);
        }
        return (3*total+6*max)*c.split.trainTo+(10*base+5*max)*c.split.selectTo
                +2L*ChronologyControlR24.units(c.split.selectSize());
    }
    private static Trace trace(EvalContextR27 c,PolicySpecR27 original,int fit,int until){
        try(var scores=c.borrowScoresR24(original,until)){
            double tau=RankRepairR24.scale(original,c,scores,fit,new double[fit*10]);
            return ReplayEvaluatorR27.runScopedR31(original,scores,c.data,c.labels,tau,c.split.trainFrom,until);
        }
    }
    // Keep the official TRAIN/SELECT/CONFIRM boundaries. Only distribute
    // the inner fit, design and veto periods according to the receipt clock.
    // Count metadata, never hits, labels, action masks or fitted values.
    // No missing interval is removed from scoring between the boundaries.
    static int[] cuts(ReplayDatasetR27 d,int start,int end){
        if(start<0||end>d.size()||start>=end)throw new IllegalArgumentException("R24_ARRIVAL_CUTS");
        int n=0;
        for(int i=start;i<end;i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            if(d.causal.depth(i)>0)n++;
        }
        if(n<384)return null;
        int veto=n-Math.min(512,n/4),fit=veto/2,mid=(fit+veto)/2;
        int[] out={start,-1,-1,-1,end,n};int count=0;
        for(int i=start;i<end;i++){
            if(d.causal.depth(i)==0)continue;
            count++;
            if(count==fit)out[1]=i+1;
            if(count==mid)out[2]=i+1;
            if(count==veto)out[3]=i+1;
        }
        for(int i=1;i<5;i++)if(out[i]<=out[i-1])throw new IllegalStateException("R24_ARRIVAL_ORDER");
        return out;
    }
    private static PolicySpecR27 fit(EvalContextR27 c,PolicySpecR27 p,List<PolicyAstR27.Node> options,int gen,
                                     Map<String,Object> plan){
        int[] bounds=cuts(c.data,c.split.trainFrom,c.split.trainTo);
        if(bounds==null){plan.put("state","TOO_FEW_VISIBLE_PREFIXES");return null;}
        int fit=bounds[1],mid=bounds[2],tail=bounds[3],stop=bounds[4];
        plan.put("visiblePrefixes",bounds[5]);
        plan.put("bounds",Arrays.asList(c.split.trainFrom,fit,mid,tail,stop));
        Trace old=trace(c,p,fit,tail);
        List<Object> tried=new ArrayList<>();
        plan.put("trials",tried);plan.put("referenceScale",old.temperature);
        double best=Double.NEGATIVE_INFINITY;PolicySpecR27 choice=null;
        for(var n:options){
            CooperativeContinuationR26.poll();
            Trace result=trace(c,p.withAst(n,p.meta),fit,tail);
            var entry=new LinkedHashMap<String,Object>();tried.add(entry);
            entry.put("expression",n.toString());entry.put("scale",result.temperature);
            if(!(result.temperature>=.05&&result.temperature<=20)){entry.put("state","SCALE");continue;}
            var s=trial(p,n,result.temperature,gen);
            boolean qualifiedShape=CLOCK.equals(s.meta.operator)?
                    !p.ast.equals(n)&&new FormulaMechanismR24(p).strategy.equals(new FormulaMechanismR24(s).strategy):
                    FormulaIdentityR341.graphChangeR24(p,s);
            if(!BirthGateR27.candidateContract(s).ok||!qualifiedShape){
                entry.put("state","CONTRACT");continue;
            }
            var earlier=range(c,old,result,fit,mid,tail);
            var later=range(c,old,result,mid,tail,tail);
            entry.put("earlier",earlier.summary());entry.put("later",later.summary());
            if(!earlier.adequate()||!later.adequate()){
                entry.put("state","NO_PAIRED_SUPPORT");continue;
            }
            double value=Math.min(earlier.value(),later.value());
            entry.put("policy",s.policyHash());entry.put("lowerQuality",value);
            entry.put("state","MEASURED");
            if(choice==null||value>best||value==best&&s.policyHash().compareTo(choice.policyHash())<0){
                choice=s;best=value;
            }
        }
        if(choice==null){plan.put("state","NO_PAIRED_SUPPORT");return null;}
        // The choice above cannot be changed after opening the third interval.
        var prior=trace(c,p,fit,stop);var winner=trace(c,choice,fit,stop);
        check(prior.temperature==old.temperature&&winner.temperature==choice.temperature);
        Fold held=range(c,prior,winner,tail,stop,stop);
        plan.put("child",choice.policyHash());plan.put("tail",held.summary());
        plan.put("trainGain",best>0&&held.stronger());
        // Retain a negative diagnostic. It cannot survive inspect() or
        // consume a confirmation, even when an exposed slice later wins.
        plan.put("state","PROPOSED");
        return choice;
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,Map<String,Object> stats){
        return build(c,gen,depth,paid,stats,false);
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                       Map<String,Object> stats,boolean replay){
        if(gen<1||c.labels!=c.data.draws||c.split.trainSize()<800||!ScoreCalendarR24.delayedTrain(c))return null;
        var plan=new LinkedHashMap<String,Object>();stats.put(KEY,plan);
        plan.put("abi",ArrivalPathR24.ABI);plan.put("generation",gen);
        plan.put("scope","EXPOSED_CLOCK_TRANSFER");plan.put("formal",false);
        for(String k:ORIGINS){
            if(stats.get(k)==null)continue;
            Map<?,?> ticket=row(stats.get(k));var p=original(k,ticket,c,gen);
            if(!ScoreCalendarR24.uses(p))continue;
            var options=ArrivalGraphR24.designs(p.ast,depth);
            if(options.isEmpty())continue;
            plan.put("parent",p.policyHash());plan.put("source",k);plan.put("digest",ticket.get("digest"));
            long charge=cost(c,p,options);plan.put("cost",charge);
            if(replay?paid.spentThisGeneration()<charge:!paid.reserveComparisonR24(p.meta.idea,charge)){
                plan.put("state","BUDGET_WAIT");return null;
            }
            var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                    512L*1024+384L*c.data.size(),()->Thread.currentThread().isInterrupted());
            if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
            try(MemoryBudgetR31.Lease lease=request.lease){
                reopen(k,ticket,p,c);
                return fit(c,p,options,gen,plan);
            }
        }
        plan.put("state","NO_CLOCK_QUESTION");
        return null;
    }
    static PolicySpecR27 admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,int gen,int depth,
                                   CreationBudgetR31 paid){
        if(!tracks(s)||s.meta.parents.size()!=1||stats.get(KEY)==null)return null;
        var plan=row(stats.get(KEY));
        if(!"PROPOSED".equals(plan.get("state"))||!s.policyHash().equals(plan.get("child")))return null;
        var cold=new LinkedHashMap<String,Object>();
        for(String k:ORIGINS)if(stats.get(k)!=null)cold.put(k,stats.get(k));
        var again=build(c,gen,depth,paid,cold,true);
        if(again==null||!s.fullJson().equals(again.fullJson())||!hash(plan).equals(hash(cold.get(KEY))))return null;
        String source=(String)plan.get("source");
        return original(source,row(stats.get(source)),c,gen);
    }
    static Map<String,Object> compare(Map<String,Object> stats,EvalContextR27 c,PolicySpecR27 s,Trace tr){
        var verdict=new LinkedHashMap<String,Object>();var plan=row(stats.get(KEY));
        verdict.put("plan",hash(plan));verdict.put("formal",false);
        verdict.put("scope","EXPOSED_CLOCK_TRANSFER");
        if(tr==null){verdict.put("state","NOT_EXECUTED");verdict.put("passed",false);return verdict;}
        check(tracks(s)&&s.policyHash().equals(plan.get("child")));
        String k=(String)plan.get("source");
        Map<?,?> q=row(stats.get(k));
        var p=original(k,q,c,s.meta.generation);
        var full=new PolicyContrastR24(tr,c);verdict.put("full",full.summary());
        boolean pass=Boolean.TRUE.equals(plan.get("trainGain"))&&full.actions>0
                &&100L*full.hits>=35L*full.actions&&full.longestLoss<=CertificateGateR27.MAX_LOSS_STREAK;
        var controls=new ArrayList<Object>();
        for(int i=0;i<2;i++){
            var ref=i==0?reopen(k,q,p,c):c.selectTrace(p,s.temperature);
            var arm=new PolicyContrastR24(ref,c);var pair=new PolicyContrastR24.Pair(tr,ref,c);
            var common=range(c,ref,tr,c.split.selectFrom,c.split.selectTo,c.split.selectTo);
            boolean better=PermutationSearchR24.advantage(full,arm,pair)&&common.stronger();
            var m=new LinkedHashMap<String,Object>();
            m.put("control",i==0?"RETIRED_PARENT":"REMOVE_ARRIVAL_GRAPH");m.put("tau",ref.temperature);
            m.put("paired",pair.summary());m.put("quality",common.summary());m.put("improved",better);
            controls.add(m);pass&=better;
        }
        long tests=((List<?>)plan.get("trials")).size()*(1L+s.meta.generation);
        var chronology=ChronologyControlR24.run(c,tr,tests);
        verdict.put("controls",controls);verdict.put("calendar",chronology.audit);pass&=chronology.passed();
        verdict.put("passed",pass);verdict.put("state",pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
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
    private ArrivalStudyR24(){}
}
