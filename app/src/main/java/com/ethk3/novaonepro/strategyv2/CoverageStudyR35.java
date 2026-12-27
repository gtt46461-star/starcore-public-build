package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.QUANTILE_WINDOW;

/** Prespecified development schedules on the same pre-label distributions.
 * Every arm keeps the published physical site and sorted K3. Neither
 * counterfactual arm is a candidate, a training label, or an authorization. */
final class CoverageStudyR35 {
    static final String KEY="coverageExperimentR35";
    private static final String SCOPE="H_SELECT_K3_ORIGINAL_CALENDAR75_ALL_V1";
    private CoverageStudyR35(){}
    private static void check(boolean v){
        if(!v)throw new IllegalStateException("R35_INVALID_COVERAGE_EXPERIMENT");
    }
    static String band(int acts,int rows){
        check(rows>0&&acts>=0&&acts<=rows);
        long n=100L*acts;
        if(n<15L*rows)return "LT15";
        if(n<30L*rows)return "15_LT30";
        if(n<=60L*rows)return "30_TO60";
        return n==100L*rows?"FULL":"GT60";
    }
    private static int tier(int hits,int acts){
        if(acts>0)for(int t:new int[]{40,37,35,34})if(100L*hits>=(long)t*acts)return t;
        return 0;
    }
    private static final class Arm{
        final WinEnvelopeR24 windows=new WinEnvelopeR24();
        final StatsR27.Moments diff=new StatsR27.Moments();
        final int[] count=new int[10],win=new int[10];
        final double[] mass=new double[10];
        int acts,hits,shared,longest,losses;
        double brier;
        void add(boolean use,boolean actual,int hit,double confidence){
            diff.add(((use?1:0)-(actual?1:0))*(hit-StatsR27.BASE));
            if(!use)return;
            if(actual)shared++;
            acts++;hits+=hit;
            losses=hit==1?0:losses+1;longest=Math.max(longest,losses);
            windows.add(hit==1);
            double error=confidence-hit;
            brier+=error*error;
            int bin=Math.min(9,(int)(confidence*10));
            count[bin]++;win[bin]+=hit;mass[bin]+=confidence;
        }
        List<Object> values(int rows,int nativeLevel){
            double ece=0;
            for(int k=0;k<10;k++)ece+=Math.abs(win[k]-mass[k]);
            var stability=windows.review(acts,hits);
            return Arrays.asList(rows,acts,hits,shared,longest,band(acts,rows),tier(hits,acts),
                    stability.reason,stability.facts.get("sustainedTier"),nativeLevel,
                    acts>0?brier/acts:null,acts>0?ece/acts:null,
                    diff.mean,EvolutionLoopR27.fin(diff.lcb(StatsR27.Z95_ONE_SIDED)));
        }
    }
    /** Rate 0.75 is a requested empirical quantile. Never inflate the
     * achieved rate to that target on ties, long gaps or warm-up. */
    static List<Object> measure(PolicySpecR27 spec,ReplayEvaluatorR27.Trace t,ReplayDatasetR27 d,int from,int to){
        check(t.position==spec.position&&t.from<=from&&to<=t.to&&to<=d.size()&&from<to);
        var calendar=new ScoreCalendarR24();
        var ring=new double[QUANTILE_WINDOW];int head=0,count=0;
        var ordinary=new Arm();var wide=new Arm();var all=new Arm();
        for(int i=Math.max(t.from,from-QUANTILE_WINDOW);i<to;i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            if(d.causal.reset(i)){calendar.clear();count=head=0;}
            if(t.skipped[i]){
                if(i>=from){
                    ordinary.diff.add(0.);wide.diff.add(0.);all.diff.add(0.);
                }
                continue;
            }
            double mass=t.pHit[i];check(mass>=0&&mass<=1);
            boolean planned=calendar.decide(d.ordinals[i],mass,ring,head,count,.75);
            ring[head]=mass;head=(head+1)%QUANTILE_WINDOW;
            if(count<QUANTILE_WINDOW)count++;
            if(i<from)continue;
            int site=t.at(i);
            int a=t.k3[3*i],b=t.k3[3*i+1],c=t.k3[3*i+2];
            check(site>=1&&site<=10&&0<=a&&a<b&&b<c&&c<10&&d.causal.label(i)&&!d.causal.placeholder(i));
            int truth=d.draws[i][site-1]-1;
            int hit=truth==a||truth==b||truth==c?1:0;
            check(truth>=0&&truth<10&&t.hit[i]==hit);
            ordinary.add(t.act[i],t.act[i],hit,mass);
            wide.add(planned,t.act[i],hit,mass);
            all.add(true,t.act[i],hit,mass);
        }
        int rows=to-from;
        var score=ReplayScoreR27.of(SplitR27.SELECT,t,from,to);
        check(score.nAct==ordinary.acts&&score.hits==ordinary.hits
                &&score.skippedGap+all.acts==rows&&ordinary.longest==score.maxLosingStreak);
        var profile=StableSelectionR24.assess(spec,t,from,to,score,ReplayScoreR27.constantBrier(t,from,to),d);
        return Arrays.asList(ordinary.values(rows,StableSelectionR24.level(profile)),wide.values(rows,0),all.values(rows,0));
    }
    static void record(Map<String,Object> stats,List<Map<String,Object>> trials,
                       SuccessiveHalvingR27.Result selection,EvalContextR27 ctx,int generation){
        if(trials.isEmpty())return;
        var result=new LinkedHashMap<String,Object>();
        int n=ctx.split.selectSize();
        var detail=new ArrayList<Object>();int measured=0,stable=0;
        long[][] counts=new long[3][5];
        var rejected=new HashMap<String,SuccessiveHalvingR27.Candidate>();
        for(var c:selection.retired)rejected.put(c.spec.policyHash(),c);
        for(var row:trials){
            if(!(row.get("coverage") instanceof List))continue;
            measured++;
            var arms=(List<?>)row.get("coverage");
            check(arms.size()==3);
            for(int i=0;i<3;i++){
                var arm=(List<?>)arms.get(i);
                var sum=counts[i];
                int acts=number(arm.get(1)),hits=number(arm.get(2));
                check(number(arm.get(0))==n&&hits>=0&&hits<=acts&&band(acts,n).equals(arm.get(5))
                        &&number(arm.get(3))<=acts);
                sum[0]+=n;sum[1]+=acts;sum[2]+=hits;sum[3]+=number(arm.get(3));
                if(100L*acts>60L*n)sum[4]++;
                if(i==0&&number(arm.get(9))==2)stable++;
            }
            var c=rejected.get(row.get("child"));
            if(c!=null)detail.add(Arrays.asList(row.get("slot"),c.retiredRound,c.retiredReason));
        }
        result.put("scope",SCOPE);result.put("independent",false);result.put("authorization",false);
        result.put("generation",generation);result.put("dataset",ctx.data.datasetHash);
        result.put("calendar",n);result.put("evaluated",measured);result.put("excluded",detail);
        result.put("schedules",Arrays.asList("NATIVE","CALENDAR_75","ALL_VISIBLE"));
        result.put("columns",Arrays.asList("scheduled","acted","hits","commonWithNative","longestLoss","band","winTier",
                "windowResult","sustainedTier","nativeStableGrade","brierActed","eceActed","uDelta","uDeltaLower"));
        var sums=new ArrayList<Object>();
        for(var a:counts)sums.add(Arrays.asList(a[0],a[1],a[2],a[3],a[4]));
        result.put("sumColumns",Arrays.asList("scheduled","acted","hits","commonWithNative","overSixtyPolicies"));
        result.put("policyRows",sums);result.put("nativeStable",stable);
        var nomination=(Map<?,?>)stats.get(BoardNominationR24.KEY);
        result.put("nominationPool",nomination.get("boards"));
        result.put("nominated",nomination.get("challenger")==null?0:1);
        result.put("nominatedStable",nomination.get("grade") instanceof Number&&number(nomination.get("grade"))==2);
        result.put("cohort",((List<?>)stats.get(DevelopmentPairsR35.KEY)).get(1));
        stats.put(KEY,result);
    }
    private static int number(Object v){
        check(v instanceof Number);
        int n=((Number)v).intValue();
        check(n>=0&&n==((Number)v).doubleValue());return n;
    }
    static void append(StringBuilder text,Map<String,Object> record,int gen,String dataset){
        if(!record.containsKey(KEY))return;
        var m=(Map<?,?>)record.get(KEY);
        var board=(Map<?,?>)record.get(BoardNominationR24.KEY);
        check(SCOPE.equals(m.get("scope"))&&gen==number(m.get("generation"))
                &&Objects.equals(dataset,m.get("dataset"))&&Boolean.FALSE.equals(m.get("independent"))
                &&Boolean.FALSE.equals(m.get("authorization"))&&board!=null);
        int measured=number(m.get("evaluated")),calendar=number(m.get("calendar"));
        check(calendar==number(board.get("to"))-number(board.get("from"))
                &&number(board.get("boards"))==number(m.get("nominationPool"))
                &&number(m.get("nominated"))==(board.get("challenger")==null?0:1)
                &&number(m.get("nativeStable"))<=measured
                &&Objects.equals(m.get("nominatedStable"),board.get("grade") instanceof Number&&number(board.get("grade"))==2)
                &&m.get("cohort") instanceof String&&((String)m.get("cohort")).matches("[0-9a-f]{64}"));
        var sums=(List<?>)m.get("policyRows");
        check(sums.size()==3);
        String[] names={"原策略","75% 分位试验","全部可见期"};
        text.append("\n覆盖率开发对照 · ").append(measured).append(" 条策略，共用 ").append(calendar)
                .append(" 期，重复使用的开发样本不计入独立未来验证");
        int original=0;
        for(int i=0;i<3;i++){
            var row=(List<?>)sums.get(i);
            int n=number(row.get(0)),acts=number(row.get(1)),hits=number(row.get(2));
            int both=number(row.get(3)),high=number(row.get(4));
            if(i==0)original=acts;
            check(n==(long)measured*calendar&&acts<=n&&hits<=acts&&high<=measured
                    &&both<=acts&&both<=original&&(i==1||both==original));
            text.append("\n").append(names[i]).append(" · 按策略累计出号 ").append(acts).append(" / ").append(n)
                    .append("，命中 ").append(hits).append("，与原策略共同出号 ").append(both)
                    .append("，出手率高于 60% 的策略 ").append(high).append(" 条");
        }
        int total=0,over=0;
        for(Object o:(List<?>)m.get("excluded")){
            var reject=(List<?>)o;
            check(reject.size()==3&&number(reject.get(0))>=0&&Arrays.asList("R0","R1","R2").contains(reject.get(1)));
            if("ACT_RATE_GT_60PCT".equals(reject.get(2)))over++;
            total++;
        }
        check(total<=measured);
        text.append("\n原筛选淘汰 ").append(total).append(" 条，其中出手率超限 ").append(over).append(" 条")
                .append(" · 当前整盘提名 ").append(m.get("nominated"))
                .append(" 条，达到原稳定等级的提名 ").append(Boolean.TRUE.equals(m.get("nominatedStable"))?1:0).append(" 条");
    }
}
