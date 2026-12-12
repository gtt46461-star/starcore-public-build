package com.ethk3.novaonepro;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.ModelKind;
import static com.ethk3.novaonepro.FrozenCandidateAdapterR958.requireStepCountR24;
import static org.junit.Assert.*;
import org.junit.Test;
public final class LegacyFitR24Test {
    @Test public void completedEpochsIncludeTheTailAndExcludeFrozenScores(){
        for(ModelKind kind:ModelKind.values()){
            for(int n:new int[]{300,320,321,1199,1200})for(int epoch:new int[]{1,4,20}){
                long actual=kind==ModelKind.EXPERT_HEDGE?n:
                    kind==ModelKind.FIXED_GRAPH||kind==ModelKind.HISTOGRAM_TREE?0L:
                    (long)Math.ceil(n/32.0)*epoch;
                requireStepCountR24(kind,n,epoch,actual);
                assertThrows(IllegalStateException.class,()->requireStepCountR24(kind,n,epoch,actual+1));
            }
        }
        assertThrows(IllegalStateException.class,()->requireStepCountR24(ModelKind.FIXED_GRAPH,1200,1,1200));
        assertThrows(IllegalStateException.class,()->requireStepCountR24(ModelKind.MLP_D32_16_10,300,4,760));
    }
}
