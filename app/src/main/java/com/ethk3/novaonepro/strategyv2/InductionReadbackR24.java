package com.ethk3.novaonepro.strategyv2;

import java.util.*;

import static com.ethk3.novaonepro.strategyv2.PolicyContrastR24.ratio;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24.calibrated;

/**
 * Semantic checks for a completed, exposed SELECT study in an unfinished
 * generation. A matching snapshot digest cannot establish a win. Rebuild
 * each control from the original fit and use the same decision functions
 * as the live replay. This reader never fits a new policy, charges a trial,
 * samples another window or consumes a confirmation row.
 */
final class InductionReadbackR24 {
    private InductionReadbackR24(){}
    static void check(boolean ok){
        if(!ok)throw new IllegalStateException("R24_INDUCTION_SELECT_EVIDENCE");
    }
    @SuppressWarnings("unchecked")
    static Map<String,Object> row(Object x){
        check(x instanceof Map);
        return (Map<String,Object>)x;
    }
    static List<?> list(Object x,int count){
        check(x instanceof List&&((List<?>)x).size()==count);
        return (List<?>)x;
    }
    static void same(Object actual,Object expected){
        check(JsonR27.write(actual).equals(JsonR27.write(expected)));
    }
    static int count(Map<String,Object> x,String field,int maximum){
        Object v=x.get(field);
        check(v instanceof Long||v instanceof Integer);
        long n=((Number)v).longValue();
        check(n>=0&&n<=maximum);
        return (int)n;
    }
    static double finite(Object x){
        check(x instanceof Number&&Double.isFinite(((Number)x).doubleValue()));
        return ((Number)x).doubleValue();
    }
    static boolean close(double a,double b){
        return Math.abs(a-b)<=1e-10*Math.max(1.,Math.max(Math.abs(a),Math.abs(b)));
    }
    private static void hash(Object x){
        check(x instanceof String&&((String)x).matches("[0-9a-f]{64}"));
    }
    static final class Score {
        final int n,valid,acts,hits,blocks;
        final Double worst;
        final double loss,net;
        Score(Object trace,int opportunities){
            Map<String,Object> s=row(trace);
            n=opportunities;
            check(s.size()==14&&n>0&&count(s,"opportunities",n)==n);
            valid=count(s,"valid",n);
            acts=count(s,"actions",valid);
            hits=count(s,"hits",acts);
            check(count(s,"unscored",n)==n-valid&&count(s,"holds",valid)==valid-acts);
            same(s.get("rate"),ratio(hits,acts));
            same(s.get("coverage"),ratio(acts,n));
            if(acts==0)check(s.containsKey("longestObservedActionLosses")&&s.get("longestObservedActionLosses")==null);
            else{
                int run=count(s,"longestObservedActionLosses",acts-hits);
                check((long)run*(hits+1L)>=acts-hits);
            }
            blocks=count(s,"completeScoredBlocks720",Math.min(acts,valid/PolicyContrastR24.WINDOW));
            worst=blocks==0?null:finite(s.get("minimumRate720"));
            if(worst==null)check(s.containsKey("minimumRate720")&&s.get("minimumRate720")==null);
            else check(worst>=0&&worst<=1);
            if(valid==0){
                check(s.get("meanClassLogLoss")==null&&s.get("meanTop3Brier")==null);
                loss=Double.NaN;
            }else{
                loss=finite(s.get("meanClassLogLoss"));
                double error=finite(s.get("meanTop3Brier"));
                check(loss>=0&&loss<=-StrictMath.log(1.e-12)+1.e-9&&error>=0&&error<=1+1.e-10);
            }
            net=hits-StatsR27.BASE*acts;
            hash(s.get("actionHash"));
        }
    }

    /** Joint counts can be smaller than either marginal when an input
     * was missing. A paired hit difference must be an attainable integer. */
    private static final class Contrast {
        final boolean comparable,won;
        Contrast(Score a,Object baseline,Object paired){
            Score b=new Score(baseline,a.n);
            Map<String,Object> p=row(paired);
            check(p.size()==6);
            hash(p.get("digest"));
            int n=count(p,"valid",Math.min(a.valid,b.valid));
            check(n>=a.valid-(a.n-b.valid));
            int k=count(p,"commonActions",Math.min(n,Math.min(a.acts,b.acts)));
            int changed=count(p,"changed",n);
            int minA=Math.max(k,n-(a.valid-a.acts)),minB=Math.max(k,n-(b.valid-b.acts));
            check(minA+minB-k<=n&&changed>=minA+minB-2*k);
            int delta=0;
            if(k==0)check(p.containsKey("hitDifference")&&p.get("hitDifference")==null);
            else{
                double d=finite(p.get("hitDifference"));
                delta=(int)StrictMath.rint(k*d);
                check(Math.abs(d)<=1&&Math.abs(delta)<=changed&&d==delta/(double)k);
                check(delta>=Math.max(0,a.hits-(a.acts-k))-Math.min(k,b.hits)
                        &&delta<=Math.min(k,a.hits)-Math.max(0,b.hits-(b.acts-k)));
            }
            double gain=0;
            if(n==0)check(p.containsKey("meanUtilityDifference")&&p.get("meanUtilityDifference")==null);
            else{
                gain=finite(p.get("meanUtilityDifference"));
                check(Math.abs(gain)<=1+1.e-10);
                // When the valid rows coincide both marginals also fix net utility.
                if(n==a.valid&&n==b.valid)check(close(gain,(a.net-b.net)/n));
            }
            comparable=k>=30&&n>=200;
            won=PermutationSearchR24.advantage(n,k,changed,delta,gain,a.net,a.loss,b.loss,
                    a.n,a.blocks,b.blocks,a.worst,b.worst);
        }
    }

    static PolicySpecR27 control(PolicySpecR27 spec,Map<String,Object> arm){
        PolicyAstR27.Node node=PolicyAstR27.parse((String)arm.get("remaining"));
        PolicySpecR27 reduced=calibrated(spec.withAst(node,spec.meta),arm);
        check(PolicyContractR30.violations(reduced).isEmpty()&&!spec.policyHash().equals(reduced.policyHash()));
        return reduced;
    }
    static String decision(boolean better,boolean explore,ChronologyControlR24.Verdict chronology){
        return !better?"NOT_BETTER_THAN_EVERY_ABLATION":!chronology.passed()?chronology.cause:
                !explore?"CONTROL_NOT_CLEARED":"DEVELOPMENT_GAIN";
    }

    static void verify(PolicySpecR27 p,Map<String,Object> trial,Object raw){
        PolicySpecR27 f=PermutationSearchR24.frequency(p.position),i=PermutationSearchR24.strict(p.position);
        check(f.policyHash().equals(trial.get("frequency"))&&i.policyHash().equals(trial.get("strict")));
        if(raw==null)return;
        Map<String,Object> obs=row(raw);
        check(obs.get("state") instanceof String&&obs.containsKey("reason"));
        Map<String,Object> expected=new LinkedHashMap<>();
        expected.put("state",obs.get("state"));expected.put("reason",obs.get("reason"));
        expected.put("retained",false);expected.put("explore",false);
        if(!"BORN".equals(obs.get("state"))){
            expected.put("comparison","NOT_REPLAYED");expected.put("decision","NOT_REPLAYED");
            same(obs,expected);return;
        }
        int to=count(trial,"selectTo",Integer.MAX_VALUE/4);
        int n=to-count(trial,"selectFrom",to);
        Score full=new Score(obs.get("candidate"),n);
        expected.put("candidate",obs.get("candidate"));
        expected.put("controlCost",CreationBudgetR31.costUnits(f,to)+CreationBudgetR31.costUnits(i,to));
        boolean explore=false;
        if("CONTROL_DEFERRED".equals(obs.get("comparison")))expected.put("comparison","CONTROL_DEFERRED");
        else{
            Contrast a=new Contrast(full,obs.get("frequency"),obs.get("vsFrequency"));
            Contrast b=new Contrast(full,obs.get("strict"),obs.get("vsStrict"));
            explore=a.won&&(!b.comparable||b.won);
            for(String key:Arrays.asList("frequency","strict","vsFrequency","vsStrict"))expected.put(key,obs.get(key));
            expected.put("strictComparable",b.comparable);
            expected.put("explore",explore);
            expected.put("comparison",explore?"EXPLORATION_GAIN":"NO_RESEARCH_BONUS");
        }
        Object arms=row(trial.get("fit")).get("leaveOneOut");
        check(arms instanceof List);
        @SuppressWarnings("unchecked")
        List<Map<String,Object>> fit=(List<Map<String,Object>>)arms;
        check(fit.size()>=2&&fit.size()<=ConditionalModelTreeR24.MAX_CONTROLS);
        int removedCount=fit.size();
        fit=DescriptorChallengeR24.withReference(row(trial.get("fit")),fit,p);
        boolean deferred="DEFERRED_ABLATIONS".equals(obs.get("decision"));
        List<?> actual=deferred?Collections.emptyList():list(obs.get("ablation"),fit.size());
        long units=ChronologyControlR24.units(n);
        expected.put("chronologyCost",units);
        boolean better=true;
        for(int j=0;j<fit.size();j++){
            Map<String,Object> ref=row(fit.get(j));
            PolicySpecR27 reduced=control(p,ref);
            units+=CreationBudgetR31.costUnits(reduced,to);
            if(deferred)continue;
            Map<String,Object> a=row(actual.get(j));
            check(a.size()==5&&reduced.policyHash().equals(a.get("control"))
                    &&ref.get("removed")!=null&&ref.get("removed").equals(a.get("drop")));
            Contrast pair=new Contrast(full,a.get("trace"),a.get("paired"));
            check(Boolean.valueOf(pair.won).equals(a.get("gain")));
            if(j<removedCount)better&=pair.won;
        }
        expected.put("ablationCost",units);
        if(deferred)expected.put("decision","DEFERRED_ABLATIONS");
        else{
            long attempt=Math.addExact(((Number)trial.get("cursor")).longValue(),1);
            ChronologyControlR24.Verdict clock=ChronologyControlR24.reopen(obs.get("chronology"),full,attempt);
            expected.put("ablation",actual);expected.put("chronology",clock.audit);
            String reference=DescriptorChallengeR24.disposition(row(trial.get("fit")),p,actual);
            if(reference!=null)expected.put(DescriptorChallengeR24.POPULATION,reference);
            String reason=decision(better,explore,clock);
            expected.put("decision",reason);expected.put("retained","DEVELOPMENT_GAIN".equals(reason));
        }
        same(obs,expected);
    }
}
