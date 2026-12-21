package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CircuitLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.record;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.CircuitStudyR24.*;

@SuppressWarnings("unchecked")
public final class CircuitReceiptR24Test {
    static void reject(Map<String,Object> stats,ReplayDatasetR27 d){
        ResearchSheetR24.seal(stats);
        invalid(()->ResearchSheetR24.read(stats,0,d.datasetHash),"R24_INDUCTION_SELECT_EVIDENCE");
    }
    @Test public void receiptsRecomputeBothCalendarsAndDoNotTrustAReissuedDigest(){
        var d=CircuitStudyR24Test.data();
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var s=propose(c,0,6,budget(),stats,BUILD);
            assertNotNull(s);
            var p=record(c,s);measure(stats,List.of(p),c,BUILD);
            CircuitStudyR24Test.bind(stats,c,p,0);
            ResearchSheetR24.seal(stats);
            String note=ResearchSheetR24.read(reopened(stats),0,d.datasetHash);
            assertTrue(note.contains("成对换位")&&note.contains("同位置")&&note.contains("新增命中")
                    &&note.contains("非线性组合")&&note.contains("观望")&&note.contains(s.policyHash().substring(0,12)));
            var bad=reopened(stats);
            read(bad,REVIEW).put("independent",true);reject(bad,d);
            bad=reopened(stats);
            var calendar=(List<Object>)read(read(bad,REVIEW),"process").get("selection");
            calendar.set(1,10000);reject(bad,d);
            bad=reopened(stats);
            var arm=(Map<String,Object>)((List<?>)read(bad,REVIEW).get("controls")).get(0);
            read(arm,"paid").put("retimed",10000);reject(bad,d);
            bad=reopened(stats);
            var route=(List<?>)read(read(bad,REVIEW),"process").get("routing");
            ((List<Object>)route.get(2)).set(0,1L);reject(bad,d);
            bad=reopened(stats);
            ((List<?>)read(bad,REVIEW).get("controls")).remove(0);reject(bad,d);
            bad=reopened(stats);
            read(bad,REVIEW).put("passed",!Boolean.TRUE.equals(read(bad,REVIEW).get("passed")));reject(bad,d);
        }
    }
    @Test public void rejectionNeverTransfersAQualificationAndTheNextSearchCanRestart(){
        var d=ReplayDatasetR27.synthetic(1250,8121,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var spec=propose(c,0,6,budget(),stats,BUILD);
            assertNotNull(spec);
            var p=new EvolutionLoopR27.Pending();
            p.spec=spec;p.state="REJECTED";p.reason="TEST_REJECTION";
            measure(stats,List.of(p),c,BUILD);
            assertFalse(read(stats,REVIEW).containsKey("result"));
            stats.put("birthPolicyHashes",Collections.emptyList());
            stats.put("birthBuildR24",BUILD);stats.put("datasetHash",d.datasetHash);
            BirthCohortR24.record(stats,BUILD,0,c.split.selectSize(),List.of(p),new SuccessiveHalvingR27.Result());
            nominate(stats,c,0,BUILD);
            Map<String,Object> prior=(Map<String,Object>)carry(reopened(stats),c,1,BUILD);
            var item=read(prior,law(0));
            assertEquals(RESTART,item.get("next"));assertFalse(item.containsKey("formula"));
            assertFalse(item.containsKey("status"));
            ResearchSheetR24.seal(stats);
            assertTrue(ResearchSheetR24.read(reopened(stats),0,d.datasetHash).contains("未执行"));
        }
    }
}
