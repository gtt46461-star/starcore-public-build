package com.ethk3.novaonepro;

import android.database.sqlite.*;
import android.os.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ChartInputsR24AndroidTest {
    @Test public void timedOutDrawsAffectOnlyFourPanelsAndRefreshCanRecover() {
        int[] reads = new int[2];
        Handler timer = new Handler(Looper.getMainLooper());
        CancellationSignal page = new CancellationSignal();
        try (SQLiteDatabase db = SQLiteDatabase.create((database, driver, table, query) -> {
            String sql = query.toString();
            if (sql.contains("FROM draws") && ++reads[0] == 1)
                throw new OperationCanceledException("injected draw query deadline");
            if (sql.contains("SELECT position FROM")) reads[1]++;
            return new SQLiteCursor(driver, table, query);
        })) {
            db.execSQL("CREATE TABLE draws(issue TEXT,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty)");
            db.execSQL("INSERT INTO draws VALUES('130001',1,2,3,4,5,6,7,8,9,10,0)");
            String source=DbHelper.TABLE_R35_SHADOW_OBSERVATION;
            db.execSQL("CREATE TABLE "+source+"(position INTEGER,target_issue TEXT)");
            ChartsRepositoryR83.ReadContext ctx = new ChartsRepositoryR83.ReadContext();
            int blocked = 0, independent = 0;
            for (String id : ChartRegistryR31.R83_VISIBLE) {
                Panel timeout = new Panel("charts", id, "STATUS", "draws", "", "", "READ_TIMEOUT", null, null);
                Panel p=ChartPageReadR34.panel(page,timer,5000,
                        local -> ChartsRepositoryR83.loadPanel(id,db,local,ctx),timeout);
                assertNotNull(id,p);
                if (ChartRegistryR31.R83_DRAW_INPUT.contains(id)) {
                    assertEquals(id,"READ_TIMEOUT",p.status);
                    blocked++;
                } else {
                    assertNotEquals(id,"READ_TIMEOUT",p.status);
                    independent++;
                }
            }
            assertEquals(4, blocked);
            assertEquals(8, independent);
            assertArrayEquals(new int[]{1,0}, reads);
            ChartsRepositoryR83.ReadContext next = new ChartsRepositoryR83.ReadContext();
            for(String id:ChartRegistryR31.R83_DRAW_INPUT) {
                Panel p=ChartsRepositoryR83.loadPanel(id,db,page,next);
                if ("r83_omission_heat".equals(id)) assertEquals(100,p.points.size());
                else assertEquals(id,"WAITING_POSITION",p.status);
            }
            assertArrayEquals(new int[]{2,1}, reads);
            db.execSQL("INSERT INTO "+source+" VALUES(4,'130002')");
            Panel fresh=ChartsRepositoryR83.loadPanel("r83_number_line", db, page,
                    new ChartsRepositoryR83.ReadContext());
            assertEquals(1,fresh.points.size());
            assertEquals(4,fresh.points.get(0).value,0);
            assertArrayEquals(new int[]{3,2}, reads);
            page.cancel();
            try {
                ChartsRepositoryR83.loadPanel("r83_number_line",db,page,next);
                fail("closing page should stop even cached reads");
            } catch(OperationCanceledException expected) {}
        }
    }
}
