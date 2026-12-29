package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static com.ethk3.novaonepro.SettlementRepair35Test.*;
import static com.ethk3.novaonepro.SettlementReconcileR35.*;

public final class SettlementProbe35Test {
    private static void waitForOriginal(SQLiteDatabase db,Models.Draw d){
        tx(db,()->{
            add(db,d,true);
            pending(db,d);
            db.execSQL("UPDATE "+TASK+" SET status='PENDING' WHERE target_issue=?",new Object[]{d.issue});
        });
        assertFalse(idle(db,false,4));
        assertEquals(0,SettlementRepair35Test.page(db,false,4));
        assertEquals("WAIT_FROZEN",text(db,"SELECT resolution FROM "+STATUS));
        assertTrue(idle(db,false,4));
    }

    @Test public void reopenRechecksTheOriginalAndBothSidesOfTheReceipt()throws Exception{
        File file=File.createTempFile("review35-probe",".db");
        var d=rows(BASE,1).get(0);
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                install(db);
                assertTrue(idle(db,false,4));
                assertTrue(idle(db,true,4));
                waitForOriginal(db,d);
                assertFalse(idle(db,false,1));
                tx(db,()->assertFalse(idle(db,false,4)));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                DOMAIN.ensure(db);
                String before=text(db,"SELECT digest FROM "+HEAD);
                assertTrue(idle(db,false,4));
                db.beginTransaction();
                try{db.execSQL("UPDATE "+TASK+" SET status='RUNNING'");}
                finally{db.endTransaction();}
                assertTrue(idle(db,false,4));
                assertEquals(before,text(db,"SELECT digest FROM "+HEAD));
                db.execSQL("UPDATE "+TASK+" SET status='RETRY_WAIT'");
                assertFalse(idle(db,false,4));
                db.execSQL("UPDATE "+TASK+" SET status='PENDING'");
                db.execSQL("UPDATE "+C+" SET conflict_count=1");
                assertFalse(idle(db,false,4));
                assertEquals(0,SettlementRepair35Test.page(db,false,4));
                assertEquals("ISOLATE",text(db,"SELECT resolution FROM "+STATUS));
                assertNotEquals(before,text(db,"SELECT digest FROM "+HEAD));
                db.execSQL("UPDATE "+C+" SET conflict_count=0");
                assertFalse(idle(db,false,4));
                assertEquals(0,SettlementRepair35Test.page(db,false,4));
                assertEquals(before,text(db,"SELECT digest FROM "+HEAD));
                assertEquals("2",text(db,"SELECT COUNT(*) FROM "+REVIEW));
                assertEquals("ok",text(db,"PRAGMA integrity_check"));
                assertEquals("",text(db,"PRAGMA foreign_key_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void completeTheWrapAndHandOffAnOrphanOnlyAfterRevalidation(){
        try(var db=SQLiteDatabase.create(null)){
            install(db);
            var all=rows(BASE,2);
            var d=all.get(0);
            var next=all.get(1);
            waitForOriginal(db,d);
            assertEquals(0,SettlementRepair35Test.page(db,false,1));
            assertFalse(idle(db,false,4));
            assertEquals(d.issue,text(db,"SELECT last_issue FROM "+PAGE));
            assertEquals(0,SettlementRepair35Test.page(db,false,4));
            assertTrue(idle(db,false,4));
            assertTrue(idle(db,true,4));
            tx(db,()->{
                freeze(db,next,next.openTime-50000);
                add(db,next,true);
            });
            assertFalse(idle(db,true,4));
            assertEquals("1",text(db,"SELECT COUNT(*) FROM "+TASK));
            db.beginTransaction();
            try{assertEquals(1,SettlementReconcileR35.page(db,true,4,P+60000));}
            finally{db.endTransaction();}
            assertFalse(idle(db,true,4));
            assertEquals("1",text(db,"SELECT COUNT(*) FROM "+TASK));
            assertEquals(1,SettlementRepair35Test.page(db,true,4));
            assertTrue(idle(db,true,4));
            assertFalse(idle(db,false,4));
            assertEquals("2",text(db,"SELECT COUNT(*) FROM "+TASK));
            assertEquals("1",text(db,"SELECT COUNT(*) FROM r26_feedback"));
            assertEquals("0",text(db,"SELECT COUNT(*) FROM "+SettlementRepair35Test.OBS+" WHERE settled=1"));
        }
    }
    @Test public void aTemporaryEmptyTableCannotHideMainWork(){
        try(var db=SQLiteDatabase.create(null)){
            install(db);
            var all=rows(BASE,2);
            tx(db,()->{
                pending(db,all.get(0));
                freeze(db,all.get(1),all.get(1).openTime-50000);
            });
            db.execSQL("CREATE TEMP TABLE "+TASK+" AS SELECT * FROM main."+TASK+" WHERE 0");
            db.execSQL("CREATE TEMP TABLE "+SettlementRepair35Test.OBS+" AS SELECT * FROM main."
                    +SettlementRepair35Test.OBS+" WHERE 0");
            assertFalse(idle(db,false,4));
            assertFalse(idle(db,true,4));
        }
    }

    @Test public void changedCatalogCannotBecomeAnEmptySuccess(){
        try(var db=SQLiteDatabase.create(null)){
            install(db);
            assertTrue(idle(db,true,4));
            db.execSQL("DROP INDEX r35_settlement_status");
            assertThrows(IllegalStateException.class,()->idle(db,true,4));
            assertThrows(IllegalStateException.class,()->tx(db,()->DOMAIN.require(db)));
        }
    }
}
