package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardActionPairR24.Window;

/**
 * Discovery scores two transport tensors. Neither that statistic nor
 * whole-field log likelihood determines which path earns the first slot.
 * Compare the end-to-end, independently timed K3 decisions. Different
 * combinations on the same site must be counted as changed decisions.
 * Only observations released by each TRAIN boundary may be consulted.
 */
final class FieldDuelR24 {
    static final String KEY="fieldPathDecisionR24",ABI="TEN_SITE_PATH_TEST_1";
    private FieldDuelR24(){}
    static int ticket(ReplayEvaluatorR27.Trace tr,int t,int[] truth){
        int site=tr.at(t);
        if(site<1||site>K||truth==null||!ReplayDatasetR27.legal(truth))
            throw new IllegalArgumentException("FIELD_DUEL_SITE");
        int mask=0;
        for(int k=0;k<3;k++){
            int d=tr.k3[3*t+k];
            if(d<0||d>=K||(mask&(1<<d))!=0)throw new IllegalArgumentException("FIELD_DUEL_K3");
            mask|=1<<d;
        }
        if(tr.hit[t]!=((mask>>>(truth[site-1]-1))&1))
            throw new IllegalArgumentException("FIELD_DUEL_TRUTH");
        return (site<<10)|mask;
    }
    static Window compare(BoardGrowthR24 g,ReplayEvaluatorR27.Trace prior,
                          ReplayEvaluatorR27.Trace next,int from,int limit){
        var c=g.c;
        if(from<c.split.trainFrom||limit>c.split.trainTo||limit<=from||
                prior.position!=DOMAIN||next.position!=DOMAIN||prior.to!=c.split.trainTo||
                prior.from!=c.split.trainFrom||next.to!=prior.to||next.from!=prior.from||
                prior.temperature!=1.||next.temperature!=1.)
            throw new IllegalArgumentException("FIELD_DUEL_CLOCK");
        var w=new Window();
        for(int t=from;t<limit;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(!g.allowed(t,limit)){w.missing++;continue;}
            if(prior.skipped[t]||next.skipped[t]){
                if(prior.skipped[t]!=next.skipped[t])w.unmatched++;
                w.missing++;continue;
            }
            boolean a=prior.act[t],b=next.act[t];
            int before=a?ticket(prior,t,c.labels[t]):0;
            int after=b?ticket(next,t,c.labels[t]):0;
            w.add(a,b,before!=after,a?prior.hit[t]:0,b?next.hit[t]:0);
        }
        return w;
    }
    static boolean accept(Window a,Window b){
        // The support and grade must also hold on the common calendar.
        // A candidate cannot earn its win solely by changing when it acts.
        if(!BoardActionPairR24.retain(a,b,true))return false;
        for(var w:Arrays.asList(a,b))
            if(w.both<24||100L*(w.childHits-w.addedHits)<(long)WinEnvelopeR24.MIN*w.both)return false;
        return 100L*Math.abs((long)(a.childHits-a.addedHits)*b.both-
                (long)(b.childHits-b.addedHits)*a.both)<3L*a.both*b.both;
    }
    static boolean first(BoardGrowthR24 g,PolicySpecR27 prior,PolicySpecR27 next,Map<String,Object> rec){
        var c=g.c;
        if(!root(prior)||!root(next)||!contract(prior)||!contract(next)||
                prior.meta==null||next.meta==null||prior.meta.generation!=g.generation||
                next.meta.generation!=g.generation||!prior.meta.idea.equals(next.meta.idea)||
                !BoardAdaptiveR24.supports(BoardPreferenceR24.base(prior.ast))||
                !BoardPreferenceR24.base(prior.ast).equals(BoardPreferenceR24.base(next.ast))||
                prior.policyHash().equals(next.policyHash()))
            throw new IllegalArgumentException("FIELD_DUEL_OWNER");
        var test=new LinkedHashMap<String,Object>();rec.put(KEY,test);
        String family=prior.meta.idea;
        test.put("abi",ABI);test.put("scope","H_TRAIN");test.put("family",family);
        test.put("prior",prior.policyHash());test.put("proposal",next.policyHash());
        test.put("independent",false);test.put("formal",false);
        int start=c.split.trainFrom,end=c.split.trainTo;
        long cost=BoardActionPairR24.bill(prior,next,end-start);
        if(c.labels!=c.data.draws||end!=ReplayEvaluatorR27.allowedRowsR24(end)){
            test.put("state","UNAVAILABLE_CLOCK");return false;
        }
        if(!g.budget.quoteR24(cost,cost,false)){test.put("state","WAIT_BUDGET");return false;}
        var req=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                (256L<<10)+512L*c.data.size(),()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        try(var lease=req.lease){
            if(!g.budget.reserveComparisonR24(family,cost)){test.put("state","WAIT_BUDGET");return false;}
            test.put("units",cost);
            var clock=new BoardCalendarR24(c,start,end,MAX_LAG+1,24);
            int begin=clock.cut(2,3),mid=clock.cut(5,6);
            test.put("cuts",Arrays.asList(begin,mid,end));
            var p=ReplayEvaluatorR27.ruleTrainR24(prior,c,1.,end);
            var q=ReplayEvaluatorR27.ruleTrainR24(next,c,1.,end);
            var a=compare(g,p,q,begin,mid);var b=compare(g,p,q,mid,end);
            test.put("early",a.values());test.put("late",b.values());
            boolean ok=accept(a,b);
            test.put("state",ok?"JOINT_BOTH_BLOCKS":"KEEP_PRIOR");
            return ok;
        }
    }
}
