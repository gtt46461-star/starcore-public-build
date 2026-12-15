package com.ethk3.novaonepro.strategyv2;

import java.util.*;

final class CapabilityReportR24 {
    private static boolean positive(Object n){return n instanceof Number && ((Number)n).longValue()>0;}
    static Map<String,Object> describe(String id, Map<String,Object> row, Map<String,Object> owner, Map<String,Object> counts){
        Map<String,Object> out=new LinkedHashMap<>();
        boolean blocked=positive(counts.get("blockedCandidateRows"))||positive(counts.get("blockedExperimentRows"))
                ||owner.get("firstBlockedStatus")!=null||Boolean.FALSE.equals(row.get("implemented"));
        String done,base,use;
        if(id.startsWith("F")) {done="progressedCandidateRows";base="candidateRows";use="consumptionReceiptRows";}
        else if(id.startsWith("E")) {done="progressedExperimentRows";base="experimentRows";use="proposalWithChildRows";}
        else if(id.startsWith("I")) {done="replayScoreRows";base="policyRows";use="frozenRows";}
        else {done="atomnetConsumedPublishedModels";base="atomnetPublishedModels";use=done;}
        Object total=counts.get(base),progress=counts.get(done),receipts=counts.get(use);
        boolean matrix=id.startsWith("MATRIX:");
        if(matrix) {total=owner.get("retainedCount");progress=null;receipts=null;}
        out.put("scope",owner.get("counterScope"));
        out.put("source",matrix?owner.get("canonicalObjectReference"):owner.get("attribution"));
        out.put("inventory",total);
        out.put("executionMetric",matrix?"canonicalMatrix":done);
        out.put("executionRows",progress);
        out.put("consumerMetric",matrix?"canonicalMatrix":use);
        out.put("consumerRows",receipts);
        out.put("retainedProgressDenominator",id.startsWith("I")||matrix?null:total);
        out.put("effect",owner.get("numericalEffectValidated"));
        out.put("blocker",owner.get("firstBlockedStatus"));
        boolean used=positive(receipts)||Boolean.TRUE.equals(row.get("consumed"));
        boolean produced=positive(progress)||Boolean.TRUE.equals(row.get("produced"));
        out.put("state",blocked?"BLOCKED":used?"CONSUMER_RECEIPT":produced?"EXECUTED":
                total==null?"MISSING_SOURCE":"WAITING");
        out.put("next",blocked?"核对原始失败及恢复任务":used?"做同机会去支与禁反馈检验":produced?"追踪首次消费的业务键":"复核输入时间与调度回执");
        Object measured=row.get("measuredR24");
        out.put("currentReleaseAndLifetime",measured instanceof Map?measured:
                Collections.singletonMap("status","METER_NOT_CAPTURED"));
        return out;
    }
}
