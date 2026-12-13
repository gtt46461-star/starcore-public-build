package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public final class LossLabelsR24AndroidTest {
    @Test public void unknownSplitDuplicateLossAndUnrelatedRunCannotBecomeHoldout(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_atomnet_epoch(run_id TEXT,epoch INTEGER,split TEXT,logloss REAL,recorded_at INTEGER)");
            db.execSQL("INSERT INTO r27_atomnet_epoch VALUES('R30_x',0,'H_TRAIN',.2,4),('old',0,'H_TRAIN',9,2),"+
                    "('R30_x',1,'UNKNOWN',.19,5),('R30_x',2,'DEVELOPMENT_VALIDATION_SELECT',.15,6),"+
                    "('R30_x',2,'H_HOLDOUT',.82,6),('R30_x',3,'H_SELECT',0,7),"+
                    "('R30_x',3,'H_SELECT',.77,8),('R30_x',4,'H_TRAIN',-1,9),('R30_x',5,'H_TRAIN',0,10)");
            Map<String,Object> result=ChartCacheR27.trainHoldout(db);
            assertEquals("PARTIAL",result.get("status"));assertEquals(3,result.get("invalidSplitOrLossRows"));
            List<?> points=(List<?>)result.get("points");assertEquals(6,points.size());
            assertEquals(.2,column(points,0,0));assertNull(column(points,1,4));
            assertEquals(.15,column(points,2,2));assertEquals(.82,column(points,2,4));
            assertNull(column(points,3,1));assertNull(column(points,4,0));assertEquals(0d,column(points,5,0));
            GenerationWindowR24.Page a=TrainingWindowR24.page(db,true,"",0,null,null);
            assertTrue(a.body,a.body.contains("回执5"));assertEquals(2,a.count);
            assertTrue(TrainingWindowR24.page(db,true,"",1,a.anchor,null).body.contains("运行 old"));
            db.execSQL("INSERT INTO r27_atomnet_epoch VALUES('R30_x',6,'H_SELECT',.2,11)");
            assertThrows(IllegalStateException.class,()->TrainingWindowR24.page(db,true,"",1,a.anchor,null));
        }
    }
    private static Object column(List<?> rows,int seq,int column){
        return ((List<?>)((Map<?,?>)rows.get(seq)).get("stack")).get(column);
    }
}
