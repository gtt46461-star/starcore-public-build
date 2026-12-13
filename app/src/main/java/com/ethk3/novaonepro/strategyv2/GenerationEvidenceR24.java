package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** P15 uses the same statement, rows and original frozen-task checks for charts and reports. */
final class GenerationEvidenceR24 {
    private GenerationEvidenceR24(){}
    private static final String G="r27_generation",F="r30_frozen_confirm";
    private static final String[] FIELDS={"generation","loop","dataset_hash","champion_hash","births",
            "rejected","no_op","duplicates","survivors","paired_lcb","verified","detail_json","finished_at"};
    private static final String[] REQUIRED={"task_key","policy_hash","dataset_hash","generation",
            "block_id","state","verified","packet_json","result_json","completed_at"};
    private static final String[] ALIASES={"frozen_key","frozen_policy","frozen_dataset","frozen_generation",
            "frozen_block","frozen_state","frozen_verified","frozen_packet_json","frozen_result_json","frozen_at_result"};
    static void project(ReportSnapshotR30.Query q){
        String order=q.has(G,"generation")?(q.has(G,"loop")?
                "CASE WHEN loop='"+RuntimeR27.LOOP+"' THEN 0 WHEN loop='MAIN' THEN 1 ELSE 2 END,generation DESC,loop":"generation DESC"):null;
        q.rows("evolution",G,FIELDS,order,20,null,65536);
    }
    static String relation(ReportSnapshotR30.Query q,List<String> fields){
        if(!q.has(G,"generation","dataset_hash","champion_hash")||!q.has(F,REQUIRED))return G;
        return relation(fields);
    }
    static String relation(List<String> fields){
        StringBuilder sql=new StringBuilder("(SELECT g.*");
        for(int i=0;i<ALIASES.length;i++){
            sql.append(",f.").append(REQUIRED[i]).append(" AS ").append(ALIASES[i]);
            fields.add(ALIASES[i]);
        }
        // Never fan out generations. An ambiguous match remains visible but unverifiable.
        String match="t.generation=g.generation AND t.dataset_hash=g.dataset_hash AND t.policy_hash=g.champion_hash";
        fields.add("frozen_matches");
        return sql.append(",(SELECT count(*) FROM ").append(F).append(" t WHERE ").append(match)
                .append(") AS frozen_matches FROM ").append(G).append(" g LEFT JOIN ").append(F)
                .append(" f ON f.task_key=(SELECT min(t.task_key) FROM ").append(F)
                .append(" t WHERE ").append(match).append("))").toString();
    }
    static void scope(Map<String,Object> facts,Object encoded){
        facts.put("generationEvidenceScopeR24",encoded==null?"MISSING_OR_EMPTY":
                encoded.toString().startsWith("CUT_V1:\n")?"INLINE_LIMIT":"LATEST_20_GENERATIONS");
    }
    static boolean integer(Object x){return x instanceof Long||x instanceof Integer;}
    static boolean equal(Object x,long y){return integer(x)&&((Number)x).longValue()==y;}
    static boolean flag(Object x){return equal(x,0)||equal(x,1);}
    static String check(Map<?,?> row,Map<?,?> holdout){
        return check(row,holdout,true);
    }
    static String check(Map<?,?> row,Map<?,?> holdout,boolean paired){
        if(!flag(row.get("verified"))||!(holdout.get("verified") instanceof Boolean))
            return "UNKNOWN_VERIFICATION_FIELD";
        if(!row.containsKey("frozen_matches"))return "UNKNOWN_FROZEN_SOURCE_SCHEMA";
        if(!equal(row.get("frozen_matches"),1))return equal(row.get("frozen_matches"),0)?
                "DATA_CONFLICT_NO_MATCHING_TASK":"DATA_CONFLICT_AMBIGUOUS_TASK";
        if(row.get("frozen_packet_json") instanceof Map||row.get("frozen_result_json") instanceof Map)
            return "UNKNOWN_FROZEN_EVIDENCE_TRUNCATED";
        if(!(row.get("frozen_packet_json") instanceof String)||!(row.get("frozen_result_json") instanceof String)||
                !flag(row.get("frozen_verified"))||!integer(row.get("finished_at")))return "UNKNOWN_INCOMPLETE_TASK";
        if(!"DONE".equals(row.get("frozen_state"))||!integer(row.get("frozen_at_result")))
            return "DATA_CONFLICT_UNFINISHED_TASK";
        try{
            FrozenConfirmationR30.Task task=FrozenConfirmationR30.Task.parse((String)row.get("frozen_packet_json"));
            Object original=JsonR27.parse((String)row.get("frozen_result_json"));
            if(!task.key.equals(holdout.get("taskKey"))||!task.key.equals(row.get("frozen_key"))
                    ||!task.datasetHash.equals(row.get("dataset_hash"))||!task.datasetHash.equals(row.get("frozen_dataset"))
                    ||!task.datasetHash.equals(task.champion.evaluationDatasetHash)||task.champion.control
                    ||!task.champion.policyHash.equals(row.get("champion_hash"))
                    ||!task.champion.policyHash.equals(row.get("frozen_policy"))
                    ||!equal(row.get("generation"),task.generation)||!equal(row.get("frozen_generation"),task.generation)
                    ||!equal(row.get("frozen_block"),task.block)||!equal(holdout.get("holdoutBlock"),task.block)
                    ||!equal(holdout.get("frozenAt"),task.frozenAt)
                    ||((Number)row.get("frozen_at_result")).longValue()<task.frozenAt
                    ||paired&&task.previous==null||task.previous!=null&&!task.datasetHash.equals(task.previous.evaluationDatasetHash)
                    ||task.from<0||task.to<=task.from)return "DATA_CONFLICT_FROZEN_IDENTITY";
            if(!holdout.equals(original)||!equal(row.get("frozen_verified"),Boolean.TRUE.equals(holdout.get("verified"))?1:0))
                return "DATA_CONFLICT_FROZEN_RESULT";
            return null;
        }catch(RuntimeException corrupt){return "DATA_CONFLICT_UNREADABLE_FROZEN_TASK";}
    }
}
