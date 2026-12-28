package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.ReleaseManifestR926;
import com.ethk3.novaonepro.V51CandidateRealGateR915;
import java.nio.file.Files;
import java.util.concurrent.Executors;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowStatFs;

/** Exercise the installed rolling learner with an empty lease queue and a second cleanup page. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,shadows={ShadowReopenR24Host.HostBlocks.class,ShadowReopenR24Host.RealDirectorySync.class,
        ShadowReopenR24Host.RealHostElapsed.class,AuthorityR24Host.CpuClock.class,AuthorityR24Host.HostJce.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class RollingTurn35Host {
    @Test public void reopenBetweenMaintenancePages()throws Exception{
        var app=RuntimeEnvironment.getApplication();
        var worker=Executors.newSingleThreadExecutor();
        try{
            worker.submit(()->{
                // run-study supplies the inspection APK. The separate owner fixture keeps
                // its original authority check and must never lend it to inspection.
                assertEquals(ReleaseManifestR926.APPLICATION_ID,app.getPackageName());
                if ("com.starcore.research.r13.inspection".equals(app.getPackageName())) {
                    var pkg=app.getPackageManager().getPackageInfo(app.getPackageName(),0);
                    assertEquals(ReleaseManifestR926.VERSION_NAME,pkg.versionName);
                    assertEquals(ReleaseManifestR926.VERSION_CODE,pkg.versionCode);
                    assertFalse(V51CandidateRealGateR915.releaseBoundary());
                    ShadowReopenR24Host.setup(app);
                    // Robolectric reports zero blocks by default. Use actual filesystem
                    // statistics so the production migration margin remains in effect.
                    var root=app.getDataDir().getCanonicalFile();
                    var fs=Files.getFileStore(root.toPath());
                    int unit=ShadowStatFs.BLOCK_SIZE;
                    ShadowStatFs.registerStats(root,Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getTotalSpace()/unit)),
                            Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUnallocatedSpace()/unit)),
                            Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUsableSpace()/unit)));
                } else {
                    AuthorityR24Host.prepare(app);
                }
                R343RollingNativeTest.oneCleanupPage(app);
                return true;
            }).get();
        }finally{worker.shutdownNow();}
    }
}
