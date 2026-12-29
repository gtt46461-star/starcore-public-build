package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.IdentityRoute35AndroidTest;
import java.util.concurrent.Executors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.SQLiteMode;

/** Existing isolated JVM package and credential fixture. No network or Android acceptance. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,shadows={HostBlocks35.class,ShadowReopenR24Host.RealDirectorySync.class,
        ShadowReopenR24Host.RealHostElapsed.class,AuthorityR24Host.CpuClock.class,AuthorityR24Host.HostJce.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class IdentityOwner35Host {
    @Test public void verifyThenRefuseAChangedOrFailedObservation()throws Exception{
        var app=RuntimeEnvironment.getApplication();
        var worker=Executors.newSingleThreadExecutor();
        try{
            worker.submit(()->{
                AuthorityR24Host.prepare(app);
                DbStore store=new DbStore(app);
                try {IdentityRoute35AndroidTest.exerciseOwner(store);}
                finally {store.close();}
                return true;
            }).get();
        }finally{worker.shutdownNow();}
    }
}
