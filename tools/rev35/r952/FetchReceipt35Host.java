package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.FetchTrace35Test;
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
public final class FetchReceipt35Host {
    private static void prepare() throws Exception {
        var root=RuntimeEnvironment.getApplication().getDataDir().getCanonicalFile();
        var fs=Files.getFileStore(root.toPath());
        int unit=ShadowStatFs.BLOCK_SIZE;
        ShadowStatFs.registerStats(root,Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getTotalSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUnallocatedSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUsableSpace()/unit)));
    }
    @Test public void clocks() throws Exception {
        prepare();
        new FetchTrace35Test().rejectedWriterKeepsTimingUntilARealReadBackWithoutTouchingTheLiveReceipt();
    }
    @Test public void transport() throws Exception {
        prepare();
        new FetchTrace35Test().backfillResponseOutlivesARefusedBeginAndCompleteButNeverCreatesAnIssue();
    }
}
