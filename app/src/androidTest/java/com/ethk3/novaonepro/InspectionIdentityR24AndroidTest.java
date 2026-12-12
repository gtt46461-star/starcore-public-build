package com.ethk3.novaonepro;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.ApplicationInfo;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class InspectionIdentityR24AndroidTest {
    @Test public void runtimeManifestAgreesWithInstalledApkAndRetainsClosedRealGate() throws Exception {
        Context app=ApplicationProvider.getApplicationContext();
        PackageInfo pkg=app.getPackageManager().getPackageInfo(app.getPackageName(),0);
        ReleaseIdentityR815.assertBuildConfig();
        assertTrue(ReleaseIdentityR817.mismatchDetail(),ReleaseIdentityR817.isConsistent());
        assertEquals(ReleaseIdentityR817.APPLICATION_ID,pkg.packageName);
        assertEquals(ReleaseIdentityR817.VERSION_NAME,pkg.versionName);
        assertEquals(ReleaseIdentityR817.VERSION_CODE,pkg.versionCode);
        try(InputStream in=app.getAssets().open("diagnostics/build-identity-r334.json");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream()) {
            byte[] block=new byte[4096];int n;
            while((n=in.read(block))!=-1)bytes.write(block,0,n);
            JSONObject doc=new JSONObject(new String(bytes.toByteArray(),StandardCharsets.UTF_8));
            JSONObject parent=doc.getJSONObject("fieldRepair211");
            assertFalse(doc.getBoolean("source_dirty"));
            assertEquals("com.starcore.research.r13",parent.getString("applicationId"));
            if("inspection".equals(BuildConfig.BUILD_TYPE)){
                JSONObject v=doc.getJSONObject("inspectionOnly");
                assertEquals(v.getBoolean("debuggable"),BuildConfig.DEBUG);
                assertEquals(v.getBoolean("debuggable"),(app.getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0);
                assertFalse(v.getBoolean("publishable"));
                assertEquals(parent.getString("applicationId")+".inspection",pkg.packageName);
                assertEquals(parent.getString("versionName")+"-inspection",pkg.versionName);
                assertEquals(pkg.packageName,v.getString("applicationId"));
                assertEquals(pkg.versionName,v.getString("versionName"));
                // B11 is the final accepted REV4 predecessor, never a REV24 wave.
                assertEquals("B11",parent.getString("repairBatch"));
                assertEquals(BuildConfig.SOURCE_COMMIT_R26,parent.getString("sourceCommit"));
                assertEquals(BuildConfig.SOURCE_TREE_R31,parent.getString("sourceTree"));
                assertEquals(BuildConfig.R24_REPAIR_WAVE,v.getString("wave"));
                assertFalse(V51CandidateRealGateR915.releaseBoundary());
            } else {
                assertFalse(doc.has("inspectionOnly"));
                assertEquals(parent.getString("applicationId"),pkg.packageName);
                assertEquals(parent.getString("versionName"),pkg.versionName);
            }
        }
    }
}
