package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class BirthCohortR24Test {
    private static final class Sink extends R27BirthGateTest.Recorder {
        Map<String,Object> record;
        public void generation(Map<String,Object> r){record=r;}
    }
    @Test @SuppressWarnings("unchecked")
    public void resumeAcrossSelectionKeepsAllBirthOwnersAndRejectsAReassignedOutcome(){
        Sink sink=new Sink();
        EvolutionLoopR27.Config cfg=BranchScheduleR24Test.config();cfg.nullControl=false;
        try(FeatureCacheR27 cache=new FeatureCacheR27(BranchTrialR24Test.data(true))){
            String snapshot;
            try(EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
                loop.sourceCommit="bf984dbe19034ca0c5371ca95bf57378d967610d";
                loop.generation=1;
                for(int i=0;i<4;i++)loop.step();
                snapshot=loop.snapshot();
            }
            try(EvolutionLoopR27 loop=EvolutionLoopR27.restore(snapshot,cfg,cache,sink,()->0L)){
                for(int i=0;i<3;i++)loop.step();
                Map<String,Object> r=(Map<String,Object>)JsonR27.parse(JsonR27.write(sink.record));
                int n=((Number)r.get("publishedBirths")).intValue();assertTrue(n>0);
                long survived=GenerationWindowR24.whole(r.get("survivors"));
                String dataset=(String)r.get("datasetHash");
                List<String> outcomes=(List<String>)BirthCohortR24.reopen(r,1,dataset,survived);
                assertEquals(n,outcomes.size());assertEquals(survived,Collections.frequency(outcomes,BirthCohortR24.KEEP));
                assertFalse(BirthCohortR24.reasons(r,0).contains("缺少"));
                assertThrows(IllegalArgumentException.class,()->BirthCohortR24.reopen(r,1,"other",survived));
                assertThrows(IllegalArgumentException.class,()->BirthCohortR24.reopen(r,2,dataset,survived));
                outcomes.set(0,"R0/FORGED");
                assertThrows(IllegalArgumentException.class,()->BirthCohortR24.reopen(r,1,dataset,survived));
                assertTrue(BirthCohortR24.reasons(r,0).contains("缺少"));
            }
        }
    }
}
