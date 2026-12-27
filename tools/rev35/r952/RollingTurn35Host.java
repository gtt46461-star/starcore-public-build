package com.ethk3.novaonepro.r952;

import java.util.concurrent.Executors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;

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
                AuthorityR24Host.prepare(app);
                R343RollingNativeTest.oneCleanupPage(app);
                return true;
            }).get();
        }finally{worker.shutdownNow();}
    }
}
