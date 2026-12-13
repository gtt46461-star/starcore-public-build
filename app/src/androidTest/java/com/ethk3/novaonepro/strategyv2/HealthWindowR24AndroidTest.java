package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class HealthWindowR24AndroidTest {
    @Test public void activeLeaseIsNotAnExpiredLeaseAndNoEventIsNotNeverScheduled(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            long now=System.currentTimeMillis();
            db.execSQL("CREATE TABLE r26_task(task_id,wait_kind,wait_detail,wait_since,registered_at,cursor,last_progress,"+
                    "status,lease_until,last_served,fence,steps)");
            db.execSQL("INSERT INTO r26_task VALUES('new','','',0,1,0,0,'READY',0,0,0,0),"+
                    "('wait','NO_NEW_EVENT','',1,1,0,0,'YIELDED',0,4,1,0),"+
                    "('model','DEPENDENCY','',1,1,0,0,'BLOCKED',0,4,1,0),"+
                    "('acting','DEPENDENCY','',1,1,0,0,'RUNNING',?,4,2,0),"+
                    "('old','PROGRESS','',0,1,2,9,'RUNNING',?,4,3,2),"+
                    "('empty',NULL,'',0,1,0,0,'RUNNING',NULL,4,1,0)",new Object[]{now+600000,now-1});
            GenerationWindowR24.Page p=HealthWindowR24.read(db,"",new CancellationSignal());
            assertEquals(6,p.axes.size());
            for(int i:new int[]{0,1,2,3,4,9})assertEquals(p.body,1,p.axes.get(1).points.get(i).value,0);
            assertFalse(p.axes.get(4).canDraw());
            assertTrue(p.body.contains("SOURCE_MISSING"));assertTrue(p.body.contains("old · 租约过期"));
            db.execSQL("CREATE TABLE r27_write_wait(hour_start INTEGER,waits_over_200ms INTEGER)");
            db.execSQL("INSERT INTO r27_write_wait VALUES(?,0)",new Object[]{now});
            p=HealthWindowR24.read(db,"model",new CancellationSignal());
            assertEquals(0,p.axes.get(1).points.get(0).value,0);
            assertEquals(1,p.axes.get(1).points.get(2).value,0);
            assertEquals(0,p.axes.get(4).points.get(0).value,0);
            assertTrue(p.axes.get(4).canDraw());
            assertFalse(HealthWindowR24.read(db,"not-registered",new CancellationSignal()).axes.get(1).canDraw());
        }
    }
}
