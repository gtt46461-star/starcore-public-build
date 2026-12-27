package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.ChartCensusR24AndroidTest;
import com.ethk3.novaonepro.strategyv2.DisplayBinding35Test;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class DisplayRead35Host {
    @Test public void originalAndForeign()throws Exception{
        new DisplayBinding35Test().replayActualDisplayAndRejectAReceiptFromAnotherRun();
    }
    @Test public void originalCensus()throws Exception{
        new ChartCensusR24AndroidTest().originalAndIndexAndVisitBoundIndependently();
    }
}
