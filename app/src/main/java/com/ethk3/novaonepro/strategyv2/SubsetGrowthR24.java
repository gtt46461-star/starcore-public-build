package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.SubsetTransportR24.*;
import static com.ethk3.novaonepro.strategyv2.CouplingAxesR24.boundaries;
import static com.ethk3.novaonepro.strategyv2.CouplingAxesR24.usable;

/**
 * Choose the two operands from observed transitions of the whole board,
 * not from an enumeration of winning tickets. For U: t-1 -> t-2 and
 * V: t -> t-1, the contingency table counts U^-1 V(G) for each group G.
 * Its highest-order projection is compared across two disjoint clocks.
 * Only a subsequent replay of the new program can measure its hit rate.
 */
final class SubsetGrowthR24 {
    static final String KEY="subsetGrowthR24", REWIRE="R24_SUBSET_REWIRE";
    private final EvalContextR27 c;
    private final CreationBudgetR31 budget;
    private final Map<String,Object> stats;
    private final int generation;
    private final Set<String> named=new HashSet<>();
    private final List<Map<String,Object>> trials=new ArrayList<>();
    private final Map<Node,Map<String,Object>> submitted=new IdentityHashMap<>();
    SubsetGrowthR24(EvalContextR27 c,CreationBudgetR31 budget,int generation,Map<String,Object> stats){
        this.c=c;this.budget=budget;this.generation=generation;this.stats=stats;
    }
    static final class Table {
        final Space s;
        final int[] count;
        int n;
        Table(int k){s=space(k);count=new int[s.size*s.size];}
        void learn(int[] step){
            // Map the carrier set in the new draw back through both
            // permutations. One complete draw increments n exactly once.
            for(int i=0;i<s.size;i++){
                int z=0;
                for(int a=0;a<s.k;a++)z|=1<<step[s.slots[i*s.k+a]];
                count[i*s.size+s.index[z]]++;
            }
            n++;
        }
        void project(int row,double[] out){
            Arrays.fill(out,0.);
            int m=s.size;
            for(int x=0;x<m;x++){
                int observations=count[row*m+x];if(observations==0)continue;
                for(int j=0;j<m;j++)out[j]+=observations*s.projection[x*m+j];
            }
        }
    }
    static Table[] part(EvalContextR27 c,int from,int end){
        if(from<c.split.trainFrom||end>c.split.trainTo||from>=end||
                ReplayEvaluatorR27.allowedRowsR24(end)!=end)throw new IllegalArgumentException("SUBSET_FIT_RANGE");
        Table[] tables={new Table(2),new Table(3)};
        int[] inv=new int[K],old=new int[K],recent=new int[K],step=new int[K];
        for(int t=from;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            if(!usable(c,t,end))continue;
            int[] a=c.data.draws[t-2],b=c.data.draws[t-1],y=c.labels[t];
            AllocationLossR24.checkPermutation(y);
            for(int i=0;i<K;i++){old[a[i]-1]=i;recent[b[i]-1]=i;}
            for(int i=0;i<K;i++)inv[old[b[i]-1]]=i;
            for(int i=0;i<K;i++)step[i]=inv[recent[y[i]-1]];
            for(var table:tables)table.learn(step);
        }
        return tables;
    }
    static final class Pick {
        int g,r,order,views;
        double score,agreement,early,late;
    }
    private static String signature(int target,int g,int r){return target+"/"+g+"/"+r;}
    static Pick propose(Table early,Table late,int target,Set<String> used,PolicySpecR27 parent){
        var s=early.s;
        var result=new Pick();
        if(early.n<48||late.n<48)return result;
        int base=target-1,oldG=parent==null?0:turn(parent.ast.ints[0],base);
        int oldR=parent==null?0:turn(parent.ast.ints[1],base);
        double[] x=new double[s.size],y=new double[s.size];
        for(int i=0;i<s.size;i++){
            if((s.sets[i]&(1<<base))==0)continue;
            CooperativeContinuationR26.poll();
            early.project(i,x);late.project(i,y);
            double ss=early.n,tt=late.n,st=0.;
            for(int j=0;j<s.size;j++){
                ss+=x[j]*x[j];tt+=y[j]*y[j];st+=x[j]*y[j];
            }
            result.views++;
            if(!(st>0.))continue;
            // Require agreement of the entire projected row before
            // giving *any* of its receiving groups credit. Within it
            // use only directions reproduced in both time intervals.
            double match=st/StrictMath.sqrt(ss*tt);
            for(int j=0;j<s.size;j++){
                int g=s.sets[i],r=s.sets[j];
                if(parent!=null){
                    // The lineage must still be identifiable in the graph,
                    // while at least one actual operand changes.
                    if(Integer.bitCount(g&oldG)+Integer.bitCount(r&oldR)<2||
                            g==oldG&&r==oldR)continue;
                }
                if(x[j]*y[j]<=0.)continue;
                double strength=Math.min(Math.abs(x[j])/StrictMath.sqrt(ss),Math.abs(y[j])/StrictMath.sqrt(tt));
                double merit=match*strength;
                if(merit<=result.score||used.contains(signature(target,g,r)))continue;
                result.score=merit;result.order=s.k;result.g=g;result.r=r;
                result.agreement=match;result.early=x[j]/early.n;result.late=y[j]/late.n;
            }
        }
        return result;
    }
    static boolean belongs(PolicySpecR27 p){
        return p!=null&&p.meta!=null&&"I05".equals(p.meta.idea)&&valid(p.ast)
                &&("GENERATE".equals(p.meta.operator)||REWIRE.equals(p.meta.operator));
    }
    /** Whole-board counterpart. The probe and generator book their
     * own actual work and follow ONE executable through the two ledgers. */
    PolicySpecR27 joint(BoardGrowthR24 board,StatsR27.SplitMix rng){
        int end=c.split.trainTo;
        if(end-c.split.trainFrom<300||ReplayEvaluatorR27.allowedRowsR24(end)!=end)return null;
        long cost=8192L*end+4194304L;
        if(!budget.quoteR24(cost,cost,false)||!budget.reserveComparisonR24("I05",cost))return null;
        var rec=new LinkedHashMap<String,Object>();
        rec.put("generation",generation);rec.put("target",0);rec.put("units",cost);
        rec.put("scope","H_TRAIN");rec.put("independent",false);rec.put("formal",false);
        rec.put("domain",BoardCohortR24.OP);trials.add(rec);stats.put(KEY,trials);
        int cue=CohortDiscoveryR24.propose(board,rec);
        var p=board.cohort(rng,cue);
        if(p==null){rec.put("state","NO_JOINT_PROGRAM");return null;}
        rec.put("state","PROPOSED");submitted.put(p.ast,rec);
        return p;
    }
    PolicySpecR27 create(int target,StatsR27.SplitMix r,PolicySpecR27 parent){
        int from=c.split.trainFrom,end=c.split.trainTo;
        if(end-from<240||target<1||target>K||ReplayEvaluatorR27.allowedRowsR24(end)!=end)return null;
        if(parent!=null&&(!belongs(parent)||parent.position!=target||parent.meta.generation>=generation))return null;
        long cost=8192L*end+4194304L;
        if(!budget.quoteR24(cost,cost,false)||!budget.reserveComparisonR24("I05",cost))return null;
        var rec=new LinkedHashMap<String,Object>();
        rec.put("generation",generation);rec.put("target",target);rec.put("units",cost);
        rec.put("scope","H_TRAIN");rec.put("independent",false);rec.put("formal",false);
        if(parent!=null)rec.put("parent",parent.policyHash());
        trials.add(rec);stats.put(KEY,trials);
        int[] ab=boundaries(c);
        if(ab==null){rec.put("state","NO_INPUT_CLOCK");return null;}
        rec.put("split",Arrays.asList(from,ab[0],ab[1],end));
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                384L<<10,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(var lease=request.lease){
            var seed=part(c,from,ab[0]);var next=part(c,ab[0],ab[1]);
            rec.put("samples",Arrays.asList(seed[0].n,next[0].n));
            var pair=propose(seed[0],next[0],target,named,parent);
            var triple=propose(seed[1],next[1],target,named,parent);
            rec.put("views",Arrays.asList(pair.views,triple.views));
            rec.put("comparisons",Arrays.asList(pair.score,triple.score));
            var best=pair.score>triple.score?pair:triple;
            if(best.order==0){rec.put("state","UNSUPPORTED");return null;}
            // Operators encode relative masks. Generic retargeting must
            // still contain the target inside the receiving set.
            Node root=leaf(best.order==2?PAIR:TRIPLE,turn(best.g,K-target+1),turn(best.r,K-target+1));
            var origin=IdeaFamilyR27.meta("I05",parent==null?"GENERATE":REWIRE,generation,r.state,
                    SubsetTransportR24.describe(root,target)+" · 分段 "+seed[0].n+"+"+next[0].n,
                    parent==null?new String[0]:new String[]{parent.policyHash()});
            PolicySpecR27 spec=new PolicySpecR27(root,target,PolicySpecR27.Rule.SCORE_QUANTILE,0.,.30,1.,
                    false,0.,0.,origin);
            if(!BirthGateR27.candidateContract(spec).ok||!FormulaMechanismR24.structural(spec)){
                rec.put("state","INVALID_CONTRACT");return null;
            }
            rec.put("order",best.order);rec.put("receiver",best.g);rec.put("context",best.r);
            rec.put("rowAgreement",best.agreement);rec.put("components",Arrays.asList(best.early,best.late));
            rec.put("state","PROPOSED");
            named.add(signature(target,best.g,best.r));submitted.put(root,rec);
            return spec;
        }
    }
    void bind(List<PolicySpecR27> births){
        for(var p:births)if(p!=null){
            var rec=submitted.get(p.ast);
            if(rec!=null)rec.put("policy",p.policyHash());
        }
    }
}
