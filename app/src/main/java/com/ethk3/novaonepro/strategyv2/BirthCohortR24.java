package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** The same order as the persisted birthPolicyHashes. This records the
 * actual end of selection before renewal of the population. Never infer
 * survival at birth from today's policy state. */
final class BirthCohortR24 {
    static final String KEY="birthOutcomesR24";
    static final String KEEP="SURVIVED",DEFER="DEFERRED",STOP="PRE_HALVING_RETIREMENT";
    private BirthCohortR24(){}
    static void record(Map<String,Object> stats,String build,int generation,int rows,
            List<EvolutionLoopR27.Pending> pending,SuccessiveHalvingR27.Result result){
        // A resumable loop from an earlier build may have no birth ledger.
        if(!build.equals(stats.get("birthBuildR24"))||!(stats.get("birthPolicyHashes") instanceof List))return;
        List<?> ids=(List<?>)stats.get("birthPolicyHashes");
        Map<String,String> byHash=new HashMap<>();
        for(EvolutionLoopR27.Pending p:pending){
            CooperativeContinuationR26.poll();
            if("BORN".equals(p.state))byHash.put(p.spec.policyHash(),STOP);
            if("DEFERRED_CREATION_BUDGET".equals(p.state))byHash.put(p.spec.policyHash(),DEFER);
        }
        for(SuccessiveHalvingR27.Candidate c:result.retired)
            byHash.put(c.spec.policyHash(),c.retiredRound+"/"+c.retiredReason);
        for(SuccessiveHalvingR27.Candidate c:result.survivors)byHash.put(c.spec.policyHash(),KEEP);
        List<String> outcomes=new ArrayList<>();
        for(Object id:ids)outcomes.add(byHash.get(id));
        Map<String,Object> receipt=new LinkedHashMap<>();
        receipt.put("generation",generation);receipt.put("build",build);receipt.put("dataset",stats.get("datasetHash"));
        receipt.put("role",SplitR27.SELECT);receipt.put("rows",rows);receipt.put("outcomes",outcomes);
        receipt.put("digest",digest(ids,receipt));
        stats.put(KEY,receipt);
    }
    private static String digest(List<?> ids,Map<?,?> receipt){
        return StatsR27.sha256(JsonR27.write(Arrays.asList("COHORT_1",ids,receipt.get("build"),
                receipt.get("generation"),receipt.get("dataset"),receipt.get("role"),receipt.get("rows"),receipt.get("outcomes"))));
    }
    static void check(boolean ok){if(!ok)throw new IllegalArgumentException("COHORT_BINDING");}
    static List<?> reopen(Map<?,?> record,long generation,String dataset,long kept){
        Map<?,?> receipt=(Map<?,?>)record.get(KEY);
        check(receipt!=null&&SplitR27.SELECT.equals(receipt.get("role")));
        List<?> ids=(List<?>)record.get("birthPolicyHashes"),out=(List<?>)receipt.get("outcomes");
        check(receipt.get("build") instanceof String&&((String)receipt.get("build")).matches("[0-9a-f]{40}")
                &&receipt.get("build").equals(record.get("birthBuildR24"))
                &&dataset.equals(record.get("datasetHash"))&&dataset.equals(receipt.get("dataset"))
                &&generation==GenerationWindowR24.whole(receipt.get("generation"))
                &&generation==GenerationWindowR24.whole(record.get("generation"))
                &&ids.size()==out.size()&&ids.size()==GenerationWindowR24.whole(record.get("publishedBirths"))
                &&new HashSet<>(ids).size()==ids.size()&&digest(ids,receipt).equals(receipt.get("digest")));
        long rows=GenerationWindowR24.whole(receipt.get("rows"));
        check(rows>0&&rows<=Integer.MAX_VALUE);
        int survivors=0,deferred=0;
        for(Object outcome:out){
            if(KEEP.equals(outcome))survivors++;
            else if(DEFER.equals(outcome))deferred++;
            else check(STOP.equals(outcome)||outcome instanceof String&&((String)outcome).matches("R[012]/[A-Z0-9_]{1,80}"));
        }
        check(kept==survivors&&survivors==GenerationWindowR24.whole(record.get("survivors"))
                &&deferred==GenerationWindowR24.whole(record.get("creationDeferred"))
                &&ids.size()-deferred==GenerationWindowR24.whole(record.get("developmentReplayCompleted")));
        return out;
    }
    static String reasons(Map<?,?> record,int round){
        try{
            List<?> outcomes=reopen(record,GenerationWindowR24.whole(record.get("generation")),
                    (String)record.get("datasetHash"),GenerationWindowR24.whole(record.get("survivors")));
            Map<String,Integer> counts=new TreeMap<>();
            String prefix="R"+round+"/";
            for(Object value:outcomes)if(((String)value).startsWith(prefix))counts.merge(((String)value).substring(3),1,Integer::sum);
            return counts.isEmpty()?"本轮无淘汰":"本轮首因 "+counts;
        }catch(RuntimeException missing){return "本轮缺少可核对的首因记录";}
    }
}
