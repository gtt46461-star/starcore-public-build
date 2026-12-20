package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * Ranking control for the robust induction channel. The expression itself was
 * searched on FIT. Only the temperature is selected on expanding prefixes, so
 * none of these scores is a holdout, a confidence bound or certificate evidence.
 * A brief advantage cannot buy extra credit over the original pooled criterion.
 */
final class FitRegimesR24 {
    static final String VERSION="R24_FIT_PREFIX_TEMPERATURE_1";
    static final int PARTS=4;
    final double pooled, worst, forward, safe, penalty;
    final int fit;
    final int[] start=new int[PARTS], end=new int[PARTS], gridIndex=new int[PARTS];
    final double[] gain=new double[PARTS];
    private static void check(boolean value){
        if(!value)throw new IllegalArgumentException("R24_INDUCTION_FIT_REGIMES");
    }
    private static int best(double[] totals){
        int k=0;
        for(int i=1;i<totals.length;i++)if(totals[i]<totals[k])k=i;
        return k;
    }
    static long charge(int maxRows,int width,int depth){
        long finalists=(long)width*(depth-1)+1; // one full beam per depth plus a conditional fit
        return (finalists+1)*maxRows*(1L+ReplayEvaluatorR27.TEMPERATURES.length);
    }
    FitRegimesR24(double[] scores,int[] labels,int fit){
        this.fit=fit;
        check(fit>=SymbolicInductionR24.MIN_ROWS*2/3 && fit<=SymbolicInductionR24.MAX_ROWS*2/3
                &&labels.length>=fit &&scores.length>=10*fit);
        double[] grid=ReplayEvaluatorR27.TEMPERATURES;
        double[] sums=new double[grid.length],z=new double[10],p=new double[10];
        double low=Double.POSITIVE_INFINITY,total=0;
        final double base=StrictMath.log(10);
        for(int b=0;b<PARTS;b++){
            start[b]=b*fit/PARTS;
            end[b]=(b+1)*fit/PARTS;
            // Freeze on strictly preceding rows, including ties in original grid order.
            int chosen=best(sums);
            gridIndex[b]=b==0?-1:chosen;
            double before=sums[chosen];
            for(int t=start[b];t<end[b];t++){
                if((t&15)==0)CooperativeContinuationR26.poll();
                check(labels[t]>=0&&labels[t]<10&&ReplayEvaluatorR27.standardize(scores,t,z));
                for(int k=0;k<grid.length;k++){
                    ReplayEvaluatorR27.softmax(z,grid[k],null,p);
                    sums[k]-=StrictMath.log(Math.max(1e-12,p[labels[t]]));
                }
            }
            if(b==0)continue;
            int n=end[b]-start[b];
            gain[b]=n*base-(sums[chosen]-before);
            low=Math.min(low,gain[b]/n);
            total+=gain[b];
        }
        pooled=fit*base-sums[best(sums)];
        worst=low*fit;
        forward=total*fit/(fit-end[0]);
        // Fixed equal weight between accumulated gain and weakest interval,
        // in the same units as the pooled likelihood. Keep the MDL cost outside.
        safe=Math.min(pooled,(forward+worst)*.5);
        penalty=pooled-safe;
        check(Double.isFinite(penalty)&&penalty>=0);
    }
    Map<String,Object> trace(int[] row,long[] ordinals){
        Map<String,Object> receipt=new LinkedHashMap<>();
        receipt.put("version",VERSION);receipt.put("scope","EXPOSED_TRAIN_FIT_ONLY");
        receipt.put("fit",fit);receipt.put("pooledNats",pooled);
        receipt.put("weakestScaledNats",worst);receipt.put("prefixScaledNats",forward);
        receipt.put("adjustedNats",safe);receipt.put("penaltyNats",penalty);
        List<Map<String,Object>> periods=new ArrayList<>();
        for(int i=0;i<PARTS;i++){
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("from",ordinals[row[start[i]]]);m.put("through",ordinals[row[end[i]-1]]);
            m.put("rows",end[i]-start[i]);m.put("calibrationRows",start[i]);
            m.put("temperature",i==0?null:ReplayEvaluatorR27.TEMPERATURES[gridIndex[i]]);
            m.put("gainNats",i==0?null:gain[i]);
            periods.add(m);
        }
        receipt.put("periods",periods);
        return receipt;
    }

    private static double value(Object n){
        check(n instanceof Number&&Double.isFinite(((Number)n).doubleValue()));
        return ((Number)n).doubleValue();
    }
    private static long integer(Object n){
        check(n instanceof Integer||n instanceof Long);
        return ((Number)n).longValue();
    }
    private static void equal(Object n,double expected){
        check(Math.abs(value(n)-expected)<=1e-10*Math.max(1,Math.abs(expected)));
    }
    /** Verify a resumed proposal using only its registered FIT intervals and
     * immutable aggregate arithmetic. Raw scores are independently replayed
     * during development. A saved result never confers live eligibility. */
    @SuppressWarnings("unchecked")
    static void verify(Map<String,Object> paper){
        check(VERSION.equals(paper.get("fitControl"))&&paper.get("fitStability") instanceof Map);
        Map<String,Object> r=(Map<String,Object>)paper.get("fitStability");
        check(VERSION.equals(r.get("version"))&&"EXPOSED_TRAIN_FIT_ONLY".equals(r.get("scope")));
        long fit=integer(r.get("fit"));
        check(fit==integer(paper.get("fitRows"))&&fit>=SymbolicInductionR24.MIN_ROWS*2/3
                &&fit<=SymbolicInductionR24.MAX_ROWS*2/3);
        check(integer(r.get("examined"))>0&&integer(r.get("examined"))<=
                (long)SymbolicInductionR24.WIDTH*(SymbolicInductionR24.MAX_TERMS-1)+1);
        List<Map<String,Object>> parts=(List<Map<String,Object>>)r.get("periods");
        check(parts!=null&&parts.size()==PARTS);
        double low=Double.POSITIVE_INFINITY,sum=0;
        long prior=Long.MIN_VALUE;
        for(int b=0;b<PARTS;b++){
            Map<String,Object> block=parts.get(b);
            long start=integer(block.get("from")),end=integer(block.get("through"));
            long first=b*fit/PARTS,count=(b+1)*fit/PARTS-first;
            check(start>prior&&end>=start&&integer(block.get("rows"))==count
                    &&integer(block.get("calibrationRows"))==first);
            prior=end;
            if(b==0){
                check(start==integer(paper.get("fitStart"))&&block.containsKey("temperature")&&
                        block.containsKey("gainNats")&&block.get("temperature")==null&&block.get("gainNats")==null);
                continue;
            }
            double tau=value(block.get("temperature"));
            check(Arrays.binarySearch(ReplayEvaluatorR27.TEMPERATURES,tau)>=0);
            double g=value(block.get("gainNats"));
            sum+=g;low=Math.min(low,g/count);
        }
        check(prior==integer(paper.get("fitEnd"))&&prior<integer(paper.get("vetoStart")));
        double forward=sum*fit/(fit-fit/PARTS),worst=low*fit,pooled=value(r.get("pooledNats"));
        equal(r.get("prefixScaledNats"),forward);equal(r.get("weakestScaledNats"),worst);
        double safe=Math.min(pooled,.5*(forward+worst));
        equal(r.get("adjustedNats"),safe);equal(r.get("penaltyNats"),pooled-safe);
        equal(r.get("selectedPriority"),value(paper.get("priority")));
        check(r.get("pooledExpression") instanceof String&&r.get("selected") instanceof String&&
                r.get("selected").equals(paper.get("expression"))&&
                Boolean.valueOf(!r.get("selected").equals(r.get("pooledExpression"))).equals(r.get("changed"))&&
                value(r.get("pooledBest"))>=value(r.get("selectedPriority"))&&value(r.get("selectedPriority"))>0);
        double adjustment=value(paper.get("objective"))-value(r.get("selectedPriority"))-(pooled-safe);
        check(Math.abs(adjustment)<1e-8||Math.abs(adjustment-StrictMath.log(2*SymbolicInductionR24.baseLimit(paper.get("version"))))<1e-8);
    }
}
