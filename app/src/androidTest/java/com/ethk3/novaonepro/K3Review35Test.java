package com.ethk3.novaonepro;

import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;

public final class K3Review35Test {
    static V51RuntimeResult original(){
        var r=SurfaceReplay35Test.runNumerical(false);
        var row=new ResearchMainlineContributionAuditR922.Contribution(TARGET,"NONE","","","NO_TRANSFER",
                false,0,0,0,0,0,0,0,0,0,0,"",r.selected.action.checksum,false,r.context.createdAt);
        return new V51RuntimeResult(true,r.context,r.features,r.states,r.numberModel,r.consensus,r.funnel,
                r.actions,r.selected,null,null,r.status,r.elapsedMs,r.checksum,null,row);
    }
    static List<String> proofs(V51RuntimeResult r){
        List<String> raw=new ArrayList<>();
        RawTrainingInputR932.append(raw,r);
        assertTrue(raw.get(0).substring(0,Math.min(raw.get(0).length(),180)),RawTrainingInputR932.ready(raw));
        return raw;
    }
    @Test public void baselineMustProvideActualRankAndAnUnselectedReplacement()throws Exception{
        var r=original();var actual=rows(TARGET,1).get(0);
        var raw=proofs(r);
        var output=ModuleAblationR932.analyze(raw,V51ChecksumEngine.sha256(raw.toString()),actual,ModuleReplayR932.Module.BASELINE);
        System.out.println("R35_COUNTERFACTUAL BASE="+output.getString("state")+" POSITION="+r.selected.action.position+
                " original="+output.getInt("original_ordinal")+" hit="+output.getInt("original_hit"));
        assertEquals("BASELINE_PARITY_PASS",output.getString("state"));
        assertFalse(output.getBoolean("may_authorize_real"));
        assertTrue("no third-number exchange under the paid surface",output.has("k3AuditR35"));
        JSONObject study=output.getJSONObject("k3AuditR35");
        assertNotEquals(output.getInt("original_ordinal"),study.getInt("thirdSwap"));
        assertTrue(study.getInt("actualRank")>=1&&study.getInt("actualRank")<=10);
    }
}
