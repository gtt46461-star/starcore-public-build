package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import com.ethk3.novaonepro.strategyv2.MainlineFreezeProofR31;

@RunWith(AndroidJUnit4.class)
public final class SelectionReceiptR24AndroidTest {
    @Test public void durableMissingReasonAndNoPreselectionWithoutARequest(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            SelectionReceiptR24.ensure(db);SelectionReceiptR24.ensure(db);
            var f=new SelectionReceiptR24("202611210207","bundle",1001);
            assertFalse(f.accept(db,null));
            db.beginTransaction();
            try{
                f.freeze(db,"","","roster",1002);
            }finally{db.endTransaction();}
            try(Cursor c=db.rawQuery("SELECT 1 FROM "+SelectionReceiptR24.TABLE,null)){assertFalse(c.moveToFirst());}
            db.beginTransaction();
            try{
                try{f.freeze(db,MainlineFreezeProofR31.PREFIX+"p","c","roster",1002);fail("unbound R27");}
                catch(IllegalStateException expected){assertEquals("R24_UNBOUND_FIRST_SELECTION",expected.getMessage());}
                try{f.freeze(db,MainlineFreezeProofR31.PREFIX+V51ChecksumEngine.sha256("p"),"c","roster",1002);fail("unbound R27");}
                catch(IllegalStateException expected){assertEquals("R24_UNBOUND_FIRST_SELECTION",expected.getMessage());}
                f.freeze(db,"","","roster",1003);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            for(String sql:new String[]{"UPDATE "+SelectionReceiptR24.TABLE+" SET proof_hash='forged'",
                    "DELETE FROM "+SelectionReceiptR24.TABLE,
                    "INSERT OR REPLACE INTO "+SelectionReceiptR24.TABLE+" SELECT * FROM "+SelectionReceiptR24.TABLE}){
                try{db.execSQL(sql);fail(sql);}catch(RuntimeException expected){
                    assertTrue(expected.toString(),expected.toString().contains("R24_ORIGINAL_HANDOFF_IMMUTABLE"));
                }
            }
            try(Cursor c=db.rawQuery("SELECT reason,proof_hash,dispatch,frozen_at,length(receipt) FROM "+SelectionReceiptR24.TABLE,null)){
                assertTrue(c.moveToFirst());assertEquals("NO_EFFECTIVE_R27_PROOF",c.getString(0));assertEquals("",c.getString(1));
                assertEquals("NO_SERVICE_CUT",c.getString(2));assertEquals(1003,c.getLong(3));assertEquals(64,c.getInt(4));
                assertFalse(c.moveToNext());
            }
        }
    }
}
