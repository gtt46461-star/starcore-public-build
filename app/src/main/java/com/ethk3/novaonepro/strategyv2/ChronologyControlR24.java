package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyContrastR24.ratio;

/**
 * A falsification pass on exposed development rows only. No refit, no
 * substitution of the best lag, and no probability of future success.
 * Shifts use later labels in the same continuous SELECT segment only for
 * negative controls. They never appear in the predictor or training set.
 */
final class ChronologyControlR24 {
    private static final int[] SHIFTS={1,2,3,5,8,13,21,32};
    static long units(int n){return (1L+SHIFTS.length)*n;}
    static final class Block {
        int available,acts,hits;
        double score;
        void observe(ReplayEvaluatorR27.Trace t,int i){
            if(t.skipped[i])return;
            available++;
            double p=t.pActual[i];
            if(!Double.isFinite(p)||p<0||p>1)throw new IllegalStateException("R24_CHRONOLOGY_LABEL");
            score+=StrictMath.log(10*Math.max(1e-12,p));
            if(t.act[i]){acts++;hits+=t.hit[i];}
        }
        Map<String,Object> summary(){
            Map<String,Object> x=new LinkedHashMap<>();
            x.put("available",available);x.put("actions",acts);x.put("hits",hits);
            x.put("rate",ratio(hits,acts));x.put("logGainNats",score);
            return x;
        }
    }
    static final class Verdict {
        final Map<String,Object> audit;
        final String cause;
        Verdict(Map<String,Object> m,String reason){
            audit=m;cause=reason;audit.put("verdict",cause);
        }
        boolean passed(){return "NO_REFUTATION".equals(cause);}
    }
    // A cold cursor stores totals, not live controls. Check the original
    // partition and shifted-label denominators before using its verdict.
    private static Block reopen(Object raw,int n){
        Map<String,Object> s=InductionReadbackR24.row(raw);
        Block b=new Block();
        b.available=InductionReadbackR24.count(s,"available",n);
        b.acts=InductionReadbackR24.count(s,"actions",b.available);
        b.hits=InductionReadbackR24.count(s,"hits",b.acts);
        b.score=InductionReadbackR24.finite(s.get("logGainNats"));
        InductionReadbackR24.check(b.score>=b.available*StrictMath.log(1.e-11)-1.e-7
                &&b.score<=b.available*StrictMath.log(10.)+1.e-7);
        InductionReadbackR24.same(s,b.summary());
        return b;
    }
    private static void parts(Block sum,Block a,Block b){
        InductionReadbackR24.check(sum.available==a.available+b.available&&sum.acts==a.acts+b.acts
                &&sum.hits==a.hits+b.hits&&InductionReadbackR24.close(sum.score,a.score+b.score));
    }
    static Verdict reopen(Object raw,InductionReadbackR24.Score total,long attempts){
        Map<String,Object> x=InductionReadbackR24.row(raw);
        List<?> stages=InductionReadbackR24.list(x.get("folds"),4);
        Block[] b=new Block[4];
        int n=total.n;
        for(int j=0;j<4;j++){
            int start=(j*n+3)/4,end=((j+1)*n+3)/4;
            b[j]=reopen(stages.get(j),end-start);
        }
        Block early=reopen(x.get("earlier"),(n+1)/2),recent=reopen(x.get("later"),n/2);
        parts(early,b[0],b[1]);parts(recent,b[2],b[3]);
        InductionReadbackR24.check(attempts>0&&early.available+recent.available==total.valid
                &&early.acts+recent.acts==total.acts&&early.hits+recent.hits==total.hits);
        if(total.valid>0)InductionReadbackR24.check(InductionReadbackR24.close(
                (early.score+recent.score)/total.valid,StrictMath.log(10.)-total.loss));
        List<?> shifts=InductionReadbackR24.list(x.get("shifts"),SHIFTS.length);
        int usable=0,lost=0;
        for(int j=0;j<SHIFTS.length;j++){
            Map<String,Object> obs=InductionReadbackR24.row(shifts.get(j));
            int k=InductionReadbackR24.count(obs,"opportunities",Math.min(total.acts,Math.max(0,n-SHIFTS[j])));
            int aligned=InductionReadbackR24.count(obs,"actualHits",Math.min(k,total.hits));
            int shifted=InductionReadbackR24.count(obs,"controlHits",k);
            InductionReadbackR24.check(obs.size()==4&&InductionReadbackR24.count(obs,"offset",n+SHIFTS[j])==SHIFTS[j]
                    &&k-aligned<=total.acts-total.hits);
            if(k>=30){usable++;if(shifted>=aligned)lost++;}
        }
        Map<String,Object> paper=new LinkedHashMap<>();
        paper.put("version","R24_CHRONOLOGY_1");paper.put("role","SELECT_FALSIFICATION_ONLY");
        paper.put("folds",stages);paper.put("earlier",early.summary());paper.put("later",recent.summary());
        paper.put("shifts",shifts);paper.put("usable",usable);paper.put("notBeaten",lost);
        Verdict v=conclude(paper,early,recent,attempts,usable,lost);
        InductionReadbackR24.same(x,v.audit);
        return v;
    }
    static Verdict run(EvalContextR27 c,ReplayEvaluatorR27.Trace t,long attempts){
        PolicyContrastR24.requireSelect(t,c);
        if(attempts<1)throw new IllegalArgumentException("R24_SEARCH_COUNT");
        int start=c.split.selectFrom,n=t.to-start;
        Block[] blocks={new Block(),new Block(),new Block(),new Block()};
        Block early=new Block(),recent=new Block();
        int[] paired=new int[SHIFTS.length],aligned=new int[SHIFTS.length],shifted=new int[SHIFTS.length];
        for(int i=start;i<t.to;i++){
            if((i&31)==0)CooperativeContinuationR26.poll();
            int part=(i-start)*4/n;
            blocks[part].observe(t,i);(part<2?early:recent).observe(t,i);
            if(t.skipped[i]||!t.act[i])continue;
            if(!c.data.causal.label(i))throw new IllegalStateException("R24_UNREVEALED_ACT");
            int mask=0;
            for(int j=0;j<3;j++){
                int digit=t.k3[3*i+j];
                if(digit<0||digit>=10)throw new IllegalStateException("R24_CHRONOLOGY_K3");
                mask|=1<<digit;
            }
            int actual=c.labels[i][t.position-1]-1;
            if(Integer.bitCount(mask)!=3||((mask>>actual)&1)!=t.hit[i])
                throw new IllegalStateException("R24_CHRONOLOGY_MISMATCH");
            for(int k=0;k<SHIFTS.length;k++){
                int j=i+SHIFTS[k];
                if(j>=t.to||!c.data.causal.label(j)||!c.data.causal.consecutive(j,SHIFTS[k]))continue;
                paired[k]++;aligned[k]+=t.hit[i];
                shifted[k]+=(mask>>(c.labels[j][t.position-1]-1))&1;
            }
        }
        List<Object> stages=new ArrayList<>(),comparisons=new ArrayList<>();
        for(Block b:blocks)stages.add(b.summary());
        int comparisonsMade=0,losses=0;
        for(int k=0;k<SHIFTS.length;k++){
            Map<String,Object> item=new LinkedHashMap<>();
            item.put("offset",SHIFTS[k]);item.put("opportunities",paired[k]);
            item.put("actualHits",aligned[k]);item.put("controlHits",shifted[k]);
            if(paired[k]>=30){
                comparisonsMade++;
                if(shifted[k]>=aligned[k])losses++;
            }
            comparisons.add(item);
        }
        Map<String,Object> paper=new LinkedHashMap<>();
        paper.put("version","R24_CHRONOLOGY_1");paper.put("role","SELECT_FALSIFICATION_ONLY");
        paper.put("folds",stages);paper.put("earlier",early.summary());paper.put("later",recent.summary());
        paper.put("shifts",comparisons);paper.put("usable",comparisonsMade);paper.put("notBeaten",losses);
        // Additional description length for repeated search. This is not
        // a test level, alpha spend, or an independent confirmation look.
        return conclude(paper,early,recent,attempts,comparisonsMade,losses);
    }
    private static Verdict conclude(Map<String,Object> paper,Block early,Block recent,
                                    long attempts,int comparisonsMade,int losses){
        double cost=StrictMath.log((double)attempts)+StrictMath.log(attempts+1.);
        paper.put("attempt",attempts);paper.put("searchCostNats",cost);
        if(early.acts<15||recent.acts<15||comparisonsMade<4)return new Verdict(paper,"INSUFFICIENT_FOLD_SUPPORT");
        if(recent.score<=0||recent.hits<=StatsR27.BASE*recent.acts)return new Verdict(paper,"RECENT_REVERSAL");
        if(early.score<=0||early.hits<=StatsR27.BASE*early.acts)return new Verdict(paper,"EARLY_REVERSAL");
        if(early.score+recent.score<=cost)return new Verdict(paper,"INSUFFICIENT_SEARCH_GAIN");
        if(losses*2>=comparisonsMade)return new Verdict(paper,"TEMPORAL_ALIGNMENT_UNRESOLVED");
        return new Verdict(paper,"NO_REFUTATION");
    }
}
