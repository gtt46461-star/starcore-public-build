package com.ethk3.novaonepro;

import static com.ethk3.novaonepro.DatabaseCoordinator.WriteClass.*;
import static org.junit.Assert.*;
import java.util.Locale;
import org.junit.Test;

public final class ResearchWriteRegistrationR24Test {
    private static void require(DatabaseCoordinator.WriteClass kind,String names) {
        for(String name:names.split(" ")){
            assertEquals(name,kind,DatabaseCoordinator.OPERATION_REGISTRY_R31.get(name));
            DatabaseCoordinator.WriteContext call=DatabaseCoordinator.WriteContext.legacy(name.toLowerCase(Locale.ROOT));
            assertTrue(name,call.registered);
            assertFalse(name,call.critical());
            assertEquals(name,kind,call.writeClass);
            assertEquals(0,call.deadlineMonoMs);
            DatabaseCoordinator.WriteContext adjacent=DatabaseCoordinator.WriteContext.legacy(name+"_REAL");
            assertFalse(name,adjacent.registered);
            assertFalse(name,adjacent.critical());
        }
    }
    @Test public void shortYieldsCannotBecomeSettlementOrClaimDataCompletion(){
        require(RESEARCH_CONTROL,"R343_ROLLING_YIELD SU1_CALIBRATION_WAIT R24_FEEDBACK_PEER_PAGE "+
                "R24_MATRIX_PAIR_HOLD R24_RULE_HISTORY R24_WINDOW_WAIT");
    }
    @Test public void pairedEvidenceAndAdapterWritesRemainOrdinaryResearch(){
        require(RESEARCH_DATA,"R343_ROLLING_COMMIT R343_ROLLING_FREEZE_COMMIT CP12_RESULT_ISOLATE "+
                "CP12_RESULT_BINDING_ISOLATE R24_BEGIN_PEER_SEARCH R24_COMMIT_PEER_SEARCH R24_PEER_RECHECK "+
                "R24_FACTOR_PROPOSE R24_FACTOR_REGISTER R24_FACTOR_RETRY R24_FAMILY_REVIEW R24_F23_ORIGINAL "+
                "R24_F23_BOUND R24_MATRIX_REGIME5 R24_PAIRED_CROSS_CONTROL R24_RESUME_FINDING "+
                "R30_FOLDBACK_DROP_TRIGGERS R30_FOLDBACK_ROUTE_MISSING R30_FOLDBACK_RETIRE_ROUTE "+
                "R30_FOLDBACK_STATE R30_COPY_CREATE R30_COPY_PAGE R30_COPY_LOG "+
                "R30_RETENTION_FILE_APPROVAL R30_RETENTION_FILE_RESULT R30_RETENTION_BUDGET_RESULT");
    }
}
