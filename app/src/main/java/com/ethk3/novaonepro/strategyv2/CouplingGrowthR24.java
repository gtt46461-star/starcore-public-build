package com.ethk3.novaonepro.strategyv2;

import java.util.*;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.CouplingAxesR24.*;

/**
 * Birth-time induction, using the ordinary AST and execution clock.
 * The target, calendar and labels of a parent are never spliced into
 * a different trial. Selection feedback chooses which edges to reconsider;
 * all new edge parameters come from the bound TRAIN prefix. Even the
 * final veto is development evidence and confers no independent credit.
 */
final class CouplingGrowthR24 {
    static final String KEY="couplingsR24",REBUILD="R24_COUPLING_REBUILD";
    final SubsetGrowthR24 subsets;
    private final EvalContextR27 c;
    private final CreationBudgetR31 budget;
    private final int generation,depth;
    private final Map<String,Object> stats;
    private final List<EvolutionLoopR27.Member> members;
    private final int[][] visits=new int[2][K];
    private final Set<String> occupied=new HashSet<>();
    private final List<Map<String,Object>> trials=new ArrayList<>();
    private final IdentityHashMap<Node,Map<String,Object>> submitted=new IdentityHashMap<>();
    CouplingGrowthR24(EvalContextR27 c,CreationBudgetR31 budget,int generation,int depth,
                      Map<String,Object> stats,List<EvolutionLoopR27.Member> members){
        this.c=c;this.budget=budget;this.generation=generation;this.depth=depth;this.stats=stats;
        this.members=members;subsets=new SubsetGrowthR24(c,budget,generation,stats);
    }
    static boolean owns(PolicySpecR27 p){
        return !describe(p).isEmpty();
    }
    static String describe(PolicySpecR27 p){
        if(p==null||p.meta==null||p.ast==null||!p.meta.reason.startsWith("跨期联立·")
                ||(!"GENERATE".equals(p.meta.operator)&&!REBUILD.equals(p.meta.operator)))return "";
        int[] sources=new int[3];String path=null,first="转移";
        for(Node n:nodes(p.ast)){
            int h=family(n.op);
            if(h<0)continue;
            if(n.ints.length!=1||sources[h]!=0&&sources[h]!=n.ints[0])return "";
            sources[h]=n.ints[0];
            if(h==0&&PermutationLearnerR24.NET.equals(ReceiptStreamR24.underlying(n.op)))first="路由网络";
            if(h==0&&PermutationLearnerR24.ROUTE.equals(ReceiptStreamR24.underlying(n.op)))first="位置迁移";
            if(h==2)switch(ReceiptStreamR24.underlying(n.op)){
                case "regime_transport":path="状态迁移";break;
                case "slot_match":path="位置匹配";break;
                case "path_lift":path="路径提升";break;
                default:return "";
            }
        }
        if(path==null||sources[0]==0||sources[1]==0||sources[0]==sources[1]
                ||sources[1]==sources[2]||sources[2]==sources[0])return "";
        return "跨期联立 · "+sources[0]+"位"+first+" × "+sources[1]+"位循环 × "+sources[2]+"位"+path;
    }
    // Exhaust one tour of targets before reusing a position. The visit
    // count does not set a quota or turn a selector change into a new law.
    private int target(int start,boolean rank){
        int[] v=visits[rank?1:0];
        int best=start-1;
        for(int k=1;k<K;k++){
            int j=(start-1+k)%K;
            if(v[j]<v[best])best=j;
        }
        v[best]++;
        return best+1;
    }
    private static int family(String op){
        switch(ReceiptStreamR24.underlying(op)){
            case ReceiptMatrixR24.TRANSITION:case PermutationLearnerR24.NET:case PermutationLearnerR24.ROUTE:return 0;
            case ReceiptMatrixR24.ORBIT:return 1;
            case "slot_match":case "path_lift":case "regime_transport":return 2;
            default:return -1;
        }
    }
    // Only consider edge positions already contained in surviving
    // executable programs. Never borrow a parent's frozen predictions.
    private Node[] choose(CouplingAxesR24 a,int from,int middle,int target,boolean rank,PolicySpecR27 parent,
                          Map<String,Object> trial){
        int[] avoid=new int[3];
        if(parent!=null)for(Node n:nodes(parent.ast)){
            int h=family(n.op);
            if(h>=0)avoid[h]|=1<<(n.ints[0]-1);
        }
        String[] transfer=new String[K],donor=new String[K];
        for(var m:members){
            if(m.spec.position!=target||m.stabilityR24==null||!m.stabilityR24.structural
                    ||m.stabilityR24.level<1||m.stabilityR24.u<=0.)continue;
            for(Node n:nodes(m.spec.ast))if(family(n.op)==2){
                int j=n.ints[0]-1;
                if(transfer[j]==null){
                    transfer[j]=ReceiptStreamR24.underlying(n.op);
                    donor[j]=m.hash();
                }
            }
        }
        // Maximise agreement subject to the 3-way assignment and observed
        // novelty constraints. Rebuilding a parent has to replace an edge.
        int first=rank?EDGE:SYMBOL;
        double top=Double.NEGATIVE_INFINITY,lowest=Double.POSITIVE_INFINITY;
        int[] third=new int[K];
        for(int j=0;j<K;j++){
            int hint=TemporalMatrixR24.PATH.equals(transfer[j])?PATH:TemporalMatrixR24.MATCH.equals(transfer[j])?MATCH:EDGE;
            third[j]=transfer[j]!=null&&(!rank||hint!=EDGE)&&a.effect[hint][j]>0.?hint:a.third(j,rank);
        }
        AxisProjectionR24 projection=new AxisProjectionR24(c,target,from,middle,first,third);
        double marginal=Double.NEGATIVE_INFINITY;
        int key=-1,prior=-1;
        String tag=(rank?"PAIR/":"JOINT/")+target+"/";
        for(int i=0;i<K;i++)if(i!=target-1)
            for(int j=0;j<K;j++)if(j!=target-1&&j!=i)
                for(int k=0;k<K;k++)if(k!=target-1&&k!=i&&k!=j){
                    if((avoid[0]&(1<<i))!=0&&(avoid[1]&(1<<j))!=0&&(avoid[2]&(1<<k))!=0)continue;
                    double x=a.effect[first][i],y=a.effect[CYCLE][j],z=a.effect[third[k]][k];
                    int id=i*100+j*10+k;
                    if(occupied.contains(tag+id))continue;
                    if(x+y+z>marginal){marginal=x+y+z;prior=id;}
                    double s=projection.value(i,j,k,x,y,z);
                    if(!Double.isFinite(s))continue;
                    lowest=Math.min(lowest,s);
                    if(s>top){top=s;key=id;}
                }
        projection.record(trial,key,prior);
        if(key<0||!(top>0.)||!(top-lowest>1.e-12))return null;
        occupied.add(tag+key);
        int k=key%10;
        a.sources[0]=key/100+1;a.sources[1]=key/10%10+1;a.sources[2]=k+1;
        Node[] in=a.inputs(rank);
        int h=a.third(k,rank);
        if(third[k]!=h){
            h=third[k];
            in[2]=op("zscore",leaf(transfer[k],k+1));
            trial.put("structuralHint",donor[k]);
        }
        // Rebuild an executable, never patch an already frozen parent.
        for(int j=0;j<in.length;j++){
            Node leaf=in[j].kids[0];
            String timed=ReceiptStreamR24.timed(leaf.op);
            if(!timed.equals(leaf.op))in[j]=op("zscore",leaf(timed,leaf.ints[0]));
        }
        trial.put("axes",Arrays.asList(a.sources[0],a.sources[1],a.sources[2]));
        trial.put("agreement",Arrays.asList(a.effect[first][a.sources[0]-1],a.effect[CYCLE][a.sources[1]-1],a.effect[h][k]));
        trial.put("first",in[0].kids[0].op);
        trial.put("path",in[2].kids[0].op);
        return in;
    }
    private static List<Integer> ints(int[] a){
        List<Integer> v=new ArrayList<>();
        for(int x:a)v.add(x);
        return v;
    }
    private static PolicySpecR27 stop(Map<String,Object> trial,String why){
        trial.put("state",why);return null;
    }
    PolicySpecR27 propose(String family,int start,boolean rank,StatsR27.SplitMix r,PolicySpecR27 parent){
        int from=c.split.trainFrom,end=c.split.trainTo,len=end-from;
        if(depth<5||len<240||ReplayEvaluatorR27.allowedRowsR24(end)!=end)return null;
        if(parent!=null&&(!owns(parent)||parent.position!=start||
                parent.meta.generation>=generation||!family.equals(parent.meta.idea)))return null;
        long units=Math.multiplyExact(ReceiptMatrixR24.WORK*2L+2L*ReceiptStreamR24.WORK+RegimeSwitchR24.WORK_PER_ROW+SlateCreditR24.WORK+16384L+AxisProjectionR24.WORK,end);
        if(!budget.quoteR24(units,units,false)||!budget.reserveComparisonR24(family,units))return null;
        var req=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                (704L<<10)+256L*end,()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        try(var lease=req.lease){
            int target=parent==null?target(start,rank):start;
            var trial=new LinkedHashMap<String,Object>();
            trials.add(trial);stats.put(KEY,trials);
            trial.put("generation",generation);trial.put("family",family);
            trial.put("objective",rank?"RANK_CONTRAST":"MULTICLASS");
            trial.put("scope","H_TRAIN");trial.put("formal",false);trial.put("independent",false);
            trial.put("units",units);trial.put("target",target);
            int[] cuts=boundaries(c);
            if(cuts==null)return stop(trial,"INSUFFICIENT_CLOCK");
            int middle=cuts[0],freeze=cuts[1];
            trial.put("partition",Arrays.asList(from,middle,freeze,end));
            if(parent!=null)trial.put("parent",parent.policyHash());
            CouplingAxesR24 a=new CouplingAxesR24(c,target,from,middle);
            trial.put("calendars",ints(WIDTH));trial.put("observed",ints(a.support));
            var intervals=new ArrayList<Object>();
            for(int h=0;h<WIDTH.length;h++){
                int right=a.right[h];
                intervals.add(right==0?null:Arrays.asList(c.data.issues[right-WIDTH[h]],c.data.issues[right-1]));
            }
            trial.put("intervals",intervals);
            if(a.eligible<48)return stop(trial,"INSUFFICIENT_HISTORY");
            Node[] in=choose(a,from,middle,target,rank,parent,trial);
            if(in==null)return stop(trial,"NO_NEW_AXES");
            double[][] x=new double[3][K*end];int[] y=new int[end];Arrays.fill(y,-1);
            for(int t=from;t<end;t++)if(usable(c,t,t<middle?middle:t<freeze?freeze:end))
                y[t]=c.labels[t][target-1]-1;
            double[] row=new double[K];
            for(int i=0;i<3;i++){
                try(var scores=evalLabeledR24(in[i],c.cache,target,c.labels,end)){
                    for(int t=0;t<end;t++){
                        if((t&31)==0)CooperativeContinuationR26.poll();
                        scores.copyRow(t,row);
                        for(double v:row)if(!Double.isFinite(v)){y[t]=-1;break;}
                        System.arraycopy(row,0,x[i],K*t,K);
                    }
                }
            }
            var fit=new CouplingFitR24(in,x,y,from,middle,freeze,end,rank);
            Node ast=fit.train();
            int[] counts=fit.counts();
            trial.put("examples",ints(counts));trial.put("compared",fit.queries);
            trial.put("comparedOnNextBlock",fit.challengers);
            trial.put("pairedOutcomes",Arrays.asList(fit.earlyToLateWins,fit.earlyToLateLosses));
            trial.put("candidateLaw",fit.law);trial.put("interactionKept",fit.confirmed==1);
            trial.put("tailLossReduction",counts[2]>0?fit.tailGain:null);
            trial.put("tailOutcomes",Arrays.asList(fit.tailWins,fit.tailLosses));
            if(ast==null)return stop(trial,"NO_TRAINING_PAIR");
            if(!BirthGateR27.fitsR24(ast,depth)||RouteGuardR24.reject(ast)!=null)
                return stop(trial,"UNEXECUTABLE_SHAPE");
            double[] beta=fit.confirmed==1?fit.jointWeights:fit.linearWeights;
            int active=0;
            for(double w:beta)if(Double.isFinite(w)&&Math.abs(w)>1.e-10)active++;
            if(active<2&&fit.confirmed==0)return stop(trial,"NO_COMPLEMENT");
            // Require enough post-freeze TRAIN calendar for the original
            // output probe. The real gate still checks actual available
            // observations. Never start the contest before the cut.
            long first=c.data.ordinals[freeze];
            boolean nominated=fit.confirmed==0&&fit.unresolved()
                    &&end-freeze>BirthGateR27.PROBE/2&&first>=0&&first<1_000_000_000L;
            trial.put("fitVsEqual",Arrays.asList(fit.fittedOnly,fit.equalOnly));
            // A veto is final for this proposal. Do not replace a
            // rejected slate with a second learner on the same tail.
            // Partition feedback belongs to the separate case where
            // the original fitted ordering has beaten equal weights.
            boolean contest=false;
            trial.put("slateNominated",nominated);
            if(nominated){
                var next=SlateCreditR24.make(in,beta,first);
                contest=SlateChallengeR24.accept(c,target,next,ast,x,beta,y,freeze,end,trial);
                if(contest)ast=next;
            }
            trial.put("creditStart",contest?first:null);
            // A linear Newton step has a meaningful amplitude. Only a
            // genuine post-fit interval can teach the two conditional
            // laws. Leave accepted interactions and contests unchanged.
            int feedbackRows=0;
            for(int i=freeze;i<end;i++)if(y[i]>=0)feedbackRows++;
            trial.put("postFitRows",feedbackRows);
            boolean partition=!nominated&&fit.confirmed==0&&fit.fittedOnly>fit.equalOnly
                    &&first>=0&&first<1_000_000_000L
                    &&feedbackRows>BirthGateR27.PROBE/2;
            if(partition)ast=RankPartitionR24.make(in,beta,first);
            trial.put("partitionStart",partition?first:null);
            StringJoiner observed=new StringJoiner("、");
            for(int window:a.support)if(window>0)observed.add(Integer.toString(window));
            String reason="跨期联立·"+(rank?"逐对排序":"十类分布")+" · "+
                (fit.confirmed==1?"保留交互":contest?"逐期分歧反馈":partition?"分组校准与成员重排":"线性组合")+" · 来源位 "+a.sources[0]+"/"+a.sources[1]+"/"+a.sources[2]+
                " · 训练 "+counts[0]+"+"+counts[1]+(counts[2]==0?"":" · 尾段比较 "+counts[2])+
                (observed.length()==0?"":" · 选轴窗口 "+observed+" 期");
            // Compare each new ordering on the same trailing calendar as
            // the circuit and matrix solvers. A replay gap does not extend
            // the calendar. This is a proposal, never a minimum act count.
            var p=SlateChallengeR24.policy(ast,target,parent==null?
                    IdeaFamilyR27.meta(family,"GENERATE",generation,r.state,reason):
                    IdeaFamilyR27.meta(family,REBUILD,generation,r.state,reason,parent.policyHash()));
            if(!BirthGateR27.candidateContract(p).ok||!FormulaMechanismR24.structural(p))
                return stop(trial,"CONTRACT");
            if(parent!=null&&p.policyHash().equals(parent.policyHash()))return stop(trial,"UNCHANGED");
            trial.put("state","PROPOSED");submitted.put(ast,trial);
            return p;
        }
    }
    private final Map<String,PolicySpecR27> second=new HashMap<>();
    PolicySpecR27 additional(String family){
        return second.remove(family);
    }
    // One joint axes study per family and generation. A further proposal
    // may use a different lag supplied by the generic whole-field discovery.
    PolicySpecR27 joint(BoardGrowthR24 board,String family,StatsR27.SplitMix r){
        if(board.c!=c||board.budget!=budget||board.stats!=stats||board.generation!=generation||
                !("I01".equals(family)||"I02".equals(family)))throw new IllegalArgumentException("FIELD_AXES_BINDING");
        boolean flow="I02".equals(family);
        String law=flow?BoardAdaptiveR24.ORBIT:BoardAdaptiveR24.LOCAL;
        int end=c.split.trainTo;
        if(end-c.split.trainFrom<300||ReplayEvaluatorR27.allowedRowsR24(end)!=end)return null;
        for(var t:trials)if(FieldAxesR24.ABI.equals(t.get("probe"))&&family.equals(t.get("family")))
            return board.create(r,null,null,law);
        // Preserve the original whole-board generator, including its
        // observation feedback. Its fitted programme is the incumbent.
        var prior=board.create(r,null,null,law);
        // This price covers the two prefix tensors plus their held-apart
        // contraction. The later growth, readout and contest are separate.
        long units=65536L*end+FieldAxesR24.FIXED;
        if(!budget.quoteR24(units,units,false))return prior;
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                FieldAxesR24.FIXED+32L*end,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        var rec=new LinkedHashMap<String,Object>();
        FieldAxesR24.Selection axes;
        try(var lease=request.lease){
            if(!budget.reserveComparisonR24(family,units))return prior;
            trials.add(rec);stats.put(KEY,trials);
            rec.put("generation",generation);rec.put("family",family);
            rec.put("domain",law);rec.put("target",0);rec.put("units",units);
            rec.put("scope","H_TRAIN");rec.put("formal",false);rec.put("independent",false);
            axes=FieldAxesR24.learn(board,flow,rec);
        }
        var candidate=axes==null?null:board.coupled(r,law,axes);
        if(prior==null&&candidate==null)return stop(rec,"NO_JOINT_PROGRAM");
        PolicySpecR27 p=prior==null?candidate:prior;
        if(prior!=null&&candidate!=null){
            boolean won=FieldDuelR24.first(board,prior,candidate,rec);
            p=won?candidate:prior;
            var other=won?prior:candidate;
            if(second.put(family,other)!=null)throw new IllegalStateException("FIELD_DUEL_DUPLICATE");
            board.issued.get(other.ast).put("pathRole","ADDITIONAL_ONLY");
            rec.put("additional",other.policyHash());
        }
        board.issued.get(p.ast).put("pathRole","FIRST");
        rec.put("first",p.policyHash());
        rec.put("keptPair",axes!=null&&p.ast.ints[0]==BoardProgramR24.extend(0,axes.row)
                &&p.ast.ints[1]==BoardProgramR24.extend(0,axes.column));
        rec.put("state","PROPOSED");submitted.put(p.ast,rec);
        return p;
    }
    void bind(List<PolicySpecR27> births){
        subsets.bind(births);
        for(PolicySpecR27 p:births)if(p!=null){
            var trial=submitted.get(p.ast);
            if(trial!=null)trial.put("policy",p.policyHash());
        }
    }
    static void selected(Map<String,Object> stats,List<EvolutionLoopR27.Pending> pending,
                         SuccessiveHalvingR27.Result r){
        collect(stats,KEY,"couplingSelectionR24",pending,r);
        collect(stats,BoardGrowthR24.KEY,"boardSelectionR24",pending,r);
        collect(stats,SubsetGrowthR24.KEY,"subsetSelectionR24",pending,r);
    }
    private static void collect(Map<String,Object> stats,String source,String destination,
                                List<EvolutionLoopR27.Pending> pending,SuccessiveHalvingR27.Result r){
        if(!stats.containsKey(source))return;
        Set<String> tracked=new HashSet<>();
        for(Object obj:(List<?>)stats.get(source)){
            Object id=((Map<?,?>)obj).get("policy");
            if(id instanceof String)tracked.add((String)id);
        }
        Map<String,String> states=new TreeMap<>();
        for(var p:pending)if(p.spec!=null&&tracked.contains(p.spec.policyHash()))
            states.put(p.spec.policyHash(),p.state+"/"+p.reason);
        for(var c:r.retired)if(tracked.contains(c.spec.policyHash()))
            states.put(c.spec.policyHash(),"RETIRED/"+c.retiredRound+"/"+c.retiredReason);
        for(var c:r.survivors)if(tracked.contains(c.spec.policyHash()))
            states.put(c.spec.policyHash(),"SURVIVED_SELECT");
        stats.put(destination,states);
    }
}
