package com.ethk3.novaonepro;

import org.junit.Test;

import static org.junit.Assert.*;

public final class ComputeReturn35Test {
    @Test public void committedStageTraceCarriesFirstActualReturnRatherThanSpanArithmetic(){
        RuntimeTraceR36 trace=new RuntimeTraceR36("origin","202612271440",1);
        RuntimeTraceR36.Mark root=trace.begin("R36_COMPUTE");
        assertFalse(trace.compactStagesR923().contains("|r35_compute_return="));
        long start=System.currentTimeMillis();
        trace.end(root,true,"");
        long stop=System.currentTimeMillis();
        String payload=trace.compactStagesR923();
        assertTrue(payload,payload.contains("|r35_compute_return="));
        String time=payload.split("r35_compute_return=")[1].split("[|]")[0];
        long returned=Long.parseLong(time.split(",")[0]);
        assertTrue(returned>=start&&returned<=stop);
        assertTrue(Long.parseLong(time.split(",")[1])>0);
        assertEquals(payload,trace.compactStagesR923());
    }
    @Test public void replayOrAbortedWorkDoesNotAcquireANewInferenceTime(){
        for(String detail:new String[]{"R335_EXACT_CANONICAL_CONFIRMED","OOM"}){
            var trace=new RuntimeTraceR36("recover","202612271440",1);
            trace.end(trace.begin("R36_COMPUTE"),!"OOM".equals(detail),detail);
            assertFalse(trace.compactStagesR923().contains("|r35_compute_return="));
        }
    }
}
