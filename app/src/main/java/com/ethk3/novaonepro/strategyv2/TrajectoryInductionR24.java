package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryTreeR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/**
 * Build trajectories from the individual permutations. A short prefix
 * nominates actual reference slots by predictive lift against a source-only
 * model. Grow two non-commuting paths, compare every candidate on the same
 * two later TRAIN intervals, and open the final veto once. The only data
 * carried across generations are previous path exclusions or extensions.
 */
final class TrajectoryInductionR24 {
    static final int TARGETS=10,LETTERS=PermutationWordR24.ALPHABET,MAX_TRIALS=4*(LETTERS-1);
    private static final int K=10;
    private static final String[] TYPES={OFFSET,ENCOUNTER};
    private static final class Scout {
        final int anchor,first;
        final String kind;
        final int[] wins=new int[100],counts=new int[100],origin=new int[10];
        int fits,tests;
        double lift;
        Scout(int i,int j,String op){anchor=i;first=j;kind=op;}
        void add(boolean train,int[] motion,int winner){
            int mark=motion[anchor];
            double sum=0,chosen=0,refTotal=0,ref=0;
            for(int s=0;s<K;s++){
                int a=TrajectoryTreeR24.token(OFFSET.equals(kind),anchor,s,s,motion[s],mark,1<<s);
                int row=s*K+a;
                if(train){
                    counts[row]++;
                    if(winner==s){wins[row]++;origin[s]++;}
                }else{
                    double base=(origin[s]+.5)/(fits+5.);
                    double q=(wins[row]+5*base)/(counts[row]+5.);
                    double odds=q/(1-q),initial=base/(1-base);
                    sum+=odds;refTotal+=initial;
                    if(winner==s){chosen=odds;ref=initial;}
                }
            }
            if(train)fits++;
            else{tests++;lift+=StrictMath.log(chosen/sum)-StrictMath.log(ref/refTotal);}
        }
        int code(){return first+8*anchor+(OFFSET.equals(kind)?0:80);}
        Map<String,Object> report(){
            Map<String,Object> r=new LinkedHashMap<>();
            r.put("reference",anchor+1);r.put("role",kind);r.put("first",first);
            r.put("fit",fits);r.put("observed",tests);r.put("heldLogGain",lift);
            return r;
        }
    }
    static long ban(int key){
        int index=(key>=80?20:0)+(key%80)/8*2+(key%8)-1;
        if(key<=0||key>154||key%8<1||key%8>2)throw new IllegalArgumentException("R24_TRAIL_BRANCH");
        return 1L<<index;
    }
    private static Scout[] nominate(ReplayDatasetR27 d,int target,int begin,int end,long blocked,int question,
                                    Map<String,Object> plan){
        Scout[] winner=new Scout[2];
        ArrayList<Scout> all=new ArrayList<>();
        for(String kind:TYPES)for(int i=0;i<K;i++)for(int j=1;j<=2;j++)all.add(new Scout(i,j,kind));
        // The inner split is chosen from time metadata only. The fitting
        // table cannot include a label which arrived after this split.
        int split=ResearchSignalR24.fitEnd(d,begin,end);
        if(split<0)return null;
        plan.put("fitEnd",split);
        int[] forward=new int[K],inverse=new int[K],slot=new int[K];
        for(int t=begin;t<end;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            boolean fit=t<split;
            if(d.causal.depth(t)<2||!RankRepairR24.known(d,t,fit?split:end))continue;
            int[] a=d.draws[t-1],b=d.draws[t-2];
            for(int i=0;i<K;i++)slot[b[i]-1]=i;
            int hit=-1;
            for(int i=0;i<K;i++){
                int at=slot[a[i]-1];
                forward[i]=at;inverse[at]=i;
                if(a[i]==d.draws[t][target-1])hit=i;
            }
            if(hit<0)throw new IllegalStateException("R24_TRAJECTORY_PERMUTATION");
            for(Scout x:all)x.add(fit,x.first==1?forward:inverse,hit);
        }
        var summary=new ArrayList<Object>();
        for(Scout x:all){
            if(x.fits<24||x.tests<24)return null;
            int channel=OFFSET.equals(x.kind)?0:1;
            summary.add(Arrays.asList(x.code(),x.lift));
            if((blocked&ban(x.code()))!=0)continue;
            if(winner[channel]==null||x.lift>winner[channel].lift)winner[channel]=x;
        }
        plan.put("firstSteps",summary);
        plan.put("nominations",Arrays.asList(winner[0].report(),winner[1].report()));
        if(question!=0){
            if(winner[0].code()==question||winner[1].code()==question){
                plan.put("intake","ALREADY_NOMINATED");
            }else{
                for(Scout x:all)if(x.code()==question&&(blocked&ban(question))==0){
                    plan.put("intake","COMPETING_RELATION");plan.put("additional",x.report());
                    return new Scout[]{winner[0],winner[1],x};
                }
                throw new IllegalStateException("R24_NOMINATION_MISMATCH");
            }
        }
        return winner;
    }
    static PolicySpecR27 policy(Node n,int target,int gen){
        return new PolicySpecR27(n,target,PolicySpecR27.Rule.SCORE_QUANTILE,0,OpportunityClockR24.RATE,1,
                false,0,0,IdeaFamilyR27.meta("I05",TrajectoryStudyR24.OP,gen,
                (long)target<<32|((long)n.kids[0].ints[0]<<16)|n.kids[0].ints[1],
                "用训练前段拟合位置关系，按后续分段比较轨迹前缀和十种候选的条件赔率 "+n));
    }
    static Trace trace(EvalContextR27 c,PolicySpecR27 spec,int from,int end,Cut cut){
        return trace(c,spec,from,end,cut,null);
    }
    private static Trace trace(EvalContextR27 c,PolicySpecR27 spec,int from,int end,Cut cut,Audit audit){
        // Local counterfactual only. The normal asset still goes through
        // FormulaExecutionR24 and the original scoped labelled evaluator.
        if(c.labels!=c.data.draws||from<c.split.trainFrom||end>c.split.selectTo||from>=end)
            throw new IllegalArgumentException("R24_TRAJECTORY_TRACE");
        var request=c.cache.memoryBudgetR31().tryAcquire(TrajectoryStudyR24.KEY,MemoryBudgetR31.Kind.RESEARCH,
                BYTES+80L*end,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease){
            double[] values=new double[10*end];
            TrajectoryTreeR24.fill(spec.ast,c.data,spec.position,c.labels,end,values,cut,audit);
            try(var input=PolicyAstR27.ScopedScoresR31.legacy(values)){
                return ReplayEvaluatorR27.runScopedR31(spec,input,c.data,c.labels,1,from,end);
            }
        }
    }

    private final EvalContextR27 ctx;
    private final int[] bounds;
    private final int target,generation;
    private final List<Object> trials=new ArrayList<>();
    private double benefit=Double.NEGATIVE_INFINITY;
    private PolicySpecR27 best;
    private Trace baseline;
    private final Set<Integer> tried=new HashSet<>();
    private TrajectoryInductionR24(EvalContextR27 c,int[] v,int target,int gen){
        ctx=c;bounds=v;this.target=target;generation=gen;
    }
    private static Scout seed(Scout[] choices,Node n){
        for(var x:choices)if(x.kind.equals(n.op)&&n.kids[0].ints[0]==x.anchor+1&&
                (n.kids[0].ints[1]&7)==x.first)return x;
        throw new IllegalStateException("R24_MISSING_TRAJECTORY_SEED");
    }
    private void grow(Scout seed,int prefix){
        for(int letter=1;letter<=LETTERS;letter++){
            CooperativeContinuationR26.poll();
            int word=PermutationWordR24.append(prefix,letter);
            if(!PermutationWordR24.valid(PermutationWordR24.PATH,seed.anchor+1,word))continue;
            if(!tried.add(seed.code()<<16|word))continue;
            Node n=op(seed.kind,leaf(PermutationWordR24.PATH,seed.anchor+1,word));
            var s=policy(n,target,generation);
            if(baseline==null)baseline=trace(ctx,s,bounds[0],bounds[3],Cut.SOURCE_ONLY);
            Trace candidate=trace(ctx,s,bounds[0],bounds[3],Cut.NO_RECURSION);
            Map<String,Object> details=new LinkedHashMap<>();
            details.put("start",seed.code());details.put("word",word);
            details.put("program",s.policyHash());
            trials.add(details);
            var a=ArrivalFitnessR24.range(ctx,baseline,candidate,bounds[1],bounds[2],bounds[2]);
            var b=ArrivalFitnessR24.range(ctx,baseline,candidate,bounds[2],bounds[3],bounds[3]);
            details.put("support",Arrays.asList(a.overlap,b.overlap));
            details.put("changed",Arrays.asList(a.changes,b.changes));
            if(!a.adequate()||!b.adequate()){
                details.put("state","INSUFFICIENT_COMMON_EVIDENCE");continue;
            }
            double score=Math.min(a.value(),b.value());
            details.put("worst",score);details.put("paired",Arrays.asList(a.score,b.score));
            details.put("uniform",Arrays.asList(a.absolute,b.absolute));
            details.put("state","MEASURED");
            if(best==null||score>benefit||score==benefit&&s.policyHash().compareTo(best.policyHash())<0){
                best=s;benefit=score;
            }
        }
    }
    static PolicySpecR27 induce(EvalContextR27 ctx,int gen,int target,long blocked,int extension,int question,
                                 Map<String,Object> plan){
        int[] v=ArrivalStudyR24.cuts(ctx.data,ctx.split.trainFrom,ctx.split.trainTo);
        if(v==null){plan.put("state","NO_VISIBLE_PREFIX");return null;}
        plan.put("cuts",Arrays.asList(v[0],v[1],v[2],v[3],v[4]));plan.put("visible",v[5]);
        var nominated=nominate(ctx.data,target,v[0],v[1],blocked,question,plan);
        if(nominated==null){plan.put("state","INSUFFICIENT_MOVEMENT_HISTORY");return null;}
        var search=new TrajectoryInductionR24(ctx,v,target,gen);
        plan.put("trials",search.trials);
        for(Scout s:nominated)search.grow(s,s.first);
        if(search.best==null){plan.put("state","NO_COMMON_WINDOWS");return null;}
        // Revisit a retained path only when independently nominated again.
        // Otherwise extend the current TRAIN winner. In either case it must
        // win this generation's equal-calendar competition from scratch.
        var n=search.best.ast;
        Scout seed=seed(nominated,n);
        int next=n.kids[0].ints[1];
        if(extension>0&&(extension>>>16)==seed.code()){
            int observed=extension&65535;
            if(PermutationWordR24.length(observed)<PermutationWordR24.LIMIT){
                next=observed;plan.put("extends",extension);
            }
        }
        search.grow(seed,next);
        if(search.trials.size()>MAX_TRIALS)throw new IllegalStateException("R24_TRAJECTORY_TRIALS");
        PolicySpecR27 policy=search.best;
        var w=policy.ast.kids[0];
        int code=seed(nominated,policy.ast).code();
        plan.put("choseQuestion",code==question);
        plan.put("path",(code<<16)|w.ints[1]);plan.put("child",policy.policyHash());
        plan.put("trainRank",search.benefit);
        // The winning program is frozen before opening the veto period.
        Audit audit=new Audit();
        var full=trace(ctx,policy,v[0],v[4],Cut.FULL,audit);
        plan.put("growth",audit.growth.summary());
        var base=trace(ctx,policy,v[0],v[4],Cut.SOURCE_ONLY);
        var tail=ArrivalFitnessR24.range(ctx,base,full,v[3],v[4],v[4]);
        plan.put("tail",tail.summary());
        plan.put("trainGain",search.benefit>0&&tail.stronger());
        plan.put("state","PROPOSED");
        return policy;
    }
}
