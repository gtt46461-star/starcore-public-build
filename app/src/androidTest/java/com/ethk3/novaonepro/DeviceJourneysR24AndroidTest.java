package com.ethk3.novaonepro;

import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.r952.R343TrainingNativeTest;
import java.util.Objects;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** One explicit offline instrumentation run. Each source uses its own
 * disposable DB and the same process identity, never a user service.
 * A missing authority or timing breach is a failed run with no receipts.
 * Ordinary inspection tests and host JVMs cannot invoke the signed path. */
public final class DeviceJourneysR24AndroidTest {
    @Test public void fourOwnersWithIndependentReads()throws Exception{
        var args=InstrumentationRegistry.getArguments();
        String nonce=args.getString("r344JourneyBatch","");
        assumeTrue("Explicit signed isolated capture only",nonce.matches("[0-9a-f]{32}"));
        String scope=args.getString("r30Sandbox","");
        assertEquals("journey-"+nonce,scope);
        assertFalse("true".equals(args.getString("r31qRealService")));
        var runner=InstrumentationRegistry.getInstrumentation();
        assertTrue(runner instanceof R30FaultAndroidRunner);
        var app=runner.getTargetContext().getApplicationContext();
        assertTrue(app.getDatabasePath("proof").getCanonicalPath().contains("/r30-instrumentation/"+scope+"/"));
        assertEquals(0,Objects.requireNonNull(app.databaseList()).length);
        assertEquals(0L,ApiClient.connectionAttemptsR24());
        String identity=BuildIdentity.verify(app);
        assertTrue(identity,BuildIdentity.isBetCompatible(identity));
        R343TrainingNativeTest.pairedOwnersR24(app,new Field173NativeEvidence.Checks(),true);
        try(var sealed=new SealedOwnerR24AndroidTest(true)){
            sealed.paired();
            sealed.exerciseOwner();
        }
        try(var paired=new PairedAuthorityR24AndroidTest(true,1,true)){
            paired.exerciseOwner();
        }
        new OriginalGateR24AndroidTest().liveIntervalReachesFeedbackOwnerSU2();
        assertEquals(0L,ApiClient.connectionAttemptsR24());
    }
}
