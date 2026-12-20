package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.TrajectoryTreeR24.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryInductionR24.*;

/** Paid, restartable discovery. A train failure can be investigated on
 * exposed rows, but it is an unconditional veto on advancement. */
final class TrajectoryStudyR24 {
    static final String OP="R24_TRAJECTORY_DISCOVERY",KEY="trajectorySearchR24",PAIR="trajectoryContrastR24",
            PREVIOUS="priorTrajectoryR24",NEXT="trajectoryFeedbackR24";
    private static final long EACH=(1L<<20)-1;
    private static final Cut[] CONTROLS={Cut.SOURCE_ONLY,Cut.NO_DELAY,Cut.ONE_HORIZON,Cut.NO_FEEDBACK,Cut.NO_RECURSION};
    private static void check(boolean ok){if(!ok)throw new IllegalStateException("R24_TRAJECTORY_BINDING");}
    private static String hash(Object item){return StatsR27.sha256(JsonR27.write(item));}
    private static Map<?,?> row(Object m){check(m instanceof Map);return (Map<?,?>)m;}
    private static long exact(Object o){
        check(o instanceof Number&&((Number)o).longValue()==((Number)o).doubleValue());
        return ((Number)o).longValue();
    }
    static boolean tracks(PolicySpecR27 p){return p!=null&&p.meta!=null&&OP.equals(p.meta.operator);}
    static final class Frontier {
        final long[] avoided=new long[TARGETS];
        final int[] extend=new int[TARGETS];
        Frontier(Object saved,EvalContextR27 c,int gen){
            if(saved==null)return;
            var m=row(saved);
            var body=new LinkedHashMap<Object,Object>(m);
            var h=body.remove("digest");
            check(hash(body).equals(h)&&ABI.equals(m.get("abi"))&&Boolean.FALSE.equals(m.get("formal"))
                    &&c.data.datasetHash.equals(m.get("dataset"))&&c.split.describe().equals(m.get("split"))
                    &&exact(m.get("generation"))==gen-1);
            check(m.get("blocked") instanceof List&&m.get("retained") instanceof List);
            List<?> x=(List<?>)m.get("blocked"),y=(List<?>)m.get("retained");
            check(x.size()==TARGETS&&y.size()==TARGETS);
            for(int i=0;i<TARGETS;i++){
                long a=avoided[i]=exact(x.get(i)),b=exact(y.get(i));
                check(a>=0&&(a>>>40)==0&&(a&EACH)!=EACH&&(a>>>20)!=EACH&&b>=0&&b<1L<<24);
                if(b==0)continue;
                int key=(int)b>>>16,word=(int)b&65535;
                check((word&7)==key%8&&(ban(key)&a)==0&&PermutationWordR24.valid(
                        PermutationWordR24.PATH,1+(key%80)/8,word));
                extend[i]=(int)b;
            }
        }
        void update(int i,int path,boolean kept){
            int key=path>>>16;
            long bit=ban(key);
            check((avoided[i]&bit)==0);
            if(kept){extend[i]=path;return;}
            if((extend[i]>>>16)==key)extend[i]=0;
            avoided[i]|=bit;
            // Unblock only after trying every orientation and reference
            // for this particular structure and target.
            if((avoided[i]&EACH)==EACH)avoided[i]&=~EACH;
            if((avoided[i]>>>20)==EACH)avoided[i]&=EACH;
        }
        void write(Map<String,Object> m){
            var ids=new ArrayList<Long>();var paths=new ArrayList<Integer>();
            for(int i=0;i<TARGETS;i++){ids.add(avoided[i]);paths.add(extend[i]);}
            m.put("blocked",ids);m.put("retained",paths);
        }
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen){
        Object saved=stats.get(NEXT);
        if(saved==null)return null;
        var prior=row(saved);
        if(!c.data.datasetHash.equals(prior.get("dataset"))||!c.split.describe().equals(prior.get("split")))return null;
        new Frontier(saved,c,gen);
        check(hash(stats.get(KEY)).equals(prior.get("plan"))&&hash(stats.get(PAIR)).equals(prior.get("verdict")));
        return saved;
    }
    static long cost(EvalContextR27 c){
        // Three search builds including a fresh survivor re-read. Five
        // counterfactuals twice plus independent execution and chronology.
        long trials=(long)MAX_TRIALS+3;
        return ResearchSignalR24.WORK+3L*(trials*(WORK+512L)+4096L)*c.split.trainTo+
                (2L*CONTROLS.length+2)*(WORK+512L)*c.split.selectTo+
                2L*ChronologyControlR24.units(c.split.selectSize());
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,Map<String,Object> stats){
        return build(c,gen,depth,paid,stats,false,null);
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                 Map<String,Object> stats,ResearchIntakeR24 intake){
        return build(c,gen,depth,paid,stats,false,intake);
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                      Map<String,Object> stats,boolean replay,ResearchIntakeR24 intake){
        if(gen<1||depth<2||c.labels!=c.data.draws||c.split.trainSize()<640||c.split.selectSize()<200)return null;
        int i=(gen-1)%TARGETS;
        var m=new LinkedHashMap<String,Object>();stats.put(KEY,m);
        var prior=stats.get(PREVIOUS);
        var history=new Frontier(prior,c,gen);
        m.put("abi",ABI);m.put("dataset",c.data.datasetHash);m.put("split",c.split.describe());
        m.put("generation",gen);m.put("target",i+1);m.put("scope","EXPOSED_TRAJECTORY_DEVELOPMENT");
        m.put("prior",prior==null?null:row(prior).get("digest"));m.put("formal",false);
        m.put("blocked",history.avoided[i]);m.put("retained",history.extend[i]);
        long units=cost(c);m.put("units",units);
        if(replay?paid.spentThisGeneration()<units:!paid.reserveComparisonR24("I05",units)){
            m.put("state","BUDGET_WAIT");return null;
        }
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                384L*1024+384L*c.data.size(),()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease){
            Object input=stats.get(ResearchSignalR24.INPUT);
            Object memory=stats.get(ResearchSignalR24.MEMORY);
            if(!replay){
                check(input==null);
                if(intake!=null)input=intake.collect(c,gen,history.avoided[i],memory);
                if(input!=null)stats.put(ResearchSignalR24.INPUT,input);
            }
            int question=ResearchSignalR24.inspect(input,c,gen,history.avoided[i],memory);
            if(input!=null){
                m.put(ResearchSignalR24.KEY,hash(input));m.put("question",question);
                if(question==0)m.put("intake","NO_HELD_LIFT");
            }
            PolicySpecR27 s=induce(c,gen,i+1,history.avoided[i],history.extend[i],question,m);
            if(s==null)return null;
            check(BirthGateR27.fitsR24(s.ast,depth)&&BirthGateR27.candidateContract(s).ok
                    &&new FormulaMechanismR24(s).substantive&&RouteGuardR24.reject(s.ast)==null);
            return s;
        }
    }
    static boolean admitted(Map<String,Object> stats,PolicySpecR27 p,EvalContextR27 c,
                            int gen,int depth,CreationBudgetR31 paid){
        if(!tracks(p)||stats.get(KEY)==null||!p.meta.parents.isEmpty())return false;
        var plan=row(stats.get(KEY));
        if(!"PROPOSED".equals(plan.get("state"))||!p.policyHash().equals(plan.get("child")))return false;
        var copy=new LinkedHashMap<String,Object>();
        if(stats.get(PREVIOUS)!=null)copy.put(PREVIOUS,stats.get(PREVIOUS));
        for(String key:new String[]{ResearchSignalR24.INPUT,ResearchSignalR24.MEMORY})
            if(stats.get(key)!=null)copy.put(key,stats.get(key));
        var cold=build(c,gen,depth,paid,copy,true,null);
        return cold!=null&&cold.fullJson().equals(p.fullJson())&&hash(copy.get(KEY)).equals(hash(plan));
    }
    private static Map<String,Object> compare(Map<?,?> plan,PolicySpecR27 s,Trace tr,EvalContextR27 c){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("plan",hash(plan));m.put("formal",false);m.put("scope","EXPOSED_TRAJECTORY_DEVELOPMENT");
        if(tr==null){m.put("state","NOT_EXECUTED");m.put("passed",false);return m;}
        check(tracks(s)&&s.policyHash().equals(plan.get("child"))&&tr.temperature==1);
        var full=new PolicyContrastR24(tr,c);m.put("full",full.summary());
        boolean good=Boolean.TRUE.equals(plan.get("trainGain"))&&full.actions>0&&
                100L*full.hits>=35L*full.actions&&full.longestLoss<=CertificateGateR27.MAX_LOSS_STREAK;
        var controls=new ArrayList<Object>();
        for(Cut cut:CONTROLS){
            CooperativeContinuationR26.poll();
            var ref=trace(c,s,c.split.trainFrom,c.split.selectTo,cut);
            var quality=new PolicyContrastR24(ref,c);
            var pair=new PolicyContrastR24.Pair(tr,ref,c);
            boolean gain=PermutationSearchR24.advantage(full,quality,pair);
            var item=new LinkedHashMap<String,Object>();
            item.put("control",cut.name());item.put("contrast",pair.summary());
            item.put("result",quality.summary());item.put("evidenceOfGain",gain);
            // Test the path against the same choice model with no path.
            // Report other interventions separately. Identical paths, e.g.
            // a perfectly punctual feed, earn no claim for handling delay.
            if(cut==Cut.SOURCE_ONLY){
                var window=ArrivalFitnessR24.range(c,ref,tr,c.split.selectFrom,c.split.selectTo,c.split.selectTo);
                item.put("window",window.summary());good&=gain&&window.stronger();
            }else if(PermutationSearchR24.advantage(quality,full,new PolicyContrastR24.Pair(ref,tr,c)))good=false;
            controls.add(item);
        }
        long tests=(80L+MAX_TRIALS+CONTROLS.length)*(1L+s.meta.generation);
        var calendar=ChronologyControlR24.run(c,tr,tests);
        good&=calendar.passed();m.put("calendar",calendar.audit);
        m.put("controls",controls);m.put("passed",good);m.put("state",good?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
        return m;
    }
    static void measure(Map<String,Object> stats,List<Pending> all,EvalContextR27 c){
        if(stats.get(KEY)==null||!"PROPOSED".equals(row(stats.get(KEY)).get("state")))return;
        var plan=row(stats.get(KEY));Pending found=null;
        for(var p:all)if("BORN".equals(p.state)&&tracks(p.spec)){
            check(found==null&&p.trace!=null&&p.spec.policyHash().equals(plan.get("child")));
            found=p;
        }
        stats.put(PAIR,compare(plan,found==null?null:found.spec,found==null?null:found.trace,c));
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,int depth,
                          CreationBudgetR31 paid){
        var plan=row(stats.get(KEY));var verdict=row(stats.get(PAIR));
        check(tracks(p.spec)&&hash(plan).equals(verdict.get("plan"))&&p.spec.policyHash().equals(plan.get("child"))
                &&Boolean.FALSE.equals(verdict.get("formal"))&&Boolean.FALSE.equals(plan.get("formal"))
                &&exact(plan.get("generation"))==gen&&c.data.datasetHash.equals(plan.get("dataset"))
                &&c.split.describe().equals(plan.get("split")));
        if(!Boolean.TRUE.equals(verdict.get("passed")))return OP+":NO_RELIABLE_GAIN";
        check(admitted(stats,p.spec,c,gen,depth,paid));
        var fresh=FormulaExecutionR24.evaluate(c,p.spec);
        var actual=FormulaExecutionR24.measure(c,p.spec,gen,fresh.trace);
        check(p.tau==fresh.tau&&actual!=null);
        if(p.trace!=null){
            var before=FormulaExecutionR24.measure(c,p.spec,gen,p.trace);
            check(before!=null&&before.proof.equals(actual.proof));
        }
        check(hash(verdict).equals(hash(compare(plan,p.spec,fresh.trace,c))));
        return null;
    }
    static void finish(Map<String,Object> stats,List<EvolutionLoopR27.Member> survivors,EvalContextR27 c,int gen){
        if(!stats.containsKey(KEY))return;
        var plan=row(stats.get(KEY));int index=(gen-1)%TARGETS;
        var f=new Frontier(stats.get(PREVIOUS),c,gen);
        check(exact(plan.get("target"))==index+1&&exact(plan.get("generation"))==gen
                &&Boolean.FALSE.equals(plan.get("formal"))&&f.avoided[index]==exact(plan.get("blocked"))
                &&f.extend[index]==exact(plan.get("retained")));
        boolean kept=false;
        if("PROPOSED".equals(plan.get("state"))){
            var verdict=row(stats.get(PAIR));
            check(hash(plan).equals(verdict.get("plan"))&&Boolean.FALSE.equals(verdict.get("formal")));
            for(var item:survivors)if(tracks(item.spec)&&item.spec.meta.generation==gen&&
                    item.hash().equals(plan.get("child")))kept=true;
            check(!kept||Boolean.TRUE.equals(verdict.get("passed")));
            f.update(index,(int)exact(plan.get("path")),kept);
        }
        var saved=new LinkedHashMap<String,Object>();
        saved.put("abi",ABI);saved.put("dataset",c.data.datasetHash);saved.put("split",c.split.describe());
        saved.put("generation",gen);saved.put("formal",false);saved.put("retainedChoice",kept);
        saved.put("plan",hash(plan));saved.put("verdict",hash(stats.get(PAIR)));
        f.write(saved);
        ResearchSignalR24.consume(stats,c,gen);
        saved.put("digest",hash(saved));stats.put(NEXT,saved);
    }
    private TrajectoryStudyR24(){}
}
