package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.r952.CandidateCompilerR952.ModelKind;
import com.ethk3.novaonepro.r952.CandidateAstR952.Family;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class FamilyWakeR24Test {
    @Test public void onlyInputDependentFamiliesAndPrefixWaitsGetUrgency(){
        Set<Family> accelerated=EnumSet.noneOf(Family.class);
        for(Family f:Family.values())if(FamilyWakeR24.usesSeed(f))accelerated.add(f);
        assertEquals(EnumSet.of(Family.LINEAR,Family.TREE,Family.NEURAL,Family.LOGISTIC,Family.HYBRID),accelerated);
        assertTrue(FamilyWakeR24.waitingForSeed("WAIT_MOLECULE_CATALOG_VERIFICATION"));
        assertTrue(FamilyWakeR24.waitingForSeed("WAIT_FEATURE_SEED"));
        for(String reason:Arrays.asList("WAIT_FROZEN_TEACHER","WAIT_TRAIN_INPUT_CAPACITY","WAIT_HISTORY",""))
            assertFalse(FamilyWakeR24.waitingForSeed(reason));
    }
    @Test public void pairedNeuralStreamAndNonRandomBaselinesRetainTheirDistinctSemantics(){
        long seed=0xaba12d7L;
        String same=DevelopmentTrainerCP9.initialWeightsHash(ModelKind.MLP_D32_16_10,2,1,0,seed);
        assertEquals(same,DevelopmentTrainerCP9.initialWeightsHash(ModelKind.MLP_D32_16_10,2,1,0,seed));
        assertNotEquals(same,DevelopmentTrainerCP9.initialWeightsHash(ModelKind.MLP_D32_16_10,2,1,0,seed+1));
        assertNotEquals(same,DevelopmentTrainerCP9.initialWeightsHash(ModelKind.MLP_D32_16_10,4,2,0,seed));
        for(ModelKind kind:Arrays.asList(ModelKind.SOFTMAX_LINEAR,ModelKind.OVR_LOGISTIC,ModelKind.HISTOGRAM_TREE)){
            assertEquals(DevelopmentTrainerCP9.initialWeightsHash(kind,2,1,0,seed),
                         DevelopmentTrainerCP9.initialWeightsHash(kind,2,1,0,seed+1));
        }
    }
}
