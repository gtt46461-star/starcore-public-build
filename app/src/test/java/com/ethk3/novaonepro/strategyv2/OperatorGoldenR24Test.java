package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** The actual packaged semantic fixture must exercise every generated instruction. */
public class OperatorGoldenR24Test {
    @Test public void arrivalFingerprintReusesRegisteredWindow(){
        var atom=OperatorGoldenR27.sample("regime");
        assertEquals(1,atom.ints.length);
        assertTrue(PolicyAstR27.window(atom.ints[0]));
        var wrapped=PolicyAstR27.op(ArrivalPathR24.WINDOW,atom);
        assertEquals(PolicyAstR27.Type.RISK,PolicyAstR27.type(wrapped));
        OperatorGoldenR27.verifySampleRanges(wrapped);
        for(int n:FeatureCacheR27.WINDOWS)
            OperatorGoldenR27.verifySampleRanges(PolicyAstR27.op(ArrivalPathR24.WINDOW,PolicyAstR27.leaf("regime",n)));
    }

    @Test public void invalidInnerWindowRejectsBeforeReadingAnyLabels(){
        var bad=PolicyAstR27.op(ArrivalPathR24.WINDOW,PolicyAstR27.leaf("regime",64));
        assertEquals("RANGE:regime", PolicyAstR27.rangeAndCausality(bad));
        var error=assertThrows(IllegalArgumentException.class,()->OperatorGoldenR27.verifySampleRanges(bad));
        assertEquals("R27_GOLDEN_SAMPLE:arrival_window:RANGE:regime",error.getMessage());
        assertThrows(IllegalArgumentException.class,()->OperatorGoldenR27.verifySampleRanges(
                PolicyAstR27.op(ArrivalPathR24.WINDOW,PolicyAstR27.leaf("crosscond",2))));
    }

    @Test public void treeWitnessesUseTheSameCalendarContractAsGeneratedPrograms(){
        for(String op:new String[]{BoardMotionTreeR24.OP,BoardInteractionR24.OP}){
            var witness=OperatorGoldenR27.sample(op);
            assertTrue(BoardJourneyR24.direct(witness));
            assertTrue(BoardProgramR24.valid(witness));
            assertNull(PolicyAstR27.rangeAndCausality(witness));
            OperatorGoldenR27.verifySampleRanges(witness);
            assertThrows(IllegalArgumentException.class,()->OperatorGoldenR27.verifySampleRanges(
                    PolicyAstR27.leaf(op,1,3)));
        }
        assertArrayEquals(new int[]{1,3},OperatorGoldenR27.sample(BoardProgramR24.TRANSPORT).ints);
    }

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
