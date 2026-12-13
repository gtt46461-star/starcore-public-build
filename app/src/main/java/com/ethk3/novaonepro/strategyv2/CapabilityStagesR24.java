package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import java.util.*;

/** P16. A row, a scored policy, a frozen forecast, an adopted child and a
 * validated effect have different units. Only use the detached report read. */
final class CapabilityStagesR24 {
    private final ReportR27.R30Input in;
    private final Map<String,Map<?,?>> objects=new LinkedHashMap<>(),matrices=new LinkedHashMap<>();
    private final Map<?,?> births;
    private final boolean complete;
    private static Map<?,?> map(Object o){return o instanceof Map?(Map<?,?>)o:Collections.emptyMap();}
    private static void add(Map<String,Map<?,?>> rows,Object list,String key){
        if(!(list instanceof List))return;
        for(Object item:(List<?>)list){
            Map<?,?> row=map(item);
            if(row.get(key) instanceof String){
                String id=(String)row.get(key);
                rows.put(id,rows.containsKey(id)?Collections.emptyMap():row);
            }
        }
    }
    private static Long count(Object x){
        if(!(x instanceof Long||x instanceof Integer))return null;
        long n=((Number)x).longValue();return n>=0?n:null;
    }
    private static String n(Object value){Long c=count(value);return c==null?"缺证":Long.toString(c);}
    CapabilityStagesR24(ReportR27.R30Input in){
        this.in=in;
        Map<?,?> raw=map(in.data.get("capabilityRuntimeEvidenceR33"));
        boolean pinned=count(in.watermark.get("factsReadAt"))!=null
                && BuildConfig.SOURCE_COMMIT_R26.equals(in.watermark.get("sourceCommit"));
        if(pinned&&"R33_OBJECT_RUNTIME_COUNTERS_1".equals(raw.get("version"))
                &&ReportEvidenceProjectionR33.snapshot(in.watermark).equals(raw.get("sourceSnapshot")))
            add(objects,raw.get("objects"),"id");
        if(pinned)add(matrices,in.data.get("matrixObjectIndex"),"kind");
        Map<?,?> life=map(map(in.data.get("lifecycleEvidenceR31")).get("researchConsumptionR343"));
        births=pinned&&"PINNED_READ_ONLY_TRANSACTION".equals(life.get("sourceScope"))
                &&"READ_OK_NOT_A_HEALTH_VERDICT".equals(life.get("status"))
                ?map(map(life.get("value")).get("born")):Collections.emptyMap();
        complete="READ_OK".equals(births.get("status"))&&Boolean.TRUE.equals(births.get("complete"))
                &&Long.valueOf(0).equals(count(births.get("invalidOrUnvalidatedRows")))
                &&Long.valueOf(0).equals(count(births.get("unprovenMatrixReferencesR24")))
                &&Boolean.TRUE.equals(births.get("proposalScanCompleteR24"));
    }

    // Indexed typed originals. Count source references, not verified tensor
    // content. Adoption is independently re-opened by MatrixUseR24.Counts.
    static void capture(ReportSnapshotR30.Query q,MatrixRegistryR30.Definition d){
        boolean ready=q.has("r30r1_analysis_run","run_id","contract_hash","source_commit","status","policy_hash")
                &&q.has("r30r1_research_measure","run_id","kind","parent_hash","block_id","measure_key");
        String rows=" FROM r30r1_research_measure m JOIN r30r1_analysis_run r ON r.run_id=m.run_id "
                +"AND r.policy_hash=m.parent_hash WHERE m.kind='MATRIX_"+d.kind+"' AND m.measure_key='MATRIX:"+d.kind+"' "
                +"AND m.block_id='TYPED_MATRIX_ORIGINAL_SOURCE' AND r.status='COMMITTED' "
                +"AND r.source_commit='"+BuildConfig.SOURCE_COMMIT_R26+"'";
        boolean inputs=ready&&q.has(d.table,"matrix_hash","input_hash","kind","graph_hash","snapshot_hash","input_stage");
        String joined=rows.replace(" WHERE m.kind=", " JOIN research_matrix_snapshot_r930 s "
                +"ON s.matrix_hash=r.contract_hash AND s.snapshot_hash=s.matrix_hash AND s.graph_hash=r.policy_hash "
                +"AND s.kind='"+d.kind+"' AND s.input_stage='TYPED_RESEARCH' WHERE m.kind=");
        q.add("matrixInputs:"+d.id,inputs?"(SELECT count(DISTINCT s.input_hash)"+joined
                +" AND length(s.input_hash)=64)":"NULL",true);
        q.add("matrixTyped:"+d.id,ready?"(SELECT count(*)"+rows+")":"NULL",true);
    }

    private String usage(String kind){
        Map<?,?> row=map(map(births.get("matrixReferencesByKindR24")).get(kind));
        Long actual=count(row.get("exactChildReceipts"));
        if(actual==null&&complete&&row.isEmpty()
                &&Long.valueOf(0).equals(count(map(births.get("exactValidatedReceiptsByView")).get("MATRIX:"+kind))))return "0";
        if(actual==null)return "缺证";
        return complete?Long.toString(actual):actual>0?"至少"+actual+"（扫描未全）":"缺证";
    }
    private String evidence(String id){
        if("ATOMNET".equals(id))return "输入记录 "+n(in.facts.get("atomInputsR24"))
                +" · 训练分段记录 "+n(in.facts.get("atomEpochsR24"))
                +" · 发布模型 "+n(in.facts.get("atomnetPublishedModels"))
                +" · 用于预测的已发布模型 "+n(in.facts.get("atomnetConsumedPublishedModels"));
        if(id.equals("MATRIX:"+MatrixRegistryR30.SU2_ID))
            return "输入与运行缺证 · 保存快照 "+n(in.facts.get("su2MatrixRows"))+" · 采用缺证";
        if(id.startsWith("MATRIX:R930:")){
            String kind=id.substring("MATRIX:R930:".length());
            Map<?,?> row=map(matrices.get(kind));
            return "输入摘要 "+n(row.get("inputRefsR24"))+" · 提交运行 "+n(row.get("typedRunsR24"))
                    +" · 各版本留存 "+n(row.get("retainedCount"))+" · 子代采用 "+usage(kind);
        }
        Map<?,?> row=map(objects.get(id)),c=map(row.get("counters"));
        if(!StatsR27.sha256(JsonR27.write(c)).equals(row.get("counterReceiptSha256")))return "缺证";
        if(id.startsWith("F"))return "候选 "+n(c.get("candidateRows"))+" · 推进 "+n(c.get("progressedCandidateRows"))
                +" · 已评分 "+n(c.get("developmentScoredRows"))+" · 使用回执 "+n(c.get("consumptionReceiptRows"));
        if(id.startsWith("E"))return "实验 "+n(c.get("experimentRows"))+" · 推进 "+n(c.get("progressedExperimentRows"))
                +" · 审计 "+n(c.get("auditRows"))+" · 提案 "+n(c.get("proposalRows"))
                +" · 匹配子代 "+n(c.get("proposalWithChildRows"));
        if(id.startsWith("I"))return "策略 "+n(c.get("policyRows"))+" · 回放评分 "+n(c.get("replayScoreRows"))
                +" · 预测冻结 "+n(c.get("frozenRows"))+" · 结算另查"+("I00".equals(id)?"（对照）":"");
        return "缺证";
    }
    String describe(Map<?,?> row){
        String id=String.valueOf(row.get("id"));
        return "\n"+id+"　"+evidence(id)+" · 效果未核实";
    }
}
