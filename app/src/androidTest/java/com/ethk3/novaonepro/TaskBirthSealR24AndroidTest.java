package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.r952.TaskBirthR24;
import com.ethk3.novaonepro.r952.TrainingSliceR24;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;

@RunWith(AndroidJUnit4.class)
public final class TaskBirthSealR24AndroidTest {
    private static final String STEP=TaskBirthR24.STEP;
    private static final Contract C=new Contract(DOMAIN_RESEARCH,17,new String[]{ResearchTaskQueueR967.TABLE});
    private static String setup(SQLiteDatabase db)throws Exception{
        db.beginTransaction();
        try{ResearchTaskQueueR967.schema(db);db.setTransactionSuccessful();}finally{db.endTransaction();}
        verifyAndStamp(db,C);
        runStep(db,C,"OLDER_UNIT",x->{});
        String seal=fingerprint(db,C);
        db.beginTransaction();
        try{
            TrainingSliceR24.install(db);
            ResearchTaskQueueR967.schema(db);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        assertFalse(TaskBirthR24.exact(db));
        assertEquals(seal,fingerprint(db,C));assertTrue(matches(db,C));
        return seal;
    }
    @Test public void criticalStartupCannotInvalidateResearchWork()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String seal=setup(db);
            runStep(db,C,STEP,TaskBirthR24::attach);
            assertTrue(TaskBirthR24.exact(db));assertNotEquals(seal,fingerprint(db,C));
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
                runStep(db,C,STEP,TaskBirthR24::attach);
                assertTrue(matches(db,C));assertTrue(TaskBirthR24.exact(db));
            }finally{db.endTransaction();}
            assertFalse(TaskBirthR24.exact(db));assertFalse(stepComplete(db,C,STEP));
            assertTrue(matches(db,C));assertTrue(stepComplete(db,C,"OLDER_UNIT"));
            assertEquals(seal,fingerprint(db,C));
        }
    }
    @Test public void extraIndexOrSubstitutedGuardNeverReceivesReady()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String seal=setup(db);
            runStep(db,C,STEP,TaskBirthR24::attach);
            db.execSQL("UPDATE "+TABLE_DOMAIN+" SET fingerprint=?",new Object[]{seal});
            db.execSQL("CREATE INDEX unrelated ON "+ResearchTaskQueueR967.TABLE+"(status)");
            db.execSQL("UPDATE "+TABLE_JOURNAL+" SET after_hash=? WHERE step_id=?",new Object[]{fingerprint(db,C),STEP});
            assertFalse(recoverResearchSealR24(db,C));
            db.execSQL("DROP INDEX unrelated");
            db.execSQL("DROP TRIGGER r24_train_birth_add");
            db.execSQL("CREATE TRIGGER r24_train_birth_add BEFORE INSERT ON "+ResearchTaskQueueR967.TABLE+" BEGIN SELECT 1; END");
            db.execSQL("UPDATE "+TABLE_JOURNAL+" SET after_hash=? WHERE step_id=?",new Object[]{fingerprint(db,C),STEP});
            assertFalse(recoverResearchSealR24(db,C));assertFalse(TaskBirthR24.exact(db));
            db.beginTransaction();
            try{TaskBirthR24.attach(db);fail();}
            catch(IllegalStateException e){assertEquals("R24_BIRTH_GUARDS",e.getMessage());}
            finally{db.endTransaction();}
            assertTrue(prepareRepairIfDrift(db,C));assertFalse(stepComplete(db,C,"OLDER_UNIT"));
        }
    }
}
