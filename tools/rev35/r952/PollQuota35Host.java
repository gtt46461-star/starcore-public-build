package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.NetworkWake35Test;
import java.nio.file.Files;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowStatFs;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection",
        shadows={HostBlocks35.class, ShadowReopenR24Host.RealDirectorySync.class,
                 ShadowReopenR24Host.RealHostElapsed.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
public final class PollQuota35Host {
    private static void prepare() throws Exception {
        var root=RuntimeEnvironment.getApplication().getDataDir().getCanonicalFile();
        var fs=Files.getFileStore(root.toPath());
        int unit=ShadowStatFs.BLOCK_SIZE;
        ShadowStatFs.registerStats(root,Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getTotalSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUnallocatedSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUsableSpace()/unit)));
    }
    @Test public void outstandingAdapterCannotDropItsRollingCharge() throws Exception {
        prepare(); new NetworkWake35Test().outstandingAdapterCannotDropItsRollingCharge();
    }
    @Test public void completionOrder() throws Exception {
        prepare(); new NetworkWake35Test().concurrentQuotaFollowsCompletionOrderAndNeverExtendsARefund();
    }
    @Test public void rollingMinuteLimitsPhysicalAttemptsIncludingFailover() throws Exception {
        prepare(); new NetworkWake35Test().rollingMinuteLimitsPhysicalAttemptsIncludingFailover();
    }
    @Test public void jitteredSlotsReserveTheOpeningAcrossSixHours() throws Exception {
        prepare(); new NetworkWake35Test().jitteredSlotsReserveTheOpeningAcrossSixHours();
    }
    @Test public void aRetryConsumesItsOwnAllowanceAndRefundIsBoundToThatAttempt() throws Exception {
        prepare(); new NetworkWake35Test().aRetryConsumesItsOwnAllowanceAndRefundIsBoundToThatAttempt();
    }
    @Test public void failedHistoryPagesCannotDisableBothLiveEndpoints() throws Exception {
        prepare(); new NetworkWake35Test().failedHistoryPagesCannotDisableBothLiveEndpoints();
    }
}
