package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class OpeningWait35Test {
    @Test public void anExistingWaitCanCloseTheRegisteredCalendarButCannotInventAnAction(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            DecisionClockR24AndroidTest.install(db);
            db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at)"+
                    " VALUES('p','{}',1,x'00',1,'ACTIVE','',1,1)");
            db.execSQL("INSERT INTO r27_eprocess VALUES('p',1,0.001,10,0,299,250,100,1,1,399,'EVIDENCE_ABOVE_RANDOM',0.15,2)");
            db.execSQL("INSERT INTO r29_qual_calendar VALUES('p',101,1,'REGISTERED_BEFORE_FUTURE')");
            assertFalse("no original",LiveOpeningR24.possible(db,401));
            db.execSQL("INSERT INTO r27_live_frozen VALUES('p',400,'head',2,x'00',1,2,3,0,'FROZEN',1,2,-1,0)");
            assertTrue("250 already paid + a genuine wait",LiveOpeningR24.possible(db,401));
            assertFalse(DecisionClockR24.locked(db,401));
            db.execSQL("UPDATE r27_eprocess SET acts=249");
            assertFalse("a wait adds no action",LiveOpeningR24.possible(db,401));
            assertThrows(android.database.sqlite.SQLiteException.class,
                    ()->db.execSQL("UPDATE r27_live_frozen SET act=1"));
            assertFalse(LiveOpeningR24.possible(db,401));
            db.execSQL("UPDATE r27_eprocess SET acts=300");
            assertFalse("inconsistent prefix",LiveOpeningR24.possible(db,401));
            db.execSQL("UPDATE r27_eprocess SET acts=250");
            assertTrue(LiveOpeningR24.possible(db,401));
            assertFalse("missing two",LiveOpeningR24.possible(db,402));
            tx(db,()->DecisionClockR24AndroidTest.record(db,401,15,AT));
            assertFalse("already frozen",LiveOpeningR24.possible(db,401));
        }
    }

    @Test public void theLastActionMustBeRealAndCannotExceedThePrefix(){
        for(int action:new int[]{0,1,2,-1})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            DecisionClockR24AndroidTest.install(db);
            db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at)"+
                    " VALUES('p','{}',1,x'00',1,'ACTIVE','',1,1)");
            db.execSQL("INSERT INTO r27_eprocess VALUES('p',1,0.001,10,0,299,249,100,1,1,399,'ACCUMULATING',0.15,2)");
            db.execSQL("INSERT INTO r29_qual_calendar VALUES('p',101,1,'REGISTERED_BEFORE_FUTURE')");
            db.execSQL("INSERT INTO r27_live_frozen VALUES('p',400,'head',2,x'00',1,2,3,?,'FROZEN',1,2,-1,0)",
                    new Object[]{action});
            assertEquals(action==1,LiveOpeningR24.possible(db,401));
            db.execSQL("UPDATE r27_eprocess SET acts=250,hits=251");
            assertFalse("more hits than decisions",LiveOpeningR24.possible(db,401));
            db.execSQL("UPDATE r27_eprocess SET acts=250,hits=120,state='NOT_BETTER'");
            assertFalse(LiveOpeningR24.possible(db,401));
        }
    }
}
