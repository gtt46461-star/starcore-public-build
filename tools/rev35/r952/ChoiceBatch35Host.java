package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.UnifiedResearchChoiceR932;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Native SQLite. The trigger and simulated targets are confined to this fresh host database. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,shadows={HostBlocks35.class,ShadowReopenR24Host.RealDirectorySync.class,
        ShadowReopenR24Host.RealHostElapsed.class,AuthorityR24Host.CpuClock.class,AuthorityR24Host.HostJce.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class ChoiceBatch35Host {
    private static final String PREFIX="r932_choice_freeze_";
    private static Map<String,String> snapshot(String path) {
        var rows=new LinkedHashMap<String,String>();
        try(var db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READONLY);
            var c=db.rawQuery("SELECT state_key,state_value,updated_at FROM app_state WHERE state_key IN (?,?,?) ORDER BY state_key",
                new String[]{PREFIX+"status",PREFIX+"target",PREFIX+"at"})) {
            while(c.moveToNext()) {
                String key=c.getString(0).substring(PREFIX.length());
                assertNull(rows.put(key,c.getString(1)));
                rows.put(key+"Time",Long.toString(c.getLong(2)));
            }
            assertEquals(6,rows.size());
        }
        return rows;
    }
    @Test public void interruptedChoiceObservationDoesNotMixTargets() throws Exception {
        var app=RuntimeEnvironment.getApplication();
        var worker=Executors.newSingleThreadExecutor();
        try {
            worker.submit(()->{
                AuthorityR24Host.prepare(app);
                var publish=UnifiedResearchChoiceR932.class.getDeclaredMethod(
                        "publishFreezeStatus",DbStore.class,String.class,String.class);
                publish.setAccessible(true);
                var store=new DbStore(app);
                String path;
                Map<String,String> last;
                try {
                    assertNull(store.getLatestDraw());
                    path=store.readable().getPath();
                    publish.invoke(null,store,"202612270201","FIRST");
                    var first=snapshot(path);
                    assertEquals("FIRST",first.get("status"));
                    assertEquals("202612270201",first.get("target"));
                    assertTrue(Long.parseLong(first.get("at"))>0);
                    try(var db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READWRITE)) {
                        db.execSQL("CREATE TRIGGER fail_choice_35 BEFORE INSERT ON app_state "+
                            "WHEN NEW.state_key='r932_choice_freeze_target' AND NEW.state_value='202612270202' "+
                            "BEGIN SELECT RAISE(ABORT,'R35_CHOICE_FAULT'); END");
                        try {
                            publish.invoke(null,store,"202612270202","SECOND");
                            assertEquals("mixed choice after second insert failed",first,snapshot(path));
                        } finally {db.execSQL("DROP TRIGGER fail_choice_35");}
                    }
                    publish.invoke(null,store,"202612270202","SECOND");
                    last=snapshot(path);
                    assertEquals("SECOND",last.get("status"));
                    assertEquals("202612270202",last.get("target"));
                    assertEquals(last.get("statusTime"),last.get("targetTime"));
                    assertEquals(last.get("statusTime"),last.get("atTime"));
                    assertTrue(Long.parseLong(last.get("at"))>=Long.parseLong(first.get("at")));
                    assertNull(store.getLatestDraw());
                } finally { store.close(); }
                assertEquals(last,snapshot(path));
                return true;
            }).get();
        } finally {worker.shutdownNow();}
    }
}
