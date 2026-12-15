package com.ethk3.novaonepro.strategyv2;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.AppConfig;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Instrumentation only. A routed disposable database is mandatory; production files are never seeded. */
@RunWith(AndroidJUnit4.class)
public final class CapabilityHistoryR24ScreenTest {
    private static <T extends View> T find(View root,Class<T> kind) {
        if (kind.isInstance(root)) return kind.cast(root);
        if (root instanceof ViewGroup) {
            ViewGroup container=(ViewGroup)root;
            for (int n=0;n<container.getChildCount();n++) {
                T hit=find(container.getChildAt(n),kind);
                if(hit!=null)return hit;
            }
        }
        return null;
    }

    @Test public void searchAndExpandCommittedRowsWithoutWritingToSource() throws Exception {
        Instrumentation runner=InstrumentationRegistry.getInstrumentation();
        String scope=InstrumentationRegistry.getArguments().getString("r30Sandbox");
        assertNotNull(scope);
        assertNotEquals("true",InstrumentationRegistry.getArguments().getString("r31qRealService"));
        Context app=runner.getTargetContext().getApplicationContext();
        File file=app.getDatabasePath(AppConfig.DB_NAME).getCanonicalFile();
        assertTrue(file.getPath().contains("/r30-instrumentation/"+scope+"/"));
        try (SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)) {
            CapabilityMeterR24.install(db);
            db.beginTransaction();
            try {
                CapabilityMeterR24.record(db,"F17",CapabilityMeterR24.Lane.F_FIT,4,9,2);
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
        }
        Intent open=new Intent(app,CapabilityHistoryActivityR24.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        CapabilityHistoryActivityR24 page=(CapabilityHistoryActivityR24)runner.startActivitySync(open);
        try {
            View root=page.getWindow().getDecorView();
            long until=SystemClock.elapsedRealtime()+15000;
            int[] count={0};
            do {
                runner.runOnMainSync(()->count[0]=find(root,ListView.class).getCount());
                if(count[0]==82)break;
                SystemClock.sleep(50);
            } while (SystemClock.elapsedRealtime()<until);
            assertEquals(82,count[0]);
            runner.runOnMainSync(()->{
                find(root,EditText.class).setText("F17");
                ListView list=find(root,ListView.class);
                assertEquals(1,list.getCount());
                View child=list.getAdapter().getView(0,null,list);
                assertTrue(list.performItemClick(child,0,0));
                ViewGroup row=(ViewGroup)list.getAdapter().getView(0,child,list);
                String detail=((TextView)row.getChildAt(2)).getText().toString();
                assertTrue(detail,detail.contains("4 / 9"));
                assertTrue(detail.contains("消费 2"));
                assertTrue(detail.contains("首次执行"));
                assertTrue(detail.contains("最近消费"));
                find(root,EditText.class).setText("unknown-999");
                assertEquals(0,list.getCount());
            });
        } finally { runner.runOnMainSync(page::finish); }
        try (SQLiteDatabase ro=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)) {
            CapabilityHistoryR24 snapshot=CapabilityHistoryR24.load(ro,new android.os.CancellationSignal());
            assertEquals(9,snapshot.forId("F17").get(0).all.den);
        }
    }
}
