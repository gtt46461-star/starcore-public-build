package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;

/** Exercise the production Critical definitions on a per-method test database. */
public final class CriticalStorageR24AndroidTest {
    @Test public void originalCatalogReopensWithInterrupted413FeedbackProtection()throws Exception{
        var app=new R30DecisionChainAndroidTest.Sandbox(InstrumentationRegistry.getInstrumentation().getTargetContext());
        try{
            DbStore store=new DbStore(app);
            String path=app.getDatabasePath(AppConfig.DB_NAME).getPath();
            String before;
            try{
                SQLiteDatabase live=store.readable();
                assertEquals(path,live.getPath());
                assertEquals("MATCH",matchReason(live,criticalContract()));
                before=CriticalSourceR24AndroidTest.seal(live);
            }finally{store.close();}
            try(var db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READWRITE)){
                CriticalSourceR24AndroidTest.legacy(db,2);
                assertEquals("FINGERPRINT_MISMATCH",matchReason(db,criticalContract()));
            }
            String recovered;
            try(var db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READWRITE)){
                migrateLegacyPredrawCriticalFromVerifiedStampR341(db);
                assertEquals("MATCH",matchReason(db,criticalContract()));
                recovered=CriticalSourceR24AndroidTest.seal(db);
                assertNotEquals(before,recovered);
                requireExistingResearchCriticalGuardsR31(db);
            }
            try(var db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READWRITE)){
                migrateLegacyPredrawCriticalFromVerifiedStampR341(db);
                assertEquals(recovered,CriticalSourceR24AndroidTest.seal(db));
                assertTrue(stepComplete(db,criticalContract(),FEEDBACK_WITNESS_STEP+"RECOVER"));
            }
        }finally{R30DecisionChainAndroidTest.remove(app.root);}
    }

    @Test public void startupReasonComesBeforeTheTruncatedStack(){
        String text=MainActivity.startupNoticeR24("java.lang.IllegalStateException:CRITICAL_SCHEMA_FAILED|stage="+
                "R341_LEGACY_PREDRAW_CRITICAL_V1|cause=java.lang.IllegalStateException:"+
                "R341_INTEGRITY_UNRECOGNIZED_CRITICAL_STAMP:CONTRACT_MISMATCH|FINGERPRINT_MISMATCH|private SQL");
        assertTrue(text,text.contains("R341")&&text.contains("FINGERPRINT_MISMATCH"));
        assertTrue(text,text.contains("请勿清除数据"));
        assertFalse(text,text.contains("private SQL"));
    }
}
