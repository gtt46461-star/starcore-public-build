package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.R31ProductionReportTest.map;

public final class CapabilityStagesR24Test {
    static Map<String,Object> mark(){return map("factsReadAt",42L,"sourceCommit",BuildConfig.SOURCE_COMMIT_R26);}
    static Map<String,Object> raw(){
        String p="capabilityRuntimeR33:";
        return CapabilityRuntimeEvidenceR33.captured(map(p+"F01:candidateRows",7L,p+"F01:progressedCandidateRows",0,
            p+"F01:consumptionReceiptRows",2L,p+"E16:proposalWithChildRows",5L,p+"I00:frozenRows",1),mark());
    }
    static Map<String,Object> row(String id,String kind){return map("id",id,"kind",kind,"implemented",true,"executable",true);}
    static Map<String,Object> panel(Map<String,Object> raw,Map<String,Object> born,boolean pinned){
        List<Object> caps=Arrays.asList(row("F01","FAMILY"),row("I00","IDEA"),row("E16","EXPERT"),
                row("MATRIX:R930:FEEDBACK","MATRIX"),row("ATOMNET","MODEL"));
        Map<String,Object> life=map("researchConsumptionR343",map("status","READ_OK_NOT_A_HEALTH_VERDICT",
                "sourceScope",pinned?"PINNED_READ_ONLY_TRANSACTION":"SEPARATE_LIFECYCLE_READS_AFTER_FACT_WATERMARK",
                "value",map("born",born)));
        Map<String,Object> data=map("capabilities",caps,"capabilityRuntimeEvidenceR33",raw,"lifecycleEvidenceR31",life,
            "matrixObjectIndex",Arrays.asList(map("kind","FEEDBACK","typedRunsR24",0L,"inputRefsR24",2,"retainedCount",9)));
        ReportR27.R30Input in=new ReportR27.R30Input(map("registeredCapabilities",5,"atomnetPublishedModels",9L,
                "atomnetConsumedPublishedModels",3L),mark(),data,Collections.emptyList());
        return ReportChartsR30.capabilities(in);
    }
    @Test public void stagesAreIndependentAndPartialValidationOnlyProvidesLowerBounds(){
        Map<String,Object> born=map("matrixReferencesByKindR24",map("FEEDBACK",map("exactChildReceipts",3)));
        Map<String,Object> packet=panel(raw(),born,true);
        String text=JsonR27.write(packet.get("points"));
        assertTrue(text,text.contains("候选 7 · 推进 0 · 已评分 缺证 · 使用回执 2"));
        assertTrue(text.contains("匹配子代 5"));assertTrue(text.contains("预测冻结 1"));
        assertTrue(text.contains("子代采用 至少3"));assertTrue(text.contains("输入摘要 2 · 提交运行 0"));
        assertTrue(text.contains("发布模型 9 · 用于预测的已发布模型 3"));
        assertNull(packet.get("validatedEffectiveCount"));
        assertTrue(JsonR27.write(panel(raw(),born,false)).contains("子代采用 缺证"));
        born.putAll(map("complete",true,"status","READ_OK","invalidOrUnvalidatedRows",0L,"unprovenMatrixReferencesR24",0L,"proposalScanCompleteR24",true));
        assertTrue(JsonR27.write(panel(raw(),born,true)).contains("子代采用 3"));
        born.put("unprovenMatrixReferencesR24",1L);
        assertTrue(JsonR27.write(panel(raw(),born,true)).contains("子代采用 至少3"));
    }
    @SuppressWarnings("unchecked")
    @Test public void mixedSnapshotsDuplicateIdsAndChangedCountersCannotFillTheChart(){
        for(int k=0;k<4;k++){
            Map<String,Object> raw=raw();
            List<Map<String,Object>> rows=(List<Map<String,Object>>)raw.get("objects");
            if(k==0)raw.put("sourceSnapshot",ReportEvidenceProjectionR33.snapshot(map("factsReadAt",43L,"sourceCommit",BuildConfig.SOURCE_COMMIT_R26)));
            if(k==1)raw.put("sourceSnapshot",ReportEvidenceProjectionR33.snapshot(map("factsReadAt",42L,"sourceCommit","old")));
            if(k==2)rows.add(rows.get(0));
            if(k==3)((Map<String,Object>)rows.get(0).get("counters")).put("candidateRows",8L);
            String text=JsonR27.write(panel(raw,map(),true).get("points"));
            assertTrue(text,text.contains("F01　缺证"));assertFalse(text.contains("候选 7"));assertFalse(text.contains("候选 8"));
            if(k>1)assertTrue(text.contains("匹配子代 5"));
        }
    }
}
