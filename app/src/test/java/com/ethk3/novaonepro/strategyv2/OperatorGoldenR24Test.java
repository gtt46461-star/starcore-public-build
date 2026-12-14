package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** The actual packaged semantic fixture must exercise every generated instruction. */
public class OperatorGoldenR24Test {
    @Test public void startupCoversInducedLawsAndCausalBranchReadout()throws Exception{
        File assets=new File("app/src/main/assets");
        if(!assets.isDirectory())assets=new File("src/main/assets");
        try(var in=new FileInputStream(new File(assets,SemanticAbiR27.GOLDEN_ASSET));
            var cache=new FeatureCacheR27(SemanticAbiR27.readGolden(in,true),64)){
            Map<String,String> abi=OperatorGoldenR27.fingerprints(cache);
            for(String op:PolicyAstR27.ARITY.keySet())assertTrue(op,abi.containsKey(op));
            Set<String> distinct=new HashSet<>();int learned=0;
            for(String op:PolicyAstR27.LEAVES.keySet()){
                if("family".equals(op))continue;
                assertTrue(op,abi.get(op).matches("[0-9a-f]{64}"));
                if(!PermutationLearnerR24.supports(op))continue;
                learned++;
                assertTrue(distinct.add(abi.get(op)));
                assertNull(PolicyAstR27.rangeAndCausality(OperatorGoldenR27.sample(op)));
                assertEquals("RANGE:"+op,PolicyAstR27.rangeAndCausality(PolicyAstR27.leaf(op,0)));
            }
            assertEquals(6,learned);
            assertNotEquals(abi.get("adapt"),abi.get("freq"));
        }
    }
}
