package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * R09 asks whether the distribution improved at the SAME physical targets.
 * The two selected positions can differ. Compare all ten aligned physical
 * rows, including rows on which the strategy would abstain. The ten losses
 * are clustered before registering one calendar observation.
 */
final class ExpertFieldGainR24 {
    static final String ABI="TEN_ALIGNED_ROWS_HALF_BRIER_PER_DRAW_1";
    final ResearchGainR30R1 gain;
    int paired,bothRanked,different;
    final int[] matrix=new int[K*K];
    final int[] parentChoices=new int[K],childChoices=new int[K];
    static double loss(double[] probabilities,int[] actual,double[] scratch){
        if(probabilities==null||probabilities.length!=K*K||!ReplayDatasetR27.legal(actual))
            throw new IllegalArgumentException("R24_EXPERT_ASSIGNMENT");
        double sum=0.;
        for(int j=0;j<K;j++){
            System.arraycopy(probabilities,j*K,scratch,0,K);
            double one=FusionStudyR30R1.loss(scratch,actual[j]);
            if(!Double.isFinite(one))throw new IllegalArgumentException("R24_EXPERT_PROBABILITY");
            sum+=one;
        }
        return sum/K;
    }
    ExpertFieldGainR24(PolicySpecR27 a,PolicySpecR27 p,EvalContextR27 ctx){
        int start=ctx.split.selectFrom,end=ctx.split.selectTo;
        var d=ctx.data;
        if(!ExpertBoardR24.eligible(a)||!ExpertBoardR24.eligible(p)||
                ctx.labels!=d.draws||start>=end||ReplayEvaluatorR27.allowedRowsR24(end)!=end||
                a.policyHash().equals(p.policyHash()))throw new IllegalArgumentException("R24_EXPERT_SOURCE");
        gain=new ResearchGainR30R1(d.ordinals[start],d.ordinals[end-1],64,4,200);
        long bytes=BoardFieldR24.bytes(a.ast,d,end)+BoardFieldR24.bytes(p.ast,d,end)+(512L<<10)+96L*(end-start);
        var grant=ctx.cache.memoryBudgetR31().tryAcquire(ABI,MemoryBudgetR31.Kind.RESEARCH,
                bytes,()->Thread.currentThread().isInterrupted());
        if(!grant.acquired())throw new MemoryBudgetR31.CapacityWait(grant.reason);
        try(var lease=grant.lease){
            var left=new BoardFieldR24.Stream(a.ast,d,ctx.cache);
            var right=new BoardFieldR24.Stream(p.ast,d,ctx.cache);
            var scratch=new double[K];
            for(int t=0;t<end;t++){
                if((t&15)==0)CooperativeContinuationR26.poll();
                var x=left.advance(ctx.labels,t,true);
                var y=right.advance(ctx.labels,t,true);
                if(t<start||x==null||y==null||d.causal.placeholder(t)||!d.causal.label(t))continue;
                if(x.issued!=t||y.issued!=t)throw new IllegalStateException("R24_EXPERT_DATE");
                // No arm receives the current result until a later advance.
                double before=loss(left.p,d.draws[t],scratch);
                double after=loss(right.p,d.draws[t],scratch);
                gain.add(d.ordinals[t],before,after);paired++;
                if(left.chosen>=0)parentChoices[left.chosen]++;
                if(right.chosen>=0)childChoices[right.chosen]++;
                if(left.chosen>=0&&right.chosen>=0){
                    bothRanked++;matrix[left.chosen*K+right.chosen]++;
                    if(left.chosen!=right.chosen)different++;
                }
            }
            if(!left.current()||!right.current())throw new ResearchStoreR30R1.StaleResearch();
        }
    }
    static String sites(int[] counts){
        int sites=0;
        for(int n:counts)if(n>0)sites++;
        return String.valueOf(sites);
    }
    String describe(){
        return "十位整盘对照 · 每期同位置十行损失取平均\n可比 "+paired+" 期 · 双方有首选 "+bothRanked+
                " 期 · 其中首选不同 "+different+" 期\n父项首选覆盖 "+sites(parentChoices)+
                " 位 · 子项 "+sites(childChoices)+" 位\n仅用完整日期块计算增益，含未出号预测";
    }
}
