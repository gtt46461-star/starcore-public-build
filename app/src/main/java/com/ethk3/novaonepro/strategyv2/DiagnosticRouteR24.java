package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** Joins object cases to the versioned need registry without promoting
 * scheduler evidence into model evidence. Only the diagnostic reader calls
 * this projection. There is no queue, clock, transaction or model evaluation here. */
final class DiagnosticRouteR24 {
    static final String FAMILY="TRAINING_FAMILY_EXECUTION", POSITIONS="TEN_POSITION_TRAINING_SURFACE",
            ACTION="RESEARCH_ACTION_CONSUMPTION", CERTIFICATE="INDEPENDENT_QUALIFICATION",
            DECISION="DECISION_SETTLEMENT", TABLE="TABLE_SOURCE_AUDIT",
            FAULT="PERSISTED_FAULT_TRACE", DISCOVERY="CAPABILITY_NEED_DISCOVERY";
    static final String VERSION="R24_NEED_ROUTE_1";
    static final Set<String> EXPERT_AUDIT=new HashSet<>(Arrays.asList("E01","E14","E15","E16"));
    private final Map<String,String> owners=new LinkedHashMap<>();
    private final Map<String,Set<String>> explicit=new LinkedHashMap<>();
    private final Set<String> observed=new HashSet<>();
    private final Map<String,Integer> counts=new TreeMap<>();
    private int direct,links;
    private final Map<String,List<Map<?,?>>> byObject=new HashMap<>();
    DiagnosticRouteR24(){this(Collections.emptyMap());}
    DiagnosticRouteR24(Map<?,?> studies){
        Object recent=studies.get("recent");
        if(recent instanceof List)for(Object raw:(List<?>)recent){
            if(!(raw instanceof Map))continue;
            Map<?,?> row=(Map<?,?>)raw;
            if(!ResearchDutyR24.OWNER.equals(row.get("executor"))||!"SELECT".equals(row.get("role")))continue;
            String key=String.valueOf(row.get("objectKey"));
            byObject.computeIfAbsent(key,unused->new ArrayList<>()).add(row);
        }
        for(Object raw:CapabilityNeedRegistryR335.needs()){
            Map<?,?> n=(Map<?,?>)raw;
            String k=(String)n.get("needKey");
            if(k==null||owners.put(k,(String)n.get("ownerBatch"))!=null)throw new IllegalStateException("NEED_IDENTITY");
            for(Object o:(List<?>)n.get("relatedObjects")){
                explicit.computeIfAbsent((String)o,ignored->new LinkedHashSet<>()).add(k);
            }
        }
    }
    static final class Role {
        final String action,owner;
        final Set<String> needs=new LinkedHashSet<>();
        Role(String action,String owner,String... needs){
            this.action=action;this.owner=owner;this.needs.addAll(Arrays.asList(needs));
        }
    }
    static Role role(String group,String id){
        switch(group){
            case "capabilities":
                if(id.startsWith("MATRIX:"))return new Role("MATRIX_LINEAGE","MatrixRegistryR30",ACTION,TABLE);
                if("ATOMNET".equals(id))return new Role("NUMERICAL_TRAINING","AtomNetRuntimeR30",POSITIONS);
                if(id.matches("F(?:0[1-9]|1[0-9]|2[0-4])"))return new Role("FAMILY_TRAINING","FoundryCampaignR26",FAMILY);
                if(id.matches("E(?:0[1-9]|1[0-6])"))return new Role(EXPERT_AUDIT.contains(id)?"EXPERT_AUDIT":"EXPERT_PROPOSAL",
                        "ExpertProposalsR27",ACTION);
                if(id.matches("I(?:0[0-9]|1[0-9]|20)"))return new Role(id.equals("I00")?"CONTROL_ONLY":"IDEA_GENERATION",
                        "EvolutionLoopR27",ACTION);
                break;
            case "logicalTables":
                Role table=new Role("AUDIT_ONLY","ResearchTableAdaptersR30R1",TABLE);
                if("T13".equals(id))table.needs.add(CERTIFICATE);
                if("T16".equals(id)||"T03".equals(id))table.needs.add(DECISION);
                if("T14".equals(id))table.needs.add(FAULT);
                if("T11".equals(id))table.needs.add(POSITIONS);
                if("T15".equals(id)||"T08".equals(id))table.needs.add(ACTION);
                return table;
            case "researchCharts":
                if(ResearchActionPolicyR33.READ_ONLY.contains(id))
                    return new Role("AUDIT_ONLY","ResearchObservatoryR30R1",
                            "R11".equals(id)?CERTIFICATE:"R14".equals(id)?POSITIONS:DECISION);
                return new Role("RESEARCH_SOURCE","ResearchObservatoryR30R1",ACTION);
            case "legacyCharts":return new Role("AUDIT_ONLY","ChartRegistryR31",TABLE);
            case "matrices":return new Role("MATRIX_LINEAGE","MatrixRegistryR30",ACTION,TABLE);
        }
        return new Role("NEEDS_OWNER_MAPPING","CapabilityNeedDiagnosticsR335",DISCOVERY);
    }

    static String route(Map<?,?> row,Map<?,?> contract,Role role){
        String stage=String.valueOf(row.get("firstKnownGap"));
        String proof=String.valueOf(contract.get("rootCauseStatus"));
        if(!String.valueOf(contract.get("sourceObjectSha256")).matches("[0-9a-f]{64}")
                ||"SOURCE_OBJECT_MISSING".equals(stage))return "RESTORE_SOURCE_COLLECTION";
        if("OBSERVED_SHARED_OWNER_REASON_NOT_OBJECT_ROOT_CAUSE".equals(proof))return "RECHECK_SHARED_OWNER";
        if("OBSERVED_EXPERT_OWNER_REASON_REPLAY_UNCONFIRMED".equals(proof))return "REPLAY_EXACT_EXPERT_INPUT";
        if("NEEDS_OWNER_MAPPING".equals(role.action))return "REGISTER_MECHANISM_OWNER";
        if(Boolean.FALSE.equals(row.get("implemented"))||Boolean.FALSE.equals(row.get("callable")))
            return "CHECK_PRODUCER_BINDING";
        if("AUDIT_ONLY".equals(role.action)||"EXPERT_AUDIT".equals(role.action)
                ||"CONTROL_ONLY".equals(role.action))return "VERIFY_READ_ONLY_SOURCE";
        if(Boolean.FALSE.equals(row.get("inputAvailable")))return "WAIT_FOR_ELIGIBLE_INPUT";
        if(!Boolean.TRUE.equals(row.get("produced")))return "LOCATE_EXECUTION_RECEIPT";
        if(!Boolean.TRUE.equals(row.get("consumed")))return "LOCATE_CONSUMER_RECEIPT";
        return "REPLAY_DEVELOPMENT_CONTROLS";
    }

    Map<String,Object> describe(Map<?,?> row,Map<?,?> proof){
        String group=String.valueOf(row.get("group")),id=String.valueOf(row.get("id")),object=group+":"+id;
        if(!observed.add(object))throw new IllegalArgumentException("DUPLICATE_CASE_ROUTE");
        Role role=role(group,id);
        Set<String> declared=explicit.getOrDefault(object,Collections.emptySet());
        role.needs.addAll(declared);
        String[] tasks=DiagnosisTraceReaderR33.owners(group,id);
        if(tasks.length!=0)role.needs.add(FAULT);
        String disposition=route(row,proof,role);
        if(disposition.equals("REGISTER_MECHANISM_OWNER")||disposition.equals("CHECK_PRODUCER_BINDING"))
            role.needs.add(DISCOVERY);
        List<Map<String,Object>> edges=new ArrayList<>();
        for(String need:role.needs){
            String owner=owners.get(need);
            if(owner==null)throw new IllegalStateException("UNREGISTERED_CAPABILITY_NEED_"+need);
            Map<String,Object> edge=new LinkedHashMap<>();
            edge.put("needKey",need);edge.put("ownerBatch",owner);
            edge.put("basis",declared.contains(need)?"EXPLICIT_NEED_REGISTRY":"REGISTERED_HANDLER_ROLE");
            if(declared.contains(need))direct++;
            counts.merge(need,1,Integer::sum);links++;
            edges.add(Collections.unmodifiableMap(edge));
        }
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("objectKey",object);result.put("needLinksR24",edges);
        result.put("behaviorType",role.action);result.put("handler",role.owner);result.put("taskOwners",Arrays.asList(tasks));
        result.put("diagnosticAction",disposition);
        // A reporting revision or a counter digest is not an executor identity.
        result.put("executionCommit",null);
        result.put("executionVersionState","REQUIRES_ORIGINAL_EVENT");
        List<Map<?,?>> history=byObject.get(object);
        if(history!=null&&"FAMILY_TRAINING".equals(role.action)){
            result.put("developmentReceipts",history);
            result.put("executionCommit",history.get(0).get("executionCommit"));
            result.put("executionVersionState","MOST_RECENT_LISTED_DEVELOPMENT_RECEIPT_ONLY");
        }
        result.put("caseCanEnqueue",false);
        return result;
    }
    Map<String,Object> summary(){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("version",VERSION);out.put("objects",observed.size());out.put("registryLinks",direct);
        out.put("handlerLinks",links-direct);out.put("linksByNeed",new LinkedHashMap<>(counts));
        out.put("registeredNeeds",new ArrayList<>(owners.keySet()));out.put("exportWrites",false);
        out.put("runtimeProof","REQUIRES_ORIGINAL_OWNER_AND_INPUT");
        return out;
    }
}
