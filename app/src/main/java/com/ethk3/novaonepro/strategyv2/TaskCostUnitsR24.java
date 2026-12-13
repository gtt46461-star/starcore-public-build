package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** T09 keeps the original task counter, measured CPU and execution grants in different units. */
final class TaskCostUnitsR24 {
    private TaskCostUnitsR24(){}
    private static void require(boolean value,String field){
        if(!value)throw new IllegalArgumentException("T09_"+field);
    }
    private static long whole(Object value,String field){
        require(value instanceof Long||value instanceof Integer,field);
        long n=((Number)value).longValue();require(n>=0,field);return n;
    }
    private static Map<String,Object> subset(Map<?,?> input,String... names){
        Map<String,Object> result=new LinkedHashMap<>();
        for(String name:names)result.put(name,input.get(name));
        return result;
    }
    static Map<String,Object> fromFrame(Map<?,?> frame){
        Map<String,Object> result=new LinkedHashMap<>();
        List<Object> tasks=new ArrayList<>(),grants=new ArrayList<>();
        String session=null;
        if(frame.get("actualTaskCpu") instanceof List)for(Object raw:(List<?>)frame.get("actualTaskCpu")){
            require(raw instanceof Map,"CPU_SHAPE");
            Map<?,?> task=(Map<?,?>)raw;
            long cpu=whole(task.get("actualContinuationCpuNs"),"CPU_NS");
            if(task.get("session")!=null){
                require(task.get("session") instanceof String,"SESSION_SHAPE");
                String key=(String)task.get("session");
                require(!key.isEmpty()&&(session==null||session.equals(key)),"TASK_SESSION");
                session=key;
            }
            if(task.get("observedFromElapsedMs")!=null||task.get("observedThroughElapsedMs")!=null){
                long from=whole(task.get("observedFromElapsedMs"),"START");
                require(whole(task.get("observedThroughElapsedMs"),"END")>=from,"ORDER");
            }
            Map<String,Object> row=subset(task,"task","session","scope","actualContinuationCpuNs","quanta",
                    "observedFromElapsedMs","observedThroughElapsedMs","cpuClockResolutionNs");
            row.put("sessionTaskCpuMs",cpu/1000000d);
            tasks.add(row);
        }
        Object share=frame.get("researchOpportunities");
        if(share instanceof Map){
            Map<?,?> source=(Map<?,?>)share;
            if(session!=null)require(session.equals(source.get("session")),"OPPORTUNITY_SESSION");
            result.put("opportunities",subset(source,"session","eligible","reserved","delivered","owed","inFlight",
                    "eligibleService","explorationService","interrupted","preempted"));
        }
        Object ledger=frame.get("resourceWindowsR24");
        if(ledger instanceof Map){
            Map<?,?> archive=(Map<?,?>)ledger;
            result.put("executionWindowStatus",archive.get("status"));
            result.put("earlierWindowsExist",archive.get("hasEarlier"));
            if(archive.get("windows") instanceof List)for(Object raw:(List<?>)archive.get("windows")){
                require(raw instanceof Map,"EXECUTION_SHAPE");
                Map<?,?> w=(Map<?,?>)raw;
                if(session!=null)require(session.equals(w.get("session")),"EXECUTION_SESSION");
                Map<String,Object> row=subset(w,"session","task","sourceRun","budgetVersion","prepared","status","closed");
                if(Arrays.asList("PARTIAL_READ","OPEN","UNRESOLVED_ATTRIBUTION","UNKNOWN_CPU",
                        "NO_OFFSPRING_COHORT","PENDING","COMPLETE").contains(w.get("status"))){
                    long requested=whole(w.get("requestedMs"),"REQUEST");
                    long executed=whole(w.get("read"),"EXECUTIONS");
                    long total=whole(w.get("grantedMs"),"GRANTS");
                    long limited=whole(w.get("grants100"),"LIMITED");
                    long normal=whole(w.get("grants200"),"NORMAL");
                    require((requested==100||requested==200)&&executed<=GrantWindowR24.MAX_EXECUTIONS
                            &&limited<=executed&&normal<=executed&&limited+normal==executed
                            &&total==limited*100+normal*200&&total<=executed*requested,"EXECUTION_TOTAL");
                    require(whole(w.get("unknownCpu"),"UNKNOWN_CPU")<=executed,"UNKNOWN_COUNT");
                    row.put("requestMsPerQuantum",w.get("requestedMs"));
                    row.put("executionCount",w.get("read"));
                    row.put("sumGrantedMs",w.get("grantedMs"));
                    row.put("observedCpuNs",w.get("observedCpuNs"));
                    row.put("executionsWithoutCpu",w.get("unknownCpu"));
                }
                grants.add(row);
            }
        }
        result.put("taskMeasurements",tasks);
        result.put("recentExecutionWindows",grants);
        result.put("shareOfBudget",null);
        result.put("shareReason","NO_COMMON_AUTHORIZED_BUDGET_DENOMINATOR");
        return result;
    }
}
