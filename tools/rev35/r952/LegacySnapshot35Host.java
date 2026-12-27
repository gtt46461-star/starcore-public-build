package com.ethk3.novaonepro.r952;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.LegacyCache35Test;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class LegacySnapshot35Host {
    @Test public void old(){new R335SnapshotPageReadTest().authenticatedOlderSnapshotRetainsPointsAndDoesNotSupplyCurrentQualification();}
    @Test public void split()throws Exception{new LegacySnapshot35Test().sealedForeignOrSplitSnapshotIsNotCurrent();}
    @Test public void publish()throws Exception{new LegacyCache35Test().chartBatchCannotBeRelabelledDuringPublication();}
    @Test public void census()throws Exception{new LegacySnapshot35Test().originalWritersReadOnlyRestartAndCanvas();}
}
