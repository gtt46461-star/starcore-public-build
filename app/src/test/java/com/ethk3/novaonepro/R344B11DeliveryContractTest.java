package com.ethk3.novaonepro;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class R344B11DeliveryContractTest {
    @Test public void generatedReleaseManifestMatchesTheRuntimeBuild() {
        assertEquals(ReleaseManifestR926.APPLICATION_ID, BuildConfig.APPLICATION_ID);
        assertEquals(ReleaseManifestR926.VERSION_CODE, BuildConfig.VERSION_CODE);
        assertEquals(ReleaseManifestR926.VERSION_NAME, BuildConfig.VERSION_NAME);
        assertEquals(ReleaseManifestR926.VERSION_NAME, V51BuildManifest.VERSION_NAME);
    }

    @Test public void unknownAndHardBlockedBuildsCannotEnterTheControlledLane() {
        assertTrue(BuildIdentity.isBetCompatible(BuildIdentity.STATUS_OK));
        assertFalse(BuildIdentity.isBetCompatible(""));
        assertFalse(BuildIdentity.isBetCompatible("BUILD_IDENTITY_HARD_BLOCK:SOURCE_TREE_MISMATCH"));
    }
}
