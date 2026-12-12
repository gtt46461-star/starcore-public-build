package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;

@RunWith(AndroidJUnit4.class)
public final class FeedbackSealR24AndroidTest {
    private static final Contract C=new Contract(DOMAIN_RESEARCH,17,
            new String[]{"research_fixed_pair_r932","research_cp4_window_binding"});
    private static String prepare(SQLiteDatabase db){
        db.execSQL("CREATE TABLE research_fixed_pair_r932(target_issue TEXT,window_id TEXT)");
        db.execSQL("CREATE TABLE research_cp4_window_binding(lifetime_id TEXT,window_id TEXT)");
        verifyAndStamp(db,C);return fingerprint(db,C);
    }
    @Test public void synchronousAndCrashBoundaryPreserveCompletedJournals()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String seal=prepare(db);
            runStep(db,C,"PREDECESSOR",x->{});
            runStep(db,C,FeedbackCursorR24.INDEX_STEP,FeedbackCursorR24::index);
            assertNotEquals(seal,fingerprint(db,C));
            assertEquals("MATCH",matchReason(db,C));assertFalse(recoverFeedbackSealR24(db,C));
            // Reconstruct the old post-commit/pre-stamp boundary without changing the receipt.
            db.execSQL("UPDATE "+TABLE_DOMAIN+" SET fingerprint=?",new Object[]{seal});
            assertEquals("FINGERPRINT_MISMATCH",matchReason(db,C));
            assertTrue(recoverFeedbackSealR24(db,C));assertEquals("MATCH",matchReason(db,C));
            assertTrue(stepComplete(db,C,"PREDECESSOR"));assertFalse(prepareRepairIfDrift(db,C));
            db.execSQL("UPDATE "+TABLE_DOMAIN+" SET fingerprint=?",new Object[]{seal});
            db.execSQL("UPDATE "+TABLE_JOURNAL+" SET status='FAILED' WHERE step_id=?",new Object[]{FeedbackCursorR24.INDEX_STEP});
            assertFalse(recoverFeedbackSealR24(db,C));assertFalse(matches(db,C));
        }
    }
    @Test public void unexpectedIndexesCannotBeResealed()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String seal=prepare(db);
            runStep(db,C,FeedbackCursorR24.INDEX_STEP,FeedbackCursorR24::index);
            db.execSQL("UPDATE "+TABLE_DOMAIN+" SET fingerprint=?",new Object[]{seal});
            db.execSQL("CREATE INDEX unrelated ON research_fixed_pair_r932(window_id)");
            db.execSQL("UPDATE "+TABLE_JOURNAL+" SET after_hash=?",new Object[]{fingerprint(db,C)});
            assertFalse(recoverFeedbackSealR24(db,C));assertFalse(matches(db,C));
            db.execSQL("DROP INDEX unrelated");
            db.execSQL("DROP INDEX r24_pair_seek");
            db.execSQL("CREATE INDEX r24_pair_seek ON research_fixed_pair_r932(window_id,target_issue)");
            db.execSQL("UPDATE "+TABLE_JOURNAL+" SET after_hash=?",new Object[]{fingerprint(db,C)});
            assertFalse(recoverFeedbackSealR24(db,C));assertFalse(matches(db,C));
            try{FeedbackCursorR24.index(db);fail("wrong order");}
            catch(IllegalStateException expected){assertEquals("R24_FEEDBACK_INDEX_DEFINITION",expected.getMessage());}
            assertTrue(prepareRepairIfDrift(db,C));assertFalse(stepComplete(db,C,FeedbackCursorR24.INDEX_STEP));
        }
    }
    @Test public void ownerRollbackLeavesNoReceiptOrSealDelta()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String before=prepare(db);
            db.beginTransaction();
            try{
                runStep(db,C,FeedbackCursorR24.INDEX_STEP,FeedbackCursorR24::index);
                assertEquals("MATCH",matchReason(db,C));assertTrue(FeedbackCursorR24.exactIndexes(db));
            }finally{db.endTransaction();}
            assertFalse(FeedbackCursorR24.exactIndexes(db));assertFalse(stepComplete(db,C,FeedbackCursorR24.INDEX_STEP));
            assertEquals(before,fingerprint(db,C));assertTrue(matches(db,C));
        }
    }
}
