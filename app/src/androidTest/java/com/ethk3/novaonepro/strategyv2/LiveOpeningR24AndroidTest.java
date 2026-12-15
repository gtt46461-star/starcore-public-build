package com.ethk3.novaonepro.strategyv2;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class LiveOpeningR24AndroidTest {
    @Test public void onlyRegisteredLivePrefixCloseEnoughToReachExistingGate(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            DecisionClockR24AndroidTest.install(db);
            assertFalse(LiveOpeningR24.possible(db,401));
            db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at)"+
                    " VALUES('p','{}',1,x'00',1,'ACTIVE','',1,1)");
            db.execSQL("INSERT INTO r27_eprocess VALUES('p',1,0.001,10,0,299,249,100,1,1,399,'ACCUMULATING',0.15,2)");
            assertFalse(LiveOpeningR24.possible(db,401));
            db.execSQL("INSERT INTO r29_qual_calendar VALUES('p',101,1,'REGISTERED_BEFORE_FUTURE')");
            assertFalse(LiveOpeningR24.possible(db,401));
            db.execSQL("INSERT INTO r27_live_frozen VALUES('p',400,'head',2,x'00',1,2,3,1,'ACTIVE',1,2,-1,0)");
            assertTrue(LiveOpeningR24.possible(db,401));
            assertFalse(LiveOpeningR24.possible(db,402));
            db.execSQL("UPDATE r27_eprocess SET acts=248");
            assertFalse(LiveOpeningR24.possible(db,401));
            db.execSQL("UPDATE r27_eprocess SET acts=250,n=300,last_ordinal=400");
            assertTrue(LiveOpeningR24.possible(db,401));
            db.execSQL("UPDATE r27_live_shadow SET status='OBSERVE'");
            assertFalse(LiveOpeningR24.possible(db,401));
            db.execSQL("UPDATE r27_live_shadow SET status='ACTIVE_REPAIR1'");
            db.execSQL("UPDATE r27_eprocess SET state='NOT_BETTER'");
            assertFalse(LiveOpeningR24.possible(db,401));
            db.execSQL("UPDATE r27_eprocess SET state='EVIDENCE_ABOVE_RANDOM',n=299");
            assertFalse(LiveOpeningR24.possible(db,401));
            db.execSQL("UPDATE r27_eprocess SET n=300");
            assertTrue(LiveOpeningR24.possible(db,401));
            tx(db,()->DecisionClockR24AndroidTest.record(db,401,15,AT));
            assertFalse(LiveOpeningR24.possible(db,401));
        }
    }
    @Test public void registrationCannotBeClearedByAnEarlierSubscriber(){
        LiveOpeningR24 opening=new LiveOpeningR24();
        LiveOpeningR24.Listener a=claim->fail("unclaimed control signal");
        LiveOpeningR24.Listener b=claim->fail("unclaimed control signal");
        assertTrue(opening.attach(400,Long.MAX_VALUE,a));
        assertFalse(opening.attach(400,Long.MAX_VALUE,b));
        assertTrue(opening.attach(401,Long.MAX_VALUE,b));
        opening.detach(a);opening.returned(400);
        assertFalse(opening.attach(401,Long.MAX_VALUE,a));
        opening.detach(b);
        assertTrue(opening.attach(401,Long.MAX_VALUE,a));
        opening.returned(401);
        assertTrue(opening.attach(401,Long.MAX_VALUE,b));
    }
}
