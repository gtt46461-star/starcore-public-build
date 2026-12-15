package com.ethk3.novaonepro.strategyv2;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.Arrays;

@RunWith(AndroidJUnit4.class)
public final class ProbabilityOriginalR24AndroidTest {
    @Test public void sqlTypeLengthHashAndChartAllUseUnmodifiedOriginal(){
        double[] p={.4,.3,.2,.1,0,0,0,0,0,0};
        byte[] original=StoreR27.pack(p);
        String hash=StatsR27.sha256(original);
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            DecisionClockR24AndroidTest.install(db);
            String sql="INSERT INTO r27_live_frozen VALUES('p',?,'sample',1,?,1,2,3,1,'FROZEN',1,55000,-1,0)";
            for(int n:new int[]{0,72,79,80,81,82,83,84,85,86,87,88})
                db.execSQL(sql,new Object[]{n,Arrays.copyOf(original,n)});
            db.execSQL(sql,new Object[]{89,new String(new char[80]).replace((char)0,'0')});
            byte[] changed=original.clone();changed[7]^=1;
            db.execSQL(sql,new Object[]{90,changed});
            try(Cursor c=db.rawQuery("SELECT target_ordinal,probabilities FROM r27_live_frozen ORDER BY target_ordinal",null)){
                int rows=0;
                while(c.moveToNext()){
                    rows++;
                    int n=c.getInt(0);
                    try{
                        double[] got=ProbabilityOriginalR24.read(c,1,hash);
                        assertEquals(80,n);assertArrayEquals(p,got,0);
                    }catch(IllegalArgumentException invalid){
                        assertNotEquals(80,n);
                        assertEquals(n==90?ProbabilityOriginalR24.HASH:n==89?ProbabilityOriginalR24.TYPE:
                                ProbabilityOriginalR24.SIZE,invalid.getMessage());
                    }
                }
                assertEquals(14,rows);
            }
            // Surface diagnostics have no signed reference hash for this controlled
            // insert. The signed reader above additionally detects a one-bit swap.
            var chart=ChartCacheR27.actionSurface(db);
            assertEquals(12L,chart.get("invalidProbabilityOriginals"));
            assertEquals(2L,chart.get("checkedSurfaces"));
            assertEquals(Boolean.FALSE,chart.get("withinTolerance"));
            try(Cursor c=db.rawQuery("SELECT count(*),sum(length(probabilities)) FROM r27_live_frozen",null)){
                assertTrue(c.moveToFirst());assertEquals(14,c.getInt(0));
            }
            try(Cursor c=db.rawQuery("SELECT probabilities FROM r27_live_frozen WHERE target_ordinal=81",null)){
                assertTrue(c.moveToFirst());assertEquals(81,c.getBlob(0).length);
            }
        }
    }
}
