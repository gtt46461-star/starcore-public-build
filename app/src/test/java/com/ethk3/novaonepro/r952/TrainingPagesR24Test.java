package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.DatabaseCoordinator.CommitOutcome;
import com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31;
import static com.ethk3.novaonepro.r952.TrainingPagesR24.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class TrainingPagesR24Test {
    @Test public void originalFiveHoldKeysAreReadOnlyAndNoNewFailureIsWhitelisted(){
        List<String> keys=TrainingRecoveryR343.holdKeysR24();
        assertEquals(5,new HashSet<>(keys).size());
        assertTrue(keys.contains("r343_recovery_hold_678d059b7207c6f2ec712c0cdd906dbc201357a61632236b8019af0c67ce740f"));
        try{keys.clear();fail();}catch(UnsupportedOperationException ok){}
        String[] bad=new String[13];Arrays.fill(bad,"unrelated");
        bad[6]=bad[12]=TrainingRecoveryR343.REASON;bad[7]="FAILED_TERMINAL";bad[10]="QUARANTINED";bad[11]="REJECTED";
        assertFalse(TrainingRecoveryR343.known(bad));
        assertEquals("",TrainingInfrastructurePolicyR343.reason(new RuntimeException(TrainingRecoveryR343.REASON)));
        assertEquals("INFRA_DB_BUSY",TrainingInfrastructurePolicyR343.reason(
                new WriteRejectedR31("LOCK_BUSY","unlisted","ADMISSION",CommitOutcome.ROLLED_BACK,null)));
        assertEquals("",TrainingInfrastructurePolicyR343.reason(
                new WriteRejectedR31("INTEGRITY","unlisted","SQL",CommitOutcome.UNKNOWN,null)));
    }
    @Test public void all45AgainstRevision22(){
        Set<String> observed=new TreeSet<>();
        // Exact test oracle from revision 22 audit/receipts.json, never in the APK.
        for(String test:cells()){
            String[] f=test.split("[|]");
            assertTrue(observed.add(f[0]+":"+f[1]+":"+f[2]));
            assertEquals(test,f[3],classify(f[0],CommitOutcome.valueOf(f[1]),Receipt.valueOf(f[2])).name());
        }
        assertEquals(45,observed.size());
        assertEquals(Resolution.HOLD,classify("BAD_ABI",CommitOutcome.ROLLED_BACK,Receipt.MISSING));
        assertEquals(Resolution.ACK_ONLY,classify("UNKNOWN",CommitOutcome.COMMITTED_DIAGNOSTIC_FAILED,Receipt.MATCH));
    }
    private static String[] cells(){return new String[]{
        "COMMITTED_DIAGNOSTIC_FAILED|COMMITTED|MATCH|ACK_ONLY",
        "COMMITTED_DIAGNOSTIC_FAILED|COMMITTED|MISSING|HOLD",
        "COMMITTED_DIAGNOSTIC_FAILED|COMMITTED|OTHER|QUARANTINE",
        "COMMITTED_DIAGNOSTIC_FAILED|ROLLED_BACK|MATCH|QUARANTINE",
        "COMMITTED_DIAGNOSTIC_FAILED|ROLLED_BACK|MISSING|QUARANTINE",
        "COMMITTED_DIAGNOSTIC_FAILED|ROLLED_BACK|OTHER|QUARANTINE",
        "COMMITTED_DIAGNOSTIC_FAILED|UNKNOWN|MATCH|HOLD",
        "COMMITTED_DIAGNOSTIC_FAILED|UNKNOWN|MISSING|HOLD",
        "COMMITTED_DIAGNOSTIC_FAILED|UNKNOWN|OTHER|QUARANTINE",
        "COMMITTED|COMMITTED|MATCH|ACK_ONLY",
        "COMMITTED|COMMITTED|MISSING|HOLD",
        "COMMITTED|COMMITTED|OTHER|QUARANTINE",
        "COMMITTED|ROLLED_BACK|MATCH|QUARANTINE",
        "COMMITTED|ROLLED_BACK|MISSING|QUARANTINE",
        "COMMITTED|ROLLED_BACK|OTHER|QUARANTINE",
        "COMMITTED|UNKNOWN|MATCH|HOLD",
        "COMMITTED|UNKNOWN|MISSING|HOLD",
        "COMMITTED|UNKNOWN|OTHER|QUARANTINE",
        "NOT_SUBMITTED|COMMITTED|MATCH|ACK_ONLY",
        "NOT_SUBMITTED|COMMITTED|MISSING|HOLD",
        "NOT_SUBMITTED|COMMITTED|OTHER|QUARANTINE",
        "NOT_SUBMITTED|ROLLED_BACK|MATCH|QUARANTINE",
        "NOT_SUBMITTED|ROLLED_BACK|MISSING|RESUME_PINNED_ONCE",
        "NOT_SUBMITTED|ROLLED_BACK|OTHER|QUARANTINE",
        "NOT_SUBMITTED|UNKNOWN|MATCH|HOLD",
        "NOT_SUBMITTED|UNKNOWN|MISSING|HOLD",
        "NOT_SUBMITTED|UNKNOWN|OTHER|QUARANTINE",
        "ROLLED_BACK|COMMITTED|MATCH|ACK_ONLY",
        "ROLLED_BACK|COMMITTED|MISSING|HOLD",
        "ROLLED_BACK|COMMITTED|OTHER|QUARANTINE",
        "ROLLED_BACK|ROLLED_BACK|MATCH|QUARANTINE",
        "ROLLED_BACK|ROLLED_BACK|MISSING|RESUME_PINNED_ONCE",
        "ROLLED_BACK|ROLLED_BACK|OTHER|QUARANTINE",
        "ROLLED_BACK|UNKNOWN|MATCH|HOLD",
        "ROLLED_BACK|UNKNOWN|MISSING|HOLD",
        "ROLLED_BACK|UNKNOWN|OTHER|QUARANTINE",
        "UNKNOWN|COMMITTED|MATCH|ACK_ONLY",
        "UNKNOWN|COMMITTED|MISSING|HOLD",
        "UNKNOWN|COMMITTED|OTHER|QUARANTINE",
        "UNKNOWN|ROLLED_BACK|MATCH|QUARANTINE",
        "UNKNOWN|ROLLED_BACK|MISSING|RESUME_PINNED_ONCE",
        "UNKNOWN|ROLLED_BACK|OTHER|QUARANTINE",
        "UNKNOWN|UNKNOWN|MATCH|HOLD",
        "UNKNOWN|UNKNOWN|MISSING|HOLD",
        "UNKNOWN|UNKNOWN|OTHER|QUARANTINE"
    };}
}
