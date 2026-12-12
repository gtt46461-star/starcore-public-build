package com.ethk3.novaonepro;
import org.junit.Test;
import static org.junit.Assert.*;

public class ColdAdmissionR24Test {
    @Test public void retryOnlyKnownUnexecutedMigration() {
        int count=0;
        for(String op:new String[]{"R929_PLATFORM_SCHEMA","LIVE"})
            for(String phase:new String[]{"WAIT","BEFORE_SQL","BODY","COMMIT"})
                for(String error:new String[]{"TEMP_TIMEOUT","UNKNOWN"})
                    for(DatabaseCoordinator.CommitOutcome outcome:DatabaseCoordinator.CommitOutcome.values()) {
                        DatabaseCoordinator.WriteRejectedR31 e=new DatabaseCoordinator.WriteRejectedR31(error,op,phase,outcome,null);
                        if(ResearchSchemaCoordinatorR926.retryColdAdmissionR24(e)){
                            assertEquals("R929_PLATFORM_SCHEMA",op);assertEquals("BEFORE_SQL",phase);
                            assertEquals("TEMP_TIMEOUT",error);assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,outcome);
                            count++;
                        }
                    }
        assertEquals(1,count);
    }
}
