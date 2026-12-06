package com.ethk3.novaonepro;

import android.content.Context;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

public final class VivoReportOverlayTest {
    private Context app() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
    }

    @Test public void previousVersionOpensThePreservedHistory() throws Exception {
        Context ctx=app();
        assertEquals(577311294,ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),0).getLongVersionCode());
        SQLiteDatabase db=new DbStore(ctx).writable();
        assertEquals("adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf",
                DatabaseUtils.stringForQuery(db,"SELECT state_value FROM app_state WHERE state_key='field-upgrade-fixture-history'",null));
        db.execSQL("INSERT INTO app_state(state_key,state_value) VALUES('field294-overlay-readback','before-install')");
    }

    @Test public void overlayReadsThePreviousWrite() {
        SQLiteDatabase db=new DbStore(app()).readable();
        assertEquals("before-install",DatabaseUtils.stringForQuery(db,
                "SELECT state_value FROM app_state WHERE state_key='field294-overlay-readback'",null));
    }
}
