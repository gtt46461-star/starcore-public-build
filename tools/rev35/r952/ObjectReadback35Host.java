package com.ethk3.novaonepro.r952;
import com.ethk3.novaonepro.ObjectReadback35Test;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class ObjectReadback35Host {
    @Test public void missing()throws Exception{new ObjectReadback35Test().originalCountsCannotHideMissingTablesOrChangedVisit();}
    @Test public void full()throws Exception{new ObjectReadback35Test().everyTablePageMustStillMatchBothOriginalReceipts();}
}
