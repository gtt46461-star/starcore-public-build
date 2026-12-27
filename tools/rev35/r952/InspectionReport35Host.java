package com.ethk3.novaonepro.r952;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.SQLiteMode;

/** Diagnostic export with Gradle inspection classes ahead of any host profile. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=android.app.Application.class, packageName="com.starcore.research.r13.inspection",
        shadows={ShadowReopenR24Host.HostBlocks.class, ShadowReopenR24Host.RealDirectorySync.class,
                ScopedReport35Host.ProcessNamespace.class, ShadowReopenR24Host.RealHostElapsed.class,
                AuthorityR24Host.CpuClock.class, AuthorityR24Host.HostJce.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class InspectionReport35Host {
    @Test public void upgradeAndPublish()throws Exception{
        ScopedReport35Host.exercise(true);
    }
}
