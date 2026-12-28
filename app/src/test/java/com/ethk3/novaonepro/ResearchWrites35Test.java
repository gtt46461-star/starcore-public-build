package com.ethk3.novaonepro;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ResearchWrites35Test {
    @Test public void failuresAndModelCorrectionsRemainBoundedResearchWrites(){
        for(String operation:new String[]{"R35_CAPTURE_TIMEOUT","R811_FTRL_ARTIFACT_B09_ATOMIC"}){
            var actual=DatabaseCoordinator.WriteContext.legacy(operation);
            assertTrue(operation,actual.registered);
            assertEquals(operation,DatabaseCoordinator.WriteClass.RESEARCH_DATA,actual.writeClass);
            assertFalse(operation,actual.critical());
            var changed=DatabaseCoordinator.WriteContext.legacy(operation+"_OTHER");
            assertFalse(operation,changed.registered);
            assertFalse(operation,changed.critical());
        }
        assertTrue(DatabaseCoordinator.WriteContext.legacy("R914_DRAW_SAVE_ATOMIC").critical());
        assertTrue(DatabaseCoordinator.WriteContext.legacy("R932_BUNDLE_CAPTURE").critical());
    }
}
