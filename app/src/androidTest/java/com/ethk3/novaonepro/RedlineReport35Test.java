package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;

public final class RedlineReport35Test {
    @Test public void closedInspectionRetainsTheRefusalAndNamesItsExactCause(){
        assertEquals("inspection",BuildConfig.BUILD_TYPE);
        assertEquals("com.starcore.research.r13.inspection",BuildConfig.APPLICATION_ID);
        assertFalse(V51CandidateRealGateR915.releaseBoundary());
        var c=new LiveDiagnosticReportEngine().redlineChapterSnapshotCP12(null);
        assertEquals(LiveResearchDiagnosisOrchestrator.Status.FAIL,c.status);
        assertTrue(c.detail.contains("MODEL_PROVEN=false"));
        assertTrue(c.detail.contains("REAL_AUTO_UNLOCK=FALSE"));
        assertTrue(c.detail.contains("RELEASE_BOUNDARY=false"));
        assertTrue(c.detail.contains("RELEASE_PACKAGE_MATCH=false"));
        assertTrue(c.detail.contains("BUILD_TYPE=inspection"));
        assertTrue(c.conclusion,c.conclusion.contains("检测版"));
        assertFalse(V51CandidateRealGateR915.releaseBoundary());
    }
}
