package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.r952.WindowClockR24;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;

@RunWith(AndroidJUnit4.class)
public final class WindowSealR24AndroidTest {
    private static final String STEP=WindowClockR24.STEP;
    private static final Contract C=new Contract(DOMAIN_RESEARCH,17,new String[]{"research_row_revision_v2"});
    private static String setup(SQLiteDatabase db)throws Exception{
        db.execSQL("CREATE TABLE research_row_revision_v2(generation INTEGER PRIMARY KEY AUTOINCREMENT,"
                +"source_table TEXT NOT NULL,source_rowid INTEGER NOT NULL,UNIQUE(source_table,source_rowid))");
        verifyAndStamp(db,C);
        runStep(db,C,"OLDER_UNIT",x->{});
        String seal=fingerprint(db,C);
        assertFalse(WindowClockR24.exact(db));
        return seal;
    }
    @Test public void criticalStartupCannotInvalidateResearchWork()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String seal=setup(db);
            runStep(db,C,STEP,WindowClockR24::attach);
            assertTrue(WindowClockR24.exact(db));assertNotEquals(seal,fingerprint(db,C));
            assertTrue(matches(db,C));assertTrue(stepComplete(db,C,"OLDER_UNIT"));
            db.execSQL("UPDATE "+TABLE_DOMAIN+" SET fingerprint=?",new Object[]{seal});
            assertFalse(recoverFeedbackSealR24(db,C));
            assertTrue(recoverResearchSealR24(db,C));assertFalse(prepareRepairIfDrift(db,C));
            assertTrue(stepComplete(db,C,"OLDER_UNIT"));assertTrue(matches(db,C));
            db.execSQL("UPDATE "+TABLE_DOMAIN+" SET fingerprint=?",new Object[]{seal});
            db.execSQL("UPDATE "+TABLE_JOURNAL+" SET status='FAILED' WHERE step_id=?",new Object[]{STEP});
            assertFalse(recoverResearchSealR24(db,C));assertFalse(matches(db,C));
        }
    }
    @Test public void rollbackRestoresOriginalSealAndPredecessors()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String seal=setup(db);
            db.beginTransaction();
            try{
                runStep(db,C,STEP,WindowClockR24::attach);
                assertTrue(matches(db,C));assertTrue(WindowClockR24.exact(db));
            }finally{db.endTransaction();}
            assertFalse(WindowClockR24.exact(db));assertFalse(stepComplete(db,C,STEP));
            assertTrue(matches(db,C));assertTrue(stepComplete(db,C,"OLDER_UNIT"));
            assertEquals(seal,fingerprint(db,C));
        }
    }
    @Test public void extraIndexOrSubstitutedGuardNeverReceivesReady()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String seal=setup(db);
            runStep(db,C,STEP,WindowClockR24::attach);
            db.execSQL("UPDATE "+TABLE_DOMAIN+" SET fingerprint=?",new Object[]{seal});
            db.execSQL("CREATE INDEX unrelated ON research_row_revision_v2(source_rowid)");
            db.execSQL("UPDATE "+TABLE_JOURNAL+" SET after_hash=? WHERE step_id=?",new Object[]{fingerprint(db,C),STEP});
            assertFalse(recoverResearchSealR24(db,C));
            db.execSQL("DROP INDEX unrelated");
            db.execSQL("DROP TRIGGER r24_window_in");
            db.execSQL("CREATE TRIGGER r24_window_in BEFORE INSERT ON research_row_revision_v2 BEGIN SELECT 1; END");
            db.execSQL("UPDATE "+TABLE_JOURNAL+" SET after_hash=? WHERE step_id=?",new Object[]{fingerprint(db,C),STEP});
            assertFalse(recoverResearchSealR24(db,C));assertFalse(WindowClockR24.exact(db));
            db.beginTransaction();
            try{WindowClockR24.attach(db);fail();}
            catch(IllegalStateException e){assertEquals("R24_WINDOW_GUARDS",e.getMessage());}
            finally{db.endTransaction();}
            assertTrue(prepareRepairIfDrift(db,C));assertFalse(stepComplete(db,C,"OLDER_UNIT"));
        }
    }
}
