package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import org.junit.Test;

public final class StallTraceR24Test {
    @Test public void workerStackSurvivesAndSuppressedDetailsAreNotCopied(){
        var timeout=new IllegalStateException("R26_UNSLICED_COMPUTATION_CAPACITY");
        timeout.addSuppressed(new Exception("PRIVATE_TEST_TEXT"));
        var worker=new Throwable("R24_STALLED_COMPUTATION_DEPTH_0");
        worker.setStackTrace(new StackTraceElement[]{new StackTraceElement("Projection","materialize","Projection.java",912)});
        timeout.addSuppressed(worker);
        var log=RuntimeFaultEvidenceR31.capture(timeout,"RESEARCH");
        assertEquals("DEPENDENCY",log.category);
        assertTrue(log.stack.contains("Projection.materialize"));assertFalse(log.stack.contains("PRIVATE_TEST_TEXT"));
        assertEquals("DEPENDENCY",RuntimeFaultEvidenceR31.capture(new IllegalStateException("R31_COMPUTE_CAPACITY_WAIT"),"RESEARCH").category);
        assertEquals("FAULT",RuntimeFaultEvidenceR31.capture(new IllegalStateException("OTHER_RESEARCH_ERROR"),"RESEARCH").category);
    }
}
