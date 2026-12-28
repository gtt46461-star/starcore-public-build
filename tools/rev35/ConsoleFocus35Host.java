package com.ethk3.novaonepro;

import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowView;
import static org.junit.Assert.*;

/** SDK 34 event test. A pending receipt must request a frame, never claim that one was drawn. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class ConsoleFocus35Host {
    @Test public void focusAndVisibilityRequestTheMissingFrameWithoutCreditingIt(){
        String target="202612270515";
        var view=new ConsoleClockViewR35(RuntimeEnvironment.getApplication(),null);
        ShadowView record=Shadow.extract(view);
        view.reset(target);
        view.bind(ConsoleClockR35.missing(target,ConsoleClockR35.WAIT));
        assertTrue(view.performClick());
        String before=view.getText().toString();
        assertTrue(before.contains("本页首次绘制 未记录"));
        view.onWindowFocusChanged(false);
        record.clearWasInvalidated();
        view.onWindowFocusChanged(true);
        assertTrue("no fresh frame requested after focus loss",record.wasInvalidated());
        assertEquals(before,view.getText().toString());
        view.dispatchWindowVisibilityChanged(View.INVISIBLE);
        record.clearWasInvalidated();
        view.dispatchWindowVisibilityChanged(View.VISIBLE);
        assertTrue("no fresh frame requested after becoming visible",record.wasInvalidated());
        assertEquals(before,view.getText().toString());
        view.reset("202612270516");
        view.bind(ConsoleClockR35.missing(target,ConsoleClockR35.WAIT));
        view.onWindowFocusChanged(true);
        assertFalse(view.isEnabled());
        assertFalse(view.getText().toString().contains(target));
    }
}
