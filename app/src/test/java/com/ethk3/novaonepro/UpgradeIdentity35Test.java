package com.ethk3.novaonepro;
import org.junit.Test;
import static org.junit.Assert.*;

public final class UpgradeIdentity35Test {
    @Test public void candidateMustAdvancePastTheActualFieldInstallation(){
        assertTrue("cannot cover 421 with an equal code",BuildConfig.VERSION_CODE>577311421);
        assertTrue(V51BuildManifest.isIdentityConsistent());
        assertEquals(ReleaseManifestR926.MANIFEST_SHA256,BuildConfig.RELEASE_MANIFEST_SHA256);
        assertEquals(36,BuildConfig.DB_USER_VERSION);
        assertEquals(36,AppConfig.DB_VERSION);
    }

    private static final String APP = ReleaseManifestR926.APPLICATION_ID;
    private static final String NAME = ReleaseManifestR926.VERSION_NAME;
    private static final int CODE = ReleaseManifestR926.VERSION_CODE;
    private static final String HASH = ReleaseManifestR926.MANIFEST_SHA256;

    @Test public void privateInspectionCannotMasqueradeAsTheInstalledPackage(){
        boolean projected = "inspection".equals(BuildConfig.BUILD_TYPE);
        assertEquals(projected, APP.endsWith(".inspection"));
        assertEquals(projected, NAME.endsWith("-inspection"));
        assertEquals(projected,V51BuildManifest.matchesBuildR35("inspection", APP, NAME, CODE,HASH,36));
        for (String role : new String[]{"release","overlay","debug"}) {
            assertEquals(!projected,V51BuildManifest.matchesBuildR35(role,APP,NAME,CODE,HASH,36));
            assertFalse(V51BuildManifest.matchesBuildR35(role,APP+".inspection",NAME,CODE,HASH,36));
            assertFalse(V51BuildManifest.matchesBuildR35(role,APP,NAME+"-inspection",CODE,HASH,36));
        }
        assertFalse(V51BuildManifest.matchesBuildR35("inspection",APP+".inspection",NAME+"-inspection",CODE,HASH,36));
        assertFalse(V51BuildManifest.matchesBuildR35("other",APP,NAME,CODE,HASH,36));
    }

    @Test public void staleOrDifferentManifestDatabaseAndBuildAreRejected(){
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,577311414,HASH,36));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,577311415,HASH,36));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,577311416,HASH,36));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,577311417,HASH,36));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,577311418,HASH,36));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,577311419,HASH,36));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,577311420,HASH,36));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,577311421,HASH,36));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,CODE+1,HASH,36));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,CODE,HASH,35));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,CODE,"",36));
        assertFalse(V51BuildManifest.matchesBuildR35(BuildConfig.BUILD_TYPE,APP,NAME,CODE,null,36));
    }
}
