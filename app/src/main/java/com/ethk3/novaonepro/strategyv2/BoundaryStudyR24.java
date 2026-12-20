package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.*;

/**
 * Exposed discovery. Search all twenty receipt matrices for one target,
 * then grow a second expression from the residual agreement of independent
 * chronological folds. Prior failed inputs affect allocation, never evidence.
 * The saved search and its controls have no authorization or settlement key.
 */
final class BoundaryStudyR24 {
    static final String OP="R24_BOUNDARY_INDUCTION",KEY="boundarySearchR24",PAIR="boundaryContrastR24",
            NEXT="boundaryFeedbackR24",PREVIOUS="boundaryPriorR24";
    static final int INPUTS=20,TRIALS=INPUTS+JointGraphR24.MAX_INPUTS+JointGraphR24.MAX_PROBES;
    private static String hash(Object o){return StatsR27.sha256(JsonR27.write(o));}
    private static void check(boolean truth){if(!truth)throw new IllegalStateException("R24_BOUNDARY_STUDY");}
    private static Map<?,?> row(Object o){check(o instanceof Map);return (Map<?,?>)o;}
    private static int number(Object n){
        check(n instanceof Number&&((Number)n).intValue()==((Number)n).doubleValue());
        return ((Number)n).intValue();
    }
    static boolean tracks(PolicySpecR27 s){return s!=null&&s.meta!=null&&OP.equals(s.meta.operator);}
    private static final class Memory {
        // One exploration history per target. A source is reconsidered
        // only after all eligible competitors have had an opportunity.
        final int[] tried=new int[10],blocked=new int[10];
        Memory(Object prior,EvalContextR27 c,int gen){
            Arrays.fill(blocked,-1);
            if(prior==null)return;
            var m=row(prior);
            var body=new LinkedHashMap<Object,Object>(m);
            Object digest=body.remove("digest");
            check(hash(body).equals(digest)&&OpportunityClockR24.ABI.equals(m.get("kernel"))
                    &&Boolean.FALSE.equals(m.get("formal"))&&c.data.datasetHash.equals(m.get("dataset"))
                    &&c.split.describe().equals(m.get("split"))&&number(m.get("generation"))==gen-1);
            check(m.get("tried") instanceof List&&m.get("blocked") instanceof List);
            List<?> past=(List<?>)m.get("tried"),edits=(List<?>)m.get("blocked");
            check(past.size()==10&&edits.size()==10);
            for(int i=0;i<10;i++){
                int mask=tried[i]=number(past.get(i)),op=blocked[i]=number(edits.get(i));
                check(mask>=0&&mask<(1<<INPUTS)&&op>=-1&&op<JointGraphR24.FAMILIES);
            }
        }
        void write(Map<String,Object> dest){
            List<Integer> used=new ArrayList<>(),avoid=new ArrayList<>();
            for(int i=0;i<10;i++){used.add(tried[i]);avoid.add(blocked[i]);}
            dest.put("tried",used);dest.put("blocked",avoid);
        }
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen){
        Object o=stats.get(NEXT);if(o==null)return null;
        var prior=row(o);
        if(!c.data.datasetHash.equals(prior.get("dataset"))||!c.split.describe().equals(prior.get("split")))return null;
        new Memory(o,c,gen);
        check(hash(stats.get(KEY)).equals(prior.get("plan"))&&hash(stats.get(PAIR)).equals(prior.get("result")));
        return o;
    }
    static long cost(EvalContextR27 c){
        // Charge one discovery plus both independent reconstructions
        // before the first read. Up to four leaves in the selected graph.
        long n=c.split.trainTo,to=c.split.selectTo,b=ReceiptMatrixR24.WORK;
        long end=n-Math.min(512,c.split.trainSize()/4);
        // Twenty initial matrices, one re-opened input and three alternative
        // receipt coordinates. Other leaves and probe rows are additive.
        long search=((INPUTS+4)*b+512L*JointGraphR24.MAX_INPUTS)*end
                +320L*TRIALS*Math.min(end,JointGraphR24.MAX_ROWS);
        long leaves=(2L+JointGraphR24.ADDITIONS)*b,pair=BoundaryRankR24.WORK,credit=PairedClockR24.WORK;
        long gate=OpportunityClockR24.WORK;
        // Three sets of inputs per fit: full model, independent arms
        // and all four cuts sharing a single pair of read-only columns.
        long train=n*(3*leaves+5*pair+4*credit+3*gate+7*512L);
        // Two complete control measurements, plus one new full replay.
        // The initial birth replay has a separate creation reservation.
        long select=to*(5*leaves+9*pair+7*credit+5*gate+13*512L);
        return 3*(search+train)+select+2*ChronologyControlR24.units(c.split.selectSize());
    }
    private static PolicySpecR27 atom(int index,int target,int gen){
        int src=index%10+1;
        var leaf=leaf(index<10?ReceiptMatrixR24.TRANSITION:ReceiptMatrixR24.ORBIT,src);
        return new PolicySpecR27(leaf,target,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,true,0,0,
                IdeaFamilyR27.meta("I05",OP,gen,10L*gen+index,"按已到达的历史记录选择关系，留出训练尾段"));
    }
    // Twice the signed rank displacement from the middle, averaged
    // across ties. A constant or numerically tied row contributes zero.
    private static int effect(double[] scores,int digit){
        int direction=0;
        for(double p:scores)direction+=Double.compare(scores[digit],p);
        return direction;
    }
    private static PolicySpecR27 choose(EvalContextR27 c,int target,int end,int gen,Memory prior,
                                        Map<String,Object> log){
        int from=Math.max(c.split.trainFrom,end-4096);
        var basis=new ArrayList<Object>();
        int available=0,old=prior.tried[target-1];
        double[] strengths=new double[INPUTS],p=new double[10];int[] ranks=new int[end-from];
        for(int k=0;k<INPUTS;k++){
            int used=0;
            try(var values=c.borrowScoresR24(atom(k,target,gen),end)){
                for(int t=from;t<end;t++){
                    if((t&31)==0)CooperativeContinuationR26.poll();
                    if(!RankRepairR24.known(c.data,t,end))continue;
                    values.copyRow(t,p);
                    if(Double.isFinite(p[0]))ranks[used++]=effect(p,c.labels[t][target-1]-1);
                }
            }
            int[] total=new int[3],squares=new int[3];
            for(int i=0;i<used;i++){
                int h=3*i/used;
                total[h]+=ranks[i];squares[h]+=ranks[i]*ranks[i];
            }
            basis.add(Arrays.asList(k,used,total,squares));
            if(used<3*48||total[0]*(long)total[1]<=0||total[1]*(long)total[2]<=0)continue;
            double floor=Double.POSITIVE_INFINITY;
            for(int h=0;h<3;h++)floor=Math.min(floor,(double)total[h]*total[h]/(1+squares[h]));
            strengths[k]=floor;available|=1<<k;
        }
        log.put("basis",hash(basis));log.put("tested",INPUTS);log.put("eligible",available);
        int mask=(available&~old)==0?0:old;
        log.put("tried",mask);
        int winner=-1;
        for(int i=0;i<INPUTS;i++)if(((available&~mask)>>>i&1)!=0&&(winner<0||strengths[i]>strengths[winner]))winner=i;
        if(winner<0)return null;
        log.put("index",winner);log.put("weakest",strengths[winner]);log.put("support",basis.get(winner));
        return atom(winner,target,gen);
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,Map<String,Object> stats){
        return fit(c,gen,depth,paid,stats,false);
    }
    private static PolicySpecR27 fit(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                      Map<String,Object> stats,boolean reread){
        if(gen<1||c.labels!=c.data.draws||depth<4||c.split.trainSize()<640||c.split.selectSize()<200)return null;
        Object past=stats.get(PREVIOUS);
        Memory memory=new Memory(past,c,gen);
        int tp=1+(gen-1)%10;
        int end=c.split.trainTo-Math.min(512,c.split.trainSize()/4);
        Map<String,Object> m=new LinkedHashMap<>();stats.put(KEY,m);
        m.put("generation",gen);m.put("kernel",OpportunityClockR24.ABI);m.put("matrix",ReceiptMatrixR24.ABI);
        m.put("dataset",c.data.datasetHash);m.put("split",c.split.describe());m.put("target",tp);
        m.put("until",end);m.put("scope","EXPLORATORY_TRAIN_ONLY");m.put("formal",false);
        m.put("prior",past==null?null:row(past).get("digest"));
        long units=cost(c);m.put("units",units);
        if(reread?paid.spentThisGeneration()<units:!paid.reserveComparisonR24("I05",units)){
            m.put("state","BUDGET_WAIT");return null;
        }
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                JointGraphR24.bytes(end-c.split.trainFrom)+512L*1024+256L*c.data.size(),
                ()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease){
            PolicySpecR27 a=choose(c,tp,end,gen,memory,m);
            if(a==null){m.put("state","NO_REPEATED_RANK_REASON");return null;}
            Node proposal=JointGraphR24.derive(c,a,end,depth,memory.blocked[tp-1],m);
            if(proposal==null){m.put("state","NO_REPEATED_CONDITIONAL_REASON");return null;}
            Node graph=op(OpportunityClockR24.OP,a.ast,proposal.kids[1]);
            // The internal counterfactual selector must see exactly the
            // published root probabilities, with no second fitted rescale.
            var s=new PolicySpecR27(graph,tp,PolicySpecR27.Rule.SCORE_QUANTILE,0,OpportunityClockR24.RATE,
                    1,false,0,0,IdeaFamilyR27.meta("I05",OP,gen,a.meta.seed,
                    "从实际间隔和排列循环矩阵提取跨段一致关系，组合条件残差，逐期纠正前三名分界，按同一期四种出号选择的得失纠偏 "+graph));
            if(!BirthGateR27.fitsR24(graph,depth)||!BirthGateR27.candidateContract(s).ok
                    ||!new FormulaMechanismR24(s).substantive||RouteGuardR24.reject(graph)!=null){
                m.put("state","INVALID_GRAPH");return null;
            }
            for(var arm:SwitchContrastR24.arms(s))if(!BirthGateR27.candidateContract(arm).ok){
                m.put("state","INVALID_CONTROL");return null;
            }
            m.put("child",s.policyHash());m.put("tail",SwitchContrastR24.tail(c,s,end));
            m.put("state","PROPOSED");return s;
        }
    }
    static boolean admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,
                            int gen,int depth,CreationBudgetR31 paid){
        if(!tracks(s)||!s.meta.parents.isEmpty()||!(stats.get(KEY) instanceof Map))return false;
        Map<?,?> plan=row(stats.get(KEY));
        if(!s.policyHash().equals(plan.get("child"))||!"PROPOSED".equals(plan.get("state")))return false;
        var again=new LinkedHashMap<String,Object>();again.put(PREVIOUS,stats.get(PREVIOUS));
        var fresh=fit(c,gen,depth,paid,again,true);
        return fresh!=null&&fresh.fullJson().equals(s.fullJson())&&hash(again.get(KEY)).equals(hash(plan));
    }
    static void measure(Map<String,Object> stats,List<Pending> all,EvalContextR27 c){
        if(!stats.containsKey(KEY))return;
        Map<?,?> plan=row(stats.get(KEY));
        if(!"PROPOSED".equals(plan.get("state")))return;
        Pending found=null;
        for(Pending p:all)if("BORN".equals(p.state)&&tracks(p.spec)&&p.spec.policyHash().equals(plan.get("child"))){
            check(found==null);found=p;
        }
        stats.put(PAIR,SwitchContrastR24.compare(c,plan,found));
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,
                          int gen,int depth,CreationBudgetR31 paid){
        Map<?,?> plan=row(stats.get(KEY)),verdict=row(stats.get(PAIR));
        check(tracks(p.spec)&&hash(plan).equals(verdict.get("plan"))&&number(plan.get("generation"))==gen
                &&c.data.datasetHash.equals(plan.get("dataset"))&&p.spec.policyHash().equals(plan.get("child"))
                &&Boolean.FALSE.equals(plan.get("formal"))&&Boolean.FALSE.equals(verdict.get("formal")));
        if(!Boolean.TRUE.equals(verdict.get("passed")))return OP+":NO_VALIDATED_GAIN";
        check(admitted(stats,p.spec,c,gen,depth,paid));
        var actual=FormulaExecutionR24.evaluate(c,p.spec);
        var receipt=FormulaExecutionR24.measure(c,p.spec,gen,actual.trace);
        check(p.tau==actual.tau&&receipt!=null);
        if(p.trace!=null){
            var opened=FormulaExecutionR24.measure(c,p.spec,gen,p.trace);
            check(opened!=null&&opened.proof.equals(receipt.proof));
        }
        Pending fresh=new Pending();fresh.state="BORN";fresh.spec=p.spec;fresh.trace=actual.trace;
        check(hash(verdict).equals(hash(SwitchContrastR24.compare(c,plan,fresh))));
        return null;
    }
    static void finish(Map<String,Object> stats,List<Member> survivors,EvalContextR27 c,int gen){
        if(!stats.containsKey(KEY))return;
        Map<?,?> plan=row(stats.get(KEY));
        check(number(plan.get("generation"))==gen&&Boolean.FALSE.equals(plan.get("formal")));
        Memory memory=new Memory(stats.get(PREVIOUS),c,gen);
        int target=number(plan.get("target"))-1;
        check(target==(gen-1)%10);
        boolean kept=false;
        if("PROPOSED".equals(plan.get("state"))){
            Map<?,?> verdict=row(stats.get(PAIR));check(hash(plan).equals(verdict.get("plan")));
            for(Member item:survivors)if(tracks(item.spec)&&item.spec.meta.generation==gen
                    &&item.hash().equals(plan.get("child")))kept=true;
            check(!kept||Boolean.TRUE.equals(verdict.get("passed")));
        }
        if(plan.containsKey("index")){
            int index=number(plan.get("index"));check(index>=0&&index<INPUTS);
            memory.tried[target]=number(plan.get("tried"))|(1<<index);
            memory.blocked[target]=kept||!plan.containsKey("choice")?-1:number(plan.get("choice"));
        }
        Map<String,Object> next=new LinkedHashMap<>();
        next.put("kernel",OpportunityClockR24.ABI);next.put("generation",gen);next.put("dataset",c.data.datasetHash);
        next.put("split",c.split.describe());next.put("formal",false);next.put("survived",kept);
        memory.write(next);
        next.put("plan",hash(plan));next.put("result",hash(stats.get(PAIR)));
        next.put("digest",hash(next));stats.put(NEXT,next);
    }
    private BoundaryStudyR24(){}
}
