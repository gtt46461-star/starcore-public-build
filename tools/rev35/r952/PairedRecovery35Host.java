package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.PairedRecovery35;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;

/** Use different JVMs for the two phases so that no owner or connection can survive. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,shadows={HostBlocks35.class,ShadowReopenR24Host.RealDirectorySync.class,
        ShadowReopenR24Host.RealHostElapsed.class,AuthorityR24Host.CpuClock.class,AuthorityR24Host.HostJce.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class PairedRecovery35Host {
    @Test public void isolatedTransfer()throws Exception{
        var app=RuntimeEnvironment.getApplication();
        var owner=Executors.newSingleThreadExecutor();
        try{
            owner.submit(()->{
                AuthorityR24Host.prepare(app);
                var file=Path.of(System.getProperty("r35.saved"));
                switch(System.getProperty("r35.phase")){
                    case "capture": PairedRecovery35.capture(file);break;
                    case "restart": PairedRecovery35.restart(app,file);break;
                    default:throw new IllegalArgumentException("require capture or restart");
                }
                return true;
            }).get();
        }finally{owner.shutdownNow();}
    }
}
