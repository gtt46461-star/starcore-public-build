package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ImportDutyR35.*;

@RunWith(AndroidJUnit4.class)
public final class ImportDuty35Test {
    private static void tx(SQLiteDatabase db,Runnable r){
        db.beginTransaction();try{r.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    private static String value(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getString(0);}
    }
    @Test public void unfinishedBindingSurvivesCrashWithoutDisplacingEveryOrdinaryVisit()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("import35-",".db",app.getCacheDir());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            ensure(db);
            tx(db,()->assertTrue(offer(db,BOUND,true,100)));
            assertFalse(paying(db,BOUND));
            db.beginTransaction();
            try{reached(db,BOUND,1,"VISITED","uncommitted",100,101,false);}finally{db.endTransaction();}
        }
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            ensure(db);
            assertEquals(1,generation(db,BOUND));
            tx(db,()->assertTrue(offer(db,BOUND,true,200)));
            assertTrue(paying(db,BOUND));
            assertEquals("NOT_CALLED",value(db,"SELECT cause FROM "+OUTCOME+" WHERE phase='REOPEN'"));
            tx(db,()->reached(db,BOUND,1,"LATE","old session",210,210,false));
            assertTrue(paying(db,BOUND));
            tx(db,()->assertTrue(offer(db,BOUND,true,250)));
            assertFalse(paying(db,BOUND));
            assertEquals(3,generation(db,BOUND));
            tx(db,()->assertTrue(offer(db,BOUND,true,300)));
            assertTrue(paying(db,BOUND));
            tx(db,()->reached(db,BOUND,4,"WAIT_BOUND_FROZEN_PARENTS","p=2",310,600,false));
            assertFalse(paying(db,BOUND));
            assertEquals("0",value(db,"SELECT owed FROM "+DUTY));
            assertEquals("LATE",value(db,"SELECT cause FROM "+OUTCOME+" WHERE phase='STALE'"));
            assertEquals("ok",value(db,"PRAGMA integrity_check"));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void doNotSpendCatalogTimeOnPaidOrNotYetDueRule(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ensure(db);
            tx(db,()->{
                assertFalse(offer(db,RULE,false,1));
                assertTrue(offer(db,RULE,true,2));
                reached(db,RULE,1,"REALTIME_YIELD","pulse=4",10,200,true);
                assertFalse(offer(db,RULE,false,199));
                assertTrue(offer(db,RULE,false,200));
                assertTrue(paying(db,RULE));
                assertFalse(offer(db,RULE,false,201));
                reached(db,RULE,2,"INDEXED","material=1303",202,202,false);
                assertFalse(offer(db,RULE,false,203));
                assertEquals("INDEXED",value(db,"SELECT reason FROM "+DUTY));
            });
            assertThrows(IllegalStateException.class,()->offer(db,BOUND,true,22));
            assertEquals("SEEDS_YIELD_TEMP_TIMEOUT",code("SEEDS_YIELD_TEMP_TIMEOUT|R24_RULE_TURN|ADMISSION"));
            assertEquals(DatabaseCoordinator.WriteClass.RESEARCH_DATA,DatabaseCoordinator.OPERATION_REGISTRY_R31.get("R35_CATALOG_RESTORE"));
        }
    }
    @Test public void stampedPartialSchemaCannotLoseOutstandingVisits(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ensure(db);
            tx(db,()->offer(db,RULE,true,1));
            db.execSQL("DROP TABLE "+OUTCOME);
            assertThrows(IllegalStateException.class,()->tx(db,()->offer(db,RULE,true,2)));
            assertThrows(IllegalStateException.class,()->ensure(db));
            assertEquals("1",value(db,"SELECT generation FROM "+DUTY));
        }
    }
}
