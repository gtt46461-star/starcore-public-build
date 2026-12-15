package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.TradeHistoryR24AndroidTest.*;

/** The opposite snapshot is deliberately passed as the compatibility argument. */
@RunWith(AndroidJUnit4.class)
public final class TradeSnapshotR24AndroidTest {
    static ReportReadContextCP4 context(SQLiteDatabase db,String key,long at){
        return new ReportReadContextCP4(db,key,h(key),at,new ReportReadContextCP4.RuntimeObservationCP4("{}"),
                new ReportReadContextCP4.SourceManifestCP4("{}"),new CancellationSignal(),8L<<20);
    }
    @Test public void eachSnapshotUsesOnlyItsOwnLedgerAndClock()throws Exception{
        File good=File.createTempFile("origin-positive-",".db"),bad=File.createTempFile("origin-replaced-",".db");
        try{
            for(File file:new File[]{good,bad})try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                fixture(db);
                if(file==bad)db.execSQL("UPDATE "+F+" SET selection_hash='other'");
            }
            try(SQLiteDatabase a=SQLiteDatabase.openDatabase(good.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY);
                SQLiteDatabase b=SQLiteDatabase.openDatabase(bad.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY);
                ReportReadContextCP4 valid=context(a,"ORIGINAL",committed+1);
                ReportReadContextCP4 changed=context(b,"REPLACED",committed+90000000)){
                var positive=ControlledRealContractAuditR922.captureSnapshotCP4(valid,changed);
                var negative=ControlledRealContractAuditR922.captureSnapshotCP4(changed,valid);
                assertTrue(positive.summary(),positive.passed);
                assertEquals(1,positive.exactSubmitted);assertEquals(0,positive.exactSettled);
                assertFalse(positive.laterChanges.containsKey("EXPIRED_LATER"));
                assertFalse(negative.passed);assertEquals(1,negative.invalid);assertEquals(0,negative.exactSubmitted);
                assertTrue(negative.rejectReasons.toString(),negative.rejectReasons.containsKey("INVALID_EXACT_RECEIPT_FIELDS"));
            }
        }finally{SQLiteDatabase.deleteDatabase(good);SQLiteDatabase.deleteDatabase(bad);}
    }
}
