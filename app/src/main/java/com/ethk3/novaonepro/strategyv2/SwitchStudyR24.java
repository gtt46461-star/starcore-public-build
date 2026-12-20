package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.*;

/**
 * A survivor can suggest a conditional repair. A gain in TRAIN alone
 * earns no reproduction. Its old SELECT participation remains exposed.
 * Failed pairings rotate out of the search for up to eight generations.
 * A survivor may itself become the left arm of the next search, subject
 * to the same depth, credit, evidence and admission requirements.
 */
final class SwitchStudyR24 {
    static final String OP="R24_SWITCH_REPAIR", KEY="switchSearchR24", PAIR="switchContrastR24",
            PREVIOUS="switchPriorR24", NEXT="switchFeedbackR24";
    static final int HISTORY=8;
    private static String hash(Object m){return StatsR27.sha256(JsonR27.write(m));}
    private static void require(boolean pass){if(!pass)throw new IllegalStateException("R24_SWITCH_STUDY");}
    private static Map<?,?> map(Object o){require(o instanceof Map);return (Map<?,?>)o;}
    private static boolean number(Object x,long n){
        return x instanceof Number&&((Number)x).longValue()==n&&((Number)x).doubleValue()==n;
    }
    static boolean tracks(PolicySpecR27 s){return s!=null&&s.meta!=null&&OP.equals(s.meta.operator);}
    private static Set<String> skipped(Object prior,EvalContextR27 c,int generation){
        Set<String> block=new LinkedHashSet<>();
        if(prior==null)return block;
        Map<?,?> past=map(prior);
        var body=new LinkedHashMap<Object,Object>(past);
        Object seal=body.remove("digest");
        require(hash(body).equals(seal)&&SwitchTreeR24.ABI.equals(past.get("kernel"))
                &&number(past.get("generation"),generation-1)&&c.data.datasetHash.equals(past.get("dataset"))
                &&c.split.describe().equals(past.get("split"))&&Boolean.FALSE.equals(past.get("formal"))
                &&past.get("skip") instanceof List);
        for(Object obj:(List<?>)past.get("skip"))
            require(obj instanceof String&&((String)obj).matches("[a-f0-9]{64}")&&block.add((String)obj));
        require(block.size()<=HISTORY);
        return block;
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int generation){
        Object item=stats.get(NEXT);
        if(item==null)return null;
        Map<?,?> past=map(item);
        if(!c.data.datasetHash.equals(past.get("dataset"))||!c.split.describe().equals(past.get("split")))return null;
        skipped(item,c,generation);
        require(hash(stats.get(KEY)).equals(past.get("search"))&&hash(stats.get(PAIR)).equals(past.get("result")));
        return item;
    }
    private static PolicySpecR27 choose(List<Member> pool,int generation,int depth,Object prior){
        String avoid=prior==null?"":String.valueOf(map(prior).get("rotate"));
        List<PolicySpecR27> options=new ArrayList<>();
        for(Member item:pool){
            CooperativeContinuationR26.poll();
            PolicySpecR27 s=item.spec;
            if(s==null||s.meta==null||s.meta.generation>=generation||s.ast.depth()>=depth
                    ||!SwitchGraphR24.open(s.ast)||!BirthGateR27.candidateContract(s).ok
                    ||!new FormulaMechanismR24(s).substantive)continue;
            // Only the live child can reproduce a trained switch. A derived
            // program containing a copied subtree is not a success receipt.
            if(SwitchTreeR24.present(s.ast)&&!tracks(s))continue;
            options.add(s);
        }
        if(options.isEmpty())return null;
        int first=(generation-1)%options.size();
        for(int i=0;i<options.size();i++){
            PolicySpecR27 s=options.get((first+i)%options.size());
            if(!avoid.equals(s.policyHash()))return s;
        }
        return options.get(first);
    }
    static long cost(EvalContextR27 c,PolicySpecR27 parent){
        long n=c.split.trainTo,to=c.split.selectTo;
        long base=CreationBudgetR31.costUnits(parent,1);
        // Search, independent admissions and positive cold revalidation.
        // Join operands can occur up to twice. Charge both replay arms.
        long search=3L*n*(base+SwitchGraphR24.MAX_TRIALS*(512L+4L*BirthGateR27.MAX_NODES));
        return search+(12L*n+8L*to)*(base+SwitchTreeR24.WORK+512L)
                +2L*ChronologyControlR24.units(c.split.selectSize());
    }
    static PolicySpecR27 propose(EvalContextR27 c,List<Member> pool,int gen,int depth,
                                 CreationBudgetR31 paid,Map<String,Object> stats){
        return fit(c,pool,gen,depth,paid,stats,false);
    }
    private static PolicySpecR27 fit(EvalContextR27 c,List<Member> pool,int gen,int depth,
                                     CreationBudgetR31 paid,Map<String,Object> stats,boolean reread){
        if(gen<1||depth<3||c.split.trainSize()<640||c.split.selectSize()<200||c.labels!=c.data.draws)return null;
        Object prior=stats.get(PREVIOUS);
        var avoid=skipped(prior,c,gen);
        PolicySpecR27 p=choose(pool,gen,depth,prior);
        if(p==null)return null;
        Map<String,Object> log=new LinkedHashMap<>();stats.put(KEY,log);
        log.put("kernel",SwitchTreeR24.ABI);log.put("dataset",c.data.datasetHash);log.put("split",c.split.describe());
        log.put("generation",gen);log.put("parent",p.policyHash());log.put("formal",false);
        log.put("scope","EXPOSED_SURVIVOR_TRAIN_GRAPH");log.put("prior",prior==null?null:map(prior).get("digest"));
        long units=cost(c,p);log.put("units",units);
        if(reread?paid.spentThisGeneration()<units:!paid.reserveComparisonR24(p.meta.idea,units)){
            log.put("state","BUDGET_WAIT");return null;
        }
        int cut=c.split.trainTo-Math.min(512,c.split.trainSize()/4);
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                512L*1024+256L*c.data.size(),()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease){
            var tree=SwitchGraphR24.derive(c,p,cut,depth,avoid,log);
            if(tree==null){log.put("state","NO_REPEATED_REVERSAL");return null;}
            // Preserve the exact old clock when comparing arms. New
            // selectors enter via the independent selector operator.
            PolicySpecR27 s=p.withAst(tree,IdeaFamilyR27.meta(p.meta.idea,OP,gen,p.meta.seed,
                    "按两段已知开奖拆解父图并学习互补分支，逐期结算后更新切换树 "+tree,p.policyHash()));
            if(!BirthGateR27.candidateContract(s).ok||!BirthGateR27.fitsR24(tree,depth)
                    ||!FormulaIdentityR341.graphChangeR24(p,s)){
                log.put("state","INVALID_PROGRAM");return null;
            }
            log.put("child",s.policyHash());log.put("tail",SwitchContrastR24.tail(c,s,cut));
            log.put("state","PROPOSED");return s;
        }
    }
    static boolean admitted(Map<String,Object> stats,List<Member> pool,PolicySpecR27 s,EvalContextR27 c,
                            int gen,int depth,CreationBudgetR31 paid){
        if(!tracks(s)||s.meta.parents.size()!=1||!(stats.get(KEY) instanceof Map))return false;
        Map<?,?> plan=map(stats.get(KEY));
        if(!s.policyHash().equals(plan.get("child"))||!"PROPOSED".equals(plan.get("state")))return false;
        var again=new LinkedHashMap<String,Object>();again.put(PREVIOUS,stats.get(PREVIOUS));
        var fresh=fit(c,pool,gen,depth,paid,again,true);
        return fresh!=null&&fresh.fullJson().equals(s.fullJson())&&hash(again.get(KEY)).equals(hash(plan));
    }
    static void measure(Map<String,Object> stats,List<Pending> all,EvalContextR27 c){
        if(!stats.containsKey(KEY))return;
        Map<?,?> plan=map(stats.get(KEY));
        if(!"PROPOSED".equals(plan.get("state")))return;
        Pending found=null;
        for(Pending p:all)if("BORN".equals(p.state)&&tracks(p.spec)&&p.spec.policyHash().equals(plan.get("child"))){
            require(found==null);found=p;
        }
        stats.put(PAIR,SwitchContrastR24.compare(c,plan,found));
    }
    static String inspect(Map<String,Object> stats,List<Member> pool,Pending p,EvalContextR27 c,
                          int gen,int depth,CreationBudgetR31 paid){
        Map<?,?> plan=map(stats.get(KEY)),verdict=map(stats.get(PAIR));
        require(tracks(p.spec)&&hash(plan).equals(verdict.get("plan"))&&number(plan.get("generation"),gen)
                &&c.data.datasetHash.equals(plan.get("dataset"))&&p.spec.policyHash().equals(plan.get("child"))
                &&Boolean.FALSE.equals(plan.get("formal"))&&Boolean.FALSE.equals(verdict.get("formal")));
        if(!Boolean.TRUE.equals(verdict.get("passed")))return OP+":NO_VALIDATED_GAIN";
        require(admitted(stats,pool,p.spec,c,gen,depth,paid));
        var actual=FormulaExecutionR24.evaluate(c,p.spec);
        var receipt=FormulaExecutionR24.measure(c,p.spec,gen,actual.trace);
        require(p.tau==actual.tau&&receipt!=null);
        if(p.trace!=null){
            var opened=FormulaExecutionR24.measure(c,p.spec,gen,p.trace);
            require(opened!=null&&opened.proof.equals(receipt.proof));
        }
        Pending fresh=new Pending();fresh.state="BORN";fresh.spec=p.spec;fresh.trace=actual.trace;
        require(hash(verdict).equals(hash(SwitchContrastR24.compare(c,plan,fresh))));
        return null;
    }
    static void finish(Map<String,Object> stats,List<Member> survivors,EvalContextR27 c,int gen){
        if(!stats.containsKey(KEY))return;
        Map<?,?> plan=map(stats.get(KEY));
        require(number(plan.get("generation"),gen)&&Boolean.FALSE.equals(plan.get("formal")));
        Set<String> skip=skipped(stats.get(PREVIOUS),c,gen);
        boolean kept=false;
        if("PROPOSED".equals(plan.get("state"))){
            Map<?,?> verdict=map(stats.get(PAIR));require(hash(plan).equals(verdict.get("plan")));
            for(Member item:survivors)if(tracks(item.spec)&&item.spec.meta.generation==gen
                    &&item.hash().equals(plan.get("child")))kept=true;
            require(!kept||Boolean.TRUE.equals(verdict.get("passed")));
            // A survivor can still reproduce as a new left graph. Never
            // spend another round on its identical, unordered pair.
            skip.add((String)plan.get("pairKey"));
        }
        if(skip.size()>HISTORY)skip.remove(skip.iterator().next());
        Map<String,Object> next=new LinkedHashMap<>();
        next.put("kernel",SwitchTreeR24.ABI);next.put("generation",gen);next.put("dataset",c.data.datasetHash);
        next.put("split",c.split.describe());next.put("formal",false);next.put("skip",new ArrayList<>(skip));
        next.put("survived",kept);next.put("rotate",kept?null:plan.get("parent"));
        next.put("search",hash(plan));next.put("result",hash(stats.get(PAIR)));next.put("digest",hash(next));
        stats.put(NEXT,next);
    }
    private SwitchStudyR24(){}
}
