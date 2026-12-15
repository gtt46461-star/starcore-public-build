package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.CohortFinalR24AndroidTest;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.RealConsentR24.*;
import static com.ethk3.novaonepro.RealConsentR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class DeploymentR24AndroidTest {
    static final String EDGE="202612101438";
    static final long MIN=60000;
    static void anchor(SQLiteDatabase db,String issue,long open){
        db.execSQL("CREATE TABLE IF NOT EXISTS draws(issue TEXT PRIMARY KEY,open_time INTEGER,dirty INTEGER)");
        db.execSQL("INSERT INTO draws(issue,open_time,dirty) VALUES(?,?,0)",new Object[]{issue,open});
    }
    static void enable(SQLiteDatabase db,long now){
        grant(db,ConsentDirectoryR24.page(db,null,Route.SU2,"",now),now);
    }
    static void disable(SQLiteDatabase db,long now){
        tx(db,()->change(db,null,"",now));
    }
    static DeploymentR24.Schedule readAt(SQLiteDatabase db,long now){
        return DeploymentR24.read(db,DeploymentR24.clock(db,now),now,null);
    }
    @Test public void downtimeAndPauseHaveDifferentDenominatorsAcrossMidnight()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            ledger(db);
            disable(db,T-1); // no draws or research tables required to revoke
            CohortFinalR24AndroidTest.directoryFixture(db,0,T);
            anchor(db,EDGE,T);
            assertEquals(0,readAt(db,T).first);
            enable(db,T+3);
            var opened=readAt(db,T+4);
            assertEquals(0,opened.periods);assertTrue(opened.first>0);
            long start=opened.first;
            assertEquals("202612101439",TargetIssueResolver.fromSequenceOrdinalSU1(start));
            disable(db,T+3*MIN+10);enable(db,T+5*MIN+10);
            var end=readAt(db,T+10*MIN);
            assertEquals(10,end.allDue());assertEquals(8,end.periods);assertEquals(2,end.paused);
            assertEquals(4,end.events.size());assertEquals(3,end.applicable(end.events.get(1)));
            assertEquals(5,end.applicable(end.events.get(3)));
            assertEquals(2,end.active(start+2).generation);
            assertNull(end.active(start+3));assertNull(end.active(start+4));
            assertEquals(4,end.active(start+5).generation);
            assertEquals("202612110008",TargetIssueResolver.fromSequenceOrdinalSU1(end.through));
            anchor(db,"202612110008",T+10*MIN);
            var restored=readAt(db,T+10*MIN);
            assertEquals(end.digest,restored.digest);assertEquals(8,restored.periods);
        }
    }

    @Test public void duplicateGenerationLostEventsBadHeadClockAndRebindingsAreDetected()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            ledger(db);CohortFinalR24AndroidTest.directoryFixture(db,0,T);anchor(db,EDGE,T);
            enable(db,T+4);disable(db,T+MIN+4);
            assertEquals(1,readAt(db,T+3*MIN).periods);
            for(String sql:new String[]{"DELETE FROM app_state WHERE state_key GLOB '"+DeploymentR24.EVENT_KEY+"*'",
                    "DELETE FROM app_state WHERE state_key GLOB '"+EVENT+"*'",
                    "UPDATE app_state SET state_value='bad' WHERE state_key='"+HEAD+"'",
                    "UPDATE app_state SET updated_at=1 WHERE state_key GLOB '"+DeploymentR24.EVENT_KEY+"*'",
                    "UPDATE app_state SET state_value=state_value||' ' WHERE state_key GLOB '"+DeploymentR24.EVENT_KEY+"*'",
                    "INSERT INTO app_state SELECT state_key||'x',state_value,updated_at FROM app_state WHERE state_key GLOB '"+
                            DeploymentR24.EVENT_KEY+"*'",
                    "UPDATE draws SET open_time=open_time+60000"}){
                db.beginTransaction();
                try{
                    db.execSQL(sql);
                    try{readAt(db,T+3*MIN);fail(sql);}catch(IllegalArgumentException detected){assertNotNull(detected.getMessage());}
                }finally{db.endTransaction();}
            }
            assertEquals(1,readAt(db,T+3*MIN).periods);
        }
    }
    @Test public void frozenBoundaryCannotBeReassignedAndUnknownStartCannotBeBackfilled()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            ledger(db);var a=CohortFinalR24AndroidTest.directoryFixture(db,0,T);
            anchor(db,TradeHistoryR24AndroidTest.BASE,T);
            enable(db,T+5);
            select(db,read(db),a.candidate(),a.certificate,T+10,TARGET);
            disable(db,T+12);
            var calendar=readAt(db,T+MIN*2);
            assertEquals(1,calendar.periods);assertEquals(1,calendar.paused);
            assertEquals("AFTER_FROZEN_TARGET",calendar.events.get(1).reason);
        }
        try(var db=SQLiteDatabase.create(null)){
            ledger(db);CohortFinalR24AndroidTest.directoryFixture(db,0,T);
            enable(db,T+1);anchor(db,EDGE,T);
            try{readAt(db,T+MIN);fail();}catch(IllegalArgumentException missing){
                assertEquals("DEPLOYMENT_START_UNKNOWN",missing.getMessage());
            }
        }
    }
    @Test public void onlyAnOpenSeenBeforeConsentCanAnchorTheFirstUncompressedMinute()throws Exception{
        for(boolean before:new boolean[]{false,true})try(var db=SQLiteDatabase.create(null)){
            ledger(db);CohortFinalR24AndroidTest.directoryFixture(db,0,T);
            anchor(db,EDGE,T); // last compressed training row
            if(before)enable(db,T+1);
            anchor(db,"202612101439",T+40); // first ordinary decision base
            if(!before)enable(db,T+42);
            anchor(db,"202612101440",T+40+MIN);
            try{
                var schedule=readAt(db,T+45+MIN);
                assertFalse("training calendar authorized the real minute",before);
                assertEquals(TargetIssueResolver.sequenceOrdinalSU1("202612101440"),schedule.first);
                assertEquals(1,schedule.periods);
                assertNull(schedule.active(schedule.first-1));
                assertNotNull(schedule.active(schedule.first));
            }catch(IllegalArgumentException e){
                assertTrue(before);assertEquals("SOURCE_CLOCK_DRIFT",e.getMessage());
            }
        }
    }
    @Test public void lateReceiptsDoNotMoveEitherSideOfTheRegisteredMinute()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            ledger(db);CohortFinalR24AndroidTest.directoryFixture(db,0,T);
            anchor(db,EDGE,T);enable(db,T+5);
            long at=T+2*MIN+12;
            anchor(db,"202612101439",T+MIN);
            assertEquals(2,readAt(db,at).periods);
            for(long delta:new long[]{1,-1,MIN-1,-MIN+1}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE draws SET open_time=open_time+? WHERE issue=?",
                            new Object[]{delta,"202612101439"});
                    try{readAt(db,at);fail("registered minute changed by "+delta);}
                    catch(IllegalArgumentException e){assertEquals("SOURCE_CLOCK_DRIFT",e.getMessage());}
                }finally{db.endTransaction();}
            }
            assertEquals(2,readAt(db,at).periods);
        }
    }
}
