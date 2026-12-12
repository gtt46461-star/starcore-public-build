package com.ethk3.novaonepro;
import org.junit.Test;
import static org.junit.Assert.*;
public final class LeaseClockR24Test {
    private static final String A="KERNEL_BOOT:12345678-1234-1234-1234-123456789123";
    private static final String B="KERNEL_BOOT:12345678-1234-1234-1234-123456789456";
    @Test public void differentWorkerOnSameBootCannotUseWallTimeToSteal(){
        assertEquals("HELD",LeaseClockR24.decision(A,A,70000,null,-1,69999,45000));
        assertEquals("MONOTONIC_EXPIRED",LeaseClockR24.decision(A,A,70000,null,-1,70000,45000));
        assertEquals("CONFIRMED_REBOOT",LeaseClockR24.decision(A,B,70000,null,-1,1,45000));
    }
    @Test public void denyEarlyRecoveryForLegacyOrUnknownBoot(){
        String process="PROCESS_ONLY:a";
        assertEquals("OBSERVE",LeaseClockR24.decision(A,process,89,null,-1,1000000,45000));
        assertEquals("OBSERVE",LeaseClockR24.decision(null,process,0,process,30,29,45000));
        assertEquals("HELD",LeaseClockR24.decision("LEGACY",process,0,process,42,45041,45000));
        assertEquals("OBSERVED_FULL_LEASE",LeaseClockR24.decision("LEGACY",process,0,process,42,45042,45000));
        assertEquals("OBSERVE",LeaseClockR24.decision("PROCESS_ONLY:a","PROCESS_ONLY:b",44000,process,1,99000,45000));
    }
}
