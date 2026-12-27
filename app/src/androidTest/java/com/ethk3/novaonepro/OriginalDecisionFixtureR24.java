package com.ethk3.novaonepro;

import android.content.Context;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

/** Only disposable engineering fixtures can request a synthetic approval. Never sends a request. */
final class OriginalDecisionFixtureR24 {
    private OriginalDecisionFixtureR24() {}
    static void confirm(DbStore store,RealConsentR24.Route route,String certificate){
        reviewed(store,route,certificate).run();
    }
    static Runnable reviewed(DbStore store,RealConsentR24.Route route,String certificate){
        var page=ConsentDirectoryR24.page(store.readable(),store,route,"",System.currentTimeMillis());
        var entry=page.entries.stream().filter(e->certificate.equals(e.certificate)).findFirst()
                .orElseThrow(()->new AssertionError("Original review absent "+route+" "+page.reason));
        assertTrue("Original review rejected "+route+" "+entry.reason,entry.valid());
        return ()->commit(store,route,page,entry);
    }
    private static void commit(DbStore store,RealConsentR24.Route route,ConsentDirectoryR24.Page page,
                               ConsentDirectoryR24.Entry entry){
        try(var active=route==RealConsentR24.Route.R958?
                ModelBundleRuntimeR932.forEvidence(entry.bundle,entry.target,System.currentTimeMillis()):null){
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R24_SOURCE_REVIEW",db->{
                var authorization=ConsentDirectoryR24.commit(db,store,page,entry,System.currentTimeMillis());
                assertTrue(authorization.enabled(route));return 0;
            });
        }
    }
    static void off(DbStore store){
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R24_SOURCE_OFF",db->{
            RealConsentR24.change(db,null,"",System.currentTimeMillis());return 0;
        });
    }
    static void localCredential(Context app)throws Exception{
        if(KeyProvider.policyReady())return;
        if(!app.getPackageName().endsWith(".inspection")
                ||!(InstrumentationRegistry.getInstrumentation() instanceof R30FaultAndroidRunner)
                ||"true".equals(InstrumentationRegistry.getArguments().getString("r31qRealService")))return;
        // Local synthetic provider only, in the same isolated Android Keystore configuration as B04.
        var latch=new CountDownLatch(1);
        var ok=new AtomicBoolean();
        KeyProvider.configureAsync(app,"R344SyntheticProviderFixture281406".toCharArray(),(saved,ignored)->{
            ok.set(saved);latch.countDown();
        });
        assertTrue("Disposable fixture provider unavailable",latch.await(30,TimeUnit.SECONDS)&&ok.get());
        assertTrue(KeyProvider.policyReady());
    }
    static void drainAfterSchema(DbStore store){
        // This isolated fixture has no Health service. Complete its ordinary
        // bounded drain after schema writes, preserving the admission fence.
        int slices=0;
        while(WriterHoldFaultsR31.historyDrainDueR24()&&slices<128){
            WriterHoldFaultsR31.drainControlSliceR32(store);slices++;
        }
        if(slices>0)System.out.println("R24_ORIGINAL_HEALTH_SLICES "+slices+" "+WriterHoldFaultsR31.snapshot());
        assertFalse(WriterHoldFaultsR31.snapshot().toString(),WriterHoldFaultsR31.deferResearch());
    }
}
